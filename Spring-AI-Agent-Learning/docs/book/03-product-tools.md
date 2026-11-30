# 3. 상품 도구를 실행하기

**학습 목표** Spring AI의 Tool Calling에서 모델이 받는 도구 설명, 애플리케이션의 실행, 실행 결과가 모델로 돌아가는 과정을 구분합니다.

“15,000원 이하 음료를 찾아줘”에서 조회되는 상품은 허브티 P01입니다. 직접 Java를 호출해도, 모델이 Java 도구를 요청해도 찾는 상품은 같습니다. 다른 점은 모델에 오가는 메시지입니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:05-00-tool-calling:test --tests '*ToolCallingLocalModelTest'
```

| 같은 검색을 하는 경로 | 모델 대역에 도착한 요청 | 어디에서 상품을 찾을까? |
|---|---:|---|
| Java 직접 조회 | 0건 | Controller가 카탈로그를 호출합니다. |
| 고정된 모델 응답이 도구 한 건을 요청 | 2건 | Spring AI가 Java 도구를 실행하고 두 번째 모델 요청에 조회 결과를 담습니다. |

## 두 번째 모델 요청은 왜 필요할까?

첫 요청에는 고객 질문과 사용할 수 있는 도구의 설명이 들어갑니다. 모델은 사용할 도구 이름과 인자를 응답으로 보냅니다. Java의 조회 결과는 그때 처음 생깁니다. Spring AI가 결과를 `tool` 메시지에 넣어 다시 보내면 모델이 그 내용을 읽고 고객 답변을 작성합니다.

[ToolChatService](../../labs/05-00-tool-calling/src/main/java/com/example/ailearning/l05tools/ToolChatService.java)의 `.tools(...)`는 모델이 사용할 수 있는 도구를 제공합니다. [로컬 테스트](../../labs/05-00-tool-calling/src/test/java/com/example/ailearning/l05tools/ToolCallingLocalModelTest.java)에서 두 번째 요청의 `tool_call_id` 값인 `search-1`과 결과의 `P01`을 찾습니다. 도구 호출 요청과 결과를 같은 ID로 연결할 수 있습니다. 비교 대상으로 인사를 보내는 테스트는 도구를 요청하지 않고 모델 요청 한 번에서 끝납니다.

## 상품가와 결제에 필요한 총액

상품 검색은 15,000원 이하라는 **상품가** 조건을 사용합니다. 별도로 커피 P02의 배송비를 계산하면 상품가 28,000원과 배송비 3,000원이 합쳐져 31,000원이 됩니다. 다음 단원에서는 고객이 배송비 포함 30,000원을 한도로 제시했을 때 누가 이 값을 비교하는지 봅니다.

[Java 상품 조회](../lessons/05-tool-calling/01-java.md) · [@Tool 메서드](../lessons/05-tool-calling/02-tools.md) · [도구 결과의 왕복](../lessons/05-tool-calling/03-loop.md) · [실습 README](../../labs/05-00-tool-calling/README.md)

[이전 단원](02-messages-and-values.md) · [목차](../curriculum.md) · [다음 단원: 다음 일을 누가 결정하는가](04-workflow-and-agent.md)
