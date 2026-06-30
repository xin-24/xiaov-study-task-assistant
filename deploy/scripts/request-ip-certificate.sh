#!/usr/bin/env bash
set -euo pipefail

if [[ $# -lt 2 || $# -gt 3 ]]; then
    echo "用法: $0 <服务器IP> <证书通知邮箱> [staging|production]" >&2
    exit 1
fi

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
DEPLOY_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"
SERVER_IP="$1"
CERTBOT_EMAIL="$2"
MODE="${3:-production}"
EXTRA_ARGS=()
CERT_NAME="${SERVER_IP}"

if [[ "${MODE}" == "staging" ]]; then
    EXTRA_ARGS+=(--staging)
    CERT_NAME="${SERVER_IP}-staging"
elif [[ "${MODE}" != "production" ]]; then
    echo "第三个参数只能是 staging 或 production" >&2
    exit 1
fi

docker compose \
    --env-file "${DEPLOY_DIR}/.env" \
    --file "${DEPLOY_DIR}/compose.prod.yml" \
    --profile tools \
    run --rm certbot certonly \
    --non-interactive \
    --agree-tos \
    --no-eff-email \
    --email "${CERTBOT_EMAIL}" \
    --preferred-profile shortlived \
    --webroot \
    --webroot-path /var/www/certbot \
    --ip-address "${SERVER_IP}" \
    --cert-name "${CERT_NAME}" \
    "${EXTRA_ARGS[@]}"
