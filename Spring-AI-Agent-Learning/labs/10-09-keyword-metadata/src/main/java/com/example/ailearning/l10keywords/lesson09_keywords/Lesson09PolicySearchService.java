package com.example.ailearning.l10keywords.lesson09_keywords;

import java.util.List;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;

/** 전체 벡터 검색과 키워드 필터 포함 검색을 비교한다. */
@Service
public class Lesson09PolicySearchService {
    private final VectorStore policyVectorStore;

    public Lesson09PolicySearchService(VectorStore policyVectorStore) {
        this.policyVectorStore = policyVectorStore;
    }

    /** ③ 핵심: 키워드 필터와 질문을 함께 전달하는 벡터 검색이다. Qdrant 검색 요청은 한 번이다. */
    public List<Document> searchWithKeywordFilter(String keyword, String question, int topK) {
        if (keyword == null || keyword.isBlank()) {
            throw new IllegalArgumentException("검색 키워드를 입력하세요.");
        }
        var keywordFilter = new FilterExpressionBuilder()
                .eq("keywords", keyword.strip())
                .build();
        return policyVectorStore.similaritySearch(SearchRequest.builder()
                .query(question)
                .filterExpression(keywordFilter)
                .similarityThreshold(SearchRequest.SIMILARITY_THRESHOLD_ACCEPT_ALL)
                .topK(topK)
                .build());
    }

    /** ① 비교용: 키워드 필터 없이 벡터로만 검색한다. */
    public List<Document> searchByVector(String question, int topK) {
        return policyVectorStore.similaritySearch(SearchRequest.builder()
                .query(question)
                .similarityThreshold(SearchRequest.SIMILARITY_THRESHOLD_ACCEPT_ALL)
                .topK(topK)
                .build());
    }
}
