package com.example.ailearning.l10evidence.lesson03_answer;

/** 샘플의 응답 규약. Spring AI가 정한 상태값이 아니다. */
public enum AnswerStatus {
    /** 답변 구조와 인용 ID 검사를 통과했다. 자연어 내용의 정확성까지 보장하지 않는다. */
    ANSWERED,
    /** 적용 조건을 확정하려면 고객의 추가 정보가 필요하다. */
    NEEDS_INFORMATION,
    /** 선정한 근거가 없거나, 제공된 근거로 답할 수 없다고 모델이 판단했다. */
    NO_EVIDENCE,
    /** 답변 형식 또는 제공한 근거와의 인용 연결을 확인하지 못했다. */
    INVALID_CITATION
}
