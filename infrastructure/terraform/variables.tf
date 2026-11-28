variable "project_name" {
  description = "Project prefix for all AWS resource names and tags"
  type        = string
  default     = "ecogrid-p2p"

  validation {
    condition     = can(regex("^[a-z0-9-]+$", var.project_name))
    error_message = "project_name must contain only lowercase letters, numbers, and hyphens."
  }
}

variable "environment" {
  description = "Deployment environment label (dev, staging, prod)"
  type        = string
  default     = "prod"

  validation {
    condition     = contains(["dev", "staging", "prod"], var.environment)
    error_message = "environment must be one of: dev, staging, prod."
  }
}

variable "aws_region" {
  description = "AWS region to provision EcoGrid infrastructure"
  type        = string
  default     = "ap-south-1"
}

variable "vpc_cidr" {
  description = "CIDR block for the EcoGrid VPC"
  type        = string
  default     = "10.0.0.0/16"
}

variable "public_subnet_cidr" {
  description = "CIDR block for the public subnet hosting the reverse proxy and Docker host"
  type        = string
  default     = "10.0.1.0/24"
}

variable "instance_type" {
  description = "EC2 instance type sized for 10 containers (7 Java JVMs + Postgres + Nginx + Frontend). Empirically measured at ~3.04 GiB workload RAM; 8 GiB RAM (t4g.large / t3.large) recommended."
  type        = string
  default     = "t4g.large"

  validation {
    condition     = contains(["t4g.large", "t3.large", "t3a.large", "t4g.medium", "t3.medium", "t3a.medium"], var.instance_type)
    error_message = "instance_type must be a supported compute class (8 GiB t4g.large or t3.large strongly recommended)."
  }
}

variable "ebs_volume_size_gb" {
  description = "Encrypted GP3 root EBS volume size in GiB (holds Docker images and persistent PostgreSQL data)"
  type        = number
  default     = 30

  validation {
    condition     = var.ebs_volume_size_gb >= 20 && var.ebs_volume_size_gb <= 200
    error_message = "ebs_volume_size_gb must be between 20 and 200 GiB."
  }
}

variable "allowed_ssh_cidr" {
  description = "Optional CIDR allowed for SSH (port 22). Leave empty to disable SSH and use AWS SSM Session Manager exclusively."
  type        = string
  default     = ""

  validation {
    condition     = var.allowed_ssh_cidr == "" || can(cidrhost(var.allowed_ssh_cidr, 0))
    error_message = "allowed_ssh_cidr must be empty or a valid IPv4 CIDR block (e.g. 203.0.113.10/32)."
  }
}

variable "ssh_key_name" {
  description = "Optional existing EC2 key pair name (only used if allowed_ssh_cidr is set)"
  type        = string
  default     = ""
}

variable "enable_eip" {
  description = "Attach a static Elastic IP to the EcoGrid host for stable DNS/TLS"
  type        = bool
  default     = true
}

variable "git_repo_url" {
  description = "Git repository URL cloned during host bootstrap"
  type        = string
  default     = "https://github.com/GOURAVKARUMUDI/EcogridP2P.git"
}

variable "git_branch" {
  description = "Git branch deployed on the cloud host"
  type        = string
  default     = "phase3_master_implementation"
}

variable "compose_version" {
  description = "Pinned Docker Compose v2 CLI plugin release installed on the host"
  type        = string
  default     = "v5.8.1"
}

variable "buildx_version" {
  description = "Pinned Docker Buildx plugin release (BuildKit is required by the service Dockerfiles)"
  type        = string
  default     = "v0.39.1"
}

variable "budget_alert_email" {
  description = "Email address for AWS Budgets alerts. Empty disables the budget resource."
  type        = string
  default     = ""
}

variable "monthly_budget_usd" {
  description = "Monthly cost budget (USD). Alerts at 50%/80% actual and 100% forecast. Notification only; not a hard spending cap."
  type        = number
  default     = 30
}
