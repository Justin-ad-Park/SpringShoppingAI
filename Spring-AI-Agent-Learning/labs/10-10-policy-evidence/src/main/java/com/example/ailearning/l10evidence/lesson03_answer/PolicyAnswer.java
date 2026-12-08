package com.example.ailearning.l10evidence.lesson03_answer;

import com.example.ailearning.l10evidence.lesson02_retrieval.PolicyPassage;
import java.util.List;

/** 고객 안내와 실제 인용한 정책. sources는 후보 전체나 모델에 제공한 근거 전체와 다를 수 있다. */
public record PolicyAnswer(AnswerStatus status, String answer, List<PolicyPassage> sources) {
    public PolicyAnswer {
        sources = List.copyOf(sources);
    }
}
