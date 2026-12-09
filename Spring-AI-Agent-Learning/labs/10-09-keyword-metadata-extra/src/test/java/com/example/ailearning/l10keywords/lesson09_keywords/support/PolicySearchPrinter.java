package com.example.ailearning.l10keywords.lesson09_keywords.support;

import java.util.List;
import com.example.ailearning.l10keywords.lesson09_keywords.support.measurement.SearchPerformanceAspect.Latency;
import org.springframework.ai.document.Document;

/** 결과를 출력하는 보조 코드. 검색 조건과 검증문은 각 테스트에서 직접 읽는다. */
public final class PolicySearchPrinter {
    private PolicySearchPrinter() {}

    public static void printSearchResult(String question, List<Document> policies) {
        System.out.println("\n질문: " + question);
        printStoredMetadata(policies);
        printPolicies("키워드 필터를 포함한 벡터 검색 결과", policies);
    }

    public static void printSearchComparison(String question, List<Document> vectorResults,
                                             List<Document> withFilterResults) {
        System.out.println("\n같은 질문·topK의 ①·③ 비교: " + question);
        printStoredMetadata(withFilterResults);
        printPolicies("① 전체 벡터 검색", vectorResults);
        printPolicies("③ 키워드 필터 포함 검색", withFilterResults);
    }

    public static void printPerformanceComparison(QdrantSearchBenchmark.Comparison comparison) {
        var settings = comparison.settings();
        System.out.println("\n측정 범위: 기존 검색 서비스 실행 (질문 임베딩 API 통신 제외)");
        System.out.printf("측정 전에 준비한 질문 벡터: %d차원 / 재사용: %d회%n",
                comparison.vectorDimensions(), comparison.embeddingReuseCount());
        System.out.printf("%n질문: %s%ntopK=%d / 측정 전 미리 실행 %d회 / 측정 %d회%n",
                comparison.question(), settings.topK(),
                settings.preparationCount(), settings.sampleCount());
        System.out.printf("더미 문서 예시 (전체 %d개 중 %d개):%n", settings.dummyCount(), comparison.dummyExamples().size());
        comparison.dummyExamples().forEach(System.out::println);
        System.out.printf("벡터 인덱스에 포함된 벡터: %d개%n", comparison.indexedVectorCount());
        printPerformanceReport(comparison.before());
        printPerformanceReport(comparison.after());
    }

    private static void printPerformanceReport(QdrantSearchBenchmark.Report report) {
        System.out.printf("%n===== 전체 %d개 / 반품 후보 %d개 =====%n", report.policyCount(), report.candidateCount());
        System.out.printf("%-32s %12s %12s%n", "측정 항목", "중앙값(ms)", "p95(ms)");
        printLatency("① 벡터로만 검색 (Qdrant 1회)", report.vectorSearch());
        printLatency("③ 키워드 필터+벡터 한 요청 (Qdrant 1회)", report.withFilterSearch());
        System.out.printf("검색 1위: ① %s | ③ %s%n", firstPolicyId(report.vectorPolicyIds()),
                firstPolicyId(report.withFilterPolicyIds()));
    }

    private static void printLatency(String label, Latency latency) {
        System.out.printf("%-32s %12.3f %12.3f%n", label, latency.medianMs(), latency.p95Ms());
    }

    private static String firstPolicyId(List<String> policyIds) {
        if (policyIds.isEmpty()) {
            return "없음";
        }
        return policyIds.getFirst();
    }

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
