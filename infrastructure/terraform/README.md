# EcoGrid P2P — Google Cloud Platform (GCP) Terraform Infrastructure

Provisions a single-host Compute Engine deployment for all 10 EcoGrid containers (`compose.prod.yaml`) within Google Cloud Free Trial credits (\$300 USD / 90 days) with zero personal spend.

## Provisioned Resources
- **APIs (`apis.tf`):** `compute.googleapis.com`, `iap.googleapis.com`
- **Network (`network.tf`):** Custom VPC (`ecogrid-p2p-vpc`), subnet (`10.10.0.0/24`, `asia-south1`), regional static IPv4 (`ecogrid-p2p-ip`)
- **Firewall (`firewall.tf`):** Public ingress ONLY on TCP `80` and `443`; SSH `22` restricted to Google IAP (`35.235.240.0/20`). PostgreSQL (`5432`), Eureka (`8761`), Config Server (`8888`), and microservice ports (`8080-8084`) are never exposed externally.
- **Compute (`compute.tf`):** `e2-standard-2` (2 vCPU, 8 GiB RAM, AMD64, Ubuntu 24.04 LTS, Shielded VM, 35 GB `pd-balanced` persistent disk) with Docker CE + Compose v2 + Certbot startup bootstrap.

## Estimated Monthly GCP Cost (`asia-south1` Mumbai, On-Demand, 24x7)
Empirically measured container memory under workload is **~3.04 GiB** (+ ~0.65 GiB OS/Docker = ~3.69 GiB), so `e2-standard-2` (8 GiB RAM) provides **~4.3 GiB (~54%) safety headroom**.

| Resource | Specification | Estimated Monthly Cost (USD) |
| --- | --- | ---: |
| Compute Engine | `e2-standard-2` (2 vCPU, 8 GiB RAM) in `asia-south1` (~$0.0778/hr × 730 hrs) | ~\$56.79 |
| Persistent Disk | 35 GB `pd-balanced` (~$0.11/GB-month) | ~\$3.85 |
| External IPv4 | 1 in-use static IPv4 (~$0.005/hr × 730 hrs) | ~\$3.65 |
| Egress | ~10 GB outbound (covered by credits) | ~\$1.20 |
| **Total Estimate** | **24/7 continuous (covered by \$300 GCP trial credits)** | **~\$65.49 / month** |

> **Credit Preservation:** Stopping the VM between demo sessions reduces compute cost to \$0 (only ~\$7.50/month for disk + IP), and `terraform destroy` brings ongoing charges to \$0.00.

## Commands
```bash
cd infrastructure/terraform/gcp
cp terraform.tfvars.example terraform.tfvars
# Set project_id in terraform.tfvars (never commit terraform.tfvars or *.tfstate)

terraform fmt -recursive
terraform init
terraform validate
terraform plan -out=tfplan
# Review plan and obtain explicit approval before running:
terraform apply tfplan
```

## Teardown
```bash
cd infrastructure/terraform/gcp
terraform destroy
```
