# Strict least-privilege Network Security Group:
# - Public internet may reach ONLY TCP 80 (HTTP / ACME challenge / redirect) and TCP 443 (HTTPS).
# - SSH (TCP 22) is restricted exclusively to var.allowed_ssh_cidr.
# - PostgreSQL (5432), Eureka (8761), Config Server (8888), and microservices (8080-8084)
#   are NEVER exposed outside the internal Docker bridge network.

resource "azurerm_network_security_group" "ecogrid" {
  name                = "${var.project_name}-nsg"
  location            = azurerm_resource_group.ecogrid.location
  resource_group_name = azurerm_resource_group.ecogrid.name
  tags                = local.common_tags

  security_rule {
    name                       = "AllowHTTP"
    priority                   = 100
    direction                  = "Inbound"
    access                     = "Allow"
    protocol                   = "Tcp"
    source_port_range          = "*"
    destination_port_range     = "80"
    source_address_prefix      = "*"
    destination_address_prefix = "*"
  }

  security_rule {
    name                       = "AllowHTTPS"
    priority                   = 110
    direction                  = "Inbound"
    access                     = "Allow"
    protocol                   = "Tcp"
    source_port_range          = "*"
    destination_port_range     = "443"
    source_address_prefix      = "*"
    destination_address_prefix = "*"
  }

  security_rule {
    name                       = "AllowRestrictedSSH"
    priority                   = 120
    direction                  = "Inbound"
    access                     = "Allow"
    protocol                   = "Tcp"
    source_port_range          = "*"
    destination_port_range     = "22"
    source_address_prefix      = var.allowed_ssh_cidr
    destination_address_prefix = "*"
  }
}
