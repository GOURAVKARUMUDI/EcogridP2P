#cloud-config
package_update: true
packages:
  - ca-certificates
  - curl
  - gnupg
  - git
  - certbot

runcmd:
  - |
    set -euo pipefail
    # Format and mount dedicated Azure persistent data disk (LUN 0) at /mnt/ecogrid-data
    DATA_DEV="/dev/disk/azure/scsi1/lun0"
    for i in $(seq 1 30); do [ -b "$DATA_DEV" ] && break; sleep 2; done
    if [ -b "$DATA_DEV" ]; then
      if ! blkid "$DATA_DEV" >/dev/null 2>&1; then
        mkfs.ext4 -F "$DATA_DEV"
      fi
      mkdir -p /mnt/ecogrid-data
      grep -q "/mnt/ecogrid-data" /etc/fstab || echo "$DATA_DEV /mnt/ecogrid-data ext4 defaults,nofail 0 2" >> /etc/fstab
      mount -a
      mkdir -p /mnt/ecogrid-data/docker /mnt/ecogrid-data/backups
      mkdir -p /etc/docker
      echo '{"data-root": "/mnt/ecogrid-data/docker"}' > /etc/docker/daemon.json
    fi
  - |
    set -euo pipefail
    # Install Docker CE + Docker Compose v2 plugin
    install -m 0755 -d /etc/apt/keyrings
    curl -fsSL https://download.docker.com/linux/ubuntu/gpg | gpg --dearmor -o /etc/apt/keyrings/docker.gpg
    chmod a+r /etc/apt/keyrings/docker.gpg
    echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.gpg] https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo "$VERSION_CODENAME") stable" > /etc/apt/sources.list.d/docker.list
    apt-get update -y
    apt-get install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
    systemctl enable docker
    systemctl start docker
    usermod -aG docker ${admin_username} || true
  - |
    set -euo pipefail
    mkdir -p /opt/ecogrid
    chown ${admin_username}:${admin_username} /opt/ecogrid
    if [ ! -d /opt/ecogrid/.git ]; then
      sudo -u ${admin_username} git clone --branch "${git_branch}" "${git_repo_url}" /opt/ecogrid || true
    fi
    touch /var/log/ecogrid-cloud-init-done
