#!/usr/bin/env bash

# EcoGrid P2P Microservices Shutdown Script (Phase 2)
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PID_FILE="$ROOT_DIR/.service_pids"

echo "=========================================================="
echo " Stopping EcoGrid P2P Microservices Architecture"
echo "=========================================================="

if [ -f "$PID_FILE" ]; then
    while read -r PID; do
        if [ -n "$PID" ] && kill -0 "$PID" 2>/dev/null; then
            echo "--> Gracefully stopping process $PID..."
            kill "$PID" 2>/dev/null || true
        fi
    done < "$PID_FILE"
    sleep 2
    rm -f "$PID_FILE"
fi

# Fallback: check standard ports and release if needed (including Config Server 8888 and LB replica 8093)
PORTS=(8888 8761 8080 8081 8082 8083 8084 8093)
for PORT in "${PORTS[@]}"; do
    PID=$(lsof -ti :"$PORT" 2>/dev/null || true)
    if [ -n "$PID" ]; then
        echo "--> Freeing lingering process $PID on port $PORT..."
        kill -9 "$PID" 2>/dev/null || true
    fi
done

echo "[OK] All EcoGrid microservices stopped."
