# Shared secret of the sample inventory webhook (InventoryWebhook): the inventory system signs each
# message with it, and the backend reads it as INVENTORY_WEBHOOK_SECRET. Generated here, kept in
# Secrets Manager and never written to Terraform state. Give its value to the sender (copy it from
# the Secrets Manager console); without the secret the endpoint answers 404.
#
# To rotate it without losing messages, let the sender sign with both the old and the new secret
# for a while (Standard Webhooks allows several signatures in one header), then bump the version.

ephemeral "random_password" "inventory_webhook" {
  length  = 48
  special = false
}

resource "aws_secretsmanager_secret" "inventory_webhook" {
  name                    = "${local.prefix}/inventory-webhook"
  recovery_window_in_days = var.deletion_protection ? 30 : 0
}

resource "aws_secretsmanager_secret_version" "inventory_webhook" {
  secret_id                = aws_secretsmanager_secret.inventory_webhook.id
  secret_string_wo         = ephemeral.random_password.inventory_webhook.result
  secret_string_wo_version = 1
}
