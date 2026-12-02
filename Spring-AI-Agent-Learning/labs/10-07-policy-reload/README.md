# 실습 10-07. 변경된 정책을 VectorStore에 업데이트하기

[10-07 교재](../../docs/lessons/10-rag/07-policy-reload.md) · [Lesson07PolicyReloadService](src/main/java/com/example/ailearning/l10reload/lesson07_reload/Lesson07PolicyReloadService.java)

시작할 때 인자 없는 `loadPolicies()`로 기본 경로인 [before 폴더](src/main/resources/policies/before)를 적재합니다.<br>
`loadPolicies("policies/after/")`를 호출하면 [after 폴더](src/main/resources/policies/after)의 파일과 새 임베딩을 준비하고 검색 저장소를 바꿉니다.<br>
같은 “미개봉 상품 반품 기간은?”을 검색해 원문이 **7일 이내 → 14일 이내**로 바뀌는지 확인합니다.

## 테스트

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-07-policy-reload:test --tests '*Lesson07PolicyReloadLocalModelTest'
```

[로컬 테스트](src/test/java/com/example/ailearning/l10reload/lesson07_reload/Lesson07PolicyReloadLocalModelTest.java)는 고정 임베딩으로 실제 VectorStore를 검색하고 갱신 실패 뒤의 정책도 확인합니다.<br>
[Live 테스트](src/test/java/com/example/ailearning/l10reload/lesson07_reload/Lesson07PolicyReloadOpenAiLiveTest.java)는 실제 OpenAI 임베딩을 호출합니다. 클래스명으로 선택 실행하세요.

## 직접 실행

루트 `.env`에 `OPENAI_API_KEY`, `OPENAI_EMBEDDING_MODEL`을 준비합니다. 채팅 모델 설정은 필요 없습니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-07-policy-reload:bootRun
```

- `GET /api/policies/search?question=...`에서 검색 원문과 파일 경로를 확인합니다.
- `POST /api/policies/reload/after`로 새 정책을 적재하고, `POST /api/policies/reload/before`로 원복합니다.

기본 포트는 8127입니다. [교재의 curl 순서](../../docs/lessons/10-rag/07-policy-reload.md#직접-실행-앱을-다시-시작하지-않고-정책-바꾸기)를 따르면 같은 질문으로 결과를 비교할 수 있습니다.<br>
적재와 검색은 실제 임베딩 API를 호출합니다.
