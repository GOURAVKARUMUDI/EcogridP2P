#!/usr/bin/env bash
# EcoGrid P2P — Azure VM Production Deployment Script
# Generates strong random secrets if .env does not exist, builds/starts all 10 containers,
# and verifies service health.
set -euo pipefail

DOMAIN="${1:?Usage: $0 <azure-fqdn>}"
REPO_DIR="${REPO_DIR:-/opt/ecogrid}"
cd "$REPO_DIR"

if [ ! -f .env ]; then
  echo "--> Generating strong production secrets in $REPO_DIR/.env ..."
  cat > .env <<EOF
DB_USERNAME=ecogrid
DB_PASSWORD=$(openssl rand -hex 20)
CONFIG_SERVER_USERNAME=config-client
CONFIG_SERVER_PASSWORD=$(openssl rand -hex 20)
JWT_SECRET=$(openssl rand -hex 32)
INTERNAL_SERVICE_TOKEN=$(openssl rand -hex 24)
CORS_ALLOWED_ORIGINS=https://${DOMAIN},http://${DOMAIN}
VITE_API_BASE_URL=
HTTP_PORT=80
HTTPS_PORT=443
ECOGRID_RATELIMIT_ENABLED=true
NGINX_CONF=./docker/nginx/prod.conf
LETSENCRYPT_DIR=/etc/letsencrypt
EOF
  chmod 600 .env
fi

echo "--> Validating compose.prod.yaml ..."
docker compose -f compose.prod.yaml config --quiet

echo "--> Building and starting all 10 EcoGrid containers ..."
docker compose -f compose.prod.yaml up -d --build --wait
docker compose -f compose.prod.yaml ps --format "table {{.Name}}\t{{.Status}}\t{{.Ports}}"
