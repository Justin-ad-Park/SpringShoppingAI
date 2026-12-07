package com.example.ailearning.l10keywords.lesson09_keywords;

import java.util.List;
import com.example.ailearning.l10keywords.qdrant.QdrantPolicyMetadataSearch;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;

/** 저장된 정책에서 키워드 후보 조회와 벡터 유사도 검색을 수행한다. 문서 적재는 담당하지 않는다. */
@Service
public class Lesson09PolicySearchService {
    private final VectorStore policyVectorStore;
    private final QdrantPolicyMetadataSearch policyMetadataSearch;

    public Lesson09PolicySearchService(VectorStore policyVectorStore, QdrantPolicyMetadataSearch policyMetadataSearch) {
        this.policyVectorStore = policyVectorStore;
        this.policyMetadataSearch = policyMetadataSearch;
    }

    /** 저장된 정책의 본문과 메타데이터를 조회한다. 모델을 호출하거나 문서를 다시 적재하지 않는다. */
    public List<Document> findAllPolicies() {
        return policyMetadataSearch.findAllPolicies();
    }

    /** 1차: 저장된 keywords 배열에서 일치하는 원소가 있는 정책을 찾는다. 모델은 호출하지 않는다. */
    public List<Document> findKeywordCandidates(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            throw new IllegalArgumentException("검색 키워드를 입력하세요.");
        }
        return policyMetadataSearch.findPoliciesByKeyword(keyword.strip());
    }

    /** 2차: 1차에서 실제로 조회한 정책 ID 목록을 벡터 검색의 범위 조건으로 전달한다. */
    public List<Document> searchWithinCandidates(List<Document> candidates, String question, int topK) {
        if (candidates.isEmpty()) {
            return List.of(); // 후보가 없으면 질문 임베딩과 벡터 검색도 생략한다.
        }
        List<Object> candidatePolicyIds = candidates.stream()
                .map(policy -> policy.getMetadata().get("policy_id"))
                .distinct()
                .toList();
        var candidateFilter = new FilterExpressionBuilder()
                .in("policy_id", candidatePolicyIds)
                .build();
        return policyVectorStore.similaritySearch(SearchRequest.builder()
                .query(question)
                .filterExpression(candidateFilter)
                // 이번 비교에서는 유사도 하한으로 후보가 사라지지 않게 하고 순위를 관찰한다.
                .similarityThreshold(SearchRequest.SIMILARITY_THRESHOLD_ACCEPT_ALL)
                .topK(topK)
                .build());
    }

    /** 같은 질문을 전체 정책에서 검색하는 비교 기준이다. */
    public List<Document> searchAllPolicies(String question, int topK) {
        return policyVectorStore.similaritySearch(SearchRequest.builder()
                .query(question)
                .similarityThreshold(SearchRequest.SIMILARITY_THRESHOLD_ACCEPT_ALL)
                .topK(topK)
                .build());
    }
}
