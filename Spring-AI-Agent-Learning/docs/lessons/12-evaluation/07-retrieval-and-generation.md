# 12-7. 검색 결과와 답변을 따로 평가하기

**학습 목표** RAG 평가에서 검색 결과와 생성 답변을 따로 확인하는 이유와, Java 문구 검사의 통과가 원문에 맞는 답변을 보장하지 않는 이유를 설명합니다.

상세 설명 · [7단원 본문](../../book/07-grounded-answers.md)

12-1의 규칙 기반 평가와 10단원의 RAG를 배운 뒤 읽는 선택 실습입니다.

## 같은 질문에서도 실패 원인은 다르다

고객 질문은 “미개봉 반품 기간은?”으로 고정합니다.<br>
사람이 원문을 읽고 기대 문서 ID는 `return-sealed`, 필수 답변 문구는 `7일`로 정합니다.

| 검색 결과 | 답변 | 이번 검사의 판단 |
|---|---|---|
| 배송비 정책만 검색 | 생성하지 않음 | 필요한 문서가 없어 검색 검사 실패 |
| 미개봉 반품 정책 검색 | 반품은 30일 이내 | 검색 통과, 답변 문구 검사 실패 |
| 미개봉 반품 정책 검색 | 수령 후 7일 이내 | 두 검사 통과 |
| 미개봉 반품 정책 검색 | 미개봉 반품은 7일이 아니라 30일 이내 | 두 검사 통과. 원문의 기간과 다름 |

검색한 문서 목록과 모델이 답변에 인용한 출처 목록은 다를 수 있습니다.<br>
이번에는 **모델이 답변하기 전의 검색 결과**부터 확인합니다.

```mermaid
flowchart TD
    Q[고정 질문] --> S[정책 검색]
    S --> C{기대 문서 ID가 모두 있는가}
    C -->|아니요| F[검색 실패·생성 평가 생략]
    C -->|예| G[검색 원문으로 답변 생성]
    G --> E[필수 문구와 비교]
```

## 구현과 결과 읽기

[Lesson07RagStageEvaluationService](../../../labs/12-00-evaluation/src/main/java/com/example/ailearning/l12evaluation/lesson07_stages/Lesson07RagStageEvaluationService.java)는 기존 정책 검색을 재사용하는 별도 Service입니다.<br>
12-5의 계측·오류 처리 흐름에 조건을 더하지 않습니다.<br>
실행은 테스트에서 직접 호출합니다.

```java
var result = service.evaluate(
        "미개봉 반품 기간은?", List.of("return-sealed"), "7일");
System.out.println(result);
```

| 결과 필드 | 의미 |
|---|---|
| `retrievedIds` | 실제 검색된 문서 ID |
| `retrievalPassed` | 기대한 문서 ID가 모두 검색됐는지 |
| `generationEvaluated` | 답변 생성과 문구 검사를 실행했는지 |
| `answer` | 생성한 답변. 생성을 생략하면 null |
| `generationFailures` | 필수 문구 누락 사유 |

`generationFailures`가 비어 있어도 생성 검사를 통과한 것은 아닐 수 있습니다.<br>
검색 실패로 생략한 경우에는 `generationEvaluated=false`도 함께 읽습니다.<br>
필요한 ID가 없는 검색을 정상 검색이라고 놓고 프롬프트만 조정하는 실수를 피하기 위한 구분입니다.

`evaluate()`는 `retrievedIds.containsAll(expectedSourceIds)`를 채팅 호출 전에 검사합니다.<br>
10-4는 문서를 하나라도 찾으면 생성 단계로 넘어가지만, 이 평가에서는 **다른 문서만 찾은 경우에도** 필요한 근거를 놓친 것으로 판단합니다.

## 실행과 테스트

[로컬 테스트](../../../labs/12-00-evaluation/src/test/java/com/example/ailearning/l12evaluation/lesson07_stages/Lesson07RagStageEvaluationLocalModelTest.java)는 “미개봉 반품 기간은?”이라는 같은 질문으로 위 표의 사례를 재현합니다.<br>
테스트는 오검색을 재현할 때 질문 벡터를 배송비 쪽으로 지정하고, 답변을 검사할 때는 준비한 모델 응답을 사용합니다. API 키가 필요 없습니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:12-00-evaluation:test --tests '*Lesson07RagStageEvaluationLocalModelTest'
```

> [!NOTE]
> **[🧪 실습 확인] 검사 결과가 같은 두 답변을 원문과 비교하기**
>
> 콘솔의 테스트 이름과 바로 아래 결과를 짝지어 봅니다.
>
> | 테스트 메서드 | 콘솔의 결과 제목 |
> |---|---|
> | `필요한_문서와_필수_답변_문구를_각각_확인한다` | 두 단계 검사 통과 |
> | `필수_문구를_포함한_오답은_문구_검사를_통과한다` | 검색과 문구 검사를 모두 통과한 오답 |
>
> 두 결과의 `retrievedIds`에 `return-sealed`가 있고, `retrievalPassed`와 `generationEvaluated`는 `true`, `generationFailures`는 `[]`인지 확인합니다.<br>
> 두 `answer`의 반품 기간을 [정책 원문](../../../labs/12-00-evaluation/src/main/resources/policies.md)과 각각 맞춰 보세요.<br>
> 같은 검사 결과가 나와도 어느 답변이 원문에 맞는지는 직접 비교해야 알 수 있습니다.

[실제 모델 테스트](../../../labs/12-00-evaluation/src/test/java/com/example/ailearning/l12evaluation/lesson07_stages/Lesson07RagStageEvaluationOpenAiLiveTest.java)는 루트 `.env`의 OpenAI 채팅·임베딩 설정을 사용합니다.<br>
문서 적재·질문 임베딩·답변 생성에 실제 API 사용량이 발생합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:12-00-evaluation:test --tests '*Lesson07RagStageEvaluationOpenAiLiveTest'
```

이 실습은 문서 ID 포함과 필수 문자열 포함만 검사합니다.<br>
정책의 최신성, 답변의 조건·예외 전체, 문장의 의미를 보장하지 않습니다.<br>
같은 문자열 검사에 대한 기본 예제는 [12-1의 후보 답변 비교](01-cases.md#같은-기준으로-답변을-비교하기)에서 다시 확인할 수 있습니다.<br>
실제 모델 테스트는 생성 결과와 문구 검사 결과를 출력하며, 표현 차이를 사실 오류라고 단정하지 않습니다.<br>
모델·검색·변환 중 예외가 발생하면 테스트가 실패하며, 운영 오류 분류는 12-5의 주제입니다.

## 확인 질문

검색 단계에서 필요한 정책을 못 찾았고 생성 검사를 생략했다면, 답변 오류가 없었다고 집계해도 될까요?

<details>
<summary>해설</summary>

안 됩니다.<br>
검색 검사는 실패했고 답변 검사는 미실행입니다.<br>
생성 실패 목록이 비어 있다는 이유로 전체 통과로 세면 안 됩니다.

</details>

[12단원 목차](../12-evaluation.md) · [기본 평가로 돌아가기](01-cases.md)
