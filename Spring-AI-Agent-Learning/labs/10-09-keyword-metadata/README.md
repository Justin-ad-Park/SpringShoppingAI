# 실습 10-09. Qdrant에서 정책 유형으로 벡터 검색 범위 좁히기

[10-9 교재](../../docs/lessons/10-rag/09-keyword-metadata.md)

| 먼저 읽을 코드 | 확인할 내용 |
|---|---|
| [Lesson09PolicyDocuments](src/main/java/com/example/ailearning/l10metadata/lesson09_metadata/Lesson09PolicyDocuments.java) | 문서 세 건의 원문과 정책 유형 |
| [MetadataFilterApplication](src/main/java/com/example/ailearning/l10metadata/MetadataFilterApplication.java) | Qdrant의 `policy_type` 색인과 Spring AI 문서 저장 |
| [Lesson09PolicySearchService](src/main/java/com/example/ailearning/l10metadata/lesson09_metadata/Lesson09PolicySearchService.java) | 질문과 정책 유형 조건을 같은 검색 요청에 전달 |

## 준비

Docker Desktop을 실행하고 저장소 루트에서 Qdrant를 시작합니다.

```bash
bash Spring-AI-Agent-Learning/labs/10-09-keyword-metadata/runShell/start-qdrant.sh
```

기본 gRPC 포트는 `6334`입니다. 포트 변경과 종료는 [Qdrant 실행 안내](runShell/README.md)에서 확인합니다.

## 로컬 테스트로 필터 비교하기

[Lesson09MetadataFilterLocalModelTest](src/test/java/com/example/ailearning/l10metadata/lesson09_metadata/Lesson09MetadataFilterLocalModelTest.java)는 실제 Qdrant와 고정된 임베딩 응답을 사용합니다. OpenAI API 키는 필요 없습니다. 테스트가 실행마다 만든 컬렉션은 종료할 때 삭제합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-09-keyword-metadata:test --tests '*Lesson09MetadataFilterLocalModelTest'
```

콘솔의 `전체 검색:`과 `RETURN 필터:`에서 두 검색에 나온 정책 ID를 비교합니다. 두 번째 테스트는 불량 반품 정책의 유형을 잠시 빼고 검색 결과가 어떻게 바뀌는지 확인합니다.

## 실제 임베딩으로 확인하기

루트 `.env`에 `OPENAI_API_KEY`와 `OPENAI_EMBEDDING_MODEL`을 입력합니다. 문서와 질문의 임베딩에 실제 API 사용량이 발생합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-09-keyword-metadata:test --tests '*Lesson09MetadataFilterOpenAiLiveTest'
```

[Live 테스트](src/test/java/com/example/ailearning/l10metadata/lesson09_metadata/Lesson09MetadataFilterOpenAiLiveTest.java)는 검색 결과가 반품 정책 두 건인지 확인합니다. 실제 모델에 따라 순위와 점수는 달라질 수 있습니다.

`bootRun`으로 앱을 직접 실행하면 `learning10_policy_type_metadata`에 같은 ID로 샘플 정책을 적재합니다. 검색은 위 테스트에서 실행합니다.

## 선택 보충

자동 키워드 추출과 성능 측정은 [10-09 보충 모듈](../10-09-keyword-metadata-extra/README.md)에서 따로 실행합니다.
