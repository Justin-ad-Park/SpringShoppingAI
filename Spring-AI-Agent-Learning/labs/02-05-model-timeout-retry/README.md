# 02 보충 5: 모델 요청 타임아웃과 재시도

교재에서 읽을 곳 · [선택 · 모델 요청 제한과 재시도](../../docs/lessons/02-first-call/05-model-timeout-retry.md)

[교육 문서](../../docs/lessons/02-first-call/05-model-timeout-retry.md)를 먼저 읽습니다.<br>
02단원의 첫 모델 호출을 익힌 뒤 실행하는 독립 모듈입니다.

## 로컬 검증

저장소 루트에서 실행합니다.<br>
실제 외부 API를 호출하지 않습니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:02-05-model-timeout-retry:test --tests '*LocalModelTest'
./gradlew :Spring-AI-Agent-Learning:labs:02-05-model-timeout-retry:bootJar
```

## 실제 모델 연결

루트 `.env`의 `OPENAI_API_KEY`, `OPENAI_MODEL`을 사용합니다.<br>
API 사용량이 발생합니다.<br>
IntelliJ의 Working directory도 저장소 루트로 맞춥니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:02-05-model-timeout-retry:bootRun
curl http://127.0.0.1:8111/api/model-requests \
  -H 'Content-Type: text/plain; charset=UTF-8' \
  --data-raw '음료 상품을 소개해줘.'
./gradlew :Spring-AI-Agent-Learning:labs:02-05-model-timeout-retry:test --tests '*ModelRequestOpenAiLiveTest'
```

서버를 종료하려면 Ctrl+C를 누릅니다.<br>
로컬 테스트는 고정 HTTP 응답으로 연결 동작을 검증하며, 실제 모델의 문장이나 도구 선택을 재현하는 LLM은 아닙니다.
