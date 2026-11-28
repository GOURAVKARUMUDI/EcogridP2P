#!/usr/bin/env bash
# EcoGrid P2P — PostgreSQL logical backup (all four service databases + roles).
#   backup_db.sh            write backups/ecogrid-<UTC timestamp>.sql.gz, keep the newest $KEEP (default 7)
# Restore (DESTRUCTIVE to current data — stop app services first):
#   gunzip -c backups/<file>.sql.gz | docker compose -f compose.prod.yaml exec -T postgres psql -U ecogrid -d postgres
set -euo pipefail
cd "$(dirname "$0")/../.."
COMPOSE="${COMPOSE:-docker compose -f compose.prod.yaml}"
KEEP="${KEEP:-7}"
DB_USER="$(grep -E '^DB_USERNAME=' .env | cut -d= -f2 || true)"
DB_USER="${DB_USER:-ecogrid}"

umask 077
mkdir -p backups
out="backups/ecogrid-$(date -u +%Y%m%dT%H%M%SZ).sql.gz"
$COMPOSE exec -T postgres pg_dumpall -U "$DB_USER" --clean --if-exists | gzip -9 > "$out.tmp"
mv "$out.tmp" "$out"
ls -1t backups/ecogrid-*.sql.gz | tail -n +"$((KEEP + 1))" | xargs -r rm -f
echo "backup written: $out ($(du -h "$out" | cut -f1))"
