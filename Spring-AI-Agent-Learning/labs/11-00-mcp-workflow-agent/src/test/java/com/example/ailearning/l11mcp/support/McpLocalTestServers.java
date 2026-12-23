package com.example.ailearning.l11mcp.support;

import com.example.ailearning.testsupport.model.OpenAiStubServer;
import com.example.ailearning.testsupport.output.TestNamePrinter;
import org.junit.jupiter.api.TestInfo;
import org.springframework.test.context.DynamicPropertyRegistry;

/** 로컬 모델 대역과 실제 MCP 서버를 각 테스트 클래스에서 함께 준비한다. */
public final class McpLocalTestServers implements AutoCloseable {
    private final McpTestServer mcpServer = new McpTestServer();
    private final OpenAiStubServer modelServer = new OpenAiStubServer();

    public OpenAiStubServer model() {
        return modelServer;
    }

    public void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.ai.openai.api-key", () -> "local-test-key");
        registry.add("spring.ai.openai.chat.options.model", () -> "learning-model");
        registry.add("spring.ai.openai.base-url", modelServer::getBaseUrl);
        mcpServer.registerClientUrl(registry);
    }

    public void prepare(TestInfo testInfo) {
        TestNamePrinter.printTestName(testInfo);
        modelServer
                .chat()
                .resetResponsesAndRequests();
    }

    @Override
    public void close() {
        try {
            modelServer.close();
        } finally {
            mcpServer.close();
        }
    }
}
