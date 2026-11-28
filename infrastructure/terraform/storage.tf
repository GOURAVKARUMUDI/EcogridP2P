# Dedicated persistent managed disk for PostgreSQL data and backups.
# Lifecycle is independent from the OS disk so VM OS upgrades preserve database data.
resource "azurerm_managed_disk" "data" {
  name                 = "${var.project_name}-data-disk"
  location             = azurerm_resource_group.ecogrid.location
  resource_group_name  = azurerm_resource_group.ecogrid.name
  storage_account_type = "StandardSSD_LRS"
  create_option        = "Empty"
  disk_size_gb         = var.data_disk_size_gb
  tags                 = local.common_tags
}

resource "azurerm_virtual_machine_data_disk_attachment" "data" {
  managed_disk_id    = azurerm_managed_disk.data.id
  virtual_machine_id = azurerm_linux_virtual_machine.ecogrid.id
  lun                = 0
  caching            = "ReadWrite"
}
