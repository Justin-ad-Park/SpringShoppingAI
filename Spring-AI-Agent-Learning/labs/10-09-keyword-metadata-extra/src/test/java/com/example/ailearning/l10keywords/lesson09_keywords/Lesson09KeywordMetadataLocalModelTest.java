package com.example.ailearning.l10keywords.lesson09_keywords;

import static com.example.ailearning.testsupport.model.OpenAiChatStub.createAssistantTextMessage;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import com.example.ailearning.l10keywords.lesson09_keywords.support.PolicySearchPrinter;
import com.example.ailearning.l10keywords.lesson09_keywords.support.QdrantSearchBenchmark;
import com.example.ailearning.l10keywords.lesson09_keywords.support.SearchPerformanceTestConfiguration;
import com.example.ailearning.testsupport.model.OpenAiStubServer;
import com.example.ailearning.testsupport.output.TestNamePrinter;
import io.qdrant.client.QdrantClient;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * 모델 응답은 고정하지만 Qdrant의 저장·배열 필터·벡터 검색은 실제로 실행한다.
 * 실행마다 별도 컬렉션을 사용하고 테스트를 마치면 삭제한다.
 * 준비: 저장소 루트에서 {@code bash Spring-AI-Agent-Learning/labs/10-09-keyword-metadata/runShell/start-qdrant.sh}.
 * 종료: 같은 폴더의 {@code stop-qdrant.sh}. API 키는 필요 없다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = "spring.config.import=")
@Import(SearchPerformanceTestConfiguration.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext
@Timeout(60)
class Lesson09KeywordMetadataLocalModelTest {
    private static final String TEST_COLLECTION = "learning10_keyword_policies_local_" + UUID.randomUUID();
    private static final OpenAiStubServer MODEL = new OpenAiStubServer();
    private static final List<String> RETURN_POLICY_IDS = List.of(
            "return-deadline", "return-defect-cost", "return-opened", "return-shipping-fee");

    // 배송·환불 정책과 질문에 같은 벡터를 사용해 전체 검색에서는 반품 정책보다 먼저 나오게 한다.
    private static final float[] QUESTION_VECTOR = {1, 0, 0};
    private record PolicyModelResponse(String title, String keywords, float[] embedding) {}

    // 정책별 키워드 문자열과 문서 벡터를 한곳에서 정의한다. 실제 모델의 품질을 나타내는 값은 아니다.
    private static final List<PolicyModelResponse> POLICY_MODEL_RESPONSES = List.of(
            new PolicyModelResponse("단순 변심 반품 신청 기한", "반품, 신청 기한, 반품, 7일",
                    new float[]{0.2f, 1, 0}),
            new PolicyModelResponse("단순 변심 반품 배송비", "반품, 배송비, 단순 변심",
                    new float[]{0.2f, 0, 1}),
            new PolicyModelResponse("불량 상품 반품 비용", "반품, 불량, 판매자 부담",
                    new float[]{0.9f, 0.3f, 0}),
            new PolicyModelResponse("개봉 상품 반품 제한", "반품, 개봉, 위생 용품",
                    new float[]{0.2f, 0.6f, 0.6f}),
            new PolicyModelResponse("일반 배송 기간", "배송, 배송 기간, 영업일", QUESTION_VECTOR),
            new PolicyModelResponse("도서산간 추가 배송비", "배송, 도서산간, 추가 운임", QUESTION_VECTOR),
            new PolicyModelResponse("검수 완료 후 환불 처리 기간", "환불, 검수, 처리 기간", QUESTION_VECTOR),
            new PolicyModelResponse("결제 수단별 환불 방법", "환불, 카드, 계좌 이체", QUESTION_VECTOR));

    @Autowired Lesson09PolicySearchService searchService;
    @Autowired QdrantSearchBenchmark benchmark;
    @Autowired QdrantClient qdrantClient;

    @DynamicPropertySource
    static void 모델과_컬렉션_분리(DynamicPropertyRegistry registry) {
        registry.add("spring.ai.openai.api-key", () -> "local-test-key");
        registry.add("spring.ai.openai.chat.options.model", () -> "learning-model");
        registry.add("spring.ai.openai.embedding.options.model", () -> "learning-embedding");
        registry.add("spring.ai.openai.base-url", MODEL::getBaseUrl);
        registry.add("spring.ai.vectorstore.qdrant.collection-name", () -> TEST_COLLECTION);
        registry.add("spring.ai.vectorstore.qdrant.dimensions", () -> 3);
        // 시작 시 색인에도 고정 응답이 필요하므로 Spring 애플리케이션을 만들기 전에 설정한다.
        configureModelResponses();
    }

    private static void configureModelResponses() {
        MODEL.chat().setResponseFunction(request -> {
            String prompt = request.path("messages").toString();
            String keywords = POLICY_MODEL_RESPONSES.stream()
                    .filter(response -> prompt.contains(response.title()))
                    .map(PolicyModelResponse::keywords)
                    .findFirst().orElseThrow();
            return createAssistantTextMessage(keywords);
        });
        MODEL.embeddings().setVectorFunction(text -> POLICY_MODEL_RESPONSES.stream()
                .filter(response -> text.contains(response.title()))
                .map(PolicyModelResponse::embedding)
                .findFirst().orElse(QUESTION_VECTOR));
    }

    @BeforeEach
    void 테스트_이름_출력(TestInfo testInfo) {
        TestNamePrinter.printTestName(testInfo);
    }

    @AfterAll
    void 테스트_자원_정리() throws Exception {
        MODEL.close();
        qdrantClient.deleteCollectionAsync(TEST_COLLECTION).get(10, TimeUnit.SECONDS);
    }

    @Test
    void 같은_topK_4에서_전체_벡터_검색과_키워드_필터_포함_검색을_비교한다() {
        // Given: 전체 검색에서는 배송·환불 정책이 먼저 나오도록 고정 벡터를 준비했다.
        String question = "상품이 불량이면 돌려보내는 비용은 누가 부담하나요?";
        int topK = 4;

        // When: 같은 질문과 topK로 ① 전체 벡터 검색과 ③ 키워드 필터 포함 검색을 실행한다.
        var allPolicyResults = searchService.searchByVector(question, topK);
        var withFilterResults = searchService.searchWithKeywordFilter("반품", question, topK);
        PolicySearchPrinter.printSearchComparison(question, allPolicyResults, withFilterResults);

        // Then: 전체 검색은 4개를 반환하지만, 고정 벡터 설정 때문에 반품 정책은 하나도 없다.
        assertThat(allPolicyResults).hasSize(topK);
        assertThat(allPolicyResults).extracting(policy -> policy.getMetadata().get("policy_id"))
                .doesNotContainAnyElementsOf(RETURN_POLICY_IDS);

        // ③은 반품 정책 4개 안에서 '불량 상품 반품 비용'을 1위로 찾는다.
        assertThat(withFilterResults).hasSize(topK);
        assertThat(withFilterResults).extracting(policy -> policy.getMetadata().get("policy_id"))
                .containsExactlyInAnyOrderElementsOf(RETURN_POLICY_IDS);
        assertThat(withFilterResults.getFirst().getMetadata().get("policy_id"))
                .isEqualTo("return-defect-cost");
    }

    @Test
    void 반복_측정에서도_실제_임베딩_HTTP_요청은_질문_준비_한_번만_발생한다() throws Exception {
        // Given: 앱 시작 시 문서를 임베딩한 HTTP 요청 수는 별도로 기록한다.
        int embeddingRequestsBefore = MODEL.embeddings().getRequests().size();
        String question = "상품이 불량이면 돌려보내는 비용은 누가 부담하나요?";

        // When: 더미 0개·topK 4·준비 1회·측정 3회로 기존 서비스를 비교한다.
        var comparison = benchmark.compare(question, 0, 4, 1, 3);

        // Then: 질문을 준비한 HTTP 요청 한 건만 추가됐다.
        // 문서 추가 전후 2번 × 검색 2방식 × (준비 1회 + 측정 3회) = 16회 모두 같은 벡터를 사용했다.
        assertThat(MODEL.embeddings().getRequests()).hasSize(embeddingRequestsBefore + 1);
        assertThat(comparison.embeddingReuseCount()).isEqualTo(16);
        for (var report : List.of(comparison.before(), comparison.after())) {
            assertThat(report.withFilterPolicyIds()).containsExactlyInAnyOrderElementsOf(RETURN_POLICY_IDS);
            assertThat(report.withFilterSearch().sampleCount()).isEqualTo(3);
        }
    }

    @Test
    void 일치하는_키워드가_없으면_필터를_적용한_검색은_빈_결과를_반환한다() {
        // Given: 저장된 정책에 없는 키워드다.
        String keyword = "우주정거장";

        // When: ③ 키워드 필터 포함 검색을 실행한다.
        var foundPolicies = searchService.searchWithKeywordFilter(keyword, "신청 기한은?", 4);
        PolicySearchPrinter.printSearchResult("신청 기한은?", foundPolicies);

        // Then: 필터 조건을 무시하고 전체 정책을 반환하지 않는다.
        assertThat(foundPolicies).isEmpty();
    }
}
