# EcoGrid P2P — Phase 3 Cloud Deployment Guide

**Target Cloud Provider:** AWS (Amazon Web Services)  
**Infrastructure as Code:** `infrastructure/terraform/`  
**Production Container Stack:** `compose.prod.yaml` + `docker/nginx/prod.conf`

> [!IMPORTANT]
> **Current Deployment Status:** Infrastructure-as-Code (`infrastructure/terraform/`) and production Docker Compose (`compose.prod.yaml`) are **implemented and validated**, but **live AWS provisioning (`terraform apply`) has NOT been executed** because provisioning billable cloud resources requires explicit user approval and AWS account credentials. No fabricated deployment URL is claimed.

---

## 1. Architecture Summary

- **Single-Host Microservices Deployment:** One EC2 `t3.medium` (2 vCPU, 4 GiB RAM) running Amazon Linux 2023 + Docker Compose v2 hosting all 9 EcoGrid containers plus `nginx:1.27-alpine` reverse proxy.
- **Public Exposure:** Only TCP `80` and `443` on the Nginx reverse proxy (`ecogrid-reverse-proxy`).
- **Private Internal Network:** `postgres`, `config-server`, `eureka-server`, `prosumer-service`, `telemetry-service`, `matching-service`, `settlement-service`, `api-gateway`, and `ecogrid-frontend` run exclusively on the internal Docker bridge (`ecogrid-internal`) with zero host ports published.
- **Administrative Access:** Keyless AWS Systems Manager (SSM) Session Manager via IAM Instance Profile (`AmazonSSMManagedInstanceCore`).
- **Persistence:** Encrypted 30 GiB GP3 EBS volume backing Docker named volume `pgdata`.

---

## 2. Estimated Monthly AWS Cost (`ap-south-1`)

| Component | Estimate (USD/month) |
| --- | ---: |
| `t3.medium` On-Demand (730 hrs) | ~\$30.37 |
| 30 GiB GP3 Encrypted EBS | ~\$2.40 |
| 1 Elastic IP / Public IPv4 | ~\$3.65 |
| Outbound Data Transfer (~10 GB) | \$0.00 – \$1.10 |
| **Total (24/7 continuous)** | **~\$36.42 – \$37.52 / month** |

---

## 3. Step-by-Step Deployment Procedure (After User Approval)

### Step 1: Provision AWS Infrastructure
```bash
cd infrastructure/terraform
cp terraform.tfvars.example terraform.tfvars
terraform fmt -check
terraform init
terraform validate
terraform plan -out=tfplan
terraform apply tfplan
```

### Step 2: Connect via AWS SSM & Configure Production Secrets
```bash
# Use the ssm_connect_command output from Terraform:
aws ssm start-session --target <instance-id> --region ap-south-1

cd /opt/ecogrid
cp .env.example .env
chmod 600 .env
# Populate strong random values for:
# DB_PASSWORD, CONFIG_SERVER_PASSWORD, JWT_SECRET (>=32 bytes, no dev/placeholder prefix),
# INTERNAL_SERVICE_TOKEN, CORS_ALLOWED_ORIGINS (https://<your-domain>)
```

### Step 3: Start Production Stack
```bash
docker compose -f compose.prod.yaml up -d --build --wait
docker compose -f compose.prod.yaml ps
```

### Step 4: Configure HTTPS (TLS)
Point your approved domain's DNS `A` record to the Terraform `public_ip` output, obtain a Let's Encrypt certificate via Certbot (or place Caddy in front of port 80/443), mount certificates to `TLS_CERT_DIR`, and enable the TLS 443 server block in `docker/nginx/prod.conf`.

### Step 5: Verify Public Endpoints
```bash
curl -fsS http://<public-ip>/healthz
curl -fsS http://<public-ip>/actuator/health
```

---

## 4. Backup, Recovery & Teardown

- **PostgreSQL Backup:**
  ```bash
  docker exec ecogrid-postgres pg_dumpall -U ecogrid > backup_$(date +%F).sql
  ```
- **Rollback:** Check out previous Git commit/image tag and run `docker compose -f compose.prod.yaml up -d --build`. Never roll back Flyway migrations destructively; use forward-compatible corrective migrations.
- **Full Teardown (Stop All Billing):**
  ```bash
  cd infrastructure/terraform
  terraform destroy
  ```
