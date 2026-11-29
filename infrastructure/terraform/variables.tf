variable "subscription_id" {
  description = "Azure Subscription ID holding the active $200 promotional credits"
  type        = string

  validation {
    condition     = can(regex("^[0-9a-fA-F-]{36}$", var.subscription_id))
    error_message = "subscription_id must be a valid Azure UUID."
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

variable "location" {
  description = "Azure region. South India is the Indian region offering 2 vCPU / 8 GiB sizes to this Free Trial subscription (Central India offers none)."
  type        = string
  default     = "southindia"
}

variable "dns_label" {
  description = "Globally unique Azure DNS label producing <dns_label>.<location>.cloudapp.azure.com"
  type        = string
  default     = "ecogrid-p2p-gourav"

  validation {
    condition     = can(regex("^[a-z][a-z0-9-]{2,60}[a-z0-9]$", var.dns_label))
    error_message = "dns_label must be 4-62 lowercase alphanumeric characters or hyphens."
  }
}

variable "vm_size" {
  description = "Azure Linux VM SKU sized for 10 Docker containers (~3.04 GiB workload RAM + OS/Docker -> 8 GiB RAM recommended)"
  type        = string
  default     = "Standard_D2as_v5"

  validation {
    condition     = contains(["Standard_D2as_v5", "Standard_D2as_v6", "Standard_D2s_v5"], var.vm_size)
    error_message = "vm_size must be a 2 vCPU / 8 GiB size available to this subscription in southindia (Standard_D2as_v5 recommended)."
  }
}

variable "os_disk_size_gb" {
  description = "OS disk size in GB (Ubuntu 24.04 LTS + Docker runtime)"
  type        = number
  default     = 32

  validation {
    condition     = var.os_disk_size_gb >= 30 && var.os_disk_size_gb <= 128
    error_message = "os_disk_size_gb must be between 30 and 128 GB."
  }
}

variable "data_disk_size_gb" {
  description = "Persistent managed data disk size in GB for PostgreSQL volume and backups"
  type        = number
  default     = 32

  validation {
    condition     = var.data_disk_size_gb >= 16 && var.data_disk_size_gb <= 256
    error_message = "data_disk_size_gb must be between 16 and 256 GB."
  }
}

variable "admin_username" {
  description = "Linux VM SSH administrator username"
  type        = string
  default     = "azureuser"
}

variable "ssh_public_key_path" {
  description = "Local path to SSH public key for key-only VM authentication"
  type        = string
  default     = "~/.ssh/ecogrid_azure_ed25519.pub"
}

variable "allowed_ssh_cidr" {
  description = "Approved source IPv4 CIDR permitted for SSH (port 22), e.g. 203.0.113.10/32"
  type        = string

  validation {
    condition     = can(cidrhost(var.allowed_ssh_cidr, 0)) && var.allowed_ssh_cidr != "0.0.0.0/0"
    error_message = "allowed_ssh_cidr must be a valid IPv4 CIDR block (e.g. <your-ip>/32)."
  }
}

variable "git_repo_url" {
  description = "Git repository URL cloned during VM initialization"
  type        = string
  default     = "https://github.com/GOURAVKARUMUDI/EcogridP2P.git"
}

variable "git_branch" {
  description = "Git branch deployed on the Azure VM"
  type        = string
  default     = "phase3_master_implementation"
}
