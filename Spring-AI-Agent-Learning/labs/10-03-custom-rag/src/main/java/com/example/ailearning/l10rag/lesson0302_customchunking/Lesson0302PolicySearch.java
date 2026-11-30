package com.example.ailearning.l10rag.lesson0302_customchunking;

import com.example.ailearning.l10rag.policy.PolicySearchResult;

import java.io.IOException;
import java.util.List;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.stereotype.Service;

/** 시작할 때 정책 항목별 원문을 적재하고, 질문과 가까운 항목만 검색한다. */
@Service
public class Lesson0302PolicySearch {
    private final SimpleVectorStore policyVectorStore;

    public Lesson0302PolicySearch(EmbeddingModel embeddingModel) throws IOException {
        policyVectorStore = SimpleVectorStore.builder(embeddingModel)
                .build();
        policyVectorStore.add(Lesson0302PolicyLoader.loadDocuments());
    }

    public List<PolicySearchResult> searchPolicies(String question) {
        return policyVectorStore
                .similaritySearch(SearchRequest.builder()
                        .query(question)
                        .topK(2)
                        .similarityThreshold(0.65)
                        .build())
                .stream()
                .map(PolicySearchResult::fromDocument)
                .toList();
    }
}
