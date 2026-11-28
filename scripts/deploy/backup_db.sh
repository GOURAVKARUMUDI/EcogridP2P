#!/usr/bin/env bash
# EcoGrid P2P — PostgreSQL Logical Backup Script
set -euo pipefail
BACKUP_DIR="${BACKUP_DIR:-/mnt/ecogrid-data/backups}"
mkdir -p "$BACKUP_DIR"
OUT="${BACKUP_DIR}/ecogrid_$(date +%Y%m%d_%H%M%S).sql.gz"
docker exec ecogrid-postgres pg_dumpall -U "${DB_USERNAME:-ecogrid}" | gzip > "$OUT"
echo "Backup saved to $OUT ($(du -h "$OUT" | cut -f1))"
