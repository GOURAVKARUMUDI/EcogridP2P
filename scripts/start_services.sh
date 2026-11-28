#!/usr/bin/env bash
set -euo pipefail

# EcoGrid P2P Microservices Startup Script (Phase 2 — includes Config Server)
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

mkdir -p logs
PID_FILE="$ROOT_DIR/.service_pids"
: > "$PID_FILE"

wait_for_health() {
    local name="$1"
    local port="$2"
    local max_wait="${3:-45}"
    echo "    Waiting for ${name} to become healthy on port ${port}..."
    for ((i=1; i<=max_wait; i++)); do
        if curl -fsS "http://localhost:${port}/actuator/health" 2>/dev/null | grep -q '"status":"UP"'; then
            echo "    [OK] ${name} (${port}) is UP!"
            return 0
        fi
        sleep 1
    done
    echo "    [ERROR] ${name} (${port}) did not report UP within ${max_wait}s. Check logs/${name}.log"
    return 1
}

echo "=========================================================="
echo " Starting EcoGrid P2P Microservices Architecture (Phase 2)"
echo "=========================================================="

# Check PostgreSQL connectivity on port 5432 or 5433
PG_5432_UP=0
PG_5433_UP=0
nc -z localhost 5432 2>/dev/null && PG_5432_UP=1 || true
nc -z localhost 5433 2>/dev/null && PG_5433_UP=1 || true

if [ -n "${DB_PORT:-}" ]; then
    PG_PORT="$DB_PORT"
elif [ "$PG_5432_UP" -eq 1 ]; then
    PG_PORT=5432
elif [ "$PG_5433_UP" -eq 1 ]; then
    PG_PORT=5433
else
    PG_PORT=5432
fi
export DB_PORT="$PG_PORT"
echo "--> Checking PostgreSQL connection on localhost:${PG_PORT}..."
if nc -z localhost "$PG_PORT" 2>/dev/null; then
    echo "    [OK] PostgreSQL detected on port ${PG_PORT}."
else
    echo "    [WARN] PostgreSQL not responding on port ${PG_PORT}."
fi

# 1. Start Spring Cloud Config Server (Port 8888) FIRST (zero circular dependency)
echo "--> Starting config-server (8888)..."
nohup java -jar config-server/target/config-server-1.0.0.jar > logs/config-server.log 2>&1 &
CONFIG_PID=$!
disown
echo "$CONFIG_PID" >> "$PID_FILE"
echo "    config-server started with PID $CONFIG_PID"
wait_for_health "config-server" 8888 45

# 2. Start Eureka Discovery Server (Port 8761)
echo "--> Starting eureka-server (8761)..."
nohup java -jar eureka-server/target/eureka-server-1.0.0.jar > logs/eureka-server.log 2>&1 &
EUREKA_PID=$!
disown
echo "$EUREKA_PID" >> "$PID_FILE"
echo "    eureka-server started with PID $EUREKA_PID"
wait_for_health "eureka-server" 8761 45

# 3. Start Business Microservices & API Gateway (pulling centralized config from 8888)
SERVICES=("prosumer-service:8081" "telemetry-service:8082" "matching-service:8083" "settlement-service:8084" "api-gateway:8080")

for S_SPEC in "${SERVICES[@]}"; do
    NAME="${S_SPEC%%:*}"
    PORT="${S_SPEC##*:}"
    echo "--> Starting ${NAME} (${PORT})..."
    nohup java -jar "${NAME}/target/${NAME}-1.0.0.jar" > "logs/${NAME}.log" 2>&1 &
    PID=$!
    disown
    echo "$PID" >> "$PID_FILE"
    echo "    ${NAME} started with PID $PID"
done

for S_SPEC in "${SERVICES[@]}"; do
    NAME="${S_SPEC%%:*}"
    PORT="${S_SPEC##*:}"
    wait_for_health "$NAME" "$PORT" 60
done

echo ""
echo "=========================================================="
echo " All EcoGrid Phase 2 services are UP and healthy!"
echo " PIDs recorded in: $PID_FILE"
echo " Logs directory: $ROOT_DIR/logs/"
echo " Endpoints:"
echo "   - Config Server:      http://localhost:8888/actuator/health"
echo "   - Eureka Dashboard:   http://localhost:8761"
echo "   - API Gateway:        http://localhost:8080"
echo "   - Swagger UI (all):   http://localhost:8080/swagger-ui.html"
echo "   - Prosumer Service:   http://localhost:8081"
echo "   - Telemetry Service:  http://localhost:8082"
echo "   - Matching Service:   http://localhost:8083"
echo "   - Settlement Service: http://localhost:8084"
echo "=========================================================="
