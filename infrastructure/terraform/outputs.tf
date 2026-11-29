output "resource_group_name" {
  description = "Azure Resource Group hosting EcoGrid"
  value       = azurerm_resource_group.ecogrid.name
}

output "vm_name" {
  description = "Azure Linux VM name"
  value       = azurerm_linux_virtual_machine.ecogrid.name
}

output "location" {
  description = "Azure region"
  value       = azurerm_resource_group.ecogrid.location
}

output "public_ip" {
  description = "Static Public IPv4 address"
  value       = azurerm_public_ip.ecogrid.ip_address
}

output "fqdn" {
  description = "Azure-provided public DNS hostname for free Let's Encrypt HTTPS"
  value       = azurerm_public_ip.ecogrid.fqdn
}

output "application_http_url" {
  description = "Initial HTTP URL before TLS certificate issuance"
  value       = "http://${azurerm_public_ip.ecogrid.fqdn}"
}

output "application_https_url" {
  description = "Final public HTTPS URL after Let's Encrypt TLS setup"
  value       = "https://${azurerm_public_ip.ecogrid.fqdn}"
}

output "ssh_command" {
  description = "Key-only SSH command to administer the Azure VM"
  value       = "ssh -i ~/.ssh/ecogrid_azure_ed25519 ${var.admin_username}@${azurerm_public_ip.ecogrid.fqdn}"
}
