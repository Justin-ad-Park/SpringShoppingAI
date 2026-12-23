package com.example.ailearning.l11mcp.lesson04_agent;

import com.example.ailearning.l11mcp.McpRunResult;
import com.example.ailearning.l11mcp.support.McpTestServer;
import com.example.ailearning.testsupport.output.TestNamePrinter;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static com.example.ailearning.l11mcp.support.McpShoppingScenario.QUESTION;
import static org.assertj.core.api.Assertions.assertThat;

/** MCP 서버는 로컬에서 실행하고 모델 응답은 실제 OpenAI에 요청한다. */
@SpringBootTest(properties = "spring.ai.mcp.server.enabled=false")
class Lesson04McpAgentOpenAiLiveTest {
    private static final McpTestServer MCP = new McpTestServer();

    @Autowired
    Lesson04McpAgentService agentService;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        MCP.registerClientUrl(registry);
    }

    @BeforeEach
    void 테스트_이름_출력(TestInfo testInfo) {
        TestNamePrinter.printTestName(testInfo);
    }

    @AfterAll
    static void 서버_종료() {
        MCP.close();
    }

    @Test
    @Timeout(120)
    void 실제_OpenAI가_MCP_검색과_계산_도구를_선택한다() {
        McpRunResult result = agentService.run(QUESTION);
        System.out.println(result);
        assertThat(result.answer()).isNotBlank();
        assertThat(result.toolCalls()).extracting(McpRunResult.ToolCall::name).contains("searchProducts", "simulateCartPricing");
        // 모델이 계산 후 재검색할 수도 있으므로 마지막 호출의 종류를 가정하지 않습니다.
        assertThat(result.toolCalls())
                .filteredOn(call -> call.name().equals("simulateCartPricing"))
                .anySatisfy(call -> assertThat(call.result().path("total").asLong()).isEqualTo(25400));
    }
}
