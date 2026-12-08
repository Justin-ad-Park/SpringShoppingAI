package com.example.ailearning.l10evidence.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.ailearning.testsupport.model.internal.StubHttpServer;
import com.example.ailearning.testsupport.output.TestNamePrinter;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

/** 로그를 읽어도 실제 요청·응답과 오류 처리가 보존되는지 로컬 HTTP로 확인한다. */
@ExtendWith(OutputCaptureExtension.class)
class JevHttpLoggingLocalModelTest {
    private final StubHttpServer server = new StubHttpServer();
    private RestClient restClient;

    @BeforeEach
    void 테스트_준비(TestInfo testInfo) {
        TestNamePrinter.printTestName(testInfo);
        var builder = RestClient.builder().baseUrl(server.getBaseUrl());
        new JevHttpLoggingConfiguration().printJevHttpExchanges(StubHttpServer.JSON).customize(builder);
        restClient = builder.build();
    }

    @AfterEach
    void 서버_종료() {
        server.close();
    }

    @Test
    void 요청과_응답을_출력해도_본문을_바꾸거나_소비하지_않는다(CapturedOutput output) {
        JsonNode requestBody = StubHttpServer.JSON.readTree("""
                {"state":{"query":"반품 배송비는 누가 내나요?","passage":"제목: 반품\\n규정: 판매자 부담"},
                 "questions":{"answers_query":{"type":"noul","instructions":"직접 답하는 근거인가?"}}}
                """);
        JsonNode responseBody = StubHttpServer.JSON.readTree("""
                {"answers":{"answers_query":{"type":"noul","noul":0.99}}}
                """);
        server.registerResponseHandler("/v1/systemone", request -> new StubHttpServer.Response(200, responseBody, 0));

        var received = restClient.post().uri("/v1/systemone")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer fake-test-api-key")
                .body(requestBody).retrieve().body(JsonNode.class);

        assertThat(received).isEqualTo(responseBody);
        assertThat(server.getRequestBodies("/v1/systemone")).containsExactly(requestBody);
        String printed = output.getOut();
        assertThat(printedBody(printed, "[요청 본문]", "[응답 HTTP")).isEqualTo(requestBody);
        assertThat(printedBody(printed, "[응답 HTTP 200]", "===== Jev HTTP 요청·응답 끝 ====="))
                .isEqualTo(responseBody);
        assertThat(printed).doesNotContain("Authorization", "fake-test-api-key");
    }

    @Test
    void Jev가_아닌_요청은_본문을_로그에_남기지_않는다(CapturedOutput output) {
        var responseBody = StubHttpServer.JSON.createObjectNode().put("other", "not-a-jev-response");
        server.registerResponseHandler("/other", request -> new StubHttpServer.Response(200, responseBody, 0));

        var requestBody = StubHttpServer.JSON.createObjectNode().put("other", "not-a-jev-request");
        var received = restClient.post().uri("/other").body(requestBody)
                .retrieve().body(JsonNode.class);

        assertThat(received).isEqualTo(responseBody);
        assertThat(output.getOut()).doesNotContain("Jev HTTP 요청·응답", "not-a-jev-request", "not-a-jev-response");
    }

    @Test
    void 오류_응답을_출력해도_원래_HTTP_오류와_본문이_전달된다(CapturedOutput output) {
        var errorBody = StubHttpServer.createErrorResponseBody("decision_unavailable");
        server.registerResponseHandler("/v1/systemone", request -> new StubHttpServer.Response(503, errorBody, 0));

        assertThatThrownBy(() -> restClient.post().uri("/v1/systemone").body("{}")
                .retrieve().body(String.class))
                .isInstanceOfSatisfying(HttpServerErrorException.class, error -> {
                    assertThat(error.getStatusCode().value()).isEqualTo(503);
                    assertThat(StubHttpServer.JSON.readTree(error.getResponseBodyAsString())).isEqualTo(errorBody);
                });
        assertThat(output.getOut()).contains("[응답 HTTP 503]", "decision_unavailable");
    }

    @Test
    void 병렬_요청도_요청과_응답이_한_쌍으로_출력된다(CapturedOutput output) throws Exception {
        server.registerResponseHandler("/v1/systemone", request -> new StubHttpServer.Response(200, request, 0));
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var calls = IntStream.range(0, 8)
                    .mapToObj(number -> executor.submit(() -> restClient.post().uri("/v1/systemone")
                            .body(Map.of("call", number)).retrieve().body(JsonNode.class)))
                    .toList();
            for (var call : calls) {
                assertThat(call.get()).isNotNull();
            }
        }

        String[] exchanges = output.getOut().split("===== Jev HTTP 요청·응답 =====");
        assertThat(exchanges).hasSize(9); // 시작 표시 앞의 테스트 이름 한 조각 + HTTP 호출 8쌍
        for (int index = 1; index < exchanges.length; index++) {
            assertThat(printedBody(exchanges[index], "[요청 본문]", "[응답 HTTP"))
                    .isEqualTo(printedBody(exchanges[index], "[응답 HTTP 200]", "===== Jev HTTP 요청·응답 끝 ====="));
        }
    }

    private JsonNode printedBody(String output, String startMarker, String endMarker) {
        int start = output.indexOf(startMarker) + startMarker.length();
        int end = output.indexOf(endMarker, start);
        return StubHttpServer.JSON.readTree(output.substring(start, end));
    }
}
