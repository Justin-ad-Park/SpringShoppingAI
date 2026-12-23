package com.example.ailearning.l11mcp.lesson02_directcall;

import com.example.ailearning.l11mcp.support.McpLocalTestServers;
import com.example.ailearning.testsupport.model.OpenAiStubServer;
import com.example.ailearning.testsupport.output.TestOutput;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.config.import=", "spring.ai.mcp.server.enabled=false", "learning.mcp.max-tool-calls=4"})
class Lesson02McpDirectCallLocalModelTest {
    private static final McpLocalTestServers SERVERS = new McpLocalTestServers();
    private static final OpenAiStubServer MODEL = SERVERS.model();
    private final TestOutput output = new TestOutput();

    @Autowired
    Lesson02ShoppingMcpGateway shoppingMcpGateway;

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
    void 모델_없이_실제_MCP의_도구_목록과_배송_정책을_조회한다() {
        List<String> names = shoppingMcpGateway.listToolNames();
        JsonNode policy = shoppingMcpGateway.callTool("getShippingPolicy", Map.of());
        output.printValue("발견한 MCP 도구", names);
        output.printValue("배송 정책", policy);
        assertThat(names).contains("searchProducts", "simulateCartPricing", "getShippingPolicy", "getCart");
        assertThat(policy.path("threshold").asLong()).isEqualTo(50000);
        assertThat(policy.path("shippingFee").asLong()).isEqualTo(3000);
        assertThat(MODEL.chat().getRequests()).isEmpty();
    }

    @Test
    void 실제_MCP의_장바구니_계산_도구가_배송비와_총액을_반환한다() {
        // Map.of에 도구의 파라미터 이름과 값을 키·값 쌍으로 전달한다.
        JsonNode quote = shoppingMcpGateway.callTool("simulateCartPricing",
                Map.of(
                        "scenario", "empty",
                        "additionalProductIds", List.of("P004", "P005")));

        output.printValue("MCP 장바구니 계산 결과", quote);
        assertThat(quote.path("valid").asBoolean()).isTrue();
        assertThat(quote.path("subtotal").asLong()).isEqualTo(22400);
        assertThat(quote.path("shippingFee").asLong()).isEqualTo(3000);
        assertThat(quote.path("total").asLong()).isEqualTo(25400);
        assertThat(MODEL.chat().getRequests()).isEmpty();
    }

    @Test
    void 실제_MCP_서버의_도구_실패가_성공_결과로_변환되지_않는다() {
        RuntimeException error = catchThrowableOfType(RuntimeException.class,
                () -> shoppingMcpGateway.callTool("simulateCartPricing",
                        Map.of("scenario", "empty", "additionalProductIds", List.of("unknown"))));
        output.printValue("MCP 도구 실패", error);
        assertThat(error).isNotNull();
        assertThat(MODEL.chat().getRequests()).isEmpty();
    }
}
