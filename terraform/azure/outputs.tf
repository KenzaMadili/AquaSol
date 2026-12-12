output "public_ip" {
  value = azurerm_public_ip.ip.ip_address
}

output "fqdn" {
  description = "Nom DNS public (stable)."
  value       = azurerm_public_ip.ip.fqdn
}

output "site_url" {
  value = "http://${azurerm_public_ip.ip.fqdn}"
}

output "grafana_url" {
  value = "http://${azurerm_public_ip.ip.fqdn}:3000"
}

output "ssh_command" {
  value = "ssh -i ~/.ssh/aquasol_azure ${var.admin_username}@${azurerm_public_ip.ip.fqdn}"
}
