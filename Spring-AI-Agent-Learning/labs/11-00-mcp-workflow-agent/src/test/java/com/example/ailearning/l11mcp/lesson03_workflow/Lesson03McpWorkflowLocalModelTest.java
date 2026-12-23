package com.example.ailearning.l11mcp.lesson03_workflow;

import com.example.ailearning.l11mcp.support.McpHttpLocalModelTestSupport;
import com.example.ailearning.l11mcp.support.McpLocalTestServers;
import com.example.ailearning.testsupport.model.OpenAiStubServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;

import static com.example.ailearning.l11mcp.support.McpShoppingScenario.createShoppingToolSequenceResponse;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.config.import=", "spring.ai.mcp.server.enabled=false", "learning.mcp.max-tool-calls=4"})
class Lesson03McpWorkflowLocalModelTest extends McpHttpLocalModelTestSupport {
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
    void Workflow는_검색된_두_상품의_ID를_모두_계산에_전달한다() throws Exception {
        // Given: 모델은 사용자 질문에서 검색 조건만 추출한다.
        MODEL
                .chat()
                .setResponseText("{\"category\":\"음료\",\"maxPrice\":15000,\"totalBudget\":30000}");
        // When: Java가 검색 다음 계산을 실행한다.
        JsonNode result = post("workflow", "음료 15000원 이하 모두 구매, 배송비 포함 3만원 이내");
        // Then: MCP 결과와 다음 도구에 전달한 ID 전체를 확인한다.
        assertThat(result.path("status").asString()).isEqualTo("COMPLETED");
        assertThat(result.path("toolCalls").size()).isEqualTo(2);
        assertThat(result.at("/toolCalls/0/name").asString()).isEqualTo("searchProducts");
        assertThat(result.at("/toolCalls/1/arguments/additionalProductIds").toString()).isEqualTo("[\"P004\",\"P005\"]");
        assertThat(result.at("/toolCalls/1/result/total").asLong()).isEqualTo(25400);
        assertThat(MODEL.chat().getRequests()).hasSize(1);
        assertThat(MODEL.chat().getRequests().getFirst().path("tools").isMissingNode()).isTrue();
    }

    @Test
    void 검색_조건이_부족하거나_상품이_없으면_후속_호출을_생략한다() throws Exception {
        MODEL
                .chat()
                .setResponseText("{\"category\":null,\"maxPrice\":null,\"totalBudget\":null}");
        assertThat(post("workflow", "추천해줘").path("status").asString()).isEqualTo("NEEDS_INPUT");
        MODEL
                .chat()
                .setResponseText("{\"category\":\"음료\",\"maxPrice\":1,\"totalBudget\":null}");
        JsonNode result = post("workflow", "1원 이하 음료");
        assertThat(result.path("status").asString()).isEqualTo("NO_RESULTS");
        assertThat(result.path("toolCalls").size()).isEqualTo(1);
    }
}
