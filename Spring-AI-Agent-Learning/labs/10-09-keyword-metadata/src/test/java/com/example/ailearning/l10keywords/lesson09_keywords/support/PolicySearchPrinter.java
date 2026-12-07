package com.example.ailearning.l10keywords.lesson09_keywords.support;

import java.util.List;
import org.springframework.ai.document.Document;

/** 결과를 출력하는 보조 코드. 검색 조건과 검증문은 각 테스트에서 직접 읽는다. */
public final class PolicySearchPrinter {
    private PolicySearchPrinter() {}

    public static void printPolicies(String label, List<Document> policies) {
        System.out.printf("%n[%s] %d개%n", label, policies.size());
        for (Document policy : policies) {
            System.out.printf("- %s | %s | keywords=%s | score=%s%n",
                    policy.getMetadata().get("policy_id"), policy.getMetadata().get("title"),
                    policy.getMetadata().get("keywords"), policy.getScore());
        }
    }

    public static void printStoredMetadata(List<Document> policies) {
        System.out.println("\n[문서별 키워드 추출 결과]");
        for (Document policy : policies) {
            System.out.printf("%s%n  excerpt_keywords: %s%n  keywords: %s%n",
                    policy.getMetadata().get("policy_id"), policy.getMetadata().get("excerpt_keywords"),
                    policy.getMetadata().get("keywords"));
        }
    }
}
