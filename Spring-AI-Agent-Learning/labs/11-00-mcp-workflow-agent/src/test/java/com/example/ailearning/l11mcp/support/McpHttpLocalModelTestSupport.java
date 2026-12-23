package com.example.ailearning.l11mcp.support;

import com.example.ailearning.testsupport.http.LocalTestHttpClient;
import com.example.ailearning.testsupport.model.OpenAiStubServer;
import com.example.ailearning.testsupport.output.TestOutput;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Value;
import tools.jackson.databind.JsonNode;

import static org.assertj.core.api.Assertions.assertThat;

/** 학습 앱의 HTTP 응답을 출력하고 성공한 응답의 JSON을 읽는다. */
public abstract class McpHttpLocalModelTestSupport {
    private final TestOutput output = new TestOutput();

    @Value("${local.server.port}")
    private int port;

    @RegisterExtension
    final LocalTestHttpClient appClient = new LocalTestHttpClient(() -> port, output);

    protected HttpResponse<String> request(String mode, String question) throws Exception {
        return appClient.postText("/api/mcp/" + mode, question);
    }

    protected JsonNode post(String mode, String question) throws Exception {
        HttpResponse<String> response = request(mode, question);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        return OpenAiStubServer.JSON.readTree(response.body());
    }
}
