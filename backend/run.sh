#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

# Config dibaca dari /etc/dibella/config.toml (atau DIBELLA_CONFIG).
# Data cache di /data/hdd/dibella (atau DIBELLA_CACHE_DIR).
exec ./bin/dibella