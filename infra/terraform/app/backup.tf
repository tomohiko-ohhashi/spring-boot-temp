# Database backups on top of RDS's own automated backups (which give point-in-time restore for
# db_backup_retention_days):
#
# - AWS Backup takes a daily snapshot (kept db_backup_retention_days) and a monthly one (kept
#   backup_monthly_retention_days), each in its own vault, so a broken RDS setting or a deleted
#   instance does not take them along.
# - With backup_copy_region set, every snapshot is also copied to a vault in that region, and the
#   secrets the app needs (database passwords, the two-factor key) are replicated there, so the
#   whole stack can come back in the other region.
# - backup_vault_lock stops anyone deleting snapshots before their time (governance mode: an
#   administrator with backup:DeleteBackupVaultLockConfiguration can still lift it).
#
# How to restore is in the README ("Backups and restore").

locals {
  backup_copy = var.backup_copy_region != null
}

resource "aws_backup_vault" "main" {
  name          = local.prefix
  force_destroy = !var.deletion_protection
}

resource "aws_backup_vault" "copy" {
  count = local.backup_copy ? 1 : 0

  region        = var.backup_copy_region
  name          = "${local.prefix}-copy"
  force_destroy = !var.deletion_protection
}

resource "aws_backup_vault_lock_configuration" "main" {
  count = var.backup_vault_lock ? 1 : 0

  backup_vault_name  = aws_backup_vault.main.name
  min_retention_days = var.db_backup_retention_days
}

resource "aws_backup_vault_lock_configuration" "copy" {
  count = var.backup_vault_lock && local.backup_copy ? 1 : 0

  region             = var.backup_copy_region
  backup_vault_name  = aws_backup_vault.copy[0].name
  min_retention_days = var.db_backup_retention_days
}

resource "aws_iam_role" "backup" {
  name = "${local.prefix}-backup"

  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Principal = { Service = "backup.amazonaws.com" }
      Action    = "sts:AssumeRole"
    }]
  })
}

resource "aws_iam_role_policy_attachment" "backup" {
  for_each = toset([
    "arn:aws:iam::aws:policy/service-role/AWSBackupServiceRolePolicyForBackup",
    "arn:aws:iam::aws:policy/service-role/AWSBackupServiceRolePolicyForRestores",
  ])

  role       = aws_iam_role.backup.name
  policy_arn = each.value
}

resource "aws_backup_plan" "db" {
  name = "${local.prefix}-db"

  # Daily at 03:00 JST (18:00 UTC), after the RDS backup window below.
  rule {
    rule_name         = "daily"
    target_vault_name = aws_backup_vault.main.name
    schedule          = "cron(0 18 * * ? *)"
    start_window      = 60
    completion_window = 360

    lifecycle {
      delete_after = var.db_backup_retention_days
    }

    dynamic "copy_action" {
      for_each = local.backup_copy ? [1] : []
      content {
        destination_vault_arn = aws_backup_vault.copy[0].arn
        lifecycle {
          delete_after = var.db_backup_retention_days
        }
      }
    }
  }

  # Monthly on the 1st, kept longer for "what did it look like last quarter?".
  dynamic "rule" {
    for_each = var.backup_monthly_retention_days > 0 ? [1] : []
    content {
      rule_name         = "monthly"
      target_vault_name = aws_backup_vault.main.name
      schedule          = "cron(0 18 1 * ? *)"
      start_window      = 60
      completion_window = 360

      lifecycle {
        delete_after = var.backup_monthly_retention_days
      }

      dynamic "copy_action" {
        for_each = local.backup_copy ? [1] : []
        content {
          destination_vault_arn = aws_backup_vault.copy[0].arn
          lifecycle {
            delete_after = var.backup_monthly_retention_days
          }
        }
      }
    }
  }
}

resource "aws_backup_selection" "db" {
  name         = "${local.prefix}-db"
  plan_id      = aws_backup_plan.db.id
  iam_role_arn = aws_iam_role.backup.arn
  resources    = [aws_db_instance.main.arn]
}
