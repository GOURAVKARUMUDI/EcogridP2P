#!/usr/bin/env bash
set -e
cd "$(dirname "${BASH_SOURCE[0]}")"

if ! command -v mvn >/dev/null 2>&1; then
  if [ -x /opt/homebrew/bin/mvn ]; then export PATH="/opt/homebrew/bin:$PATH"; fi
fi
if ! command -v mvn >/dev/null 2>&1; then
  echo "ERROR: 'mvn' not found on PATH. Install Maven or build the modules from Eclipse first, then re-run this script."
  read -n 1 -s -r -p "Press any key to close..."
  exit 1
fi

echo "=========================================================="
echo " Building all EcoGrid services (mvn clean package -DskipTests)"
echo "=========================================================="
mvn -q clean package -DskipTests

echo "=========================================================="
echo " Starting backend microservices"
echo "=========================================================="
bash scripts/start_services.sh

echo "=========================================================="
echo " Starting frontend (ecogrid-frontend)"
echo "=========================================================="
mkdir -p logs
cd ecogrid-frontend
if [ ! -d node_modules ]; then
  echo "--> Installing frontend dependencies (first run only)..."
  npm install
fi
nohup npm run dev > ../logs/frontend.log 2>&1 &
FRONTEND_PID=$!
disown
echo "$FRONTEND_PID" >> ../.service_pids
echo "    frontend dev server started with PID $FRONTEND_PID"
cd ..

echo ""
echo "=========================================================="
echo " All services + frontend are launching in the background."
echo " This Terminal window can be closed - they keep running."
echo ""
echo "   Config Server:       http://localhost:8888/actuator/health"
echo "   Eureka Dashboard:    http://localhost:8761"
echo "   API Gateway:         http://localhost:8080"
echo "   Prosumer Service:    http://localhost:8081"
echo "   Telemetry Service:   http://localhost:8082"
echo "   Matching Service:    http://localhost:8083"
echo "   Settlement Service:  http://localhost:8084"
echo "   Frontend:            see logs/frontend.log for the exact URL (usually http://localhost:5173)"
echo ""
echo " Logs directory: $(pwd)/logs/"
echo " To stop everything, double-click stop-all.command"
echo "=========================================================="
read -n 1 -s -r -p "Press any key to close this window..."
