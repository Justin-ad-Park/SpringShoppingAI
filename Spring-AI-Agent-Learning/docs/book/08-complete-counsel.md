# 8. 쇼핑 상담 한 건을 끝까지 검증하기

**학습 목표** Spring AI로 연결한 모델·도구·메모리의 결과를 상담 앱이 어떻게 검증하는지 이해하고, 값의 정확성과 요청한 항목의 누락 여부를 구분합니다.

“배송비 포함 3만원 이하 음료를 추천하고 미개봉 반품 기간도 알려줘.” 기본 상담에서 허브티의 총액은 **15,000원**, 정책 근거는 **`return-sealed`**, 상태는 **`VERIFIED`**입니다. 상품값과 정책이 어디서 왔는지, 그 상태로 무엇까지 판단할 수 있는지 확인합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:13-00-shopping-agent:test --tests '*Lesson04ShoppingAgentLocalModelTest' --tests '*Lesson09CompleteCounselLocalModelTest'
```

## 답변 문장을 누가 만들까?

[기본 상담 테스트](../../labs/13-00-shopping-agent/src/test/java/com/example/ailearning/l13shopping/lesson04_conversation/Lesson04ShoppingAgentLocalModelTest.java)의 동기 직접 호출에서 `VERIFIED`, 총액 15,000원, 출처 ID를 확인합니다. `processCounselRequest()`는 모델로 조건을 추출하고, 모델이 조회 결과에서 사용할 후보 ID를 고르게 합니다. [검증 코드](../../labs/13-00-shopping-agent/src/main/java/com/example/ailearning/l13shopping/lesson03_verification/Lesson03CounselResultVerifier.java)의 `verifySelection()`은 그 ID가 실제 조회 기록에 있고 총액이 예산에 맞는지 확인합니다. Java가 검증을 통과한 상품과 정책 문장으로 답변을 조립합니다. 앞 단원의 직접 구성 RAG에서는 모델이 문장을 쓰고 Java가 인용을 확인했습니다.

## 상품만 맞으면 요구를 모두 처리한 걸까?

[별도 누락 검사 테스트](../../labs/13-00-shopping-agent/src/test/java/com/example/ailearning/l13shopping/lesson09_completeness/Lesson09CompleteCounselLocalModelTest.java)는 기본 Workflow가 상품만 있는 `VERIFIED` 결과를 내도록 대역을 설정합니다. 같은 질문에서 필요한 결과를 모델이 어떻게 추출했는지만 바꿉니다.

| 대역 모델이 표시한 필수 결과 | 상품만 조회된 결과에 대한 추가 판정 |
|---|---|
| 상품 추천과 정책 안내 | `MISSING_RESULTS`, 빠진 항목은 정책 안내 |
| 상품 추천만 | `COMPLETE`, 모델이 표시하지 않은 정책 요구는 검사 대상에서 빠짐 |

`VERIFIED`는 조회 사실에 근거한 값 검사입니다. `COMPLETE`는 모델이 표시한 결과 종류를 사용한 별도 검사입니다. 둘을 함께 보더라도 고객이 처음 말한 요구를 모델이 빠뜨렸다면 실제로는 반품 안내가 빠질 수 있습니다. [결과 누락과 완료 판정](../lessons/13-shopping-agent/09-result-completeness.md)

[누락 검사기](../../labs/13-00-shopping-agent/src/main/java/com/example/ailearning/l13shopping/lesson09_completeness/Lesson09ResultCompletenessChecker.java)에서 정책 안내가 빠졌다고 기록하는 조건입니다. 모델이 첫 조건에 사용하는 값을 `false`로 보내면 이 분기는 실행되지 않습니다.

```java
if (requiredResults.policyGuidance() && counselResult.sources().isEmpty()) {
    missingResults.add("정책 안내");
}
```

## 같은 고객이 다음 질문을 하면

[대화 실습](../lessons/13-shopping-agent/04-conversation.md)에서 조건을 바꾼 후속 질문을 실행합니다. 결과가 없는 상황을 기록할 때와 호출 자체가 실패해 기존 대화를 유지할 때는 저장 대상이 달라집니다. 5단원에서 봤던 질문과 답변의 저장 시점을 이 상담의 업무 상태와 연결합니다.

실제 상담 흐름을 어디까지 Java로 고정할지 선택할 수 있습니다. [두 조회를 고정하는 13-10](../lessons/13-shopping-agent/10-shopping-and-return.md)은 배송비 포함 총액을 Java가 예산과 비교합니다. [도구를 모델이 선택하는 13-11](../lessons/13-shopping-agent/11-model-led-shopping-agent.md)은 질문과 대화, 후보 조회 도구를 모델에 제공합니다. 이어서 [13-12 MCP 상담](../lessons/13-shopping-agent/12-mcp-shopping-agent.md)으로 가면 같은 세 질문의 도구를 원격 서버에서 실행합니다. MCP 실습의 카탈로그의 허브티 가격과 배송비가 달라 총액은 12,900원입니다.

[실습 README](../../labs/13-00-shopping-agent/README.md) · [이전 단원](07-grounded-answers.md) · [목차와 선택 실습](../curriculum.md)
