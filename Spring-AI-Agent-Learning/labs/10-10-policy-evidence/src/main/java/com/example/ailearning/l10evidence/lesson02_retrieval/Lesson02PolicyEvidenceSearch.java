package com.example.ailearning.l10evidence.lesson02_retrieval;

import com.example.ailearning.l10evidence.PolicyRetrievalSettings;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.postretrieval.document.DecisionDocumentReranker;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

/** 벡터 후보 검색과 답변 근거 재정렬을 한 번의 호출로 제공한다. */
@Service
public class Lesson02PolicyEvidenceSearch {
    private final VectorStore policyVectorStore;
    private final DecisionDocumentReranker policyReranker;
    private final PolicyRetrievalSettings settings;

    public Lesson02PolicyEvidenceSearch(VectorStore policyVectorStore, DecisionDocumentReranker policyReranker,
                                PolicyRetrievalSettings settings) {
        this.policyVectorStore = policyVectorStore;
        this.policyReranker = policyReranker;
        this.settings = settings;
    }

    public PolicyEvidence findEvidence(String question) {
        var candidates = policyVectorStore.similaritySearch(SearchRequest.builder()
                .query(question)
                .topK(settings.candidateCount())
                .similarityThreshold(SearchRequest.SIMILARITY_THRESHOLD_ACCEPT_ALL)
                .build());
        var selectedPolicies = policyReranker.process(new Query(question), candidates);

        // 프레임워크는 판단 실패 문서를 점수 없이 유지할 수 있다. 미평가를 근거 없음으로 처리하지 않는다.
        boolean hasUnjudgedPolicy = selectedPolicies.stream()
                .anyMatch(policy -> !policy.getMetadata().containsKey(DecisionDocumentReranker.SCORE_METADATA_KEY));
        if (hasUnjudgedPolicy) {
            throw new IllegalStateException("일부 정책의 근거 평가를 완료하지 못했습니다. 모델 연결과 로그를 확인하세요.");
        }
        return new PolicyEvidence(question,
                candidates.stream().map(PolicyPassage::fromDocument).toList(),
                selectedPolicies.stream().map(PolicyPassage::fromDocument).toList());
    }
}
