#!/bin/sh
set -eu

backup="/etc/caddy/Caddyfile.before-kromer-$(date +%Y%m%d%H%M%S)"
sudo cp /etc/caddy/Caddyfile "$backup"
candidate="/etc/caddy/Caddyfile.kromer-candidate"
sudo sh -c 'cat /home/opc/kromer-caddy-ip.conf /etc/caddy/Caddyfile > /etc/caddy/Caddyfile.kromer-candidate'
sudo caddy validate --config "$candidate" --adapter caddyfile
sudo cp "$candidate" /etc/caddy/Caddyfile
if ! sudo systemctl reload caddy; then
    sudo cp "$backup" /etc/caddy/Caddyfile
    sudo systemctl reload caddy
    exit 1
fi
printf 'Previous Caddyfile: %s\n' "$backup"
sudo systemctl is-active caddy
