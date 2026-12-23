# 10-10-4. 답변에 적힌 출처 확인하기

**학습 목표** 채팅 모델이 돌려준 인용 ID를 Java 코드로 확인해, 고객에게 어떤 출처를 돌려줄지 설명합니다.

## 모델이 받지 않은 정책을 인용하면 어떻게 될까요?

앞 수업의 로컬 테스트에서는 채팅 모델에 `return-defect-cost` 한 건을 보냈습니다.<br>
모델 응답에도 같은 ID가 있었으므로 Java 코드는 이 정책을 고객에게 출처로 돌려줍니다.<br>
그런데 모델이 **카드 환불 기간**의 ID인 `refund-card-period`까지 반환하면 어떻게 될까요?

**인용 ID 확인**은 모델이 돌려준 `sourceIds`를 **이번 요청에서 보낸 정책**의 ID와 대조하는 작업입니다.<br>
카드 환불 정책은 전체 파일에는 있어도 이번 답변에는 보낸 적이 없으므로, 이 응답은 인용 검사를 통과하지 못합니다.<br>
아래 단위 테스트는 두 경우를 각각 재현합니다.

검사를 통과하면 고객 응답에 출처의 ID와 경로가 함께 들어갑니다.<br>
다음은 앞 수업과 같은 불량 반품 배송비 질문에 대한 로컬 HTTP 응답에서 `reply`와 출처의 주요 값만 발췌한 것입니다.

```json
{
  "reply": {
    "status": "ANSWERED",
    "answer": "불량 상품의 배송비는 판매자가 부담합니다.",
    "sources": [
      {"id": "return-defect-cost", "sourcePath": "반품 정책 > 불량 상품 반품 배송비"}
    ]
  }
}
```

## 1. 모델이 쓴 ID를 보낸 정책에서 찾기

[앞 수업의 답변 생성 코드](03-grounded-answer.md#구현-2-선정한-정책을-답변-모델의-입력으로-만들기) 마지막 줄은 `citationVerifier.verify(generatedAnswer, selectedPolicies)`를 호출합니다.<br>
[인용 검증 코드(Lesson04PolicyCitationVerifier)](../../../../labs/10-10-policy-evidence/src/main/java/com/example/ailearning/l10evidence/lesson04_citations/Lesson04PolicyCitationVerifier.java)가 받는 `generatedAnswer`는 채팅 모델의 응답이고, `providedPolicies`는 이번 요청에 실제로 보낸 `selectedPolicies`입니다.<br>
다음은 상태 확인부터 최종 안내 생성까지 담은 클래스 전체입니다.

```java
package com.example.ailearning.l10evidence.lesson04_citations;

import com.example.ailearning.l10evidence.AnswerStatus;
import com.example.ailearning.l10evidence.PolicyAnswer;
import com.example.ailearning.l10evidence.UnverifiedPolicyAnswer;
import com.example.ailearning.l10evidence.lesson02_retrieval.PolicyPassage;
import java.util.List;
import org.springframework.stereotype.Component;

/** 응답 형식과 인용 ID만 대조한다. 답변의 모든 주장이 원문에서 도출되는지 판정하는 모델은 아니다. */
@Component
public class Lesson04PolicyCitationVerifier {
    public PolicyAnswer verify(UnverifiedPolicyAnswer generatedAnswer, List<PolicyPassage> providedPolicies) {
        // ① 근거 부족 응답은 고객 안내로 반환한다.
        if (generatedAnswer != null && generatedAnswer.status() == AnswerStatus.NO_EVIDENCE) {
            return new PolicyAnswer(AnswerStatus.NO_EVIDENCE, "제공된 정책에서 답변 근거를 확인할 수 없습니다.", List.of());
        }
        // ② 응답에 필요한 값이 있는지 확인한다.
        if (generatedAnswer == null || generatedAnswer.status() == null
                || generatedAnswer.answer() == null || generatedAnswer.answer().isBlank()
                || generatedAnswer.sourceIds() == null
                || generatedAnswer.status() == AnswerStatus.INVALID_CITATION) {
            return invalidCitation();
        }
        // ③ 보낸 적 없는 ID나 답변의 빈 인용 목록을 확인한다.
        boolean hasUnknownSource = generatedAnswer.sourceIds().stream()
                .anyMatch(sourceId -> providedPolicies.stream().noneMatch(policy -> policy.id().equals(sourceId)));
        if (hasUnknownSource || (generatedAnswer.status() == AnswerStatus.ANSWERED
                && generatedAnswer.sourceIds().isEmpty())) {
            return invalidCitation();
        }
        // ④ 확인된 출처를 고객에게 반환한다.
        var citedPolicies = providedPolicies.stream()
                .filter(policy -> generatedAnswer.sourceIds().contains(policy.id()))
                .toList();
        return new PolicyAnswer(generatedAnswer.status(), generatedAnswer.answer(), citedPolicies);
    }

    private PolicyAnswer invalidCitation() {
        return new PolicyAnswer(AnswerStatus.INVALID_CITATION,
                "생성한 답변의 출처를 확인할 수 없습니다.", List.of());
    }
}
```

**① 근거 부족 응답 처리**<br>
모델이 `NO_EVIDENCE`를 반환하면 코드가 정한 안내 문장과 빈 출처 목록을 반환합니다.

**② 필요한 응답 값 확인**<br>
응답 객체·상태·답변·인용 목록이 있는지 확인합니다.<br>
답변이 공백이거나 모델 응답에 이미 `INVALID_CITATION`이 들어 있어도 `invalidCitation()`의 안내 문장을 반환합니다.

**③ 이번에 보낸 정책과 인용 ID 대조**<br>
`sourceIds`의 ID를 하나씩 `providedPolicies`에서 찾습니다.<br>
불량 반품 배송비 정책 한 건만 보냈다면 `return-defect-cost`는 목록에 있고 `refund-card-period`는 목록에 없습니다.<br>
보낸 적 없는 ID가 하나라도 있거나, `ANSWERED`의 인용 목록이 비어 있으면 `invalidCitation()`으로 답변을 보류합니다.

**④ 확인한 출처 돌려주기**<br>
`filter(...)`로 제공한 정책 중 모델이 실제로 인용한 항목을 고릅니다.<br>
고객 응답에는 생성한 답변과 함께 골라낸 정책의 ID·경로·본문이 들어갑니다.

## 고객 응답에 담을 상태 구분하기

```mermaid
flowchart TD
    A["모델 응답을 객체로 받음"] --> B{"근거 부족 응답인가요?"}
    B -->|예| C["NO_EVIDENCE<br/>보류 안내"]
    B -->|아니요| D{"필수 값과 인용 ID가 유효한가요?"}
    D -->|아니요| E["INVALID_CITATION<br/>출처 확인 실패 안내"]
    D -->|예| F["답변 또는 확인 질문<br/>인용 출처"]
```

| 상태 | 이 실습에서 어떻게 나올까요? |
|---|---|
| `ANSWERED` | 모델이 답변·인용 ID를 작성했고 Java 코드가 확인했습니다. 인용 ID가 하나 이상 있어야 합니다. |
| `NEEDS_INFORMATION` | 반품 사유를 말하지 않은 고객에게 모델이 “상품 하자로 반품하시나요, 단순 변심인가요?”처럼 확인 질문을 돌려줍니다. 빈 인용 목록을 허용하며, 인용한 ID가 있으면 확인합니다. |
| `NO_EVIDENCE` | 모델에 보낼 정책이 없거나, 모델이 받은 정책으로 답할 수 없다고 응답하면 안내를 반환합니다. 두 경우의 코드 위치는 아래에서 확인합니다. |
| `INVALID_CITATION` | 보낸 적 없는 ID, 빈 답변처럼 Java에서 받은 결과에 문제가 있으면 답변 대신 안내를 반환합니다. |

`ANSWERED`여도 모델이 정책의 기간·수치를 원문과 다르게 쓸 수 있습니다.<br>
이 확인기는 응답 값과 ID를 검사합니다.<br>
**답변 문장이 원문과 같은 뜻인지** 평가하는 방법은 [12단원의 검색과 답변 평가](../../12-evaluation/07-retrieval-and-generation.md)에서 살펴봅니다.

> [!TIP]
> **[💡 참고] 같은 `NO_EVIDENCE`가 발생하는 두 경우**
>
> - **모델 호출 전** 보낼 정책이 0건이면 `generateAnswer(...)`가 “관련 정책 근거를 찾지 못했습니다.”를 반환합니다. [빈 근거 처리 코드](03-grounded-answer.md#구현-2-선정한-정책을-답변-모델의-입력으로-만들기)
> - **모델 응답 후** 모델이 `NO_EVIDENCE`를 반환하면 `verify(...)`가 이를 “제공된 정책에서 답변 근거를 확인할 수 없습니다.”라는 안내로 바꿉니다.

## 테스트. 보낸 정책에 없는 ID가 있으면 어떻게 될까요?

[단위 테스트(Lesson04PolicyCitationVerifierUnitTest)](../../../../labs/10-10-policy-evidence/src/test/java/com/example/ailearning/l10evidence/lesson04_citations/Lesson04PolicyCitationVerifierUnitTest.java)를 실행합니다.<br>
두 테스트에서 확인기에 넘기는 정책은 둘 다 `return-defect-cost` 한 건입니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-10-policy-evidence:test \
  --tests '*Lesson04PolicyCitationVerifierUnitTest'
```

| 실행할 테스트 | 모델이 돌려줬다고 가정한 ID | 콘솔에서 볼 값 |
|---|---|---|
| `제공한_근거를_인용하면_원문과_출처를_함께_반환한다()` | `return-defect-cost` | `검사 결과: ANSWERED, 인용 출처: [return-defect-cost]` |
| `제공하지_않은_출처가_하나라도_있으면_생성_답변을_보류한다()` | `return-defect-cost`, `refund-card-period` | `검사 결과: INVALID_CITATION, 고객 안내: 생성한 답변의 출처를 확인할 수 없습니다.` |

위 명령은 단위 테스트 클래스 전체를 실행합니다.<br>
인용 검사 결과를 비교할 때는 `검사 결과:`로 시작하는 두 줄을 찾으세요.<br>
`모델 응답 상태: NO_EVIDENCE`로 시작하는 줄에서는 근거 부족에 대한 안내도 확인할 수 있습니다.

두 번째 테스트에서는 만들어 둔 답변 문장이 응답에서 빠지고 출처 목록도 비는지 확인합니다.<br>
이 클래스는 채팅 모델 대신 `UnverifiedPolicyAnswer` 객체를 직접 넘기므로 **Java 검사 코드만** 확인합니다.

실습 API에서 위 응답을 확인하려면 [로컬 통합 테스트(Lesson03PolicyEvidenceLocalModelTest)](../../../../labs/10-10-policy-evidence/src/test/java/com/example/ailearning/l10evidence/lesson03_answer/Lesson03PolicyEvidenceLocalModelTest.java)의 `HTTP_요청의_질문으로_답변과_출처를_받는다()`를 실행합니다.<br>
콘솔의 `응답 HTTP 200: {"evidence"`로 시작하는 줄에서 `reply.sources[0].sourcePath`를 찾으세요.

서비스는 `PolicyRagResult`에 검색 과정과 고객 답변을 각각 `evidence`와 `reply`로 담습니다.<br>
Spring MVC가 이 객체를 JSON으로 변환하므로, 전체 응답을 보면 10-10-2의 검색 결과와 이번 수업의 인용 확인 결과가 어디에 담기는지 알 수 있습니다.

| HTTP 응답의 필드 | 담긴 값 |
|---|---|
| `evidence.searchQuestion` | 검색에 실제로 사용한 질문 |
| `evidence.candidates` | 벡터 검색으로 찾은 최초 후보 |
| `evidence.selectedPolicies` | 재정렬 후 답변 모델에 보낸 정책 |
| `reply.status`, `reply.answer` | 검사 후 반환하는 상태와 고객 안내 |
| `reply.sources` | 모델이 인용하고 Java가 확인한 정책의 ID·경로·본문 |

## 선택 실습. 실제 모델 응답에서 세 목록 비교하기

[실습 README의 실제 모델 테스트](../../../../labs/10-10-policy-evidence/README.md#실제-모델-테스트)에서 OpenAI·Jev 키와 실행 명령을 확인합니다.<br>
아래 표는 저장해 둔 Live 실행 한 건의 결과입니다.<br>
외부 API를 호출하므로 목록과 점수, 문장은 실행에 따라 달라집니다.

| 콘솔에서 찾을 목록 | 저장된 Live 예시 |
|---|---|
| 벡터 검색 후보 | 정책 8건 |
| 답변 모델에 전달한 근거 | 불량 반품과 단순 변심 반품 정책 2건 |
| 실제 인용한 출처 | 불량 반품 정책 1건인 `return-defect-cost` |

실제 모델의 다른 질문 결과까지 살펴볼 때는 아래 항목을 참고합니다.

| 질문 종류 | 확인할 내용 |
|---|---|
| 불량 상품 반품 배송비 | 최초 후보·최종 근거에 불량 반품 비용 정책이 포함되는가? |
| 반품 배송비와 카드 환불 기간 | 두 질문에 필요한 정책을 모두 선정하고 인용하는가? |
| 쿠폰과 교환 규정 | 반품 외의 카테고리도 동일한 흐름으로 처리하는가? |
| “그럼 배송비는?” | 이전 대화의 불량 반품 조건이 검색 질문에 유지되는가? |
| 반품 조건을 말하지 않은 질문 | 가능 여부를 단정하지 않고 필요한 정보를 묻는가? |
| 제공하지 않은 규정 | 관련 없는 정책만으로 답을 만들어 내지 않는가? |

### 🔽 실제 OpenAI·Jev 실행 결과

<details>
<summary><strong>👉 클릭하여 검색 후보·선정 근거·인용 출처 펼치기</strong></summary>

2026-12-08 Live 테스트의 대표 실행 로그입니다.<br>
Gradle이 붙인 공통 들여쓰기만 제거했습니다.<br>
벡터 검색 후보의 `근거 점수=null`은 아직 판단모델로 평가하지 않았다는 뜻이며 0점이 아닙니다.

```text
검색 질문: 불량 상품을 돌려보내려는데 배송비는 누가 내나요?
벡터 검색 후보 (8건):
  return-defect-cost | 유사도=0.6412627057556443 | 근거 점수=null | 반품 정책 > 불량 상품 반품 배송비
  exchange-defect | 유사도=0.619693008815236 | 근거 점수=null | 교환 정책 > 불량 상품 교환 비용
  return-change-cost | 유사도=0.5036090369723234 | 근거 점수=null | 반품 정책 > 단순 변심 반품 배송비
  delivery-period | 유사도=0.4564044098605303 | 근거 점수=null | 배송 정책 > 일반 지역 배송 기간
  delivery-island | 유사도=0.4067521178367695 | 근거 점수=null | 배송 정책 > 제주와 도서산간 추가 배송비
  return-opened | 유사도=0.34878508707132033 | 근거 점수=null | 반품 정책 > 포장 개봉과 반품 제한
  exchange-size | 유사도=0.336845261734464 | 근거 점수=null | 교환 정책 > 의류 사이즈 교환
  return-deadline | 유사도=0.32629251007952415 | 근거 점수=null | 반품 정책 > 미사용 상품 반품 신청 기한
답변 모델에 전달한 근거 (2건):
  return-defect-cost | 유사도=0.6412627057556443 | 근거 점수=0.99 | 반품 정책 > 불량 상품 반품 배송비
  return-change-cost | 유사도=0.5036090369723234 | 근거 점수=0.98 | 반품 정책 > 단순 변심 반품 배송비
응답 상태: ANSWERED
답변: 상품에 하자가 있거나 주문한 것과 다른 상품을 받은 경우, 반품 배송비는 판매자가 전액 부담합니다. 고객이 배송비를 따로 낼 필요가 없습니다.
실제 인용한 출처:
  return-defect-cost | 반품 정책 > 불량 상품 반품 배송비
```

이 실행에서는 최초 검색 1위도 불량 반품 정책입니다.<br>
재정렬은 이 정책을 첫 번째로 유지하고 후보 8건 중 2건을 답변 모델에 전달했습니다.<br>
모델은 두 정책 중 불량 반품 정책 1건을 인용했습니다.<br>
교환 비용과 최초 배송 운임 정책은 최종 근거에서 제외됐습니다.

**🔼 ============================= 실제 OpenAI·Jev 실행 결과 끝**

</details>

### 답변이 잘못됐을 때 어느 단계부터 확인할까요?

- **검색 후보**에 필요한 정책이 없으면 검색 단계에서 누락됐는지 확인합니다.
- **모델에 보낸 정책**에 필요한 정책이 빠졌다면 재정렬의 선별 결과를 확인합니다.
- **답변**이 전달된 정책의 조건이나 기간과 다르면 생성 단계에서 원문을 제대로 사용했는지 확인합니다.

위 Live 예시는 질문 한 건의 실행 기록입니다.<br>
다른 한국어 상담 질문에서도 잘 동작하는지 판단하려면 실제 문의와 질문마다 필요한 정책을 준비해 이 세 단계를 각각 확인합니다.

다음 · [10-10-5. 이전 대화로 후속 질문 보완하기](05-follow-up-question.md)
