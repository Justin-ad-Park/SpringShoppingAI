package com.example.ailearning.l10evidence.lesson02_retrieval;

import java.util.List;

/** 검색에 사용한 질문, 최초 후보, 답변 모델에 전달할 근거를 구분한다. */
public record PolicyEvidence(String searchQuestion, List<PolicyPassage> candidates,
                             List<PolicyPassage> selectedPolicies) {
    public PolicyEvidence {
        candidates = List.copyOf(candidates);
        selectedPolicies = List.copyOf(selectedPolicies);
    }
}
