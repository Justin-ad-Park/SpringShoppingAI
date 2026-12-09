package com.example.ailearning.l10evidence.lesson03_answer;

import com.example.ailearning.l10evidence.lesson02_retrieval.Lesson02PolicyEvidenceSearch;
import com.example.ailearning.l10evidence.lesson05_followup.Lesson05FollowUpQuestionRewriter;
import java.util.List;
import org.springframework.stereotype.Service;

/** 검색 질문 구성 → 근거 검색 → 답변 생성의 순서만 조정한다. */
@Service
public class Lesson03PolicyRagService {
    private final Lesson05FollowUpQuestionRewriter followUpQuestionRewriter;
    private final Lesson02PolicyEvidenceSearch evidenceSearch;
    private final Lesson03PolicyAnswerGenerator answerGenerator;

    public Lesson03PolicyRagService(Lesson05FollowUpQuestionRewriter followUpQuestionRewriter,
                                    Lesson02PolicyEvidenceSearch evidenceSearch, Lesson03PolicyAnswerGenerator answerGenerator) {
        this.followUpQuestionRewriter = followUpQuestionRewriter;
        this.evidenceSearch = evidenceSearch;
        this.answerGenerator = answerGenerator;
    }

    public PolicyRagResult answer(String question) {
        return answer(new PolicyQuestion(question, List.of()));
    }

    public PolicyRagResult answer(PolicyQuestion request) {
        String searchQuestion = followUpQuestionRewriter.rewriteForSearch(request.question(), request.historyMessages());
        var evidence = evidenceSearch.findEvidence(searchQuestion);
        var reply = answerGenerator.generateAnswer(searchQuestion, evidence.selectedPolicies());
        return new PolicyRagResult(evidence, reply);
    }
}
