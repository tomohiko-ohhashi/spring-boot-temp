# Key that encrypts the users' two-factor (TOTP) secrets in the database. The backend reads it as
# MFA_ENCRYPTION_KEY. Generated here, kept in Secrets Manager and never written to Terraform state.
#
# Do not change it: secrets encrypted with the old key can no longer be read, and every user with
# two-factor authentication turned on would be locked out. Keep the version at 1. Database backups
# hold the encrypted secrets, so a restore needs this same key; keep a copy of its value offline
# too (see "Backups and restore" in the README).

ephemeral "random_password" "mfa_key" {
  length  = 48
  special = false
}

# With deletion_protection a deleted secret can be brought back for 30 days
# (aws secretsmanager restore-secret).
resource "aws_secretsmanager_secret" "mfa_key" {
  name                    = "${local.prefix}/mfa-key"
  recovery_window_in_days = var.deletion_protection ? 30 : 0

  # Present in the backup region too: a database restored there is useless without it.
  dynamic "replica" {
    for_each = local.backup_copy ? [var.backup_copy_region] : []
    content {
      region = replica.value
    }
  }
}

resource "aws_secretsmanager_secret_version" "mfa_key" {
  secret_id                = aws_secretsmanager_secret.mfa_key.id
  secret_string_wo         = ephemeral.random_password.mfa_key.result
  secret_string_wo_version = 1
}
