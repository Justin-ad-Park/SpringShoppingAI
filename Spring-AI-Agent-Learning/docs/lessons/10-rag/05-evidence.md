# 10-5. 출처를 확인하고 답변을 보류하기

**학습 목표** Spring AI로 받은 답변의 출처 ID가 이번 검색 결과에 있는지 Java에서 확인하는 방법을 설명합니다.<br>
출처가 확인된 답변은 정책 원문과 비교해 내용이 맞는지 판단합니다.

상위 단원 · [10. RAG: 검색한 문서를 근거로 답하기](../10-rag.md)

## 답변에 적힌 출처를 왜 확인할까?

고객이 “개봉 상품도 단순 변심 반품이 되나요?”라고 묻고, 앱이 개봉 반품 정책인 `return-opened`를 찾았다고 가정합니다.<br>
모델이 답변에 이번 검색 결과에 없던 `refund`를 출처로 적으면, 앱은 그 답변의 제공을 보류합니다.<br>
앱의 검색 결과에 있던 `return-opened`를 출처로 적었더라도, 모델이 “개봉 상품은 어떤 사유로도 반품할 수 없다”고 답하면 원문의 불량·오배송 예외가 빠진 것입니다.

## 검색과 답변 결과를 상태로 구분하기

| 상태 | 앱이 이 상태를 반환하는 때 |
|---|---|
| `NO_CONTEXT` | 검색 결과가 비어 있어 채팅 모델을 호출하기 전에 안내를 반환합니다. |
| `NO_ANSWER` | 정책을 찾았고, 모델이 `answerable=false`로 답할 수 없다고 알려 줍니다. |
| `INVALID_CITATION` | 모델이 필요한 답변 값이나 출처 ID를 비워 두거나, 이번에 검색하지 않은 ID를 적습니다. |
| `ANSWERED` | 모델이 답변 가능으로 응답하고, 답변 내용이 있으며, 출처 ID가 모두 이번 검색 결과에 있습니다. |

## 검색 결과와 출처 ID를 비교하는 코드

다음은 [인용 확인 메서드 `verifyCitations()`(Lesson04RagService)](../../../labs/10-03-custom-rag/src/main/java/com/example/ailearning/l10rag/lesson04_generation/Lesson04RagService.java)의 실제 코드입니다.<br>
`unverifiedAnswer`에는 모델 답변과 모델이 적은 출처 ID가 들어 있습니다.<br>
`retrievedPolicies`는 이번 질문에 실제로 검색한 정책 목록입니다.

```java
private Reply verifyCitations(UnverifiedAnswer unverifiedAnswer, List<PolicySearchResult> retrievedPolicies) {
    // 1. 모델이 명시적으로 답변 불가(false)를 반환했으면 답변을 보류한다.
    if (unverifiedAnswer != null && Boolean.FALSE.equals(unverifiedAnswer.answerable())) {
        return new Reply("NO_ANSWER", "검색된 근거로는 답할 수 없습니다.", List.of());
    }

    // 2. 응답 객체, 답변 가능 표시(true), 답변 본문, 출처 ID 목록이 모두 있는지 검사한다.
    // answerable이 null이거나 본문·출처 목록이 비어 있어도 유효한 답변으로 채택하지 않는다.
    boolean missingAnswer = unverifiedAnswer == null || !Boolean.TRUE.equals(unverifiedAnswer.answerable())
            || unverifiedAnswer.answer() == null || unverifiedAnswer.answer().isBlank()
            || unverifiedAnswer.sourceIds() == null || unverifiedAnswer.sourceIds().isEmpty();
    if (missingAnswer) {
        return new Reply("INVALID_CITATION", "모델 답변의 출처를 확인할 수 없습니다.", List.of());
    }

    // 3. 모델이 고른 출처 ID 중 이번에 검색한 정책에 없는 ID가 하나라도 있는지 검사한다.
    // anyMatch는 그런 ID가 하나라도 있으면 true, noneMatch는 일치하는 정책이 없으면 true다.
    boolean unknownSource = unverifiedAnswer.sourceIds().stream()
            .anyMatch(sourceId -> retrievedPolicies.stream()
                    .noneMatch(policy -> policy.id().equals(sourceId)));
    if (unknownSource) {
        return new Reply("INVALID_CITATION", "모델 답변의 출처를 확인할 수 없습니다.", List.of());
    }

    // 4. 검색 결과에서 모델이 인용한 정책만 골라 실제 원문·위치·점수와 함께 반환한다.
    List<PolicySearchResult> citedPolicies = retrievedPolicies.stream()
            .filter(policy -> unverifiedAnswer.sourceIds().contains(policy.id()))
            .toList();
    // 출처 ID 검사를 통과했다는 뜻이며, 답변의 모든 주장이 원문과 일치하는지까지 검증한 것은 아니다.
    return new Reply("ANSWERED", unverifiedAnswer.answer(), citedPolicies);
}
```

## 모델 답변을 검증하는 순서

[10-4](04-custom-generation.md)에서 채팅 모델의 응답을 `UnverifiedAnswer` 객체로 받았습니다.<br>
여기서는 그다음 단계만 살펴봅니다.<br>
`Lesson04RagService`의 `answerWithSearchQuestion()`이 모델 답변과 이번에 검색한 정책 목록을 같은 클래스의 `verifyCitations()`에 넘깁니다.

```mermaid
sequenceDiagram
    participant A as answerWithSearchQuestion()
    participant V as verifyCitations()
    Note over A,V: 앞 단계는 생략 (10-04)<br/>정책 검색 → 외부 LLM 호출 → 응답을 UnverifiedAnswer로 변환
    A->>V: 모델 답변과 이번에 검색한 정책 목록
    V->>V: 모델이 answerable=false로 답했는지 확인
    break 모델이 답변할 수 없다고 응답
        V-->>A: NO_ANSWER
    end
    V->>V: 응답 객체, answerable=true, 답변 본문, 출처 ID 목록 확인
    break 응답이 없거나 필요한 값이 빠짐
        V-->>A: INVALID_CITATION
    end
    V->>V: 답변의 출처 ID를 이번 검색 결과와 하나씩 비교
    break 검색 결과에 없는 출처 ID가 하나라도 있음
        V-->>A: INVALID_CITATION
    end
    V->>V: 검색한 정책 중 인용된 항목만 고름
    V-->>A: ANSWERED + 모델 답변 + 인용된 정책
```

각 `break`에 해당하면 `verifyCitations()`가 그 자리에서 결과를 반환합니다.<br>
예를 들어 이번에 `return-opened`만 검색했는데 모델이 `refund`를 출처로 적으면, 출처 ID를 비교하는 단계에서 `INVALID_CITATION`을 반환합니다.

`unknownSource`를 계산하는 부분에서 모델이 적은 ID를 검색 결과와 하나씩 대조합니다.<br>
모든 검사를 통과하면 `citedPolicies`에 실제로 검색한 정책 중 모델이 출처로 적은 정책만 담습니다.<br>
`ANSWERED`가 확인한 범위는 위 표의 조건까지입니다.<br>
답변에 필요한 조건과 예외가 원문과 일치하는지는 아래 실습에서 직접 비교합니다.

> [!TIP]
> **[💡 참고] HTTP 오류와 답변 상태**
>
> 빈 질문은 Spring MVC가 컨트롤러 메서드를 실행하기 전에 HTTP 400으로 거부합니다.<br>
> 채팅 모델 호출이나 응답 변환이 실패하면 Service에서 HTTP 500으로 처리합니다.<br>
> 질문 임베딩이나 검색 중 생긴 오류는 그 Service의 변환 예외 처리 범위 밖이며, 기본 오류 처리에서 HTTP 500이 될 수 있습니다.

## 직접 실행. 미개봉·개봉 반품 답변 비교하기

[실습 모듈 README](../../../labs/10-03-custom-rag/README.md)에서 실행 환경과 테스트 클래스를 확인할 수 있습니다.

루트 `.env`의 `OPENAI_API_KEY`, `OPENAI_MODEL`, `OPENAI_EMBEDDING_MODEL`을 사용합니다.<br>
설정은 [01단원](../01-setup.md#4-실제-모델-연결을-위한-설정-준비)과 [09단원](../09-00-embeddings-search.md)을 참고합니다.<br>
저장소 루트에서 서버를 시작합니다.<br>
서버 시작 시 문서 임베딩에, 질문을 보낼 때 검색용 임베딩과 답변 생성에 실제 API 사용량이 발생합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-03-custom-rag:bootRun
```

다른 터미널에서 먼저 “미개봉 상품 반품 기간은?”을 보냅니다.

```bash
curl --get http://127.0.0.1:8100/api/rag/sources \
  --data-urlencode 'question=미개봉 상품 반품 기간은?'
curl -sS http://127.0.0.1:8100/api/rag \
  -H 'Content-Type: text/plain; charset=UTF-8' --data-raw '미개봉 상품 반품 기간은?'
```

첫 명령은 검색한 정책 목록을, 두 번째 명령은 모델이 생성한 답변과 채택한 출처를 반환합니다.<br>
두 번째 명령의 미개봉 반품 응답 예시는 다음과 같습니다.

```json
{"status":"ANSWERED","answer":"미개봉 상품은 수령 후 7일 이내 반품할 수 있습니다.","sources":[{"id":"return-sealed","location":"policies/return-policies.md#return-sealed"}]}
```

이어서 같은 두 API에 “개봉 상품도 단순 변심 반품이 되나요?”를 보냅니다.

```bash
curl --get http://127.0.0.1:8100/api/rag/sources \
  --data-urlencode 'question=개봉 상품도 단순 변심 반품이 되나요?'
curl -sS http://127.0.0.1:8100/api/rag \
  -H 'Content-Type: text/plain; charset=UTF-8' --data-raw '개봉 상품도 단순 변심 반품이 되나요?'
```

각 질문의 검색 결과에서 표에 적힌 정책 `id`와 그 원문인 `text`를 찾습니다.<br>
답변 응답의 `sources`에서 인용한 정책 ID를 보고, `answer`가 원문의 조건과 예외를 지켰는지 비교합니다.<br>
실제 답변의 표현은 달라질 수 있습니다.

| 질문 | 검색에서 확인 | 답변에서 확인 |
|---|---|---|
| 미개봉 상품 반품 기간은? | `return-sealed` 원문의 수령 후 7일 이내 조건 | 기간과 함께 미개봉 상품에 적용되고 수령한 날부터 센다는 조건을 안내하는가 |
| 개봉 상품도 단순 변심 반품이 되나요? | `return-opened`의 단순 변심 불가·불량·오배송 예외 | 단순 변심 반품이 제한된다는 점을 설명하고, 불량·오배송 시의 예외를 올바르게 안내하는가 |
| 우주 여행 비용은? (추가 확인) | 해당 정책 자료에 답할 근거가 없음 | 검색 0개이면 생성을 생략합니다. 관련 없는 자료가 검색됐다면 답변을 보류하는지 확인합니다. 실제 모델의 보류 여부는 달라질 수 있습니다. |

검색 원문이 없거나 엉뚱하면 [검색 조건과 문서 적재](04-custom-generation.md#1-검색한-정책을-채팅-모델에-보내기)부터 확인합니다.<br>
올바른 원문이 전달됐는데 답변이 다르면 프롬프트·답변 생성을 확인합니다.<br>
원인을 구분하려면 출처 ID와 함께 검색한 원문과 답변을 확인합니다.<br>
실습을 마치면 서버 터미널에서 Ctrl+C를 눌러 종료합니다.

## 테스트. 검색과 답변 처리에서 반환하는 상태 비교하기

[로컬 모델 테스트(Lesson04RagLocalModelTest)](../../../labs/10-03-custom-rag/src/test/java/com/example/ailearning/l10rag/lesson04_generation/Lesson04RagLocalModelTest.java)의 다음 세 사례를 실행합니다.<br>
질문 벡터와 모델 응답이 준비되어 있어 API 키가 필요 없습니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-03-custom-rag:test \
  --tests '*Lesson04RagLocalModelTest.검색_근거가_없으면_답변_모델을_호출하지_않는다' \
  --tests '*Lesson04RagLocalModelTest.문서를_찾았어도_근거가_부족하면_답변을_보류한다' \
  --tests '*Lesson04RagLocalModelTest.검색하지_않은_출처나_출처_누락은_답변으로_채택하지_않는다'
```

| 질문과 상황 | 실행할 테스트 메서드 | 확인할 결과 |
|---|---|---|
| “우주 여행”. 관련 정책을 찾지 못합니다. | `검색_근거가_없으면_답변_모델을_호출하지_않는다` | 콘솔에 `답변 상태: NO_CONTEXT`와 `채팅 모델 요청 수: 0`이 출력됩니다. |
| “반품 담당자 이름”. 정책은 찾았고 모델은 답할 수 없다고 응답합니다. | `문서를_찾았어도_근거가_부족하면_답변을_보류한다` | 테스트의 `assertThat`에서 HTTP 응답 본문의 `status`가 `NO_ANSWER`인지 확인합니다. |
| “반품”. 모델이 검색하지 않은 출처를 적거나 출처를 비워 둡니다. | `검색하지_않은_출처나_출처_누락은_답변으로_채택하지_않는다` | 같은 메서드의 두 `assertThat`에서 각각 `status`가 `INVALID_CITATION`인지 확인합니다. |

[실제 모델 테스트(Lesson04RagOpenAiLiveTest)](../../../labs/10-03-custom-rag/src/test/java/com/example/ailearning/l10rag/lesson04_generation/Lesson04RagOpenAiLiveTest.java)는 답변 채택 상태·빈 답변 여부·출처 존재를 검사합니다.<br>
출처 원문이 답변의 주장을 뒷받침하는지는 위 직접 실행의 비교 기준으로 확인할 수 있습니다.

## 실험. 정책의 반품 기간을 바꾸고 다시 질문하기

- **질문** “미개봉 상품 반품 기간은?”
- **실행** 위 [직접 실행](#직접-실행-미개봉개봉-반품-답변-비교하기)의 두 API로 원래 정책의 검색 결과와 답변을 확인합니다.<br>
  [반품 정책 파일](../../../labs/10-03-custom-rag/src/main/resources/policies/return-policies.md)의 미개봉 반품 기간을 7일에서 10일로 바꾸고, 서버를 재시작해 정책을 다시 적재한 뒤 같은 질문을 보냅니다.<br>
  실제 OpenAI API 사용량이 발생합니다.
- **확인** `/api/rag/sources`의 `return-sealed` 원문이 10일로 바뀌었는지 보고, `/api/rag`의 `answer`에 바뀐 기간이 반영됐는지 확인합니다.
- **원복** 정책의 기간을 7일로 되돌립니다.<br>
  실습을 계속하려면 서버를 재시작해 원래 정책을 다시 적재합니다.

검색 원문을 읽을 때 기간과 적용 조건이 함께 있는지도 살펴보세요.<br>
청크를 너무 작게 나누면 “7일”은 있어도 어떤 상품에 적용되는 기간인지 알기 어렵습니다.

## 확인 질문

1. 모델이 답변 가능으로 표시하고 답변을 보냈지만 검색 결과에 없는 출처 ID를 붙였습니다.<br>
   애플리케이션은 그 답변을 채택할까요?
2. 출처 ID가 유효하면 답변이 반드시 사실일까요?
3. 검색한 근거가 없는 경우와, 근거는 찾았지만 그 내용으로 답할 수 없는 경우를 RAG에서 왜 구분해야 하나요?

<details>
<summary>해설</summary>

1. 애플리케이션은 그 답변을 보류하고 `INVALID_CITATION`을 반환합니다.<br>
   모델이 제시한 모든 출처 ID가 이번 질문으로 검색한 정책 목록에 있어야 답변을 채택할 수 있습니다.
2. 아닙니다.<br>
   출처 ID가 검색 결과에 있는지는 확인할 수 있지만, 답변의 주장과 원문이 일치하는지나 원문 자체가 사실인지까지 증명하지는 못합니다.
3. 전자는 검색 결과가 없어 이 예제처럼 생성 호출 전에 답변을 보류할 수 있는 경우이고, 후자는 검색한 자료로 질문에 답할 수 있는지 생성 단계에서 판단하는 경우입니다.<br>
   구분하면 검색 조건·문서 적재의 문제와 근거의 충분성·답변 가능성 문제를 나누어 확인할 수 있습니다.

</details>

검색 원문이 실제 프롬프트에 들어간 것을 확인하고 상태별 차이를 설명하면 완료입니다.

보충: [공식 RAG](https://docs.spring.io/spring-ai/reference/api/retrieval-augmented-generation.html).<br>
10-1·2의 제공 기능과 비교하면 이 구현이 추가한 책임은 빈 검색 시 생성 생략과 출처 ID 검증입니다.

[이전](04-custom-generation.md) · [다음: 후속 질문 검색](06-follow-up-search.md) · [단원 목차](../10-rag.md) · [학습 방법](../../learning-guide.md)
