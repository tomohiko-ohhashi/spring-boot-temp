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
