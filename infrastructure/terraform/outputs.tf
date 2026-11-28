output "vpc_id" {
  description = "Provisioned EcoGrid VPC ID"
  value       = aws_vpc.main.id
}

output "security_group_id" {
  description = "Security Group ID protecting the EcoGrid host"
  value       = aws_security_group.ecogrid_host.id
}

output "instance_id" {
  description = "EC2 Instance ID hosting EcoGrid Docker Compose stack"
  value       = aws_instance.ecogrid_host.id
}

output "public_ip" {
  description = "Public IPv4 address of the EcoGrid reverse proxy"
  value       = var.enable_eip ? aws_eip.ecogrid_host[0].public_ip : aws_instance.ecogrid_host.public_ip
}

locals {
  public_ip       = var.enable_eip ? aws_eip.ecogrid_host[0].public_ip : aws_instance.ecogrid_host.public_ip
  public_hostname = "${replace(local.public_ip, ".", "-")}.sslip.io"
}

output "application_http_url" {
  description = "Public HTTP URL (redirects to HTTPS once the certificate is issued)"
  value       = "http://${local.public_ip}"
}

output "public_hostname" {
  description = "Free wildcard-DNS hostname (sslip.io) used for the Let's Encrypt certificate"
  value       = local.public_hostname
}

output "application_https_url" {
  description = "Public HTTPS URL of the EcoGrid application"
  value       = "https://${local.public_hostname}"
}

output "ssm_connect_command" {
  description = "Keyless AWS SSM Session Manager command to access the host"
  value       = "aws ssm start-session --target ${aws_instance.ecogrid_host.id} --region ${var.aws_region}"
}
