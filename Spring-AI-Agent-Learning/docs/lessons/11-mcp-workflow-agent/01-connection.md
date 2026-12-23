# 11-1. MCP는 무엇을 연결할까?

**학습 목표** Spring AI 애플리케이션의 MCP 클라이언트와 원격 서버가 HTTP로 어떻게 연결되는지, 도구 호출을 전달하는 곳과 실제로 실행하는 곳을 구분합니다.

선택 읽기 · [원격 도구로 옮기기](../../curriculum.md#원격-도구로-옮기기)

## 다른 프로그램의 상품 검색을 어떻게 쓸까?

고객이 “1만 5천 원 이하 음료를 찾아줘”라고 물었습니다.<br>
05단원에서는 상담 앱 안에 있는 상품 검색 메서드를 실행했습니다.<br>
이번에는 상품 데이터가 별도 프로그램인 `shopping-mcp`에 있습니다.

![상담 앱의 MCP 클라이언트가 shopping-mcp로 searchProducts를 요청하고 상품 목록을 받는 그림](img/mcp-product-search.jpg)

상담 앱의 **MCP 클라이언트**가 `searchProducts`에 음료와 가격 상한을 전달합니다.<br>
**MCP 서버**인 `shopping-mcp`가 이 조건으로 상품을 검색해 허브티와 드립 커피를 돌려줍니다.<br>
두 프로그램이 도구 이름·입력·결과를 같은 형식으로 주고받도록 정한 약속이 **MCP(Model Context Protocol)**입니다.

| 용어 | 이 실습에서의 역할 |
|---|---|
| MCP | 도구 목록·입력 형식·호출·결과를 주고받는 통신 규약 |
| MCP 서버 | 상품 검색과 계산 도구를 제공하는 `shopping-mcp` |
| MCP 클라이언트 | 학습 애플리케이션 안에서 서버와 통신하는 객체 |
| Streamable HTTP | 이 실습이 MCP 메시지를 HTTP로 주고받는 방식 |
| ToolCallback | Spring AI가 도구의 설명·입력 스키마·실행 방법을 함께 다루는 인터페이스 |

MCP가 Workflow나 Agent의 순서를 결정하는 것은 아닙니다.<br>
Workflow는 Java가, Agent는 모델이 다음 도구를 선택합니다.<br>
두 경우 모두 애플리케이션의 MCP 클라이언트가 서버에 호출을 전달합니다.

```mermaid
sequenceDiagram
    participant J as 학습 애플리케이션
    participant C as 학습 앱의 MCP 클라이언트
    participant S as shopping-mcp
    J->>C: 도구 이름과 인자
    C->>S: MCP 도구 호출
    S->>S: 상품 검색 또는 금액 계산
    S-->>C: 도구 결과
    C-->>J: 결과 전달
```

## 직접 실행: 두 애플리케이션 시작하기

루트 `.env`에 기존 `OPENAI_API_KEY`, `OPENAI_MODEL`을 준비합니다.<br>
명령은 모두 저장소 루트에서 실행합니다.<br>
터미널 두 개에서 각각 실행하세요.

```bash
./gradlew :shopping-mcp:bootRun
```

```bash
./gradlew :Spring-AI-Agent-Learning:labs:11-00-mcp-workflow-agent:bootRun
```

서버 기본 주소는 `http://127.0.0.1:8082`, 학습 API는 `http://127.0.0.1:8106`입니다.<br>
두 앱이 시작되면 [11-2의 첫 요청](02-direct-call.md#직접-실행-도구-목록과-배송-정책-읽기)을 보냅니다. 도구 목록에 `getShippingPolicy`가 보이면 학습 앱이 MCP 서버에서 목록을 받아 온 것입니다.<br>
종료는 각 터미널에서 Ctrl+C입니다.

## 클라이언트 설정 읽기

[application.yml](../../../labs/11-00-mcp-workflow-agent/src/main/resources/application.yml)의 MCP 부분입니다.

```yaml
spring:
  ai:
    mcp:
      client:
        name: learning-mcp-client
        type: SYNC
        request-timeout: 3s
        streamable-http:
          connections:
            shopping:
              url: ${LEARNING_MCP_URL:http://127.0.0.1:8082}
              endpoint: /mcp
```

`spring-ai-starter-mcp-client`와 이 설정을 바탕으로 Spring Boot 자동 설정이 `McpSyncClient`를 준비합니다.<br>
`shopping`은 연결 설정의 이름이고 `/mcp`는 MCP 통신 경로입니다.<br>
일반 상품 REST API 주소가 아닙니다.<br>
`request-timeout`은 MCP 요청 한 번의 대기 제한이며 사용자 요청 전체의 제한 시간은 아닙니다.

서버는 기존 [설정](../../../../shopping-mcp/src/main/resources/application.yml)과 [도구 등록(ToolsConfiguration)](../../../../shopping-mcp/src/main/java/com/example/shopping/mcp/ToolsConfiguration.java)을 그대로 사용합니다.<br>
서버 구현을 이 모듈에 복사하지 않습니다.

[11-2의 연결 테스트](02-direct-call.md#테스트-모델-없이-배송-정책-조회하기)에서 실제 MCP 서버의 도구 목록과 배송 정책을 자동으로 확인할 수 있습니다.

## 확인 질문

모델이 `searchProducts`를 선택하면 모델이 직접 MCP 서버에 접속할까요?

<details><summary>해설</summary>
모델은 도구 호출을 요청합니다.<br>
학습 애플리케이션의 Spring AI와 MCP 클라이언트가 서버에 호출을 전달합니다.
</details>


[11단원 목차](../11-mcp-workflow-agent.md) · [다음 수업](02-direct-call.md)
