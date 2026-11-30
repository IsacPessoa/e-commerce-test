#!/usr/bin/env bash
# Buys one item as a visitor with Pix and walks the payment through its life, against a running stack:
# the order must wait for payment, hold the stock, and turn PAID once the (simulated) provider confirms.
# Usage: scripts/smoke-pix-order.sh [base-url]      (default http://localhost:8088)
set -euo pipefail

base="${1:-http://localhost:8088}"
api="$base/api"
json=(-H 'Content-Type: application/json')

field() { python3 -c "import json,sys; d=json.load(sys.stdin); print($1)"; }
fail() { echo "FAIL: $*" >&2; exit 1; }

# The visitor's cart is identified by a secret the browser makes up: 32 random bytes, base64url.
cart=$(head -c 32 /dev/urandom | base64 | tr '+/' '-_' | tr -d '=\n')

product=$(curl -fsS "$api/products" | field 'next(p for p in d if all(v["stockQuantity"] > 0 for v in p["variations"]))["variations"][0]["id"]')
stock_before=$(curl -fsS "$api/products" | field "next(v['stockQuantity'] for p in d for v in p['variations'] if v['id'] == $product)")

curl -fsS -X POST "$api/cart/items" "${json[@]}" -H "X-Cart-Token: $cart" \
  -d "{\"productVariationId\": $product, \"quantity\": 1}" > /dev/null

order=$(curl -fsS -X POST "$api/orders" "${json[@]}" -H "X-Cart-Token: $cart" -d '{
  "address": {"recipient": "Smoke Test", "cep": "01310100", "street": "Avenida Paulista", "number": "1000",
              "neighborhood": "Bela Vista", "city": "Sao Paulo", "state": "SP"},
  "guest": {"name": "Smoke Test", "email": "smoke@example.com"},
  "shippingMethod": "ECONOMICO",
  "payment": {"method": "PIX"}
}')

status=$(echo "$order" | field 'd["status"]')
[ "$status" = "AWAITING_PAYMENT" ] || fail "a new Pix order should wait for payment, got $status"
echo "$order" | field 'd["payment"]["pixCode"]' | grep -q '^000201' || fail "no Pix code in the order"

stock_held=$(curl -fsS "$api/products" | field "next(v['stockQuantity'] for p in d for v in p['variations'] if v['id'] == $product)")
[ "$stock_held" -eq $((stock_before - 1)) ] || fail "stock should be reserved: $stock_before -> $stock_held"

reference=$(echo "$order" | field 'd["payment"]["transactionId"]')
link=$(echo "$order" | field 'd["accessToken"]')

curl -fsS -X POST "$api/payments/fake/$reference/pay" > /dev/null

final=$(curl -fsS "$api/orders/guest/$link" | field 'd["status"]')
[ "$final" = "PAID" ] || fail "the paid order should be PAID, got $final"

echo "OK: Pix order waited ($status), reserved stock ($stock_before -> $stock_held) and settled ($final)"
