# 4. 다음 일을 누가 결정하는가

**학습 목표** 같은 Spring AI 기능을 사용하더라도 Workflow·Agent·Hybrid에서 실행 순서와 업무 규칙을 정하는 주체가 어떻게 달라지는지 설명합니다.

“배송비 포함 3만원 안으로 음료 선물을 추천해 줘.” 커피는 상품가가 28,000원이라 검색 후보가 될 수 있지만 배송비를 포함하면 31,000원입니다. 어떤 코드가 실행 순서를 정하고, 어디에서 이 초과를 걸러 내는지 비교합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:06-00-workflow-agent:test --tests '*WorkflowAgentLocalModelTest'
```

로컬 테스트는 “친구에게 줄 음료 선물을 찾고 있어요. 배송비까지 3만 원 안에서 추천해 주세요.”를 세 방식에 그대로 넣습니다.

| 경로 | 답변 작성 모델에 넘기는 조회 결과 | 테스트가 확인하는 차이 |
|---|---|---|
| Workflow | 허브티 15,000원 | Java가 커피 31,000원을 제외하고 답변을 요청 |
| Agent | 커피 31,000원과 허브티 15,000원 | 모델이 검색·배송비 도구를 요청하고 답변할 상품을 고름 |
| Hybrid | 허브티 15,000원 | 모델이 선택한 도구가 Java에서 예산을 검사한 뒤 반환 |

위 비교에서 모델의 답변은 미리 준비돼 있습니다. 콘솔의 `답변 작성 요청의 메시지`에서 `31000`을 찾아 Java가 초과 후보를 제거한 경로를 확인합니다.

## Java가 순서를 고정하면

Workflow는 모델에서 카테고리와 예산을 얻은 뒤 Java가 검색 → 배송비 계산 → 예산 확인 순서로 진행합니다. 예산을 통과한 후보로만 모델에 답변 작성을 요청합니다. [Workflow](../lessons/06-workflow-agent/01-workflow.md)

## 모델이 도구를 고르면

Agent는 모델에게 상품 검색과 배송비 도구를 제공합니다. 모델은 질문과 조회 결과를 읽고 지금 필요한 도구를 요청합니다. 테스트에서 인사는 도구 없이 끝나고, 상품 이름만 요청하면 배송비 계산이 생략될 수 있습니다. 배송비 포함 예산을 최종 답변에 반영하는 판단은 모델의 역할입니다. [Agent](../lessons/06-workflow-agent/02-agent.md)

Hybrid는 Java가 뽑은 조건으로 조회 범위를 고정하고, 모델이 허용된 도구 중 실행할 일을 고르게 합니다. 총액을 확인하는 도구는 Java의 예산 검사도 적용합니다. [Hybrid](../lessons/06-workflow-agent/03-hybrid.md)

[세 방식의 Service](../../labs/06-00-workflow-agent/src/main/java/com/example/ailearning/l06decisions/ShoppingService.java)와 [로컬 테스트의 검증문](../lessons/06-workflow-agent/04-test-assertions.md)에서 호출 순서와 답변에 쓰이는 후보를 확인합니다. 같은 기능을 사용하는 세 방식도 무엇을 강제할 수 있는지가 다릅니다. 예를 들어 Workflow에서 예산 조건이 비면 Java가 조회 전에 확인 질문을 반환합니다. 그 질문에 고객이 짧게 답했다면 앞선 요청은 어떻게 찾을까요?

[실습 README](../../labs/06-00-workflow-agent/README.md)

[이전 단원](03-product-tools.md) · [목차](../curriculum.md) · [다음 단원: 후속 질문을 기억하고 호출을 관찰하기](05-memory-and-advisors.md)
