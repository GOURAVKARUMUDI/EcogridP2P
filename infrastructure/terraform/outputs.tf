output "project_id" {
  description = "Google Cloud Project ID"
  value       = var.project_id
}

output "instance_name" {
  description = "Compute Engine VM name"
  value       = google_compute_instance.ecogrid_vm.name
}

output "zone" {
  description = "Compute Engine VM zone"
  value       = google_compute_instance.ecogrid_vm.zone
}

output "vpc_name" {
  description = "Provisioned custom VPC name"
  value       = google_compute_network.vpc.name
}

output "public_ip" {
  description = "Static external IPv4 address of the EcoGrid reverse proxy"
  value       = google_compute_address.static_ip.address
}

output "application_http_url" {
  description = "Initial public HTTP URL"
  value       = "http://${google_compute_address.static_ip.address}"
}

output "free_https_hostname" {
  description = "Zero-cost nip.io hostname mapped to the static IP for Let's Encrypt TLS"
  value       = "ecogrid-${replace(google_compute_address.static_ip.address, ".", "-")}.nip.io"
}

output "iap_ssh_command" {
  description = "Secure IAP-tunneled SSH command (no public port 22 required)"
  value       = "gcloud compute ssh ${google_compute_instance.ecogrid_vm.name} --zone=${google_compute_instance.ecogrid_vm.zone} --project=${var.project_id} --tunnel-through-iap"
}
