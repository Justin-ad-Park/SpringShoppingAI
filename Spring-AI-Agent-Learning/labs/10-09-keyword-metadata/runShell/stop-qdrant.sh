#!/usr/bin/env bash
# 실습 전용 컨테이너만 중지한다. 컨테이너와 볼륨의 데이터는 유지한다.
set -euo pipefail
SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
docker compose -f "$SCRIPT_DIR/compose.yml" stop qdrant
echo "Qdrant를 중지했습니다. 다음 시작에서 기존 컨테이너와 볼륨을 재사용합니다."
