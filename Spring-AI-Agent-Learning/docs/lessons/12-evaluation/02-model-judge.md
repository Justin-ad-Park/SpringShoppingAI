# 12-2. Evaluator로 답변을 평가하는 모델 호출하기

**학습 목표** Spring AI의 `Evaluator`가 질문·근거·답변을 평가 모델에 보내는 방법을 이해합니다. 평가 모델의 판정과 Java가 정해진 값을 비교하는 검사의 차이를 설명합니다.

선택 읽기 · [품질과 운영 판단](../../curriculum.md#품질과-운영-판단)

**실행 코드·설정·테스트:** [labs/12-02-model-evaluation](../../../labs/12-02-model-evaluation/README.md).<br>
저장소 루트에서 해당 README의 명령으로 실행합니다.

선수 지식: 12-1의 고정 사례·기대 값 평가, 03의 ChatClient.<br>
실습에서는 미리 준비한 같은 후보 답변을 대상으로 코드 검사와 모델의 판정을 비교합니다.

## 코드의 기대 값과 모델의 판정

12-1에서는 Java가 기대 금액·출처 ID·문구를 비교했습니다.<br>
자유로운 문장의 적절성을 평가하고 싶을 때는 다른 모델 호출로 판단을 요청할 수도 있습니다.<br>
LLM-as-a-judge는 **모델이 다른 답변의 평가자 역할을 맡는 방식**입니다.<br>
사람이 확정한 정답과 같은 의미는 아닙니다.

| 타입 | 역할 |
|---|---|
| `EvaluationRequest` | 평가할 질문·근거·후보 답변을 담음 |
| `RelevancyEvaluator` | 질문·근거에 맞는 답변인지 평가 요청 |
| `FactCheckingEvaluator` | 근거가 후보 답변의 주장을 뒷받침하는지 평가 요청 |
| `EvaluationResponse.isPass()` | 평가 모델 응답을 해석한 통과 여부 |

```mermaid
sequenceDiagram
    actor U as 학습자
    participant C as Lesson02EvaluationController
    participant S as Lesson02AnswerEvaluator
    participant E as Spring AI Evaluator
    participant M as 평가 모델
    U->>C: 질문과 근거와 후보 답변
    C->>S: 선택한 평가 메서드 호출
    S->>S: EvaluationRequest 구성
    S->>E: evaluate(EvaluationRequest)
    E->>M: 평가 프롬프트
    M-->>E: YES 또는 NO
    E-->>S: EvaluationResponse
    S->>S: isPass()로 통과 여부 읽기
    S-->>C: boolean 반환
    C-->>U: true 또는 false 반환
```

그림에는 답변을 새로 만드는 호출이 없습니다.<br>
학습자는 평가할 답변을 HTTP 요청으로 전달합니다.<br>
`Lesson02AnswerEvaluator`는 답변을 새로 생성하지 않고, 전달받은 답변을 평가하기 위해 모델을 호출합니다.<br>
Controller는 평가를 위임하고, Service가 `EvaluationRequest`를 만들어 Evaluator에 전달합니다. Service가 `EvaluationResponse.isPass()`를 읽어 반환한 boolean을 Controller가 HTTP 응답으로 보냅니다.<br>
두 API 중 하나를 선택해 관련성 또는 사실 일치를 평가합니다.

## Service를 한 메서드씩 읽기

[답변 평가기(Lesson02AnswerEvaluator)](../../../labs/12-02-model-evaluation/src/main/java/com/example/ailearning/l12judge/lesson02_modeljudge/Lesson02AnswerEvaluator.java) 전체입니다.

```java
package com.example.ailearning.l12judge.lesson02_modeljudge;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.evaluation.RelevancyEvaluator;
import org.springframework.ai.chat.evaluation.FactCheckingEvaluator;
import org.springframework.ai.document.Document;
import org.springframework.ai.evaluation.EvaluationRequest;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class Lesson02AnswerEvaluator {
    private final RelevancyEvaluator relevancyEvaluator;
    private final FactCheckingEvaluator factCheckingEvaluator;

    public Lesson02AnswerEvaluator(ChatClient.Builder builder) {
        relevancyEvaluator = new RelevancyEvaluator(builder.clone());
        factCheckingEvaluator = FactCheckingEvaluator.builder(builder.clone())
                .build();
    }

    public boolean evaluateRelevance(String question, String context, String answer) {
        var evaluationRequest = new EvaluationRequest(question, List.of(new Document(context)), answer);
        return relevancyEvaluator
                .evaluate(evaluationRequest)
                .isPass();
    }

    public boolean evaluateFactualConsistency(String context, String answer) {
        var evaluationRequest = new EvaluationRequest(List.of(new Document(context)), answer);
        return factCheckingEvaluator
                .evaluate(evaluationRequest)
                .isPass();
    }
}
```

1. `builder.clone()`은 각 평가기가 같은 Builder를 직접 변경하며 간섭하지 않도록 복사합니다.
2. `new Document(context)`는 평가 근거를 문서 형태로 감쌉니다.<br>
   벡터 검색·임베딩 호출은 없습니다.
3. `evaluate()`는 평가 프롬프트를 만들어 모델을 호출합니다.<br>
   단순한 Java 문자열 비교가 아닙니다.
4. `isPass()`는 평가 응답의 통과 여부입니다.<br>
   실제 모델은 같은 답변에도 판정이 달라질 수 있습니다.

`evaluateFactualConsistency()`는 근거와 주장만 사용하므로 질문은 판정 프롬프트에 넣지 않습니다.<br>
Controller는 두 요청을 쉽게 비교하도록 같은 Candidate JSON을 받습니다.<br>
question 필드도 유효한 문자열로 전달합니다.<br>
이번 모듈의 API는 학습 편의를 위해 boolean을 반환합니다.<br>
판정 실패·일반적인 NO·평가 형식 오류를 운영 업무에서 모두 같은 이유로 처리해서는 안 됩니다.

## 테스트: 평가 모델에 보내는 입력과 판정 변환 확인하기

[로컬 모델 테스트(Lesson02EvaluationApiLocalModelTest)](../../../labs/12-02-model-evaluation/src/test/java/com/example/ailearning/l12judge/lesson02_modeljudge/Lesson02EvaluationApiLocalModelTest.java)는 평가 모델 대신 준비된 응답을 돌려주는 로컬 서버를 사용합니다. API 키는 필요 없습니다.

| 테스트 메서드 | 검증문에서 볼 값 |
|---|---|
| `질문과_근거와_후보_답변을_평가_모델에_전달한다` | 모델에 보낸 메시지에 질문·근거·후보 답변이 들어갑니다. |
| `근거와_주장을_평가하고_NO를_false로_변환한다` | 로컬 서버가 돌려준 `NO`를 받아 API 응답 본문이 `false`인지 확인합니다. |

```bash
./gradlew :Spring-AI-Agent-Learning:labs:12-02-model-evaluation:test --tests com.example.ailearning.l12judge.lesson02_modeljudge.Lesson02EvaluationApiLocalModelTest
```

같은 클래스에서 예상 밖의 응답을 통과로 처리하지 않는 경우와 빈 입력이 모델 호출 전에 거부되는 경우도 확인할 수 있습니다.

## 직접 실행: 실제 평가 모델의 판정 보기

실제 모델은 루트 `.env`의 OPENAI_API_KEY, OPENAI_MODEL을 사용합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:12-02-model-evaluation:bootRun
```

다른 터미널에서:

```bash
curl -sS http://127.0.0.1:8104/api/evaluate/relevance \
  -H 'Content-Type: application/json' \
  --data-raw '{"question":"미개봉 반품 기간은?","context":"미개봉 상품은 수령 후 7일 이내 반품 가능","answer":"미개봉 상품은 7일 이내 반품할 수 있습니다."}'

curl -sS http://127.0.0.1:8104/api/evaluate/facts \
  -H 'Content-Type: application/json' \
  --data-raw '{"question":"미개봉 반품 기간은?","context":"미개봉 상품은 수령 후 7일 이내 반품 가능","answer":"30일 이내 반품할 수 있습니다."}'
```

첫 요청은 true, 두 번째는 false를 기대하고 관찰하지만 실제 모델의 판정을 보장하지 않습니다.<br>
각 API 요청은 평가 모델을 1회 호출하므로 사용량이 발생합니다.<br>
위 두 요청은 평가 호출 2회입니다.<br>
평가 모델도 근거 안의 악의적 문장이나 표현에 영향받을 수 있어, 고정 사례와 사람의 검토를 대체하지 않습니다.

## 실험: 답변이나 질문을 바꿔 판정 살펴보기

먼저 위 요청의 판정을 확인합니다. 이어서 동일한 질문과 근거를 보내되 답변만 ‘7일’에서 ‘30일’로 바꿔 다시 비교합니다.<br>
다음 비교에서는 원래 답변을 사용하고 질문만 바꿉니다. `relevance`와 `facts`가 각각 어떤 변화에 반응하는지 살펴보세요.

## 확인 질문

평가 결과의 `EvaluationResponse.isPass()`가 true이면 답변의 사실성이 보장되나요?

<details><summary>해설</summary>
아닙니다.<br>
평가 모델이 해당 기준을 통과했다고 판정한 결과입니다.<br>
근거와의 일치도 평가가 원문 자체의 진실성을 증명하지는 않습니다.<br>
다양한 질문·잘못된 근거·반례를 포함한 평가 세트와 사람 검토를 병행해야 합니다.
</details>

보충: [공식 Evaluation API](https://docs.spring.io/spring-ai/reference/api/testing.html).

[이전](01-cases.md) · [다음](03-usage.md) · [단원 목차](../12-evaluation.md) · [학습 방법](../../learning-guide.md)
