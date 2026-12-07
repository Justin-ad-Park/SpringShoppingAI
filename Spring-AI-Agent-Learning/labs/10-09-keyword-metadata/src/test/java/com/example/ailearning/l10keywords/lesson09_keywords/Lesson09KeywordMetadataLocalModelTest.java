package com.example.ailearning.l10keywords.lesson09_keywords;

import static com.example.ailearning.testsupport.model.OpenAiChatStub.createAssistantTextMessage;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import com.example.ailearning.l10keywords.lesson09_keywords.support.PolicySearchPrinter;
import com.example.ailearning.testsupport.model.OpenAiStubServer;
import com.example.ailearning.testsupport.output.TestNamePrinter;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.Timeout;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * 모델 응답은 고정하지만 Qdrant의 저장·배열 필터·벡터 검색은 실제로 실행한다.
 * 고정 이름의 로컬 전용 컬렉션을 시작할 때 삭제·재생성한다. 같은 로컬 테스트를 동시에 실행하지 않는다.
 * 준비: 저장소 루트에서 {@code bash Spring-AI-Agent-Learning/labs/10-09-keyword-metadata/runShell/start-qdrant.sh}.
 * 종료: 같은 폴더의 {@code stop-qdrant.sh}. API 키는 필요 없다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = "spring.config.import=")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext
@Timeout(60)
class Lesson09KeywordMetadataLocalModelTest {
    private static final String TEST_COLLECTION = "learning10_keyword_policies_local";
    private static final OpenAiStubServer MODEL = new OpenAiStubServer();
    private static final List<String> RETURN_POLICY_IDS = List.of(
            "return-deadline", "return-defect-cost", "return-opened", "return-shipping-fee");

    @Autowired Lesson09PolicyIndexingService indexingService;
    @Autowired Lesson09PolicySearchService searchService;
    @Autowired VectorStore policyVectorStore;
    private List<Document> indexedPolicies;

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
        Map<String, String> keywordResponses = Map.of(
                "단순 변심 반품 신청 기한", "반품, 신청 기한, 반품, 7일",
                "단순 변심 반품 배송비", "반품, 배송비, 단순 변심",
                "불량 상품 반품 비용", "반품, 불량, 판매자 부담",
                "개봉 상품 반품 제한", "반품, 개봉, 위생 용품",
                "일반 배송 기간", "배송, 배송 기간, 영업일",
                "도서산간 추가 배송비", "배송, 도서산간, 추가 운임",
                "검수 완료 후 환불 처리 기간", "환불, 검수, 처리 기간",
                "결제 수단별 환불 방법", "환불, 카드, 계좌 이체");
        MODEL.chat().setResponseFunction(request -> {
            String prompt = request.path("messages").toString();
            String response = keywordResponses.entrySet().stream()
                    .filter(entry -> prompt.contains(entry.getKey()))
                    .map(Map.Entry::getValue)
                    .findFirst().orElseThrow();
            return createAssistantTextMessage(response);
        });
        MODEL.embeddings().setVectorFunction(text -> {
            if (text.contains("단순 변심 반품 신청 기한")) return new float[]{0.2f, 1, 0};
            if (text.contains("단순 변심 반품 배송비")) return new float[]{0.2f, 0, 1};
            if (text.contains("불량 상품 반품 비용")) return new float[]{0.9f, 0.3f, 0};
            if (text.contains("개봉 상품 반품 제한")) return new float[]{0.2f, 0.6f, 0.6f};
            // 배송·환불 정책과 질문에는 같은 벡터를 반환해 전체 검색의 상위 4개가 배송·환불 정책이 되게 한다.
            // 키워드로 검색 범위를 제한하는 효과를 확인하기 위한 고정값이며 실제 모델의 판단은 아니다.
            return new float[]{1, 0, 0};
        });
    }

    @BeforeAll
    void 시작할_때_저장한_정책_조회() {
        indexedPolicies = searchService.findAllPolicies();
        assertThat(MODEL.chat().getRequests()).hasSize(8);
    }

    @BeforeEach
    void 테스트_이름_출력(TestInfo testInfo) {
        TestNamePrinter.printTestName(testInfo);
    }

    @AfterAll
    void 모델_서버_종료() {
        // 컬렉션은 결과 확인을 위해 남긴다. 다음 앱 시작 시 같은 이름으로 삭제·재생성한다.
        MODEL.close();
    }

    @Test
    void 학습용_초기화를_다시_실행하면_기존_정책을_지우고_8개를_새로_색인한다() throws Exception {
        // Given: 이전 실행에서 남은 문서를 가정해 정책 한 개를 더 저장한다.
        Document oldPolicy = indexedPolicies.getFirst().mutate()
                .id("00000000-0000-0000-0000-000000000001")
                .metadata("policy_id", "old-policy")
                .build();
        policyVectorStore.add(List.of(oldPolicy));
        assertThat(searchService.findAllPolicies()).hasSize(9);
        int chatRequestsBefore = MODEL.chat().getRequests().size();
        int embeddingRequestsBefore = MODEL.embeddings().getRequests().size();

        // When: 앱 시작 시 사용하는 학습용 초기화를 다시 실행한다.
        indexingService.recreatePolicyIndex();

        // Then: 추가했던 이전 문서는 사라지고, 정책 파일 8개를 모델로 처리해 새로 저장한다.
        var recreatedPolicies = searchService.findAllPolicies();
        assertThat(recreatedPolicies).hasSize(8);
        assertThat(recreatedPolicies).extracting(policy -> policy.getMetadata().get("policy_id"))
                .doesNotContain("old-policy");
        assertThat(MODEL.chat().getRequests()).hasSize(chatRequestsBefore + 8);
        assertThat(MODEL.embeddings().getRequests().size()).isGreaterThan(embeddingRequestsBefore);
    }

    @Test
    void 키워드_문자열을_목록으로_저장하고_모델_호출_없이_여러_반품_정책을_조회한다() {
        // Given: 고정 응답으로 8개 정책을 저장했다. 조회 전 모델 요청 수를 기록한다.
        int chatRequestsBefore = MODEL.chat().getRequests().size();
        int embeddingRequestsBefore = MODEL.embeddings().getRequests().size();
        PolicySearchPrinter.printStoredMetadata(indexedPolicies);

        // When: 벡터 없이 keywords 배열에서 '반품' 원소가 있는 정책을 조회한다.
        var candidates = searchService.findKeywordCandidates("반품");
        PolicySearchPrinter.printPolicies("1차: 키워드 후보", candidates);

        // Then: 4개 정책이 저장소에서 돌아오며, 공백과 중복이 정리된 목록도 보존된다.
        assertThat(indexedPolicies).hasSize(8);
        assertThat(candidates).extracting(policy -> policy.getMetadata().get("policy_id"))
                .containsExactlyElementsOf(RETURN_POLICY_IDS);
        assertThat(candidates.getFirst().getMetadata().get("keywords")).isEqualTo(List.of("반품", "신청 기한", "7일"));
        assertThat(candidates.getFirst().getMetadata().get("excerpt_keywords")).isEqualTo("반품, 신청 기한, 반품, 7일");
        assertThat(MODEL.chat().getRequests()).hasSize(chatRequestsBefore);
        assertThat(MODEL.embeddings().getRequests()).hasSize(embeddingRequestsBefore);
    }

    @Test
    void 같은_키워드_필드로_다른_주제도_조회할_수_있다() {
        // Given / When: 필드를 추가하지 않고 검색할 키워드 값만 바꾼다.
        var candidates = searchService.findKeywordCandidates("도서산간");
        PolicySearchPrinter.printPolicies("다른 키워드: 도서산간", candidates);

        // Then: keywords 배열에 해당 원소가 있는 배송 정책 한 개를 찾는다.
        assertThat(candidates).extracting(policy -> policy.getMetadata().get("policy_id"))
                .containsExactly("delivery-island");
    }

    @Test
    void 같은_topK_4로_검색하면_키워드로_제한한_검색만_반품_정책_4개를_반환한다() {
        // Given: 전체 검색에서는 배송·환불 정책이 먼저 나오도록 고정 벡터를 준비했다.
        String question = "상품이 불량이면 돌려보내는 비용은 누가 부담하나요?";
        int topK = 4;
        var returnPolicyCandidates = searchService.findKeywordCandidates("반품");

        // When: 질문과 topK는 같게 하고, 전체 정책 검색과 반품 후보 안의 검색을 각각 실행한다.
        var allPolicyResults = searchService.searchAllPolicies(question, topK);
        var keywordFilteredResults = searchService.searchWithinCandidates(returnPolicyCandidates, question, topK);
        PolicySearchPrinter.printPolicies("전체 정책에서 검색 (topK=4)", allPolicyResults);
        PolicySearchPrinter.printPolicies("반품 키워드 후보 안에서 검색 (topK=4)", keywordFilteredResults);

        // Then: 전체 검색은 4개를 반환하지만, 고정 벡터 설정 때문에 반품 정책은 하나도 없다.
        assertThat(allPolicyResults).hasSize(topK);
        assertThat(allPolicyResults).extracting(policy -> policy.getMetadata().get("policy_id"))
                .doesNotContainAnyElementsOf(RETURN_POLICY_IDS);

        // 키워드로 범위를 제한한 검색은 같은 4개를 반환하며, 모두 반품 정책이다.
        assertThat(keywordFilteredResults).hasSize(topK);
        assertThat(keywordFilteredResults).extracting(policy -> policy.getMetadata().get("policy_id"))
                .containsExactlyInAnyOrderElementsOf(RETURN_POLICY_IDS);

        // 반품 정책 중에서는 질문과 가장 가까운 '불량 상품 반품 비용'이 먼저 나온다.
        assertThat(keywordFilteredResults.getFirst().getMetadata().get("policy_id"))
                .isEqualTo("return-defect-cost");
    }

    @Test
    void 없는_키워드는_빈_후보로_끝내고_질문_임베딩을_호출하지_않는다() {
        // Given: 문서에 없는 키워드로 검색한다.
        int embeddingRequestsBefore = MODEL.embeddings().getRequests().size();

        // When: 1차 결과를 그대로 2차 검색에 넘긴다.
        var candidates = searchService.findKeywordCandidates("우주정거장");
        var foundPolicies = searchService.searchWithinCandidates(candidates, "신청 기한은?", 3);
        PolicySearchPrinter.printPolicies("없는 키워드 후보", candidates);

        // Then: 전체 검색으로 되돌아가지 않으며 모델 요청도 추가되지 않는다.
        assertThat(candidates).isEmpty();
        assertThat(foundPolicies).isEmpty();
        assertThat(MODEL.embeddings().getRequests()).hasSize(embeddingRequestsBefore);
    }
}
