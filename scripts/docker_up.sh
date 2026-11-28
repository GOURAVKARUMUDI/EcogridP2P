#!/usr/bin/env bash
# ==============================================================================
# EcoGrid P2P — Reliable Docker Compose Startup (Fresh Terminal Safe)
# Automatically loads the local .env file from the repository root, validates
# Docker Compose configuration, starts all 9 containers, and waits until healthy.
# ==============================================================================
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

if ! docker info >/dev/null 2>&1; then
  echo "[ERROR] Docker Desktop is not running. Start Docker Desktop and retry."
  exit 1
fi

if [ ! -f ".env" ]; then
  echo "[ERROR] Missing .env file in $ROOT_DIR."
  echo "        Run: cp .env.example .env && chmod 600 .env"
  echo "        Then set strong values for CONFIG_SERVER_PASSWORD, JWT_SECRET, DB_PASSWORD, and INTERNAL_SERVICE_TOKEN."
  exit 1
fi

chmod 600 .env 2>/dev/null || true

echo "--> Validating Docker Compose configuration..."
docker compose config --quiet

echo "--> Starting all 9 EcoGrid containers (preserving existing PostgreSQL volume)..."
docker compose up -d --wait

echo ""
echo "=========================================================="
echo " All EcoGrid Docker containers are UP and healthy!"
echo "=========================================================="
docker compose ps --format "table {{.Name}}\t{{.Status}}\t{{.Ports}}"
echo ""
echo "Endpoints:"
echo "  - React Frontend:     http://localhost:4173"
echo "  - API Gateway:        http://localhost:8080"
echo "  - Unified Swagger UI: http://localhost:8080/swagger-ui.html"
echo "  - Eureka Dashboard:   http://localhost:8761"
echo "  - Config Server:      http://localhost:8888/actuator/health"
echo ""
echo "To stop cleanly without deleting database data: docker compose down"
