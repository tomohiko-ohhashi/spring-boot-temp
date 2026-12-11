# VAPID key pair for Web Push (the backend reads VAPID_PUBLIC_KEY and VAPID_PRIVATE_KEY). Generated
# here, kept in Secrets Manager as one JSON secret and never written to Terraform state.
#
# Browsers subscribe with the public key, so changing the pair (a new secret_string_wo_version)
# stops pushes until each user opens the app again, which subscribes their browser anew. Unlike
# the MFA key, nothing is lost for good; still, keep the version at 1 unless the key leaked.

ephemeral "tls_private_key" "vapid" {
  algorithm   = "ECDSA"
  ecdsa_curve = "P256"
}

resource "aws_secretsmanager_secret" "vapid" {
  name                    = "${local.prefix}/vapid"
  recovery_window_in_days = var.deletion_protection ? 30 : 0
}

resource "aws_secretsmanager_secret_version" "vapid" {
  secret_id = aws_secretsmanager_secret.vapid.id
  # The backend reads PEM as well as the base64url form that web-push tools print.
  secret_string_wo = jsonencode({
    public_key  = ephemeral.tls_private_key.vapid.public_key_pem
    private_key = ephemeral.tls_private_key.vapid.private_key_pem_pkcs8
  })
  secret_string_wo_version = 1
}
