#!/usr/bin/env bash
# EcoGrid P2P — Free Let's Encrypt HTTPS Bootstrap for Azure FQDN (*.cloudapp.azure.com)
set -euo pipefail

DOMAIN="${1:?Usage: $0 <azure-fqdn> <email>}"
EMAIL="${2:?Usage: $0 <azure-fqdn> <email>}"
REPO_DIR="${REPO_DIR:-/opt/ecogrid}"
cd "$REPO_DIR"

echo "--> Temporarily stopping reverse-proxy on port 80 for ACME HTTP-01 challenge ..."
docker compose -f compose.prod.yaml stop reverse-proxy || true

echo "--> Issuing Let's Encrypt certificate for ${DOMAIN} ..."
sudo certbot certonly --standalone --non-interactive --agree-tos \
  --email "${EMAIL}" -d "${DOMAIN}" --keep-until-expiring

echo "--> Rendering HTTPS Nginx configuration ..."
sed "s/__DOMAIN__/${DOMAIN}/g" docker/nginx/prod-https.conf.tpl > docker/nginx/prod-https.conf

grep -q "^NGINX_CONF=" .env && sed -i "s|^NGINX_CONF=.*|NGINX_CONF=./docker/nginx/prod-https.conf|" .env || echo "NGINX_CONF=./docker/nginx/prod-https.conf" >> .env
grep -q "^CORS_ALLOWED_ORIGINS=" .env && sed -i "s|^CORS_ALLOWED_ORIGINS=.*|CORS_ALLOWED_ORIGINS=https://${DOMAIN}|" .env

echo "--> Restarting reverse-proxy and api-gateway with HTTPS enabled ..."
docker compose -f compose.prod.yaml up -d --force-recreate reverse-proxy api-gateway --wait

echo "--> Verifying HTTPS endpoint https://${DOMAIN}/healthz ..."
curl -fsS "https://${DOMAIN}/healthz"
echo "HTTPS active at https://${DOMAIN}"
