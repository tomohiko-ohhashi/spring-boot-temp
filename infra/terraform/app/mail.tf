# Outgoing email through Amazon SES (SMTP), turned on by setting mail_domain.
#
# The app only speaks SMTP (spring.mail.*), so any other provider works too: leave mail_domain
# unset and give the backend MAIL_HOST / MAIL_PORT / MAIL_USERNAME / MAIL_PASSWORD yourself.
# Without any of it, emails are dropped with a log line and the rest of the app works.
#
# After apply:
#   1. Add the DKIM records from the `mail_dns_records` output to the domain's DNS.
#   2. New SES accounts are in the sandbox: they can only send to verified addresses. Ask AWS for
#      production access (SES console > Account dashboard) before real users sign up.

locals {
  mail = var.mail_domain != null
}

resource "aws_sesv2_email_identity" "main" {
  count          = local.mail ? 1 : 0
  email_identity = var.mail_domain
}

# SES SMTP credentials are the access key of an IAM user that may only send mail. The SMTP
# password is derived from the secret key, which Terraform keeps in its state: keep the state
# bucket private (it already is) and replace the key with `terraform apply -replace` to rotate.
resource "aws_iam_user" "smtp" {
  count = local.mail ? 1 : 0
  name  = "${local.prefix}-ses-smtp"
}

data "aws_iam_policy_document" "send_mail" {
  count = local.mail ? 1 : 0

  statement {
    actions   = ["ses:SendRawEmail"]
    resources = [aws_sesv2_email_identity.main[0].arn]
  }
}

resource "aws_iam_user_policy" "smtp" {
  count  = local.mail ? 1 : 0
  name   = "send-mail"
  user   = aws_iam_user.smtp[0].name
  policy = data.aws_iam_policy_document.send_mail[0].json
}

resource "aws_iam_access_key" "smtp" {
  count = local.mail ? 1 : 0
  user  = aws_iam_user.smtp[0].name
}

resource "aws_secretsmanager_secret" "smtp_password" {
  count                   = local.mail ? 1 : 0
  name                    = "${local.prefix}/mail/smtp-password"
  recovery_window_in_days = 0
}

resource "aws_secretsmanager_secret_version" "smtp_password" {
  count         = local.mail ? 1 : 0
  secret_id     = aws_secretsmanager_secret.smtp_password[0].id
  secret_string = aws_iam_access_key.smtp[0].ses_smtp_password_v4
}

locals {
  mail_environment = local.mail ? [
    { name = "MAIL_HOST", value = "email-smtp.${var.region}.amazonaws.com" },
    { name = "MAIL_PORT", value = "587" },
    { name = "MAIL_USERNAME", value = aws_iam_access_key.smtp[0].id },
    { name = "MAIL_FROM", value = "no-reply@${var.mail_domain}" },
  ] : []
  mail_secrets = local.mail ? [
    { name = "MAIL_PASSWORD", valueFrom = aws_secretsmanager_secret.smtp_password[0].arn },
  ] : []
}
