package com.example.ailearning.l11mcp.lesson02_modelcall;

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

import static org.assertj.core.api.Assertions.assertThat;

/** MCP 서버는 로컬에서 실행하고 모델 응답은 실제 OpenAI에 요청한다. */
@SpringBootTest(properties = "spring.ai.mcp.server.enabled=false")
class Lesson02BasicMcpOpenAiLiveTest {
    private static final McpTestServer MCP = new McpTestServer();

    @Autowired
    Lesson02BasicMcpChatService basicMcpChatService;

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
    @Timeout(180)
    void 실제_모델에_제공_Provider의_MCP_도구를_연결한다() {
        String answer = basicMcpChatService.ask("이 쇼핑몰의 기본 배송비를 알려주세요.");
        System.out.printf("Provider로 연결한 답변: %s%n", answer);
        assertThat(answer).isNotBlank();
    }
}
