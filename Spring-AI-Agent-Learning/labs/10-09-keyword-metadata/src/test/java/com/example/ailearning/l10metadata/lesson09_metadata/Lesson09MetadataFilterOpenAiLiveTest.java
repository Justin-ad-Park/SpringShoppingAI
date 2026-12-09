package com.example.ailearning.l10metadata.lesson09_metadata;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.ailearning.testsupport.output.TestNamePrinter;
import io.qdrant.client.QdrantClient;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** 실제 OpenAI 임베딩과 Qdrant에서 정책 유형 필터를 확인한다. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Timeout(180)
class Lesson09MetadataFilterOpenAiLiveTest {
    private static final String COLLECTION = "learning10_policy_type_live_" + UUID.randomUUID();

    @Autowired Lesson09PolicySearchService searchService;
    @Autowired QdrantClient qdrantClient;

    @DynamicPropertySource
    static void configureCollection(DynamicPropertyRegistry registry) {
        registry.add("spring.ai.vectorstore.qdrant.collection-name", () -> COLLECTION);
    }

    @AfterAll
    void 테스트_컬렉션_정리() throws Exception {
        qdrantClient.deleteCollectionAsync(COLLECTION).get(10, TimeUnit.SECONDS);
    }

    @Test
    void 실제_임베딩으로_검색해도_반품_필터는_반품_정책만_반환한다(TestInfo testInfo) {
        TestNamePrinter.printTestName(testInfo);
        String question = "불량 상품을 돌려보낼 때 배송비는 누가 내나요?";

        var policies = searchService.search(question, 3, "RETURN");
        policies.forEach(policy -> System.out.printf("정책: %s, 유사도: %s%n",
                policy.getMetadata().get("policy_id"), policy.getScore()));

        assertThat(policies).extracting(policy -> policy.getMetadata().get("policy_type")).containsOnly("RETURN");
        assertThat(policies).extracting(policy -> policy.getMetadata().get("policy_id"))
                .containsExactlyInAnyOrder("return-defect-cost", "return-deadline");
    }
}
