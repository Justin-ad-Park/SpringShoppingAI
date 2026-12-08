package com.example.ailearning.l10evidence.lesson03_answer;

import static com.example.ailearning.testsupport.model.OpenAiChatStub.createAssistantTextMessage;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.ailearning.l10evidence.lesson02_retrieval.PolicyPassage;
import com.example.ailearning.l10evidence.support.JevHttpLoggingConfiguration;
import com.example.ailearning.l10evidence.support.PolicyDecisionStub;
import com.example.ailearning.l10evidence.support.PolicyEvidencePrinter;
import com.example.ailearning.testsupport.http.LocalTestHttpClient;
import com.example.ailearning.testsupport.model.OpenAiStubServer;
import com.example.ailearning.testsupport.output.TestNamePrinter;
import com.example.ailearning.testsupport.output.TestOutput;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "spring.config.import=")
@Import(JevHttpLoggingConfiguration.class)
class Lesson03PolicyEvidenceLocalModelTest {
    private static final OpenAiStubServer OPEN_AI = createOpenAiStub();
    private static final PolicyDecisionStub DECISIONS = new PolicyDecisionStub();
    private static final String QUESTION = "불량 상품을 돌려보낼 때 배송비는 누가 내나요?";

    @Autowired Lesson03PolicyRagService ragService;
    @Value("${local.server.port}") int serverPort;
    @RegisterExtension
    final LocalTestHttpClient appClient = new LocalTestHttpClient(() -> serverPort, new TestOutput());

    @DynamicPropertySource
    static void modelAddresses(DynamicPropertyRegistry registry) {
        registry.add("spring.ai.openai.base-url", OPEN_AI::getBaseUrl);
        registry.add("spring.ai.systemone.base-url", DECISIONS::getBaseUrl);
    }

    @BeforeEach
    void 테스트_준비(TestInfo testInfo) {
        TestNamePrinter.printTestName(testInfo);
        OPEN_AI.chat().resetResponsesAndRequests();
        DECISIONS.respondWithScores(Map.of("불량 상품 반품 배송비", 0.98));
    }

    @AfterAll
    static void 모델_대역_종료() {
        OPEN_AI.close();
        DECISIONS.close();
    }

    @Test
    void 반품_기한이_먼저_검색돼도_배송비_근거를_선정해_답변_모델에_보낸다() {
        // Given: 유사도는 기한 정책이 높고, 판단 점수는 불량 배송비 정책이 높게 고정한다.
        OPEN_AI.chat().setResponseText("""
                {"status":"ANSWERED","answer":"불량 상품의 반품 배송비는 판매자가 부담합니다.",
                 "sourceIds":["return-defect-cost"]}
                """);

        // When: 고객 질문으로 검색·재정렬·답변 생성을 한 번에 실행한다.
        var result = ragService.answer(QUESTION);
        PolicyEvidencePrinter.print(result);

        // Then: 최초 1위와 최종 근거가 다르고, 답변 모델에는 최종 근거만 전달된다.
        assertThat(result.evidence().candidates().getFirst().id()).isEqualTo("return-deadline");
        assertThat(result.evidence().selectedPolicies()).extracting(PolicyPassage::id)
                .containsExactly("return-defect-cost");
        assertThat(result.evidence().candidates().getFirst().similarityScore())
                .isGreaterThan(result.evidence().selectedPolicies().getFirst().similarityScore());
        assertThat(DECISIONS.requests()).hasSize(14).allSatisfy(request ->
                assertThat(request.at("/state/query").asString()).isEqualTo(QUESTION));
        assertThat(finalChatMessages()).contains("판매자가 전액 부담", "단순 변심에는")
                .doesNotContain("수령 후 14일", "할인 쿠폰 한 장");
        assertThat(result.reply().status()).isEqualTo(AnswerStatus.ANSWERED);
        assertThat(result.reply().sources()).extracting(PolicyPassage::id).containsExactly("return-defect-cost");
        assertThat(OPEN_AI.chat().getRequests()).hasSize(1);
    }

    @Test
    void 배송비와_환불_기간을_함께_물으면_두_정책을_모두_근거로_전달한다() {
        // Given: 복합 질문의 각 항목을 설명하는 두 문서에 높은 점수를 준다.
        DECISIONS.respondWithScores(Map.of("불량 상품 반품 배송비", 0.98, "카드 결제 반품 환불 기간", 0.96));
        OPEN_AI.chat().setResponseText("""
                {"status":"ANSWERED","answer":"배송비는 판매자 부담이며 검수는 영업일 3일 이내입니다.",
                 "sourceIds":["return-defect-cost","refund-card-period"]}
                """);

        var result = ragService.answer("불량 상품 반품 배송비와 카드 환불 기간을 알려 주세요.");
        PolicyEvidencePrinter.print(result);

        assertThat(result.evidence().selectedPolicies()).extracting(PolicyPassage::id)
                .containsExactly("return-defect-cost", "refund-card-period");
        assertThat(finalChatMessages()).contains("판매자가 전액 부담", "영업일 3일", "최대 5일");
        assertThat(result.reply().sources()).hasSize(2);
    }

    @Test
    void 후속_질문은_이전_대상과_조건을_보완한_질문으로_검색하고_답한다() {
        String standaloneQuestion = "불량 상품의 반품 배송비는 누가 부담하나요?";
        OPEN_AI.chat().setResponseSequence(
                createAssistantTextMessage(standaloneQuestion),
                createAssistantTextMessage("""
                        {"status":"ANSWERED","answer":"불량 상품은 판매자가 반품 배송비를 부담합니다.",
                         "sourceIds":["return-defect-cost"]}
                        """));
        var request = new PolicyQuestion("그럼 배송비는요?", List.of(new PolicyQuestion.PreviousTurn(
                "받은 상품이 불량이라 반품하고 싶어요.", "불량 반품의 비용 정책을 확인해 드릴게요.")));

        var result = ragService.answer(request);
        PolicyEvidencePrinter.print(result);

        assertThat(result.evidence().searchQuestion()).isEqualTo(standaloneQuestion);
        assertThat(OPEN_AI.chat().getRequests()).hasSize(2);
        assertThat(OPEN_AI.chat().getRequests().getFirst().toString()).contains("그럼 배송비는요", "불량이라");
        assertThat(DECISIONS.requests()).allSatisfy(decision ->
                assertThat(decision.at("/state/query").asString()).isEqualTo(standaloneQuestion));
        assertThat(finalChatMessages()).contains(standaloneQuestion);
    }

    @Test
    void 모든_후보가_낮은_점수면_답변_모델을_호출하지_않는다() {
        DECISIONS.respondWithScores(Map.of());

        var result = ragService.answer("매장 방문 수선 서비스를 제공하나요?");
        PolicyEvidencePrinter.print(result);

        assertThat(result.evidence().candidates()).isNotEmpty();
        assertThat(result.evidence().selectedPolicies()).isEmpty();
        assertThat(result.reply().status()).isEqualTo(AnswerStatus.NO_EVIDENCE);
        assertThat(OPEN_AI.chat().getRequests()).isEmpty();
    }

    @Test
    void 판단모델_실패를_근거_없음으로_바꾸지_않는다() {
        DECISIONS.failRequests();

        assertThatThrownBy(() -> ragService.answer(QUESTION))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("평가를 완료하지 못했습니다");
        assertThat(OPEN_AI.chat().getRequests()).isEmpty();
    }

    @Test
    void 답변에_제공하지_않은_출처가_있으면_고객에게_생성_답변을_보내지_않는다() {
        OPEN_AI.chat().setResponseText("""
                {"status":"ANSWERED","answer":"근거 없는 쿠폰 약속","sourceIds":["coupon-restore"]}
                """);

        var result = ragService.answer(QUESTION);

        assertThat(result.reply().status()).isEqualTo(AnswerStatus.INVALID_CITATION);
        assertThat(result.reply().answer()).doesNotContain("쿠폰 약속");
    }

    @Test
    void 반품_사유가_필요하면_모델의_확인_질문을_반환한다() {
        DECISIONS.respondWithScores(Map.of("불량 상품 반품 배송비", 0.97, "단순 변심 반품 배송비", 0.96));
        OPEN_AI.chat().setResponseText("""
                {"status":"NEEDS_INFORMATION","answer":"상품 하자로 반품하시나요, 단순 변심인가요?",
                 "sourceIds":["return-defect-cost","return-change-cost"]}
                """);

        var result = ragService.answer("반품 배송비는 제가 내야 하나요?");
        PolicyEvidencePrinter.print(result);

        assertThat(result.reply().status()).isEqualTo(AnswerStatus.NEEDS_INFORMATION);
        assertThat(result.reply().answer()).contains("상품 하자", "단순 변심");
        assertThat(result.reply().sources()).hasSize(2);
    }

    @Test
    void HTTP_요청의_질문으로_답변과_출처를_받는다() throws Exception {
        OPEN_AI.chat().setResponseText("""
                {"status":"ANSWERED","answer":"불량 상품의 배송비는 판매자가 부담합니다.",
                 "sourceIds":["return-defect-cost"]}
                """);

        var response = appClient.postJson("/api/rag/evidence", "{\"question\":\"" + QUESTION + "\"}");
        var body = OpenAiStubServer.JSON.readTree(response.body());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(body.at("/reply/status").asString()).isEqualTo("ANSWERED");
        assertThat(body.at("/reply/sources/0/sourcePath").asString()).isEqualTo("반품 정책 > 불량 상품 반품 배송비");
    }

    @Test
    void 빈_질문은_모델을_호출하기_전에_HTTP_400으로_거부한다() throws Exception {
        var response = appClient.postJson("/api/rag/evidence", "{\"question\":\" \"}");

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(DECISIONS.requests()).isEmpty();
        assertThat(OPEN_AI.chat().getRequests()).isEmpty();
    }

    private String finalChatMessages() {
        return OPEN_AI.chat().getRequests().getLast().path("messages").toString();
    }

    private static OpenAiStubServer createOpenAiStub() {
        var server = new OpenAiStubServer();
        server.embeddings().setVectorFunction(text -> {
            // 질문은 [1,0], 기한은 정확히 같은 방향, 비용 문서는 조금 다른 방향으로 고정한다.
            // Document 임베딩 입력에는 본문 앞에 메타데이터가 붙을 수 있으므로 포함 여부로 구분한다.
            if (text.contains("제목: 미사용 상품 반품 신청 기한")) return new float[]{1, 0};
            if (text.contains("제목: 불량 상품 반품 배송비")) return new float[]{0.9f, 0.1f};
            if (text.contains("제목:")) return new float[]{0.6f, 0.4f};
            return new float[]{1, 0};
        });
        return server;
    }
}
