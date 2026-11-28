#!/usr/bin/env bash
# EcoGrid P2P — TLS bootstrap / renewal for the production reverse proxy.
#
#   tls_bootstrap.sh placeholder <server_name>   create a short-lived self-signed cert so nginx can start
#   tls_bootstrap.sh issue <server_name>         obtain a Let's Encrypt cert (HTTP-01 webroot) and switch nginx to it
#   tls_bootstrap.sh renew                       renew any due certs and hot-reload nginx (run by systemd timer)
#
# Run from anywhere; operates on the repository root. Uses the root .env by default.
# Override the compose invocation with COMPOSE="docker compose --env-file x -f compose.prod.yaml".
set -euo pipefail

cd "$(dirname "$0")/../.."
COMPOSE="${COMPOSE:-docker compose -f compose.prod.yaml}"
LE_DIR="${LETSENCRYPT_DIR:-./docker/nginx/certs/letsencrypt}"
ENV_FILE="${ENV_FILE:-.env}"

set_env() { # set_env KEY VALUE  (idempotent upsert into $ENV_FILE)
  if grep -q "^$1=" "$ENV_FILE" 2>/dev/null; then
    sed -i.bak "s|^$1=.*|$1=$2|" "$ENV_FILE" && rm -f "$ENV_FILE.bak"
  else
    printf '%s=%s\n' "$1" "$2" >> "$ENV_FILE"
  fi
}

cmd="${1:-}"
case "$cmd" in
  placeholder)
    name="${2:?server_name required}"
    mkdir -p "$LE_DIR/placeholder"
    if [ ! -s "$LE_DIR/placeholder/fullchain.pem" ]; then
      openssl req -x509 -nodes -newkey rsa:2048 -days 30 -subj "/CN=${name}" \
        -keyout "$LE_DIR/placeholder/privkey.pem" -out "$LE_DIR/placeholder/fullchain.pem" 2>/dev/null
      chmod 600 "$LE_DIR/placeholder/privkey.pem"
    fi
    echo "placeholder certificate ready in $LE_DIR/placeholder"
    ;;

  issue)
    name="${2:?server_name required}"
    $COMPOSE --profile tls run --rm certbot certonly \
      --webroot -w /var/www/certbot -d "$name" \
      --non-interactive --agree-tos --register-unsafely-without-email \
      --keep-until-expiring
    set_env SERVER_NAME "$name"
    set_env TLS_CERT_PATH "/etc/letsencrypt/live/${name}"
    # Env change recreates only the reverse proxy; backend containers are untouched.
    $COMPOSE up -d --no-deps reverse-proxy
    echo "Let's Encrypt certificate active for https://${name}"
    ;;

  renew)
    $COMPOSE --profile tls run --rm certbot renew --webroot -w /var/www/certbot --quiet
    $COMPOSE exec -T reverse-proxy nginx -s reload
    ;;

  *)
    echo "usage: $0 {placeholder <server_name>|issue <server_name>|renew}" >&2
    exit 2
    ;;
esac
