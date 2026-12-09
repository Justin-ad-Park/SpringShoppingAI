package com.example.ailearning.l10metadata.lesson09_metadata;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.ai.document.Document;

/** 정책 원문과 관리자가 지정한 정책 유형을 검색 문서로 준비한다. */
public final class Lesson09PolicyDocuments {
    private Lesson09PolicyDocuments() {
    }

    public static List<Document> createPolicies() {
        return List.of(
                createPolicyDocument("delivery-island", "DELIVERY", "도서산간으로 상품을 보낼 때 최초 배송비에 5,000원이 추가됩니다."),
                createPolicyDocument("return-defect-cost", "RETURN", "불량 상품을 반품할 때 배송비는 판매자가 부담합니다."),
                createPolicyDocument("return-deadline", "RETURN", "미개봉 상품은 수령 후 14일 이내에 반품을 신청할 수 있습니다."));
    }

    private static Document createPolicyDocument(String policyId, String policyType, String text) {
        return Document.builder()
                .id(UUID.nameUUIDFromBytes(policyId.getBytes(StandardCharsets.UTF_8)).toString())
                .text(text)
                .metadata(Map.of("policy_id", policyId, "policy_type", policyType))
                .build();
    }
}
