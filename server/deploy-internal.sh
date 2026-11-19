#!/bin/sh
set -eu

if [ "$(id -u)" -ne 0 ]; then
    exec sudo sh "$0" "$@"
fi

sudo install -d -m 700 /opt/kromer
sudo tar -xf /home/opc/kromer-server.tar -C /opt/kromer
if ! sudo test -f /opt/kromer/.env; then
    password="$(openssl rand -hex 32)"
    printf 'POSTGRES_PASSWORD=%s\n' "$password" | sudo tee /opt/kromer/.env >/dev/null
    unset password
    sudo chmod 600 /opt/kromer/.env
fi
cd /opt/kromer
sudo docker compose up -d --build
for attempt in 1 2 3 4 5 6 7 8 9 10; do
    if curl --fail --silent http://127.0.0.1:8391/health; then
        printf '\nKromer API ready\n'
        exit 0
    fi
    sleep 3
done
sudo docker compose ps
exit 1
