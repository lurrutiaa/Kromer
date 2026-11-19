import hashlib
import os
import secrets
import time
from collections import defaultdict, deque
from datetime import datetime, timedelta, timezone
from uuid import UUID, uuid4

import psycopg
from argon2 import PasswordHasher
from argon2.exceptions import VerifyMismatchError
from fastapi import Depends, FastAPI, Header, HTTPException, Request, Response
from fastapi.responses import JSONResponse
from pydantic import BaseModel, EmailStr, Field

app = FastAPI(title="Kromer Backup API", docs_url=None, redoc_url=None)
hasher = PasswordHasher(time_cost=2, memory_cost=19456, parallelism=1)
MAX_BACKUP = 25_000_000
MAX_TOTAL_BACKUPS = 2_000_000_000
attempts = defaultdict(deque)


def throttle(request: Request, key: str, limit: int, window_seconds: int):
    identity = (request.client.host if request.client else "unknown", key)
    now = time.monotonic()
    history = attempts[identity]
    while history and history[0] < now - window_seconds:
        history.popleft()
    if len(history) >= limit:
        raise HTTPException(429, "Demasiados intentos. Prueba más tarde")
    history.append(now)


def connect():
    return psycopg.connect(host=os.environ["DB_HOST"], dbname=os.environ["DB_NAME"],
                           user=os.environ["DB_USER"], password=os.environ["DB_PASSWORD"])


@app.on_event("startup")
def init_database():
    with connect() as db:
        db.execute("""CREATE TABLE IF NOT EXISTS users (
            id uuid PRIMARY KEY, first_name text NOT NULL, last_name text NOT NULL,
            email text NOT NULL UNIQUE, password_hash text NOT NULL,
            created_at timestamptz NOT NULL DEFAULT now())""")
        db.execute("""CREATE TABLE IF NOT EXISTS sessions (
            token_hash bytea PRIMARY KEY, user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
            expires_at timestamptz NOT NULL)""")
        db.execute("""CREATE TABLE IF NOT EXISTS backups (
            id uuid PRIMARY KEY, user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
            data bytea NOT NULL, created_at timestamptz NOT NULL DEFAULT now())""")
        db.execute("CREATE INDEX IF NOT EXISTS backups_user_time ON backups(user_id, created_at DESC)")


class Credentials(BaseModel):
    email: EmailStr
    password: str = Field(min_length=6, max_length=256)


class Registration(Credentials):
    first_name: str = Field(min_length=1, max_length=80)
    last_name: str = Field(min_length=1, max_length=80)


def issue_session(db, user_id):
    token = secrets.token_urlsafe(32)
    db.execute("INSERT INTO sessions(token_hash,user_id,expires_at) VALUES(%s,%s,%s)",
               (hashlib.sha256(token.encode()).digest(), user_id,
                datetime.now(timezone.utc) + timedelta(days=30)))
    return token


def profile(row, token=None):
    result = {"firstName": row[1], "lastName": row[2], "email": row[3]}
    if token:
        result["token"] = token
    return result


@app.post("/v1/register", status_code=201)
def register(data: Registration, request: Request):
    throttle(request, "register", 5, 3600)
    email = str(data.email).lower()
    first_name, last_name = data.first_name.strip(), data.last_name.strip()
    if not first_name or not last_name:
        raise HTTPException(422, "Indica nombre y apellido")
    with connect() as db:
        if db.execute("SELECT 1 FROM users WHERE email=%s", (email,)).fetchone():
            raise HTTPException(409, "Este correo ya está registrado")
        user_id = uuid4()
        try:
            db.execute("INSERT INTO users(id,first_name,last_name,email,password_hash) VALUES(%s,%s,%s,%s,%s)",
                       (user_id, first_name, last_name, email, hasher.hash(data.password)))
        except psycopg.errors.UniqueViolation:
            raise HTTPException(409, "Este correo ya está registrado")
        token = issue_session(db, user_id)
    return {"firstName": first_name, "lastName": last_name, "email": email, "token": token}


@app.post("/v1/login")
def login(data: Credentials, request: Request):
    throttle(request, "login", 30, 600)
    throttle(request, "login:" + str(data.email).lower(), 10, 600)
    with connect() as db:
        row = db.execute("SELECT id,first_name,last_name,email,password_hash FROM users WHERE email=%s",
                         (str(data.email).lower(),)).fetchone()
        try:
            if not row:
                hasher.hash(data.password)  # Comparable work for unknown accounts.
                raise VerifyMismatchError()
            hasher.verify(row[4], data.password)
        except VerifyMismatchError:
            raise HTTPException(401, "Correo o contraseña incorrectos")
        if hasher.check_needs_rehash(row[4]):
            db.execute("UPDATE users SET password_hash=%s WHERE id=%s", (hasher.hash(data.password), row[0]))
        token = issue_session(db, row[0])
        return profile(row, token)


def current_user(authorization: str = Header(default="")):
    if not authorization.startswith("Bearer "):
        raise HTTPException(401, "Inicia sesión")
    token = authorization[7:]
    if len(token) > 128:
        raise HTTPException(401, "Sesión inválida")
    with connect() as db:
        row = db.execute("SELECT user_id FROM sessions WHERE token_hash=%s AND expires_at>now()",
                         (hashlib.sha256(token.encode()).digest(),)).fetchone()
    if not row:
        raise HTTPException(401, "Sesión vencida")
    return row[0]


@app.get("/v1/me")
def me(user_id=Depends(current_user)):
    with connect() as db:
        row = db.execute("SELECT id,first_name,last_name,email FROM users WHERE id=%s", (user_id,)).fetchone()
    return profile(row)


@app.post("/v1/logout", status_code=204)
def logout(authorization: str = Header(default=""), user_id=Depends(current_user)):
    with connect() as db:
        db.execute("DELETE FROM sessions WHERE token_hash=%s AND user_id=%s",
                   (hashlib.sha256(authorization[7:].encode()).digest(), user_id))
    return Response(status_code=204)


@app.get("/v1/backups")
def list_backups(user_id=Depends(current_user)):
    with connect() as db:
        rows = db.execute("SELECT id,created_at,octet_length(data) FROM backups WHERE user_id=%s ORDER BY created_at DESC LIMIT 20",
                          (user_id,)).fetchall()
    return [{"id": str(row[0]), "createdAt": row[1].isoformat(), "bytes": row[2]} for row in rows]


@app.post("/v1/backups", status_code=201)
async def upload_backup(request: Request, user_id=Depends(current_user)):
    if request.headers.get("content-type") != "application/octet-stream":
        raise HTTPException(415, "Formato de respaldo inválido")
    data = bytearray()
    async for chunk in request.stream():
        data.extend(chunk)
        if len(data) > MAX_BACKUP:
            raise HTTPException(413, "Respaldo demasiado grande")
    if not data.startswith(b"KROMER01") or len(data) < 52:
        raise HTTPException(400, "Respaldo inválido")
    backup_id = uuid4()
    with connect() as db:
        db.execute("LOCK TABLE backups IN EXCLUSIVE MODE")
        db.execute("""DELETE FROM backups WHERE id IN (
            SELECT id FROM backups WHERE user_id=%s ORDER BY created_at DESC OFFSET 19)""", (user_id,))
        total = db.execute("SELECT coalesce(sum(octet_length(data)),0) FROM backups").fetchone()[0]
        if total + len(data) > MAX_TOTAL_BACKUPS:
            raise HTTPException(507, "El servidor alcanzó su límite de almacenamiento")
        db.execute("INSERT INTO backups(id,user_id,data) VALUES(%s,%s,%s)",
                   (backup_id, user_id, bytes(data)))
    return {"id": str(backup_id)}


@app.get("/v1/backups/{backup_id}")
def download_backup(backup_id: UUID, user_id=Depends(current_user)):
    with connect() as db:
        row = db.execute("SELECT data FROM backups WHERE id=%s AND user_id=%s", (backup_id, user_id)).fetchone()
    if not row:
        raise HTTPException(404, "Respaldo no encontrado")
    return Response(content=bytes(row[0]), media_type="application/octet-stream")


@app.get("/health")
def health():
    return JSONResponse({"ok": True})
