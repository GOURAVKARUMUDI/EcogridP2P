# EcoGrid P2P — Phase 3 Google Cloud Deployment Guide

**Cloud Provider:** Google Cloud Platform (GCP — exclusive)  
**Infrastructure as Code:** `infrastructure/terraform/`  
**Production Container Stack:** `compose.prod.yaml` + `docker/nginx/prod.conf`

---

## 1. Architecture Summary

- **Single-Host Microservices Deployment:** One Compute Engine **`e2-standard-2`** VM (2 vCPU, 8 GiB RAM, AMD64 Ubuntu 24.04 LTS, Shielded VM) in **`asia-south1` (Mumbai)** hosting all 10 EcoGrid containers via `compose.prod.yaml`.
- **Public Exposure:** Only TCP `80` and `443` on the Nginx reverse proxy (`ecogrid-reverse-proxy`) via a regional static IPv4 (`ecogrid-p2p-ip`).
- **Private Internal Network:** `postgres`, `config-server`, `eureka-server`, `prosumer-service`, `telemetry-service`, `matching-service`, `settlement-service`, `api-gateway`, and `ecogrid-frontend` run exclusively on the internal Docker bridge (`ecogrid-internal`) with zero host ports published.
- **Administrative Access:** Keyless SSH via Google Cloud Identity-Aware Proxy (`35.235.240.0/20`) + OS Login (`enable-oslogin = TRUE`). No public port 22 (`0.0.0.0/0`).
- **Persistence:** 35 GB `pd-balanced` persistent disk backing Docker volume `pgdata`.

---

## 2. Estimated Monthly GCP Cost (`asia-south1` Mumbai, On-Demand, 24x7)

| Resource | Specification | Estimated Monthly Cost (USD) |
| --- | --- | ---: |
| Compute Engine | `e2-standard-2` (2 vCPU, 8 GiB RAM, ~\$0.0778/hr × 730 hrs) | ~\$56.79 |
| Persistent Disk | 35 GB `pd-balanced` (~\$0.11/GB-month) | ~\$3.85 |
| Static External IPv4 | 1 in-use IPv4 (~\$0.005/hr × 730 hrs) | ~\$3.65 |
| Network Egress | ~10 GB/month | ~\$1.20 |
| **Total Estimate** | **24/7 continuous (covered by \$300 GCP trial credits)** | **~\$65.49 / month** |

> Stopping the VM between evaluation sessions cuts compute cost to \$0 (only ~\$7.50/mo for disk + IP); `terraform destroy` reduces ongoing charges to \$0.00.

---

## 3. Step-by-Step Deployment Procedure

### Step 1: Authenticate & Verify Trial Credits
```bash
gcloud auth login
gcloud auth application-default login
gcloud projects list
gcloud billing accounts list
```

### Step 2: Provision GCP Infrastructure with Terraform
```bash
cd infrastructure/terraform
cp terraform.tfvars.example terraform.tfvars
# Set project_id in terraform.tfvars (never commit terraform.tfvars or *.tfstate)
terraform fmt -recursive
terraform init
terraform validate
terraform plan -out=tfplan
# Review plan and obtain explicit approval before running:
terraform apply tfplan
```

### Step 3: Connect via IAP SSH & Configure Production Secrets
```bash
gcloud compute ssh ecogrid-p2p-vm --zone=asia-south1-a --project=<PROJECT_ID> --tunnel-through-iap
cd /opt/ecogrid
cp .env.example .env && chmod 600 .env
# Populate strong DB_PASSWORD, CONFIG_SERVER_PASSWORD, JWT_SECRET (>=32B), INTERNAL_SERVICE_TOKEN (>=24B), CORS_ALLOWED_ORIGINS
docker compose -f compose.prod.yaml up -d --build --wait
docker compose -f compose.prod.yaml ps
```

### Step 4: Configure Zero-Cost Trusted HTTPS (`nip.io` + Let's Encrypt)
Use the Terraform output `free_https_hostname` (`ecogrid-<ip-dashes>.nip.io`), obtain a free Let's Encrypt certificate via Certbot, mount certificates into `TLS_CERT_DIR`, and enable the HTTPS 443 + HTTP->HTTPS redirect block in `docker/nginx/prod.conf`.

---

## 4. Backup, Recovery & Teardown

- **PostgreSQL Backup:**
  ```bash
  docker exec ecogrid-postgres pg_dumpall -U ecogrid > backup_$(date +%F).sql
  ```
- **Rollback:** Check out previous Git commit and run `docker compose -f compose.prod.yaml up -d --build`. Never roll back Flyway migrations destructively.
- **Full Teardown (Stop All Billing):**
  ```bash
  cd infrastructure/terraform
  terraform destroy
  ```
