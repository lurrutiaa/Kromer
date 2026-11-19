# Respaldos de Kromer

La app funciona sin cuenta. La cuenta solo permite subir y restaurar respaldos cifrados.
La contraseña de acceso se almacena como hash Argon2id en PostgreSQL. Esa misma
contraseña cifra los respaldos en el teléfono con AES-256-GCM antes de enviarlos;
la app conserva una copia protegida con Android Keystore durante la sesión. El
servidor recibe la contraseña al iniciar sesión, aunque no la guarda en texto claro.

## Despliegue en Oracle Cloud

1. Mantener TCP 80/443 abiertos para el Caddy existente. No abrir 5432 ni 8391 al exterior.
2. Instalar Docker Engine y Compose en el servidor.
3. Copiar `server/` al servidor, duplicar `.env.example` como `.env` y configurar `KROMER_DOMAIN` y una contraseña aleatoria larga para PostgreSQL.
4. Ejecutar `docker compose up -d --build` en `server/`. La API solo escuchará en `127.0.0.1:8391`.
5. Añadir el bloque de IP de `Caddyfile` al Caddy existente y recargarlo después de validar su configuración. El perfil `shortlived` de Let's Encrypt emite certificados IP de 160 horas; Caddy los renueva automáticamente. El bloque global `default_sni` sirve el certificado IP a clientes que no envían SNI para direcciones IP.
6. En Ajustes > Perfil de la app, crear una cuenta y luego crear el primer respaldo. La APK lleva `https://159.54.144.45` configurado internamente.

`postgres:18.7` es la versión estable disponible como imagen oficial al preparar este despliegue. PostgreSQL 19 se anunció el 19 de noviembre de 2026, pero su imagen oficial aún figuraba como candidata (`19rc2`). Actualizar el contenedor principal de PostgreSQL requiere una migración de versión mayor; no cambiar solo la etiqueta de imagen con datos existentes.

## Operación

- La base de datos usa un volumen Docker persistente. Hacer copias de ese volumen o `pg_dump` periódicamente: los respaldos de los usuarios también necesitan respaldo del servidor.
- Cada usuario conserva sus 20 respaldos más recientes. Cada archivo cifrado puede ocupar hasta 25 MB.
- La API se publica solo en el loopback del servidor; PostgreSQL permanece en la red interna de Compose. El Caddy que ya usa el servidor sirve la ruta HTTPS pública.
- El token de sesión se cifra en el teléfono con Android Keystore. Cerrar sesión lo elimina localmente.
- La contraseña de la cuenta también abre los respaldos nuevos. Los respaldos antiguos que usaron una contraseña distinta la pedirán al intentar restaurarlos.
