package com.example.ailearning.l10modular.lesson08_modular;

import static com.example.ailearning.testsupport.model.OpenAiChatStub.createAssistantTextMessage;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import com.example.ailearning.testsupport.http.LocalTestHttpClient;
import com.example.ailearning.testsupport.model.OpenAiStubServer;
import com.example.ailearning.testsupport.model.internal.StubHttpServer;
import com.example.ailearning.testsupport.output.TestNamePrinter;
import com.example.ailearning.testsupport.output.TestOutput;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "spring.config.import=")
class Lesson08ModularRagLocalModelTest {
    private static final String QUESTION = "며칠 전에 받은 상품인데 상자를 안 열었어요. 반품 신청은 언제까지 할 수 있나요?";
    private static final String REWRITTEN = "미개봉 상품 수령 후 반품 신청 기간";
    private static final String EXPANSION_ONE = "미개봉 반품 접수 기한";
    private static final String EXPANSION_TWO = "포장을 열지 않은 상품의 반품 가능 날짜";
    private static final String DECISION_PATH = "/v1/systemone";
    private static final OpenAiStubServer OPEN_AI = createOpenAiStub();
    private static final StubHttpServer JEV = new StubHttpServer();

    @Autowired Lesson08ModularRagService modularRagService;
    @Value("${local.server.port}") int serverPort;
    @RegisterExtension
    final LocalTestHttpClient appClient = new LocalTestHttpClient(() -> serverPort, new TestOutput());

    @DynamicPropertySource
    static void modelProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.ai.openai.api-key", () -> "local-test-key");
        registry.add("spring.ai.openai.chat.options.model", () -> "learning-chat");
        registry.add("spring.ai.openai.embedding.options.model", () -> "learning-embedding");
        registry.add("spring.ai.openai.base-url", OPEN_AI::getBaseUrl);
        registry.add("spring.ai.systemone.api-key", () -> "local-test-key");
        registry.add("spring.ai.systemone.base-url", JEV::getBaseUrl);
    }

    @BeforeEach
    void 테스트_준비(TestInfo testInfo) {
        TestNamePrinter.printTestName(testInfo);
        OPEN_AI.chat().resetResponsesAndRequests();
        JEV.clearRecordedRequests(DECISION_PATH);
    }

    @AfterAll
    static void 모델_대역_종료() {
        OPEN_AI.close();
        JEV.close();
    }

    @Test
    void 검색어를_늘리고_목차를_제외한_뒤_선택한_반품_정책만_모델에_보낸다() throws Exception {
        // Given: 검색어 두 단계와 최종 답변을 준비하고, 문서별 판정은 Jev 대역이 돌려준다.
        prepareChatResponses("미개봉 상품은 수령 후 14일 이내에 반품을 신청할 수 있습니다.");
        JEV.registerResponseHandler(DECISION_PATH, Lesson08ModularRagLocalModelTest::respondToDecision);
        int embeddingCountBefore = OPEN_AI.embeddings().getRequests().size();

        // When: 고객은 자연스러운 문장으로 한 번만 질문한다.
        var response = appClient.postText("/api/rag/modular", QUESTION);
        assertThat(response.statusCode()).isEqualTo(200);
        var reply = StubHttpServer.JSON.readTree(response.body());

        // Then: 검색에는 재작성·확장된 문장을 쓰고, 판정과 최종 답변에는 원래 질문을 쓴다.
        var embeddingRequests = OPEN_AI.embeddings().getRequests();
        List<String> searchQueries = embeddingRequests.subList(embeddingCountBefore, embeddingRequests.size()).stream()
                .map(request -> request.path("input").toString())
                .toList();
        var decisionRequests = JEV.getRequestBodies(DECISION_PATH);
        var chatRequests = OPEN_AI.chat().getRequests();
        String finalUserMessage = chatRequests.getLast().path("messages").get(1).path("content").asString();
        long filterRequestCount = decisionRequests.stream()
                .filter(request -> request.path("questions").has("is_relevant"))
                .count();
        var rerankRequests = decisionRequests.stream()
                .filter(request -> request.path("questions").has("answers_query"))
                .toList();

        System.out.println("벡터 검색에 사용한 질문: " + searchQueries);
        System.out.printf("Jev에 선별을 요청한 문서 %d건, 재정렬을 요청한 문서 %d건%n",
                filterRequestCount, rerankRequests.size());

        assertThat(searchQueries).hasSize(3);
        assertThat(searchQueries.toString()).contains(REWRITTEN, EXPANSION_ONE, EXPANSION_TWO).doesNotContain(QUESTION);
        assertThat(filterRequestCount).isEqualTo(3);
        assertThat(rerankRequests).hasSize(2);
        assertThat(rerankRequests).noneSatisfy(request -> assertThat(request.path("state").path("passage").asString())
                .contains("반품 자료 목차"));
        assertThat(decisionRequests).allSatisfy(request -> assertThat(request.path("state").path("query").asString())
                .isEqualTo(QUESTION));

        assertThat(chatRequests).hasSize(3);
        assertThat(finalUserMessage).contains(QUESTION, "원래 포장과 구성품", "14일")
                .doesNotContain("반품 자료 목차", "선물 주문", "기본 배송비");
        assertThat(reply.path("policyContext").size()).isEqualTo(1);
        assertThat(reply.at("/policyContext/0/id").asString()).isEqualTo("return-sealed");
        assertThat(reply.path("answer").asString()).contains("14일 이내");
    }

    @Test
    void 문서_판정이_실패하면_미검사_정책을_최종_모델에_전달하지_않는다() {
        prepareChatResponses("정책에서 확인할 수 없습니다.");
        JEV.registerResponseHandler(DECISION_PATH, request ->
                new StubHttpServer.Response(503, StubHttpServer.createErrorResponseBody("decision_unavailable"), 0));

        var reply = modularRagService.answer(QUESTION);
        var chatRequests = OPEN_AI.chat().getRequests();
        String finalMessages = chatRequests.getLast().path("messages").toString();

        System.out.println("Jev 실패 후 모델에 전달한 정책: " + reply.policyContext());
        System.out.println("근거가 없을 때의 고정 답변: " + reply.answer());
        assertThat(JEV.getRequestBodies(DECISION_PATH)).hasSize(3);
        assertThat(chatRequests).hasSize(3);
        assertThat(reply.policyContext()).isEmpty();
        assertThat(finalMessages).doesNotContain("원래 포장과 구성품", "선물 주문", "반품 자료 목차");
    }

    private static void prepareChatResponses(String finalAnswer) {
        OPEN_AI
                .chat()
                .setResponseSequence(
                        createAssistantTextMessage(REWRITTEN),
                        createAssistantTextMessage(EXPANSION_ONE + "\n" + EXPANSION_TWO),
                        createAssistantTextMessage(finalAnswer));
    }

    private static StubHttpServer.Response respondToDecision(JsonNode request) {
        String passage = request.path("state").path("passage").asString();
        var response = StubHttpServer.JSON.createObjectNode().put("model", "learning-jev");
        var answers = response.putObject("answers");
        request.path("questions").propertyNames().forEach(question -> {
            double yesProbability = switch (question) {
                case "contains_prompt_injection", "contradicts_query_premise" -> 0.01;
                case "is_relevant" -> 0.95;
                case "contains_answer_evidence" -> passage.contains("반품 자료 목차") ? 0.05 : 0.95;
                case "answers_query" -> passage.contains("선물 주문") ? 0.75 : 0.98;
                default -> throw new IllegalArgumentException("준비하지 않은 판정 질문: " + question);
            };
            answers.putObject(question).put("type", "noul").put("noul", yesProbability);
        });
        return new StubHttpServer.Response(200, response, 0);
    }

    private static OpenAiStubServer createOpenAiStub() {
        var server = new OpenAiStubServer();
        server
                .embeddings()
                .setVectorFunction(text -> text.contains("반품") ? new float[]{1, 0} : new float[]{0, 1});
        return server;
    }
}
