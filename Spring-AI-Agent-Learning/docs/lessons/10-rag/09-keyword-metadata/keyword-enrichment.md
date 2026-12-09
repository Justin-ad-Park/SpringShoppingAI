# 10-9 보충. Spring AI로 문서 키워드 추출하기

**학습 목표** `KeywordMetadataEnricher`가 문서에 붙인 키워드를 Spring AI 검색 필터에서 사용하는 방법과, 키워드가 빠지면 검색 대상도 달라지는 이유를 이해합니다.

## 정해진 정책 분류 대신 문서에서 키워드를 뽑으면?

[기본 교재](../09-keyword-metadata.md)에서는 쇼핑몰이 관리하는 정책 유형을 사용합니다.<br>
분류가 없는 문서라면 채팅 모델에 제목이나 본문을 주고 키워드를 제안받을 수도 있습니다.<br>
이 보충 실습에서는 “불량 상품 반품 비용” 정책에서 `반품, 비용, 불량, 배송비, 판매자` 같은 키워드를 뽑습니다.

![문서 키워드를 뽑아 색인하고 후보 범위를 좁혀 벡터 검색하는 과정](../img/keyword-metadata-index-search.jpg)

## Spring AI의 문서 변환기를 연결하기

[정책 색인 서비스(Lesson09PolicyIndexingService)](../../../../labs/10-09-keyword-metadata-extra/src/main/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09PolicyIndexingService.java)의 생성자는 키워드를 뽑을 `ChatModel`과 문서에 적용할 `PromptTemplate`을 `KeywordMetadataEnricher`에 전달합니다.

```java
keywordMetadataEnricher = new KeywordMetadataEnricher(
        chatModel, new PromptTemplate(KEYWORD_EXTRACTION_INSTRUCTION));
```

`ChatModel`은 문서의 내용을 읽고 키워드를 만드는 모델입니다.<br>
실제 `KEYWORD_EXTRACTION_INSTRUCTION`은 한국어 키워드 3~5개를 쉼표로 나눠 응답하도록 지시합니다.<br>
Spring AI는 문서마다 템플릿의 `{context_str}`에 정책 본문을 넣어 채팅 모델을 호출합니다. [Spring AI의 KeywordMetadataEnricher 설명](https://docs.spring.io/spring-ai/reference/api/etl-pipeline.html#_keywordmetadataenricher)

`enrichKeywords(...)`는 모델 응답에서 검색용 목록을 만들어 다음 순서로 문서를 준비합니다.

1. `keywordMetadataEnricher.apply(policies)`로 각 문서의 키워드를 뽑습니다.<br>
   Spring AI는 쉼표로 구분된 응답을 `excerpt_keywords`에 넣습니다.
2. 애플리케이션이 `excerpt_keywords`의 `"반품, 비용, 불량, 배송비, 판매자"` 같은 문자열을 쉼표로 나누고 공백·중복을 정리합니다.<br>
   이 목록을 별도 `keywords` 필드에 담아 검색 조건에서 각 원소를 비교할 수 있게 합니다.
3. [Qdrant 정책 저장 코드(QdrantPolicyStore)](../../../../labs/10-09-keyword-metadata-extra/src/main/java/com/example/ailearning/l10keywords/qdrant/QdrantPolicyStore.java)가 `keywords` 필드에 Qdrant의 `keyword` 색인을 만든 뒤, `VectorStore.add(...)`로 문서를 임베딩하고 적재합니다.<br>
   `policy_id`는 결과에 표시할 값으로 저장합니다.

```java
List<Document> enrichedPolicies = keywordMetadataEnricher.apply(policies);
for (Document policy : enrichedPolicies) {
    String extractedKeywords = (String) policy.getMetadata().get("excerpt_keywords");
    String policyId = (String) policy.getMetadata().get("policy_id");
    policy.getMetadata().put("keywords", parseKeywords(extractedKeywords, policyId));
}
```

[정책 검색 서비스(Lesson09PolicySearchService)](../../../../labs/10-09-keyword-metadata-extra/src/main/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09PolicySearchService.java)는 호출자가 전달한 키워드로 `eq("keywords", keyword.strip())` 조건을 만들고 질문과 함께 검색 요청에 넣습니다.<br>
테스트는 반품 질문에 필터 값 `반품`을 줍니다.<br>
만약 적재한 키워드에 `반품` 대신 `반송`만 있다면 해당 문서는 이 범위에서 빠집니다.

## 테스트. 같은 질문의 전체 검색과 키워드 필터 검색 비교하기

[보충 모듈 README](../../../../labs/10-09-keyword-metadata-extra/README.md#준비)에서 Qdrant 실행 방법을 확인합니다.<br>
로컬 테스트는 키워드와 임베딩 응답을 고정하고, Qdrant에는 실제로 저장하고 검색합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-09-keyword-metadata-extra:test --tests '*Lesson09KeywordMetadataLocalModelTest'
```

[로컬 테스트(Lesson09KeywordMetadataLocalModelTest)](../../../../labs/10-09-keyword-metadata-extra/src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09KeywordMetadataLocalModelTest.java)의 `같은_topK_4에서_전체_벡터_검색과_키워드_필터_포함_검색을_비교한다()`는 두 검색에서 서로 다른 문서가 남는지 확인합니다.<br>
실제 키워드와 순위를 확인하려면 [보충 모듈의 Live 테스트](../../../../labs/10-09-keyword-metadata-extra/README.md#테스트-실제-openai와-실제-qdrant)를 사용합니다.<br>
기본 모듈 실행에는 채팅 모델 호출이 없고, 이 보충 Live만 문서 키워드에 채팅 모델을 사용합니다.

### 🔽 실제 OpenAI·Qdrant 실행 결과

2026-12-08, 보충 모듈로 옮기기 전 OpenAI·Qdrant 테스트의 실제 출력입니다.<br>
대표 질문에서는 필터를 추가해도 상위 네 정책과 순서가 같았습니다.<br>
키워드·점수는 실행마다 달라질 수 있습니다.

<details>
<summary><strong>👉 클릭하여 추출 키워드와 ①·③ 검색 결과 펼치기</strong></summary>

```text
같은 질문·topK의 ①·③ 비교: 상품이 불량이면 돌려보내는 비용은 누가 부담하나요?

[문서별 키워드 추출 결과]
return-defect-cost
  excerpt_keywords: 반품, 비용, 불량, 배송비, 판매자
  keywords: [반품, 비용, 불량, 배송비, 판매자]
return-shipping-fee
  excerpt_keywords: 반품, 변심, 배송비, 구매자, 환불
  keywords: [반품, 변심, 배송비, 구매자, 환불]
return-opened
  excerpt_keywords: 반품, 개봉, 위생, 포장, 하자
  keywords: [반품, 개봉, 위생, 포장, 하자]
return-deadline
  excerpt_keywords: 반품, 신청, 기한, 수령일, 사용 상태
  keywords: [반품, 신청, 기한, 수령일, 사용 상태]

[① 전체 벡터 검색] 4개
- return-defect-cost | 불량 상품 반품 비용 | keywords=[반품, 비용, 불량, 배송비, 판매자] | score=0.5083560943603516
- return-shipping-fee | 단순 변심 반품 배송비 | keywords=[반품, 변심, 배송비, 구매자, 환불] | score=0.4167698621749878
- return-opened | 개봉 상품 반품 제한 | keywords=[반품, 개봉, 위생, 포장, 하자] | score=0.35325682163238525
- return-deadline | 단순 변심 반품 신청 기한 | keywords=[반품, 신청, 기한, 수령일, 사용 상태] | score=0.3273908495903015

[③ 키워드 필터 포함 검색] 4개
- return-defect-cost | 불량 상품 반품 비용 | keywords=[반품, 비용, 불량, 배송비, 판매자] | score=0.5096052289009094
- return-shipping-fee | 단순 변심 반품 배송비 | keywords=[반품, 변심, 배송비, 구매자, 환불] | score=0.41738492250442505
- return-opened | 개봉 상품 반품 제한 | keywords=[반품, 개봉, 위생, 포장, 하자] | score=0.354496568441391
- return-deadline | 단순 변심 반품 신청 기한 | keywords=[반품, 신청, 기한, 수령일, 사용 상태] | score=0.3274608850479126
```

③은 나머지 두 질문에서도 각각 `return-deadline`, `return-shipping-fee`를 1위로 반환했습니다.<br>
이 테스트는 검색 범위와 결과를 확인합니다.<br>
여기서 출력한 순위만으로 필터가 정확도나 속도를 항상 높인다고 판단하지 않습니다.

**🔼 ============================= 실제 검색 결과 끝**

</details>

[검색 시간 비교하기](search-performance.md) · [10-9 기본 교재로 돌아가기](../09-keyword-metadata.md)
