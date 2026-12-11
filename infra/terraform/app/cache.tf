# ElastiCache Serverless for Valkey: short-lived data such as shopping carts.
#
# Serverless means no nodes to size or patch, and it scales from nearly nothing. It always uses TLS
# and the cluster protocol, which application-prod.yaml configures. Nothing here is precious (carts
# expire on their own), so there are no snapshots.

resource "aws_security_group" "cache" {
  name        = "${local.prefix}-cache"
  description = "Valkey, reachable from ECS tasks only"
  vpc_id      = aws_vpc.main.id
}

resource "aws_vpc_security_group_ingress_rule" "cache_from_tasks" {
  security_group_id            = aws_security_group.cache.id
  referenced_security_group_id = aws_security_group.tasks.id
  ip_protocol                  = "tcp"
  from_port                    = 6379 # primary endpoint
  to_port                      = 6380 # reader endpoint
}

resource "aws_elasticache_serverless_cache" "main" {
  name                 = local.prefix
  engine               = "valkey"
  major_engine_version = "9"
  description          = "Short-lived application data (carts)"

  subnet_ids         = aws_subnet.private[*].id
  security_group_ids = [aws_security_group.cache.id]

  # Upper limits keep the bill predictable; raise them when the app needs more.
  cache_usage_limits {
    data_storage {
      maximum = var.cache_max_storage_gb
      unit    = "GB"
    }
    ecpu_per_second {
      maximum = var.cache_max_ecpu_per_second
    }
  }

  snapshot_retention_limit = 0
}

locals {
  cache_endpoint = "${aws_elasticache_serverless_cache.main.endpoint[0].address}:${aws_elasticache_serverless_cache.main.endpoint[0].port}"
}
