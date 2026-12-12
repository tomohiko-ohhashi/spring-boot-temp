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

variable "db_backup_retention_days" {
  description = "Days of database backups to keep: RDS point-in-time restore and the daily AWS Backup snapshots (1-35)."
  type        = number
  default     = 7

  validation {
    condition     = var.db_backup_retention_days >= 1 && var.db_backup_retention_days <= 35
    error_message = "db_backup_retention_days must be between 1 and 35 (the RDS limit)."
  }
}

variable "backup_monthly_retention_days" {
  description = "Days to keep the monthly database snapshot taken on the 1st. 0 = no monthly snapshot."
  type        = number
  default     = 365

  validation {
    condition     = var.backup_monthly_retention_days >= 0
    error_message = "backup_monthly_retention_days cannot be negative."
  }
}

variable "backup_copy_region" {
  description = "Also copy every database snapshot to this region and replicate the secrets there (e.g. ap-northeast-3 for Osaka), so a regional outage does not take the backups with it. null = no copy."
  type        = string
  default     = null

  validation {
    condition     = var.backup_copy_region != var.region
    error_message = "backup_copy_region must differ from region."
  }
}

variable "storage_noncurrent_days" {
  description = "How many days an overwritten or deleted file is kept as an older version in the files bucket (and its copy), so it can be restored."
  type        = number
  default     = 30

  validation {
    condition     = var.storage_noncurrent_days >= 1
    error_message = "storage_noncurrent_days must be at least 1."
  }
}

variable "backup_vault_lock" {
  description = "Lock the backup vaults so snapshots cannot be deleted before db_backup_retention_days (governance mode: an administrator can still lift the lock)."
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

variable "social_login" {
  description = "Social login providers to turn on, by client id (see social.tf). Their client secrets go in social_login_secrets."
  type = object({
    google_client_id = optional(string)
    github_client_id = optional(string)
    oidc = optional(object({
      name       = string # on the button: "Continue with <name>"
      client_id  = string
      issuer_uri = string
    }))
  })
  default = {}
}

variable "social_login_secrets" {
  description = "Client secrets of social_login, by provider: {google = \"...\", github = \"...\", oidc = \"...\"}. Ephemeral: written to Secrets Manager, never to state. Pass it with a higher social_login_secrets_version when one changes."
  type        = map(string)
  default     = null
  ephemeral   = true
  sensitive   = true
}

variable "social_login_secrets_version" {
  description = "Raise it to write social_login_secrets again."
  type        = number
  default     = 1
}

variable "orphan_files_schedule" {
  description = "When the orphanFiles batch job runs (EventBridge Scheduler expression, in batch_timezone)"
  type        = string
  default     = "cron(30 4 * * ? *)" # every day at 04:30
}

variable "batch_timezone" {
  description = "Time zone of the batch schedules"
  type        = string
  default     = "Asia/Tokyo"
}

variable "alarm_email" {
  description = "Email address that gets the alarms (confirm the subscription email AWS sends). null = alarms only go to the SNS topic (subscribe Slack, PagerDuty... there)."
  type        = string
  default     = null
}

variable "tracing_sampling_probability" {
  description = "Share of backend requests traced into AWS X-Ray (0-1). Traces cost money past the free tier."
  type        = number
  default     = 0.1
}

variable "login_failure_alarm_threshold" {
  description = "Alarm when more logins than this fail within 5 minutes (someone guessing passwords)."
  type        = number
  default     = 100
}

variable "alb_log_retention_days" {
  description = "Days to keep the load balancer's access logs in S3."
  type        = number
  default     = 90
}
