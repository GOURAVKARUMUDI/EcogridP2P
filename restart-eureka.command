#!/usr/bin/env bash
cd "$(dirname "${BASH_SOURCE[0]}")"

echo "=== Killing stale eureka-server (PID 552, launched from Eclipse) ==="
kill -9 552 2>/dev/null || echo "(already gone)"
sleep 2

echo "=== Starting fresh eureka-server from the rebuilt jar ==="
mkdir -p logs
nohup java -jar eureka-server/target/eureka-server-1.0.0.jar > logs/eureka-server.log 2>&1 &
EUREKA_PID=$!
disown
echo "$EUREKA_PID" >> .service_pids
echo "    eureka-server restarted with PID $EUREKA_PID"

echo "    Waiting for it to become healthy..."
for i in {1..30}; do
  if curl -s http://localhost:8761/actuator/health | grep -q "UP"; then
    echo "    [OK] Eureka Server is UP!"
    break
  fi
  sleep 1
done

echo "Done. The other 5 services will auto re-register with the new instance within ~30s."
read -n 1 -s -r -p "Press any key to close..."
