variable "name" {
  description = "Short project name used in resource names."
  type        = string
  default     = "app"
}

variable "environment" {
  description = "Environment name (dev, stg, prod...)."
  type        = string
  default     = "dev"
}

variable "region" {
  description = "AWS region."
  type        = string
  default     = "ap-northeast-1"
}

variable "vpc_cidr" {
  description = "CIDR block of the VPC."
  type        = string
  default     = "10.0.0.0/16"
}

variable "certificate_arn" {
  description = "ACM certificate for HTTPS on the load balancer. Without it the app is served over plain HTTP and session cookies are not marked Secure (fine for a first try, not for real users)."
  type        = string
  default     = null
}

variable "backend_image_tag" {
  description = "Tag of the backend image in ECR."
  type        = string
  default     = "latest"
}

variable "frontend_image_tag" {
  description = "Tag of the frontend image in ECR."
  type        = string
  default     = "latest"
}

variable "backend_cpu" {
  type    = number
  default = 512
}

variable "backend_memory" {
  type    = number
  default = 1024
}

variable "frontend_cpu" {
  type    = number
  default = 256
}

variable "frontend_memory" {
  type    = number
  default = 512
}

variable "min_tasks" {
  description = "Fewest tasks per service (backend, frontend). Use 2+ in production so one AZ can fail."
  type        = number
  default     = 1
}

variable "max_tasks" {
  description = "Most tasks per service when autoscaling. Also splits db_connection_budget between tasks."
  type        = number
  default     = 4

  validation {
    condition     = var.max_tasks >= var.min_tasks
    error_message = "max_tasks must be at least min_tasks."
  }
}

variable "scale_cpu_percent" {
  description = "Average CPU per service that autoscaling aims for."
  type        = number
  default     = 60
}

variable "scale_requests_per_task" {
  description = "Load balancer requests per task per minute that autoscaling aims for."
  type        = number
  default     = 1000
}

variable "db_instance_class" {
  type    = string
  default = "db.t4g.micro"
}

variable "db_allocated_storage" {
  description = "Initial storage in GiB (grows automatically up to 5x)."
  type        = number
  default     = 20
}

variable "db_connection_budget" {
  description = "Database connections all backend tasks may use together. Keep it below the instance's max_connections (about 110 on db.t4g.micro, 220 on small, 450 on medium) to leave room for migrations and admin sessions."
  type        = number
  default     = 80
}

variable "db_read_replica" {
  description = "Add a read replica and send read-only transactions to it. Doubles the database cost."
  type        = bool
  default     = false
}

variable "db_multi_az" {
  description = "Standby replica in a second AZ. Recommended for production."
  type        = bool
  default     = false
}

variable "deletion_protection" {
  description = "Protect the database and load balancer from accidental deletion."
  type        = bool
  default     = true
}

variable "enable_waf" {
  description = "Attach AWS WAF (managed rules + rate limiting) to the load balancer."
  type        = bool
  default     = true
}

variable "github_repository" {
  description = "\"owner/repo\" allowed to deploy through GitHub Actions OIDC. null = no deploy role."
  type        = string
  default     = null
}

variable "create_github_oidc_provider" {
  description = "Create the GitHub OIDC provider. Set false if the account already has one."
  type        = bool
  default     = true
}

variable "db_password_version" {
  description = "Bump to generate new database passwords (master and app_runtime), then redeploy the services."
  type        = number
  default     = 1
}

variable "cache_max_storage_gb" {
  description = "Upper limit for data kept in Valkey (ElastiCache Serverless bills for what is used, at least 100 MB)."
  type        = number
  default     = 1
}

variable "cache_max_ecpu_per_second" {
  description = "Upper limit for Valkey processing units per second."
  type        = number
  default     = 5000
}

variable "site_url" {
  description = "The address users open, e.g. https://app.example.com, when your own DNS name points at the load balancer. Links in emails use it. Defaults to the load balancer's own name."
  type        = string
  default     = null
}

variable "mail_domain" {
  description = "Send email (password reset, email confirmation) through Amazon SES from no-reply@<this domain>. See mail.tf for the DNS records and the SES sandbox. Unset: no email is sent."
  type        = string
  default     = null
}
