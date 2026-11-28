#!/usr/bin/env bash
set -euo pipefail

# Bootstrap EcoGrid P2P Docker Compose runtime on Ubuntu 24.04 LTS (AMD64).
if ! command -v docker >/dev/null 2>&1; then
  apt-get update -y
  apt-get install -y ca-certificates curl gnupg git certbot
  install -m 0755 -d /etc/apt/keyrings
  curl -fsSL https://download.docker.com/linux/ubuntu/gpg | gpg --dearmor -o /etc/apt/keyrings/docker.gpg
  chmod a+r /etc/apt/keyrings/docker.gpg
  echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.gpg] https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo "$VERSION_CODENAME") stable" \
    > /etc/apt/sources.list.d/docker.list
  apt-get update -y
  apt-get install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
  systemctl enable docker
  systemctl start docker
fi

mkdir -p /opt/ecogrid
if [ ! -d /opt/ecogrid/.git ]; then
  git clone --branch "${git_branch}" "${git_repo_url}" /opt/ecogrid || true
fi

touch /var/log/ecogrid-bootstrap-done
