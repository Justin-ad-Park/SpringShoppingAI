package com.example.ailearning.l10evidence.lesson10_evidence;

import com.example.ailearning.l10evidence.answer.PolicyAnswerGenerator;
import com.example.ailearning.l10evidence.search.PolicyEvidenceSearch;
import java.util.List;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.preretrieval.query.transformation.CompressionQueryTransformer;
import org.springframework.stereotype.Service;

/** 검색 질문 구성 → 근거 검색 → 답변 생성의 순서만 조정한다. */
@Service
public class Lesson10PolicyRagService {
    private final CompressionQueryTransformer followUpQuestionTransformer;
    private final PolicyEvidenceSearch evidenceSearch;
    private final PolicyAnswerGenerator answerGenerator;

    public Lesson10PolicyRagService(CompressionQueryTransformer followUpQuestionTransformer,
                                    PolicyEvidenceSearch evidenceSearch, PolicyAnswerGenerator answerGenerator) {
        this.followUpQuestionTransformer = followUpQuestionTransformer;
        this.evidenceSearch = evidenceSearch;
        this.answerGenerator = answerGenerator;
    }

    public PolicyRagResult answer(String question) {
        return answer(new PolicyQuestion(question, List.of()));
    }

    public PolicyRagResult answer(PolicyQuestion request) {
        String searchQuestion = request.question();
        if (!request.previousTurns().isEmpty()) {
            var conversationQuery = Query.builder()
                    .text(request.question())
                    .history(request.historyMessages())
                    .build();
            searchQuestion = followUpQuestionTransformer.transform(conversationQuery).text();
        }
        var evidence = evidenceSearch.findEvidence(searchQuestion);
        var reply = answerGenerator.generateAnswer(searchQuestion, evidence.selectedPolicies());
        return new PolicyRagResult(evidence, reply);
    }
}
