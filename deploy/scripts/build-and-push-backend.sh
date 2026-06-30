#!/usr/bin/env bash
set -euo pipefail

if [[ $# -ne 1 ]]; then
    echo "用法: $0 <镜像仓库地址/xiaov-backend:版本>" >&2
    exit 1
fi

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "${SCRIPT_DIR}/../.." && pwd)"
IMAGE_TAG="$1"

docker buildx build \
    --platform linux/amd64 \
    --file "${PROJECT_ROOT}/backend/Dockerfile" \
    --tag "${IMAGE_TAG}" \
    --push \
    "${PROJECT_ROOT}/backend"
