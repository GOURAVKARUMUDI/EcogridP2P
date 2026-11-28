#!/usr/bin/env bash
# EcoGrid P2P — idempotent single-host bootstrap for Amazon Linux 2023 (x86_64 or arm64).
# Rendered by Terraform templatefile(); $${...} escapes are literal shell variables.
#
# What it does (safe to re-run):
#   1. Docker Engine + Compose v2 + Buildx plugins (BuildKit is required by the service Dockerfiles)
#   2. 2 GiB swap file as a safety margin for Maven image builds
#   3. Clones the deployment branch into /opt/ecogrid
#   4. Generates production secrets ON THE HOST into /opt/ecogrid/.env (0600, never leaves the instance)
#   5. Self-signed placeholder cert so nginx can start, then `docker compose up -d --build`
#   6. systemd timers: Let's Encrypt renewal (twice daily) and nightly pg_dump backups
# Public hostname + Let's Encrypt issuance happen after the Elastic IP is known:
#   scripts/deploy/tls_bootstrap.sh issue <eip-with-dashes>.sslip.io
set -euo pipefail
exec > >(tee -a /var/log/ecogrid-bootstrap.log) 2>&1
echo "=== EcoGrid bootstrap start $(date -Is)"

APP_DIR=/opt/ecogrid
ARCH="$(uname -m)"                      # x86_64 | aarch64
case "$ARCH" in aarch64) BX_ARCH=arm64 ;; *) BX_ARCH=amd64 ;; esac
COMPOSE_VERSION="${compose_version}"
BUILDX_VERSION="${buildx_version}"

# --- 1. Docker Engine + plugins ---------------------------------------------------------
dnf install -y docker git openssl >/dev/null
systemctl enable --now docker
usermod -aG docker ec2-user || true
PLUGIN_DIR=/usr/local/lib/docker/cli-plugins
mkdir -p "$PLUGIN_DIR"
if ! docker compose version 2>/dev/null | grep -q "$${COMPOSE_VERSION#v}"; then
  curl -fsSL "https://github.com/docker/compose/releases/download/$${COMPOSE_VERSION}/docker-compose-linux-$${ARCH}" -o "$PLUGIN_DIR/docker-compose"
  chmod +x "$PLUGIN_DIR/docker-compose"
fi
if ! docker buildx version 2>/dev/null | grep -q "$${BUILDX_VERSION}"; then
  curl -fsSL "https://github.com/docker/buildx/releases/download/$${BUILDX_VERSION}/buildx-$${BUILDX_VERSION}.linux-$${BX_ARCH}" -o "$PLUGIN_DIR/docker-buildx"
  chmod +x "$PLUGIN_DIR/docker-buildx"
fi
docker compose version && docker buildx version

# --- 2. Swap (build-time safety margin) ------------------------------------------------
if [ ! -f /swapfile ]; then
  dd if=/dev/zero of=/swapfile bs=1M count=2048 status=none
  chmod 600 /swapfile && mkswap /swapfile >/dev/null
  echo '/swapfile none swap sw 0 0' >> /etc/fstab
fi
swapon -a || true

# --- 3. Source checkout ----------------------------------------------------------------
if [ ! -d "$APP_DIR/.git" ]; then
  git clone --branch "${git_branch}" "${git_repo_url}" "$APP_DIR"
fi
cd "$APP_DIR"

# --- 4. Production secrets (generated once, on the host) -------------------------------
if [ ! -f .env ]; then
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
CORS_ALLOWED_ORIGINS=https://localhost
ECOGRID_RATELIMIT_ENABLED=true
VITE_API_BASE_URL=
SERVER_NAME=localhost
TLS_CERT_PATH=/etc/letsencrypt/placeholder
LETSENCRYPT_DIR=/opt/ecogrid/letsencrypt
EOF
  chmod 600 .env
fi
export LETSENCRYPT_DIR=/opt/ecogrid/letsencrypt

# --- 5. Start the stack ----------------------------------------------------------------
bash scripts/deploy/tls_bootstrap.sh placeholder localhost
docker compose -f compose.prod.yaml up -d --build

# --- 6. Timers: TLS renewal + nightly database backup ----------------------------------
mkdir -p "$APP_DIR/backups" && chmod 700 "$APP_DIR/backups"
cat > /etc/systemd/system/ecogrid-cert-renew.service <<EOF
[Unit]
Description=EcoGrid Let's Encrypt renewal
[Service]
Type=oneshot
WorkingDirectory=$APP_DIR
Environment=LETSENCRYPT_DIR=$APP_DIR/letsencrypt
ExecStart=/usr/bin/bash $APP_DIR/scripts/deploy/tls_bootstrap.sh renew
EOF
cat > /etc/systemd/system/ecogrid-cert-renew.timer <<EOF
[Unit]
Description=EcoGrid Let's Encrypt renewal (twice daily)
[Timer]
OnCalendar=*-*-* 03,15:17:00
RandomizedDelaySec=1h
Persistent=true
[Install]
WantedBy=timers.target
EOF
cat > /etc/systemd/system/ecogrid-backup.service <<EOF
[Unit]
Description=EcoGrid PostgreSQL logical backup
[Service]
Type=oneshot
WorkingDirectory=$APP_DIR
ExecStart=/usr/bin/bash $APP_DIR/scripts/deploy/backup_db.sh
EOF
cat > /etc/systemd/system/ecogrid-backup.timer <<EOF
[Unit]
Description=EcoGrid nightly PostgreSQL backup
[Timer]
OnCalendar=*-*-* 02:30:00
Persistent=true
[Install]
WantedBy=timers.target
EOF
systemctl daemon-reload
systemctl enable --now ecogrid-cert-renew.timer ecogrid-backup.timer

echo "=== EcoGrid bootstrap complete $(date -Is)"
