# Social login (backend auth.SocialLogin): Google, GitHub and any OpenID Connect provider, each
# turned on by its client id in social_login. Register <site>/api/auth/social/callback/<google|
# github|oidc> as the redirect address with the provider.
#
# The client secrets are kept in Secrets Manager, never in Terraform state: they go in through an
# ephemeral variable, only when they are new or change.
#   TF_VAR_social_login_secrets='{"google":"...","github":"..."}' terraform apply \
#     -var social_login_secrets_version=2
# (the first time, the version stays 1).

locals {
  social_providers = merge(
    var.social_login.google_client_id != null ? { google = "GOOGLE" } : {},
    var.social_login.github_client_id != null ? { github = "GITHUB" } : {},
    var.social_login.oidc != null ? { oidc = "OIDC" } : {},
  )
  social = length(local.social_providers) > 0

  social_environment = concat(
    var.social_login.google_client_id != null ? [
      { name = "GOOGLE_CLIENT_ID", value = var.social_login.google_client_id },
    ] : [],
    var.social_login.github_client_id != null ? [
      { name = "GITHUB_CLIENT_ID", value = var.social_login.github_client_id },
    ] : [],
    var.social_login.oidc != null ? [
      { name = "OIDC_NAME", value = var.social_login.oidc.name },
      { name = "OIDC_CLIENT_ID", value = var.social_login.oidc.client_id },
      { name = "OIDC_ISSUER_URI", value = var.social_login.oidc.issuer_uri },
    ] : [],
  )
  # One JSON secret, one key per provider.
  social_secrets = [
    for id, prefix in local.social_providers : {
      name      = "${prefix}_CLIENT_SECRET"
      valueFrom = "${aws_secretsmanager_secret.social_login[0].arn}:${id}::"
    }
  ]
}

resource "aws_secretsmanager_secret" "social_login" {
  count                   = local.social ? 1 : 0
  name                    = "${local.prefix}/social-login"
  recovery_window_in_days = var.deletion_protection ? 30 : 0
}

resource "aws_secretsmanager_secret_version" "social_login" {
  count                    = local.social ? 1 : 0
  secret_id                = aws_secretsmanager_secret.social_login[0].id
  secret_string_wo         = jsonencode(var.social_login_secrets)
  secret_string_wo_version = var.social_login_secrets_version
}
