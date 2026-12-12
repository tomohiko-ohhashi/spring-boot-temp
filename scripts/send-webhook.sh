#!/usr/bin/env bash
# Sends one signed message to the local inventory webhook, the way the inventory system would
# (Standard Webhooks: HMAC-SHA256 over "id.timestamp.body").
#
#   scripts/send-webhook.sh                          # MUG-001 now costs 1500 yen
#   scripts/send-webhook.sh price-changed TEE-001 3000
#   scripts/send-webhook.sh discontinued STK-001
#
# Environment (defaults match application.yaml for local development; BACKEND_PORT and
# INVENTORY_WEBHOOK_SECRET are also read from .env):
#   BACKEND_URL               http://localhost:${BACKEND_PORT:-8080}
#   INVENTORY_WEBHOOK_SECRET  local-development-only-webhook-secret
#   WEBHOOK_ID                a new id each time; reuse one to see a repeat being ignored
#
# Needs curl and openssl (both come with Git Bash on Windows).
set -euo pipefail
cd "$(dirname "$0")/.."

# The same .env the backend reads (only the two values used here).
if [[ -f .env ]]; then
  for name in BACKEND_PORT INVENTORY_WEBHOOK_SECRET; do
    if [[ -z "${!name:-}" ]]; then
      value="$(sed -n "s/^$name=\([^#[:space:]]*\).*/\1/p" .env | tail -n 1 | tr -d '\r')"
      [[ -n "$value" ]] && export "$name=$value"
    fi
  done
fi

kind="${1:-price-changed}"
sku="${2:-MUG-001}"
price="${3:-1500}"

url="${BACKEND_URL:-http://localhost:${BACKEND_PORT:-8080}}/api/webhooks/inventory"
secret="${INVENTORY_WEBHOOK_SECRET:-local-development-only-webhook-secret}"
id="${WEBHOOK_ID:-msg_$(openssl rand -hex 12)}"
timestamp="$(date +%s)"
now="$(date -u +%Y-%m-%dT%H:%M:%SZ)"

case "$kind" in
  price-changed)
    body="{\"type\":\"product.price-changed\",\"timestamp\":\"$now\",\"data\":{\"sku\":\"$sku\",\"price\":$price}}"
    ;;
  discontinued)
    body="{\"type\":\"product.discontinued\",\"timestamp\":\"$now\",\"data\":{\"sku\":\"$sku\"}}"
    ;;
  *)
    echo "usage: $0 [price-changed SKU PRICE | discontinued SKU]" >&2
    exit 2
    ;;
esac

# A "whsec_" secret is base64 key bytes; any other secret is used as its UTF-8 bytes.
if [[ "$secret" == whsec_* ]]; then
  key_hex="$(printf '%s' "${secret#whsec_}" | openssl base64 -d -A | od -An -tx1 | tr -d ' \n')"
else
  key_hex="$(printf '%s' "$secret" | od -An -tx1 | tr -d ' \n')"
fi
signature="$(printf '%s' "$id.$timestamp.$body" |
  openssl dgst -sha256 -mac HMAC -macopt "hexkey:$key_hex" -binary | openssl base64 -A)"

echo "POST $url"
echo "$body"
curl -sS -o /dev/null -w "HTTP %{http_code}\n" -X POST "$url" \
  -H "Content-Type: application/json" \
  -H "webhook-id: $id" \
  -H "webhook-timestamp: $timestamp" \
  -H "webhook-signature: v1,$signature" \
  --data-binary "$body"
