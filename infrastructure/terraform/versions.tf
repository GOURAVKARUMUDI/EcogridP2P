terraform {
  required_version = ">= 1.6.0"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.60"
    }
  }

  # For team/production deployments, configure an S3 + DynamoDB remote backend:
  # backend "s3" {
  #   bucket         = "ecogrid-terraform-state-<account-id>"
  #   key            = "phase3/terraform.tfstate"
  #   region         = "ap-south-1"
  #   dynamodb_table = "ecogrid-terraform-locks"
  #   encrypt        = true
  # }
}
