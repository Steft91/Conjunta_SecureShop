#!/usr/bin/env bash
set -euo pipefail

: "${GATEWAY_URL:=http://localhost:8088}"
: "${ACCESS_TOKEN:?Define ACCESS_TOKEN}"
: "${USER_ID:?Define USER_ID}"
: "${PRODUCT_ID:?Define PRODUCT_ID}"

curl --fail-with-body --silent --show-error \
  -X POST "${GATEWAY_URL}/api/v1/orders" \
  -H "Authorization: Bearer ${ACCESS_TOKEN}" \
  -H "Content-Type: application/json" \
  -d "{\"userId\":\"${USER_ID}\",\"observations\":\"Orden de demostracion\",\"items\":[{\"productId\":\"${PRODUCT_ID}\",\"productSku\":\"IGNORADO\",\"productName\":\"IGNORADO\",\"unitPrice\":0.01,\"quantity\":1}]}"
