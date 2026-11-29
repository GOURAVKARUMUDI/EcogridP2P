#cloud-config
# EcoGrid P2P — Azure VM first-boot initialisation (Ubuntu 24.04 LTS, x86_64).
# Contains NO secrets: production secrets are generated on the VM by scripts/deploy/azure_deploy.sh.
#
#  1. Waits for the managed data disk (LUN 0). Terraform attaches it in a separate step AFTER the VM
#     is created, so the disk may appear a minute or two after first boot.
#  2. Formats it ONLY if it has no filesystem (never reformats existing data), mounts it by UUID.
#  3. Docker data-root on the data disk; docker.service RequiresMountsFor the mount, so Docker can
#     never start against an empty, unmounted directory.
#  4. Docker CE + Compose + Buildx from Docker's official apt repo, json-file log rotation, 2 GiB swap.
#  5. Clones the deployment branch to /mnt/ecogrid-data/ecogrid (symlinked as /opt/ecogrid).

package_update: true
packages:
  - ca-certificates
  - curl
  - gnupg
  - git
  - openssl

write_files:
  - path: /etc/docker/daemon.json
    permissions: "0644"
    content: |
      {
        "data-root": "/mnt/ecogrid-data/docker",
        "log-driver": "json-file",
        "log-opts": { "max-size": "10m", "max-file": "5" }
      }
  - path: /etc/systemd/system/docker.service.d/10-require-data-disk.conf
    permissions: "0644"
    content: |
      [Unit]
      RequiresMountsFor=/mnt/ecogrid-data
  - path: /usr/local/sbin/ecogrid-mount-data-disk
    permissions: "0755"
    content: |
      #!/usr/bin/env bash
      set -euo pipefail
      DEV=/dev/disk/azure/scsi1/lun0
      MNT=/mnt/ecogrid-data
      for _ in $(seq 1 180); do [ -b "$DEV" ] && break; sleep 5; done   # up to 15 minutes
      [ -b "$DEV" ] || { echo "data disk $DEV never appeared" >&2; exit 1; }
      DEV="$(readlink -f "$DEV")"
      if ! blkid -o value -s TYPE "$DEV" >/dev/null 2>&1; then
        echo "no filesystem on $DEV: creating ext4 (first use)"
        mkfs.ext4 -q -L ecogrid-data "$DEV"
      else
        echo "existing filesystem on $DEV: keeping data"
      fi
      UUID="$(blkid -o value -s UUID "$DEV")"
      mkdir -p "$MNT"
      grep -q "UUID=$UUID" /etc/fstab || echo "UUID=$UUID $MNT ext4 defaults,nofail,x-systemd.device-timeout=60 0 2" >> /etc/fstab
      systemctl daemon-reload
      mountpoint -q "$MNT" || mount "$MNT"
      mkdir -p "$MNT/docker" "$MNT/ecogrid" "$MNT/backups"

runcmd:
  - [bash, -c, "/usr/local/sbin/ecogrid-mount-data-disk 2>&1 | tee -a /var/log/ecogrid-init.log"]
  - - bash
    - -c
    - |
      set -euo pipefail
      if [ ! -f /swapfile ]; then
        fallocate -l 2G /swapfile && chmod 600 /swapfile && mkswap /swapfile
        echo '/swapfile none swap sw 0 0' >> /etc/fstab
      fi
      swapon -a || true
  - - bash
    - -c
    - |
      set -euo pipefail
      install -m 0755 -d /etc/apt/keyrings
      curl -fsSL https://download.docker.com/linux/ubuntu/gpg | gpg --dearmor --yes -o /etc/apt/keyrings/docker.gpg
      chmod a+r /etc/apt/keyrings/docker.gpg
      echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.gpg] https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo "$VERSION_CODENAME") stable" > /etc/apt/sources.list.d/docker.list
      apt-get update -y
      DEBIAN_FRONTEND=noninteractive apt-get install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
      systemctl daemon-reload
      systemctl enable --now docker
      usermod -aG docker ${admin_username}
  - - bash
    - -c
    - |
      set -euo pipefail
      chown ${admin_username}:${admin_username} /mnt/ecogrid-data/ecogrid /mnt/ecogrid-data/backups
      ln -sfn /mnt/ecogrid-data/ecogrid /opt/ecogrid
      if [ ! -d /mnt/ecogrid-data/ecogrid/.git ]; then
        sudo -u ${admin_username} git clone --branch "${git_branch}" "${git_repo_url}" /mnt/ecogrid-data/ecogrid
      fi
      touch /var/log/ecogrid-cloud-init-done
