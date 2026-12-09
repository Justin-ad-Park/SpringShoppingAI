package com.example.ailearning.l10metadata.lesson09_metadata;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.ailearning.testsupport.model.OpenAiStubServer;
import com.example.ailearning.testsupport.output.TestNamePrinter;
import io.qdrant.client.QdrantClient;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.Timeout;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** 임베딩 응답을 고정하고 Qdrant의 색인과 검색을 실행한다. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = "spring.config.import=")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Timeout(60)
class Lesson09MetadataFilterLocalModelTest {
    private static final String COLLECTION = "learning10_policy_type_local_" + UUID.randomUUID();
    private static final String QUESTION = "불량 상품을 돌려보낼 때 배송비는 누가 내나요?";
    private static final OpenAiStubServer OPEN_AI = new OpenAiStubServer();

    @Autowired Lesson09PolicySearchService searchService;
    @Autowired VectorStore policyVectorStore;
    @Autowired QdrantClient qdrantClient;

    @DynamicPropertySource
    static void configureLocalModel(DynamicPropertyRegistry registry) {
        // 전체 검색에서는 최초 배송비 정책이 근소하게 앞서도록 벡터 순위를 고정한다.
        OPEN_AI.embeddings().setVectorFunction(text -> {
            if (text.contains("도서산간")) return new float[]{1, 0};
            if (text.contains("판매자가 부담")) return new float[]{0.9f, 0.1f};
            if (text.contains("14일 이내")) return new float[]{0.3f, 0.7f};
            return new float[]{1, 0};
        });
        registry.add("spring.ai.openai.api-key", () -> "local-test-key");
        registry.add("spring.ai.openai.base-url", OPEN_AI::getBaseUrl);
        registry.add("spring.ai.openai.embedding.options.model", () -> "learning-embedding");
        registry.add("spring.ai.vectorstore.qdrant.dimensions", () -> 2);
        registry.add("spring.ai.vectorstore.qdrant.collection-name", () -> COLLECTION);
    }

    @AfterAll
    void 테스트_자원_정리() throws Exception {
        OPEN_AI.close();
        qdrantClient.deleteCollectionAsync(COLLECTION).get(10, TimeUnit.SECONDS);
    }

    @Test
    void 반품으로_검색_범위를_좁히면_불량_반품_배송비_정책을_찾는다(TestInfo testInfo) throws Exception {
        TestNamePrinter.printTestName(testInfo);

        var allPolicyIds = policyIds(searchService.search(QUESTION, 1, null));
        var returnPolicyIds = policyIds(searchService.search(QUESTION, 1, "RETURN"));

        System.out.println("전체 검색: " + allPolicyIds);
        System.out.println("RETURN 필터: " + returnPolicyIds);
        assertThat(allPolicyIds).containsExactly("delivery-island");
        assertThat(returnPolicyIds).containsExactly("return-defect-cost");
        assertThat(qdrantClient.getCollectionInfoAsync(COLLECTION).get(10, TimeUnit.SECONDS).getPayloadSchemaMap())
                .containsKey("policy_type");
    }

    @Test
    void 필요한_정책에_유형이_빠지면_반품_필터에서_제외된다(TestInfo testInfo) {
        TestNamePrinter.printTestName(testInfo);
        Document correctPolicy = Lesson09PolicyDocuments.createPolicies().stream()
                .filter(policy -> "return-defect-cost".equals(policy.getMetadata().get("policy_id")))
                .findFirst().orElseThrow();
        // 같은 ID와 원문을 사용하고 policy_type만 뺀 상태로 다시 저장한다.
        Document policyWithoutType = Document.builder()
                .id(correctPolicy.getId())
                .text(correctPolicy.getText())
                .metadata("policy_id", "return-defect-cost")
                .build();

        policyVectorStore.add(List.of(policyWithoutType));
        try {
            var allPolicyIds = policyIds(searchService.search(QUESTION, 3, null));
            var returnPolicyIds = policyIds(searchService.search(QUESTION, 3, "RETURN"));

            System.out.println("전체 검색: " + allPolicyIds);
            System.out.println("RETURN 필터: " + returnPolicyIds);
            assertThat(allPolicyIds).contains("return-defect-cost");
            assertThat(returnPolicyIds).containsExactly("return-deadline");
        } finally {
            policyVectorStore.add(List.of(correctPolicy));
        }
    }

    private static List<String> policyIds(List<Document> policies) {
        return policies.stream().map(policy -> (String) policy.getMetadata().get("policy_id")).toList();
    }
}
