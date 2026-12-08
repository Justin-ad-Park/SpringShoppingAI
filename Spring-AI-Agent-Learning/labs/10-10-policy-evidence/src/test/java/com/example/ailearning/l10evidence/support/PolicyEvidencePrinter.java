package com.example.ailearning.l10evidence.support;

import com.example.ailearning.l10evidence.lesson02_retrieval.PolicyPassage;
import com.example.ailearning.l10evidence.lesson03_answer.PolicyRagResult;
import java.util.List;

/** 테스트의 검색 결과 출력만 담당한다. 모델 호출이나 검증문은 넣지 않는다. */
public final class PolicyEvidencePrinter {
    private PolicyEvidencePrinter() {}

    public static void print(PolicyRagResult result) {
        System.out.println("검색 질문: " + result.evidence().searchQuestion());
        printPolicies("벡터 검색 후보", result.evidence().candidates());
        printPolicies("답변 모델에 전달한 근거", result.evidence().selectedPolicies());
        System.out.println("응답 상태: " + result.reply().status());
        System.out.println("답변: " + result.reply().answer());
        System.out.println("실제 인용한 출처:");
        result.reply().sources().forEach(source -> System.out.println("  " + source.id() + " | " + source.sourcePath()));
    }

    private static void printPolicies(String label, List<PolicyPassage> policies) {
        System.out.println(label + " (" + policies.size() + "건):");
        for (var policy : policies) {
            System.out.printf("  %s | 유사도=%s | 근거 점수=%s | %s%n",
                    policy.id(), policy.similarityScore(), policy.evidenceScore(), policy.sourcePath());
        }
    }
}
