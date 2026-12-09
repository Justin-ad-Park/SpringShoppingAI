package com.example.ailearning.l10evidence.lesson04_citations;

import com.example.ailearning.l10evidence.AnswerStatus;
import com.example.ailearning.l10evidence.PolicyAnswer;
import com.example.ailearning.l10evidence.UnverifiedPolicyAnswer;
import com.example.ailearning.l10evidence.lesson02_retrieval.PolicyPassage;
import java.util.List;
import org.springframework.stereotype.Component;

/** 응답 형식과 인용 ID만 대조한다. 답변의 모든 주장이 원문에서 도출되는지 판정하는 모델은 아니다. */
@Component
public class Lesson04PolicyCitationVerifier {
    public PolicyAnswer verify(UnverifiedPolicyAnswer generatedAnswer, List<PolicyPassage> providedPolicies) {
        if (generatedAnswer != null && generatedAnswer.status() == AnswerStatus.NO_EVIDENCE) {
            return new PolicyAnswer(AnswerStatus.NO_EVIDENCE, "제공된 정책에서 답변 근거를 확인할 수 없습니다.", List.of());
        }
        if (generatedAnswer == null || generatedAnswer.status() == null
                || generatedAnswer.answer() == null || generatedAnswer.answer().isBlank()
                || generatedAnswer.sourceIds() == null
                || generatedAnswer.status() == AnswerStatus.INVALID_CITATION) {
            return invalidCitation();
        }
        boolean hasUnknownSource = generatedAnswer.sourceIds().stream()
                .anyMatch(sourceId -> providedPolicies.stream().noneMatch(policy -> policy.id().equals(sourceId)));
        if (hasUnknownSource || (generatedAnswer.status() == AnswerStatus.ANSWERED
                && generatedAnswer.sourceIds().isEmpty())) {
            return invalidCitation();
        }
        var citedPolicies = providedPolicies.stream()
                .filter(policy -> generatedAnswer.sourceIds().contains(policy.id()))
                .toList();
        return new PolicyAnswer(generatedAnswer.status(), generatedAnswer.answer(), citedPolicies);
    }

    private PolicyAnswer invalidCitation() {
        return new PolicyAnswer(AnswerStatus.INVALID_CITATION,
                "생성한 답변의 출처를 확인할 수 없습니다.", List.of());
    }
}
