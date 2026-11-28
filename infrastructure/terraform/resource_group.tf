locals {
  common_tags = {
    project     = var.project_name
    environment = "prod"
    managed_by  = "terraform"
    phase       = "phase-3-final-review"
  }
}

resource "azurerm_resource_group" "ecogrid" {
  name     = "${var.project_name}-rg"
  location = var.location
  tags     = local.common_tags
}
