package com.example.ailearning.l11mcp.lesson03_workflow;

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
class Lesson03McpWorkflowOpenAiLiveTest {
    private static final McpTestServer MCP = new McpTestServer();

    @Autowired
    Lesson03McpWorkflowService workflowService;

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
    void 실제_OpenAI로_조건을_추출하고_Workflow가_MCP를_호출한다() {
        McpRunResult result = workflowService.run(QUESTION);
        System.out.println(result);
        assertThat(result.status()).isEqualTo("COMPLETED");
        assertThat(result.toolCalls()).hasSize(2);
        assertThat(result.toolCalls().getLast().result().path("total").asLong()).isEqualTo(25400);
    }
}
