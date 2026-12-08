package com.example.ailearning.l10evidence;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** 후보 수, 최종 근거 수, 판단모델의 채택 기준이다. 한국어 품질을 보장하는 고정값은 아니다. */
@Validated
@ConfigurationProperties("learning.policy-retrieval")
public record PolicyRetrievalSettings(
        @Min(1) int candidateCount,
        @Min(1) int selectedCount,
        @DecimalMin("0.0") @DecimalMax("1.0") double minimumEvidenceScore) {
}
