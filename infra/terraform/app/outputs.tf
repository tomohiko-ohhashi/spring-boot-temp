output "url" {
  description = "Open this in a browser."
  value       = local.public_url
}

output "ecr_repositories" {
  description = "Push images here (see .github/workflows/deploy.yml)."
  value       = { for key, repo in aws_ecr_repository.app : key => repo.repository_url }
}

output "ecs_cluster" {
  value = aws_ecs_cluster.main.name
}

output "github_deploy_role_arn" {
  description = "Set as the AWS_DEPLOY_ROLE_ARN variable in GitHub (Settings > Secrets and variables > Actions)."
  value       = local.github_deploy ? aws_iam_role.github_deploy[0].arn : null
}

output "db_secret_arns" {
  description = "Secrets Manager secrets holding the database passwords (master = schema owner, app = app_runtime)."
  value       = { for key, secret in aws_secretsmanager_secret.db : key => secret.arn }
}

output "mail_dns_records" {
  description = "Add these CNAME records to the mail domain's DNS so SES can sign (DKIM) and send its mail."
  value = local.mail ? [
    for token in aws_sesv2_email_identity.main[0].dkim_signing_attributes[0].tokens : {
      name  = "${token}._domainkey.${var.mail_domain}"
      type  = "CNAME"
      value = "${token}.dkim.amazonses.com"
    }
  ] : []
}

output "backup_vaults" {
  description = "AWS Backup vaults holding the database snapshots (copy = in backup_copy_region)."
  value = {
    main = aws_backup_vault.main.name
    copy = local.backup_copy ? aws_backup_vault.copy[0].name : null
  }
}

output "files_buckets" {
  description = "S3 buckets holding uploaded files (copy = the replica in backup_copy_region)."
  value = {
    main = aws_s3_bucket.files.bucket
    copy = local.backup_copy ? aws_s3_bucket.files_copy[0].bucket : null
  }
}

output "dashboard_url" {
  description = "CloudWatch dashboard: requests, errors, response times, tasks, database, logins."
  value       = "https://${var.region}.console.aws.amazon.com/cloudwatch/home?region=${var.region}#dashboards/dashboard/${aws_cloudwatch_dashboard.main.dashboard_name}"
}

output "alarm_topic_arn" {
  description = "Alarms are published here; subscribe more endpoints (Slack via Amazon Q Developer, PagerDuty...) to it."
  value       = aws_sns_topic.alarms.arn
}
