# Strict least-privilege firewall:
# - Publicly exposes ONLY HTTP (80) and HTTPS (443) for the Nginx reverse proxy.
# - Internal ports (5432 PostgreSQL, 8761 Eureka, 8888 Config Server, 8080-8084 microservices)
#   are NEVER opened to the internet.
# - Optional SSH (22) is disabled by default; prefer AWS SSM Session Manager.

resource "aws_security_group" "ecogrid_host" {
  name        = "${var.project_name}-${var.environment}-sg"
  description = "Public HTTP/HTTPS access only; all backend microservices and PostgreSQL remain internal"
  vpc_id      = aws_vpc.main.id

  ingress {
    description = "HTTP (public web / ACME TLS challenge / HTTPS redirect)"
    from_port   = 80
    to_port     = 80
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  ingress {
    description = "HTTPS (public web & API Gateway via reverse proxy)"
    from_port   = 443
    to_port     = 443
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  dynamic "ingress" {
    for_each = var.allowed_ssh_cidr != "" ? [var.allowed_ssh_cidr] : []
    content {
      description = "Restricted administrative SSH access"
      from_port   = 22
      to_port     = 22
      protocol    = "tcp"
      cidr_blocks = [ingress.value]
    }
  }

  egress {
    description = "Allow outbound traffic for container pulls, OS updates, and AWS SSM"
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = {
    Name = "${var.project_name}-${var.environment}-sg"
  }
}
