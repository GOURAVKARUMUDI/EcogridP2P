# EcoGrid P2P — AWS Terraform Infrastructure

This directory provisions a cost-conscious, security-hardened single-host AWS deployment for the complete EcoGrid P2P microservices stack (`compose.prod.yaml`).

## Provisioned Resources

| File | Resources |
| --- | --- |
| `network.tf` | Dedicated VPC (`10.0.0.0/16`), public subnet (`10.0.1.0/24`), Internet Gateway, route table |
| `security.tf` | Least-privilege Security Group: public ingress ONLY on TCP `80` (HTTP) and `443` (HTTPS); optional restricted SSH `22`; PostgreSQL (`5432`), Eureka (`8761`), Config Server (`8888`), and microservice ports (`8080-8084`) remain strictly internal |
| `iam.tf` | EC2 IAM Role + `AmazonSSMManagedInstanceCore` + Instance Profile for keyless AWS Systems Manager Session Manager administration |
| `compute.tf` | Amazon Linux 2023 EC2 instance (`t3.medium` default, IMDSv2 enforced, encrypted 30 GiB GP3 EBS volume), Docker + Compose v2 bootstrap (`user_data.sh.tpl`), optional Elastic IP |
| `outputs.tf` | `vpc_id`, `security_group_id`, `instance_id`, `public_ip`, `application_http_url`, `ssm_connect_command` |

## Estimated Monthly AWS Cost (`ap-south-1`, On-Demand, 24x7)

Empirically measured container memory under workload is **~3.04 GiB** (+ ~0.65 GiB OS/Docker/SSM = ~3.69 GiB), making 4 GiB (`t3.medium`) unsafe for builds/spikes. **`t4g.large` (8 GiB ARM64 Graviton2)** is the recommended default:

| Resource | Specification | Estimated Monthly Cost (USD) |
| --- | --- | --- |
| EC2 Compute | `t4g.large` (2 vCPU, 8 GiB RAM, ARM64) — ~\$0.0668/hr × 730 hrs | ~\$48.76 |
| EBS Storage | 30 GiB `gp3` encrypted (3000 IOPS baseline) | ~\$2.40 |
| Public IPv4 / EIP | 1 attached IPv4 address (~\$0.005/hr × 730 hrs) | ~\$3.65 |
| Data Transfer | ~10 GB outbound (first 100 GB/mo free tier where eligible) | \$0.00 – \$1.10 |
| **Total Estimate** | **Continuous 24/7 operation (`t4g.large`)** | **~\$54.81 – \$55.91 / month** |

> **Comparison:** `t3.large` (8 GiB x86_64) is ~\$66.79/month; `t4g.large` saves ~\$12/month while matching our verified ARM64 Docker images. Stopping the EC2 instance between review sessions reduces compute cost to \$0 (only ~\$6/month for EBS + EIP), or run `terraform destroy` after evaluation for \$0/month.

## Usage

```bash
cd infrastructure/terraform
cp terraform.tfvars.example terraform.tfvars
# Edit terraform.tfvars (do NOT commit it)

terraform fmt -check
terraform init
terraform validate
terraform plan -out=tfplan

# Run ONLY after reviewing cost estimate and obtaining approval:
terraform apply tfplan
```

## Teardown

```bash
cd infrastructure/terraform
terraform destroy
```
