# 10-10-2. 검색 후보에서 답변 근거 재정렬하기

[10-10-1](01-policy-documents.md)에서 준비한 문서를 대상으로, **벡터 검색 후보**와 **최종 답변에 전달할 근거**를 구분합니다.

## 유사도와 답변 근거 점수는 무엇이 다를까?

벡터 검색은 질문과 문서를 각각 벡터로 바꿔 의미의 가까움을 비교합니다.<br>
판단모델은 **질문과 정책 본문을 함께 읽고**, 정책이 질문의 전체 또는 일부에 직접 답할 정보를 담고 있는지 판단합니다.

| 질문 | 문서 | 판단할 차이 |
|---|---|---|
| 불량 상품 반품 배송비는 누가 내나요? | 반품 신청 기한 | 주제는 가깝지만 배송비 부담 주체를 설명하지 않음 |
| 같은 질문 | 불량 상품 반품 배송비 | 불량이라는 조건과 판매자 부담이라는 답을 함께 제공 |
| 반품 배송비와 환불 기간은요? | 환불 처리 기간 | 질문의 환불 기간 부분을 답하는 데 필요함 |

두 점수는 계산 방식이 달라 직접 크기를 비교하면 안 됩니다.<br>
예를 들어 유사도 `0.7`과 판단 점수 `0.8`이 있더라도 후자가 정확도를 10% 높였다는 뜻은 아닙니다.

## Spring AI 기능으로 최소 재정렬 구성하기

`DecisionModel`은 예·아니요, 선택지, 척도처럼 정해진 결과를 판단하는 Spring AI 인터페이스입니다.<br>
이번 예제의 구현체는 원격 Jev 모델을 호출합니다.<br>
`DecisionDocumentReranker`는 이 인터페이스에 **문서 한 건마다 질문과 본문을 전달**해 점수를 받고, 문서를 다시 정렬하는 Spring AI 구현체입니다.

```java
var reranker = DecisionDocumentReranker.builder(decisionModel)
        .topK(4)
        .build();
List<Document> rankedPolicies = reranker.process(new Query(question), candidates);
```

`candidates`는 벡터 검색에서 받은 `List<Document>`입니다.<br>
`topK(4)`는 재정렬 뒤 남길 최대 문서 수입니다.<br>
`new Query(question)`은 판단 기준이 되는 질문을 담습니다.<br>
기본 질문과 옵션을 사용하는 최소 예이며, 실제 설정은 [정책 RAG 구성(PolicyEvidenceConfiguration)](../../../../labs/10-10-policy-evidence/src/main/java/com/example/ailearning/l10evidence/PolicyEvidenceConfiguration.java)에 있습니다.

## 구현 1. YAML 설정을 검색과 재정렬에 연결하기

[application.yml](../../../../labs/10-10-policy-evidence/src/main/resources/application.yml)의 이 값들이 검색 규모와 선정 기준입니다.

```yaml
learning:
  policy-retrieval:
    candidate-count: 8
    selected-count: 4
    minimum-evidence-score: 0.55
```

Spring은 아래 [정책 검색 설정(PolicyRetrievalSettings)](../../../../labs/10-10-policy-evidence/src/main/java/com/example/ailearning/l10evidence/PolicyRetrievalSettings.java)에 값을 연결합니다.<br>
import를 생략한 코드입니다.

```java
@Validated
@ConfigurationProperties("learning.policy-retrieval")
public record PolicyRetrievalSettings(
        @Min(1) int candidateCount,
        @Min(1) int selectedCount,
        @DecimalMin("0.0") @DecimalMax("1.0") double minimumEvidenceScore) {
}
```

`@ConfigurationProperties`의 접두사 뒤에 있는 `candidate-count`가 `candidateCount`, `selected-count`가 `selectedCount`로 연결됩니다.<br>
설정 클래스의 `@EnableConfigurationProperties(PolicyRetrievalSettings.class)`가 이 등록을 활성화합니다.<br>
`@Validated`와 필드의 제약은 개수가 1 이상이고 기준 점수가 0부터 1 사이인지 검사합니다.

등록된 설정 객체는 검색 서비스와 재정렬기 설정 메서드의 매개변수로 주입됩니다.<br>
따라서 서비스에서 YAML 파일을 직접 읽거나 같은 숫자를 다시 선언하지 않습니다.

| 설정 | 초기값 | 적용 위치 |
|---|---|---|
| `candidate-count` | 8 | 벡터 검색에서 가져올 최대 후보 수 |
| `selected-count` | 4 | 재정렬 후 답변 모델에 전달할 최대 근거 수 |
| `minimum-evidence-score` | 0.55 | 답변 근거로 채택할 최소 판단 점수 |

## 구현 2. 판단 질문을 정하고 재정렬기를 빈으로 준비하기

[정책 RAG 구성(PolicyEvidenceConfiguration)](../../../../labs/10-10-policy-evidence/src/main/java/com/example/ailearning/l10evidence/PolicyEvidenceConfiguration.java)의 `policyReranker(...)` 전체입니다.<br>
Spring이 `DecisionModel`과 1절에서 준비한 `PolicyRetrievalSettings`를 전달합니다.

```java
@Bean
DecisionDocumentReranker policyReranker(DecisionModel decisionModel, PolicyRetrievalSettings settings) {
    // ① 어떤 정책을 답변 근거로 인정할지 정한다.
    var evidenceQuestion = YesNoQuestion.builder()
            .text("Does passage contain direct evidence to answer all or part of query, including evidence "
                    + "that corrects a false premise? The business operation must match: returning an item, "
                    + "exchanging it, and initial delivery are different operations. "
                    + "Read applicability conditions and exceptions together.")
            .whenYes("The passage states a rule, condition, exception or fact that directly answers at least "
                    + "one part of the query about the SAME operation, or corrects its premise. "
                    + "Partial evidence for a multi-part query counts.")
            .whenNo("Only the general topic matches, or the rule is for a different operation. "
                    + "Exchange shipping rules do not answer return shipping questions. "
                    + "Initial delivery charges do not answer return shipping questions. "
                    + "Merely saying another policy applies provides no answer to the requested rule.")
            .build();
    // ② 점수 기준과 최대 근거 수를 지정한다.
    return DecisionDocumentReranker.builder(decisionModel)
            .question(evidenceQuestion)
            .minimumScore(settings.minimumEvidenceScore())
            .topK(settings.selectedCount())
            .timeout(Duration.ofSeconds(20))
            .concurrency(4)
            .build();
}
```

**① 무엇을 근거로 인정할지 정하기**<br>
`text(...)`는 정책에 고객 질문의 전부나 일부에 답할 정보가 있는지 묻습니다.<br>
`whenYes(...)`는 같은 업무의 규정·조건·예외가 질문에 직접 답하거나 잘못된 전제를 바로잡는 경우입니다.<br>
`whenNo(...)`는 주제만 비슷하거나 다른 업무에 해당하는 경우입니다.<br>
예를 들어 교환 비용과 최초 배송 운임은 반품 배송비 질문의 답이 될 수 없지만, “개봉하면 무조건 반품이 안 되나요?”의 전제를 바로잡는 예외 규정은 근거가 될 수 있습니다.

**② 점수 기준과 선정 규모 정하기**<br>
`question(evidenceQuestion)`이 ①의 기준을 재정렬기에 연결합니다.<br>
`minimumScore(...)`와 `topK(...)`는 실제 설정에서 각각 0.55와 4를 사용합니다.<br>
`concurrency(4)`로 최대 4건의 문서 평가를 동시에 진행하고, `timeout(...)`으로 평가를 기다리는 시간을 20초로 제한합니다.<br>
이 `@Bean` 메서드는 앱 시작 시 재정렬기를 준비하며, Jev 평가 요청은 아래 ④에서 발생합니다.

Jev를 호출하는 `DecisionModel` 빈은 System One starter와 YAML의 `spring.ai.model.decision: systemone`, `spring.ai.systemone.*` 설정으로 준비합니다.<br>
실제 API 키·모델 설정은 [실습 README](../../../../labs/10-10-policy-evidence/README.md#실제-모델-테스트)에서 확인합니다.

## 구현 3. 한 요청에서 후보 검색과 근거 선정을 실행하기

[정책 검색·재정렬 코드(Lesson02PolicyEvidenceSearch)](../../../../labs/10-10-policy-evidence/src/main/java/com/example/ailearning/l10evidence/lesson02_retrieval/Lesson02PolicyEvidenceSearch.java)의 `findEvidence(...)` 전체입니다.<br>
질문을 한 번 전달하면, 벡터 검색에서 받은 후보가 같은 메서드 안에서 재정렬과 점수 검사를 거쳐 반환값에 담깁니다.

```java
public PolicyEvidence findEvidence(String question) {
    // ③ 벡터 유사도로 정책 후보를 찾는다.
    var candidates = policyVectorStore.similaritySearch(SearchRequest.builder()
            .query(question)
            .topK(settings.candidateCount())
            .similarityThreshold(SearchRequest.SIMILARITY_THRESHOLD_ACCEPT_ALL)
            .build());
    // ④ 후보마다 답에 필요한 정보가 있는지 평가한다.
    var selectedPolicies = policyReranker.process(new Query(question), candidates);

    // 프레임워크는 판단 실패 문서를 점수 없이 유지할 수 있다. 미평가를 근거 없음으로 처리하지 않는다.
    // ⑤ 선정된 문서에 판단 점수가 빠졌는지 확인한다.
    boolean hasUnjudgedPolicy = selectedPolicies.stream()
            .anyMatch(policy -> !policy.getMetadata().containsKey(DecisionDocumentReranker.SCORE_METADATA_KEY));
    if (hasUnjudgedPolicy) {
        throw new IllegalStateException("일부 정책의 근거 평가를 완료하지 못했습니다. 모델 연결과 로그를 확인하세요.");
    }
    // ⑥ 최초 후보와 최종 근거를 함께 반환한다.
    return new PolicyEvidence(question,
            candidates.stream().map(PolicyPassage::fromDocument).toList(),
            selectedPolicies.stream().map(PolicyPassage::fromDocument).toList());
}
```

**③ 벡터 유사도로 후보 가져오기**<br>
`SearchRequest`에는 검색 질문, 후보 상한 8건, 유사도 기준을 넣습니다.<br>
`SIMILARITY_THRESHOLD_ACCEPT_ALL`을 적용하면 이 실습의 `SimpleVectorStore`는 유사도 0.0 이상인 문서 중 상위 후보를 돌려줍니다.<br>
`similaritySearch(...)`가 질문을 OpenAI로 임베딩하며, 후보에서 `Document.getScore()`로 읽는 값은 벡터 유사도입니다.<br>
저장할 문서의 벡터는 [앱 시작 시](01-policy-documents.md#구현-3-앱-시작-시-임베딩하고-저장소-빈-준비하기) 이미 만듭니다.

**④ 후보마다 Jev 판단 점수 받기**<br>
`process(...)`는 `new Query(question)`의 질문 문자열과 후보 한 건의 `Document.text`를 Jev에 보내며, ①에서 설정한 판단 기준을 사용합니다.<br>
정상적으로 평가되면 예의 가능성을 점수로 읽어 0.55 미만인 문서를 제외하고 높은 점수 순으로 최대 4건을 남깁니다.<br>
판단 점수는 문서 메타데이터의 `decision.rerank.score`에 담깁니다.<br>
후보 8건이 모두 정상 평가되면 Jev 요청도 8건이며, 최대 4건씩 동시에 진행됩니다.<br>
이 실습에서 사용하는 0.55는 초기 기준입니다.<br>
기준을 높이면 불필요한 문서와 함께 질문에 필요한 문서도 빠질 수 있습니다.

**⑤ 점수 없이 남은 문서 확인하기**<br>
Spring AI 재정렬기는 평가에 실패한 문서를 점수 없이 남길 수 있습니다.<br>
재정렬 결과에 점수 키가 없는 문서가 하나라도 있으면 샘플은 예외를 전달합니다.<br>
정상적으로 평가를 마쳤지만 선정된 문서가 0건이면, 다음 단계에서 `NO_EVIDENCE` 안내를 반환할 수 있습니다.

**⑥ 최초 후보와 최종 근거 함께 반환하기**<br>
[검색한 정책 자료형(PolicyPassage)](../../../../labs/10-10-policy-evidence/src/main/java/com/example/ailearning/l10evidence/lesson02_retrieval/PolicyPassage.java)의 `fromDocument(...)`는 `getScore()`의 벡터 유사도와 메타데이터의 판단 점수를 따로 읽습니다.<br>
[검색 후보와 근거 자료형(PolicyEvidence)](../../../../labs/10-10-policy-evidence/src/main/java/com/example/ailearning/l10evidence/lesson02_retrieval/PolicyEvidence.java)는 그 결과를 다음처럼 묶습니다.

| 반환 필드 | 담는 값 | 다음 단계에서의 사용 |
|---|---|---|
| `searchQuestion` | 검색·판단에 사용한 질문 | 학습용 출력과 확인 |
| `candidates` | 벡터 검색 후보, 아직 판단 점수 없음 | 최초 검색과 재정렬 결과 비교 |
| `selectedPolicies` | 기준을 넘은 최종 근거, 판단 점수 있음 | **이 목록만 답변 모델에 전달** |

## 테스트. 검색 1위와 답변에 쓸 정책 비교하기

[로컬 모델 테스트(Lesson03PolicyEvidenceLocalModelTest)](../../../../labs/10-10-policy-evidence/src/test/java/com/example/ailearning/l10evidence/lesson03_answer/Lesson03PolicyEvidenceLocalModelTest.java)의 `반품_기한이_먼저_검색돼도_배송비_근거를_선정해_답변_모델에_보낸다()`를 실행합니다.<br>
선정된 문서가 답변 모델까지 전달됐는지 확인하는 통합 테스트입니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-10-policy-evidence:test \
  --tests '*Lesson03PolicyEvidenceLocalModelTest.반품_기한이_먼저_검색돼도_배송비_근거를_선정해_답변_모델에_보낸다'
```

`===== [ 반품_기한이_먼저_검색돼도_배송비_근거를_선정해_답변_모델에_보낸다 ] ======` 아래에 Jev 요청·응답이 여러 건 나옵니다.<br>
처음 읽을 때는 콘솔에서 `벡터 검색 후보 (14건):`와 `답변 모델에 전달한 근거 (1건):`를 각각 검색하세요.<br>
아래에 각 목록의 첫 줄을 발췌했습니다.

```text
벡터 검색 후보 (14건):
  return-deadline | 유사도=1.0 | 근거 점수=null | 반품 정책 > 미사용 상품 반품 신청 기한
답변 모델에 전달한 근거 (1건):
  return-defect-cost | 유사도=0.9938837488013375 | 근거 점수=0.98 | 반품 정책 > 불량 상품 반품 배송비
```

두 목록만 읽으면 탈락한 정책이 Jev에서 몇 점을 받았는지 안 보입니다.<br>
첫 목록의 `근거 점수=null`은 벡터 검색 결과를 만들 때 이 점수가 아직 없었다는 뜻입니다.<br>
실제로 이 실행의 Jev 요청·응답에서 각 정책의 점수를 찾아 검색 결과와 함께 놓으면 다음과 같습니다.

| 정책 ID | 벡터 유사도 | Jev 응답의 판단 점수 | 기준 0.55 적용 결과 |
|---|---:|---:|---|
| `return-deadline` | 1.0 | 0.05 | 제외 |
| `return-defect-cost` | 약 0.994 | 0.98 | 답변 모델에 전달 |

로컬 OpenAI 서버는 질문과 기한 정책에 같은 벡터를 돌려주므로 기한 정책이 유사도 1.0으로 먼저 나옵니다.<br>
[테스트 설정](../../../../labs/10-10-policy-evidence/src/test/resources/application-test.yml)에서는 14건이 모두 후보에 들어옵니다.<br>
재정렬 단계에서 **판단 점수 0.55 이상을 받은 정책이 배송비 정책 한 건뿐**이어서, 답변 모델에 최대 네 건을 보낼 수 있어도 이번에는 한 건만 보냅니다.

로컬 테스트에서는 벡터와 판단 점수를 정해 둡니다.<br>
실제 모델에서는 필요한 정책이 검색에서 이미 첫 번째로 나올 수 있습니다.<br>
이 콘솔을 열어 두면 다음 수업에서 같은 실행의 채팅 모델 입력까지 읽을 수 있습니다.

## 선택 보충. Jev에 무엇을 보내고 받았는지 확인하기

앞의 `Query`와 `YesNoQuestion`은 Java 객체입니다.<br>
실제 HTTP 요청에서는 Spring AI의 System One 연동이 이 자료를 다음 필드에 담아 Jev API로 보냅니다.<br>
**고객 질문과 문서를 평가하기 위한 판단 질문은 서로 다른 필드**입니다.

| 실제 HTTP 필드 | 담긴 내용 | 연결된 Java 값 |
|---|---|---|
| `state.query` | 고객이 묻는 내용. 후속 질문이면 문맥을 보완한 질문 | `new Query(question)`의 질문 문자열 |
| `state.passage` | 이번 호출에서 평가할 정책 **한 건의 원문** | 후보의 `Document.text` |
| `questions.answers_query.instructions` | 이 정책이 고객 질문에 답할 근거를 담고 있는지 평가하라는 판단 질문 | `evidenceQuestion.text(...)` |
| `questions.answers_query.criteria.true` | 예로 판단할 조건 | `evidenceQuestion.whenYes(...)` |
| `questions.answers_query.criteria.false` | 아니요로 판단할 조건 | `evidenceQuestion.whenNo(...)` |

`answers_query`는 Spring AI 재정렬기가 이 판단 질문에 붙이는 이름입니다.<br>
같은 이름으로 응답을 찾아 점수를 읽습니다.<br>
아래 실제 요청에서 `type: "noul"`은 예·아니요 가능성을 반환하는 API 형식이며, 고객에게 보여 줄 자연어 답변을 요청하는 것이 아닙니다.

### 로그 출력을 켜는 테스트 설정

로컬·Live 테스트에는 다음 설정 한 줄을 연결했습니다.<br>
출력 처리의 구현은 테스트 지원 클래스에 두고 운영 검색·답변 서비스에는 넣지 않았습니다.

```java
@Import(JevHttpLoggingConfiguration.class)
```

[Jev 로그 설정(JevHttpLoggingConfiguration)](../../../../labs/10-10-policy-evidence/src/test/java/com/example/ailearning/l10evidence/support/JevHttpLoggingConfiguration.java)은 Jev HTTP 응답을 다시 읽을 수 있도록 버퍼링을 켜고, [Jev 요청·응답 출력 코드(JevHttpExchangePrinter)](../../../../labs/10-10-policy-evidence/src/test/java/com/example/ailearning/l10evidence/support/jev/JevHttpExchangePrinter.java)를 `RestClient` 인터셉터로 연결합니다.<br>
이 인터셉터는 직렬화된 요청 본문과 수신한 응답 본문의 JSON 들여쓰기만 정리해 출력합니다.<br>
인증 헤더와 API 키는 출력하지 않습니다.

문서 평가는 병렬로 진행하되 출력 구간만 순서대로 처리해 요청과 해당 응답이 한 쌍으로 보이게 합니다.<br>
따라서 로그의 출력 순서는 후보의 유사도 순위나 최종 재정렬 순위와 다를 수 있습니다.

### 🔽 실제 Jev API 요청·응답: 불량 상품 반품 배송비

<details>
<summary><strong>👉 클릭하여 실제 질문·정책 본문·판단 기준과 응답 펼치기</strong></summary>

2026-12-08 `Lesson03PolicyEvidenceOpenAiJevLiveTest`의 `불량_반품에_교환비와_최초_배송_운임을_적용하지_않는다`를 실행해 확보한 HTTP 요청·응답입니다.<br>
후보 8건을 평가한 8쌍 중 **불량 반품 배송비 정책을 평가한 한 쌍**을 발췌했습니다.<br>
아래 두 JSON은 필드와 값을 유지하고 들여쓰기만 정리했으며 그대로 파싱할 수 있습니다.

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

JSON 문자열의 `\n`을 해석해 표시한 정책 원문입니다.<br>
별도의 요청이나 요약문이 아닙니다.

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

응답의 `answers.answers_query.noul`이 이 문서에 대한 예의 가능성입니다.<br>
이 실행의 `0.99`는 샘플의 최소 판단 점수 `0.55` 이상이어서 최종 근거 후보로 남습니다.<br>
이후 상위 문서 수 제한도 적용합니다.<br>
이 값이 전체 질문에 대한 정답률 99%를 뜻하는 것은 아닙니다.

요청은 모델 별칭 `jev-latest`를 지정했고, 응답은 실제 처리 모델을 `jev-1.14.0`으로 돌려줬습니다.<br>
`usage`는 이 정책 한 건의 판단에 사용된 토큰 수입니다.<br>
Jev는 여기서 규정에 따른 고객 답변을 작성하지 않으며, 선정된 정책을 받은 OpenAI 채팅 모델이 다음 단계에서 답변을 작성합니다.

**🔼 ============================= 실제 Jev 요청·응답 끝**

</details>

공식 근거: [Spring AI DecisionModel](https://docs.spring.io/spring-ai/reference/api/decision.html), [재정렬·후속 질문 변환](https://docs.spring.io/spring-ai/reference/api/retrieval-augmented-generation.html), [DecisionDocumentReranker API](https://docs.spring.io/spring-ai/docs/current/api/org/springframework/ai/rag/postretrieval/document/DecisionDocumentReranker.html).

다음: [10-10-3. 선정한 정책으로 답변 만들기](03-grounded-answer.md) · [전체 흐름](../10-policy-evidence.md)
