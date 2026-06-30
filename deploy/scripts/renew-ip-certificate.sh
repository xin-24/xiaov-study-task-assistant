#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
DEPLOY_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"
COMPOSE=(docker compose --env-file "${DEPLOY_DIR}/.env" --file "${DEPLOY_DIR}/compose.prod.yml")

"${COMPOSE[@]}" --profile tools run --rm certbot renew --quiet
"${COMPOSE[@]}" exec --no-TTY nginx nginx -s reload
