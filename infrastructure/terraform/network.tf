resource "azurerm_virtual_network" "ecogrid" {
  name                = "${var.project_name}-vnet"
  address_space       = ["10.20.0.0/16"]
  location            = azurerm_resource_group.ecogrid.location
  resource_group_name = azurerm_resource_group.ecogrid.name
  tags                = local.common_tags
}

resource "azurerm_subnet" "public" {
  name                 = "${var.project_name}-subnet"
  resource_group_name  = azurerm_resource_group.ecogrid.name
  virtual_network_name = azurerm_virtual_network.ecogrid.name
  address_prefixes     = ["10.20.1.0/24"]
}

resource "azurerm_public_ip" "ecogrid" {
  name                = "${var.project_name}-pip"
  location            = azurerm_resource_group.ecogrid.location
  resource_group_name = azurerm_resource_group.ecogrid.name
  allocation_method   = "Static"
  sku                 = "Standard"
  domain_name_label   = var.dns_label
  tags                = local.common_tags
}

resource "azurerm_network_interface" "ecogrid" {
  name                = "${var.project_name}-nic"
  location            = azurerm_resource_group.ecogrid.location
  resource_group_name = azurerm_resource_group.ecogrid.name
  tags                = local.common_tags

  ip_configuration {
    name                          = "primary"
    subnet_id                     = azurerm_subnet.public.id
    private_ip_address_allocation = "Dynamic"
    public_ip_address_id          = azurerm_public_ip.ecogrid.id
  }
}

resource "azurerm_network_interface_security_group_association" "ecogrid" {
  network_interface_id      = azurerm_network_interface.ecogrid.id
  network_security_group_id = azurerm_network_security_group.ecogrid.id
}
