package com.example.ailearning.l10evidence.lesson03_answer;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.ailearning.l10evidence.lesson02_retrieval.PolicyPassage;
import com.example.ailearning.testsupport.output.TestNamePrinter;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

class Lesson03PolicyCitationVerifierUnitTest {
    private final Lesson03PolicyCitationVerifier verifier = new Lesson03PolicyCitationVerifier();
    private final PolicyPassage providedPolicy = new PolicyPassage("return-defect-cost",
            "반품 정책 > 불량 상품 반품 배송비", "판매자가 부담합니다.", 0.7, 0.98);

    @BeforeEach
    void 테스트_이름_출력(TestInfo testInfo) {
        TestNamePrinter.printTestName(testInfo);
    }

    @Test
    void 제공한_근거를_인용하면_원문과_출처를_함께_반환한다() {
        var generated = new UnverifiedPolicyAnswer(AnswerStatus.ANSWERED,
                "불량 상품의 반품 배송비는 판매자가 부담합니다.", List.of("return-defect-cost"));

        var reply = verifier.verify(generated, List.of(providedPolicy));

        assertThat(reply.status()).isEqualTo(AnswerStatus.ANSWERED);
        assertThat(reply.sources()).containsExactly(providedPolicy);
    }

    @Test
    void 제공하지_않은_출처가_하나라도_있으면_생성_답변을_보류한다() {
        var generated = new UnverifiedPolicyAnswer(AnswerStatus.ANSWERED,
                "확인하지 않은 환불 약속", List.of("return-defect-cost", "refund-card-period"));

        var reply = verifier.verify(generated, List.of(providedPolicy));

        assertThat(reply.status()).isEqualTo(AnswerStatus.INVALID_CITATION);
        assertThat(reply.answer()).doesNotContain("환불 약속");
        assertThat(reply.sources()).isEmpty();
    }

    @Test
    void 답변이나_인용이_빠진_응답은_완료로_처리하지_않는다() {
        var invalidAnswers = List.of(
                new UnverifiedPolicyAnswer(AnswerStatus.ANSWERED, "답변", List.of()),
                new UnverifiedPolicyAnswer(AnswerStatus.ANSWERED, " ", List.of("return-defect-cost")),
                new UnverifiedPolicyAnswer(AnswerStatus.ANSWERED, "답변", null),
                new UnverifiedPolicyAnswer(null, "답변", List.of("return-defect-cost")));

        assertThat(invalidAnswers).allSatisfy(answer -> assertThat(verifier.verify(answer, List.of(providedPolicy)).status())
                .isEqualTo(AnswerStatus.INVALID_CITATION));
        assertThat(verifier.verify(null, List.of(providedPolicy)).status()).isEqualTo(AnswerStatus.INVALID_CITATION);
    }

    @Test
    void 고객의_추가_정보가_필요한_응답은_확인_질문으로_유지한다() {
        var generated = new UnverifiedPolicyAnswer(AnswerStatus.NEEDS_INFORMATION,
                "상품 하자인가요, 단순 변심인가요?", List.of("return-defect-cost"));

        var reply = verifier.verify(generated, List.of(providedPolicy));

        assertThat(reply.status()).isEqualTo(AnswerStatus.NEEDS_INFORMATION);
        assertThat(reply.answer()).contains("단순 변심");
    }

    @Test
    void 모델이_근거_부족으로_판단하면_고정된_보류_안내를_반환한다() {
        var generated = new UnverifiedPolicyAnswer(AnswerStatus.NO_EVIDENCE, "확인되지 않은 설명", List.of());

        var reply = verifier.verify(generated, List.of(providedPolicy));

        assertThat(reply.status()).isEqualTo(AnswerStatus.NO_EVIDENCE);
        assertThat(reply.answer()).doesNotContain("확인되지 않은 설명");
        assertThat(reply.sources()).isEmpty();
    }
}
