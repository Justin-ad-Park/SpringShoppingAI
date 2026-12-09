package com.example.ailearning.l10evidence.lesson05_followup;

import static com.example.ailearning.testsupport.model.OpenAiChatStub.createAssistantTextMessage;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.ailearning.l10evidence.lesson03_answer.Lesson03PolicyRagService;
import com.example.ailearning.l10evidence.lesson03_answer.PolicyQuestion;
import com.example.ailearning.l10evidence.support.JevHttpLoggingConfiguration;
import com.example.ailearning.l10evidence.support.PolicyDecisionStub;
import com.example.ailearning.l10evidence.support.PolicyEvidencePrinter;
import com.example.ailearning.testsupport.model.OpenAiStubServer;
import com.example.ailearning.testsupport.output.TestNamePrinter;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = "spring.config.import=")
@Import(JevHttpLoggingConfiguration.class)
class Lesson05FollowUpQuestionLocalModelTest {
    private static final OpenAiStubServer OPEN_AI = new OpenAiStubServer();
    private static final PolicyDecisionStub DECISIONS = new PolicyDecisionStub();

    @Autowired Lesson03PolicyRagService ragService;

    @DynamicPropertySource
    static void modelAddresses(DynamicPropertyRegistry registry) {
        // 검색 순위는 이 테스트의 대상이 아니므로 모든 입력에 같은 벡터를 돌려준다.
        OPEN_AI.embeddings().setVectorFunction(text -> new float[]{1, 0});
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
        System.out.println("고객이 보낸 후속 질문: " + request.question());
        PolicyEvidencePrinter.print(result);
        System.out.println("채팅 모델 요청 수: " + OPEN_AI.chat().getRequests().size());

        assertThat(result.evidence().searchQuestion()).isEqualTo(standaloneQuestion);
        assertThat(OPEN_AI.embeddings().getRequests().getLast().path("input").toString()).contains(standaloneQuestion);
        var chatRequests = OPEN_AI.chat().getRequests();
        assertThat(chatRequests).hasSize(2);
        // 질문 보완 요청은 사용자 메시지 하나로 이전 대화와 현재 질문을 함께 보낸다.
        String rewriteUserMessage = chatRequests.getFirst().at("/messages/0/content").asString();
        String finalUserMessage = chatRequests.getLast().at("/messages/1/content").asString();
        System.out.println("첫 번째 채팅 요청 (질문 보완):\n" + rewriteUserMessage);
        System.out.println("두 번째 채팅 요청 (답변 생성):\n" + finalUserMessage);
        assertThat(rewriteUserMessage).contains("그럼 배송비는요?", "받은 상품이 불량이라 반품하고 싶어요.",
                "불량 반품의 비용 정책을 확인해 드릴게요.");
        assertThat(DECISIONS.requests()).isNotEmpty().allSatisfy(decision ->
                assertThat(decision.at("/state/query").asString()).isEqualTo(standaloneQuestion));
        assertThat(finalUserMessage).contains(standaloneQuestion, "[return-defect-cost]");
    }
}
