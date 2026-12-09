# 실습 10-09 보충. 자동 키워드 추출과 검색 시간 비교

[10-9 기본 교재](../../docs/lessons/10-rag/09-keyword-metadata.md) · [문서에서 키워드 추출하기](../../docs/lessons/10-rag/09-keyword-metadata/keyword-enrichment.md) · [검색 시간 비교하기](../../docs/lessons/10-rag/09-keyword-metadata/search-performance.md)

| 읽을 코드 | 확인할 내용 |
|---|---|
| [Lesson09PolicyIndexingService](src/main/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09PolicyIndexingService.java) | 정책 파일 8건의 키워드를 모델로 추출해 목록으로 저장 |
| [QdrantPolicyStore](src/main/java/com/example/ailearning/l10keywords/qdrant/QdrantPolicyStore.java) | `keywords` 필터 색인 준비와 문서 적재 |
| [Lesson09PolicySearchService](src/main/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09PolicySearchService.java) | 전체 검색과 `keywords` 필터 포함 검색 |
| [Lesson09KeywordSearchPerformanceOpenAiLiveTest](src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09KeywordSearchPerformanceOpenAiLiveTest.java) | 같은 질문 벡터로 두 방식의 검색 시간 측정 |

## 준비

기본 실습과 [같은 Qdrant 컨테이너](../10-09-keyword-metadata/runShell/README.md)를 사용합니다. Docker Desktop을 실행하고 저장소 루트에서 시작합니다.

```bash
bash Spring-AI-Agent-Learning/labs/10-09-keyword-metadata/runShell/start-qdrant.sh
```

> [!WARNING]
> **[⚠️ 주의] 보충 앱·Live의 학습용 컬렉션 초기화**
>
> 보충 앱을 `bootRun`으로 실행하거나 키워드 비교 Live를 실행하면 `learning10_keyword_policies`를 삭제하고 다시 색인합니다.
> 성능 비교 Live는 `learning10_keyword_search_performance`를 사용합니다.
> 두 설정에는 실습 전용 컬렉션을 사용하세요.

## 테스트. 고정 모델 응답과 실제 Qdrant

[로컬 테스트](src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09KeywordMetadataLocalModelTest.java)는 고정 키워드·임베딩 응답으로 두 검색을 비교합니다. 존재하지 않는 키워드의 빈 결과, 반복 검색 시 질문 벡터 재사용도 확인합니다. OpenAI API 키는 필요 없습니다. 실행마다 별도 Qdrant 컬렉션을 만들고 테스트 종료 시 삭제합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-09-keyword-metadata-extra:test --tests '*Lesson09KeywordMetadataLocalModelTest'
```

## 테스트. 실제 OpenAI와 실제 Qdrant

루트 `.env`에 `OPENAI_API_KEY`, `OPENAI_MODEL`, `OPENAI_EMBEDDING_MODEL`을 준비합니다. 문서 키워드 추출에 채팅 모델을 사용하고, 문서와 질문의 벡터 생성에 임베딩 모델을 사용합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-09-keyword-metadata-extra:test --tests '*Lesson09KeywordMetadataOpenAiLiveTest'
```

[키워드 비교 Live 테스트](src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09KeywordMetadataOpenAiLiveTest.java)에서 출력하는 정책별 키워드와 검색 순위를 읽습니다. 테스트는 반품 질문 세 가지의 필터 검색 1위와 없는 키워드의 빈 결과를 확인합니다.

## 선택 실험. 검색 시간 비교

실행 방법과 측정 조건은 [성능 비교 교재](../../docs/lessons/10-rag/09-keyword-metadata/search-performance.md)에 있습니다. 더미 정책 1,000건을 실제로 임베딩하므로 준비 시간과 OpenAI 사용량이 늘어납니다.

일반 `test` 및 `build`에는 키워드 비교 Live 테스트도 포함됩니다. 키 없이 검증할 때는 로컬 테스트 클래스를 지정하고, JAR 생성만 필요할 때는 `bootJar`를 실행합니다.
