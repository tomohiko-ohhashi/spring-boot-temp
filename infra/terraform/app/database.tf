# PostgreSQL 18 on RDS with two database users:
#
# - "app" (master): owns the schema. Only Flyway uses it, once at startup.
# - "app_runtime": what the application runs as. Read/write on tables, no DDL. Flyway creates it
#   and sets its password on every startup (backend/src/main/resources/db/roles).
#
# Both passwords are generated here, kept in Secrets Manager and never written to Terraform state
# (ephemeral + write-only arguments). They do not rotate on their own: ECS reads secrets only when
# a task starts, so a silent rotation would break the running tasks. To rotate, bump
# var.db_password_version, apply, then redeploy (see README).

ephemeral "random_password" "db" {
  for_each = toset(["master", "app"])

  length  = 40
  special = false # the app password is embedded in SQL by Flyway; keep it to [A-Za-z0-9]
}

resource "aws_secretsmanager_secret" "db" {
  for_each = toset(["master", "app"])

  name                    = "${local.prefix}/db/${each.key}"
  recovery_window_in_days = var.deletion_protection ? 30 : 0

  # Present in the backup region too, for a restore there (backup.tf).
  dynamic "replica" {
    for_each = local.backup_copy ? [var.backup_copy_region] : []
    content {
      region = replica.value
    }
  }
}

resource "aws_secretsmanager_secret_version" "db" {
  for_each = toset(["master", "app"])

  secret_id                = aws_secretsmanager_secret.db[each.key].id
  secret_string_wo         = ephemeral.random_password.db[each.key].result
  secret_string_wo_version = var.db_password_version
}

ephemeral "aws_secretsmanager_secret_version" "db_master" {
  secret_id  = aws_secretsmanager_secret.db["master"].id
  depends_on = [aws_secretsmanager_secret_version.db]
}

resource "aws_db_subnet_group" "main" {
  name       = local.prefix
  subnet_ids = aws_subnet.private[*].id
}

resource "aws_db_parameter_group" "main" {
  name   = local.prefix
  family = "postgres18"

  parameter {
    name  = "rds.force_ssl"
    value = "1"
  }

  parameter {
    name  = "log_min_duration_statement"
    value = "500" # log queries slower than 500 ms
  }
}

# The app signs in with a password from Secrets Manager, not with IAM.
#trivy:ignore:AWS-0176
resource "aws_db_instance" "main" {
  identifier     = local.prefix
  engine         = "postgres"
  engine_version = "18"
  instance_class = var.db_instance_class

  db_name             = "app"
  username            = "app"
  password_wo         = ephemeral.aws_secretsmanager_secret_version.db_master.secret_string
  password_wo_version = var.db_password_version

  allocated_storage     = var.db_allocated_storage
  max_allocated_storage = var.db_allocated_storage * 5
  storage_type          = "gp3"
  storage_encrypted     = true

  db_subnet_group_name   = aws_db_subnet_group.main.name
  vpc_security_group_ids = [aws_security_group.db.id]
  parameter_group_name   = aws_db_parameter_group.main.name
  publicly_accessible    = false
  multi_az               = var.db_multi_az

  backup_retention_period    = var.db_backup_retention_days
  backup_window              = "16:00-17:00"         # 01:00-02:00 JST
  maintenance_window         = "sun:19:00-sun:20:00" # Monday 04:00-05:00 JST
  delete_automated_backups   = false                 # keep the automated backups if the instance is deleted
  auto_minor_version_upgrade = true
  copy_tags_to_snapshot      = true
  deletion_protection        = var.deletion_protection
  skip_final_snapshot        = !var.deletion_protection
  final_snapshot_identifier  = var.deletion_protection ? "${local.prefix}-final" : null

  enabled_cloudwatch_logs_exports = ["postgresql"]
}

# Optional read replica. The backend sends readOnly transactions there (ReadReplicaConfig) and
# everything else to the primary. For more than one replica, or a reader endpoint that balances
# between them, move to Aurora PostgreSQL.
resource "aws_db_instance" "replica" {
  count = var.db_read_replica ? 1 : 0

  identifier          = "${local.prefix}-replica"
  replicate_source_db = aws_db_instance.main.identifier
  instance_class      = var.db_instance_class

  storage_type          = "gp3"
  storage_encrypted     = true
  max_allocated_storage = var.db_allocated_storage * 5

  vpc_security_group_ids = [aws_security_group.db.id]
  parameter_group_name   = aws_db_parameter_group.main.name
  publicly_accessible    = false

  auto_minor_version_upgrade = true
  backup_retention_period    = 0 # backups come from the primary
  skip_final_snapshot        = true
  deletion_protection        = var.deletion_protection

  enabled_cloudwatch_logs_exports = ["postgresql"]
}
