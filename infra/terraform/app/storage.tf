# File storage (note attachments): one private S3 bucket. Only the backend's task role can use it;
# browsers never reach it, because uploads and downloads go through the API.
#
# - Versioning keeps an overwritten or deleted file for storage_noncurrent_days, so a mistake can
#   be undone (see "Backups and restore" in the README).
# - With backup_copy_region set, every file is also replicated to a bucket in that region.

locals {
  storage_bucket = "${local.prefix}-files-${data.aws_caller_identity.current.account_id}"
}

resource "aws_s3_bucket" "files" {
  bucket        = local.storage_bucket
  force_destroy = !var.deletion_protection
}

resource "aws_s3_bucket_public_access_block" "files" {
  bucket                  = aws_s3_bucket.files.id
  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_s3_bucket_ownership_controls" "files" {
  bucket = aws_s3_bucket.files.id
  rule {
    object_ownership = "BucketOwnerEnforced"
  }
}

# S3-managed keys (SSE-S3): no KMS key to pay for or lose. Switch to aws:kms if a customer key
# is required.
#trivy:ignore:AWS-0132
resource "aws_s3_bucket_server_side_encryption_configuration" "files" {
  bucket = aws_s3_bucket.files.id
  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm = "AES256"
    }
  }
}

resource "aws_s3_bucket_versioning" "files" {
  bucket = aws_s3_bucket.files.id
  versioning_configuration {
    status = "Enabled"
  }
}

resource "aws_s3_bucket_lifecycle_configuration" "files" {
  bucket = aws_s3_bucket.files.id

  rule {
    id     = "expire-old-versions"
    status = "Enabled"
    filter {}

    noncurrent_version_expiration {
      noncurrent_days = var.storage_noncurrent_days
    }
    expiration {
      expired_object_delete_marker = true
    }
    abort_incomplete_multipart_upload {
      days_after_initiation = 1
    }
  }

  depends_on = [aws_s3_bucket_versioning.files]
}

# HTTPS only.
data "aws_iam_policy_document" "files_bucket" {
  statement {
    sid     = "DenyInsecureTransport"
    effect  = "Deny"
    actions = ["s3:*"]
    resources = [
      aws_s3_bucket.files.arn,
      "${aws_s3_bucket.files.arn}/*",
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

resource "aws_s3_bucket_policy" "files" {
  bucket = aws_s3_bucket.files.id
  policy = data.aws_iam_policy_document.files_bucket.json

  depends_on = [aws_s3_bucket_public_access_block.files]
}

# What the backend may do: read, write and delete objects, and list (to delete a user's folder).
data "aws_iam_policy_document" "task_files" {
  statement {
    actions   = ["s3:ListBucket"]
    resources = [aws_s3_bucket.files.arn]
  }
  statement {
    actions   = ["s3:GetObject", "s3:PutObject", "s3:DeleteObject"]
    resources = ["${aws_s3_bucket.files.arn}/*"]
  }
}

resource "aws_iam_role_policy" "task_files" {
  name   = "files"
  role   = aws_iam_role.task.id
  policy = data.aws_iam_policy_document.task_files.json
}

# Traffic to S3 stays inside AWS and skips the NAT gateway (no NAT data charges).
resource "aws_vpc_endpoint" "s3" {
  vpc_id            = aws_vpc.main.id
  service_name      = "com.amazonaws.${var.region}.s3"
  vpc_endpoint_type = "Gateway"
  route_table_ids   = [aws_route_table.private.id]
  tags              = { Name = "${local.prefix}-s3" }
}

# --- Copy in another region (backup_copy_region) ---

resource "aws_s3_bucket" "files_copy" {
  count = local.backup_copy ? 1 : 0

  region        = var.backup_copy_region
  bucket        = "${local.storage_bucket}-copy"
  force_destroy = !var.deletion_protection
}

resource "aws_s3_bucket_public_access_block" "files_copy" {
  count = local.backup_copy ? 1 : 0

  region                  = var.backup_copy_region
  bucket                  = aws_s3_bucket.files_copy[0].id
  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_s3_bucket_versioning" "files_copy" {
  count = local.backup_copy ? 1 : 0

  region = var.backup_copy_region
  bucket = aws_s3_bucket.files_copy[0].id
  versioning_configuration {
    status = "Enabled"
  }
}

resource "aws_s3_bucket_lifecycle_configuration" "files_copy" {
  count = local.backup_copy ? 1 : 0

  region = var.backup_copy_region
  bucket = aws_s3_bucket.files_copy[0].id

  rule {
    id     = "expire-old-versions"
    status = "Enabled"
    filter {}

    noncurrent_version_expiration {
      noncurrent_days = var.storage_noncurrent_days
    }
    expiration {
      expired_object_delete_marker = true
    }
  }

  depends_on = [aws_s3_bucket_versioning.files_copy]
}

resource "aws_iam_role" "files_replication" {
  count = local.backup_copy ? 1 : 0

  name = "${local.prefix}-files-replication"
  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Principal = { Service = "s3.amazonaws.com" }
      Action    = "sts:AssumeRole"
    }]
  })
}

data "aws_iam_policy_document" "files_replication" {
  count = local.backup_copy ? 1 : 0

  statement {
    actions   = ["s3:GetReplicationConfiguration", "s3:ListBucket"]
    resources = [aws_s3_bucket.files.arn]
  }
  statement {
    actions = [
      "s3:GetObjectVersionForReplication",
      "s3:GetObjectVersionAcl",
      "s3:GetObjectVersionTagging",
    ]
    resources = ["${aws_s3_bucket.files.arn}/*"]
  }
  statement {
    actions   = ["s3:ReplicateObject", "s3:ReplicateDelete", "s3:ReplicateTags"]
    resources = ["${aws_s3_bucket.files_copy[0].arn}/*"]
  }
}

resource "aws_iam_role_policy" "files_replication" {
  count = local.backup_copy ? 1 : 0

  name   = "replicate"
  role   = aws_iam_role.files_replication[0].id
  policy = data.aws_iam_policy_document.files_replication[0].json
}

resource "aws_s3_bucket_replication_configuration" "files" {
  count = local.backup_copy ? 1 : 0

  bucket = aws_s3_bucket.files.id
  role   = aws_iam_role.files_replication[0].arn

  rule {
    id     = "copy-region"
    status = "Enabled"
    filter {}

    # Deleting a file in the app does not delete the copy's versions: the copy is a backup.
    delete_marker_replication {
      status = "Disabled"
    }
    destination {
      bucket        = aws_s3_bucket.files_copy[0].arn
      storage_class = "STANDARD_IA"
    }
  }

  depends_on = [aws_s3_bucket_versioning.files, aws_s3_bucket_versioning.files_copy]
}
