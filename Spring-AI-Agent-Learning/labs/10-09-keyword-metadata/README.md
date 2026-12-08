# 실습 10-09. 키워드로 후보를 좁힌 뒤 질문으로 정책 검색하기

[10-9 교재](../../docs/lessons/10-rag/09-keyword-metadata.md)

애플리케이션 시작 시 학습용 컬렉션을 삭제·재생성하고 정책 파일 8개를 읽어 키워드를 추출하고 저장합니다. 핵심은 **키워드 필터와 벡터 검색을 한 Qdrant 요청으로 전달하는 것**입니다. 비교 대상은 ① 전체 벡터 검색과 ③ 키워드 필터 포함 검색입니다. 검색 실습은 테스트로 실행하며 HTTP Controller는 없습니다.

> [!WARNING]
> **[⚠️ 주의] 학습용 전용 컬렉션을 매번 삭제합니다 — 상용 서비스에 적용 금지**
>
> 앱·Live 시작 시 `learning10_keyword_policies`의 기존 데이터가 모두 삭제됩니다.<br>
> 로컬 테스트는 별도 컬렉션 `learning10_keyword_policies_local`을 같은 방식으로 초기화합니다.<br>
> 이 코드는 학습을 위한 구성입니다. **상용 서비스의 데이터를 시작할 때마다 삭제하면 안 됩니다.**<br>
> 앱·Live는 매번 키워드 추출·문서 임베딩을 다시 수행하므로 OpenAI API 사용량이 발생합니다.

## 먼저 읽을 코드

| 학습 내용 | 코드 |
|---|---|
| 색인: 파일 읽기 → 키워드 추출·목록 변환 → 색인 생성·문서 저장 | [Lesson09PolicyIndexingService](src/main/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09PolicyIndexingService.java) |
| 검색: 전체 벡터 검색과 키워드 필터 포함 검색 | [Lesson09PolicySearchService](src/main/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09PolicySearchService.java) |
| 정책 원문 | [policies](src/main/resources/policies) |
| Qdrant 컬렉션·색인·문서 관리와 전체 메타데이터 조회 | [QdrantPolicyStore](src/main/java/com/example/ailearning/l10keywords/qdrant/QdrantPolicyStore.java) |

두 Service를 먼저 읽고, Qdrant의 페이지 조회나 응답 변환이 궁금할 때 보조 코드를 확인합니다.<br>
`KeywordMetadataApplication`의 `ApplicationRunner`가 시작 시 `indexingService.recreatePolicyIndex()`를 호출합니다.<br>
테스트는 검색 Service에 키워드·질문·반환 상한을 전달합니다. 후보 목록을 직접 조회하거나 전달하지 않습니다.<br>
두 검색 방식은 모두 `Lesson09PolicySearchService`에서 읽을 수 있습니다. Store는 컬렉션·문서 관리와 출력·정책 수 확인용 메타데이터 조회를 담당합니다.<br>
색인 Service의 파일 읽기·키워드 추가 메서드는 `private`이며 호출부에서 처리 순서를 조합하지 않습니다.

`QdrantPolicyStore.storePolicies()`가 필터 색인 생성과 `VectorStore.add()` 호출을 묶습니다. 색인 Service가 Qdrant SDK와 `VectorStore`를 각각 조합하지 않아도 되도록 저장 절차를 Store에 모았습니다.

## 준비

기존 Docker Desktop을 실행하고 저장소 루트에서 Qdrant를 시작합니다.

```bash
bash Spring-AI-Agent-Learning/labs/10-09-keyword-metadata/runShell/start-qdrant.sh
```

[실행·종료 안내](runShell/README.md)에서 컨테이너·볼륨·포트 변경 방법을 확인합니다. 기본 gRPC 주소는 `127.0.0.1:6334`이며 연결 설정은 [application.yml](src/main/resources/application.yml)에 있습니다.

색인 준비만 먼저 실행하려면 다음 명령을 사용합니다. 기존 컬렉션을 지우고 정책을 새로 준비합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-09-keyword-metadata:bootRun
```

실행 로그의 `학습용 컬렉션을 다시 생성하고 정책 8개를 색인했습니다.`로 준비 상태를 확인합니다.

## 테스트. 고정 모델 응답과 실제 Qdrant

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-09-keyword-metadata:test --tests '*Lesson09KeywordMetadataLocalModelTest'
```

[로컬 테스트](src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09KeywordMetadataLocalModelTest.java)는 `.env`를 읽지 않으며 API 키가 필요 없습니다. 키워드·임베딩 모델의 HTTP 응답만 고정합니다. **Qdrant는 실제 컨테이너가 필요합니다.**

- 같은 질문과 `topK=4`로 두 검색 메서드를 비교합니다. 고정 벡터에서 단순 검색은 배송·환불 정책 4개를, ③은 반품 정책 4개를 반환하는지 검증합니다. 실제 모델의 정확도 향상을 측정하는 테스트는 아닙니다.
- 없는 키워드는 ③에서 빈 결과를 반환하는지 검증합니다.
- 기존 두 검색 메서드를 총 16회 실행해도 임베딩 HTTP 요청은 질문을 준비하는 1건만 추가되는지 확인합니다.

후보만 조회하는 테스트는 두지 않으며, 로컬 테스트는 총 3개입니다.

## 테스트. 실제 OpenAI와 실제 Qdrant

루트 `.env`에 `OPENAI_API_KEY`, `OPENAI_MODEL`, `OPENAI_EMBEDDING_MODEL`을 준비합니다. 키워드 추출에는 채팅 모델을, 문서·질문 벡터 생성에는 임베딩 모델을 사용합니다. 실제 API 사용량이 발생합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-09-keyword-metadata:test --tests '*Lesson09KeywordMetadataOpenAiLiveTest'
```

[Live 테스트](src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09KeywordMetadataOpenAiLiveTest.java)는 앱 시작 과정에서 `learning10_keyword_policies`를 삭제·재생성하고 정책 8개를 매번 새로 적재합니다. 해당 클래스의 모든 사례가 정책을 공유하며, 종료 후에는 Dashboard에서 확인하도록 남깁니다. 출력에서 다음을 확인합니다.

1. 검색된 정책의 실제 추출 문자열과 검색용 키워드 목록.
2. 불량 비용·신청 기한·단순 변심 배송비 질문에 대한 ①·③의 검색 점수·순위.

Live는 `searchByVector()`와 `searchWithKeywordFilter()`에 같은 질문과 반환 상한을 전달합니다. ①은 전체 검색의 반환 개수를, ③은 반품 정책 네 개와 질문별 1위 정책을 검증합니다. 키워드 누락이나 순위 오류는 테스트 실패로 드러나며 추출 결과를 임의로 보정하지 않습니다. 자연어 키워드 전체나 점수를 고정값으로 비교하지 않습니다.

`policySearchCases()`가 제공하는 질문·기대 정책 ID로 매개변수 테스트를 실행합니다. 질문 3개와 빈 결과 테스트 1개로 총 4개입니다. 질문을 추가할 때는 이 목록에 한 행을 추가합니다. 검색 결과 출력은 `PolicySearchPrinter`가 담당하며, 기본 Live에는 성능 측정 코드를 넣지 않습니다.

앱·기본 Live의 컬렉션은 `learning10_keyword_policies`, 로컬 테스트의 컬렉션은 `learning10_keyword_policies_local`로 고정합니다. 두 컬렉션 모두 시작할 때 초기화하고 종료할 때는 남깁니다. 결과는 [Qdrant Dashboard](http://127.0.0.1:6333/dashboard)에서 확인할 수 있습니다. 같은 컬렉션을 사용하는 실행은 동시에 하지 않습니다.

## 선택 실험. 더미 정책 1,000개 추가 전후의 검색 시간 비교

[Lesson09KeywordSearchPerformanceOpenAiLiveTest](src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09KeywordSearchPerformanceOpenAiLiveTest.java)는 기본 8개와 더미 추가 후 1,008개에서 반품 후보 4개를 대상으로 검색 시간을 비교합니다.

> [!WARNING]
> **[⚠️ 주의] 비교 전용 컬렉션 삭제·재생성과 추가 API 사용량**
>
> `learning10_keyword_search_performance`를 초기화하고 더미 1,000개도 실제 OpenAI로 임베딩합니다.<br>
> 이 실험 역시 기존 데이터를 삭제하는 학습용 코드이며 상용 서비스에 적용하면 안 됩니다.

현재 이 메서드의 `@Test`는 비용 절약을 위해 주석 처리되어 있습니다. 테스트를 수동으로 활성화한 경우에만 아래 명령을 사용합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-09-keyword-metadata:test --tests '*Lesson09KeywordSearchPerformanceOpenAiLiveTest' --rerun
```

- 다양한 배경 문구를 실행 시 생성하고, 더미의 키워드는 `[배경, 참고]`로 직접 지정합니다.
- 질문은 불량 상품 반품 비용이며, 측정 전에 실제 OpenAI로 질문 벡터를 한 번 생성합니다.
- 모든 검색은 같은 질문 벡터와 `topK=4`를 사용합니다. 기존 서비스의 검색 구현을 그대로 실행합니다.
- ① 전체 벡터 검색과 ③ 키워드 필터 포함 검색을 비교합니다. 두 방식 모두 Qdrant 요청은 한 번입니다.
- 측정 전 10회 미리 실행한 뒤 100회 측정한 중앙값·p95와 검색 1위를 출력합니다. 질문 임베딩 API 통신과 정책 문서의 준비·적재는 측정에서 제외합니다.
- 속도가 반드시 개선된다고 검증하지 않습니다. 후보 4개와 올바른 검색 결과를 검증합니다.

테스트는 `SearchPerformanceTestConfiguration`으로 검색 서비스와 측정 AOP를 연결하고 비교 진행 객체를 주입받습니다. `benchmark.compare(QUESTION, DUMMY_COUNT, TOP_K, PREPARATION_COUNT, SAMPLE_COUNT)` 한 번으로 비교 조건을 전달합니다.

- `Lesson09PolicySearchService`: 기본 실습과 동일한 두 검색 메서드를 사용합니다. 테스트 Aspect가 기존 메서드를 측정 대상으로 지정합니다.
- `SearchPerformanceAspect`: 준비 실행·반복 실행을 진행하고 AOP로 실행 시간을 수집해 통계를 계산합니다.
- `QuestionEmbeddingCache`: 준비한 질문 벡터를 비교 중에만 재사용합니다. 문서 임베딩과 비교 종료 후의 호출은 원래 모델을 사용합니다.
- `QdrantSearchBenchmark`: 문서 추가 전후의 비교 순서와 결과만 구성합니다.
- `PolicySearchPrinter`: 검색 결과와 성능 표를 출력합니다.

측정 전 미리 실행하는 10회는 초기 연결 준비 등의 영향을 줄이기 위한 것이며 통계에서 제외합니다. 질문 벡터는 준비 단계에서 한 번 생성하고, 기존 서비스의 `EmbeddingModel.embed(String)` 호출에 테스트용 AOP가 준비한 벡터를 반환합니다. 현재 기본 설정의 재사용 기대값은 440회입니다. 1,000개 성능 Live는 이번 변경에서 실행하지 않았으며, 수동 활성화 시 이 값을 검증합니다. 시간에는 Qdrant 왕복 통신과 Spring AI의 필터·응답 변환, 캐시 조회가 포함됩니다.


상세 조건과 결과 해석은 [교재의 선택 실험](../../docs/lessons/10-rag/09-keyword-metadata.md#선택-실험-더미-정책-1000개를-추가해-검색-시간-비교하기)에서 확인합니다. 기존 기본 Live 테스트에는 더미 문서를 추가하지 않습니다.

구조 정리 전에 기록한 1,008개 문서 조건에서 중앙값은 ① 0.996ms, ③ 0.659ms였습니다. 현재 두 방식으로 정리한 성능 Live의 재실행 결과는 아닙니다. 최신 로컬 검증에서는 검색 16회 동안 질문 준비용 임베딩 HTTP 요청 한 건만 발생하는지 확인합니다. 과거 성능 수치를 일반적인 속도 보장으로 해석하지 않습니다.

## 실행 JAR 빌드와 종료

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-09-keyword-metadata:compileTestJava :Spring-AI-Agent-Learning:labs:10-09-keyword-metadata:bootJar
bash Spring-AI-Agent-Learning/labs/10-09-keyword-metadata/runShell/stop-qdrant.sh
```

필터 없는 `test`·`build`에는 기본 Live가 포함됩니다. 더미 1,000개 실험은 현재 `@Test`가 주석 처리되어 있으며, 수동으로 활성화하면 전체 테스트에도 포함됩니다. 평소에는 위와 같이 클래스 이름으로 선택 실행합니다. `bootRun`은 학습용 컬렉션을 초기화하고 정책을 색인하며, 검색은 위 테스트에서 실행합니다.
