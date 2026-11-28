variable "project_id" {
  description = "Google Cloud Project ID where EcoGrid will be deployed"
  type        = string

  validation {
    condition     = can(regex("^[a-z][a-z0-9-]{4,28}[a-z0-9]$", var.project_id))
    error_message = "project_id must be a valid GCP project ID (6-30 lowercase letters, digits, or hyphens)."
  }
}

variable "project_name" {
  description = "Resource naming prefix"
  type        = string
  default     = "ecogrid-p2p"

  validation {
    condition     = can(regex("^[a-z0-9-]+$", var.project_name))
    error_message = "project_name must contain only lowercase letters, numbers, and hyphens."
  }
}

variable "region" {
  description = "Google Cloud region (default asia-south1 Mumbai for low latency in India)"
  type        = string
  default     = "asia-south1"
}

variable "zone" {
  description = "Google Cloud zone within the selected region"
  type        = string
  default     = "asia-south1-a"
}

variable "subnet_cidr" {
  description = "Primary CIDR range for the EcoGrid VPC subnet"
  type        = string
  default     = "10.10.0.0/24"
}

variable "machine_type" {
  description = "GCE machine type sized for 10 Docker containers (~3.04 GiB workload RAM + OS/Docker overhead -> 8 GiB RAM recommended)"
  type        = string
  default     = "e2-standard-2"

  validation {
    condition     = contains(["e2-standard-2", "e2-standard-4", "n2-standard-2", "e2-medium"], var.machine_type)
    error_message = "machine_type must be one of: e2-standard-2 (recommended), e2-standard-4, n2-standard-2, e2-medium."
  }
}

variable "boot_disk_size_gb" {
  description = "Persistent pd-balanced disk size in GB for OS, Docker images, and PostgreSQL data"
  type        = number
  default     = 35

  validation {
    condition     = var.boot_disk_size_gb >= 25 && var.boot_disk_size_gb <= 200
    error_message = "boot_disk_size_gb must be between 25 and 200 GB."
  }
}

variable "ssh_source_ranges" {
  description = "Source CIDRs permitted for SSH (defaults strictly to Google Cloud IAP range 35.235.240.0/20 — no public 0.0.0.0/0 SSH)"
  type        = list(string)
  default     = ["35.235.240.0/20"]
}

variable "git_repo_url" {
  description = "GitHub repository URL cloned on VM startup"
  type        = string
  default     = "https://github.com/GOURAVKARUMUDI/EcogridP2P.git"
}

variable "git_branch" {
  description = "Git branch checked out on the cloud host"
  type        = string
  default     = "phase3_master_implementation"
}
