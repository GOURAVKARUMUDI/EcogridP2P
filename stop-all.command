#!/usr/bin/env bash
cd "$(dirname "${BASH_SOURCE[0]}")"
bash scripts/stop_services.sh

if [ -f .service_pids ]; then
  while read -r PID; do
    if [ -n "$PID" ] && kill -0 "$PID" 2>/dev/null; then
      echo "--> Killing process $PID (frontend or leftover)..."
      kill "$PID" 2>/dev/null || true
    fi
  done < .service_pids
  rm -f .service_pids
fi

# Fallback: free the frontend dev server port too
for PORT in 5173 3000; do
  PID=$(lsof -ti :"$PORT" 2>/dev/null || true)
  if [ -n "$PID" ]; then
    echo "--> Freeing lingering process $PID on port $PORT..."
    kill -9 "$PID" 2>/dev/null || true
  fi
done

echo "[OK] Everything stopped."
read -n 1 -s -r -p "Press any key to close this window..."
