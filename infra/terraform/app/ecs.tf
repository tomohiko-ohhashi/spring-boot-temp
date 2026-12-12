# Both containers run on ECS Fargate in the private subnets.

resource "aws_ecs_cluster" "main" {
  name = local.prefix

  setting {
    name  = "containerInsights"
    value = "enhanced"
  }
}

resource "aws_cloudwatch_log_group" "app" {
  for_each = toset(["backend", "frontend"])

  name              = "/ecs/${local.prefix}/${each.key}"
  retention_in_days = 30
}

locals {
  public_url = coalesce(var.site_url, "${local.https ? "https" : "http"}://${aws_lb.main.dns_name}")

  log_configuration = {
    for service in ["backend", "frontend"] : service => {
      logDriver = "awslogs"
      options = {
        awslogs-group         = aws_cloudwatch_log_group.app[service].name
        awslogs-region        = var.region
        awslogs-stream-prefix = service
      }
    }
  }
}

# The backend's settings, shared by the web service and the batch task (batch.tf).
locals {
  backend_environment = concat([
    { name = "DB_URL", value = "jdbc:postgresql://${aws_db_instance.main.address}:${aws_db_instance.main.port}/${aws_db_instance.main.db_name}?sslmode=require" },
    { name = "DB_USERNAME", value = "app_runtime" },
    { name = "DB_MIGRATION_USERNAME", value = aws_db_instance.main.username },
    { name = "DB_POOL_SIZE", value = tostring(local.db_pool_size) },
    { name = "DB_READ_URL", value = var.db_read_replica ? "jdbc:postgresql://${aws_db_instance.replica[0].address}:${aws_db_instance.replica[0].port}/${aws_db_instance.main.db_name}?sslmode=require" : "" },
    { name = "CACHE_ENDPOINT", value = local.cache_endpoint },
    { name = "STORAGE_BUCKET", value = aws_s3_bucket.files.bucket },
    { name = "STORAGE_REGION", value = var.region },
    # Secure cookies need HTTPS; without a certificate they would never be sent back.
    { name = "APP_SECURITY_SECURE_COOKIES", value = tostring(local.https) },
    # Links in emails (password reset, email confirmation) point here.
    { name = "APP_BASE_URL", value = local.public_url },
    # Passkeys belong to the site's host name and need HTTPS (a certificate or site_url).
    { name = "PASSKEY_RP_ID", value = regex("^https?://([^/:]+)", local.public_url)[0] },
    { name = "PASSKEY_ORIGINS", value = trimsuffix(local.public_url, "/") },
  ], local.mail_environment, local.social_environment)
  backend_secrets = concat([
    { name = "DB_PASSWORD", valueFrom = aws_secretsmanager_secret.db["app"].arn },
    { name = "DB_MIGRATION_PASSWORD", valueFrom = aws_secretsmanager_secret.db["master"].arn },
    { name = "MFA_ENCRYPTION_KEY", valueFrom = aws_secretsmanager_secret.mfa_key.arn },
    # One JSON secret, two keys of it (push.tf).
    { name = "VAPID_PUBLIC_KEY", valueFrom = "${aws_secretsmanager_secret.vapid.arn}:public_key::" },
    { name = "VAPID_PRIVATE_KEY", valueFrom = "${aws_secretsmanager_secret.vapid.arn}:private_key::" },
    { name = "INVENTORY_WEBHOOK_SECRET", valueFrom = aws_secretsmanager_secret.inventory_webhook.arn },
  ], local.mail_secrets, local.social_secrets)
}

resource "aws_ecs_task_definition" "backend" {
  family                   = "${local.prefix}-backend"
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = var.backend_cpu
  memory                   = var.backend_memory
  execution_role_arn       = aws_iam_role.execution.arn
  task_role_arn            = aws_iam_role.task.arn

  runtime_platform {
    operating_system_family = "LINUX"
    cpu_architecture        = "X86_64"
  }

  container_definitions = jsonencode([
    {
      name                   = "backend"
      image                  = "${aws_ecr_repository.app["backend"].repository_url}:${var.backend_image_tag}"
      essential              = true
      readonlyRootFilesystem = true
      # The rest of the task's memory is the collector's; the JVM sizes its heap from this.
      memory       = var.backend_memory - local.collector_memory
      portMappings = [{ containerPort = 8080, protocol = "tcp" }]
      environment = concat(
        [{ name = "SPRING_PROFILES_ACTIVE", value = "prod" }],
        local.backend_environment,
        local.telemetry_environment,
      )
      secrets = local.backend_secrets
      # Tomcat needs a writable temp directory even with a read-only root filesystem.
      mountPoints      = [{ sourceVolume = "tmp", containerPath = "/tmp" }]
      logConfiguration = local.log_configuration["backend"]
      dependsOn        = [{ containerName = "otel-collector", condition = "START" }]
    },
    local.collector_container, # monitoring.tf
  ])

  volume {
    name = "tmp"
  }
}

resource "aws_ecs_task_definition" "frontend" {
  family                   = "${local.prefix}-frontend"
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = var.frontend_cpu
  memory                   = var.frontend_memory
  execution_role_arn       = aws_iam_role.execution.arn
  task_role_arn            = aws_iam_role.task.arn

  runtime_platform {
    operating_system_family = "LINUX"
    cpu_architecture        = "X86_64"
  }

  container_definitions = jsonencode([{
    name         = "frontend"
    image        = "${aws_ecr_repository.app["frontend"].repository_url}:${var.frontend_image_tag}"
    essential    = true
    portMappings = [{ containerPort = 3000, protocol = "tcp" }]
    environment = [
      # The ALB already routes /api/* to the backend; this is only a fallback.
      { name = "BACKEND_URL", value = local.public_url },
    ]
    logConfiguration = local.log_configuration["frontend"]
  }])
}

resource "aws_ecs_service" "app" {
  for_each = {
    backend  = { task = aws_ecs_task_definition.backend.arn, tg = aws_lb_target_group.backend.arn, port = 8080 }
    frontend = { task = aws_ecs_task_definition.frontend.arn, tg = aws_lb_target_group.frontend.arn, port = 3000 }
  }

  name            = each.key
  cluster         = aws_ecs_cluster.main.id
  task_definition = each.value.task
  desired_count   = var.min_tasks # then autoscaling.tf takes over
  launch_type     = "FARGATE"

  # Flyway migrations and the JVM need a moment before the first health check counts.
  health_check_grace_period_seconds = 120

  network_configuration {
    subnets          = aws_subnet.private[*].id
    security_groups  = [aws_security_group.tasks.id]
    assign_public_ip = false
  }

  load_balancer {
    target_group_arn = each.value.tg
    container_name   = each.key
    container_port   = each.value.port
  }

  deployment_circuit_breaker {
    enable   = true
    rollback = true
  }

  # The Deploy workflow moves services to new revisions pinned to commit SHAs; Terraform must not
  # roll them back to the revision it registered. After changing a task definition here, run the
  # Deploy workflow: it starts from the latest revision, so the change goes out with it.
  lifecycle {
    ignore_changes = [task_definition, desired_count]
  }

  depends_on = [aws_lb_listener.http, aws_lb_listener.https]
}
