package com.example.ailearning.l10evidence.lesson03_answer;

import com.example.ailearning.l10evidence.PolicyAnswer;
import com.example.ailearning.l10evidence.lesson02_retrieval.PolicyEvidence;

/** 교육용으로 검색 과정과 최종 응답을 함께 제공한다. 인용 출처는 reply.sources에서 확인한다. */
public record PolicyRagResult(PolicyEvidence evidence, PolicyAnswer reply) {
}
