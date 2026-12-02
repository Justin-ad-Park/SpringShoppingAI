# 6. 질문에 맞는 정책을 찾기

**학습 목표** 임베딩이 문장의 의미를 벡터로 표현하는 이유와 Spring AI의 벡터 저장소가 그 벡터로 관련 문서를 검색하는 방식을 설명합니다.

고객이 “운송 요금”이라고 입력합니다.<br>
정책에는 “배송”이라는 표현이 있습니다.<br>
같은 글자가 들어 있는 문서와 뜻이 비슷한 문서를 각각 찾으면 어떤 차이가 생길까요?

## 문서와 질문을 숫자로 바꿔 비교하기

임베딩은 텍스트를 숫자 배열로 바꾼 값입니다. 문서를 저장할 때 문서의 임베딩과 원문을 함께 넣습니다. 질문이 들어오면 질문도 임베딩으로 바꾸고, 벡터 저장소에서 비교해 유사한 문서를 가져옵니다. 숫자 배열만 확인하려면 [임베딩 호출](../lessons/09-00-embeddings-search/01-vectors.md), 문서부터 넣어 보려면 [저장과 질의](../lessons/09-00-embeddings-search/02-store.md)를 엽니다.

### 테스트. 같은 질문으로 두 검색 결과 확인하기

```bash
./gradlew :Spring-AI-Agent-Learning:labs:09-00-embeddings-search:test --tests '*Lesson03SearchLocalModelTest'
```

문자열 검색 결과인 `keywordHits`는 0건이고, 벡터 검색 결과인 `vectorHits`에는 배송 문서 `shipping`이 들어 있습니다.<br>
테스트에서는 “운송 요금”과 배송 문서에 비슷한 벡터를 돌려주도록 준비해 검색 흐름을 확인합니다. [검색 테스트](../../labs/09-00-embeddings-search/src/test/java/com/example/ailearning/l09search/lesson03_search/Lesson03SearchLocalModelTest.java)

## 질문이 같아도 검색 범위가 다르면

“반품”이라는 질문에서 `topK=1`과 유사도 하한 `0.8`을 유지하고 카테고리만 `returns`에서 `shipping`으로 바꿉니다. 첫 요청은 반품 문서 한 건을, 두 번째 요청은 빈 목록을 반환합니다. 카테고리를 지정하면 저장해 둔 문서 속성으로 검색할 대상을 좁힙니다. 유사도 하한은 그 범위에서 벡터가 충분히 가까운지를 판단합니다.

[Lesson03SearchService](../../labs/09-00-embeddings-search/src/main/java/com/example/ailearning/l09search/lesson03_search/Lesson03SearchService.java)에서 질문과 두 검색 설정을 먼저 구성합니다. 사용자가 분류를 고른 경우 같은 빌더에 필터를 추가한 다음 `similaritySearch(...)`를 호출합니다.

```java
var vectorSearchRequest = SearchRequest.builder()
        .query(query)
        .topK(topK)
        .similarityThreshold(threshold);
```

검색 결과에는 답변이 될 수 있는 원문이 들어 있습니다. 다음 단원에서는 이 원문을 채팅 모델에 보내고 관련 문서를 못 찾았을 때 어떤 처리를 할지도 정합니다.

[검색 옵션의 코드와 예시](../lessons/09-00-embeddings-search/03-search.md) · [실습 README](../../labs/09-00-embeddings-search/README.md)

[이전 단원](05-memory-and-advisors.md) · [목차](../curriculum.md) · [다음 단원: 정책을 근거로 답하거나 보류하기](07-grounded-answers.md)
