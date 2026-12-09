# 10-8. 모듈형 RAG로 쇼핑 정책 근거 고르기

**학습 목표** Spring AI의 `RetrievalAugmentationAdvisor`에서 질문 재작성, 문서 검색, 문서 선별, 최종 답변이 어떻게 이어지는지 설명합니다.<br>
벡터 검색으로 찾은 문서에 고객 질문에 답할 근거가 있는지 판별하고, 그중 답변에 쓸 정책을 고르는 과정을 확인합니다.

[실습 모듈 README](../../../labs/10-08-modular-rag/README.md) · [Spring Blog 원문](https://spring.io/blog/2026/10/02/spring-ai-modular-rag-typesafe-jev/)

## ‘반품 기간’이 나온 문서가 모두 답을 담고 있을까?

> 며칠 전에 받은 상품인데 상자를 안 열었어요.<br>
> 반품 신청은 언제까지 할 수 있나요?

임베딩으로 찾으면 ‘미개봉’과 ‘반품’이라는 단어가 들어 있는 목차도 후보가 될 수 있습니다.<br>
고객에게 **수령 후 14일 이내**라고 안내할 근거는 기간이 적힌 실제 정책 본문입니다.

| 문서 후보 | 문서에 있는 내용 |
|---|---|
| [미개봉 반품 정책](../../../labs/10-08-modular-rag/src/main/resources/policies/return-sealed.md) | 일반 상품에 적용되는 수령 후 14일과 접수 조건 |
| [선물 주문 반품 정책](../../../labs/10-08-modular-rag/src/main/resources/policies/return-gift.md) | 기간과 함께 선물 주문에만 필요한 접수 방법 |
| [반품 자료 목차](../../../labs/10-08-modular-rag/src/main/resources/policies/return-index.md) | 반품 기간이라는 항목 이름. 실제 기간은 본문에서 확인해야 함 |

## RetrievalAugmentationAdvisor는 언제 동작할까?

`RetrievalAugmentationAdvisor`는 우리말로 **검색 증강 어드바이저**입니다.<br>
여기서 ‘증강’은 검색한 문서를 모델의 입력에 추가해 답변에 쓸 근거를 보강한다는 뜻입니다.

이 Advisor는 `ChatClient`가 최종 답변을 모델에 요청하기 전에 관련 문서를 찾아 사용자 메시지에 붙입니다.<br>
질문을 다듬는 방법, 문서를 검색하는 방법, 검색 결과를 고르는 방법을 단계별로 지정할 수 있어서 **모듈형 RAG**라고 부릅니다.<br>
사용하려면 `spring-ai-rag` 의존성을 추가하고, `.documentRetriever(...)`에 문서 검색기를 연결합니다.<br>
재작성·확장·선별은 이 실습에서 추가한 단계입니다. [실습 build.gradle](../../../labs/10-08-modular-rag/build.gradle) · [Spring AI 공식 모듈형 RAG 안내](https://docs.spring.io/spring-ai/reference/api/retrieval-augmented-generation.html)

[모듈형 RAG 서비스(Lesson08ModularRagService)](../../../labs/10-08-modular-rag/src/main/java/com/example/ailearning/l10modular/lesson08_modular/Lesson08ModularRagService.java)에서는 다음 순서로 사용합니다.

1. **앱 시작 시** 생성자에서 md 파일로 작성된 정책을 `SimpleVectorStore`에 적재합니다. <br> 이어서 `RetrievalAugmentationAdvisor.builder()`로 검색 단계를 연결하고, 만든 Advisor를 `modularRagAdvisor`에 보관합니다.
2. **고객이 질문하면** `answer()`에서 `.user(customerQuestion)`으로 원래 질문을 넣고, <br> `.advisors(modularRagAdvisor)`로 이번 요청에 Advisor를 적용합니다.
3. **`chatResponse()`를 호출하면** 실제 처리가 시작됩니다. <br> Advisor가 정책을 찾아 프롬프트를 준비한 뒤 채팅 모델이 답변합니다.<br>
   서비스는 `ChatResponse`의 메타데이터에서 선택한 정책 목록을 조회하고, 각 정책의 ID와 파일 경로를 `policyContext`로 반환합니다.<br>
   [Spring AI ChatClient 안내](https://docs.spring.io/spring-ai/reference/api/chatclient.html) · [Spring AI 2.1.0의 검색 증강 Advisor 구현(RetrievalAugmentationAdvisor)](https://github.com/spring-projects/spring-ai/blob/v2.1.0/spring-ai-rag/src/main/java/org/springframework/ai/rag/advisor/RetrievalAugmentationAdvisor.java)

```java
// answer()에서 시스템 메시지 설정을 생략한 발췌
var chatResponse = chatClient
        .prompt()
        .user(customerQuestion)
        .advisors(modularRagAdvisor)
        .call()
        .chatResponse();

// getPolicyContexts()에서 선택한 정책 목록을 읽는 부분
List<Document> policyDocuments = chatResponse.getMetadata()
        .get(RetrievalAugmentationAdvisor.DOCUMENT_CONTEXT);
```

`DOCUMENT_CONTEXT`는 값이 `"rag_document_context"`인 `public static final String` 상수입니다.<br>
Advisor는 선별·재정렬을 마친 문서 목록을 처리 중에 쓰는 `context` Map에 저장하고, 응답 메타데이터에도 같은 키로 담습니다.<br>
키는 고정이고, 그 키로 조회하는 `List<Document>`는 요청의 검색·선별 결과에 따라 달라집니다.

## 검색할 문장과 답변에 쓸 근거를 고르는 흐름

10-6에서는 서비스 코드에서 검색 질문을 다시 썼습니다.<br>
이번에는 Java 코드에서 각 단계를 Advisor에 연결합니다.<br>
이 실습에서는 OpenAI 채팅 모델이 검색 문장과 최종 답변을 만들고, TypeSafe Jev는 고객 질문과 문서 한 건을 받아 답할 근거가 있는지 평가합니다.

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

## 생성자에서 준비한 객체를 Advisor에 연결하기

생성자에서 검색에 쓰일 객체를 하나씩 만들어 지역 변수에 담습니다.<br>
마지막에 `RetrievalAugmentationAdvisor.builder()`에 각 객체를 전달하면 아래처럼 전체 흐름을 읽을 수 있습니다.<br>
예를 들어 `rewriteQueryTransformer`는 이 서비스의 변수 이름이고, `queryTransformers`는 재작성 객체를 받아 보관하는 Advisor의 멤버입니다.

```java
modularRagAdvisor = RetrievalAugmentationAdvisor.builder()
        .queryTransformers(rewriteQueryTransformer) // 고객 질문을 검색에 쓰기 좋은 문장으로 바꾼다.
        .queryExpander(multiQueryExpander) // 재작성한 문장으로 검색 표현을 더 만든다.
        .documentRetriever(policyDocumentRetriever) // 검색 문장마다 관련 정책을 찾는다.
        // 검색 결과를 먼저 합치는 단계는 Advisor의 기본 병합기를 사용한다.
        .documentPostProcessors(policyDocumentFilter, policyDocumentReranker) // Jev로 후보를 선별한 뒤 재정렬한다.
        .queryAugmenter(policyContextAugmenter) // 고객의 원래 질문에 선택한 정책 본문을 붙인다.
        .taskExecutor(taskExecutor) // 여러 검색 문장의 벡터 검색을 병렬로 실행한다.
        .build();
```

## RetrievalAugmentationAdvisor의 구성 객체와 실행 설정

| Advisor 멤버 | 하는 일 | 이 샘플에서 사용하는 구성 |
|---|---|---|
| [`queryTransformers`](#-querytransformers로-질문을-다시-쓰기) | 검색에 쓰기 좋게 질문을 바꿉니다. | `rewriteQueryTransformer` |
| [`queryExpander`](#-queryexpander로-검색-문장을-늘리기) | 같은 정보를 찾을 검색 문장을 더 만듭니다. | `multiQueryExpander` |
| [`documentRetriever`](#-documentretriever로-문장마다-정책-검색하기) | 각 검색 문장으로 관련 문서를 가져옵니다. | `policyDocumentRetriever` |
| [`documentJoiner`](#-documentjoiner로-검색-결과-모으기) | 문장별 검색 결과를 하나로 합치고 중복 문서를 제거합니다. | Advisor가 준비하는 기본 병합기 |
| [`documentPostProcessors`](#-documentpostprocessors로-문서를-선별하고-재정렬하기) | 합친 후보 목록을 걸러 내고 다시 정렬합니다. | `policyDocumentFilter` → `policyDocumentReranker` |
| [`queryAugmenter`](#-queryaugmenter로-최종-답변용-입력-만들기) | 고객 질문과 선택한 정책으로 답변 모델의 입력을 만듭니다. | `policyContextAugmenter` |
| [`taskExecutor`](#-taskexecutor로-여러-검색을-동시에-실행하기) | 여러 검색 문장의 벡터 검색을 병렬로 실행합니다. | Spring Boot가 준비한 `applicationTaskExecutor` |
| [`scheduler`](#-scheduler가-사용되는-시점) | 스트리밍 요청에서 Advisor의 작업을 실행할 스케줄러입니다. | 기본 `BaseAdvisor.DEFAULT_SCHEDULER` |
| [`order`](#-order로-다른-advisor와-실행-순서-정하기) | 여러 Advisor가 있을 때 이 Advisor의 실행 순서를 정하는 숫자입니다. | 기본값 `0` |

## RetrievalAugmentationAdvisor의 메서드 목록

`RetrievalAugmentationAdvisor.builder()`는 설정용 `Builder`를 반환합니다.<br>
예를 들어 `queryTransformers(...)`에는 `QueryTransformer`가 필요하므로, 샘플은 `RewriteQueryTransformer`로 만든 `rewriteQueryTransformer`를 전달합니다.<br>
**1종**은 Spring AI 2.1.0의 `spring-ai-rag` 모듈에서 해당 인자 타입을 구현하는 클래스가 하나라는 뜻입니다.<br>
실습에서 사용하는 클래스에는 **샘플 사용**을 표시합니다. [Spring AI Builder API](https://docs.spring.io/spring-ai/docs/current/api/org/springframework/ai/rag/advisor/RetrievalAugmentationAdvisor.Builder.html) · [Spring AI 모듈형 RAG 안내](https://docs.spring.io/spring-ai/reference/api/retrieval-augmented-generation.html)

| 호출하는 곳 | 메서드 | 역할 | 인자로 전달할 객체의 구현 클래스 또는 값 |
|---|---|---|---|
| `RetrievalAugmentationAdvisor` | `builder()` | Advisor에 연결할 객체를 지정하는 `Builder`를 만듭니다. | — |
| `Builder` | `queryTransformers(QueryTransformer...)`<br>`queryTransformers(List<QueryTransformer>)` | 질문 변환기를 개별 인자로 나열하거나 목록으로 전달합니다. 등록한 순서대로 적용합니다. | 3종<br>`RewriteQueryTransformer` **(샘플 사용)**<br>`CompressionQueryTransformer`<br>`TranslationQueryTransformer` |
| `Builder` | `queryExpander(QueryExpander)` | 검색에 사용할 질문을 여러 표현으로 늘리는 객체를 등록합니다. | **1종** · `MultiQueryExpander` **(샘플 사용)** |
| `Builder` | `documentRetriever(DocumentRetriever)` | 문서 검색기를 등록합니다. Advisor를 만들 때 필요한 설정입니다. | **1종** · `VectorStoreDocumentRetriever` **(샘플 사용)** |
| `Builder` | `documentJoiner(DocumentJoiner)` | 문장별 검색 결과를 합치는 객체를 등록합니다. | **1종** · `ConcatenationDocumentJoiner` **(샘플 사용 · Advisor 기본값)** |
| `Builder` | `documentPostProcessors(DocumentPostProcessor...)`<br>`documentPostProcessors(List<DocumentPostProcessor>)` | 검색 결과를 선별하고 재정렬할 객체를 등록합니다. | 2종<br>`DecisionDocumentFilter` **(샘플 사용)**<br>`DecisionDocumentReranker` **(샘플 사용)** |
| `Builder` | `queryAugmenter(QueryAugmenter)` | 선택된 문서와 원래 질문으로 사용자 메시지를 만드는 객체를 등록합니다. | **1종** · `ContextualQueryAugmenter` **(샘플 사용)** |
| `Builder` | `taskExecutor(TaskExecutor)` | 검색 문장마다 벡터 검색 작업을 실행할 실행기를 지정합니다. | Spring Framework의 `ThreadPoolTaskExecutor`, `SimpleAsyncTaskExecutor` 등<br>샘플은 Spring Boot가 준비한 `applicationTaskExecutor`를 전달합니다. [Spring Boot 실행기 설정](https://docs.spring.io/spring-boot/reference/features/task-execution-and-scheduling.html) |
| `Builder` | `scheduler(Scheduler)` | 스트리밍 요청에서 Advisor의 작업을 실행할 스케줄러를 지정합니다. | Reactor의 `Schedulers`로 얻는 `Scheduler` 객체<br>Spring AI 기본값은 `Schedulers.boundedElastic()`으로 만든 객체입니다. |
| `Builder` | `order(Integer)` | 여러 Advisor 사이에서 이 Advisor가 실행될 순서를 지정합니다. | 정수 값. 기본값은 `0`입니다. |
| `Builder` | `build()` | 위 설정을 적용해 `RetrievalAugmentationAdvisor` 객체를 만듭니다. | — |

`RetrievalAugmentationAdvisor`는 `BaseAdvisor`를 구현합니다.<br>
만들어진 Advisor를 `ChatClient`에 등록하면 Spring AI가 아래 메서드를 사용합니다. [Spring AI 2.1.0의 Advisor 기본 구현(BaseAdvisor)](https://github.com/spring-projects/spring-ai/blob/v2.1.0/spring-ai-client-chat/src/main/java/org/springframework/ai/chat/client/advisor/api/BaseAdvisor.java)

| `RetrievalAugmentationAdvisor` 메서드 | 메서드를 정의한 인터페이스 | 이 Advisor에서 하는 일 |
|---|---|---|
| `before(ChatClientRequest, AdvisorChain)` | `BaseAdvisor`의 추상 메서드 | 최종 답변 모델을 호출하기 전에 검색·선별을 실행하고, 그 결과로 사용자 메시지를 구성합니다. |
| `after(ChatClientResponse, AdvisorChain)` | `BaseAdvisor`의 추상 메서드 | 최종 모델 응답을 받은 뒤 선택한 문서 목록을 `ChatResponse`의 메타데이터에 담습니다. |
| `getScheduler()` | `BaseAdvisor`의 기본 메서드 | 기본 구현을 재정의해 이 Advisor에 설정된 스트리밍 스케줄러를 반환합니다. |
| `getOrder()` | `Advisor`가 상속하는 `Ordered` | Spring AI가 Advisor 체인의 순서를 정할 때 사용할 값을 반환합니다. [Spring Framework Ordered API](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/core/Ordered.html) |

### 🔽 queryTransformers로 질문을 다시 쓰기

<details>
<summary><strong>👉 클릭하여 검색 문장을 만드는 과정 펼치기</strong></summary>

고객은 “며칠 전에 받은 상품인데 상자를 안 열었어요. 반품 신청은 언제까지 할 수 있나요?”라고 묻습니다.<br>
`RewriteQueryTransformer`는 이 질문에서 ‘상자를 안 열었어요’를 ‘미개봉’으로 표현해 ‘미개봉 상품 수령 후 반품 신청 기간’이라는 검색 문장을 만듭니다.<br>
`queryTransformers`는 여러 변환기를 받을 수 있는 목록이며, 이 예제에서는 재작성 객체 한 개를 연결합니다.<br>
Advisor는 고객의 원래 질문을 문서 선별과 최종 답변에 쓸 수 있도록 따로 보관합니다.

```java
var rewriteQueryTransformer = RewriteQueryTransformer.builder()
        .chatClientBuilder(searchQuestionClientBuilder)
        .build();
```

**🔼 ============================= 질문 재작성 설명 끝**

</details>

### 🔽 queryExpander로 검색 문장을 늘리기

<details>
<summary><strong>👉 클릭하여 세 검색 문장이 만들어지는 과정 펼치기</strong></summary>

‘미개봉’으로 표현된 정책도 있고 ‘포장을 열지 않은 상품’으로 표현된 정책도 있을 수 있습니다.<br>
`MultiQueryExpander`에 `numberOfQueries(2)`를 주면, 재작성한 문장을 바탕으로 같은 뜻의 다른 검색 문장 두 개를 요청합니다.<br>
`includeOriginal(true)`에서 `original`은 **이 객체에 들어온 재작성 문장**입니다.<br>
정상적으로 확장되면 로컬 테스트의 다음 세 문장을 각각 검색에 사용합니다.

- 미개봉 상품 수령 후 반품 신청 기간
- 미개봉 반품 접수 기한
- 포장을 열지 않은 상품의 반품 가능 날짜

```java
var multiQueryExpander = MultiQueryExpander.builder()
        .chatClientBuilder(searchQuestionClientBuilder)
        .numberOfQueries(2)
        .includeOriginal(true)
        .build();
```

재작성과 확장은 `searchQuestionClientBuilder`로 만든 클라이언트를 사용합니다.<br>
이 빌더는 생성자에서 `chatClientBuilder.clone()`으로 준비하며, 고객에게 보낼 최종 답변은 `answer()`의 `chatClient`로 요청합니다.

**🔼 ============================= 검색 문장 확장 설명 끝**

</details>

### 🔽 documentRetriever로 문장마다 정책 검색하기

<details>
<summary><strong>👉 클릭하여 문서 검색기와 검색 건수 설정 펼치기</strong></summary>

Spring AI 2.1.0의 `spring-ai-rag`가 제공하는 `DocumentRetriever` 구현 클래스는 `VectorStoreDocumentRetriever` 한 종류입니다.<br>
이 샘플은 이 클래스에 `policyVectorStore`를 연결해 `policyDocumentRetriever`를 만듭니다. [Spring AI DocumentRetriever API](https://docs.spring.io/spring-ai/docs/current/api/org/springframework/ai/rag/retrieval/search/DocumentRetriever.html)

벡터 저장소는 검색 문장을 임베딩으로 바꾸고, 적재할 때 만든 정책 임베딩과 비교합니다.<br>
`similarityThreshold(0.50)`은 검색 후보로 삼을 최소 유사도입니다.<br>
`topK(3)`은 **검색 문장 하나당** 가져오는 최대 건수이므로, 유사도 기준을 충족한 문서가 두 건이면 두 건만 반환합니다.

```java
var policyDocumentRetriever = VectorStoreDocumentRetriever.builder()
        .vectorStore(policyVectorStore)
        .topK(3)
        .similarityThreshold(0.50)
        .build();
```

기존에 사내 정책 검색 API가 있다면, 그 API를 호출하는 클래스를 만들어 `DocumentRetriever`를 구현할 수 있습니다.<br>
그 클래스의 `retrieve(Query)`에서 `query.text()`로 검색 문장을 꺼내 API에 보내고, 검색 결과의 ID와 본문을 `Document` 목록으로 바꿔 반환합니다.<br>
만든 객체를 `.documentRetriever(...)`에 전달하면 Advisor가 이 목록을 받아 이후의 문서 선별과 재정렬에 사용합니다.

**🔼 ============================= 문서 검색 설명 끝**

</details>

### 🔽 documentJoiner로 검색 결과 모으기

<details>
<summary><strong>👉 클릭하여 겹치는 정책을 하나로 합치는 과정 펼치기</strong></summary>

예를 들어 첫 검색에서 `return-sealed`와 `return-index`를 찾고, 두 번째 검색에서도 `return-sealed`를 찾았다고 합시다.<br>
기본 `ConcatenationDocumentJoiner`는 **문서 ID가 같은 후보를 한 건으로 남겨** `return-sealed`를 Jev 선별에 한 번만 넘깁니다.<br>
합친 후보는 검색 점수가 높은 순으로 정리됩니다.<br>
이 샘플처럼 `.documentJoiner(...)`를 생략하면 Spring AI가 이 기본 객체를 준비합니다. [기본 문서 병합기 API](https://docs.spring.io/spring-ai/docs/current/api/org/springframework/ai/rag/retrieval/join/ConcatenationDocumentJoiner.html)

**🔼 ============================= 검색 결과 병합 설명 끝**

</details>

### 🔽 documentPostProcessors로 문서를 선별하고 재정렬하기

<details>
<summary><strong>👉 클릭하여 목차가 빠지고 정책 한 건이 남는 이유 펼치기</strong></summary>

Advisor는 후처리 객체를 등록한 순서대로 실행합니다.<br>
두 객체 모두 **고객의 원래 질문**과 비교할 문서를 Jev에 보냅니다.

1. `policyDocumentFilter`는 후보에 답할 근거가 있는지 검사합니다.<br>
   이 로컬 테스트에서는 후보 세 건 중 기간이 적혀 있지 않은 목차가 빠집니다.<br>
   `failClosed(true)`이면 Jev 검사를 완료하지 못한 문서도 후보에서 제외합니다.
2. `policyDocumentReranker`는 선별을 통과한 두 건에 점수를 매깁니다.<br>
   `topK(1)`로 점수가 가장 높은 `return-sealed` 한 건을 남깁니다.

```java
var policyDocumentFilter = DecisionDocumentFilter.builder(decisionModel)
        .executor(taskExecutor)
        .failClosed(true) // 검사를 끝내지 못한 문서는 후보에서 제외한다.
        .build();

var policyDocumentReranker = DecisionDocumentReranker.builder(decisionModel)
        .executor(taskExecutor)
        .topK(1)
        .build();
```

두 객체의 정의에서 `.executor(taskExecutor)`는 같은 단계의 여러 문서에 대한 Jev 요청을 병렬로 처리하도록 연결합니다.<br>
`decisionModel`과 Jev의 연결은 아래의 자동 설정 보충 설명에서 확인할 수 있습니다.

**🔼 ============================= 문서 선별과 재정렬 설명 끝**

</details>

### 🔽 queryAugmenter로 최종 답변용 입력 만들기

<details>
<summary><strong>👉 클릭하여 선택한 정책을 사용자 메시지에 넣는 과정 펼치기</strong></summary>

`policyContextAugmenter`는 고객이 처음 입력한 질문과 선택된 정책 원문을 묶어 최종 요청의 **사용자 메시지**를 만듭니다.<br>
이 예시에서 답변 모델이 읽는 것은 처음의 고객 질문과 ‘수령 후 14일’이 담긴 `return-sealed` 본문입니다.<br>
선택된 정책이 0건이면 `allowEmptyContext(false)` 설정으로 “정책에서 확인할 수 없다”고 안내하라는 지시를 구성합니다.<br>
최종 모델 호출은 이어지고, 응답의 `policyContext`는 빈 목록입니다.

```java
var policyContextAugmenter = ContextualQueryAugmenter.builder()
        .allowEmptyContext(false) // 남은 정책이 없으면 근거가 없다고 답하도록 지시한다.
        .build();
```

**🔼 ============================= 답변용 입력 구성 설명 끝**

</details>

### 🔽 taskExecutor로 여러 검색을 동시에 실행하기

<details>
<summary><strong>👉 클릭하여 검색 작업을 병렬로 실행하는 설정 펼치기</strong></summary>

Advisor에 전달한 `.taskExecutor(taskExecutor)`는 각 검색 문장의 벡터 검색을 별도 작업으로 실행하는 데 쓰입니다.<br>
세 검색이 완료되면 Advisor가 결과 목록을 모아 `documentJoiner`에 전달합니다.<br>
이 실습은 Spring Boot의 `applicationTaskExecutor`를 주입받아 벡터 검색, 문서별 선별 요청, 문서별 재정렬 요청에 같은 실행기를 사용합니다.

**🔼 ============================= 검색 작업 실행 설명 끝**

</details>

### 🔽 scheduler가 사용되는 시점

<details>
<summary><strong>👉 클릭하여 스트리밍 스케줄러의 역할 펼치기</strong></summary>

`.stream()`으로 응답을 조금씩 받는 요청에서는 Spring AI가 스케줄러에 Advisor의 전처리 작업을 맡깁니다.<br>
이 샘플은 `.call()`로 일반 응답을 받으며, `.scheduler(...)` 설정은 Spring AI 기본값에 맡깁니다. [Spring AI 2.1.0의 스트리밍 Advisor 구현(BaseAdvisor)](https://github.com/spring-projects/spring-ai/blob/v2.1.0/spring-ai-client-chat/src/main/java/org/springframework/ai/chat/client/advisor/api/BaseAdvisor.java)

**🔼 ============================= 스트리밍 스케줄러 설명 끝**

</details>

### 🔽 order로 다른 Advisor와 실행 순서 정하기

<details>
<summary><strong>👉 클릭하여 Advisor 간 실행 순서 펼치기</strong></summary>

`order`는 로깅이나 메모리 Advisor를 함께 등록할 때 **요청을 어느 Advisor가 먼저 받는지** 정합니다.<br>
작은 값의 Advisor가 먼저 요청을 받습니다.<br>
이 예제의 `RetrievalAugmentationAdvisor`는 기본값 `0`을 사용합니다.<br>
그 안의 재작성·검색·선별 단계는 위 흐름도의 순서로 실행됩니다. [08-5 Advisor 순서 실습](../08-advisors/05-advisor-order.md)

**🔼 ============================= Advisor 순서 설명 끝**

</details>

### 🔽 DecisionModel은 어떻게 TypeSafe Jev에 연결될까?

<details>
<summary><strong>👉 클릭하여 자동 설정과 Jev 호출 흐름 펼치기</strong></summary>

**서비스는 왜 `DecisionModel`을 받을까?**<br>
블로그 본문은 TypeSafe 전용인 `JevDocumentFilter`와 `JevDocumentReranker`를 소개합니다.<br>
이 실습은 글 상단의 Spring AI 2.1.0 갱신에 맞춰 여러 판정 모델에 공통으로 쓸 수 있는 `DecisionDocumentFilter`와 `DecisionDocumentReranker`를 사용합니다.<br>
두 클래스의 `builder(decisionModel)`에 전달하는 객체가 실제 호출 대상을 결정합니다. [Spring Blog의 2.1.0 갱신](https://spring.io/blog/2026/10/02/spring-ai-modular-rag-typesafe-jev/) · [Spring AI 모듈형 RAG 문서](https://docs.spring.io/spring-ai/reference/api/retrieval-augmented-generation.html)

**Spring Boot가 주입할 객체를 준비하는 과정**<br>
[build.gradle](../../../labs/10-08-modular-rag/build.gradle)의 `spring-ai-starter-model-systemone`이 System One 클라이언트와 판정 모델을 준비하는 자동 설정을 추가합니다.<br>
[application.yml](../../../labs/10-08-modular-rag/src/main/resources/application.yml)에서 연결에 필요한 설정만 발췌하면 다음과 같습니다.

```yaml
spring:
  ai:
    model:
      decision: systemone
    systemone:
      base-url: https://api.typesafe.ai
      api-key: ${TYPESAFE_API_KEY}
      decision:
        model: ${TYPESAFE_DEFAULT_MODEL:jev-latest}
```

1. `spring.ai.model.decision: systemone`이 System One 방식의 판정 모델 자동 설정을 선택합니다.
2. 자동 설정은 TypeSafe 서버 주소와 API 키로 `SystemOneClient`를 만들고, 이 클라이언트와 모델 이름을 사용하는 `SystemOneDecisionModel`을 빈으로 등록합니다.<br>
   모델 이름을 따로 설정하지 않으면 `jev-latest`를 사용합니다.
3. `SystemOneDecisionModel`이 `DecisionModel`을 구현하므로 Spring이 `Lesson08ModularRagService`의 생성자에 이 객체를 주입합니다.<br>
   서비스는 주입받은 객체를 필터와 재정렬기에 함께 전달합니다.

**문서 선별과 재정렬에서 Jev를 호출하는 순서**<br>
Advisor가 검색 결과를 모은 뒤 먼저 필터를 실행합니다.<br>
필터는 **고객의 원래 질문과 후보 문서 한 건**을 판정 모델에 보내고, Jev가 반환한 확률에 기준을 적용해 문서를 남길지 결정합니다.<br>
필터는 문서에 모델을 향한 지시가 있는지, 질문의 전제와 충돌하는지, 주제와 관련 있는지, 답할 근거가 있는지 확인합니다.<br>
예를 들어 고객이 잘못 알고 있는 조건을 바로잡을 문서는 남길 수 있습니다.<br>
선별이 끝나면 재정렬기가 **남은 문서만** Jev에 보냅니다.<br>
아래 그림은 선별을 통과한 한 문서의 판정 경로를 보여 줍니다.<br>
후보가 여러 개면 같은 단계의 문서별 요청은 병렬로 실행될 수 있습니다.

```mermaid
sequenceDiagram
    participant A as RetrievalAugmentationAdvisor
    participant F as DecisionDocumentFilter
    participant R as DecisionDocumentReranker
    participant D as SystemOneDecisionModel
    participant J as TypeSafe Jev

    A->>F: 원래 질문과 검색 후보 목록
    F->>D: 원래 질문과 후보 문서 한 건으로 선별 판정 요청
    D->>J: SystemOneClient로 POST /v1/systemone
    J-->>D: 관련성·답변 근거 등에 대한 확률
    D-->>F: DecisionResponse
    F-->>A: 판정 기준을 통과한 문서 목록
    A->>R: 원래 질문과 선별에서 남은 문서 목록
    R->>D: 원래 질문과 문서 한 건으로 점수 요청
    D->>J: SystemOneClient로 POST /v1/systemone
    J-->>D: 문서가 질문에 답할 수 있을 확률
    D-->>R: DecisionResponse
    R-->>A: 점수가 가장 높은 문서 한 건
```

마지막으로 Advisor가 남은 정책 원문을 원래 질문에 붙입니다.<br>
이 요청을 받은 OpenAI 채팅 모델이 고객 답변을 작성합니다.<br>
아래 로컬 테스트에서는 Jev 대역의 `/v1/systemone` 요청 기록을 읽어 선별 요청 3건과 재정렬 요청 2건을 확인합니다.

**🔼 ============================= Jev 연결 설명 끝**

</details>

## 테스트. 검색 후보 중 어떤 정책이 최종 요청에 들어갔는지 확인하기

[로컬 모델 테스트(Lesson08ModularRagLocalModelTest)](../../../labs/10-08-modular-rag/src/test/java/com/example/ailearning/l10modular/lesson08_modular/Lesson08ModularRagLocalModelTest.java)는 `POST /api/rag/modular`에 질문을 보내고 응답을 확인합니다.<br>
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

`policyContext`에는 **답변 모델의 입력에 사용한 정책의 ID와 파일 경로**가 들어갑니다.<br>
답변이 문서를 실제 인용했는지, 모든 내용이 정책과 일치하는지는 답변과 원문을 서로 비교해 확인합니다.

## 선택 실습. 검색 중간 결과를 콘솔에서 보기

고객이 “제가 직접 주문한 미개봉 상품입니다. 받은 날부터 며칠 안에 반품을 신청할 수 있고, 주문 내역에서 어떤 메뉴를 눌러야 하나요?”라고 묻습니다.<br>
질문이 검색 문장으로 바뀌는 순간부터 최종 답변을 받는 순간까지 콘솔에서 확인합니다.<br>
[단계별 출력 서비스(Lesson08ModularRagServiceForTrace)](../../../labs/10-08-modular-rag/src/main/java/com/example/ailearning/l10modular/lesson08_modular/Lesson08ModularRagServiceForTrace.java)는 각 단계의 Spring AI 객체를 호출하고, 받은 결과를 출력한 뒤 다음 단계로 넘깁니다.<br>
로컬 테스트와 Live 테스트는 이 서비스를 주입받아 기본 실습과 같은 방식으로 `answer(질문)`을 호출합니다.

단계별 출력 샘플은 **고객 질문 원문, 재작성한 질문, 확장한 표현 두 개**로 각각 검색합니다.

### 🔽 고객이 처음 보낸 질문도 검색하기

<details>
<summary><strong>👉 클릭하여 고객이 입력한 문장으로도 검색하는 코드 보기</strong></summary>

고객이 말한 ‘직접 주문한’ 같은 조건이 재작성에서 빠질 수 있습니다.<br>
샘플은 고객이 입력한 문장으로도 검색해 그 결과를 후보에 포함합니다.

**1.<br>
`answer()`에서 고객 질문 원문을 이번 요청에 보관합니다.**

아래 발췌 코드의 `.user(question)`은 고객 메시지를 등록합니다.<br>
`.param(ORIGINAL_CUSTOMER_QUESTION, question)`은 같은 문장을 Advisor가 읽을 수 있도록 이번 요청의 정보에 보관합니다.<br>
이때 키는 클래스에 선언된 `"trace.originalCustomerQuestion"`입니다.

```java
ChatResponse response = chatClient
        .prompt()
        .system("쇼핑 정책에서 확인한 내용만 한국어로 안내하세요.")
        .user(question)
        .advisors(spec -> spec.advisors(ragAdvisor)
                .param(ORIGINAL_CUSTOMER_QUESTION, question))
        .call()
        .chatResponse();
```

**2.<br>
재작성한 질문을 받은 확장기가 고객 질문도 검색 목록에 넣습니다.**

생성자는 `MultiQueryExpander`를 만든 뒤 `withExpansionOutput(queryExpander)`가 반환한 람다를 Advisor에 등록합니다.<br>
아래는 생성자에서 재작성·확장·검색을 연결하는 부분만 발췌한 코드입니다.

```java
var queryExpander = MultiQueryExpander.builder()
        .chatClientBuilder(searchQuestionClientBuilder)
        .numberOfQueries(2)
        .includeOriginal(true)
        .build();

ragAdvisor = RetrievalAugmentationAdvisor.builder()
        .queryTransformers(withRewriteOutput(queryRewriter))
        .queryExpander(withExpansionOutput(queryExpander))
        .documentRetriever(withSearchOutput(policyRetriever))
        // 문서 병합·선별·재정렬과 모델 입력 구성은 생략
        .build();
```

고객 질문이 들어오면 Advisor는 1단계에서 보관한 정보를 `Query.context()`에 담고, 질문을 재작성한 뒤 그 결과를 람다의 `rewrittenQuestion`으로 넘깁니다.<br>
재작성할 때 `Query`의 문장만 바뀌므로, 람다에서 같은 키로 고객 질문을 꺼낼 수 있습니다.<br>
다음은 `withExpansionOutput()` 전체 코드입니다.

```java
private static QueryExpander withExpansionOutput(QueryExpander queryExpander) {
    return rewrittenQuestion -> {
        String customerQuestionText = (String) rewrittenQuestion.context().get(ORIGINAL_CUSTOMER_QUESTION);
        Query customerQuestion = rewrittenQuestion.mutate().text(customerQuestionText).build();

        // 재작성이나 확장 결과에 똑같은 문장이 있으면 한 번만 검색한다.
        var searchQuestions = new LinkedHashSet<Query>();
        searchQuestions.add(customerQuestion);
        searchQuestions.addAll(queryExpander.expand(rewrittenQuestion));
        searchQuestions.forEach(question -> System.out.println("[2. 검색 표현] " + singleLine(question.text())));
        return List.copyOf(searchQuestions);
    };
}
```

1. `context().get(...)`으로 고객이 입력한 문장을 읽습니다.<br>
   `mutate().text(...).build()`로 그 문장을 담은 새 `Query`를 만들어 먼저 추가합니다.
2. `queryExpander.expand(rewrittenQuestion)`이 **재작성한 문장**과 **확장 표현 두 개**를 반환합니다.<br>
   재작성한 문장도 반환하는 설정이 `.includeOriginal(true)`입니다.<br>
   이 세 문장을 고객 질문 뒤에 붙입니다.
3. 중복을 제거한 검색 문장을 콘솔에 한 줄씩 출력하고 `List.copyOf(searchQuestions)`로 Advisor에 반환합니다.<br>
   Advisor는 이 목록의 문장마다 등록된 검색기를 호출합니다.

**🔼 ============================= 고객 질문 원문 검색 설명 끝**

</details>

### 실습용 정책 세 문서

| 후보 정책 | 담고 있는 정보 |
|---|---|
| [`return-index`](../../../labs/10-08-modular-rag/src/main/resources/policies/trace/return-index.md) | 반품 기간과 신청 메뉴를 어디에서 읽을 수 있는지 알려 주는 목차 |
| [`return-guide`](../../../labs/10-08-modular-rag/src/main/resources/policies/trace/return-guide.md) | 14일이라는 반품 기한과 온라인 주문 내역에서 신청할 수 있다는 안내 |
| [`return-sealed`](../../../labs/10-08-modular-rag/src/main/resources/policies/trace/return-sealed.md) | 반품 기한과 정확한 메뉴 이름인 ‘반품 접수’가 모두 있는 정책 |

출력 실습은 유사도 점수로 후보를 미리 걸러 내지 않고 검색 문장마다 최대 세 건을 가져옵니다.<br>
세 문서는 모두 미개봉 반품을 다루므로 벡터 검색에 함께 나타날 수 있습니다.<br>
Jev의 선별 단계에서는 질문에 답할 정보가 있는지를 보고, 재정렬 단계에서는 남은 문서 가운데 질문에 더 구체적으로 답하는 정책을 먼저 놓습니다.

### 🔽 함수형 인터페이스로 벡터 검색 결과 출력하기

<details>
<summary><strong>👉 클릭하여 검색 결과를 출력하는 람다 코드 펼치기</strong></summary>

Spring AI의 `DocumentRetriever`는 검색 문장 하나를 받아 문서 목록을 돌려주는 `retrieve(Query)`를 구현하면 됩니다.<br>
이처럼 구현할 동작이 하나인 인터페이스는 **함수형 인터페이스**라고 부릅니다.<br>
샘플의 `question -> { ... }` 람다가 바로 그 `retrieve()`의 동작입니다.

생성자는 실제 벡터 검색기인 `policyRetriever`를 `withSearchOutput()`에 넘깁니다.<br>
그리고 이 메서드가 반환한 람다를 Advisor에 등록합니다.

```java
.documentRetriever(withSearchOutput(policyRetriever))
```

Advisor가 검색 문장 하나를 넘길 때마다 다음 코드가 실행됩니다.

```java
private static DocumentRetriever withSearchOutput(DocumentRetriever policyRetriever) {
    return question -> {
        List<Document> foundPolicies = policyRetriever.retrieve(question);
        System.out.printf("[3. 벡터 검색] %s → %s%n", singleLine(question.text()), policyIds(foundPolicies));
        return foundPolicies;
    };
}
```

1. `policyRetriever.retrieve(question)`이 실제 벡터 검색을 하고 문서 목록을 반환합니다.
2. `printf()`가 검색 문장과 찾은 정책 ID를 한 줄에 보여 줍니다.<br>
   `singleLine()`은 콘솔에 표시할 때만 줄바꿈을 공백으로 바꿉니다.
3. `return foundPolicies`가 검색한 문서 목록을 Advisor에 돌려줍니다.<br>
   Advisor는 목록을 합친 뒤 선별 단계로 넘깁니다.

예를 들어 로컬 테스트의 검색 결과 한 줄은 다음과 같습니다.

```text
[3. 벡터 검색] 일반 주문 미개봉 상품의 반품 신청 기간과 주문 내역 메뉴 → [return-sealed, return-index, return-guide]
```

**🔼 ============================= 벡터 검색 결과 출력 설명 끝**

</details>

### 로컬 테스트로 단계별 출력 확인하기

[로컬 테스트(Lesson08ModularRagTraceLocalModelTest)](../../../labs/10-08-modular-rag/src/test/java/com/example/ailearning/l10modular/lesson08_trace/Lesson08ModularRagTraceLocalModelTest.java)는 채팅·임베딩 응답과 문서 판정값을 고정합니다.<br>
벡터 검색, 중복 제거, 선별, 재정렬은 실제 Spring AI 코드가 처리합니다.<br>
저장소 루트에서 아래 명령을 실행하면 API 키 없이 결과를 볼 수 있습니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-08-modular-rag:test --tests '*Lesson08ModularRagTraceLocalModelTest'
```

| 콘솔 표시 | 확인할 내용 |
|---|---|
| `[1. 재작성]`, `[2. 검색 표현]` | 재작성한 문장과 검색에 사용할 네 문장. 검색 목록에 고객 질문 원문도 표시됩니다. |
| `[3. 벡터 검색]`, `[4. 결과 병합]` | 문장마다 찾은 정책 ID와 중복을 제거한 후보 목록. 검색은 병렬로 실행되므로 결과가 표시되는 순서는 달라질 수 있습니다. |
| `[5. 선별]` | 답에 필요한 기한이나 메뉴 이름이 없는 `return-index`가 빠집니다. |
| `[6. 재정렬]` | 점수를 `return-sealed=0.98`, `return-guide=0.75` 순으로 표시합니다. 두 점수를 보여 준 뒤 가장 높은 한 건을 선택합니다. |
| `[7. 전달할 정책 원문]`, `[8. 최종 답변]` | 선택된 `return-sealed`의 원문과 “수령 후 14일 이내에 ‘반품 접수’ 메뉴에서 신청”이라는 답변 |

### 실제 OpenAI와 Jev로 같은 질문 확인하기

[Live 테스트(Lesson08ModularRagTraceOpenAiJevLiveTest)](../../../labs/10-08-modular-rag/src/test/java/com/example/ailearning/l10modular/lesson08_trace/Lesson08ModularRagTraceOpenAiJevLiveTest.java)는 위와 같은 미개봉 반품 질문과 정책을 사용합니다.<br>
[실습 README](../../../labs/10-08-modular-rag/README.md#직접-실행)에 나온 루트 `.env` 설정이 필요하며, 실행하면 OpenAI와 Jev API 사용량이 발생합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-08-modular-rag:test --tests '*Lesson08ModularRagTraceOpenAiJevLiveTest'
```

콘솔에서는 실제 임베딩으로 찾은 문서, Jev가 선별한 문서와 재정렬 점수, 선택한 정책 원문을 순서대로 확인합니다.<br>
테스트는 고객 질문 원문, 재작성한 질문, 확장한 표현 두 개가 각각 실제 벡터 검색에 쓰이는지 확인합니다.<br>
이어서 세 문서가 검색되고 목차가 제외된 뒤 두 문서가 점수순으로 표시되는지 확인합니다.<br>
마지막으로 `return-sealed` 한 건이 선택되고 답변에 ‘14일’과 ‘반품 접수’ 메뉴가 들어가는지 확인합니다.

> [!TIP]
> **[💡 참고] SimpleLoggerAdvisor가 보여 주는 범위**
>
> `SimpleLoggerAdvisor`는 자신이 연결된 `ChatClient`의 요청과 응답을 로그에 남깁니다.<br>
> 예를 들어 기본 `order`가 `0`인 RAG Advisor 뒤에 로거를 `order(1)`로 배치하면 정책 본문이 붙은 최종 모델 요청과 응답을 볼 수 있습니다.<br>
> 도구 호출 반복 안의 로거는 각 모델 요청과 응답을 보여 줍니다.<br>
> 문서 검색·병합·선별·재정렬은 RAG Advisor의 `before()` 안에서 실행되므로, 위 실습처럼 각 단계의 반환값을 출력하면 중간 목록도 확인할 수 있습니다. [요청·응답 로깅 Advisor 소스(SimpleLoggerAdvisor)](https://github.com/spring-projects/spring-ai/blob/v2.1.0/spring-ai-client-chat/src/main/java/org/springframework/ai/chat/client/advisor/SimpleLoggerAdvisor.java) · [RAG Advisor 소스(RetrievalAugmentationAdvisor)](https://github.com/spring-projects/spring-ai/blob/v2.1.0/spring-ai-rag/src/main/java/org/springframework/ai/rag/advisor/RetrievalAugmentationAdvisor.java)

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

응답의 `answer`가 수령 후 14일이라고 안내하는지, `policyContext`가 어떤 정책을 가리키는지 확인합니다.<br>
실제 모델에 따라 문서 선택과 답변 표현은 달라질 수 있습니다.

## 참고 자료

> [!TIP]
> **[💡 참고] Spring 블로그의 허리케인 밀턴 사례**
>
> 블로그에서는 “허리케인 밀턴이 플로리다에 상륙했나요? 상륙했다면 어디였나요?”라는 질문으로 위키백과 PDF를 검색합니다.<br>
> 검색 후보에는 밀턴을 언급하는 기사 제목과 링크도 들어옵니다.<br>
> Jev는 이 중 상륙 위치를 확인할 수 없는 후보를 제외하고, 남은 문서 조각을 답변 근거로 쓸 수 있는 순서대로 정렬합니다.<br>
> 이 교재의 반품 자료 목차도 검색 후보에 들어올 수 있습니다.<br>
> 고객에게 안내할 **수령 후 14일**의 근거는 실제 반품 정책 본문에서 찾습니다.
>
> [Spring Blog 원문](https://spring.io/blog/2026/10/02/spring-ai-modular-rag-typesafe-jev/)

[이전: VectorStore 정책 갱신](07-policy-reload.md) · [10단원 목차](../10-rag.md) · [다음 선택 실습: Qdrant에서 정책 유형으로 검색 범위 좁히기](09-keyword-metadata.md)
