# EcoGrid P2P — Microsoft Azure Terraform Infrastructure

Provisions a single-host Ubuntu 24.04 LTS Azure Linux Virtual Machine running all 10 EcoGrid Docker containers (`compose.prod.yaml`) within Microsoft Azure \$200 promotional credits.

## Provisioned Resources
- **Resource Group (`resource_group.tf`):** `ecogrid-p2p-rg`
- **Networking (`network.tf`):** VNet (`10.20.0.0/16`), Subnet (`10.20.1.0/24`), Standard Static Public IP with built-in Azure DNS (`<dns_label>.<location>.cloudapp.azure.com`), NIC + NSG association
- **Security (`security.tf`):** NSG exposing ONLY TCP `80` (HTTP), TCP `443` (HTTPS), and restricted TCP `22` (SSH from `allowed_ssh_cidr` only). PostgreSQL (`5432`), Eureka (`8761`), Config Server (`8888`), and microservice ports (`8080-8084`) remain strictly private.
- **Persistent Storage (`storage.tf`):** Dedicated 32 GiB `StandardSSD_LRS` managed data disk mounted at `/mnt/ecogrid-data` backing Docker volumes (`pgdata`) and PostgreSQL backups.
- **Compute (`compute.tf`, `cloud-init.yaml.tpl`):** `Standard_B2ms` (2 vCPU, 8 GiB RAM, AMD64) with key-only SSH, Docker CE + Compose v2, Certbot, and EcoGrid repo bootstrap.

## Estimated Monthly Azure Cost (`centralindia`, On-Demand, 24x7)
Empirically measured container memory under workload is **~3.04 GiB** (+ ~0.65 GiB OS/Docker = ~3.69 GiB), so **`Standard_B2ms` (8 GiB RAM)** provides **~4.3 GiB (~54%) safety headroom**:

| Resource | Specification | Est. Hourly | Est. Monthly (730h) |
| --- | --- | ---: | ---: |
| Linux VM | `Standard_B2ms` (2 vCPU, 8 GiB RAM) | ~\$0.0832 | ~\$60.74 |
| OS Disk | 32 GiB `StandardSSD_LRS` (E4) | — | ~\$2.40 |
| Data Disk | 32 GiB `StandardSSD_LRS` (E4) | — | ~\$2.40 |
| Static Public IP | Standard SKU IPv4 + Free Azure DNS | ~\$0.005 | ~\$3.65 |
| Outbound Egress | ~10 GB/month (first 100 GB free) | — | \$0.00 |
| **Total Estimate** | **Covered by \$200 Azure Credits (₹0 personal spend)** | **~\$0.095** | **~\$69.19 / month** |

> Deallocating the VM (`az vm deallocate`) between demo sessions drops compute cost to \$0 (only ~\$8.45/mo for disks + IP); `terraform destroy` brings ongoing credit usage to \$0.00.
