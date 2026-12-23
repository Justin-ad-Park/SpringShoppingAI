# 13-12. 쇼핑 Agent에 기존 MCP 서버 연결하기

**학습 목표** 로컬 도구를 MCP 도구로 바꿔도 모델의 선택과 대화 흐름을 같은 방식으로 볼 수 있는 이유와, Spring AI가 선택된 도구의 호출을 원격으로 전달하는 경로를 설명합니다.

13-11에서 실행한 복합 요청, 확인 질문 후 이어서 처리, 정책만 조회하기를 MCP 도구로 다시 실행합니다. 고객 입력이 같은 상태에서 도구 실행 주소와 결과가 어디에서 오는지를 확인합니다.

선택 읽기 · [원격 도구로 옮기기](../../curriculum.md#원격-도구로-옮기기)

[13-11](11-model-led-shopping-agent.md)에서는 Agent와 Java 조회 도구가 한 애플리케이션에 있었습니다.<br>
13-12에서는 같은 고객 질문을 사용하고, 도구가 필요한 시점에는 별도 `shopping-mcp` 서버에 조회를 요청합니다.<br>
모델은 사용할 도구와 인자를 결정하고, Spring AI의 MCP 클라이언트는 그 요청을 서버에 전달합니다.

## 도구가 실행되는 위치

| 고객 요청을 처리하는 데 필요한 일 | `shopping-mcp`의 도구 | 반환값 |
|---|---|---|
| 조건에 맞는 상품 찾기 | `searchProducts` | 상품 ID, 상품명, 상품가 |
| 상품 한 개의 배송비 포함 총액 확인 | `simulateCartPricing` | 상품가 합계, 배송비, 총액 |
| 개봉 상태에 맞는 반품 기준 확인 | `getReturnPolicy` | 정책 문장과 출처 ID |

상품과 배송비 계산에는 기존 서버의 상품 데이터와 배송 기준을 사용합니다.<br>
`simulateCartPricing`에 `scenario: "empty"`와 상품 ID 하나를 주면 빈 가상 장바구니에 그 상품만 추가했을 때의 총액을 계산합니다.<br>
반품 정책은 이 실습에서 서버의 `shopping.mcp.return-policy.enabled=true`로 열어 주는 조회 도구입니다. [반품 정책 도구 소스(ReturnPolicyTools)](../../../../shopping-mcp/src/main/java/com/example/shopping/mcp/ReturnPolicyTools.java)

## 모델이 도구를 선택한 뒤 생기는 일

MCP 클라이언트는 `application.yml`에 적힌 서버 주소와 `/mcp` 경로로 연결해 도구 이름·설명·입력 형식을 가져옵니다.<br>
[MCP 도구 필터 설정(McpShoppingAgentApplication)](../../../labs/13-12-mcp-shopping-agent/src/main/java/com/example/ailearning/l13mcpshopping/McpShoppingAgentApplication.java)는 위의 세 도구를 Agent에 제공합니다.<br>
[MCP 쇼핑 에이전트 코드(Lesson12McpShoppingAgent)](../../../labs/13-12-mcp-shopping-agent/src/main/java/com/example/ailearning/l13mcpshopping/lesson12_mcpagent/Lesson12McpShoppingAgent.java)는 앞선 대화와 이번 질문을 구성하고, `.tools(mcpToolProvider)`에서 원격 도구를 등록합니다.<br>
`mcpToolProvider`는 Spring AI가 준비한 `ToolCallbackProvider`입니다. 서버에서 찾은 도구를 `ChatClient`가 호출할 수 있는 형태로 제공합니다. [Spring AI MCP 클라이언트](https://docs.spring.io/spring-ai/reference/api/mcp/mcp-client-boot-starter-docs.html) · [Spring AI Tool Calling](https://docs.spring.io/spring-ai/reference/api/tools.html)

```java
return chatClient
        .prompt()
        .system(MCP_SHOPPING_AGENT_INSTRUCTIONS)
        .messages(previousMessages)
        .user(customerQuestion)
        .tools(mcpToolProvider)
        .call()
        .content();
```

고객의 요청 하나에서 도구 조회가 여러 번 필요할 수 있습니다.<br>
예를 들어 모델은 상품 검색 결과에서 고른 ID로 배송비 포함 총액을 조회하고, 반품 정책도 별도로 요청합니다.

```mermaid
sequenceDiagram
    participant A as Lesson12McpShoppingAgent
    participant C as Spring AI ChatClient
    participant M as 채팅 모델
    participant P as MCP 클라이언트
    participant S as shopping-mcp
    A->>C: 이번 질문, 앞선 대화, MCP 도구 등록
    C->>M: 메시지와 도구 정의 전달
    loop 모델이 도구를 요청할 때마다
        M-->>C: 도구 이름과 인자 반환
        C->>P: 도구 호출 실행
        P->>S: HTTP로 MCP 도구 요청
        S-->>P: Java 도구의 조회 결과
        P-->>C: 도구 결과 반환
        C->>M: 도구 결과를 포함한 다음 모델 요청
    end
    M-->>C: 답변 또는 고객에게 물을 확인 질문
    C-->>A: 응답의 텍스트 반환
```

모델이 예산이나 개봉 여부를 물으면 현재 `answer()`가 확인 질문을 반환합니다.<br>
호출자는 앞선 고객 질문과 모델의 확인 질문을 `previousMessages`에 넣고, 고객의 새 답변으로 다음 `answer()`를 호출합니다.<br>
두 번째 호출에서 모델이 조회에 필요한 정보를 확인하면 MCP 도구를 요청할 수 있습니다.

## 같은 세 질문을 실행하기

[로컬 테스트(Lesson12McpShoppingAgentLocalModelTest)](../../../labs/13-12-mcp-shopping-agent/src/test/java/com/example/ailearning/l13mcpshopping/lesson12_mcpagent/Lesson12McpShoppingAgentLocalModelTest.java)는 실제 `shopping-mcp`를 로컬에서 시작하고, 채팅 모델만 고정 응답 서버로 연결합니다.

1. 서버를 `--server.port=0`으로 시작하면 운영체제가 사용 가능한 포트를 배정합니다. [MCP 테스트 서버(ShoppingMcpTestServer)](../../../labs/13-12-mcp-shopping-agent/src/test/java/com/example/ailearning/l13mcpshopping/lesson12_mcpagent/ShoppingMcpTestServer.java)
2. `getBaseUrl()`은 서버에 배정된 실제 포트를 읽어 `http://127.0.0.1:<포트>` 주소를 만듭니다.
3. 테스트의 `@DynamicPropertySource`가 이 주소를 MCP 클라이언트 설정에 등록합니다. 클라이언트는 등록된 주소의 `/mcp`로 연결합니다.

저장소 루트에서 다음 명령을 실행합니다. API 키와 서버 수동 실행은 필요 없습니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:13-12-mcp-shopping-agent:test --tests '*Lesson12McpShoppingAgentLocalModelTest'
```

| 고객 질문 | 콘솔에서 볼 답변과 테스트가 확인하는 동작 |
|---|---|
| “3만원 이하 음료를 추천하고 미개봉 반품 기간도 알려줘.” | 상품 검색·견적·반품 정책 결과가 모델에 전달됩니다. 허브티 컬렉션은 상품가 9,900원과 배송비 3,000원을 합해 총 12,900원이며, 반품 기간은 수령 후 7일 이내입니다. |
| “음료 추천해 주고 반품 기간도 알려줘.” | 첫 호출에서 예산과 개봉 여부를 묻습니다. “배송비 포함 3만원이고, 개봉하지 않았어요.”라는 답을 받으면 앞선 대화와 함께 전달해 조회를 이어갑니다. |
| “미개봉 반품 기간만 알려줘.” | 모델에 다시 전달되는 도구 결과는 `getReturnPolicy`의 결과 하나입니다. |

테스트는 MCP 서버에서 조회한 값과 답변을 각각 확인합니다.<br>

## 실제 OpenAI로 확인하기

[Live 테스트(Lesson12McpShoppingAgentOpenAiLiveTest)](../../../labs/13-12-mcp-shopping-agent/src/test/java/com/example/ailearning/l13mcpshopping/lesson12_mcpagent/Lesson12McpShoppingAgentOpenAiLiveTest.java)는 같은 세 질문에서 실제 모델의 답변과 실행된 MCP 도구를 확인합니다.<br>
테스트가 `shopping-mcp`를 로컬에서 시작하고, 채팅은 루트 `.env`의 `OPENAI_API_KEY`와 `OPENAI_MODEL`을 사용해 실제 OpenAI API를 호출합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:13-12-mcp-shopping-agent:test --tests '*Lesson12McpShoppingAgentOpenAiLiveTest'
```

[실습 실행 안내](../../../labs/13-12-mcp-shopping-agent/README.md) · [이전: 13-11 로컬 도구 Agent](11-model-led-shopping-agent.md) · [13단원 목차](../13-shopping-agent.md)
