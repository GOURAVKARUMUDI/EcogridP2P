#!/usr/bin/env bash
cd "$(dirname "${BASH_SOURCE[0]}")"
echo "=== lsof -i :8761 ==="
lsof -i :8761
echo
echo "=== ps for those pids (with full command line) ==="
for p in $(lsof -ti :8761); do
  ps -p "$p" -o pid,ppid,command
done
echo
echo "=== is it our just-started eureka-server (pid 20129) or something else? ==="
ps -p 20129 -o pid,ppid,command 2>&1
read -n 1 -s -r -p "Press any key to close..."
