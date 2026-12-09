package com.example.ailearning.l10keywords.lesson09_keywords.support;

import java.util.List;
import com.example.ailearning.l10keywords.lesson09_keywords.Lesson09PolicySearchService;
import com.example.ailearning.l10keywords.lesson09_keywords.support.measurement.QuestionEmbeddingCache;
import com.example.ailearning.l10keywords.lesson09_keywords.support.measurement.SearchPerformanceAspect;
import com.example.ailearning.l10keywords.lesson09_keywords.support.measurement.SearchPerformanceAspect.Latency;
import com.example.ailearning.l10keywords.qdrant.QdrantPolicyStore;
import io.qdrant.client.QdrantClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;

/** 데이터 추가 전후의 비교 순서만 정한다. 검색은 검색 서비스에, 반복 실행과 시간 측정은 AOP에 맡긴다. */
public class QdrantSearchBenchmark {
    public record Settings(int dummyCount, int topK, int preparationCount, int sampleCount) {}
    public record Report(int policyCount, int candidateCount, List<String> vectorPolicyIds,
                         List<String> withFilterPolicyIds,
                         Latency vectorSearch, Latency withFilterSearch) {}
    public record Comparison(String question, Settings settings, int vectorDimensions, int embeddingReuseCount, long indexedVectorCount,
                             List<String> dummyExamples, Report before, Report after) {}

    private final Lesson09PolicySearchService searchService;
    private final SearchPerformanceAspect performance;
    private final QuestionEmbeddingCache questionEmbeddingCache;
    private final VectorStore vectorStore;
    private final QdrantPolicyStore policyStore;
    private final QdrantClient qdrantClient;
    private final String collectionName;

    public QdrantSearchBenchmark(Lesson09PolicySearchService searchService, SearchPerformanceAspect performance,
            QuestionEmbeddingCache questionEmbeddingCache,
            VectorStore vectorStore, QdrantPolicyStore policyStore,
            QdrantClient qdrantClient,
            @Value("${spring.ai.vectorstore.qdrant.collection-name}") String collectionName) {
        this.searchService = searchService;
        this.performance = performance;
        this.questionEmbeddingCache = questionEmbeddingCache;
        this.vectorStore = vectorStore;
        this.policyStore = policyStore;
        this.qdrantClient = qdrantClient;
        this.collectionName = collectionName;
    }

    public Comparison compare(String question, int dummyCount, int topK, int preparationCount, int sampleCount) throws Exception {
        var settings = new Settings(dummyCount, topK, preparationCount, sampleCount);
        // 실제 질문 벡터를 한 번 준비한 뒤, 기존 검색 메서드는 같은 벡터로 반복 실행한다.
        try (var preparedEmbedding = questionEmbeddingCache.prepare(question)) {
            Report before = compareSearches(question, settings);
            List<String> dummyExamples = addDummyPolicies(dummyCount);
            Report after = compareSearches(question, settings);
            long indexedVectorCount = qdrantClient.getCollectionInfoAsync(collectionName).get().getIndexedVectorsCount();
            return new Comparison(question, settings, preparedEmbedding.dimensions(), preparedEmbedding.reuseCount(),
                    indexedVectorCount, dummyExamples, before, after);
        }
    }

    private Report compareSearches(String question, Settings settings) throws Exception {
        var vectorSearch = performance.measure(settings.preparationCount(), settings.sampleCount(),
                () -> searchService.searchByVector(question, settings.topK()));
        var withFilterSearch = performance.measure(settings.preparationCount(), settings.sampleCount(),
                () -> searchService.searchWithKeywordFilter("반품", question, settings.topK()));
        var policies = policyStore.findAllPolicies();
        int candidateCount = (int) policies.stream()
                .filter(policy -> ((List<?>) policy.getMetadata().get("keywords")).contains("반품"))
                .count();
        return new Report(policies.size(), candidateCount,
                policyIds(vectorSearch.result()), policyIds(withFilterSearch.result()),
                vectorSearch.latency(), withFilterSearch.latency());
    }

    private List<String> addDummyPolicies(int dummyCount) {
        var dummyPolicies = DummyPolicyDocuments.create(dummyCount);
        for (int start = 0; start < dummyPolicies.size(); start += 100) {
            vectorStore.add(dummyPolicies.subList(start, Math.min(start + 100, dummyPolicies.size())));
        }
        return dummyPolicies.stream().limit(3).map(policy -> policy.getText()).toList();
    }

    private List<String> policyIds(List<Document> policies) {
        return policies.stream().map(policy -> (String) policy.getMetadata().get("policy_id")).toList();
    }
}
