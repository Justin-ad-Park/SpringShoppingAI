# 실습 10-09. 키워드로 후보를 좁힌 뒤 질문으로 정책 검색하기

[10-9 교재](../../docs/lessons/10-rag/09-keyword-metadata.md)

애플리케이션 시작 시 학습용 컬렉션을 삭제·재생성하고 정책 파일 8개를 읽어 키워드를 추출하고 저장합니다. `반품` 키워드로 여러 정책을 조회한 뒤, **그 정책 ID 목록 안에서만** 질문과 가까운 정책을 벡터 검색합니다. 검색 실습은 테스트로 실행하며 HTTP Controller는 없습니다.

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
| 검색: 1차 후보 조회 → 2차 유사도 검색, 전체 검색과 비교 | [Lesson09PolicySearchService](src/main/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09PolicySearchService.java) |
| 정책 원문 | [policies](src/main/resources/policies) |
| Qdrant 전용 조회·인덱스 보조 코드 | [QdrantPolicyMetadataSearch](src/main/java/com/example/ailearning/l10keywords/qdrant/QdrantPolicyMetadataSearch.java) |

두 Service를 먼저 읽고, Qdrant의 페이지 조회나 응답 변환이 궁금할 때 보조 코드를 확인합니다.<br>
`KeywordMetadataApplication`의 `ApplicationRunner`가 시작 시 `indexingService.recreatePolicyIndex()`를 호출합니다.<br>
테스트는 `searchService.findAllPolicies()`로 저장된 정책을 읽고 검색합니다.<br>
색인 Service의 파일 읽기·키워드 추가 메서드는 `private`이며 호출부에서 처리 순서를 조합하지 않습니다.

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

- `excerpt_keywords`를 나눠 각 원소 앞뒤의 공백·중복을 정리한 `keywords` 목록이 저장되는지 확인합니다.
- 키워드만 조회할 때 모델 요청이 늘어나지 않고 반품 정책 4개가 반환되는지 확인합니다.
- 같은 필드에서 키워드 값만 `도서산간`으로 바꿔 다른 주제도 조회할 수 있는지 확인합니다.
- 이전 문서를 하나 더 저장한 뒤 초기화하면 해당 문서가 사라지고 정책 파일 8개가 새로 색인되는지 확인합니다.
- 같은 질문과 `topK=4`로 전체 정책 검색과 반품 키워드로 범위를 제한한 검색을 각각 실행합니다. 고정 벡터 설정에서 전체 검색은 배송·환불 정책 4개를, 키워드로 제한한 검색은 반품 정책 4개를 반환하는지 비교합니다. 실제 모델의 정확도 향상이나 인덱스 유무에 따른 성능을 측정하는 테스트는 아닙니다.
- 없는 키워드는 빈 후보·빈 결과로 끝나고 질문 임베딩도 생략하는지 확인합니다.

## 테스트. 실제 OpenAI와 실제 Qdrant

루트 `.env`에 `OPENAI_API_KEY`, `OPENAI_MODEL`, `OPENAI_EMBEDDING_MODEL`을 준비합니다. 키워드 추출에는 채팅 모델을, 문서·질문 벡터 생성에는 임베딩 모델을 사용합니다. 실제 API 사용량이 발생합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-09-keyword-metadata:test --tests '*Lesson09KeywordMetadataOpenAiLiveTest'
```

[Live 테스트](src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09KeywordMetadataOpenAiLiveTest.java)는 앱 시작 과정에서 `learning10_keyword_policies`를 삭제·재생성하고 정책 8개를 매번 새로 적재합니다. 해당 실행의 세 테스트가 정책을 공유하며, 종료 후에는 Dashboard에서 확인하도록 남깁니다. 출력에서 다음을 확인합니다.

1. 각 정책의 실제 추출 문자열과 검색용 키워드 목록.
2. 1차 `반품` 후보의 ID·제목·키워드와 전체 대비 후보 수.
3. 불량 비용·신청 기한·단순 변심 배송비 질문에 대한 전체 검색과 후보 내 검색의 점수·순위.
4. 키워드 조회 시간, 전체 검색 시간, 후보 검색 시간, 1·2차 합계 시간.

Live는 핵심 반품 정책들이 후보에 포함되는지와 세 질문의 1위 정책을 검증합니다. 키워드 누락이나 순위 오류는 테스트 실패로 드러나며 추출 결과를 임의로 보정하지 않습니다. 자연어 키워드 전체나 점수·시간을 고정값으로 비교하지 않습니다.

시간에는 질문 임베딩 API 통신도 포함되며, 워밍업·반복 측정을 한 성능 벤치마크가 아닙니다. 후보 수 감소를 실제 벡터 연산 횟수 감소나 응답 시간 개선율로 해석하지 않습니다.

앱·Live의 컬렉션은 `learning10_keyword_policies`, 로컬 테스트의 컬렉션은 `learning10_keyword_policies_local`로 고정합니다. 두 컬렉션 모두 시작할 때 초기화하고 종료할 때는 남깁니다. 결과는 [Qdrant Dashboard](http://127.0.0.1:6333/dashboard)에서 확인할 수 있습니다. 같은 컬렉션을 사용하는 앱·Live 또는 로컬 테스트는 동시에 실행하지 않습니다.

## 실행 JAR 빌드와 종료

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-09-keyword-metadata:compileTestJava :Spring-AI-Agent-Learning:labs:10-09-keyword-metadata:bootJar
bash Spring-AI-Agent-Learning/labs/10-09-keyword-metadata/runShell/stop-qdrant.sh
```

필터 없는 `test`·`build`에는 Live도 포함됩니다. 평소에는 위와 같이 클래스 이름으로 선택 실행합니다. `bootRun`은 학습용 컬렉션을 초기화하고 정책을 색인하며, 검색은 위 테스트에서 실행합니다.
