package com.example.ailearning.l10keywords.lesson09_keywords;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import com.example.ailearning.l10keywords.lesson09_keywords.support.PolicySearchPrinter;
import com.example.ailearning.testsupport.output.TestNamePrinter;
import io.qdrant.client.QdrantClient;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.Timeout;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * 실제 OpenAI 키워드 추출·임베딩과 실제 Qdrant를 연결한다. 루트 .env의 OpenAI 설정이 필요하다.
 * 준비: 저장소 루트에서 {@code bash Spring-AI-Agent-Learning/labs/10-09-keyword-metadata/runShell/start-qdrant.sh}.
 * 종료: 같은 폴더의 {@code stop-qdrant.sh}. 실행하면 OpenAI API 사용량이 발생한다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext
@Timeout(300)
class Lesson09KeywordMetadataOpenAiLiveTest {
    private static final String TEST_COLLECTION = "learning10_keywords_live_" + UUID.randomUUID().toString().replace("-", "");
    private static final List<String> EXPECTED_RETURN_IDS = List.of(
            "return-deadline", "return-defect-cost", "return-opened", "return-shipping-fee");

    @Autowired Lesson09KeywordDocumentService documentService;
    @Autowired Lesson09KeywordSearchService searchService;
    @Autowired QdrantClient qdrantClient;
    @Autowired Environment environment;
    private List<Document> indexedPolicies;

    @DynamicPropertySource
    static void 테스트_컬렉션_분리(DynamicPropertyRegistry registry) {
        registry.add("spring.ai.vectorstore.qdrant.collection-name", () -> TEST_COLLECTION);
    }

    @BeforeAll
    @Timeout(300)
    void 실제_모델로_키워드를_추출하고_정책_적재() throws Exception {
        System.out.printf("키워드 추출 모델: %s | 임베딩 모델: %s%n",
                environment.getProperty("spring.ai.openai.chat.options.model"),
                environment.getProperty("spring.ai.openai.embedding.options.model"));
        indexedPolicies = documentService.enrichKeywords(documentService.readPolicies());
        PolicySearchPrinter.printStoredMetadata(indexedPolicies);
        searchService.indexPolicies(indexedPolicies);
    }

    @BeforeEach
    void 테스트_이름_출력(TestInfo testInfo) {
        TestNamePrinter.printTestName(testInfo);
    }

    @AfterAll
    void 테스트_컬렉션_정리() throws Exception {
        qdrantClient.deleteCollectionAsync(TEST_COLLECTION).get();
    }

    @Test
    void 실제_추출_키워드로_여러_반품_정책을_조회하고_저장된_메타데이터를_출력한다() {
        // Given: 키워드를 고정하거나 보정하지 않고 실제 모델의 추출 결과를 저장했다.
        assertThat(indexedPolicies).hasSize(8);

        // When: '반품'이라는 배열 원소를 가진 정책을 Qdrant에서 조회한다.
        var candidates = searchService.findKeywordCandidates("반품");
        PolicySearchPrinter.printStoredMetadata(candidates);
        PolicySearchPrinter.printPolicies("1차: 실제 반품 키워드 후보", candidates);

        // Then: 여러 반품 정책이 선택되고 전체보다 검색 범위가 줄어드는지 확인한다.
        assertThat(candidates.size()).isBetween(2, indexedPolicies.size() - 1);
        assertThat(candidates).extracting(policy -> policy.getMetadata().get("policy_id"))
                .containsAll(EXPECTED_RETURN_IDS);
        assertThat(candidates).allSatisfy(policy -> {
            List<?> savedKeywords = (List<?>) policy.getMetadata().get("keywords");
            assertThat(savedKeywords.contains("반품")).isTrue();
        });
    }

    @Test
    void 같은_반품_후보에서도_질문에_따라_가장_관련_있는_정책이_달라진다() {
        // Given: 1차 후보 목록은 한 번 조회하고 세 질문에서 그대로 재사용한다.
        long keywordStartNanos = System.nanoTime();
        var candidates = searchService.findKeywordCandidates("반품");
        double keywordElapsedMs = elapsedMs(keywordStartNanos);
        PolicySearchPrinter.printPolicies("1차: 반품 키워드 후보", candidates);
        System.out.printf("검색 범위: 전체 %d개 → 후보 %d개 | 1차 조회 %.2fms%n",
                indexedPolicies.size(), candidates.size(), keywordElapsedMs);
        assertThat(candidates.size()).isBetween(2, indexedPolicies.size() - 1);

        record SearchCase(String question, String expectedPolicyId) {}
        var searchCases = List.of(
                new SearchCase("상품이 불량이면 돌려보내는 비용은 누가 부담하나요?", "return-defect-cost"),
                new SearchCase("마음이 바뀌었는데 받은 뒤 며칠 안에 반품을 신청해야 하나요?", "return-deadline"),
                new SearchCase("단순히 마음이 바뀌어서 보내면 왕복 배송비는 얼마인가요?", "return-shipping-fee"));

        for (var searchCase : searchCases) {
            // When: 같은 질문을 전체 정책과 1차 후보에서 각각 검색한다.
            long unfilteredStartNanos = System.nanoTime();
            var unfiltered = searchService.searchAllPolicies(searchCase.question(), indexedPolicies.size());
            double unfilteredElapsedMs = elapsedMs(unfilteredStartNanos);
            long filteredStartNanos = System.nanoTime();
            var filtered = searchService.searchWithinCandidates(candidates, searchCase.question(), candidates.size());
            double filteredElapsedMs = elapsedMs(filteredStartNanos);

            System.out.println("\n질문: " + searchCase.question());
            PolicySearchPrinter.printPolicies("비교: 필터 없는 전체 검색", unfiltered);
            PolicySearchPrinter.printPolicies("2차: 후보 안에서 유사도 검색", filtered);
            // 질문 임베딩 API 통신까지 포함한 단발 측정이다. 속도 우열은 검증하지 않는다.
            System.out.printf("참고 시간: 전체 검색 %.2fms | 후보 검색 %.2fms | 1·2차 합계 %.2fms%n",
                    unfilteredElapsedMs, filteredElapsedMs, keywordElapsedMs + filteredElapsedMs);

            // Then: 1차 후보 외 문서는 없으며, 질문별로 기대한 정책이 1위인지 검증한다.
            assertThat(unfiltered).hasSize(indexedPolicies.size());
            assertThat(filtered).hasSize(candidates.size());
            assertThat(filtered.getFirst().getMetadata().get("policy_id")).isEqualTo(searchCase.expectedPolicyId());
            assertThat(filtered).extracting(policy -> policy.getMetadata().get("policy_id"))
                    .isSubsetOf(candidates.stream().map(policy -> policy.getMetadata().get("policy_id")).toList());
        }
    }

    @Test
    void 없는_키워드에서는_전체_정책으로_검색_범위를_넓히지_않는다() {
        // Given / When: 저장되지 않은 키워드로 두 단계를 실행한다.
        var candidates = searchService.findKeywordCandidates("우주정거장");
        var foundPolicies = searchService.searchWithinCandidates(candidates, "신청 기한은?", 3);
        PolicySearchPrinter.printPolicies("없는 키워드 후보", candidates);

        // Then: 빈 결과는 '조회했으나 일치 문서가 없음'을 뜻한다.
        assertThat(candidates).isEmpty();
        assertThat(foundPolicies).isEmpty();
    }

    private double elapsedMs(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000.0;
    }
}
