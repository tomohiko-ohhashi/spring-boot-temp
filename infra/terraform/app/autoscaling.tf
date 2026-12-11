# Horizontal scaling: each service runs between min_tasks and max_tasks Fargate tasks. Target
# tracking adds tasks when average CPU or requests per task go above the target and removes them
# (slowly) when load drops. Sessions live in PostgreSQL and carts in Valkey, so any task can serve
# any request.

locals {
  services = {
    backend  = aws_lb_target_group.backend
    frontend = aws_lb_target_group.frontend
  }
}

resource "aws_appautoscaling_target" "app" {
  for_each = local.services

  service_namespace  = "ecs"
  resource_id        = "service/${aws_ecs_cluster.main.name}/${aws_ecs_service.app[each.key].name}"
  scalable_dimension = "ecs:service:DesiredCount"
  min_capacity       = var.min_tasks
  max_capacity       = var.max_tasks
}

resource "aws_appautoscaling_policy" "cpu" {
  for_each = local.services

  name               = "${each.key}-cpu"
  policy_type        = "TargetTrackingScaling"
  service_namespace  = aws_appautoscaling_target.app[each.key].service_namespace
  resource_id        = aws_appautoscaling_target.app[each.key].resource_id
  scalable_dimension = aws_appautoscaling_target.app[each.key].scalable_dimension

  target_tracking_scaling_policy_configuration {
    target_value       = var.scale_cpu_percent
    scale_out_cooldown = 60
    scale_in_cooldown  = 300

    predefined_metric_specification {
      predefined_metric_type = "ECSServiceAverageCPUUtilization"
    }
  }
}

resource "aws_appautoscaling_policy" "requests" {
  for_each = local.services

  name               = "${each.key}-requests"
  policy_type        = "TargetTrackingScaling"
  service_namespace  = aws_appautoscaling_target.app[each.key].service_namespace
  resource_id        = aws_appautoscaling_target.app[each.key].resource_id
  scalable_dimension = aws_appautoscaling_target.app[each.key].scalable_dimension

  target_tracking_scaling_policy_configuration {
    target_value       = var.scale_requests_per_task
    scale_out_cooldown = 60
    scale_in_cooldown  = 300

    predefined_metric_specification {
      predefined_metric_type = "ALBRequestCountPerTarget"
      resource_label         = "${aws_lb.main.arn_suffix}/${each.value.arn_suffix}"
    }
  }
}

locals {
  # Every backend task keeps its own connection pool. Split the budget so that max_tasks tasks
  # together stay inside it, even during a deploy (old and new tasks run side by side for a while,
  # so count them twice).
  db_pool_size = max(2, floor(var.db_connection_budget / (var.max_tasks * 2)))
}
