# Monitoring: alarms that email someone, a CloudWatch dashboard, the load balancer's access logs,
# and the collector that sends the backend's traces to AWS X-Ray and a few of its own metrics to
# CloudWatch. Logs already go to CloudWatch Logs (ecs.tf), with the trace ID in every line.

# --- Alarms ------------------------------------------------------------------------------------

# Not encrypted with KMS on purpose: CloudWatch cannot publish to a topic encrypted with the
# AWS-managed key, and alarm messages hold no user data.
#trivy:ignore:AWS-0095
resource "aws_sns_topic" "alarms" {
  name = "${local.prefix}-alarms"
}

resource "aws_sns_topic_subscription" "alarm_email" {
  count = var.alarm_email == null ? 0 : 1

  topic_arn = aws_sns_topic.alarms.arn
  protocol  = "email"
  endpoint  = var.alarm_email
}

locals {
  alb_dimensions = { LoadBalancer = aws_lb.main.arn_suffix }
  target_groups = {
    backend  = aws_lb_target_group.backend
    frontend = aws_lb_target_group.frontend
  }

  # Every alarm: name => what it watches. Five-minute periods unless said otherwise; missing data
  # (no traffic) is fine.
  alarms = merge(
    {
      "alb-5xx" = {
        description = "The load balancer answered 5xx itself (no healthy task, or a task did not answer)."
        namespace   = "AWS/ApplicationELB"
        metric      = "HTTPCode_ELB_5XX_Count"
        dimensions  = local.alb_dimensions
        statistic   = "Sum"
        comparison  = "GreaterThanOrEqualToThreshold"
        threshold   = 10
        periods     = 1
      }
      "backend-slow" = {
        description = "The slowest 1% of API calls took over 2 seconds for 15 minutes."
        namespace   = "AWS/ApplicationELB"
        metric      = "TargetResponseTime"
        dimensions  = merge(local.alb_dimensions, { TargetGroup = aws_lb_target_group.backend.arn_suffix })
        statistic   = "p99"
        comparison  = "GreaterThanThreshold"
        threshold   = 2
        periods     = 3
      }
      "db-cpu" = {
        description = "Database CPU over 80% for 15 minutes."
        namespace   = "AWS/RDS"
        metric      = "CPUUtilization"
        dimensions  = { DBInstanceIdentifier = aws_db_instance.main.identifier }
        statistic   = "Average"
        comparison  = "GreaterThanThreshold"
        threshold   = 80
        periods     = 3
      }
      "db-storage" = {
        description = "Under 10% of the database's first storage size is free (it grows, but only up to 5x)."
        namespace   = "AWS/RDS"
        metric      = "FreeStorageSpace"
        dimensions  = { DBInstanceIdentifier = aws_db_instance.main.identifier }
        statistic   = "Minimum"
        comparison  = "LessThanThreshold"
        threshold   = var.db_allocated_storage * 0.1 * 1073741824
        periods     = 1
      }
      "db-connections" = {
        description = "The backend uses over 90% of its database connection budget."
        namespace   = "AWS/RDS"
        metric      = "DatabaseConnections"
        dimensions  = { DBInstanceIdentifier = aws_db_instance.main.identifier }
        statistic   = "Maximum"
        comparison  = "GreaterThanThreshold"
        threshold   = var.db_connection_budget * 0.9
        periods     = 2
      }
      "login-failures" = {
        description = "Many failed logins in 5 minutes: someone may be guessing passwords. See the audit log."
        namespace   = local.metrics_namespace
        metric      = "app.audit.events"
        dimensions  = { "service.name" = "backend", action = "LOGIN_FAILED" }
        statistic   = "Sum"
        comparison  = "GreaterThanThreshold"
        threshold   = var.login_failure_alarm_threshold
        periods     = 1
      }
    },
    { for name, tg in local.target_groups : "${name}-5xx" => {
      description = "The ${name} answered 5xx at least 10 times in 5 minutes."
      namespace   = "AWS/ApplicationELB"
      metric      = "HTTPCode_Target_5XX_Count"
      dimensions  = merge(local.alb_dimensions, { TargetGroup = tg.arn_suffix })
      statistic   = "Sum"
      comparison  = "GreaterThanOrEqualToThreshold"
      threshold   = 10
      periods     = 1
    } },
    { for name, tg in local.target_groups : "${name}-unhealthy" => {
      description = "A ${name} task failed its health checks for 10 minutes (deploys replace tasks faster)."
      namespace   = "AWS/ApplicationELB"
      metric      = "UnHealthyHostCount"
      dimensions  = merge(local.alb_dimensions, { TargetGroup = tg.arn_suffix })
      statistic   = "Maximum"
      comparison  = "GreaterThanThreshold"
      threshold   = 0
      periods     = 2
    } },
    merge([for service in keys(aws_ecs_service.app) : {
      for resource in ["CPU", "Memory"] : "${service}-${lower(resource)}" => {
        description = "${service} tasks use over 85% of their ${lower(resource)} on average for 15 minutes (autoscaling may be at max_tasks)."
        namespace   = "AWS/ECS"
        metric      = "${resource}Utilization"
        dimensions  = { ClusterName = aws_ecs_cluster.main.name, ServiceName = service }
        statistic   = "Average"
        comparison  = "GreaterThanThreshold"
        threshold   = 85
        periods     = 3
      }
    }]...),
  )
}

resource "aws_cloudwatch_metric_alarm" "main" {
  for_each = local.alarms

  alarm_name          = "${local.prefix}-${each.key}"
  alarm_description   = each.value.description
  namespace           = each.value.namespace
  metric_name         = each.value.metric
  dimensions          = each.value.dimensions
  statistic           = startswith(each.value.statistic, "p") ? null : each.value.statistic
  extended_statistic  = startswith(each.value.statistic, "p") ? each.value.statistic : null
  period              = 300
  evaluation_periods  = each.value.periods
  comparison_operator = each.value.comparison
  threshold           = each.value.threshold
  treat_missing_data  = "notBreaching"
  alarm_actions       = [aws_sns_topic.alarms.arn]
  ok_actions          = [aws_sns_topic.alarms.arn]
}

# --- Traces and the backend's own metrics -------------------------------------------------------

# The AWS Distro for OpenTelemetry collector runs next to the backend in the same task. The backend
# sends OTLP to localhost:4318 (OTLP_EXPORT, see application.yaml); the collector forwards traces
# to X-Ray and turns the metrics picked below into CloudWatch metrics (Embedded Metric Format, via
# a log group). Everything else the backend reports stays out of CloudWatch: each metric costs
# money there.
locals {
  metrics_namespace = local.prefix
  collector_memory  = 128 # MiB of the backend task's memory

  collector_config = yamlencode({
    extensions = { health_check = {} }
    receivers = {
      otlp = { protocols = { http = { endpoint = "127.0.0.1:4318" } } }
    }
    processors = {
      "batch/traces"  = { timeout = "1s", send_batch_size = 50 }
      "batch/metrics" = { timeout = "60s" }
    }
    exporters = {
      awsxray = { region = var.region }
      awsemf = {
        region                           = var.region
        namespace                        = local.metrics_namespace
        log_group_name                   = aws_cloudwatch_log_group.metrics.name
        log_stream_name                  = "backend/{TaskId}"
        dimension_rollup_option          = "NoDimensionRollup"
        resource_to_telemetry_conversion = { enabled = true }
        metric_declarations = [
          {
            # Logins, failed logins, account and admin changes (audit.AuditLog).
            dimensions            = [["service.name", "action"]]
            metric_name_selectors = ["^app\\.audit\\.events$"]
          },
          {
            # Database connections in use and requests waiting for one.
            dimensions            = [["service.name"]]
            metric_name_selectors = ["^hikaricp\\.connections\\.(active|pending)$"]
          },
        ]
      }
    }
    service = {
      extensions = ["health_check"]
      pipelines = {
        traces  = { receivers = ["otlp"], processors = ["batch/traces"], exporters = ["awsxray"] }
        metrics = { receivers = ["otlp"], processors = ["batch/metrics"], exporters = ["awsemf"] }
      }
    }
  })

  collector_container = {
    name      = "otel-collector"
    image     = "public.ecr.aws/aws-observability/aws-otel-collector:v0.51.0"
    essential = false # the API keeps serving if the collector stops; only telemetry is lost
    memory    = local.collector_memory
    # The collector reads its whole configuration from this variable.
    environment = [{ name = "AOT_CONFIG_CONTENT", value = local.collector_config }]
    healthCheck = {
      command     = ["/healthcheck"]
      interval    = 30
      timeout     = 5
      retries     = 3
      startPeriod = 10
    }
    logConfiguration = {
      logDriver = "awslogs"
      options = {
        awslogs-group         = aws_cloudwatch_log_group.app["backend"].name
        awslogs-region        = var.region
        awslogs-stream-prefix = "otel-collector"
      }
    }
  }

  # Added to the backend web service's environment (not to batch tasks: they have no collector).
  telemetry_environment = [
    { name = "OTLP_EXPORT", value = "true" },
    { name = "TRACING_SAMPLING_PROBABILITY", value = tostring(var.tracing_sampling_probability) },
  ]
}

resource "aws_cloudwatch_log_group" "metrics" {
  name              = "/ecs/${local.prefix}/metrics"
  retention_in_days = 30
}

data "aws_iam_policy_document" "task_telemetry" {
  statement {
    sid = "Traces"
    actions = [
      "xray:PutTraceSegments",
      "xray:PutTelemetryRecords",
      "xray:GetSamplingRules",
      "xray:GetSamplingTargets",
    ]
    resources = ["*"] # X-Ray has no resource-level permissions for these
  }
  statement {
    sid       = "Metrics"
    actions   = ["logs:CreateLogStream", "logs:PutLogEvents", "logs:DescribeLogStreams"]
    resources = ["${aws_cloudwatch_log_group.metrics.arn}:*"]
  }
}

resource "aws_iam_role_policy" "task_telemetry" {
  name   = "telemetry"
  role   = aws_iam_role.task.id
  policy = data.aws_iam_policy_document.task_telemetry.json
}

# --- Load balancer access logs ------------------------------------------------------------------

# One line per request (client IP, path, status, timing), for questions the metrics cannot answer.
# Query them with Amazon Athena. The bucket must use S3-managed keys: the load balancer cannot
# write with KMS.
# Logs are written once and expire; old versions would only cost money.
#trivy:ignore:AWS-0090
resource "aws_s3_bucket" "alb_logs" {
  bucket        = "${local.prefix}-alb-logs-${data.aws_caller_identity.current.account_id}"
  force_destroy = !var.deletion_protection
}

resource "aws_s3_bucket_public_access_block" "alb_logs" {
  bucket                  = aws_s3_bucket.alb_logs.id
  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_s3_bucket_ownership_controls" "alb_logs" {
  bucket = aws_s3_bucket.alb_logs.id
  rule {
    object_ownership = "BucketOwnerEnforced"
  }
}

# Load balancer logs can only go to a bucket with S3-managed keys (SSE-S3).
#trivy:ignore:AWS-0132
resource "aws_s3_bucket_server_side_encryption_configuration" "alb_logs" {
  bucket = aws_s3_bucket.alb_logs.id
  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm = "AES256"
    }
  }
}

resource "aws_s3_bucket_lifecycle_configuration" "alb_logs" {
  bucket = aws_s3_bucket.alb_logs.id
  rule {
    id     = "expire"
    status = "Enabled"
    filter {}
    expiration {
      days = var.alb_log_retention_days
    }
  }
}

# Regions opened before August 2022 deliver as an AWS account of Elastic Load Balancing, newer
# ones as a service principal; allowing both works everywhere.
data "aws_elb_service_account" "main" {}

data "aws_iam_policy_document" "alb_logs" {
  statement {
    sid       = "LoadBalancerWrites"
    actions   = ["s3:PutObject"]
    resources = ["${aws_s3_bucket.alb_logs.arn}/AWSLogs/${data.aws_caller_identity.current.account_id}/*"]
    principals {
      type        = "AWS"
      identifiers = [data.aws_elb_service_account.main.arn]
    }
  }
  statement {
    sid       = "LogDeliveryWrites"
    actions   = ["s3:PutObject"]
    resources = ["${aws_s3_bucket.alb_logs.arn}/AWSLogs/${data.aws_caller_identity.current.account_id}/*"]
    principals {
      type        = "Service"
      identifiers = ["logdelivery.elasticloadbalancing.amazonaws.com"]
    }
  }
  statement {
    sid     = "DenyInsecureTransport"
    effect  = "Deny"
    actions = ["s3:*"]
    resources = [
      aws_s3_bucket.alb_logs.arn,
      "${aws_s3_bucket.alb_logs.arn}/*",
    ]
    principals {
      type        = "*"
      identifiers = ["*"]
    }
    condition {
      test     = "Bool"
      variable = "aws:SecureTransport"
      values   = ["false"]
    }
  }
}

resource "aws_s3_bucket_policy" "alb_logs" {
  bucket = aws_s3_bucket.alb_logs.id
  policy = data.aws_iam_policy_document.alb_logs.json

  depends_on = [aws_s3_bucket_public_access_block.alb_logs]
}

# --- Dashboard -----------------------------------------------------------------------------------

locals {
  dashboard_widgets = [
    {
      title = "Requests and errors (load balancer)"
      stat  = "Sum"
      metrics = concat(
        [["AWS/ApplicationELB", "RequestCount", "LoadBalancer", aws_lb.main.arn_suffix, { label = "Requests" }]],
        [["AWS/ApplicationELB", "HTTPCode_ELB_5XX_Count", "LoadBalancer", aws_lb.main.arn_suffix, { label = "5xx from the load balancer" }]],
        [for name, tg in local.target_groups :
          ["AWS/ApplicationELB", "HTTPCode_Target_5XX_Count", "TargetGroup", tg.arn_suffix, "LoadBalancer", aws_lb.main.arn_suffix, { label = "5xx from ${name}" }]
        ],
      )
    },
    {
      title = "Response time (seconds)"
      stat  = "p99"
      metrics = flatten([for name, tg in local.target_groups : [
        ["AWS/ApplicationELB", "TargetResponseTime", "TargetGroup", tg.arn_suffix, "LoadBalancer", aws_lb.main.arn_suffix, { stat = "p50", label = "${name} p50" }],
        ["AWS/ApplicationELB", "TargetResponseTime", "TargetGroup", tg.arn_suffix, "LoadBalancer", aws_lb.main.arn_suffix, { stat = "p99", label = "${name} p99" }],
      ]])
    },
    {
      title = "Tasks: CPU and memory (%)"
      stat  = "Average"
      metrics = flatten([for service in keys(aws_ecs_service.app) : [
        ["AWS/ECS", "CPUUtilization", "ClusterName", aws_ecs_cluster.main.name, "ServiceName", service, { label = "${service} CPU" }],
        ["AWS/ECS", "MemoryUtilization", "ClusterName", aws_ecs_cluster.main.name, "ServiceName", service, { label = "${service} memory" }],
      ]])
    },
    {
      title = "Database"
      stat  = "Average"
      metrics = [
        ["AWS/RDS", "CPUUtilization", "DBInstanceIdentifier", aws_db_instance.main.identifier, { label = "CPU %" }],
        ["AWS/RDS", "DatabaseConnections", "DBInstanceIdentifier", aws_db_instance.main.identifier, { label = "Connections", yAxis = "right" }],
      ]
    },
    {
      title = "Logins (audit log)"
      stat  = "Sum"
      metrics = [
        [local.metrics_namespace, "app.audit.events", "service.name", "backend", "action", "LOGIN", { label = "Logins" }],
        [local.metrics_namespace, "app.audit.events", "service.name", "backend", "action", "LOGIN_FAILED", { label = "Failed logins" }],
      ]
    },
    {
      title = "Database connections of the backend"
      stat  = "Maximum"
      metrics = [
        [local.metrics_namespace, "hikaricp.connections.active", "service.name", "backend", { label = "In use" }],
        [local.metrics_namespace, "hikaricp.connections.pending", "service.name", "backend", { label = "Waiting for one" }],
      ]
    },
  ]
}

resource "aws_cloudwatch_dashboard" "main" {
  dashboard_name = local.prefix
  dashboard_body = jsonencode({
    widgets = concat(
      [{
        type   = "alarm"
        x      = 0
        y      = 0
        width  = 24
        height = 3
        properties = {
          title  = "Alarms"
          alarms = [for alarm in aws_cloudwatch_metric_alarm.main : alarm.arn]
        }
      }],
      [for index, widget in local.dashboard_widgets : {
        type   = "metric"
        x      = (index % 2) * 12
        y      = 3 + floor(index / 2) * 6
        width  = 12
        height = 6
        properties = {
          title   = widget.title
          region  = var.region
          stat    = widget.stat
          period  = 300
          view    = "timeSeries"
          metrics = widget.metrics
        }
      }],
    )
  })
}
