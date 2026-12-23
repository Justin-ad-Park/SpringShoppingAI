# 11-5. Hybrid: Java의 검증과 모델의 도구 선택 결합

**학습 목표** MCP 도구를 모델이 선택하는 단계와 Java가 입력 범위·누락·금액을 검사하는 단계를 구분하고, 원격 도구 실행과 앱의 업무 검증이 분리되는 이유를 설명합니다.

선택 읽기 · [원격 도구로 옮기기](../../curriculum.md#원격-도구로-옮기기)

Agent가 실제 계산 결과 25,400원을 받아도 최종 문장에 “총액은 1원”이라고 쓰면 어떻게 해야 할까요?<br>
Hybrid에서는 모델이 도구를 고르고, Java가 이번 요청에서 실제로 계산한 금액으로 최종 문장을 만듭니다.

```mermaid
flowchart TD
    Q[사용자 질문] --> E[모델이 조건 추출]
    E --> V[Java가 조건 검증]
    V --> C{필수 조건이 있는가?}
    C -->|아니오| N[추가 입력 요청]
    C -->|예| A[모델이 도구 선택]
    A --> G[Java가 검색 조건 고정 또는 계산할 전체 ID 검증]
    G --> M[MCP 서버에서 도구 실행]
    M --> A
    A -->|최종 응답| R[Java가 실제 계산 결과·총예산 확인]
    R --> F[검증한 결과로 답변 작성]
```

## Java가 계산 결과를 확인하고 답변을 쓰는 코드

`run()`은 모델에 도구 선택을 맡긴 뒤 `toolExecutor`에서 실제 계산 결과를 읽습니다.<br>
계산이 확인되고 예산을 만족하면 `VERIFIED`와 함께 그 총액을 응답에 넣습니다.

[MCP 하이브리드 서비스 전체 소스(Lesson05McpHybridService)](../../../labs/11-00-mcp-workflow-agent/src/main/java/com/example/ailearning/l11mcp/lesson05_hybrid/Lesson05McpHybridService.java)

<details>
<summary>서비스 전체 코드</summary>

```java
package com.example.ailearning.l11mcp.lesson05_hybrid;

import com.example.ailearning.l11mcp.McpRunResult;
import com.example.ailearning.l11mcp.lesson03_workflow.Lesson03SearchConditionExtractor;
import com.example.ailearning.l11mcp.lesson04_agent.Lesson04McpAgentService;

import com.example.ailearning.l11mcp.tools.McpToolExecutor;
import com.example.ailearning.l11mcp.lesson02_directcall.Lesson02ShoppingMcpGateway;

import com.example.ailearning.l11mcp.domain.SearchConditions;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.util.List;

@Service
public class Lesson05McpHybridService {
    private final Lesson03SearchConditionExtractor searchConditionExtractor;
    private final Lesson04McpAgentService agentService;
    private final Lesson02ShoppingMcpGateway shoppingMcpGateway;
    private final ObjectMapper objectMapper;
    private final int maxToolCallAttempts;

    public Lesson05McpHybridService(Lesson03SearchConditionExtractor searchConditionExtractor, Lesson04McpAgentService agentService,
            Lesson02ShoppingMcpGateway shoppingMcpGateway, ObjectMapper objectMapper,
            @Value("${learning.mcp.max-tool-calls}") int maxToolCallAttempts) {
        this.searchConditionExtractor = searchConditionExtractor;
        this.agentService = agentService;
        this.shoppingMcpGateway = shoppingMcpGateway;
        this.objectMapper = objectMapper;
        this.maxToolCallAttempts = maxToolCallAttempts;
    }

    public McpRunResult run(String question) {
        SearchConditions searchConditions = searchConditionExtractor.extract(question);
        if (!searchConditions.isComplete()) {
            return new McpRunResult("NEEDS_INPUT", "카테고리와 상품 가격 상한을 알려주세요.", List.of());
        }
        McpToolExecutor toolExecutor = new McpToolExecutor(shoppingMcpGateway, objectMapper, maxToolCallAttempts, searchConditions);
        agentService.requestAnswerWithTools(question, toolExecutor);
        if (toolExecutor.hasEmptyProductSearchResult()) {
            return new McpRunResult("NO_RESULTS", "조건에 맞는 상품이 없습니다.", toolExecutor.toolCalls());
        }
        JsonNode cartQuote = toolExecutor.getLastCartQuote();
        if (cartQuote == null || !cartQuote.path("valid").asBoolean()) {
            return new McpRunResult("UNVERIFIED", "전체 상품의 금액 계산을 확인하지 못했습니다.", toolExecutor.toolCalls());
        }
        long cartTotal = cartQuote.path("total").asLong();
        if (searchConditions.totalBudget() != null && cartTotal > searchConditions.totalBudget()) {
            return new McpRunResult("OVER_BUDGET", "배송비 포함 " + cartTotal + "원으로 총예산을 초과합니다.", toolExecutor.toolCalls());
        }
        // 모델의 최종 문장 대신 실제 MCP 결과로 표시할 금액을 확정한다.
        return new McpRunResult("VERIFIED", "배송비 포함 총액: " + cartTotal + "원", toolExecutor.toolCalls());
    }

}
```

</details>

Agent와 같은 `requestAnswerWithTools()`를 재사용하지만 `McpToolExecutor`에 `searchConditions`를 전달합니다.<br>
`searchConditions`를 전달받은 `McpToolExecutor`는 원격 도구를 호출하기 전에 검색 조건을 고정하고 계산 대상 상품 ID를 검사합니다.

| 지점 | Java가 하는 일 | 여전히 모델이 하는 일 |
|---|---|---|
| 검색 전 | 추출·검증한 검색 조건으로 인자를 고정 | 검색 도구를 호출할지 결정 |
| 계산 전 | 검색 결과 전체의 ID인지 확인하고 빈 데모 장바구니로 고정 | 검색 결과를 읽고 계산 도구의 인자를 구성 |
| 응답 전 | 계산 성공·총예산 확인, 실제 금액으로 문장 작성 | 도구 선택 반복과 종료 요청 |

[MCP 도구 실행 보조 코드(McpToolExecutor)](../../../labs/11-00-mcp-workflow-agent/src/main/java/com/example/ailearning/l11mcp/tools/McpToolExecutor.java)의 `buildRestrictedArguments()`에서 실제 연결을 확인합니다.<br>
`McpToolExecutor`의 `new ToolCallback() { ... }`는 인터페이스의 구현 객체를 그 자리에서 만드는 Java 익명 클래스입니다.<br>
`getToolDefinition()`은 모델에 보낼 도구 정보를, `call()`은 실제 실행을 담당합니다.<br>
`call()`이 `executeAndRecordToolCall()`에 위임하고, 그 메서드가 상한·인자 검사 → 원격 호출 → 결과 기록 순서를 수행합니다.

검색 ID와 계산 ID의 집합·개수가 모두 같아야 하므로 일부 누락·중복·새 ID를 거부합니다.<br>
이는 이 실습의 “검색 결과 모두 한 개씩 구매” 정책입니다.<br>
부분 추천 서비스라면 다른 정책이 필요합니다.

`VERIFIED`는 고정한 검색 조건과 전체 ID 계산, 서버 계산 성공, 총예산 검사를 통과했다는 뜻입니다.<br>
사용자 의도를 처음 추출한 모델 판단의 정확성이나 상품 품질까지 보장하지 않습니다.<br>
검색을 실제 실행한 결과가 비었으면 `NO_RESULTS`입니다.<br>
빈 장바구니를 계산해 `valid=true`, `total=0`을 받아도 구매 성공으로 표시하지 않습니다.<br>
검색 자체를 하지 않았거나, 비어 있지 않은 검색 결과의 전체 금액을 확인하지 못하면 `UNVERIFIED`, 총예산을 넘으면 `OVER_BUDGET`입니다.

로컬 회귀 테스트는 실제 MCP 서버를 사용해 빈 검색 뒤 계산 생략과 빈 장바구니 계산 두 경로를 확인합니다.

## 테스트: 모델 문장 대신 실제 총액을 사용하는지 확인

[Hybrid 로컬 테스트(Lesson05McpHybridLocalModelTest)](../../../labs/11-00-mcp-workflow-agent/src/test/java/com/example/ailearning/l11mcp/lesson05_hybrid/Lesson05McpHybridLocalModelTest.java)의 `Hybrid는_검색_조건을_고정하고_잘못된_답변_대신_실제_총액을_사용한다`를 실행합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:11-00-mcp-workflow-agent:test \
  --tests '*Lesson05McpHybridLocalModelTest.Hybrid는_검색_조건을_고정하고_잘못된_답변_대신_실제_총액을_사용한다'
```

검증문에서 MCP에 보낸 검색 상한은 `15000`이고, 최종 상태는 `VERIFIED`이며 `answer`에는 `25400`이 들어가는지 확인합니다.

## 실험: 총예산을 낮추면 어떤 결과가 나올까?

11-3의 URL 끝을 `/hybrid`로 바꿉니다.<br>
총예산을 30,000원에서 20,000원으로만 바꾸면 기본 상품 총액 25,400원은 같지만 결과는 `OVER_BUDGET`이 됩니다.<br>
코드 수정이 아니므로 서버를 재시작할 필요는 없습니다.<br>
같은 입력을 두 번 비교한 뒤 총예산을 원래대로 돌려보세요.

## 확인 질문

모델이 최종 답변에 “1원”이라고 써도 검증 결과의 금액이 1원이 될까요?

<details><summary>해설</summary>
아닙니다.<br>
이 서비스는 모델 문장 대신 실제 MCP 계산 결과의 total로 최종 문장을 만듭니다.
</details>


[11단원 목차](../11-mcp-workflow-agent.md) · [다음 수업](06-compare.md)
