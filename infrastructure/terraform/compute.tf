locals {
  is_arm64 = startswith(var.instance_type, "t4g.")
  ami_arch = local.is_arm64 ? "arm64" : "x86_64"
}

data "aws_ami" "al2023" {
  most_recent = true
  owners      = ["amazon"]

  filter {
    name   = "name"
    values = ["al2023-ami-2023.*-${local.ami_arch}"]
  }

  filter {
    name   = "virtualization-type"
    values = ["hvm"]
  }
}

resource "aws_instance" "ecogrid_host" {
  ami                         = data.aws_ami.al2023.id
  instance_type               = var.instance_type
  subnet_id                   = aws_subnet.public.id
  vpc_security_group_ids      = [aws_security_group.ecogrid_host.id]
  iam_instance_profile        = aws_iam_instance_profile.ecogrid_host.name
  key_name                    = var.ssh_key_name != "" ? var.ssh_key_name : null
  associate_public_ip_address = true

  metadata_options {
    http_endpoint               = "enabled"
    http_tokens                 = "required" # Enforce IMDSv2
    http_put_response_hop_limit = 1
  }

  root_block_device {
    volume_type           = "gp3"
    volume_size           = var.ebs_volume_size_gb
    encrypted             = true
    delete_on_termination = true
  }

  user_data = templatefile("${path.module}/user_data.sh.tpl", {
    git_repo_url    = var.git_repo_url
    git_branch      = var.git_branch
    compose_version = var.compose_version
    buildx_version  = var.buildx_version
  })

  tags = {
    Name = "${var.project_name}-${var.environment}-host"
  }
}

resource "aws_eip" "ecogrid_host" {
  count    = var.enable_eip ? 1 : 0
  domain   = "vpc"
  instance = aws_instance.ecogrid_host.id

  tags = {
    Name = "${var.project_name}-${var.environment}-eip"
  }
}
