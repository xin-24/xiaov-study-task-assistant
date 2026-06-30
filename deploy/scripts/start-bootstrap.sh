#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
DEPLOY_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"

if [[ ! -f "${DEPLOY_DIR}/.env" || ! -f "${DEPLOY_DIR}/backend.env" ]]; then
    echo "请先复制并填写 deploy/.env 与 deploy/backend.env" >&2
    exit 1
fi

docker compose \
    --env-file "${DEPLOY_DIR}/.env" \
    --file "${DEPLOY_DIR}/compose.prod.yml" \
    --profile bootstrap \
    up --detach backend nginx-bootstrap
