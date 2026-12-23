# 11-00-mcp-workflow-agent

교재에서 읽을 곳 · [선택 · 원격 도구와 MCP](../../docs/lessons/11-mcp-workflow-agent.md)

## 최소 연결과 확장 예제

| 학습 단계 | 구현 | 확인할 테스트 |
|---|---|---|
| [11-2 직접 호출](../../docs/lessons/11-mcp-workflow-agent/02-direct-call.md) | [구현(Lesson02ShoppingMcpGateway)](src/main/java/com/example/ailearning/l11mcp/lesson02_directcall/Lesson02ShoppingMcpGateway.java) | [로컬(Lesson02McpDirectCallLocalModelTest)](src/test/java/com/example/ailearning/l11mcp/lesson02_directcall/Lesson02McpDirectCallLocalModelTest.java) · 모델 없이 도구 목록·배송 정책 조회, 도구 오류 전달 |
| [11-2 Provider 보충](../../docs/lessons/11-mcp-workflow-agent/02-provider-model.md) | [구현(Lesson02BasicMcpChatService)](src/main/java/com/example/ailearning/l11mcp/lesson02_modelcall/Lesson02BasicMcpChatService.java) | [로컬(Lesson02BasicMcpLocalModelTest)](src/test/java/com/example/ailearning/l11mcp/lesson02_modelcall/Lesson02BasicMcpLocalModelTest.java) · [Live(Lesson02BasicMcpOpenAiLiveTest)](src/test/java/com/example/ailearning/l11mcp/lesson02_modelcall/Lesson02BasicMcpOpenAiLiveTest.java) · Provider로 호출한 도구 결과가 모델에 전달되는지 확인 |
| [11-3 Workflow](../../docs/lessons/11-mcp-workflow-agent/03-workflow.md) | [구현(Lesson03McpWorkflowService)](src/main/java/com/example/ailearning/l11mcp/lesson03_workflow/Lesson03McpWorkflowService.java) | [로컬(Lesson03McpWorkflowLocalModelTest)](src/test/java/com/example/ailearning/l11mcp/lesson03_workflow/Lesson03McpWorkflowLocalModelTest.java) · [Live(Lesson03McpWorkflowOpenAiLiveTest)](src/test/java/com/example/ailearning/l11mcp/lesson03_workflow/Lesson03McpWorkflowOpenAiLiveTest.java) · 검색한 ID 전체 전달, 조건 부족·빈 결과 처리 |
| [11-4 Agent](../../docs/lessons/11-mcp-workflow-agent/04-agent.md) | [구현(Lesson04McpAgentService)](src/main/java/com/example/ailearning/l11mcp/lesson04_agent/Lesson04McpAgentService.java) | [로컬(Lesson04McpAgentLocalModelTest)](src/test/java/com/example/ailearning/l11mcp/lesson04_agent/Lesson04McpAgentLocalModelTest.java) · [Live(Lesson04McpAgentOpenAiLiveTest)](src/test/java/com/example/ailearning/l11mcp/lesson04_agent/Lesson04McpAgentOpenAiLiveTest.java) · 도구 결과를 모델에 다시 전달, 호출 상한·공백 입력 검사 |
| [11-5 Hybrid](../../docs/lessons/11-mcp-workflow-agent/05-hybrid.md) | [구현(Lesson05McpHybridService)](src/main/java/com/example/ailearning/l11mcp/lesson05_hybrid/Lesson05McpHybridService.java) | [로컬(Lesson05McpHybridLocalModelTest)](src/test/java/com/example/ailearning/l11mcp/lesson05_hybrid/Lesson05McpHybridLocalModelTest.java) · [Live(Lesson05McpHybridOpenAiLiveTest)](src/test/java/com/example/ailearning/l11mcp/lesson05_hybrid/Lesson05McpHybridOpenAiLiveTest.java) · 검색 조건 고정, 상품 목록·금액·예산 검사 |
| [11-6 비교](../../docs/lessons/11-mcp-workflow-agent/06-compare.md) | 앞 소주제의 세 서비스 | 11-3~11-5의 대표 테스트를 묶어 실행하고 호출 기록 비교 |

패키지의 `lessonNN_주제`와 클래스의 `LessonNN`은 해당 소주제 번호입니다.<br>
[공통 MCP 테스트 서버(McpTestServer)](src/test/java/com/example/ailearning/l11mcp/support/McpTestServer.java)는 테스트의 `support` 패키지에 있습니다.<br>
[검색 조건 단위 테스트(SearchConditionsUnitTest)](src/test/java/com/example/ailearning/l11mcp/domain/SearchConditionsUnitTest.java)는 도메인 규칙을 확인합니다.

`POST /api/mcp/basic`은 text/plain 질문을 받아 제공 Provider로 도구를 연결합니다.<br>
`/api/mcp/tools`와 `/api/mcp/shipping-policy`는 애플리케이션이 직접 MCP에 요청합니다.

[11단원 교재](../../docs/lessons/11-mcp-workflow-agent.md)의 세 방식은 같은 shopping-mcp 서버의 검색·계산 도구를 사용합니다.

## 설정과 실행

Java 21·Spring AI 2.1.0는 루트 빌드에서 관리합니다.<br>
루트 `.env`에 `OPENAI_API_KEY`, `OPENAI_MODEL`을 준비합니다.<br>
실행 위치는 저장소 루트입니다.<br>
수동 실행은 터미널 두 개에서 각각 수행합니다.

```bash
./gradlew :shopping-mcp:bootRun
```

```bash
./gradlew :Spring-AI-Agent-Learning:labs:11-00-mcp-workflow-agent:bootRun
```

MCP는 기본 8082 포트, 학습 API는 8106 포트입니다.<br>
종료는 Ctrl+C입니다.<br>
서버 주소는 `LEARNING_MCP_URL`로 변경할 수 있습니다.

```bash
curl http://127.0.0.1:8106/api/mcp/tools
curl http://127.0.0.1:8106/api/mcp/shipping-policy
curl http://127.0.0.1:8106/api/mcp/workflow \
  -H 'Content-Type: text/plain; charset=UTF-8' \
  --data-binary '1만 5천 원 이하인 음료를 찾고 있어요. 쇼핑몰에서 묶음 배송하는 상품을 종류별로 하나씩 모두 사면 배송비까지 얼마인가요? 총예산은 3만 원이에요.'
```

마지막 경로를 `/agent`, `/hybrid`로 바꾸어 비교합니다.<br>
실제 성공한 호출은 `toolCalls`에 표시됩니다.<br>
기본 상품의 상품 합계는 22,400원, 배송비 포함 총액은 25,400원입니다.<br>
실제 장바구니는 변경하지 않습니다.

## 로컬 테스트와 빌드

```bash
./gradlew :Spring-AI-Agent-Learning:labs:11-00-mcp-workflow-agent:test --tests '*LocalModelTest' --tests '*UnitTest'
./gradlew :Spring-AI-Agent-Learning:labs:11-00-mcp-workflow-agent:bootJar
```

위 명령은 11단원의 소주제별 로컬 테스트와 단위 테스트를 실행합니다.<br>
로컬 테스트 클래스마다 실제 MCP 서버를 임의 포트에 시작하고 OpenAI는 고정 응답 서버로 연결합니다.<br>
API 키나 수동 MCP 서버 실행 없이 동작합니다.<br>
한 부주제만 확인하려면 위 표에서 클래스를 골라 `--tests '*Lesson03McpWorkflowLocalModelTest'`처럼 지정합니다.

## 실제 모델 테스트

루트 `.env`를 준비하고 확인할 Live 클래스를 선택합니다.<br>
다음은 Provider 연결만 확인하는 명령입니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:11-00-mcp-workflow-agent:test --tests '*Lesson02BasicMcpOpenAiLiveTest'
```

Workflow·Agent·Hybrid Live를 비교할 때는 [11-6의 세 방식 실행 명령](../../docs/lessons/11-mcp-workflow-agent/06-compare.md#실제-openai-테스트)을 사용합니다.<br>
Live 테스트는 실제 OpenAI에 연결하고 MCP 서버는 자동으로 띄웁니다.<br>
모델의 도구 선택은 실행마다 달라질 수 있으며, 각 테스트는 기대 금액이나 실행된 도구를 해당 검증문에서 확인합니다.

## 코드 읽기 순서

ShoppingMcpController의 HTTP 진입점 → Lesson02ShoppingMcpGateway의 목록·직접 호출 → Lesson03SearchConditionExtractor → Lesson03McpWorkflowService → Lesson04McpAgentService → Lesson05McpHybridService 순서입니다.<br>
McpToolExecutor은 기록·상한을 제공하는 보조 코드이며, 조건 고정 부분은 Hybrid 수업에서 읽습니다.<br>
연결 실패는 shopping-mcp 실행 여부와 URL, 포트 충돌을 확인하세요.<br>
IDE에서 새 모듈의 Run 아이콘이 없으면 루트 Gradle 프로젝트를 다시 동기화합니다.
