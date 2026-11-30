# 7. 정책을 근거로 답하거나 보류하기

**학습 목표** RAG에서 검색한 내용을 모델에 전달하는 방식과, 근거가 없거나 모델이 제시한 출처가 맞지 않을 때 응답 처리 기준을 정하는 주체를 설명합니다.

“미개봉 반품 기간”에는 정책을 찾아 답할 수 있습니다. “우주 여행”은 쇼핑 정책에서 근거를 찾기 어렵습니다. 두 예제에서 이 질문을 넣고 **검색이 비었을 때 채팅 요청을 보내는지**부터 비교합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-00-rag-advisor:test --tests '*Lesson02AdvisorRagLocalModelTest'
./gradlew :Spring-AI-Agent-Learning:labs:10-03-custom-rag:test --tests '*Lesson04RagLocalModelTest'
```

| 같은 입력 | 표준 Advisor 테스트 | 검색 뒤 직접 호출하는 테스트 |
|---|---|---|
| 미개봉 반품 기간 | 전달한 질문·정책 제목·7일을 요청 본문에서 확인 | 전송한 `return-sealed`와 정책 원문, 응답의 출처를 확인 |
| 우주 여행 | HTTP 200, 채팅 요청 1건. 관련 반품 문장은 프롬프트에 없음 | `NO_CONTEXT`, 채팅 요청 0건 |

로컬 테스트는 두 모듈의 정책 문서와 비슷하지 않은 임베딩을 “우주 여행”에 지정합니다. 요청 수는 테스트의 대역 기록을 읽은 값입니다. [표준 Advisor 테스트](../../labs/10-00-rag-advisor/src/test/java/com/example/ailearning/l10advisor/lesson02_advisor/Lesson02AdvisorRagLocalModelTest.java) · [직접 구성 테스트](../../labs/10-03-custom-rag/src/test/java/com/example/ailearning/l10rag/lesson04_generation/Lesson04RagLocalModelTest.java)

## 어떤 근거를 언제 모델에 보낼까?

RAG는 질문에 관련된 자료를 검색해 모델 요청에 함께 넣는 방법입니다. 앞 단원의 벡터 검색 결과에 질문을 합치면 모델이 답변에 사용할 원문을 받습니다. 기본 Advisor는 요청을 구성하는 과정에서 검색하고 모델 호출을 이어갑니다. [표준 RAG Advisor](../lessons/10-rag/02-standard-advisor.md)

직접 구성 버전에서는 Java가 검색과 모델 호출 사이에서 다음 행동을 고릅니다. [Lesson04RagService](../../labs/10-03-custom-rag/src/main/java/com/example/ailearning/l10rag/lesson04_generation/Lesson04RagService.java)의 해당 메서드에서 발췌한 코드입니다.

```java
List<PolicySearchResult> retrievedPolicies = policySearch.searchPolicies(searchQuestion);
if (retrievedPolicies.isEmpty()) {
    return new Reply("NO_CONTEXT", "관련 정책 근거가 없습니다.", List.of());
}
UnverifiedAnswer unverifiedAnswer = requestGroundedAnswer(customerQuestion, retrievedPolicies);
return verifyCitations(unverifiedAnswer, retrievedPolicies);
```

검색한 정책 항목을 모델에 보낸 후에도 네 결과를 구분합니다.

| 관찰 결과 | 결정하는 곳 |
|---|---|
| 검색 없음 → `NO_CONTEXT` | Java가 생성 호출 전에 보류합니다. |
| 문서를 찾았으나 “반품 담당자 이름”에 답할 근거가 없음 → `NO_ANSWER` | 모델이 `answerable=false`를 보내면 Java가 답변을 보류합니다. |
| JSON 형식은 맞고 인용 ID가 비거나 실제 검색 목록에 없음 → `INVALID_CITATION` | Java가 모델이 붙인 인용을 검색 결과와 대조합니다. |
| 텍스트가 응답 객체로 변환되지 않음 → HTTP 500 | 구조화 응답 변환이 실패하고 Controller에서 요청 실패로 처리됩니다. |

[같은 정책을 토큰 수로 나누기](../lessons/10-rag/03-01-standard-indexing-extension.md) · [제목별로 나누고 출처 붙이기](../lessons/10-rag/03-02-custom-indexing.md) · [관련 항목을 넣어 생성하기](../lessons/10-rag/04-custom-generation.md) · [출처 검사](../lessons/10-rag/05-evidence.md)

[표준 Advisor 실습 실행 안내](../../labs/10-00-rag-advisor/README.md) · [직접 구성한 RAG 실습 실행 안내](../../labs/10-03-custom-rag/README.md)

## “주문 후 7일”을 프로그램이 통과시킬 수 있을까?

```bash
./gradlew :Spring-AI-Agent-Learning:labs:12-00-evaluation:test --tests '*Lesson07RagStageEvaluationLocalModelTest'
```

사람이 원문을 읽고 이 평가의 기대 문서 ID를 `return-sealed`, 확인할 문구를 `7일`로 정합니다. 검색기가 이 문서를 찾고 대역 답변에 “주문 후 7일”이 들어가면 두 규칙은 통과합니다. 원문의 기준은 **수령 후**라 날짜의 뜻은 틀렸습니다. 테스트의 `retrievedIds`는 검색기가 찾은 목록입니다. 앞 절의 `sourceIds`는 모델이 답변에 붙이는 인용이며, 여기서 평가하는 값과 별도로 읽습니다.

[평가 사례 만들기](../lessons/12-evaluation/01-cases.md) · [검색과 답변을 따로 평가하는 코드](../lessons/12-evaluation/07-retrieval-and-generation.md) · [평가 실습 README](../../labs/12-00-evaluation/README.md)

[이전 단원](06-policy-search.md) · [목차](../curriculum.md) · [다음 단원: 쇼핑 상담 한 건을 끝까지 검증하기](08-complete-counsel.md)
