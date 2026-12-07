#!/usr/bin/env bash
# 기존 Docker Desktop에서 실습 전용 Qdrant를 시작하고 준비 상태를 확인한다.
set -euo pipefail
SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"

if ! command -v docker >/dev/null 2>&1 || ! docker info >/dev/null 2>&1; then
    echo "기존 Docker Desktop을 먼저 실행해 주세요." >&2
    exit 1
fi

docker compose -f "$SCRIPT_DIR/compose.yml" up -d qdrant
QDRANT_ADDRESS="$(docker compose -f "$SCRIPT_DIR/compose.yml" port qdrant 6333)"
for ((attempt=1; attempt<=30; attempt++)); do
    if curl --fail --silent "http://$QDRANT_ADDRESS/readyz" >/dev/null; then
        echo "Qdrant 준비 완료: http://$QDRANT_ADDRESS/dashboard"
        exit 0
    fi
    sleep 1
done

echo "Qdrant가 준비되지 않았습니다. docker compose logs로 상태를 확인하세요." >&2
exit 1
