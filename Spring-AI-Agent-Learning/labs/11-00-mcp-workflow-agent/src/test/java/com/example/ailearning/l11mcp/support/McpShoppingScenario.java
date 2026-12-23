package com.example.ailearning.l11mcp.support;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

import static com.example.ailearning.testsupport.model.OpenAiChatStub.createAssistantTextMessage;
import static com.example.ailearning.testsupport.model.OpenAiChatStub.createAssistantToolCallMessage;

/** Agent와 Hybrid의 고정 응답 및 세 방식의 Live 비교 질문을 제공한다. */
public final class McpShoppingScenario {
    public static final String QUESTION = "1만 5천 원 이하인 음료를 찾고 있어요. 쇼핑몰에서 묶음 배송하는 상품을 종류별로 하나씩 모두 사면 배송비까지 얼마인가요? 총예산은 3만 원이에요.";

    private McpShoppingScenario() {
    }

    public static ObjectNode createShoppingToolSequenceResponse(JsonNode request, long budget, boolean omitProduct) {
        if (request.path("messages").toString().contains("TASK:MCP_EXTRACT")) {
            return createAssistantTextMessage("{\"category\":\"음료\",\"maxPrice\":15000,\"totalBudget\":" + budget + "}");
        }
        int results = 0;
        for (JsonNode message : request.path("messages")) {
            if (message.path("role").asString().equals("tool")) results++;
        }
        return switch (results) {
            case 0 -> createAssistantToolCallMessage("search", "searchProducts",
                    "{\"query\":{\"category\":\"음료\",\"maxPrice\":99999,\"shippingGroups\":[\"MALL\"]}}");
            case 1 -> createAssistantToolCallMessage("quote", "simulateCartPricing",
                    "{\"scenario\":\"empty\",\"additionalProductIds\":"
                            + (omitProduct ? "[\"P004\"]" : "[\"P004\",\"P005\"]") + "}");
            default -> createAssistantTextMessage("총액은 1원입니다.");
        };
    }
}
