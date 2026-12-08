# 10-10-2. 검색 후보에서 답변 근거 재정렬하기

[10-10-1](01-policy-documents.md)에서 준비한 문서를 대상으로, **벡터 검색 후보**와 **최종 답변에 전달할 근거**를 구분합니다.

## 유사도와 답변 근거 점수는 무엇이 다를까?

벡터 검색은 질문과 문서를 각각 벡터로 바꿔 의미의 가까움을 비교합니다. 판단모델은 **질문과 정책 본문을 함께 읽고**, 정책이 질문의 전체 또는 일부에 직접 답할 정보를 담고 있는지 판단합니다.

| 질문 | 문서 | 판단할 차이 |
|---|---|---|
| 불량 상품 반품 배송비는 누가 내나요? | 반품 신청 기한 | 주제는 가깝지만 배송비 부담 주체를 설명하지 않음 |
| 같은 질문 | 불량 상품 반품 배송비 | 불량이라는 조건과 판매자 부담이라는 답을 함께 제공 |
| 반품 배송비와 환불 기간은요? | 환불 처리 기간 | 질문의 환불 기간 부분을 답하는 데 필요함 |

두 점수는 계산 방식이 달라 직접 크기를 비교하면 안 됩니다. 예를 들어 유사도 `0.7`과 판단 점수 `0.8`이 있더라도 후자가 정확도를 10% 높였다는 뜻은 아닙니다.

## Spring AI 기능으로 최소 재정렬 구성하기

`DecisionModel`은 예·아니요, 선택지, 척도처럼 정해진 결과를 판단하는 Spring AI 인터페이스입니다. 이번 예제의 구현체는 원격 Jev 모델을 호출합니다. `DecisionDocumentReranker`는 이 인터페이스에 **문서 한 건마다 질문과 본문을 전달**해 점수를 받고, 문서를 다시 정렬하는 Spring AI 구현체입니다.

```java
var reranker = DecisionDocumentReranker.builder(decisionModel)
        .topK(4)
        .build();
List<Document> rankedPolicies = reranker.process(new Query(question), candidates);
```

`candidates`는 벡터 검색에서 받은 `List<Document>`입니다. `topK(4)`는 재정렬 뒤 남길 최대 문서 수입니다. `new Query(question)`은 판단 기준이 되는 질문을 담습니다. 기본 질문과 옵션을 사용하는 최소 예이며, 실제 설정은 [PolicyEvidenceConfiguration](../../../../labs/10-10-policy-evidence/src/main/java/com/example/ailearning/l10evidence/PolicyEvidenceConfiguration.java)에 있습니다.

## 구현 1. YAML 설정을 검색과 재정렬에 연결하기

[application.yml](../../../../labs/10-10-policy-evidence/src/main/resources/application.yml)의 이 값들이 검색 규모와 선정 기준입니다.

```yaml
learning:
  policy-retrieval:
    candidate-count: 8
    selected-count: 4
    minimum-evidence-score: 0.55
```

Spring은 아래 [PolicyRetrievalSettings](../../../../labs/10-10-policy-evidence/src/main/java/com/example/ailearning/l10evidence/PolicyRetrievalSettings.java)에 값을 연결합니다. import를 생략한 코드입니다.

```java
@Validated
@ConfigurationProperties("learning.policy-retrieval")
public record PolicyRetrievalSettings(
        @Min(1) int candidateCount,
        @Min(1) int selectedCount,
        @DecimalMin("0.0") @DecimalMax("1.0") double minimumEvidenceScore) {
}
```

`@ConfigurationProperties`의 접두사 뒤에 있는 `candidate-count`가 `candidateCount`, `selected-count`가 `selectedCount`로 연결됩니다. 설정 클래스의 `@EnableConfigurationProperties(PolicyRetrievalSettings.class)`가 이 등록을 활성화합니다. `@Validated`와 필드의 제약은 개수가 1 이상이고 기준 점수가 0부터 1 사이인지 검사합니다.

등록된 설정 객체는 검색 서비스와 재정렬기 설정 메서드의 매개변수로 주입됩니다. 따라서 서비스에서 YAML 파일을 직접 읽거나 같은 숫자를 다시 선언하지 않습니다.

| 설정 | 초기값 | 적용 위치 |
|---|---|---|
| `candidate-count` | 8 | 벡터 검색에서 가져올 최대 후보 수 |
| `selected-count` | 4 | 재정렬 후 답변 모델에 전달할 최대 근거 수 |
| `minimum-evidence-score` | 0.55 | 답변 근거로 채택할 최소 판단 점수 |

## 구현 2. 벡터 검색으로 후보 가져오기

[Lesson02PolicyEvidenceSearch](../../../../labs/10-10-policy-evidence/src/main/java/com/example/ailearning/l10evidence/lesson02_retrieval/Lesson02PolicyEvidenceSearch.java)의 `findEvidence(String question)`는 다음 코드부터 실행합니다.

```java
var candidates = policyVectorStore.similaritySearch(SearchRequest.builder()
        .query(question)
        .topK(settings.candidateCount())
        .similarityThreshold(SearchRequest.SIMILARITY_THRESHOLD_ACCEPT_ALL)
        .build());
```

| 호출 | 이 샘플에서 수행하는 작업 |
|---|---|
| `.query(question)` | “불량 상품을 돌려보내려는데 배송비는 누가 내나요?” 같은 검색 질문 설정 |
| `.topK(settings.candidateCount())` | 벡터 유사도가 높은 순으로 최대 8건 요청 |
| `.similarityThreshold(...ACCEPT_ALL)` | 고정 유사도 하한으로 정책을 미리 제외하지 않도록 설정 |
| `similaritySearch(...)` | 질문을 **OpenAI로 임베딩**하고, 메모리 저장소에서 유사도를 비교해 `List<Document>` 반환 |

`SearchRequest`를 만드는 동안에는 모델을 호출하지 않습니다. `similaritySearch(...)`가 질문 벡터를 만들 때 임베딩 API를 호출합니다. 문서 벡터는 [앱 시작 시](01-policy-documents.md#구현-3-앱-시작-시-임베딩하고-저장소-빈-준비하기) 이미 만들었으므로 질문마다 다시 임베딩하지 않습니다.

이 시점의 `candidates`에는 정책 원문·출처와 `Document.getScore()`로 읽을 수 있는 유사도가 있습니다. 답변 근거 여부는 아직 판단하지 않았습니다. `ACCEPT_ALL`도 전체 정책 14건을 모두 반환한다는 뜻은 아닙니다. 후보 수 상한 8건은 그대로 적용됩니다.

## 구현 3. 판단 질문을 정하고 재정렬기를 빈으로 준비하기

벡터 후보를 판단모델에 보내기 전에 **어떤 기준으로 예·아니요를 판단할지** 설정합니다. [PolicyEvidenceConfiguration.policyReranker(...)](../../../../labs/10-10-policy-evidence/src/main/java/com/example/ailearning/l10evidence/PolicyEvidenceConfiguration.java)는 `YesNoQuestion`의 세 메서드로 다음 기준을 정의합니다.

| `evidenceQuestion` 구성 메서드 | 실제 영문 기준의 의미 |
|---|---|
| `.text(...)` | 질문 전체 또는 일부에 직접 답하거나 잘못된 전제를 바로잡는 근거인가? 조건·예외를 함께 읽고 반품·교환·최초 배송을 구분할 것 |
| `.whenYes(...)` | **같은 업무**에 관해 질문의 한 부분 이상에 직접 답하는 규정·조건·예외·사실이 있음 |
| `.whenNo(...)` | 주제만 비슷하거나 다른 업무의 규정임. 교환·최초 배송 비용은 반품 비용의 답이 아니며 다른 정책을 보라는 말만으로는 근거가 되지 않음 |

예를 들어 “개봉했으니 무조건 반품이 안 되죠?”에 예외를 설명하는 정책도 유용한 근거입니다. “반품 배송비와 환불 기간”이라는 복합 질문에는 각 부분에 답하는 문서를 모두 인정합니다. 이 판단 기준은 `YesNoQuestion` 객체에 담으며 문자열 키워드 일치로 구현하지 않습니다.

이 기준을 만든 뒤 같은 설정 메서드가 반환하는 부분입니다. `decisionModel`과 `settings`는 Spring이 매개변수로 전달하고, `evidenceQuestion`은 위에서 설명한 기준을 담은 지역변수입니다.

```java
return DecisionDocumentReranker.builder(decisionModel)
        .question(evidenceQuestion)
        .minimumScore(settings.minimumEvidenceScore())
        .topK(settings.selectedCount())
        .timeout(Duration.ofSeconds(20))
        .concurrency(4)
        .build();
```

`.question(...)`으로 기준을 연결하고, `.minimumScore(...)`로 판단 점수의 하한, `.topK(...)`로 최종 문서 수 상한을 정합니다. `.concurrency(4)`는 이 재정렬기를 통하는 문서 평가를 최대 4건까지 동시에 실행하도록 제한합니다. `.timeout(...)`은 한 번의 재정렬에서 문서 평가를 기다리는 시간을 20초로 제한합니다.

이 설정 메서드는 `@Bean`으로 재정렬 객체를 준비할 뿐, 문서를 평가하지 않습니다. Jev를 호출하는 `DecisionModel` 빈은 System One starter와 YAML의 `spring.ai.model.decision: systemone`, `spring.ai.systemone.*` 설정으로 준비합니다. 실제 API 키·모델 설정은 [실습 README](../../../../labs/10-10-policy-evidence/README.md#실제-모델-테스트)에서 확인합니다.

## 구현 4. 후보마다 질문과 원문을 보내고 점수로 선정하기

`findEvidence(...)`는 검색한 후보를 준비된 재정렬기에 전달합니다.

```java
var selectedPolicies = policyReranker.process(new Query(question), candidates);
```

`new Query(question)`은 판단 기준으로 사용할 질문을 Spring AI 자료형에 담습니다. **`process(...)` 안에서 재정렬기가 후보 한 건마다 `DecisionModel`을 호출**합니다. 이때 `query`에는 질문 문자열이, `passage`에는 그 후보의 `Document.text`가 들어갑니다. 판단 기준인 `evidenceQuestion`도 함께 사용합니다. 유사도 숫자만 보고 점수를 바꾸는 처리가 아닙니다.

정상적으로 점수를 받으면 프레임워크가 다음 순서로 처리합니다.

1. `answers_query`에 대한 예의 가능성을 문서별 점수로 읽습니다.
2. `0.55` 미만 문서를 제외하고, 점수가 높은 순서로 정렬합니다.
3. 최대 4건을 반환하며, 문서 메타데이터의 `decision.rerank.score`에 판단 점수를 남깁니다.

따라서 후보 8건이 모두 정상 평가되면 판단모델 요청은 8건입니다. `.concurrency(4)`는 그중 최대 4건을 동시에 실행한다는 뜻이며 전체 호출 횟수를 4회로 제한하지 않습니다. 기준 점수를 넘은 문서가 2건이면 `selectedPolicies`도 2건입니다.

`0.55`는 이 예제를 실행해 볼 초기 기준이며, 한국어 정책 전반에서 정답을 보장하는 값이 아닙니다. 기준을 높이면 잘못된 근거를 줄일 수 있지만 필요한 문서도 빠질 수 있습니다. 문서가 많아지면 최초 후보 수와 최종 근거 수를 각각 평가해야 합니다.

> [!IMPORTANT]
> **모델 평가 실패와 근거 없음은 다릅니다.** Spring AI 재정렬기는 판단 실패 문서를 점수 없이 유지할 수 있습니다. 샘플은 최종 결과의 판단 점수를 확인하고, 미평가 문서가 남으면 오류를 전달합니다. 미평가 문서를 근거로 쓰거나 평가 실패를 `NO_EVIDENCE`로 바꾸지 않습니다.

그 확인을 담당하는 실제 코드는 다음과 같습니다. 반환된 문서 중 점수 키가 없는 항목이 하나라도 있으면 예외를 전달해 답변 생성을 진행하지 않습니다.

```java
boolean hasUnjudgedPolicy = selectedPolicies.stream()
        .anyMatch(policy -> !policy.getMetadata().containsKey(DecisionDocumentReranker.SCORE_METADATA_KEY));
if (hasUnjudgedPolicy) {
    throw new IllegalStateException("일부 정책의 근거 평가를 완료하지 못했습니다. 모델 연결과 로그를 확인하세요.");
}
```

### 검색 후보와 선정 근거를 함께 반환하는 이유

`findEvidence(...)`의 마지막 부분은 두 목록을 구분해 반환합니다.

```java
return new PolicyEvidence(question,
        candidates.stream().map(PolicyPassage::fromDocument).toList(),
        selectedPolicies.stream().map(PolicyPassage::fromDocument).toList());
```

[PolicyPassage](../../../../labs/10-10-policy-evidence/src/main/java/com/example/ailearning/l10evidence/lesson02_retrieval/PolicyPassage.java)는 문서의 `id`, `sourcePath`, `text`, `similarityScore`, `evidenceScore`를 담는 샘플 자료형입니다. `fromDocument(...)`가 `getScore()`의 유사도와 메타데이터의 판단 점수를 따로 읽습니다. [PolicyEvidence](../../../../labs/10-10-policy-evidence/src/main/java/com/example/ailearning/l10evidence/lesson02_retrieval/PolicyEvidence.java)는 검색 질문·최초 후보·선정 근거를 묶습니다.

| 반환 필드 | 담는 값 | 다음 단계에서의 사용 |
|---|---|---|
| `searchQuestion` | 검색·판단에 사용한 질문 | 학습용 출력과 확인 |
| `candidates` | 벡터 검색 후보, 아직 판단 점수 없음 | 최초 검색과 재정렬 결과 비교 |
| `selectedPolicies` | 기준을 넘은 최종 근거, 판단 점수 있음 | **이 목록만 답변 모델에 전달** |

이 두 목록을 반환하더라도 후보를 다시 검색하지 않습니다. `findEvidence(question)` 한 번 안에서 후보 검색과 재정렬을 마쳤기 때문에 호출자는 중간 단계를 따로 조합하지 않습니다.

## 테스트 로그: Jev에 무엇을 보내고 받았는지 확인하기

앞의 `Query`와 `YesNoQuestion`은 Java 객체입니다. 실제 HTTP 요청에서는 Spring AI의 System One 연동이 이 자료를 다음 필드에 담아 Jev API로 보냅니다. **고객 질문과 문서를 평가하기 위한 판단 질문은 서로 다른 필드**입니다.

| 실제 HTTP 필드 | 담긴 내용 | 연결된 Java 값 |
|---|---|---|
| `state.query` | 고객이 묻는 내용. 후속 질문이면 문맥을 보완한 질문 | `new Query(question)`의 질문 문자열 |
| `state.passage` | 이번 호출에서 평가할 정책 **한 건의 원문** | 후보의 `Document.text` |
| `questions.answers_query.instructions` | 이 정책이 고객 질문에 답할 근거를 담고 있는지 평가하라는 판단 질문 | `evidenceQuestion.text(...)` |
| `questions.answers_query.criteria.true` | 예로 판단할 조건 | `evidenceQuestion.whenYes(...)` |
| `questions.answers_query.criteria.false` | 아니요로 판단할 조건 | `evidenceQuestion.whenNo(...)` |

`answers_query`는 Spring AI 재정렬기가 이 판단 질문에 붙이는 이름입니다. 같은 이름으로 응답을 찾아 점수를 읽습니다. 아래 실제 요청에서 `type: "noul"`은 예·아니요 가능성을 반환하는 API 형식이며, 고객에게 보여 줄 자연어 답변을 요청하는 것이 아닙니다.

### 로그 출력을 켜는 테스트 설정

로컬·Live 테스트에는 다음 설정 한 줄을 연결했습니다. 출력 처리의 구현은 테스트 지원 클래스에 두고 운영 검색·답변 서비스에는 넣지 않았습니다.

```java
@Import(JevHttpLoggingConfiguration.class)
```

[JevHttpLoggingConfiguration](../../../../labs/10-10-policy-evidence/src/test/java/com/example/ailearning/l10evidence/support/JevHttpLoggingConfiguration.java)은 Jev HTTP 응답을 다시 읽을 수 있도록 버퍼링을 켜고, [JevHttpExchangePrinter](../../../../labs/10-10-policy-evidence/src/test/java/com/example/ailearning/l10evidence/support/jev/JevHttpExchangePrinter.java)를 `RestClient` 인터셉터로 연결합니다. 이 인터셉터는 직렬화된 요청 본문과 수신한 응답 본문의 JSON 들여쓰기만 정리해 출력합니다. 인증 헤더와 API 키는 출력하지 않습니다.

문서 평가는 병렬로 진행하되 출력 구간만 순서대로 처리해 요청과 해당 응답이 한 쌍으로 보이게 합니다. 따라서 로그의 출력 순서는 후보의 유사도 순위나 최종 재정렬 순위와 다를 수 있습니다.

### 🔽 실제 Jev API 요청·응답: 불량 상품 반품 배송비

<details>
<summary><strong>👉 클릭하여 실제 질문·정책 본문·판단 기준과 응답 펼치기</strong></summary>

2026-12-08 `Lesson03PolicyEvidenceOpenAiJevLiveTest`의 `불량_반품에_교환비와_최초_배송_운임을_적용하지_않는다`를 실행해 확보한 HTTP 요청·응답입니다. 후보 8건을 평가한 8쌍 중 **불량 반품 배송비 정책을 평가한 한 쌍**을 발췌했습니다. 아래 두 JSON은 필드와 값을 유지하고 들여쓰기만 정리했으며 그대로 파싱할 수 있습니다.

**실제 요청 본문**

```json
{
  "state": {
    "query": "불량 상품을 돌려보내려는데 배송비는 누가 내나요?",
    "passage": "제목: 불량 상품 반품 배송비\n적용 조건: 상품에 하자가 있거나 주문한 것과 다른 상품을 받은 경우\n규정: 반품 배송비는 판매자가 전액 부담합니다. 고객에게 수거 비용이나 왕복 운임을 청구하지 않습니다.\n예외·제한: 단순 변심에는 단순 변심 반품 배송비 정책을 적용합니다.\n출처: 반품 정책 > 불량 상품 반품 배송비\n"
  },
  "model": "jev-latest",
  "questions": {
    "answers_query": {
      "type": "noul",
      "instructions": "Does passage contain direct evidence to answer all or part of query, including evidence that corrects a false premise? The business operation must match: returning an item, exchanging it, and initial delivery are different operations. Read applicability conditions and exceptions together.",
      "criteria": {
        "true": "The passage states a rule, condition, exception or fact that directly answers at least one part of the query about the SAME operation, or corrects its premise. Partial evidence for a multi-part query counts.",
        "false": "Only the general topic matches, or the rule is for a different operation. Exchange shipping rules do not answer return shipping questions. Initial delivery charges do not answer return shipping questions. Merely saying another policy applies provides no answer to the requested rule."
      }
    }
  }
}
```

**같은 요청의 `state.passage`를 줄바꿈으로 펼쳐 읽기**

JSON 문자열의 `\n`을 해석해 표시한 정책 원문입니다. 별도의 요청이나 요약문이 아닙니다.

```text
제목: 불량 상품 반품 배송비
적용 조건: 상품에 하자가 있거나 주문한 것과 다른 상품을 받은 경우
규정: 반품 배송비는 판매자가 전액 부담합니다. 고객에게 수거 비용이나 왕복 운임을 청구하지 않습니다.
예외·제한: 단순 변심에는 단순 변심 반품 배송비 정책을 적용합니다.
출처: 반품 정책 > 불량 상품 반품 배송비
```

**이 요청에 대한 실제 응답 본문 — HTTP 200**

```json
{
  "model": "jev-1.14.0",
  "answers": {
    "answers_query": {
      "type": "noul",
      "noul": 0.99
    }
  },
  "usage": {
    "input_tokens": 587,
    "output_tokens": 21
  }
}
```

응답의 `answers.answers_query.noul`이 이 문서에 대한 예의 가능성입니다. 이 실행의 `0.99`는 샘플의 최소 판단 점수 `0.55` 이상이어서 최종 근거 후보로 남습니다. 이후 상위 문서 수 제한도 적용합니다. 이 값이 전체 질문에 대한 정답률 99%를 뜻하는 것은 아닙니다.

요청은 모델 별칭 `jev-latest`를 지정했고, 응답은 실제 처리 모델을 `jev-1.14.0`으로 돌려줬습니다. `usage`는 이 정책 한 건의 판단에 사용된 토큰 수입니다. Jev는 여기서 규정에 따른 고객 답변을 작성하지 않으며, 선정된 정책을 받은 OpenAI 채팅 모델이 다음 단계에서 답변을 작성합니다.

**🔼 ============================= 실제 Jev 요청·응답 끝**

</details>

## 후속 질문의 생략된 대상 보완하기

이전 대화가 “불량 상품을 반품하려고 해요”이고 현재 질문이 “그럼 배송비는?”이면 질문만 임베딩했을 때 불량 반품 조건이 빠집니다. 서비스는 이전 대화가 있을 때 `CompressionQueryTransformer`로 독립적인 검색 질문을 만듭니다. 검색과 재정렬·답변은 이 문맥을 보완한 질문을 공유합니다.

이전 대화는 요청의 `previousTurns`로 전달하며 서버에 대화를 저장하지 않습니다. 첫 질문에는 이 변환 모델 호출을 생략합니다. 고객이 말하지 않은 불량·개봉 여부를 만들어 내지 않는지도 실제 출력에서 확인해야 합니다.

이 분기는 [Lesson03PolicyRagService.answer(...)](../../../../labs/10-10-policy-evidence/src/main/java/com/example/ailearning/l10evidence/lesson03_answer/Lesson03PolicyRagService.java)에 있습니다. 전체 처리 중 질문을 준비하는 부분의 발췌입니다.

```java
String searchQuestion = request.question();
if (!request.previousTurns().isEmpty()) {
    var conversationQuery = Query.builder()
            .text(request.question())
            .history(request.historyMessages())
            .build();
    searchQuestion = followUpQuestionTransformer.transform(conversationQuery).text();
}
```

`historyMessages()`는 이전 질문을 `UserMessage`, 이전 답변을 `AssistantMessage`로 바꾸어 대화 순서대로 반환하는 **샘플 메서드**입니다. `.history(...)`로 전달한 대화와 `.text(...)`의 현재 질문을 `CompressionQueryTransformer.transform(...)`이 함께 읽습니다. 이 `transform(...)` 호출이 검색 질문을 구성하는 채팅 모델 요청입니다. 결과 `Query`에서 `.text()`를 읽으면 보완한 질문 문자열을 얻습니다.

예를 들어 `그럼 배송비는요?`가 `불량 상품의 반품 배송비는 누가 부담하나요?`로 바뀌면, 이 문자열이 `findEvidence(...)`와 이후 답변 생성에 전달됩니다. 변환 결과는 모델이 작성하므로 고객이 말하지 않은 사실이 추가되지 않았는지 확인해야 합니다. [10-10-3의 요청 진입점](03-grounded-answer.md#구현-1-http-요청에서-전체-처리-순서로-들어가기)에서 이 코드가 전체 흐름에 연결되는 위치를 봅니다.

## 테스트: 순위가 바뀌는 이유 확인하기

[Lesson03PolicyEvidenceLocalModelTest](../../../../labs/10-10-policy-evidence/src/test/java/com/example/ailearning/l10evidence/lesson03_answer/Lesson03PolicyEvidenceLocalModelTest.java)의 `반품_기한이_먼저_검색돼도_배송비_근거를_선정해_답변_모델에_보낸다()`를 실행합니다.<br>
테스트는 고정 벡터로 반품 기한 문서가 먼저 검색되게 하고, 고정 판단 점수로 배송비 문서가 선정되게 합니다. 선정된 본문이 답변 모델에 전달되는 것까지 확인하므로 이 테스트는 10-10-3의 `lesson03_answer` 패키지에 있습니다.

Live 테스트는 실제 임베딩과 Jev를 사용합니다. 최초 검색부터 답변에 필요한 정책이 먼저 나올 수도 있으므로, **순위가 반드시 바뀐다고 검증하지 않습니다.** 필요한 정책의 포함 여부·선정 결과·최종 출처를 검사합니다.

로컬 테스트는 `application-test.yml`에서 후보 수를 14로 바꾸고 고정 벡터와 고정 판단 점수를 사용합니다. 따라서 로컬 테스트의 판단 요청 14건과 기본 Live 설정의 최대 8건은 모순이 아닙니다. 로컬 테스트에서 `candidates.getFirst().id()`와 `selectedPolicies`의 ID·점수를 비교하고, 채팅 HTTP 요청에 선정한 정책 본문만 들어가는지도 확인합니다.

공식 근거: [Spring AI DecisionModel](https://docs.spring.io/spring-ai/reference/api/decision.html), [재정렬·후속 질문 변환](https://docs.spring.io/spring-ai/reference/api/retrieval-augmented-generation.html), [DecisionDocumentReranker API](https://docs.spring.io/spring-ai/docs/current/api/org/springframework/ai/rag/postretrieval/document/DecisionDocumentReranker.html).

다음: [10-10-3. 근거 기반 답변과 테스트](03-grounded-answer.md) · [전체 흐름](../10-policy-evidence.md)
