# Qdrant 실행·종료

기존 Docker Desktop을 실행한 뒤 저장소 루트에서 사용합니다. 새 Docker를 설치하지 않습니다.

```bash
bash Spring-AI-Agent-Learning/labs/10-09-keyword-metadata/runShell/start-qdrant.sh
bash Spring-AI-Agent-Learning/labs/10-09-keyword-metadata/runShell/stop-qdrant.sh
```

시작 스크립트는 컨테이너를 생성하거나 재사용하고 `/readyz`가 준비됐는지 확인합니다. Docker CLI·Compose와 `curl`이 필요합니다.

| 항목 | 값 |
|---|---|
| 이미지 | `qdrant/qdrant:v1.18.2` (Spring AI가 사용하는 Qdrant Java 클라이언트 1.18.0과 같은 minor 버전) |
| Compose 프로젝트 | `learning10-keywords` |
| 컨테이너 | `learning10-keywords-qdrant` |
| 볼륨 | `learning10-keywords-qdrant-data` → `/qdrant/storage` |
| REST API | `http://127.0.0.1:6333` |
| 관리 화면 | [Qdrant Dashboard](http://127.0.0.1:6333/dashboard) |
| Spring AI의 gRPC 연결 | `127.0.0.1:6334` |

컨테이너와 볼륨은 Docker Desktop의 Containers·Volumes에서 확인할 수 있습니다. 종료 스크립트는 컨테이너만 중지하며 데이터는 유지합니다. 포트는 로컬 컴퓨터에서만 접근하도록 바인딩합니다.

## 포트가 사용 중인 경우

```bash
QDRANT_HTTP_PORT=16333 QDRANT_GRPC_PORT=16334 \
  bash Spring-AI-Agent-Learning/labs/10-09-keyword-metadata/runShell/start-qdrant.sh
```

테스트에도 `QDRANT_GRPC_PORT=16334`를 전달합니다. 관리 화면 주소는 `http://127.0.0.1:16333/dashboard`가 됩니다. 스크립트가 부모 터미널의 환경 변수를 바꾸지는 않습니다.

## 데이터와 테스트 컬렉션

> [!WARNING]
> **[⚠️ 주의] 학습용 앱·테스트 시작 시 기존 데이터 삭제**
>
> 앱·기본 Live는 `learning10_keyword_policies`, 로컬 테스트는 `learning10_keyword_policies_local`을 매번 삭제·재생성합니다.<br>
> 선택 성능 실험은 `learning10_keyword_search_performance`를 별도로 삭제·재생성하고 더미를 포함한 1,008개 문서를 저장합니다.<br>
> 기존 데이터가 사라지는 학습용 구성입니다. 상용 컬렉션을 지정하거나 상용 서비스에 이 초기화 코드를 적용하면 안 됩니다.

컬렉션 이름은 고정이며, 종료할 때는 Dashboard에서 결과를 확인하도록 남깁니다. 강제 종료되더라도 다음 앱·테스트 시작 시 같은 컬렉션을 초기화합니다. 컨테이너와 볼륨은 실행·종료 스크립트가 재사용하며, 위 컬렉션 외의 데이터는 초기화 대상이 아닙니다. 같은 컬렉션을 사용하는 실행은 동시에 하지 않습니다.

실제 OpenAI 호출 여부와 테스트 선택 명령은 [실습 README](../README.md)에 있습니다.
