#!/usr/bin/env bash
set -e

# EcoGrid P2P Microservices Startup Script
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

mkdir -p logs
PID_FILE="$ROOT_DIR/.service_pids"
> "$PID_FILE"

echo "=========================================================="
echo " Starting EcoGrid P2P Microservices Architecture"
echo "=========================================================="

# Check PostgreSQL connectivity on port 5432 or 5433
if nc -z localhost 5432 2>/dev/null; then
    PG_PORT=5432
elif nc -z localhost 5433 2>/dev/null; then
    PG_PORT=5433
else
    PG_PORT="${DB_PORT:-5432}"
fi
export DB_PORT="$PG_PORT"
echo "--> Checking PostgreSQL connection on localhost:${PG_PORT}..."
if nc -z localhost "$PG_PORT" 2>/dev/null; then
    echo "    [OK] PostgreSQL detected on port ${PG_PORT}."
else
    echo "    [WARN] PostgreSQL not responding on port ${PG_PORT}."
    echo "    Ensure PostgreSQL 16 is running on port ${PG_PORT}."
fi

# 1. Start Eureka Server (Port 8761)
echo "--> Starting eureka-server (8761)..."
nohup java -jar eureka-server/target/eureka-server-1.0.0.jar > logs/eureka-server.log 2>&1 &
EUREKA_PID=$!
disown
echo "$EUREKA_PID" >> "$PID_FILE"
echo "    eureka-server started with PID $EUREKA_PID"

echo "    Waiting for Eureka Server to become healthy on port 8761..."
for i in {1..30}; do
    if curl -s http://localhost:8761/actuator/health | grep -q "UP"; then
        echo "    [OK] Eureka Server is UP!"
        break
    fi
    sleep 1
done

# 2. Start Business Microservices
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

echo ""
echo "=========================================================="
echo " All services launched in background!"
echo " PIDs recorded in: $PID_FILE"
echo " Logs directory: $ROOT_DIR/logs/"
echo " Endpoints:"
echo "   - Eureka Dashboard:   http://localhost:8761"
echo "   - API Gateway:        http://localhost:8080"
echo "   - Prosumer Service:   http://localhost:8081"
echo "   - Telemetry Service:  http://localhost:8082"
echo "   - Matching Service:   http://localhost:8083"
echo "   - Settlement Service: http://localhost:8084"
echo "=========================================================="
