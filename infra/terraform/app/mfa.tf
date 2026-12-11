# Key that encrypts the users' two-factor (TOTP) secrets in the database. The backend reads it as
# MFA_ENCRYPTION_KEY. Generated here, kept in Secrets Manager and never written to Terraform state.
#
# Do not change it: secrets encrypted with the old key can no longer be read, and every user with
# two-factor authentication turned on would be locked out. Keep the version at 1.

ephemeral "random_password" "mfa_key" {
  length  = 48
  special = false
}

resource "aws_secretsmanager_secret" "mfa_key" {
  name                    = "${local.prefix}/mfa-key"
  recovery_window_in_days = var.deletion_protection ? 30 : 0
}

resource "aws_secretsmanager_secret_version" "mfa_key" {
  secret_id                = aws_secretsmanager_secret.mfa_key.id
  secret_string_wo         = ephemeral.random_password.mfa_key.result
  secret_string_wo_version = 1
}
