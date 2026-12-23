package com.example.ailearning.l11mcp.lesson05_hybrid;

import com.example.ailearning.l11mcp.support.McpHttpLocalModelTestSupport;
import com.example.ailearning.l11mcp.support.McpLocalTestServers;
import com.example.ailearning.testsupport.model.OpenAiStubServer;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;

import static com.example.ailearning.l11mcp.support.McpShoppingScenario.createShoppingToolSequenceResponse;
import static com.example.ailearning.testsupport.model.OpenAiChatStub.createAssistantTextMessage;
import static com.example.ailearning.testsupport.model.OpenAiChatStub.createAssistantToolCallMessage;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.config.import=", "spring.ai.mcp.server.enabled=false", "learning.mcp.max-tool-calls=4"})
class Lesson05McpHybridLocalModelTest extends McpHttpLocalModelTestSupport {
    private static final McpLocalTestServers SERVERS = new McpLocalTestServers();
    private static final OpenAiStubServer MODEL = SERVERS.model();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        SERVERS.registerProperties(registry);
    }

    @BeforeEach
    void 테스트_준비(TestInfo testInfo) {
        SERVERS.prepare(testInfo);
    }

    @AfterAll
    static void 서버_종료() {
        SERVERS.close();
    }

    @Test
    void Hybrid는_검색_조건을_고정하고_잘못된_답변_대신_실제_총액을_사용한다() throws Exception {
        // Given: 모델이 검색 가격을 넓히고 최종 금액도 잘못 말한다.
        MODEL
                .chat()
                .setResponseFunction(request -> createShoppingToolSequenceResponse(request, 30000, false));
        JsonNode result = post("hybrid", "음료 15000원 이하 모두, 배송비 포함 3만원 이내");
        assertThat(result.path("status").asString()).isEqualTo("VERIFIED");
        assertThat(result.at("/toolCalls/0/arguments/query/maxPrice").asInt()).isEqualTo(15000);
        assertThat(result.path("answer").asString()).contains("25400").doesNotContain("1원");
        assertThat(MODEL.chat().getRequests()).hasSize(4);
    }

    @Test
    void Hybrid는_상품의_일부만_계산하는_요청을_거부한다() throws Exception {
        MODEL
                .chat()
                .setResponseFunction(request -> createShoppingToolSequenceResponse(request, 30000, true));
        HttpResponse<String> response = request("hybrid", "음료 15000원 이하 모두 구매");
        assertThat(response.statusCode()).isEqualTo(500);
        assertThat(MODEL.chat().getRequests()).hasSize(3);
    }

    @Test
    void Hybrid는_실제_장바구니_총액으로_예산을_검증한다() throws Exception {
        MODEL
                .chat()
                .setResponseFunction(request -> createShoppingToolSequenceResponse(request, 20000, false));
        JsonNode result = post("hybrid", "음료 15000원 이하 모두, 총예산 2만원");
        assertThat(result.path("status").asString()).isEqualTo("OVER_BUDGET");
        assertThat(result.path("answer").asString()).contains("25400");
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void Hybrid는_빈_검색_뒤_계산_여부와_무관하게_결과_없음을_반환한다(boolean calculateEmptyCart) throws Exception {
        // 실제 MCP 검색은 빈 배열을 반환한다. 모델은 계산을 생략하거나 빈 장바구니를 계산한다.
        MODEL
                .chat()
                .setResponseFunction(request -> {
            if (request.path("messages").toString().contains("TASK:MCP_EXTRACT")) {
                return createAssistantTextMessage("{\"category\":\"음료\",\"maxPrice\":1,\"totalBudget\":30000}");
            }
            long results = java.util.stream.StreamSupport
                    .stream(request.path("messages").spliterator(), false)
                    .filter(message -> message.path("role").asString().equals("tool"))
                    .count();
            if (results == 0) {
                return createAssistantToolCallMessage("search", "searchProducts", "{\"query\":{\"category\":\"음료\",\"maxPrice\":1}}");
            }
            if (results == 1 && calculateEmptyCart) {
                return createAssistantToolCallMessage("quote", "simulateCartPricing", "{\"scenario\":\"empty\",\"additionalProductIds\":[]}");
            }
            return createAssistantTextMessage("총액은 0원입니다.");
        });

        JsonNode result = post("hybrid", "1원 이하 음료 모두 구매");

        assertThat(result.path("status").asString()).isEqualTo("NO_RESULTS");
        assertThat(result.path("answer").asString()).doesNotContain("0원");
        assertThat(result.path("toolCalls").size()).isEqualTo(calculateEmptyCart ? 2 : 1);
        assertThat(result.at("/toolCalls/0/result").isEmpty()).isTrue();
    }

    @Test
    void 모델이_계산을_생략하면_Hybrid는_검증_완료로_표시하지_않는다() throws Exception {
        MODEL
                .chat()
                .setResponseFunction(request -> request.path("messages").toString().contains("TASK:MCP_EXTRACT")
                        ? createAssistantTextMessage("{\"category\":\"음료\",\"maxPrice\":15000,\"totalBudget\":30000}")
                        : createAssistantTextMessage("계산 없이 답하겠습니다."));
        JsonNode result = post("hybrid", "음료 15000원 이하 모두 구매");
        assertThat(result.path("status").asString()).isEqualTo("UNVERIFIED");
        assertThat(result.path("toolCalls").isEmpty()).isTrue();
    }
}
