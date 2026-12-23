package com.example.ailearning.l11mcp.lesson02_modelcall;

import com.example.ailearning.l11mcp.support.McpLocalTestServers;
import com.example.ailearning.testsupport.model.OpenAiStubServer;
import com.example.ailearning.testsupport.output.TestOutput;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static com.example.ailearning.testsupport.model.OpenAiChatStub.createAssistantTextMessage;
import static com.example.ailearning.testsupport.model.OpenAiChatStub.createAssistantToolCallMessage;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.config.import=", "spring.ai.mcp.server.enabled=false", "learning.mcp.max-tool-calls=4"})
class Lesson02BasicMcpLocalModelTest {
    private static final McpLocalTestServers SERVERS = new McpLocalTestServers();
    private static final OpenAiStubServer MODEL = SERVERS.model();
    private final TestOutput output = new TestOutput();

    @Autowired
    Lesson02BasicMcpChatService basicService;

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
    void 제공_Provider만으로_원격_도구_결과를_모델에_전달한다() {
        String policyTool = java.util.Arrays.stream(basicService.availableTools())
                .map(callback -> callback.getToolDefinition().name())
                .filter(name -> name.endsWith("getShippingPolicy"))
                .findFirst()
                .orElseThrow();
        MODEL
                .chat()
                .setResponseSequence(
                createAssistantToolCallMessage("policy-1", policyTool, "{}"),
                createAssistantTextMessage("기본 배송비는 3000원입니다."));
        String answer = basicService.ask("기본 배송비가 얼마인가요?");
        output.printValue("Provider 도구 이름", policyTool);
        output.printValue("배송비 답변", answer);
        assertThat(answer).contains("3000");
        assertThat(MODEL.chat().getRequests()).hasSize(2);
        assertThat(MODEL.chat().getRequests().getLast().path("messages").toString()).contains("3000");
    }
}
