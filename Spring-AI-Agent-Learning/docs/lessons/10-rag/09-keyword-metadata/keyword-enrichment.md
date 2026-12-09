# 10-9 보충. Spring AI로 문서 키워드 추출하기

**학습 목표** `KeywordMetadataEnricher`가 문서에 붙인 키워드를 Spring AI 검색 필터에서 사용하는 방법과, 키워드가 빠지면 검색 대상도 달라지는 이유를 이해합니다.

## 정해진 정책 분류 대신 문서에서 키워드를 뽑으면?

[기본 교재](../09-keyword-metadata.md)에서는 쇼핑몰이 관리하는 정책 유형을 사용합니다.<br>
분류가 없는 문서라면 채팅 모델에 제목이나 본문을 주고 키워드를 제안받을 수도 있습니다.<br>
이 보충 실습에서는 “불량 상품 반품 비용” 정책에서 `반품, 비용, 불량, 배송비, 판매자` 같은 키워드를 뽑습니다.

![문서 키워드를 뽑아 색인하고 후보 범위를 좁혀 벡터 검색하는 과정](../img/keyword-metadata-index-search.jpg)

## 정책 색인 서비스 전체 코드

아래 [정책 색인 서비스(Lesson09PolicyIndexingService)](../../../../labs/10-09-keyword-metadata-extra/src/main/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09PolicyIndexingService.java)의 `recreatePolicyIndex()`(②)를 먼저 보면 전체 순서를 파악하기 쉽습니다.<br>
정책 파일을 읽고, 키워드를 붙이고, 완성된 문서를 Qdrant에 저장합니다.<br>
코드에 표시한 번호는 아래 해설에서 차례로 설명합니다.

```java
package com.example.ailearning.l10keywords.lesson09_keywords;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import com.example.ailearning.l10keywords.qdrant.QdrantPolicyStore;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.document.Document;
import org.springframework.ai.model.transformer.KeywordMetadataEnricher;
import org.springframework.ai.reader.TextReader;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

/** 정책 파일을 읽고 키워드를 추출한 뒤, 검색에 필요한 색인과 문서를 Qdrant에 저장한다. */
@Service
public class Lesson09PolicyIndexingService {
    // ① 키워드 추출에 사용할 프롬프트를 준비한다.
    private static final String KEYWORD_EXTRACTION_INSTRUCTION = """
            다음 쇼핑 정책에서 한국어 키워드를 3~5개 추출하세요.
            첫 키워드는 제목과 본문에 등장하는 큰 주제를 나타내는 단일 명사로 작성하세요.
            나머지는 핵심 조건을 나타내는 명사로 작성하세요.
            복합 어구는 핵심 명사로 나누세요. 예를 들어 '배송 기간'은 '배송, 기간'으로 작성하세요.
            정책에 실제 등장하는 명사를 우선 사용하고, 설명이나 목록 기호 없이 쉼표로만 구분하세요.

            정책 원문:
            {context_str}
            """;

    private final KeywordMetadataEnricher keywordMetadataEnricher;
    private final QdrantPolicyStore policyStore;

    public Lesson09PolicyIndexingService(ChatModel chatModel, QdrantPolicyStore policyStore) {
        keywordMetadataEnricher = new KeywordMetadataEnricher(
                chatModel, new PromptTemplate(KEYWORD_EXTRACTION_INSTRUCTION));
        this.policyStore = policyStore;
    }

    // ② 정책을 읽고 키워드를 붙인 뒤 저장한다.
    /** 학습용으로 기존 컬렉션을 삭제하고 매번 새로 색인한다. 상용 서비스에서는 시작 시 데이터를 삭제하면 안 된다. */
    public void recreatePolicyIndex() throws IOException {
        policyStore.recreateCollection();
        List<Document> policies = readPolicies();
        List<Document> policiesWithKeywords = enrichKeywords(policies);
        // ⑥ 키워드가 붙은 문서를 Qdrant에 저장한다.
        policyStore.storePolicies(policiesWithKeywords);
    }

    // ③ 정책 파일 하나를 Document 한 건으로 읽는다.
    /** 파일 하나가 정책 하나다. 각 정책이 짧으므로 이번 실습에서는 청크로 나누지 않는다. */
    private List<Document> readPolicies() throws IOException {
        var resources = new PathMatchingResourcePatternResolver().getResources("classpath:policies/*.txt");
        Arrays.sort(resources, Comparator.comparing(resource -> resource.getFilename()));
        List<Document> policies = new ArrayList<>();
        for (var resource : resources) {
            String policyId = resource.getFilename().replace(".txt", "");
            Document policy = new TextReader(resource).read().getFirst();
            policies.add(policy.mutate()
                    // Spring AI의 QdrantVectorStore에 맞춰 파일명에서 매번 같은 UUID를 만든다.
                    .id(UUID.nameUUIDFromBytes(policyId.getBytes(StandardCharsets.UTF_8)).toString())
                    .metadata("policy_id", policyId)
                    .metadata("title", policy.getText().lines().findFirst().orElseThrow())
                    .build());
        }
        return policies;
    }

    // ④ 모델 응답과 검색에 쓸 키워드 목록을 메타데이터에 담는다.
    private List<Document> enrichKeywords(List<Document> policies) {
        // Spring AI가 각 문서에 모델을 한 번씩 호출하고 excerpt_keywords 문자열을 추가한다.
        List<Document> enrichedPolicies = keywordMetadataEnricher.apply(policies);
        for (Document policy : enrichedPolicies) {
            String extractedKeywords = (String) policy.getMetadata().get("excerpt_keywords");
            String policyId = (String) policy.getMetadata().get("policy_id");
            // 모델의 원문은 남기고, 배열 원소 검색에 사용할 목록을 별도 필드에 저장한다.
            policy.getMetadata().put("keywords", parseKeywords(extractedKeywords, policyId));
        }
        return enrichedPolicies;
    }

    // ⑤ 쉼표로 구분된 문자열을 키워드 목록으로 바꾼다.
    /** 추출 문자열을 검증하고 공백·빈 원소·중복을 정리한 목록으로 바꾼다. */
    private List<String> parseKeywords(String extractedKeywords, String policyId) {
        if (extractedKeywords == null || extractedKeywords.isBlank()) {
            throw new IllegalStateException("키워드 추출 결과가 없습니다: " + policyId);
        }
        List<String> keywords = Arrays.stream(extractedKeywords.split(","))
                .map(String::strip)
                .filter(keyword -> !keyword.isEmpty())
                .distinct()
                .toList();
        if (keywords.isEmpty()) {
            throw new IllegalStateException("검색 가능한 키워드가 없습니다: " + policyId);
        }
        return keywords;
    }
}
```

## 번호로 따라가는 코드 설명

### ① 모델에 어떤 키워드를 요청할까?

생성자는 `ChatModel`과 `KEYWORD_EXTRACTION_INSTRUCTION`을 `KeywordMetadataEnricher`에 전달합니다.<br>
이 프롬프트는 정책의 주제와 핵심 조건을 나타내는 한국어 키워드 3~5개를 쉼표로 구분해 답하도록 요청합니다.<br>
실제로 키워드를 뽑는 ④에서 Spring AI는 `{context_str}`에 각 `Document`의 텍스트를 넣어 채팅 모델에 보냅니다. [Spring AI의 KeywordMetadataEnricher 설명](https://docs.spring.io/spring-ai/reference/api/etl-pipeline.html#_keywordmetadataenricher)

---

### ② 정책 색인은 어떤 순서로 진행될까?

`recreatePolicyIndex()`는 기존 학습용 컬렉션을 지우고 빈 컬렉션을 다시 만듭니다.<br>
`readPolicies()`가 돌려준 `List<Document>`를 `policies`에 담아 `enrichKeywords(policies)`에 넘깁니다.<br>
키워드를 붙인 문서 목록은 `policiesWithKeywords`에 담겨 ⑥의 저장 메서드로 전달됩니다.

---

### ③ `policies`에는 무엇이 들어갈까?

`readPolicies()`는 `src/main/resources/policies/`의 `.txt` 파일을 `TextReader`로 읽어 파일당 `Document` 한 건을 만듭니다.<br>
예를 들어 [불량 상품 반품 비용 정책](../../../../labs/10-09-keyword-metadata-extra/src/main/resources/policies/return-defect-cost.txt)의 내용은 `Document`의 `text`에 들어갑니다.<br>
파일명에서 확장자를 뺀 `return-defect-cost`는 메타데이터의 `policy_id`에, 첫 줄인 “불량 상품 반품 비용”은 `title`에 들어갑니다.<br>
저장소에서 문서를 식별할 `id`에는 파일명으로 만든 UUID를 지정합니다.

---

### ④ 모델의 응답은 어디에 들어갈까?

`keywordMetadataEnricher.apply(policies)`를 실행하면 Spring AI가 문서마다 모델을 호출해 응답 문자열을 메타데이터의 `excerpt_keywords`에 담습니다.<br>
예를 들어 `"반품, 비용, 불량, 배송비, 판매자"`라는 응답을 받으면, 실습 코드는 ⑤의 `parseKeywords(...)`를 거쳐 검색용 목록을 만든 뒤 같은 문서의 `keywords`에 추가합니다.

---

### ⑤ 왜 검색용 목록을 따로 만들까?

`parseKeywords(...)`는 모델의 응답 문자열을 쉼표로 나누고 앞뒤 공백, 빈 항목, 중복을 정리합니다.<br>
결과는 `[반품, 비용, 불량, 배송비, 판매자]`처럼 키워드가 각각 들어 있는 목록입니다.<br>
그래서 검색할 때 `keywords` 목록에 `반품`이라는 항목이 있는지 확인할 수 있습니다.

---

### ⑥ 키워드가 붙은 문서는 어떻게 저장될까?

[Qdrant 정책 저장 코드(QdrantPolicyStore)](../../../../labs/10-09-keyword-metadata-extra/src/main/java/com/example/ailearning/l10keywords/qdrant/QdrantPolicyStore.java)의 `storePolicies(...)`는 `keywords` 필드에 Qdrant의 `keyword` 색인을 먼저 만듭니다.<br>
이 색인은 나중에 `keywords`에 지정한 값이 있는 문서를 찾는 데 쓰입니다.<br>
이어서 `VectorStore.add(...)`가 정책 원문을 임베딩하고, 문서 벡터와 원문·메타데이터를 Qdrant에 저장합니다.<br>
`policy_id`도 같이 저장하므로 검색 결과에 어떤 정책이 나왔는지 표시할 수 있습니다.

## 검색 요청에 키워드 조건 넣기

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
