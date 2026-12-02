# 10-8. 모듈형 RAG로 쇼핑 정책 근거 고르기

**학습 목표** Spring AI의 `RetrievalAugmentationAdvisor`에서 질문 재작성, 문서 검색, 문서 선별, 최종 답변이 어떻게 이어지는지 설명합니다.<br>
벡터 검색으로 찾은 후보 가운데 실제 답변에 쓸 정책이 어떻게 결정되는지 확인합니다.

[실습 모듈 README](../../../labs/10-08-modular-rag/README.md) · [Spring Blog 원문](https://spring.io/blog/2026/10/02/spring-ai-modular-rag-typesafe-jev/)

## ‘반품 기간’이 나온 문서가 모두 답을 담고 있을까?

> 며칠 전에 받은 상품인데 상자를 안 열었어요. 반품 신청은 언제까지 할 수 있나요?

임베딩으로 찾으면 ‘미개봉’과 ‘반품’이라는 단어가 들어 있는 목차도 후보가 될 수 있습니다. 고객에게 **수령 후 14일 이내**라고 안내할 근거는 기간이 적힌 실제 정책 본문입니다.<br>
Spring 블로그는 허리케인 질문에서 주제는 비슷하지만 답이 없는 목록을 걸러 냅니다. 이 실습은 같은 방법을 쇼핑 정책에 적용합니다.

| 문서 후보 | 문서에 있는 내용 |
|---|---|
| [미개봉 반품 정책](../../../labs/10-08-modular-rag/src/main/resources/policies/return-sealed.md) | 일반 상품에 적용되는 수령 후 14일과 접수 조건 |
| [선물 주문 반품 정책](../../../labs/10-08-modular-rag/src/main/resources/policies/return-gift.md) | 기간과 함께 선물 주문에만 필요한 접수 방법 |
| [반품 자료 목차](../../../labs/10-08-modular-rag/src/main/resources/policies/return-index.md) | 반품 기간이라는 항목 이름. 실제 기간은 본문에서 확인해야 함 |

## 검색할 문장과 답변에 쓸 근거를 고르는 흐름

10-6에서는 서비스 코드에서 검색 질문을 다시 썼습니다. 이번에는 **Advisor에 각 단계를 연결**합니다.<br>
쇼핑 상담의 처리 순서는 Java가 구성합니다. 채팅 모델은 검색 문장과 고객 답변을 만듭니다. Jev는 원래 질문과 정책 문서를 읽고 “이 문서에 답할 근거가 있는가?” 같은 판단에 필요한 확률을 반환합니다.

```mermaid
flowchart TD
    Q[고객의 원래 질문] --> W[채팅 모델로 검색 질문 재작성]
    W --> E[채팅 모델로 검색 표현 두 개 더 만들기]
    E --> S[각 문장으로 벡터 검색]
    S --> J[검색 결과를 합치고 중복 문서 제거]
    J --> F[Jev로 답할 근거가 있는 문서 선별]
    F --> R[Jev로 순서를 매기고 상위 한 건 선택]
    Q -. 판정에도 원래 질문 사용 .-> F
    Q -. 답변에도 원래 질문 사용 .-> P[원래 질문에 남은 정책 원문 붙이기]
    R --> P
    P --> A[채팅 모델로 고객 답변 작성]
```

| 단계 | Spring AI 클래스 | 이 실습에서 하는 일 |
|---|---|---|
| 검색 전 | `RewriteQueryTransformer` | 고객 질문을 ‘미개봉 상품 수령 후 반품 신청 기간’ 같은 검색 문장으로 정리합니다. |
| 검색 전 | `MultiQueryExpander` | ‘미개봉 반품 접수 기한’처럼 같은 뜻의 검색 표현을 두 개 더 만듭니다. 정상적으로 확장하면 재작성한 문장을 포함해 세 문장으로 검색합니다. |
| 검색 | `VectorStoreDocumentRetriever` · 기본 `ConcatenationDocumentJoiner` | 문장마다 유사한 정책을 최대 세 건 찾습니다. 같은 문서가 여러 번 검색되면 한 번만 남깁니다. |
| 검색 후 | `DecisionDocumentFilter` | Jev가 원래 질문과 문서 한 건을 받아 관련성과 답변 근거 등을 판단합니다. 이 사례에서는 기간이 없는 목차를 제외합니다. |
| 검색 후 | `DecisionDocumentReranker` | 남은 각 문서가 원래 질문에 답할 수 있는지 다시 점수를 매겨, 가장 높은 문서 한 건을 고릅니다. |
| 답변 준비 | `ContextualQueryAugmenter` | 검색용으로 고쳐 쓴 문장 대신 고객의 원래 질문에 선택한 정책 원문을 붙입니다. |

## 샘플에서 Advisor 연결 읽기

[Lesson08ModularRagService](../../../labs/10-08-modular-rag/src/main/java/com/example/ailearning/l10modular/lesson08_modular/Lesson08ModularRagService.java)는 시작할 때 Markdown 정책을 `SimpleVectorStore`에 적재합니다.<br>
생성자에서 검색·선별 순서를 정의하고, `answer()`에서 `.advisors(modularRagAdvisor)`로 적용합니다.

```java
.documentPostProcessors(
        DecisionDocumentFilter.builder(decisionModel)
                .executor(taskExecutor)
                .failClosed(true)
                .build(),
        DecisionDocumentReranker.builder(decisionModel)
                .executor(taskExecutor)
                .topK(1)
                .build())
```

먼저 문서를 선별한 뒤 남은 문서만 평가하므로, 목차에는 재정렬 점수를 매기지 않습니다.<br>
필터는 문서에 모델을 향한 지시가 있는지, 질문의 전제와 충돌하는지, 주제와 관련 있는지, 답할 근거가 있는지 확인합니다. 예를 들어 고객이 잘못 알고 있는 조건을 바로잡을 문서는 남길 수 있습니다.<br>
이 예제는 `failClosed(true)`를 선택해 Jev가 검사하지 못한 문서를 빼도록 설정합니다. 근거가 모두 빠지면 Advisor는 모델에게 정책으로 답할 수 없다고 안내하도록 지시합니다.

> [!TIP]
> **[💡 참고] 블로그와 샘플의 클래스 이름이 다른 이유**
>
> 블로그 본문은 작성 당시의 `JevDocumentFilter`와 `JevDocumentReranker`를 소개합니다.<br>
> 글 상단의 2.1.0 갱신에 맞춰 이번 예제는 `spring-ai-rag`의 `DecisionDocumentFilter`와 `DecisionDocumentReranker`를 사용합니다. Jev는 System One Starter가 연결하며, OpenAI는 질문 처리·임베딩·최종 답변에 사용합니다. [Spring AI 모듈형 RAG 문서](https://docs.spring.io/spring-ai/reference/api/retrieval-augmented-generation.html)

## 테스트. 검색 후보 중 어떤 정책이 최종 요청에 들어갔는지 확인하기

[Lesson08ModularRagLocalModelTest](../../../labs/10-08-modular-rag/src/test/java/com/example/ailearning/l10modular/lesson08_modular/Lesson08ModularRagLocalModelTest.java)는 `POST /api/rag/modular`에 질문을 보내고 응답을 확인합니다.<br>
OpenAI와 Jev의 HTTP 응답은 고정하고, Advisor, 벡터 저장소, 문서 필터와 재정렬은 실제 코드가 실행합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-08-modular-rag:test --tests '*Lesson08ModularRagLocalModelTest'
```

| 확인할 단계 | 테스트에서 볼 결과 |
|---|---|
| 검색 | 콘솔에서 재작성한 문장과 확장한 두 문장을 확인합니다. |
| 문서 선택 | 세 후보를 선별한 뒤 두 문서만 재정렬합니다. 목차는 재정렬 요청에 포함되지 않습니다. |
| 최종 답변 | 콘솔 응답의 `policyContext`는 `return-sealed` 한 건입니다. 마지막 모델 요청에는 원래 질문과 미개봉 정책 본문이 들어갑니다. |
| Jev 응답 실패 | 로컬 대역이 503을 반환하면 `policyContext`는 빈 목록입니다. 최종 모델 요청에도 정책 본문이 빠집니다. |

`policyContext`는 **모델에게 전달한 문서**입니다. 답변이 문서를 실제 인용했는지, 모든 내용이 정책과 일치하는지는 답변과 원문을 서로 비교해 확인합니다.

## 직접 실행. 미개봉 반품 기간 묻기

[실습 README](../../../labs/10-08-modular-rag/README.md)에 따라 루트 `.env`의 OpenAI 및 TypeSafe 설정을 준비합니다.<br>
앱을 시작하면 문서 임베딩, 질문을 보내면 두 번의 검색 문장 처리와 한 번의 답변 생성, 검색문 임베딩, 후보별 Jev 호출에 실제 API 사용량이 발생합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-08-modular-rag:bootRun
```

다른 터미널에서 요청합니다.

```bash
curl -sS http://127.0.0.1:8128/api/rag/modular \
  -H 'Content-Type: text/plain; charset=UTF-8' \
  --data-raw '며칠 전에 받은 상품인데 상자를 안 열었어요. 반품 신청은 언제까지 할 수 있나요?'
```

응답의 `answer`가 수령 후 14일이라고 안내하는지, `policyContext`가 어떤 정책을 가리키는지 확인합니다. 실제 모델에 따라 문서 선택과 답변 표현은 달라질 수 있습니다.

[이전: VectorStore 정책 갱신](07-policy-reload.md) · [10단원 목차](../10-rag.md) · [다음: 11단원 MCP](../11-mcp-workflow-agent.md)
