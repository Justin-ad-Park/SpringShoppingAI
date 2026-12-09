package com.example.ailearning.l10metadata.lesson09_metadata;

import java.util.List;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;

/** 질문과 검색 범위를 벡터 저장소에 전달한다. */
@Service
public class Lesson09PolicySearchService {
    private final VectorStore policyVectorStore;

    public Lesson09PolicySearchService(VectorStore policyVectorStore) {
        this.policyVectorStore = policyVectorStore;
    }

    /** 정책 유형이 주어진 경우 해당 유형 안에서만 질문과 가까운 정책을 찾는다. */
    public List<Document> search(String question, int topK, String policyType) {
        var searchRequest = SearchRequest.builder()
                .query(question)
                .topK(topK);

        if (policyType != null) {
            var policyTypeFilter = new FilterExpressionBuilder()
                    .eq("policy_type", policyType)
                    .build();
            searchRequest.filterExpression(policyTypeFilter);
        }

        return policyVectorStore.similaritySearch(searchRequest.build());
    }
}
