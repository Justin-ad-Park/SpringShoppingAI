package com.example.ailearning.l11mcp.lesson04_agent;

import com.example.ailearning.l11mcp.support.McpHttpLocalModelTestSupport;
import com.example.ailearning.l11mcp.support.McpLocalTestServers;
import com.example.ailearning.testsupport.model.OpenAiStubServer;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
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
class Lesson04McpAgentLocalModelTest extends McpHttpLocalModelTestSupport {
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
    void Agent가_선택한_원격_도구의_결과가_다음_모델_입력에_포함된다() throws Exception {
        MODEL
                .chat()
                .setResponseFunction(request -> createShoppingToolSequenceResponse(request, 30000, false));
        JsonNode result = post("agent", "15000원 이하 음료 모두 한 개씩, 총액 알려줘");
        assertThat(result.path("status").asString()).isEqualTo("ANSWERED");
        assertThat(result.at("/toolCalls/1/result/total").asLong()).isEqualTo(25400);
        assertThat(MODEL.chat().getRequests()).hasSize(3);
        String tools = MODEL.chat().getRequests().getFirst().path("tools").toString();
        assertThat(tools).contains("searchProducts", "simulateCartPricing").doesNotContain("getPoints", "getCoupons");
        assertThat(MODEL.chat().getRequests().getLast().path("messages").toString()).contains("25400", "tool");
    }

    @Test
    void 인사는_도구를_생략하고_반복_호출은_상한에서_중단한다() throws Exception {
        MODEL
                .chat()
                .setResponseText("안녕하세요!");
        assertThat(post("agent", "안녕").path("toolCalls").isEmpty()).isTrue();
        MODEL
                .chat()
                .setResponseFunction(request -> createAssistantToolCallMessage("repeat", "searchProducts",
                "{\"query\":{\"category\":\"음료\",\"maxPrice\":15000}}"));
        HttpResponse<String> response = request("agent", "계속 검색");
        assertThat(response.statusCode()).isEqualTo(500);
        assertThat(MODEL.chat().getRequests()).hasSize(6);
    }

    @Test
    void 공백_질문은_모델_호출_전에_거부한다() throws Exception {
        HttpResponse<String> response = request("agent", "   ");
        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(MODEL.chat().getRequests()).isEmpty();
    }
}
