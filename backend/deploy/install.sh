#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

# Build lalu pasang: binary ke /usr/local/bin, unit ke systemd, config dan
# data ke lokasi deploy. Jalankan sebagai root di server B.
./build.sh

install -Dm755 bin/dibella /usr/local/bin/dibella
install -Dm644 deploy/dibella-backend.service /etc/systemd/system/dibella-backend.service

mkdir -p /data/hdd/dibella
mkdir -p /etc/dibella

if [ ! -f /etc/dibella/config.toml ]; then
    install -m600 deploy/config.toml.example /etc/dibella/config.toml
    echo "created /etc/dibella/config.toml — isi api_key dan public_base"
else
    echo "/etc/dibella/config.toml sudah ada, tidak ditimpa"
fi

systemctl daemon-reload
systemctl enable --now dibella-backend
echo "installed and started dibella-backend"