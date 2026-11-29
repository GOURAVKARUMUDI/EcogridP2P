resource "azurerm_linux_virtual_machine" "ecogrid" {
  name                            = "${var.project_name}-vm"
  resource_group_name             = azurerm_resource_group.ecogrid.name
  location                        = azurerm_resource_group.ecogrid.location
  size                            = var.vm_size
  admin_username                  = var.admin_username
  disable_password_authentication = true
  network_interface_ids           = [azurerm_network_interface.ecogrid.id]
  tags                            = local.common_tags

  admin_ssh_key {
    username   = var.admin_username
    public_key = file(pathexpand(var.ssh_public_key_path))
  }

  os_disk {
    name                 = "${var.project_name}-os-disk"
    caching              = "ReadWrite"
    storage_account_type = "StandardSSD_LRS"
    disk_size_gb         = var.os_disk_size_gb
  }

  # Trusted Launch (supported by Ubuntu 24.04 Gen2 images)
  secure_boot_enabled = true
  vtpm_enabled        = true

  source_image_reference {
    publisher = "Canonical"
    offer     = "ubuntu-24_04-lts"
    sku       = "server"
    version   = "latest"
  }

  custom_data = base64encode(templatefile("${path.module}/cloud-init.yaml.tpl", {
    admin_username = var.admin_username
    git_repo_url   = var.git_repo_url
    git_branch     = var.git_branch
  }))

  # cloud-init only runs at first boot; later template edits must not recreate the VM.
  lifecycle {
    ignore_changes = [custom_data]
  }
}
