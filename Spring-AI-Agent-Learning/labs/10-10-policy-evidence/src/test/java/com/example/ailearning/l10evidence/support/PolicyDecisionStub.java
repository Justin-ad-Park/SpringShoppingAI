package com.example.ailearning.l10evidence.support;

import com.example.ailearning.testsupport.model.internal.StubHttpServer;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/** 로컬 통합 테스트에서 지정한 정책 제목에 고정 점수를 돌려주는 HTTP 대역이다. 의미를 판단하지 않는다. */
public final class PolicyDecisionStub implements AutoCloseable {
    private static final String PATH = "/v1/systemone";
    private final StubHttpServer server = new StubHttpServer();

    public String getBaseUrl() {
        return server.getBaseUrl();
    }

    public void respondWithScores(Map<String, Double> scoresByTitle) {
        server.clearRecordedRequests(PATH);
        server.registerResponseHandler(PATH, request -> {
            String passage = request.path("state").path("passage").asString();
            double score = scoresByTitle.entrySet().stream()
                    .filter(entry -> passage.contains("제목: " + entry.getKey() + "\n"))
                    .mapToDouble(Map.Entry::getValue)
                    .findFirst().orElse(0.05);
            var response = StubHttpServer.JSON.createObjectNode().put("model", "learning-decision");
            response.putObject("answers").putObject("answers_query").put("type", "noul").put("noul", score);
            return new StubHttpServer.Response(200, response, 0);
        });
    }

    public void failRequests() {
        server.registerResponseHandler(PATH, request ->
                new StubHttpServer.Response(503, StubHttpServer.createErrorResponseBody("decision_unavailable"), 0));
    }

    public List<JsonNode> requests() {
        return server.getRequestBodies(PATH);
    }

    @Override
    public void close() {
        server.close();
    }
}
