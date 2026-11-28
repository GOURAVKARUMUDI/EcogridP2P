#!/usr/bin/env bash
set -euo pipefail

# Bootstrap EcoGrid P2P single-host Docker Compose runtime on Amazon Linux 2023.
dnf update -y
dnf install -y docker git

systemctl enable docker
systemctl start docker
usermod -aG docker ec2-user || true

# Install Docker Compose v2 plugin
mkdir -p /usr/local/lib/docker/cli-plugins
ARCH="$(uname -m)"
curl -SL "https://github.com/docker/compose/releases/latest/download/docker-compose-linux-$${ARCH}" \
  -o /usr/local/lib/docker/cli-plugins/docker-compose
chmod +x /usr/local/lib/docker/cli-plugins/docker-compose

# Clone EcoGrid repository into /opt/ecogrid (operator creates /opt/ecogrid/.env with real secrets)
mkdir -p /opt/ecogrid
if [ ! -d /opt/ecogrid/.git ]; then
  git clone --branch "${git_branch}" "${git_repo_url}" /opt/ecogrid
fi

echo "EcoGrid host bootstrap complete. Create /opt/ecogrid/.env and run: docker compose -f compose.prod.yaml up -d --build"
