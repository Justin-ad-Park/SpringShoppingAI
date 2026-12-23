package com.example.ailearning.l11mcp.lesson05_hybrid;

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
class Lesson05McpHybridOpenAiLiveTest {
    private static final McpTestServer MCP = new McpTestServer();

    @Autowired
    Lesson05McpHybridService hybridService;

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
    void 실제_OpenAI의_도구_선택_후_Java가_총예산을_검증한다() {
        McpRunResult result = hybridService.run(QUESTION);
        System.out.println(result);
        assertThat(result.status()).isEqualTo("VERIFIED");
        assertThat(result.answer()).contains("25400");
    }
}
