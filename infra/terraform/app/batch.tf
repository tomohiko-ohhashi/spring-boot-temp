# Spring Batch jobs (backend/src/main/java/.../batch) run as one-off ECS tasks from the backend
# image, started on a schedule by EventBridge Scheduler. Each task runs one job and stops; its logs
# go to the backend's log group under "batch-<job>/", and its result is in the BATCH_* tables.
#
# One task definition per job, with the job's name in its command. The Deploy workflow registers a
# new revision of every "<prefix>-batch-*" family with each release, and the schedules start the
# latest revision, so batch jobs always run the code that is deployed.

# To add a job: a Job bean in the batch package, and a line here.
locals {
  batch_jobs = {
    orphan-files = { job = "orphanFiles", schedule = var.orphan_files_schedule }
  }
}

resource "aws_ecs_task_definition" "batch" {
  for_each = local.batch_jobs

  family                   = "${local.prefix}-batch-${each.key}"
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

  container_definitions = jsonencode([{
    name                   = "batch"
    image                  = "${aws_ecr_repository.app["backend"].repository_url}:${var.backend_image_tag}"
    essential              = true
    readonlyRootFilesystem = true
    command                = ["--spring.batch.job.name=${each.value.job}"]
    environment            = concat([{ name = "SPRING_PROFILES_ACTIVE", value = "prod,batch" }], local.backend_environment)
    secrets                = local.backend_secrets
    mountPoints            = [{ sourceVolume = "tmp", containerPath = "/tmp" }]
    logConfiguration = merge(local.log_configuration["backend"], {
      options = merge(local.log_configuration["backend"].options, { awslogs-stream-prefix = "batch-${each.key}" })
    })
  }])

  volume {
    name = "tmp"
  }
}

resource "aws_scheduler_schedule" "batch" {
  for_each = local.batch_jobs

  name                         = "${local.prefix}-${each.key}"
  schedule_expression          = each.value.schedule
  schedule_expression_timezone = var.batch_timezone

  flexible_time_window {
    mode = "OFF"
  }

  target {
    arn      = aws_ecs_cluster.main.arn
    role_arn = aws_iam_role.scheduler.arn

    ecs_parameters {
      # Without a revision: always the latest one, which the Deploy workflow keeps current.
      task_definition_arn = aws_ecs_task_definition.batch[each.key].arn_without_revision
      launch_type         = "FARGATE"

      network_configuration {
        subnets          = aws_subnet.private[*].id
        security_groups  = [aws_security_group.tasks.id]
        assign_public_ip = false
      }
    }

    # A job that fails is not retried here: it runs again on its next turn, and its failure is in
    # the logs and BATCH_JOB_EXECUTION.
    retry_policy {
      maximum_retry_attempts = 0
    }
  }
}

# EventBridge Scheduler may start the batch task, and hand it the task's roles.
resource "aws_iam_role" "scheduler" {
  name = "${local.prefix}-scheduler"

  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Principal = { Service = "scheduler.amazonaws.com" }
      Action    = "sts:AssumeRole"
      Condition = { StringEquals = { "aws:SourceAccount" = data.aws_caller_identity.current.account_id } }
    }]
  })
}

resource "aws_iam_role_policy" "scheduler" {
  name = "run-batch"
  role = aws_iam_role.scheduler.id

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect    = "Allow"
        Action    = "ecs:RunTask"
        Resource  = [for task in aws_ecs_task_definition.batch : "${task.arn_without_revision}:*"]
        Condition = { ArnEquals = { "ecs:cluster" = aws_ecs_cluster.main.arn } }
      },
      {
        Effect   = "Allow"
        Action   = "iam:PassRole"
        Resource = [aws_iam_role.execution.arn, aws_iam_role.task.arn]
      },
    ]
  })
}
