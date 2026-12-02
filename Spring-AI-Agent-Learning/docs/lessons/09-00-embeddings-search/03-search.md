# 09-3. 검색 결과와 필터 실험

**학습 목표** 문자열 검색과 벡터 검색의 차이를 구분하고, Spring AI의 검색 조건 중 결과 개수·유사도 기준·메타데이터 필터가 각각 어떤 결과를 제한하는지 설명합니다.

상위 단원 · [09. 임베딩과 검색: 텍스트를 숫자로 비교하기](../09-00-embeddings-search.md)

**실행 코드·설정·테스트:** [labs/09-00-embeddings-search](../../../labs/09-00-embeddings-search/README.md).<br>
저장소 루트에서 해당 README의 명령으로 실행합니다.

**코드 읽기 안내:** 가짜 벡터 테스트는 검색 코드의 연결을 검사합니다.<br>
실제 의미 검색의 품질은 실제 임베딩 모델로 따로 관찰합니다.

## 기본 검색에서 비교·필터로 확장하기

이 수업은 프로필을 지정하지 않은 기본 실행입니다.<br>
[Lesson03SearchService](../../../labs/09-00-embeddings-search/src/main/java/com/example/ailearning/l09search/lesson03_search/Lesson03SearchService.java)의 `compareSearchResults()`가 문자열 검색과 벡터 검색을 묶고, `searchByVector()`가 하한·카테고리 필터를 추가합니다.<br>
09-2의 query·topK 검색과 차이를 비교하세요.

## 추가할 검색 조건의 뜻

09-2에서 문서 본문과 함께 저장한 분류 값도 보았습니다.<br>
이처럼 문서에 붙인 분류·출처 등의 부가 정보를 **메타데이터**라고 합니다.<br>
이 실습의 `category`는 배송 정책에 `shipping`, 반품 정책에 `returns`라는 값을 담습니다.

| 조건 | 의미 | 예 |
|---|---|---|
| 유사도 하한(`threshold`) | 질문과 문서의 유사도 점수가 지정한 기준 이상인 문서만 남김 | `threshold=0.9`는 0.2보다 엄격한 기준. 정답률 90%를 뜻하지 않음 |
| 메타데이터 필터 | 문서에 붙인 속성으로 검색 대상을 제한 | `category=returns`는 반품 정책만 대상 |

### 왜 반품 문서만 찾을 때는 별도 조건이 필요할까?

반품 상담 화면에서 검색 대상을 반품 정책으로만 제한해야 한다고 가정해 봅시다.<br>
질문에 배송비도 언급되면 배송 정책이 의미상 가까운 문서로 검색될 수 있습니다.<br>
유사도 점수는 질문과 내용이 가까운지를 나타내므로, 점수만으로 반품 정책인지 구분하는 조건을 대신할 수는 없습니다.

이때 문서의 `category`가 `returns`인 것만 검색하도록 지정하는 것이 **메타데이터 필터**입니다.<br>
배송 문서는 유사도가 높아도 이 분류 조건에 맞지 않으므로 검색 결과에서 제외됩니다.<br>
유사도 하한은 내용이 얼마나 가까워야 하는지를, 필터는 어떤 분류의 문서를 검색할지를 정합니다.

`topK`는 이 조건을 만족한 결과에서 반환할 최대 개수이므로 항상 그 수만큼 나오지는 않습니다.<br>
이 샘플 API의 threshold 허용 범위는 0~1입니다.

## 09-2의 검색 코드에 조건 추가하기

다음은 `Lesson03SearchService.searchByVector()`의 실제 메서드입니다.<br>
09-2의 `query`·`topK` 설정에 유사도 하한과 카테고리 필터를 추가합니다.

```java
private List<SearchHit> searchByVector(String query, int topK, double threshold, String category) {
    var vectorSearchRequest = SearchRequest.builder()
            .query(query)
            .topK(topK)
            .similarityThreshold(threshold);
    // 허용 목록으로 검사한 메타데이터 값만 필터에 사용한다.
    if (category != null) vectorSearchRequest.filterExpression("category == '" + category + "'");
    return policyVectorStore
            .similaritySearch(vectorSearchRequest.build())
            .stream()
            .map(this::toSearchHit)
            .toList();
}
```

`.similarityThreshold(threshold)`는 검색 결과에 포함할 유사도 점수의 하한을 지정합니다.<br>
예를 들어 `threshold=0.8`이면 점수가 0.8 이상인 문서만 검색 결과에 포함합니다.

`category=returns`이면 `.filterExpression(...)`에 `category == 'returns'`를 넣어 반품 정책만 검색합니다.<br>
`category`를 지정하지 않으면 이 필터를 추가하지 않습니다.<br>
호출하는 `compareSearchResults()`에서 `shipping`·`returns` 중 허용된 값인지 먼저 검사합니다.

`toSearchHit()`는 검색된 Document의 ID·원문·카테고리·점수를 응답용 `SearchHit`으로 옮깁니다.<br>
문자열 검색 결과와 이 벡터 검색 결과를 묶어 반환하므로, 아래 실험에서 두 목록을 비교할 수 있습니다.

## 실습. 검색 결과와 검색 조건 확인하기

### 테스트. API 키 없이 벡터 검색과 필터 확인하기

[Lesson03SearchLocalModelTest](../../../labs/09-00-embeddings-search/src/test/java/com/example/ailearning/l09search/lesson03_search/Lesson03SearchLocalModelTest.java)는 실제 Spring AI 어댑터와 벡터 저장소를 사용합니다.<br>
테스트 서버는 배송 관련 단어와 반품 관련 단어에 각각 다른 축의 3차원 벡터를 반환합니다.<br>
API 키 없이 저장소 루트에서 실행합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:09-00-embeddings-search:test --tests com.example.ailearning.l09search.lesson03_search.Lesson03SearchLocalModelTest
```

`표현이_달라도_벡터_검색으로_관련_문서를_찾을_수_있다`의 검증문에서는 “운송 요금”으로 검색한 두 목록을 비교합니다.<br>
문자열 검색 결과인 `keywordHits`는 비어 있고, 벡터 검색 결과인 `vectorHits`의 첫 문서는 배송 정책 `shipping`입니다.

`검색에_카테고리와_개수와_유사도_조건을_적용한다`의 콘솔에서 반품 문서 범위의 결과가 1개이고 배송 문서 범위의 결과는 비어 있는지 확인합니다.<br>
같은 테스트 클래스에서 임베딩 API의 정상 벡터 반환도 확인합니다.<br>
잘못된 `topK`·`threshold`·`category`는 테스트가 미리 준비한 값을 하나씩 보내 각각 HTTP 400인지 검사합니다.<br>
이 테스트는 검색 조건이 적용되는지 확인합니다. 실제 모델에서 찾은 문서의 관련성은 아래 직접 실행에서 살펴봅니다.

### 직접 실행. 배송 정책을 임베딩하고 검색하기 (선택)

저장소 루트 `.env`에 `OPENAI_API_KEY`와 `OPENAI_EMBEDDING_MODEL`을 준비합니다.<br>
이 실습에서 호출하는 모델은 임베딩 모델입니다.<br>
키를 셸 환경 변수로 따로 입력할 필요는 없습니다.<br>
작성 방법은 [실행 설정 안내](../../run-guide.md)를 참고하세요.<br>
명령은 저장소 루트에서 실행합니다.

> [!WARNING]
> **[⚠️ 주의] 검색하기 전에도 실제 임베딩 API를 호출합니다**
>
> `bootRun`으로 앱을 시작하거나 재시작하면 검색 요청을 보내기 전에도 문서 적재에 API 사용량이 발생합니다.<br>
> 실제 검색 요청마다 질문 임베딩 호출이 추가됩니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:09-00-embeddings-search:bootRun
```

서버를 켜 둔 상태에서 다른 터미널에 입력합니다.

```bash
curl -sS http://127.0.0.1:8099/api/embedding \
  -H 'Content-Type: text/plain; charset=UTF-8' --data-raw '배송비'
curl --get http://127.0.0.1:8099/api/search \
  --data-urlencode 'query=운송 요금' --data-urlencode 'topK=2' --data-urlencode 'threshold=0.5'
```

실제 결과 점수·배열 길이는 선택한 모델에 따라 다릅니다.

### 실험. 검색 조건을 하나씩 바꿔 보기

위 검색 결과를 기준으로 삼고, 같은 `/api/search` 요청에서 아래 항목 중 한 가지만 바꿔 결과를 비교합니다.

| 바꿀 값 | 관찰할 점 |
|---|---|
| query=배송비 / 운송 요금 | 문자열 결과와 벡터 결과의 차이. 모델이 항상 동의어를 찾는다는 보장은 없음 |
| topK=1 / 3 | 최대 반환 수 차이. threshold로 걸러지면 그보다 적거나 0개 |
| threshold=0.2 / 0.9 | 엄격해질수록 후보가 줄어드는지 확인 |
| category=returns | 배송 문서는 의미가 가까워도 필터에서 제외 |
| query=문서와 무관한 질문 | threshold가 낮으면 무관한 문서도 반환될 수 있음 |

카테고리가 잘못되거나 topK/threshold가 범위를 벗어나면 400입니다.<br>
threshold 숫자는 실제 질문 세트로 조정해야 하며, 이 예제의 0.5는 서비스 품질을 보장하는 값이 아닙니다.

## 실제 검색 결과를 해석하기

[Lesson03SearchOpenAiLiveTest](../../../labs/09-00-embeddings-search/src/test/java/com/example/ailearning/l09search/lesson03_search/Lesson03SearchOpenAiLiveTest.java)는 벡터가 생성되고 검색 결과가 반환되는지 검사합니다.<br>
테스트에서 threshold를 0.0으로 두므로 결과가 있다는 사실만으로 관련 문서를 잘 찾았다고 판단할 수 없습니다.

출력의 ID·원문·점수를 아래 기준으로 비교합니다.<br>
실제 모델은 다른 순위를 낼 수 있으며, 표는 자동 통과 조건이 아니라 사람이 관련성을 판단할 기준입니다.

| 질문 | 관련성 판단 기준 | 기대와 다를 때 확인할 것 |
|---|---|---|
| 배송비는 얼마인가요? / 운송 요금 | `shipping`의 기본 배송비 3000원·상품 금액 30000원 이상 무료배송 원문이 있는가 | 해당 문서가 후보에 있는지, 몇 번째인지, 필터로 제외되지 않았는지 |
| 미개봉 반품 기간 | `return-sealed`의 수령 후 7일 이내 반품 원문이 있는가 | `return-opened`만 반환됐다면 개봉 여부를 구분했는지 |
| 우주 여행 비용 | 제공한 정책에는 답할 근거가 없음 | 결과가 반환돼도 원문이 질문과 관련 있는지 확인. 낮은 threshold에서는 빈 결과가 보장되지 않음 |

질문·모델 이름·topK·threshold·반환 ID와 순위를 함께 적으면 조건 변경 전후를 비교할 수 있습니다.<br>
점수는 정답 확률이 아니므로, 숫자만 높아졌다는 이유로 개선이라고 판단하지 마세요.

직접 실행을 마치면 서버 터미널에서 Ctrl+C를 눌러 종료합니다.

## 실무에 연결하기: 검색 결과를 계속 비교하기

의미 검색은 질문 표현에 따라 결과가 달라집니다.<br>
예를 들어 “택배비”, “배송료”, “얼마 이상이면 무료배송?”을 같은 정책의 검색 사례로 묶어 비교할 수 있습니다.<br>
이는 평가 질문의 예이며 현재 고정 벡터 테스트가 이 표현을 모두 이해한다는 뜻은 아닙니다.

외부 벡터 저장소를 연결하는 것만으로 검색 품질이 좋아지는 것은 아니므로, 아래 항목을 바꿀 때도 같은 질문으로 결과를 비교합니다.

| 바꾼 것 | 함께 확인할 것 |
|---|---|
| 임베딩 모델 | 문서 벡터 재생성, 동일 질문의 검색 ID·순위·비용 |
| `topK` | 관련 문서 누락과 불필요한 결과 증가 |
| 유사도 하한 | 원하는 문서 제외와 무관한 문서 유입 |
| 필터 | 의미가 비슷해도 다른 카테고리 문서가 섞이지 않는지 |
| 문서 갱신 | 폐기한 정책이 남지 않고 최신 원문이 검색되는지 |

한 설정을 바꾸고 같은 질문 세트의 결과를 비교한 뒤 원복합니다.<br>
실제 모델 비교에서는 고정 벡터 테스트가 아닌 Live 또는 수동 검색을 사용하며 API 사용량이 발생할 수 있습니다.<br>
저장소가 반환한 score를 모든 모델·저장소에서 통용되는 정답 확률로 해석하지 않습니다.

> [!TIP]
> **[💡 참고] 검색한 정책의 버전과 적용일 관리**
>
> 고객에게 적용되는 정책을 식별할 수 있도록 원문 ID·정책 버전·적용일을 관리합니다.<br>
> 문서가 바뀌거나 폐기되면 오래된 내용이 계속 검색되지 않도록 검색 자료를 갱신합니다.

검색한 정책을 답변에 사용하는 단계는 [10단원](../10-rag.md)입니다.<br>
문서의 변경을 검색에 반영하는 방법은 [10-7의 정책 갱신](../10-rag/07-policy-reload.md)에서 실습합니다.<br>
검색한 후보 중 답에 필요한 문서를 고르는 방법은 [10-8의 모듈형 RAG](../10-rag/08-modular-rag.md)에서 다룹니다.<br>
참고: [Spring AI Vector Databases](https://docs.spring.io/spring-ai/reference/api/vectordbs.html).

## 확인 질문

1. 검색할 때 문서뿐 아니라 질문도 임베딩하는 이유는 무엇인가요?
2. topK=3이면 항상 3개가 나오나요?
3. score=0.9는 문서 내용이 90% 확률로 사실이라는 뜻인가요?
4. 같은 차원의 다른 모델로 바꿔도 기존 벡터를 계속 써도 될까요?

<details>
<summary>해설</summary>

1. 문서와 질문을 같은 벡터 공간에서 비교하기 위해서입니다.
2. 아닙니다.<br>
   `topK=3`은 반환 개수의 상한입니다.<br>
   유사도 임계값을 만족하는 문서가 없거나 메타데이터 필터로 모두 제외되면 0개일 수 있습니다.
3. 아닙니다.<br>
   score는 검색 유사도이며 문서 내용이 사실일 확률이 아닙니다.
4. 그대로 사용하면 안 됩니다.<br>
   차원이 같아도 모델마다 벡터 공간이 달라질 수 있으므로 같은 모델로 문서를 다시 임베딩해야 합니다.

</details>

검색 결과의 원문·ID·점수를 확인하면 완료입니다.

보충: [공식 VectorStore API](https://docs.spring.io/spring-ai/reference/api/vectordbs.html).

[이전](02-store.md) · [다음](../09-00-embeddings-search.md) · [단원 목차](../09-00-embeddings-search.md) · [학습 방법](../../learning-guide.md)
