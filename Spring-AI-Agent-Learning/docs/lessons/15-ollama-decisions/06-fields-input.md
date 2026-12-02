# 15-6. 주문 정보와 고객 메시지를 함께 전달하기

**학습 목표** Spring AI의 `DecisionPrompt`에서 이름을 붙인 입력 필드가 모델에 어떤 추가 문맥을 제공하며, 고객 문장이 같아도 주문 정보에 따라 판단이 달라질 수 있는 이유를 설명합니다.

선택 읽기 · [모델의 판단을 별도 기능으로 만들기](../../curriculum.md#모델의-판단을-별도-기능으로-만들기)

“반품하고 싶어요”라는 문장만으로는 해당 주문의 상태를 알 수 없습니다.<br>
이번에는 고객 문장과 주문 상태·배송 후 경과일을 각각 이름 붙인 값으로 전달합니다.<br>
`fields(...)`는 이 값들을 하나의 JSON 객체로 보내는 입력 방식입니다.

## 주문 정보와 함께 어떤 판단을 요청할까?

예를 들어 “받은 상품을 반품하고 싶어요”에 `orderStatus=DELIVERED`와 `daysSinceDelivery=2`를 함께 보냅니다.<br>
Java는 모델에 고객의 말과 배송이 완료된 지 이틀이라는 주문 정보를 보냅니다.<br>
이 정보를 읽고 `.option(...)`으로 지정한 세 가지 안내 유형 중 하나를 고르도록 요청합니다.

| 모델에 제공하는 선택지 | 애플리케이션에서 읽는 의미 |
|---|---|
| `ORDER_PAYMENT` | 주문 또는 결제 문의 |
| `EXPLAIN_RETURN` | 배송이 완료된 상품의 반품 방법 문의 |
| `OTHER_QUESTION` | 단순 문의 또는 서비스 정책 문의 |

이 사례의 기대값은 **`EXPLAIN_RETURN`**, 즉 반품 방법을 안내할 문의라는 분류입니다.<br>
반품 자격 확인이나 반품 접수·환불은 별도 업무입니다.

## 실행 코드 읽기

[Lesson06OrderContextDecisionService](../../../labs/15-00-ollama-decisions/src/main/java/com/example/ailearning/l15ollama/lesson06_fields/Lesson06OrderContextDecisionService.java)의 전체 코드입니다.

```java
package com.example.ailearning.l15ollama.lesson06_fields;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.ai.decision.DecisionModel;
import org.springframework.ai.decision.DecisionPrompt;
import org.springframework.ai.decision.question.ChoiceQuestion;
import org.springframework.stereotype.Service;

/** 15-6: 고객 메시지와 주문 정보를 이름 붙은 필드로 함께 전달한다. */
@Service
public class Lesson06OrderContextDecisionService {
    public record OrderInquiry(@NotBlank @Size(max = 2000) String message,
                               @NotBlank @Size(max = 40) String orderStatus,
                               @Min(0) int daysSinceDelivery) {}
    public record OrderContextResult(String nextAction, Map<String, Double> probabilities) {}
    private final DecisionModel decisionModel;

    public Lesson06OrderContextDecisionService(DecisionModel decisionModel) {
        this.decisionModel = decisionModel;
    }

    public OrderContextResult decideNextAction(OrderInquiry inquiry) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("message", inquiry.message());
        fields.put("orderStatus", inquiry.orderStatus());
        fields.put("daysSinceDelivery", inquiry.daysSinceDelivery());
        var prompt = DecisionPrompt.builder()
                .fields(fields)
                .question("next_action", ChoiceQuestion.builder()
                        .text("고객 메시지와 주문 상태를 함께 보고 어떤 안내가 필요한지 고르세요.")
                        .option("ORDER_PAYMENT", "주문 또는 결제 관련 문의")
                        .option("EXPLAIN_RETURN", "배송이 완료된 상품의 반품 방법을 묻는 문의")
                        .option("OTHER_QUESTION", "단순 문의 또는 서비스 정책 문의")
                        .build())
                .build();
        var response = decisionModel.call(prompt);
        var answer = response.getChoice("next_action");
        return new OrderContextResult(answer.getValue(), answer.getProbabilities());
    }
}
```

`LinkedHashMap`은 넣은 순서를 유지하는 Java Map입니다.<br>
작은 의사결정 모델은 필드 순서에 따라 판단이 달라질 수 있으므로, 같은 순서로 입력하기 위해 사용합니다.<br>
전송되는 `state`의 형태는 다음과 같습니다.

```json
{
  "message": "받은 상품을 반품하고 싶어요.",
  "orderStatus": "DELIVERED",
  "daysSinceDelivery": 2
}
```

이 실습은 주문 정보를 HTTP 요청 본문으로 받아 `.fields(...)`에 넣습니다.<br>
모델이 고른 안내 유형은 `response.getChoice("next_action")`에서 읽습니다.

> [!TIP]
> **[💡 참고] 실제 서비스에서 주문 정보를 가져오는 곳**
>
> 실제 서비스에서는 서버의 주문 조회 결과에서 주문 상태와 배송일을 가져와 모델에 전달합니다.

## 실행과 확인

Ollama와 Spring 앱이 실행된 상태에서 저장소 루트의 다른 터미널에서 요청합니다.

```bash
curl -sS http://127.0.0.1:8115/api/ollama/order-context \
  -H 'Content-Type: application/json' \
  --data-raw '{"message":"받은 상품을 반품하고 싶어요.","orderStatus":"DELIVERED","daysSinceDelivery":2}'
```

고정 응답으로 요청·결과를 확인하려면 [Lesson06OrderContextLocalModelTest](../../../labs/15-00-ollama-decisions/src/test/java/com/example/ailearning/l15ollama/lesson06_fields/Lesson06OrderContextLocalModelTest.java)를 읽습니다.<br>
실제 판단은 [Lesson06OrderContextLiveTest](../../../labs/15-00-ollama-decisions/src/test/java/com/example/ailearning/l15ollama/lesson06_fields/Lesson06OrderContextLiveTest.java)로 확인합니다.<br>
실행 명령과 준비 순서는 [실습 README](../../../labs/15-00-ollama-decisions/README.md)에 있습니다.

> [!TIP]
> **[💡 참고] 2026-11-24에 기록한 Ollama 응답**
>
> `d1-omni:600m` 검증 기록에는 한국어 반품 사례가 기대값과 달라 실패했고, 영어 비교에서는 `EXPLAIN_RETURN`을 받았다고 나옵니다.<br>
> 당시 한국어 결과로 기록된 `ASK_CLARIFICATION`은 위 샘플의 세 선택지에 없습니다. 남아 있는 기록만으로는 이 값이 반환된 경로까지 확인할 수 없습니다.<br>
> 본 실습에서 확인할 값은 위의 세 선택지와 테스트의 기대값입니다. 당시 입력과 비교 결과는 [실제 추론 검증 기록](../../verification/15-ollama-and-ai21-upgrade.md#한국어영어-교차-확인)에서 볼 수 있습니다.

[15단원 목차](../15-ollama-decisions.md)
