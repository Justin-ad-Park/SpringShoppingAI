# 10-9 보충. 조건을 맞춰 Qdrant 검색 시간 비교하기

**학습 목표** Spring AI의 전체 벡터 검색과 키워드 필터 검색을 같은 조건에서 비교하고, 측정에 포함되는 실행 범위를 설명할 수 있습니다.

## 같은 질문이라도 검색 시간이 달라지는 이유

고객이 “상품이 불량이면 돌려보내는 비용은 누가 부담하나요?”라고 물었다고 합시다.<br>
전체 벡터 검색은 저장된 정책 전체에서 질문과 가까운 문서를 찾습니다.<br>
키워드 필터를 추가하면 `keywords`에 `반품`이 들어 있는 정책만 검색 대상이 됩니다.<br>
두 방식의 시간을 비교하려면 **같은 문서 집합에서 같은 질문 벡터와 같은 `topK`를 사용**하고, 필터 조건만 바꿉니다.

| 비교 항목 | 전체 벡터 검색 | 키워드 필터 포함 검색 |
|---|---|---|
| 검색 대상 | 저장된 문서 전체 | `keywords`에 `반품`이 있는 문서 |
| 질문 벡터 | 측정 전에 준비한 같은 벡터 | 왼쪽과 같음 |
| `topK` | 최대 4건 반환 | 왼쪽과 같음 |
| 실행 횟수 | 준비 실행 10회, 시간 측정 100회 | 왼쪽과 같음 |

두 방식은 같은 `keywords` 필드 색인이 있는 Qdrant 컬렉션을 사용합니다.<br>
컬렉션은 관련 문서를 함께 저장하는 단위입니다.<br>
이 실습은 필터를 사용했을 때의 검색 시간과 검색 결과를 비교하며, 검색 정확도는 질문에 필요한 정책을 찾았는지 별도로 확인합니다.

## 정책 8건으로 먼저 비교하고 더미 문서를 추가하기

[성능 실험(Lesson09KeywordSearchPerformanceOpenAiLiveTest)](../../../../labs/10-09-keyword-metadata-extra/src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09KeywordSearchPerformanceOpenAiLiveTest.java)은 질문, 문서 수, 반환 상한, 반복 횟수를 `benchmark.compare(...)`에 넘깁니다.<br>
[비교 진행 코드(QdrantSearchBenchmark)](../../../../labs/10-09-keyword-metadata-extra/src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/support/QdrantSearchBenchmark.java)의 `compare(...)` 전체를 보면, 두 방식의 검색을 어느 시점에 실행하는지 알 수 있습니다.

```java
public Comparison compare(String question, int dummyCount, int topK, int preparationCount, int sampleCount) throws Exception {
    var settings = new Settings(dummyCount, topK, preparationCount, sampleCount);
    // 실제 질문 벡터를 한 번 준비한 뒤, 기존 검색 메서드는 같은 벡터로 반복 실행한다.
    // ① 질문 벡터를 한 번 준비하고 비교가 끝날 때까지 재사용한다.
    try (var preparedEmbedding = questionEmbeddingCache.prepare(question)) {
        // ② 기본 정책으로 두 검색 방식을 비교한다.
        Report before = compareSearches(question, settings);
        // ③ 더미 문서를 적재한 뒤 같은 검색을 다시 비교한다.
        List<String> dummyExamples = addDummyPolicies(dummyCount);
        Report after = compareSearches(question, settings);
        long indexedVectorCount = qdrantClient.getCollectionInfoAsync(collectionName).get().getIndexedVectorsCount();
        return new Comparison(question, settings, preparedEmbedding.dimensions(), preparedEmbedding.reuseCount(),
                indexedVectorCount, dummyExamples, before, after);
    }
}
```

**① 질문 벡터 준비**<br>
`prepare(question)`이 OpenAI 임베딩 모델로 질문 벡터를 한 번 만듭니다.<br>
`try` 블록 안의 준비 실행과 측정에서는 이 벡터를 재사용합니다.

**② 기본 정책 8건에서 비교**<br>
보충 앱의 시작 작업이 적재한 정책으로 `compareSearches(...)`를 호출합니다.<br>
이 메서드는 같은 문서 집합에서 전체 검색과 필터 검색을 차례로 측정합니다.

**③ 문서를 추가한 뒤 같은 비교 반복**<br>
현재 코드의 `DUMMY_COUNT`는 50이므로, 같은 컬렉션에 더미 문서를 추가한 뒤 총 58건에서 `compareSearches(...)`를 다시 호출합니다.<br>
[더미 문서 생성 코드(DummyPolicyDocuments)](../../../../labs/10-09-keyword-metadata-extra/src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/support/DummyPolicyDocuments.java)는 전시관 좌석, 화분 관리, 안내 방송 등의 문구를 만들어 `keywords`에 `[배경, 참고]`를 붙입니다.<br>
전체 문서 수는 `8 → 58`로 바뀝니다.<br>
실험에서는 기본 정책 중 `반품` 키워드가 붙은 4건이 문서를 추가한 뒤에도 검색 대상으로 남는지 확인합니다.<br>
더미 문서를 임베딩하고 Qdrant에 추가하는 작업은 두 측정 사이에 실행됩니다.

## 두 검색 메서드에 같은 질문과 `topK` 전달하기

`compareSearches(...)`에서 검색을 호출하는 부분입니다.<br>
`performance.measure(...)`에 넘기는 `() -> ...`는 반복할 검색 한 번을 나타내는 람다식입니다.<br>
측정 코드가 이 람다식을 실행할 때 실제 검색 메서드가 호출됩니다.

```java
var vectorSearch = performance.measure(settings.preparationCount(), settings.sampleCount(),
        () -> searchService.searchByVector(question, settings.topK()));
var withFilterSearch = performance.measure(settings.preparationCount(), settings.sampleCount(),
        () -> searchService.searchWithKeywordFilter("반품", question, settings.topK()));
```

[정책 검색 서비스(Lesson09PolicySearchService)](../../../../labs/10-09-keyword-metadata-extra/src/main/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09PolicySearchService.java)에서 전체 검색의 `searchByVector(...)`는 질문과 `topK`를 `SearchRequest`에 넣습니다.<br>
필터를 쓰는 `searchWithKeywordFilter(...)`는 아래처럼 `FilterExpressionBuilder`로 만든 조건도 같은 요청에 넣습니다.<br>
이 코드는 입력 검증 뒤의 검색 요청 부분입니다.

```java
var keywordFilter = new FilterExpressionBuilder()
        .eq("keywords", keyword.strip())
        .build();
return policyVectorStore.similaritySearch(SearchRequest.builder()
        .query(question)
        .filterExpression(keywordFilter)
        .similarityThreshold(SearchRequest.SIMILARITY_THRESHOLD_ACCEPT_ALL)
        .topK(topK)
        .build());
```

`.eq("keywords", keyword.strip())`의 `keyword`에는 위 호출에서 넘긴 `반품`이 들어갑니다.<br>
Spring AI의 `QdrantVectorStore`는 질문을 벡터로 바꾸고, 필터가 있으면 Qdrant가 이해하는 조건으로 변환해 같은 검색 요청에 넣습니다.<br>
두 방식 모두 **검색 메서드 한 번당 Qdrant에 검색 요청 한 건**을 보냅니다.

## 질문을 임베딩하는 시간은 어떻게 뺄까?

검색 서비스는 매번 Spring AI의 `similaritySearch(...)`를 호출합니다.<br>
Spring AI는 그 안에서 `EmbeddingModel.embed(String)`으로 질문 벡터를 요청합니다.<br>
[질문 벡터 재사용 코드(QuestionEmbeddingCache)](../../../../labs/10-09-keyword-metadata-extra/src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/support/measurement/QuestionEmbeddingCache.java)가 이 호출에 미리 만든 벡터를 반환하면, 검색 도중에는 임베딩 API 통신을 기다리지 않아도 됩니다.<br>
아래는 벡터를 준비하는 메서드와 검색 중에 벡터를 돌려주는 메서드입니다.

```java
public PreparedEmbedding prepare(String question) {
    if (currentEmbedding.get() != null) {
        throw new IllegalStateException("이미 다른 질문의 임베딩을 재사용하고 있습니다.");
    }
    // ④ 실제 모델을 한 번 호출해 질문과 벡터를 보관한다.
    var prepared = new PreparedEmbedding(question, embeddingModel.embed(question));
    currentEmbedding.set(prepared);
    return prepared;
}

@Around("execution(* org.springframework.ai.embedding.EmbeddingModel+.embed(java.lang.String)) && args(question)")
public Object reuseQuestionEmbedding(ProceedingJoinPoint method, String question) throws Throwable {
    PreparedEmbedding prepared = currentEmbedding.get();
    if (prepared == null) {
        return method.proceed();
    }
    if (!prepared.question.equals(question)) {
        throw new IllegalArgumentException("성능 비교에는 미리 준비한 질문만 사용해야 합니다.");
    }
    // ⑤ 검색 중에는 준비한 벡터를 반환한다.
    prepared.reuseCount++;
    return prepared.vector;
}
```

**④ 최초 임베딩**<br>
`prepare(...)`에서 실행하는 `embeddingModel.embed(question)`은 실제 모델 호출입니다.<br>
호출이 끝나면 질문과 벡터를 `PreparedEmbedding`에 보관합니다.

**⑤ 반복 검색 중 벡터 재사용**<br>
검색 중에는 Spring AOP가 같은 질문의 `embed(String)` 호출에 `prepared.vector`를 돌려줍니다.<br>
`reuseCount`는 미리 만든 벡터를 돌려준 횟수입니다.<br>
문서 적재는 문서 목록을 받는 임베딩 경로를 쓰므로 실제 임베딩 모델로 전달됩니다.<br>
비교를 마치고 `try` 블록을 벗어나면 `close()`가 준비한 질문 벡터를 지웁니다.

## 검색 시간은 어디부터 어디까지 잴까?

이 실습의 Spring AOP는 검색 서비스의 메서드가 실행되기 전후에 시간 측정 코드를 실행합니다.<br>
[성능 테스트 설정(SearchPerformanceTestConfiguration)](../../../../labs/10-09-keyword-metadata-extra/src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/support/SearchPerformanceTestConfiguration.java)은 테스트에서만 검색 시간 측정과 질문 벡터 재사용을 적용합니다.<br>
[검색 시간 측정 코드(SearchPerformanceAspect)](../../../../labs/10-09-keyword-metadata-extra/src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/support/measurement/SearchPerformanceAspect.java)의 `measure(...)`는 먼저 검색을 10회 실행해 연결 준비 등의 영향을 줄이고, 이후 100회의 실행에서만 시간을 모읍니다. [Spring AOP 공식 설명](https://docs.spring.io/spring/reference/core/aop/ataspectj.html)

`recordElapsedTime(...)`은 이름이 `search`로 시작하는 `Lesson09PolicySearchService`의 두 공개 메서드에서 실행 직전과 결과 반환 직후의 시각을 비교합니다.

```java
@Around("execution(public * com.example.ailearning.l10keywords.lesson09_keywords.Lesson09PolicySearchService.search*(..))")
public Object recordElapsedTime(ProceedingJoinPoint method) throws Throwable {
    List<Long> samples = currentSamples.get();
    // ⑥ 준비 실행은 시간을 기록하지 않는다.
    if (samples == null) {
        return method.proceed();
    }
    // ⑦ 실제 검색 호출 전후의 시간 차이를 저장한다.
    long startedAt = System.nanoTime();
    Object result = method.proceed();
    samples.add(System.nanoTime() - startedAt);
    return result;
}
```

**⑥ 준비 실행**<br>
`samples == null`이면 시간을 기록할 목록이 없으므로 `method.proceed()`로 원래 검색 메서드만 실행합니다.<br>
준비 실행 10회가 여기에 해당합니다.

**⑦ 검색 시간 측정**<br>
검색 호출 직전에 `System.nanoTime()` 값을 기억하고, 호출이 반환되면 두 시각의 차이를 `samples`에 추가합니다.

이 시간에는 **Spring AI의 요청 준비와 결과 변환, 준비된 벡터 조회, Qdrant 요청 왕복과 서버 처리**가 모두 포함됩니다.<br>
질문 벡터를 처음 만드는 시간과 정책 문서를 임베딩해 적재하는 시간은 측정 구간 밖에 있습니다.<br>
`measure(...)`는 마지막 실행의 검색 결과와 시간 통계를 함께 반환합니다.

## 테스트. 반복 검색에서 질문 벡터를 재사용하는지 확인하기

[보충 모듈의 준비 안내](../../../../labs/10-09-keyword-metadata-extra/README.md#준비)에 따라 Qdrant를 시작합니다.<br>
[로컬 테스트(Lesson09KeywordMetadataLocalModelTest)](../../../../labs/10-09-keyword-metadata-extra/src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09KeywordMetadataLocalModelTest.java)의 `반복_측정에서도_실제_임베딩_HTTP_요청은_질문_준비_한_번만_발생한다()`는 고정 응답 서버와 실제 Qdrant를 사용합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-09-keyword-metadata-extra:test \
  --tests '*Lesson09KeywordMetadataLocalModelTest.반복_측정에서도_실제_임베딩_HTTP_요청은_질문_준비_한_번만_발생한다'
```

더미 0건, 준비 실행 1회, 시간 측정 3회 조건으로 비교합니다.<br>
비교 2번 × 검색 방식 2개 × (준비 1회 + 측정 3회)로 벡터를 총 16회 재사용합니다.<br>
이미 기본 정책을 적재한 뒤부터 임베딩 HTTP 요청 수를 세어 **질문 준비용 요청 한 건만 추가됐는지** 확인합니다.

## 선택 실험. 실제 OpenAI와 Qdrant로 검색 시간 비교하기

[보충 모듈의 준비 안내](../../../../labs/10-09-keyword-metadata-extra/README.md#준비)에 따라 Qdrant를 시작하고, [Live 설정](../../../../labs/10-09-keyword-metadata-extra/README.md#테스트-실제-openai와-실제-qdrant)에 필요한 환경 값을 준비합니다.

> [!WARNING]
> **[⚠️ 주의] 실습 전용 컬렉션 초기화와 API 비용**
>
> 실행을 시작하면 `learning10_keyword_search_performance` 컬렉션을 삭제하고 다시 만듭니다.<br>
> 기본 정책 8건의 키워드 추출에는 채팅 모델을, 기본 정책과 더미 문서 50건 및 질문의 벡터 생성에는 실제 임베딩 모델을 사용합니다.<br>
> 더미 문서를 늘리면 적재 시간과 임베딩 API 사용량이 늘어납니다.

성능 실험의 `@Test`는 주석 처리되어 있습니다.<br>
[성능 실험(Lesson09KeywordSearchPerformanceOpenAiLiveTest)](../../../../labs/10-09-keyword-metadata-extra/src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09KeywordSearchPerformanceOpenAiLiveTest.java)의 `@Test` 주석을 해제한 뒤 저장소 루트에서 실행합니다.<br>
실행 전에 `DUMMY_COUNT`가 50인지 확인하면 콘솔에서 볼 문서 수를 먼저 알 수 있습니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-09-keyword-metadata-extra:test --tests '*Lesson09KeywordSearchPerformanceOpenAiLiveTest' --rerun
```

| 콘솔에서 볼 값 | 어떻게 읽을까? |
|---|---|
| `전체 8개 / 반품 후보 4개`, `전체 58개 / 반품 후보 4개` | 현재 설정에서 기대하는 문서 수입니다. 반품 후보 수는 적재한 문서 중 `keywords`에 `반품`이 있는 문서를 세어 표시합니다. |
| `재사용: 440회` | 문서 추가 전후 2번 × 검색 방식 2개 × (준비 10회 + 측정 100회)입니다. 준비 실행도 같은 질문 벡터를 씁니다. |
| `중앙값(ms)`과 `p95(ms)` | 중앙값은 순서대로 정렬한 측정값의 가운데에 해당합니다. p95는 측정값의 약 95%가 그 이하에 들어오는 시간입니다. |
| `검색 1위` | 각 방식에서 가장 먼저 나온 정책의 ID입니다. 시간과 함께 실제로 어떤 정책을 찾았는지 확인합니다. |

[출력 코드(PolicySearchPrinter)](../../../../labs/10-09-keyword-metadata-extra/src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/support/PolicySearchPrinter.java)는 기존 키워드 비교 실습과 같은 이름으로 **① 전체 벡터 검색**과 **③ 키워드 필터 포함 검색**을 표시합니다.<br>
성능 실험의 검증문은 문서 수, 질문 벡터 재사용 횟수, 후보 수와 검색 결과를 확인합니다.<br>
중앙값과 p95는 관찰값으로 출력하며, 테스트의 통과 기준에는 사용하지 않습니다.

## 참고. 더미 문서 1,000건으로 실행한 과거 기록

2026-12-08, 보충 모듈 분리 전에 더미 문서 1,000건을 추가해 측정한 결과입니다.<br>
아래 표의 1,008건은 당시 설정의 문서 수입니다.<br>
질문 임베딩 통신을 제외하고 각 방식은 준비 실행 10회·측정 100회로 측정했습니다.<br>
단위는 중앙값 / p95(ms)입니다.

| 방식 | 기본 정책 8개 | 더미 추가 후 1,008개 |
|---|---|---|
| ① 전체 벡터 검색 | 1.492 / 2.680 | 0.996 / 2.269 |
| ③ 키워드 필터 포함 검색 | 0.854 / 1.612 | 0.659 / 1.655 |

당시에는 필터를 포함한 검색 시간이 더 짧았습니다.<br>
두 방식에 동일한 `keywords` 색인이 있었으므로, 표의 차이는 그 데이터와 실행 환경에서 필터를 적용하는 경우에 관찰한 값입니다.<br>
당시 `keywords` 색인에는 1,008개 문서가 포함되어 있었고 `indexed_vectors_count`는 0이었습니다.<br>
Qdrant는 데이터 크기와 필터 조건에 따라 직접 벡터 비교 등의 검색 방법을 선택할 수 있습니다. [Qdrant의 벡터 색인·검색 방식 설명](https://qdrant.tech/documentation/manage-data/indexing/#vector-index)

[문서에서 키워드 추출하기](keyword-enrichment.md) · [10-9 기본 교재로 돌아가기](../09-keyword-metadata.md)
