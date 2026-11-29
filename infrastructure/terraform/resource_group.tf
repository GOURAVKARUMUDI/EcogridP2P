locals {
  common_tags = {
    Project     = "EcoGrid"
    Environment = "Production"
    Phase       = "Phase3"
    ManagedBy   = "Terraform"
  }
}

resource "azurerm_resource_group" "ecogrid" {
  name     = "${var.project_name}-rg"
  location = var.location
  tags     = local.common_tags
}
