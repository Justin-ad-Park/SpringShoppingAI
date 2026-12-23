# 11-4. Agent: 모델이 MCP 도구를 선택하기

**학습 목표** Spring AI가 MCP 도구 설명과 입력 형식을 모델에 제공하면 모델이 무엇을 선택하고, 그 요청이 실제 원격 실행으로 어떻게 이어지는지 설명합니다.

선택 읽기 · [원격 도구로 옮기기](../../curriculum.md#원격-도구로-옮기기)

11-3의 음료 구매 질문을 그대로 사용합니다.<br>
이번에는 질문과 도구 목록을 함께 받은 모델이 검색에 쓸 조건을 정하고, 검색 결과를 본 뒤 총액을 계산할 도구를 요청할 수 있습니다.

```mermaid
sequenceDiagram
    participant A as Lesson04McpAgentService
    participant L as ToolCallingAdvisor
    participant M as 모델
    participant T as 기록용 ToolCallback
    participant S as shopping-mcp
    A->>L: ChatClient 체인으로 질문과 도구 전달
    L->>M: 체인을 통해 질문과 도구 정의 전달
    M-->>L: searchProducts 실행 요청
    L->>T: 도구 관리자에게 콜백 실행 위임
    T->>S: 연결된 MCP 콜백으로 검색 요청
    S-->>T: 상품 목록
    T-->>L: 기록 후 검색 결과 반환
    L->>M: 체인을 통해 검색 결과 전달
    M-->>L: simulateCartPricing 실행 요청
    L->>T: 도구 관리자에게 콜백 실행 위임
    T->>S: 연결된 MCP 콜백으로 계산 요청
    S-->>T: 금액 계산 결과
    T-->>L: 기록 후 계산 결과 반환
    L->>M: 체인을 통해 계산 결과 전달
    M-->>L: 최종 답변
    L-->>A: 반복 종료 후 응답 반환
```

그림은 기본 쇼핑 요청에서 가능한 경로입니다.<br>
모델이 항상 이 순서로 한 번씩 호출한다는 보장은 없습니다.<br>
인사에는 호출이 없을 수도 있습니다.

## 실행 기록을 추가한 Agent

[11-2 모델 연결 보충](02-provider-model.md)의 `Lesson02BasicMcpChatService`가 제공 Provider만 사용하는 최소 예제입니다.<br>
이 수업은 비교 실험을 위해 `McpToolExecutor`로 호출 기록과 실행 상한을 추가합니다.<br>
Hybrid에서 사용하는 인자 제한은 여기서는 적용하지 않습니다.<br>
기본 연결과 자체 제어를 구분해 읽으세요.

## 모델에 검색과 계산 도구를 제공하는 코드

11-3과 같은 `McpToolExecutor`를 사용하되, 이번에는 `createToolCallbacks()`로 모델에게 제공할 도구 목록을 받습니다.<br>
각 콜백은 모델이 실행을 요청했을 때 원격 호출을 보내고 결과를 기록합니다.<br>
실제 실행은 `ToolCallingAdvisor`가 도구 관리자를 거쳐 시작합니다.<br>
도구를 제공하는 줄은 `.toolCallbacks(toolExecutor.createToolCallbacks())`입니다. 이후 모델이 검색과 계산을 요청하면 각 도구의 결과가 다음 모델 요청에 들어갑니다.
`McpToolExecutor`가 만든 기록용 콜백은 연결된 MCP 콜백을 호출하고, 전송 인자와 파싱한 결과를 `toolCalls`에 남깁니다.<br>
생성자의 `maxToolCallAttempts`는 호출 시도 상한이며, 마지막 `null`은 11-5의 추가 조건 고정을 사용하지 않는다는 뜻입니다.


[MCP 에이전트 서비스 전체 소스(Lesson04McpAgentService)](../../../labs/11-00-mcp-workflow-agent/src/main/java/com/example/ailearning/l11mcp/lesson04_agent/Lesson04McpAgentService.java)

<details>
<summary>서비스 전체 코드</summary>

```java
package com.example.ailearning.l11mcp.lesson04_agent;

import com.example.ailearning.l11mcp.McpRunResult;

import com.example.ailearning.l11mcp.tools.McpToolExecutor;
import com.example.ailearning.l11mcp.lesson02_directcall.Lesson02ShoppingMcpGateway;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

@Service
public class Lesson04McpAgentService {
    private static final String MCP_AGENT_INSTRUCTION = """
            TASK:MCP_AGENT
            제공된 MCP 도구 중 필요한 도구와 인자를 선택하세요.
            상품 가격 상한에 맞는 MALL 배송그룹의 재고 있는 상품을 검색하세요.
            모두 구매한다면 검색된 상품 전체를 각 1개씩 계산하세요.
            simulateCartPricing의 scenario는 empty로 지정합니다. 실제 장바구니는 변경하지 않습니다.
            상품 가격, 배송비, 총액은 도구 결과로 확인하고 총예산이 있으면 비교하세요.
            도구가 필요 없는 인사에는 도구 없이 답하세요.
            """;
    private final ChatClient chatClient;
    private final Lesson02ShoppingMcpGateway shoppingMcpGateway;
    private final ObjectMapper objectMapper;
    private final int maxToolCallAttempts;

    public Lesson04McpAgentService(ChatClient.Builder builder,
            Lesson02ShoppingMcpGateway shoppingMcpGateway, ObjectMapper objectMapper,
            @Value("${learning.mcp.max-tool-calls}") int maxToolCallAttempts) {
        this.chatClient = builder.build();
        this.shoppingMcpGateway = shoppingMcpGateway;
        this.objectMapper = objectMapper;
        this.maxToolCallAttempts = maxToolCallAttempts;
    }

    public McpRunResult run(String question) {
        McpToolExecutor toolExecutor = new McpToolExecutor(shoppingMcpGateway, objectMapper, maxToolCallAttempts, null);
        String answer = requestAnswerWithTools(question, toolExecutor);
        return new McpRunResult("ANSWERED", answer, toolExecutor.toolCalls());
    }

    String requestAnswerWithTools(String question, McpToolExecutor toolExecutor) {
        return chatClient
                .prompt()
                .system(MCP_AGENT_INSTRUCTION)
                .user(question)
                .toolCallbacks(toolExecutor.createToolCallbacks())
                .call()
                .content();
    }
}
```

</details>

검색과 계산 도구를 모델에 제공합니다.<br>
서버가 제공하는 쿠폰·적립금까지 모델에 전부 노출하지 않습니다.<br>
`McpToolExecutor`은 서버에서 발견한 도구 설명·스키마를 유지하고, 실행 때 기록과 상한을 추가합니다.<br>
연결별 이름 접두사는 이 실습에서 원래 도구 이름으로 맞추며, 실행은 같은 원격 callback에 전달합니다.

프롬프트의 “모두 계산하세요”는 모델에 대한 지시입니다.<br>
이 단계에는 검색 결과 전체가 실제 계산되었는지 강제하는 Java 검증이 없습니다.<br>
`ANSWERED`는 답변을 받았다는 뜻이며 금액·요청 이행을 검증했다는 뜻은 아닙니다.

## 테스트: MCP 계산 결과가 다음 모델 요청으로 전달되는지 확인

[Agent 로컬 테스트(Lesson04McpAgentLocalModelTest)](../../../labs/11-00-mcp-workflow-agent/src/test/java/com/example/ailearning/l11mcp/lesson04_agent/Lesson04McpAgentLocalModelTest.java)의 `Agent가_선택한_원격_도구의_결과가_다음_모델_입력에_포함된다`를 실행합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:11-00-mcp-workflow-agent:test \
  --tests '*Lesson04McpAgentLocalModelTest.Agent가_선택한_원격_도구의_결과가_다음_모델_입력에_포함된다'
```

검증문에서 실제 MCP 계산 결과가 `25400`이고, 마지막 모델 요청의 `messages`에도 그 값이 도구 결과로 들어가는지 확인합니다.<br>
이 테스트의 모델은 마지막에 “총액은 1원”이라는 문장을 반환하도록 준비되어 있습니다.<br>
서비스는 `ANSWERED`로 응답하고 모델의 최종 문장을 그대로 사용합니다.

같은 클래스의 `인사는_도구를_생략하고_반복_호출은_상한에서_중단한다`에서는 인사에 도구를 호출하지 않고 반복 검색을 상한에서 중단하는지도 확인합니다.

## 직접 실행: 모델이 고른 도구 확인하기

11-3의 요청에서 URL 끝을 `/agent`로 바꿔 실행합니다.<br>
`toolCalls`의 이름·인자·결과를 확인하세요. 직접 실행의 모델 답변은 달라질 수 있습니다.<br>
다음 수업에서는 Hybrid 방식의 서비스에 금액 검증을 추가합니다.

## 확인 질문

프롬프트에 도구 호출 순서를 자세히 쓰면 Workflow가 되나요?

<details><summary>해설</summary>
지시를 따를지 실제 도구 선택은 여전히 모델이 판단합니다.<br>
Java 코드가 순서와 분기를 실행하는 Workflow와는 다릅니다.
</details>


[11단원 목차](../11-mcp-workflow-agent.md) · [다음 수업](05-hybrid.md)
