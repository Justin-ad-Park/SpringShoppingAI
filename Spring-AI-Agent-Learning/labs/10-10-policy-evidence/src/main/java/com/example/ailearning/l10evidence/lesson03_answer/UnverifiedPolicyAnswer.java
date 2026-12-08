package com.example.ailearning.l10evidence.lesson03_answer;

import java.util.List;

/** 모델이 생성한 자료다. sourceIds를 실제로 제공한 정책과 대조하기 전이다. */
public record UnverifiedPolicyAnswer(AnswerStatus status, String answer, List<String> sourceIds) {
}
