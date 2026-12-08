package com.example.ailearning.l10evidence.lesson02_retrieval;

import org.springframework.ai.document.Document;
import org.springframework.ai.rag.postretrieval.document.DecisionDocumentReranker;

/** 검색한 정책 원문과 위치. 유사도와 판단 점수는 다른 척도이므로 서로 크기를 비교하지 않는다. */
public record PolicyPassage(String id, String sourcePath, String text,
                            Double similarityScore, Double evidenceScore) {
    public static PolicyPassage fromDocument(Document document) {
        Double evidenceScore = null;
        Object recordedScore = document.getMetadata().get(DecisionDocumentReranker.SCORE_METADATA_KEY);
        if (recordedScore instanceof Number score) {
            evidenceScore = score.doubleValue();
        }
        return new PolicyPassage(document.getId(), (String) document.getMetadata().get("sourcePath"),
                document.getText(), document.getScore(), evidenceScore);
    }
}
