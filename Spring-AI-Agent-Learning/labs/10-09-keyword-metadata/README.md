# 실습 10-09. 키워드로 후보를 좁힌 뒤 질문으로 정책 검색하기

[10-9 교재](../../docs/lessons/10-rag/09-keyword-metadata.md)

정책 파일 8개를 읽고 키워드를 추출해 Qdrant에 저장합니다. `반품` 키워드로 여러 정책을 조회한 뒤, **그 정책 ID 목록 안에서만** 질문과 가까운 정책을 벡터 검색합니다. 테스트가 실습 진입점이며 HTTP Controller는 없습니다.

## 먼저 읽을 코드

| 학습 내용 | 코드 |
|---|---|
| 파일 → Document → 키워드 문자열 → 목록 | [Lesson09KeywordDocumentService](src/main/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09KeywordDocumentService.java) |
| 저장 → 1차 후보 조회 → 2차 유사도 검색 | [Lesson09KeywordSearchService](src/main/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09KeywordSearchService.java) |
| 정책 원문 | [policies](src/main/resources/policies) |
| Qdrant 전용 조회·인덱스 보조 코드 | [QdrantPolicyMetadataSearch](src/main/java/com/example/ailearning/l10keywords/qdrant/QdrantPolicyMetadataSearch.java) |

두 Service를 먼저 읽고, Qdrant의 페이지 조회나 응답 변환이 궁금할 때 보조 코드를 확인합니다.

## 준비

기존 Docker Desktop을 실행하고 저장소 루트에서 Qdrant를 시작합니다.

```bash
bash Spring-AI-Agent-Learning/labs/10-09-keyword-metadata/runShell/start-qdrant.sh
```

[실행·종료 안내](runShell/README.md)에서 컨테이너·볼륨·포트 변경 방법을 확인합니다. 기본 gRPC 주소는 `127.0.0.1:6334`이며 연결 설정은 [application.yml](src/main/resources/application.yml)에 있습니다.

## 테스트. 고정 모델 응답과 실제 Qdrant

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-09-keyword-metadata:test --tests '*Lesson09KeywordMetadataLocalModelTest'
```

[로컬 테스트](src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09KeywordMetadataLocalModelTest.java)는 `.env`를 읽지 않으며 API 키가 필요 없습니다. 키워드·임베딩 모델의 HTTP 응답만 고정합니다. **Qdrant는 실제 컨테이너가 필요합니다.**

- `excerpt_keywords`를 나눠 각 원소 앞뒤의 공백·중복을 정리한 `keywords` 목록이 저장되는지 확인합니다.
- 키워드만 조회할 때 모델 요청이 늘어나지 않고 반품 정책 4개가 반환되는지 확인합니다.
- 같은 필드에서 키워드 값만 `도서산간`으로 바꿔 다른 주제도 조회할 수 있는지 확인합니다.
- 같은 질문과 `topK=4`로 전체 정책 검색과 반품 키워드로 범위를 제한한 검색을 각각 실행합니다. 고정 벡터 설정에서 전체 검색은 배송·환불 정책 4개를, 키워드로 제한한 검색은 반품 정책 4개를 반환하는지 비교합니다. 실제 모델의 정확도 향상이나 인덱스 유무에 따른 성능을 측정하는 테스트는 아닙니다.
- 없는 키워드는 빈 후보·빈 결과로 끝나고 질문 임베딩도 생략하는지 확인합니다.

## 테스트. 실제 OpenAI와 실제 Qdrant

루트 `.env`에 `OPENAI_API_KEY`, `OPENAI_MODEL`, `OPENAI_EMBEDDING_MODEL`을 준비합니다. 키워드 추출에는 채팅 모델을, 문서·질문 벡터 생성에는 임베딩 모델을 사용합니다. 실제 API 사용량이 발생합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-09-keyword-metadata:test --tests '*Lesson09KeywordMetadataOpenAiLiveTest'
```

[Live 테스트](src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09KeywordMetadataOpenAiLiveTest.java)는 정책 8개를 한 번 적재하고 세 테스트에서 재사용합니다. 출력에서 다음을 확인합니다.

1. 각 정책의 실제 추출 문자열과 검색용 키워드 목록.
2. 1차 `반품` 후보의 ID·제목·키워드와 전체 대비 후보 수.
3. 불량 비용·신청 기한·단순 변심 배송비 질문에 대한 전체 검색과 후보 내 검색의 점수·순위.
4. 키워드 조회 시간, 전체 검색 시간, 후보 검색 시간, 1·2차 합계 시간.

Live는 핵심 반품 정책들이 후보에 포함되는지와 세 질문의 1위 정책을 검증합니다. 키워드 누락이나 순위 오류는 테스트 실패로 드러나며 추출 결과를 임의로 보정하지 않습니다. 자연어 키워드 전체나 점수·시간을 고정값으로 비교하지 않습니다.

시간에는 질문 임베딩 API 통신도 포함되며, 워밍업·반복 측정을 한 성능 벤치마크가 아닙니다. 후보 수 감소를 실제 벡터 연산 횟수 감소나 응답 시간 개선율로 해석하지 않습니다.

각 테스트 클래스는 고유한 컬렉션을 만들고 종료 때 삭제합니다. 다른 실습의 컬렉션은 삭제하지 않습니다. 기본 앱 컬렉션 `learning10_keyword_policies`와도 분리합니다. 실행 후 컬렉션이 보이지 않아도 컨테이너·볼륨은 남습니다.

## 실행 JAR 빌드와 종료

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-09-keyword-metadata:compileTestJava :Spring-AI-Agent-Learning:labs:10-09-keyword-metadata:bootJar
bash Spring-AI-Agent-Learning/labs/10-09-keyword-metadata/runShell/stop-qdrant.sh
```

필터 없는 `test`·`build`에는 Live도 포함됩니다. 평소에는 위와 같이 클래스 이름으로 선택 실행합니다. `bootRun`은 연결용 Spring 애플리케이션만 시작하며, 위 테스트가 문서 적재와 검색을 실행합니다.
