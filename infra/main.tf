# OpenTofu configuration for cloud resources
#
# This file is a skeleton. Add resources as needed for your demo.
# Always ensure clean teardown with: tofu destroy

terraform {
  required_version = ">= 1.6.0"

  # Uncomment the provider(s) your demo needs:
  # required_providers {
  #   aws = {
  #     source  = "hashicorp/aws"
  #     version = "~> 5.0"
  #   }
  #   google = {
  #     source  = "hashicorp/google"
  #     version = "~> 5.0"
  #   }
  #   azurerm = {
  #     source  = "hashicorp/azurerm"
  #     version = "~> 3.0"
  #   }
  # }
}

# provider "aws" {
#   region = var.region
# }

# variable "region" {
#   description = "Cloud region for resources"
#   type        = string
#   default     = "us-west-2"
# }

# output "demo_url" {
#   description = "URL of the deployed demo"
#   value       = ""
# }
