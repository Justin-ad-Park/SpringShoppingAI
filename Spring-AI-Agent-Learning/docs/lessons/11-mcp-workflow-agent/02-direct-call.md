# 11-2. 모델 없이 MCP 도구 호출하기

**학습 목표** 모델 없이 MCP 도구를 사용할 때 애플리케이션이 도구를 선택하며, 서버에서 받은 도구 목록과 실제 호출 결과가 각각 무엇을 알려 주는지 설명합니다.

선택 읽기 · [원격 도구로 옮기기](../../curriculum.md#원격-도구로-옮기기)

## 도구 이름을 알아내는 요청과 도구를 실행하는 요청

고객이 “기본 배송비가 얼마인가요?”라고 물었다고 합시다.<br>
먼저 MCP 서버에 사용 가능한 도구 목록을 물어보면 배송 정책 도구 이름이 `getShippingPolicy`라는 것을 알 수 있습니다.<br>
배송비를 확인하려면 Java 코드가 그 이름을 지정해 도구를 호출합니다.

| 요청 | 응답에서 확인할 값 |
|---|---|
| 도구 목록 조회 | 사용할 수 있는 도구 목록에 `getShippingPolicy`가 있습니다. |
| `getShippingPolicy` 실행 | 무료배송 기준 `threshold: 50000`과 기본 배송비 `shippingFee: 3000`이 나옵니다. |

두 API 모두 Java가 요청을 구성합니다. 이 실습의 배송 정책 조회에서는 Controller가 호출할 도구 이름을 지정합니다.<br>
[모델 연결 보충](02-provider-model.md)에서는 같은 도구를 모델에 제공해, 모델이 선택한 경우에 호출하도록 연결합니다.

## 직접 실행: 도구 목록과 배송 정책 읽기

11-1에서 시작한 두 앱이 실행 중일 때 아래 요청을 차례대로 보냅니다.

```bash
curl http://127.0.0.1:8106/api/mcp/tools
curl http://127.0.0.1:8106/api/mcp/shipping-policy
```

두 응답을 위 표와 대조합니다.<br>
애플리케이션 기동에는 기존 모델 설정이 필요하며, 위 두 API는 OpenAI를 호출하지 않습니다.

## 직접 콜백을 구성하는 경우

이 실습의 직접 호출은 `Lesson02ShoppingMcpGateway`를 거칩니다.<br>
이 객체는 서버에서 조회한 도구를 이름으로 찾아 실행할 수 있게 준비합니다.

## 도구 목록을 실행 가능한 객체로 연결하기

[MCP 도구 직접 호출 코드 전체 소스(Lesson02ShoppingMcpGateway)](../../../labs/11-00-mcp-workflow-agent/src/main/java/com/example/ailearning/l11mcp/lesson02_directcall/Lesson02ShoppingMcpGateway.java)

서버 도구마다 callback 하나를 만들고, 각 callback이 같은 MCP 클라이언트를 통해 호출을 전달합니다.

```mermaid
classDiagram
    class ToolCallback {
        <<interface>>
        call(input)
    }
    class Lesson02ShoppingMcpGateway {
        listToolNames()
        call(toolName, arguments)
    }
    class SyncMcpToolCallback
    class McpSyncClient
    Lesson02ShoppingMcpGateway o-- SyncMcpToolCallback : 도구별 보관
    SyncMcpToolCallback ..|> ToolCallback
    SyncMcpToolCallback --> McpSyncClient : MCP 요청 전달
```

다음은 생성자에서 실행하는 부분의 발췌입니다.<br>
자동 설정이 전달한 클라이언트로 서버의 도구 목록을 읽습니다.

```java
McpSyncClient mcpClient = mcpClients.getFirst();
for (var tool : mcpClient.listTools().tools()) {
    toolCallbacksByName.put(tool.name(), new SyncMcpToolCallback(mcpClient, tool));
}
```

`tool`에는 이름·설명·입력 JSON 스키마가 들어 있습니다.<br>
`SyncMcpToolCallback`은 이 도구를 호출하는 동작까지 연결합니다.<br>
이 실습은 서버 하나의 원래 도구 이름을 사용하려고 목록에서 직접 callback을 구성합니다.<br>
모델 연결 보충에서 사용하는 `SyncMcpToolCallbackProvider`도 원격 도구를 콜백으로 준비합니다.<br>
두 방식을 같은 요청에 중복 등록하지 않습니다.

직접 호출하는 메서드 전체입니다.

```java
public JsonNode callTool(String toolName, Map<String, Object> arguments) {
    String toolResponse = getToolCallback(toolName)
            .call(objectMapper.writeValueAsString(arguments));
    return parseToolResult(toolResponse);
}
```

`getShippingPolicy`는 인자가 없으므로 `Map.of()`를 전달합니다.<br>
이 `.call()`은 **도구 호출**이며 `ChatClient.call()`의 모델 호출과 다른 메서드입니다.<br>
`parseToolResult()`는 MCP의 `content` 안에 담긴 JSON 텍스트를 꺼내는 보조 코드입니다.

> [!TIP]
> **[💡 참고] 다른 MCP 도구의 결과를 읽을 때**
>
> 이 예제의 보조 코드는 서버가 돌려주는 JSON 텍스트 한 항목을 읽습니다.<br>
> 이미지나 여러 항목을 반환하는 도구를 연결할 때는 각 항목의 타입에 맞게 처리합니다.

## 테스트: 모델 없이 배송 정책 조회하기

[로컬 모델 테스트(Lesson06McpComparisonLocalModelTest)](../../../labs/11-00-mcp-workflow-agent/src/test/java/com/example/ailearning/l11mcp/lesson06_comparison/Lesson06McpComparisonLocalModelTest.java)의 `모델_없이_실제_MCP의_도구_목록과_배송_정책을_조회한다`를 실행합니다.<br>
테스트가 MCP 서버를 로컬에서 시작합니다. 두 앱을 따로 띄우거나 OpenAI 키를 준비할 필요는 없습니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:11-00-mcp-workflow-agent:test \
  --tests '*Lesson06McpComparisonLocalModelTest.모델_없이_실제_MCP의_도구_목록과_배송_정책을_조회한다'
```

검증문에서 도구 목록에 `getShippingPolicy`가 있고 배송비가 `3000`인지 확인합니다. 고정 모델 서버의 요청 목록도 비어 있습니다.

## 확인 질문

위의 도구 목록·배송 정책 조회 API에서 호출할 도구는 모델이 결정했나요?

<details><summary>해설</summary>
아닙니다.<br>
Controller가 배송 정책 도구를 지정했습니다.<br>
다음 수업에서 이런 직접 호출을 여러 단계로 연결합니다.
</details>

참고: [Spring AI MCP Client 공식 문서](https://docs.spring.io/spring-ai/reference/api/mcp/mcp-client-boot-starter-docs.html)


[11단원 목차](../11-mcp-workflow-agent.md) · [다음 수업](03-workflow.md)
