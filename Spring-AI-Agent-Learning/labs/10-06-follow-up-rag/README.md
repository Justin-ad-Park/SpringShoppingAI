# 실습 10-06. 이전 대화를 참고해 검색 질문 만들기

[10-06 교재](../../docs/lessons/10-rag/06-follow-up-search.md) · [Lesson06FollowUpRagService](src/main/java/com/example/ailearning/l10followup/lesson06_followup/Lesson06FollowUpRagService.java)

“미개봉 상품 반품 기간은?”에 답한 뒤 “그럼 개봉했으면?”이라는 후속 질문을 받습니다.<br>
서비스는 첫 모델 호출로 검색할 문장을 만들고, 그 문장으로 VectorStore를 검색합니다. 답변을 생성할 때는 앞 대화와 고객의 원래 질문을 검색 원문과 함께 보냅니다.<br>
이 모듈의 [정책 답변 코드](src/main/java/com/example/ailearning/l10followup/policy/PolicyAnswerService.java)는 10-04·05에서 배운 흐름을 별도 모듈에서 실행할 수 있게 옮겼습니다.

## 테스트

저장소 루트에서 로컬 테스트를 실행합니다. API 키는 필요 없습니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-06-follow-up-rag:test --tests '*Lesson06FollowUpRagLocalModelTest'
```

[로컬 테스트](src/test/java/com/example/ailearning/l10followup/lesson06_followup/Lesson06FollowUpRagLocalModelTest.java)에서는 검색용 임베딩의 입력과 최종 채팅 요청의 메시지를 비교합니다.<br>
[Live 테스트](src/test/java/com/example/ailearning/l10followup/lesson06_followup/Lesson06FollowUpRagOpenAiLiveTest.java)는 실제 OpenAI를 호출합니다. 클래스명으로 선택 실행하세요.

### ChatMemory 예제

[Lesson06MemoryFollowUpRagService](src/main/java/com/example/ailearning/l10followup/lesson06_memory/Lesson06MemoryFollowUpRagService.java)는 대화 ID로 이전 메시지를 읽고, 사용자가 보낸 질문과 고객에게 반환할 답변을 저장합니다.<br>
[별도 로컬 테스트](src/test/java/com/example/ailearning/l10followup/lesson06_memory/Lesson06MemoryFollowUpRagLocalModelTest.java)에서 서비스에 질문을 연달아 보내고 저장된 네 메시지를 확인합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-06-follow-up-rag:test --tests '*Lesson06MemoryFollowUpRagLocalModelTest'
```

[메모리 예제의 Live 테스트](src/test/java/com/example/ailearning/l10followup/lesson06_memory/Lesson06MemoryFollowUpRagOpenAiLiveTest.java)는 루트 `.env`의 설정으로 실제 OpenAI를 호출합니다. 클래스명으로 선택 실행하세요.

## 직접 실행

루트 `.env`에 `OPENAI_API_KEY`, `OPENAI_MODEL`, `OPENAI_EMBEDDING_MODEL`을 준비합니다.<br>
앱 시작 시 문서 임베딩, 상담 요청 시 검색 문장 재작성·질문 임베딩·답변 생성에 API 사용량이 발생합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-06-follow-up-rag:bootRun
```

```bash
curl -sS http://127.0.0.1:8126/api/rag/follow-up \
  -H 'Content-Type: application/json' \
  --data-raw '{"previousQuestion":"미개봉 상품의 반품 기간은?","previousAnswer":"수령 후 7일 이내입니다.","currentQuestion":"그럼 개봉했으면?"}'
```

응답의 `searchQuestion`에 개봉 상품의 반품 조건이 보충됐는지, `answer.sources`에 `return-opened`가 있는지 확인합니다.
