# EcoGrid P2P — Microsoft Azure Deployment

**Live URL:** https://ecogrid-p2p-gourav.southindia.cloudapp.azure.com
**Status (verified 29 Nov 2026):** deployed, all 10 containers healthy, trusted Let's Encrypt TLS, live test suites run against the public URL (see [TEST_RESULTS.md](TEST_RESULTS.md)).

Everything below describes what is actually running, not a proposal.

## 1. Architecture

```mermaid
flowchart LR
    U[Browser] -- "HTTPS 443 / HTTP 80 → 301" --> PIP["Static Public IP 20.219.110.32<br/>ecogrid-p2p-gourav.southindia.cloudapp.azure.com"]
    subgraph Azure["Azure · South India · ecogrid-p2p-rg"]
      PIP --> NSG["NSG: 80, 443 from Internet<br/>22 from admin /32 only"]
      NSG --> VM["ecogrid-p2p-vm · Standard_D2as_v5<br/>2 vCPU · 8 GiB · Ubuntu 24.04 · Trusted Launch"]
      subgraph Docker["Docker Compose · internal bridge network (no other host ports)"]
        RP[Nginx reverse proxy :80/:443] --> FE[React frontend]
        RP --> GW[API Gateway]
        GW --> PS[Prosumer] & MS[Matching + Smart Optimizer] & TS[Telemetry] & SS[Settlement]
        PS & MS & TS & SS --> PG[(PostgreSQL 16)]
        GW & PS & MS & TS & SS -.-> EU[Eureka] & CS[Config Server]
        CB[certbot · one-shot] -.ACME webroot.-> RP
      end
      VM --- OS[(OS disk 32 GiB StandardSSD)]
      VM --- DD[("Data disk 32 GiB StandardSSD<br/>/mnt/ecogrid-data: pgdata volume, secrets, TLS, backups")]
    end
```

## 2. Infrastructure as Code (`infrastructure/terraform/`, AzureRM provider 4.81.0, Terraform 1.17.2)

| Terraform resource | Azure resource | Notes |
|---|---|---|
| `azurerm_resource_group.ecogrid` | `ecogrid-p2p-rg` | South India; tags Project=EcoGrid, Environment=Production, Phase=Phase3, ManagedBy=Terraform |
| `azurerm_virtual_network.ecogrid` | `ecogrid-p2p-vnet` | 10.20.0.0/16 |
| `azurerm_subnet.public` | `ecogrid-p2p-subnet` | 10.20.1.0/24 |
| `azurerm_network_security_group.ecogrid` | `ecogrid-p2p-nsg` | Allow 80, 443 (Internet); 22 only from the admin IP /32; Azure default DenyAllInBound for everything else |
| `azurerm_public_ip.ecogrid` | `ecogrid-p2p-pip` | Static, Standard SKU, DNS label `ecogrid-p2p-gourav` (free Azure hostname) |
| `azurerm_network_interface.ecogrid` (+ NSG association) | `ecogrid-p2p-nic` | |
| `azurerm_linux_virtual_machine.ecogrid` | `ecogrid-p2p-vm` | Standard_D2as_v5, Ubuntu 24.04 LTS Gen2, SSH key only (password auth disabled), Secure Boot + vTPM |
| `azurerm_managed_disk.data` (+ attachment, LUN 0) | `ecogrid-p2p-data-disk` | 32 GiB StandardSSD, lifecycle independent of the VM |

`terraform apply` result: **10 added, 0 changed, 0 destroyed** (102 s).

Why South India / D2as_v5: the subscription is an Azure **Free Trial**. `az vm list-skus` showed no unrestricted 2 vCPU / 8 GiB size in Central India and no B-series in either Indian region; South India offers D2as_v5 (cheapest suitable). Measured stack peak was ~3.2 GiB, so 8 GiB leaves room for the OS, Docker and on-host image builds.

State (`terraform.tfstate`), `terraform.tfvars` and saved plans are git-ignored. The provider lock file is committed.

### First-boot initialisation (`cloud-init.yaml.tpl`, no secrets)
1. Waits up to 15 min for the data disk (Terraform attaches it *after* the VM exists), formats it **only if it has no filesystem**, mounts it by UUID at `/mnt/ecogrid-data` (`nofail`).
2. Docker `data-root` on the data disk, `RequiresMountsFor=/mnt/ecogrid-data` so Docker can never start on an unmounted directory, json-file log rotation (10 MB × 5).
3. Docker CE, Compose and Buildx plugins from Docker's apt repository; 2 GiB swap.
4. Clones `phase3_master_implementation` to `/mnt/ecogrid-data/ecogrid` (symlinked `/opt/ecogrid`).

Note: Docker 29 keeps image layers in containerd's store on the OS disk; the **database volume `ecogrid_pgdata` is on the data disk** (verified with `docker volume inspect`).

## 3. Application deployment (`scripts/deploy/azure_deploy.sh <fqdn>`, run on the VM)
1. Generates production secrets once into `/opt/ecogrid/.env` (mode 600; JWT secret, DB, Config Server and internal-service passwords). They never leave the VM and are not in Terraform, cloud-init, Git or images.
2. Creates a short-lived self-signed placeholder certificate so nginx always starts.
3. `docker compose -f compose.prod.yaml up -d --build --wait` (images built on the VM from the cloned commit; no registry needed).
4. Requests a Let's Encrypt certificate via HTTP-01 webroot (certbot container) and switches nginx to it.
5. Installs systemd timers: certificate renewal (twice daily, nginx hot reload) and nightly `pg_dump` backup.

Re-running the script is safe: it never removes volumes and keeps existing secrets and certificates.

## 4. HTTPS
- Certificate: Let's Encrypt (`CN=ecogrid-p2p-gourav.southindia.cloudapp.azure.com`, issuer YE1), valid 28 Nov 2026 – 26 Feb 2027, auto-renewed by `ecogrid-cert-renew.timer`.
- HTTP (80) only serves the ACME challenge and `/healthz`; everything else 301-redirects to HTTPS.
- TLS 1.2/1.3, HSTS, `X-Frame-Options: DENY`, `nosniff`, `Referrer-Policy`, `Permissions-Policy`.
- Same-origin routing: `/` → React SPA, `/api/**`, `/swagger-ui/**`, `/v3/api-docs` → API Gateway. Only `/actuator/health` is public; other actuator paths return 404.

## 5. Operations

```bash
# SSH (only from the IP in terraform.tfvars allowed_ssh_cidr)
ssh -i ~/.ssh/ecogrid_azure_ed25519 azureuser@ecogrid-p2p-gourav.southindia.cloudapp.azure.com
```

```bash
# On the VM
cd /opt/ecogrid
docker compose -f compose.prod.yaml ps                 # health
docker compose -f compose.prod.yaml logs -f api-gateway
docker compose -f compose.prod.yaml restart <service>
bash scripts/deploy/backup_db.sh                       # manual backup -> /opt/ecogrid/backups
git pull --ff-only && bash scripts/deploy/azure_deploy.sh ecogrid-p2p-gourav.southindia.cloudapp.azure.com   # update
```

Restore a backup (overwrites current data, stop the app services first):

```bash
gunzip -c backups/<file>.sql.gz | docker compose -f compose.prod.yaml exec -T postgres psql -U ecogrid -d postgres
```

The stack starts automatically after a VM reboot (verified: public URL healthy 137 s after `systemctl reboot`, data unchanged).

### Start / stop the VM (from the Mac)

```bash
az vm deallocate -g ecogrid-p2p-rg -n ecogrid-p2p-vm   # stops compute billing
az vm start      -g ecogrid-p2p-rg -n ecogrid-p2p-vm
```

Deallocating stops the VM charge only. The two managed disks and the static public IP keep billing (≈ $0.21/day). The IP and hostname are kept because the IP is static.

## 6. Cost (Azure retail prices, South India, USD, checked 29 Nov 2026)

| Item | Unit price | Per day | Per month (730 h) |
|---|---|---|---|
| VM Standard_D2as_v5 (Linux) | $0.121/h | $2.90 | $88.33 |
| OS disk E4 StandardSSD 32 GiB | $2.40/mo | $0.08 | $2.40 |
| Data disk E4 StandardSSD 32 GiB | $2.40/mo | $0.08 | $2.40 |
| Static Standard public IPv4 | $0.005/h | $0.12 | $3.65 |
| Egress | first 100 GB/month free | ~0 | ~0 |
| **Total** | **≈ $0.133/h** | **≈ $3.17** | **≈ $96.80** |

Subscription: Azure **Free Trial** with the **spending limit On**, so usage beyond the promotional credit disables the subscription instead of charging a card. Free Trial credit normally expires 30 days after sign-up; check *Cost Management + Billing → Credits* in the portal for the exact balance and end date (not readable from the CLI for this offer).

## 7. Clean-up after the review

```bash
cd infrastructure/terraform
terraform plan -destroy          # review: should list only the 10 EcoGrid resources
terraform destroy                # deletes VM, disks (including the database), IP, network, resource group
```

Take a backup first if the data must be kept (`scp` the newest file from `/opt/ecogrid/backups`). Destruction is irreversible and is intentionally not automated.
