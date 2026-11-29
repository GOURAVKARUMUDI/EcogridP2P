#!/usr/bin/env bash
# EcoGrid P2P — idempotent production deployment ON the Azure VM.
#
#   azure_deploy.sh <public-fqdn> [--no-tls]
#
#   1. Generates production secrets ONCE into /opt/ecogrid/.env (0600). They never leave the VM.
#   2. Creates a self-signed placeholder cert so nginx can start before Let's Encrypt issuance.
#   3. Builds and starts the stack (docker compose up -d --build --wait). Named volumes (pgdata) are
#      never removed, so re-running this script never deletes database data.
#   4. Issues/keeps a Let's Encrypt certificate for <fqdn> (HTTP-01 webroot) and switches nginx to it.
#   5. Installs systemd timers: certificate renewal (twice daily) and nightly pg_dump backup.
set -euo pipefail

FQDN="${1:?usage: $0 <public-fqdn> [--no-tls]}"
WANT_TLS=true; [ "${2:-}" = "--no-tls" ] && WANT_TLS=false
APP_DIR="${APP_DIR:-/opt/ecogrid}"
LE_DIR="${LE_DIR:-/mnt/ecogrid-data/letsencrypt}"
cd "$APP_DIR"
COMPOSE="docker compose -f compose.prod.yaml"

if [ ! -f .env ]; then
  echo "--> generating production secrets in $APP_DIR/.env"
  umask 077
  rnd() { openssl rand -base64 48 | tr -d '/+=\n' | cut -c1-48; }
  cat > .env <<EOF
CONFIG_SERVER_USERNAME=config-client
CONFIG_SERVER_PASSWORD=$(rnd)
JWT_SECRET=$(rnd)
JWT_EXPIRATION_MS=86400000
INTERNAL_SERVICE_TOKEN=$(rnd)
DB_USERNAME=ecogrid
DB_PASSWORD=$(rnd)
CORS_ALLOWED_ORIGINS=https://${FQDN}
ECOGRID_RATELIMIT_ENABLED=true
VITE_API_BASE_URL=
HTTP_PORT=80
HTTPS_PORT=443
SERVER_NAME=${FQDN}
TLS_CERT_PATH=/etc/letsencrypt/placeholder
LETSENCRYPT_DIR=${LE_DIR}
EOF
  chmod 600 .env
fi

export LETSENCRYPT_DIR="$LE_DIR"
sudo mkdir -p "$LE_DIR" && sudo chown "$(id -u):$(id -g)" "$LE_DIR"
bash scripts/deploy/tls_bootstrap.sh placeholder "$FQDN"

echo "--> building and starting the EcoGrid stack (first build takes several minutes)"
$COMPOSE config --quiet
$COMPOSE up -d --build --wait --wait-timeout 900
$COMPOSE ps --format "table {{.Name}}\t{{.Status}}"

if $WANT_TLS && ! grep -q "^TLS_CERT_PATH=/etc/letsencrypt/live/" .env; then
  echo "--> requesting Let's Encrypt certificate for $FQDN"
  bash scripts/deploy/tls_bootstrap.sh issue "$FQDN"
fi

echo "--> installing renewal + backup timers"
sudo tee /etc/systemd/system/ecogrid-cert-renew.service >/dev/null <<EOF
[Unit]
Description=EcoGrid Let's Encrypt renewal
After=docker.service
[Service]
Type=oneshot
User=$(id -un)
WorkingDirectory=$APP_DIR
Environment=LETSENCRYPT_DIR=$LE_DIR
ExecStart=/usr/bin/bash $APP_DIR/scripts/deploy/tls_bootstrap.sh renew
EOF
sudo tee /etc/systemd/system/ecogrid-cert-renew.timer >/dev/null <<EOF
[Unit]
Description=EcoGrid Let's Encrypt renewal (twice daily)
[Timer]
OnCalendar=*-*-* 03,15:17:00
RandomizedDelaySec=1h
Persistent=true
[Install]
WantedBy=timers.target
EOF
sudo tee /etc/systemd/system/ecogrid-backup.service >/dev/null <<EOF
[Unit]
Description=EcoGrid PostgreSQL logical backup
After=docker.service
[Service]
Type=oneshot
User=$(id -un)
WorkingDirectory=$APP_DIR
ExecStart=/usr/bin/bash $APP_DIR/scripts/deploy/backup_db.sh
EOF
sudo tee /etc/systemd/system/ecogrid-backup.timer >/dev/null <<EOF
[Unit]
Description=EcoGrid nightly PostgreSQL backup
[Timer]
OnCalendar=*-*-* 02:30:00
Persistent=true
[Install]
WantedBy=timers.target
EOF
sudo systemctl daemon-reload
sudo systemctl enable --now ecogrid-cert-renew.timer ecogrid-backup.timer

echo "--> deployed commit: $(git rev-parse --short HEAD)"
echo "--> application: https://${FQDN}"
