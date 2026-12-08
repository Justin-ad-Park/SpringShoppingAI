package com.example.ailearning.l10evidence.lesson03_answer;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.ailearning.l10evidence.lesson02_retrieval.PolicyPassage;
import com.example.ailearning.l10evidence.support.JevHttpLoggingConfiguration;
import com.example.ailearning.l10evidence.support.PolicyEvidencePrinter;
import com.example.ailearning.testsupport.output.TestNamePrinter;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** 실제 OpenAI 임베딩·채팅과 Jev를 호출한다. Docker나 별도 벡터 DB는 필요 없다. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import(JevHttpLoggingConfiguration.class)
@Timeout(180)
class Lesson03PolicyEvidenceOpenAiJevLiveTest {
    @Autowired Lesson03PolicyRagService ragService;

    @BeforeEach
    void 테스트_이름_출력(TestInfo testInfo) {
        TestNamePrinter.printTestName(testInfo);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "한 주문에 할인 쿠폰 두 장을 같이 쓸 수 있나요? | coupon-combination | '한\\s*장|1\\s*장|두\\s*장[^.]*없'",
            "안 입은 옷을 다른 사이즈로 바꾸려면 언제까지 신청하나요? | exchange-size | 14",
            "일반 구매 적립금은 언제까지 쓸 수 있나요? | membership-expiry | 12"
    })
    void 여러_카테고리의_질문에_필요한_정책을_찾아_인용한다(String question, String expectedPolicyId,
                                                    String expectedAnswerPattern) {
        // Given: policies.json의 동일한 전체 정책을 사용하며 키워드 필터는 지정하지 않는다.
        // When: 실제 임베딩·판단·채팅 모델로 질문을 처리한다.
        var result = ragService.answer(question);
        PolicyEvidencePrinter.print(result);

        // Then: 최초 후보와 최종 근거에 정답 정책이 있고, 답변도 그 정책을 인용한다.
        assertThat(result.evidence().candidates()).extracting(PolicyPassage::id).contains(expectedPolicyId);
        assertThat(result.evidence().selectedPolicies()).extracting(PolicyPassage::id).contains(expectedPolicyId);
        assertThat(result.reply().status()).isEqualTo(AnswerStatus.ANSWERED);
        assertThat(result.reply().sources()).extracting(PolicyPassage::id).contains(expectedPolicyId);
        // 정규식은 '두 장 이상 함께 사용할 수 없다'처럼 중간 표현이 달라지는 설명도 허용한다.
        assertThat(result.reply().answer()).containsPattern(expectedAnswerPattern);
    }

    @Test
    void 불량_반품에_교환비와_최초_배송_운임을_적용하지_않는다() {
        var result = ragService.answer("불량 상품을 돌려보내려는데 배송비는 누가 내나요?");
        PolicyEvidencePrinter.print(result);

        assertThat(result.evidence().candidates()).extracting(PolicyPassage::id).contains("return-defect-cost");
        assertThat(result.evidence().selectedPolicies()).extracting(PolicyPassage::id)
                .contains("return-defect-cost").doesNotContain("exchange-defect", "delivery-island", "delivery-period");
        assertThat(result.reply().status()).isEqualTo(AnswerStatus.ANSWERED);
        assertThat(result.reply().sources()).extracting(PolicyPassage::id).contains("return-defect-cost")
                .doesNotContain("exchange-defect", "delivery-island", "delivery-period");
        assertThat(result.reply().answer()).contains("판매자").doesNotContain("3000", "6000");
    }

    @Test
    void 반품_비용과_카드_환불_기간에_필요한_두_정책을_함께_인용한다() {
        var result = ragService.answer("불량 상품을 반품하면 배송비는 누가 내고, 카드 환불은 반품 도착 후 얼마나 걸리나요?");
        PolicyEvidencePrinter.print(result);

        assertThat(result.evidence().candidates()).extracting(PolicyPassage::id)
                .contains("return-defect-cost", "refund-card-period");
        assertThat(result.evidence().selectedPolicies()).extracting(PolicyPassage::id)
                .contains("return-defect-cost", "refund-card-period");
        assertThat(result.reply().status()).isEqualTo(AnswerStatus.ANSWERED);
        assertThat(result.reply().sources()).extracting(PolicyPassage::id)
                .contains("return-defect-cost", "refund-card-period");
        assertThat(result.reply().answer()).contains("판매자", "3", "5");
    }

    @Test
    void 생략된_배송비_질문에_이전_대화의_불량_반품_조건을_유지한다() {
        // Given: 고객이 앞선 대화에서 이미 불량 반품이라고 말했다.
        var request = new PolicyQuestion("그럼 배송비는 누가 내나요?", List.of(new PolicyQuestion.PreviousTurn(
                "받은 상품이 불량이라 반품하고 싶어요.", "불량 상품의 반품 비용 정책을 확인해 드릴게요.")));

        var result = ragService.answer(request);
        PolicyEvidencePrinter.print(result);

        assertThat(result.evidence().searchQuestion()).contains("불량", "배송비");
        assertThat(result.reply().status()).isEqualTo(AnswerStatus.ANSWERED);
        assertThat(result.reply().sources()).extracting(PolicyPassage::id).contains("return-defect-cost");
        assertThat(result.reply().answer()).contains("판매자");
    }

    @Test
    void 없는_수선_정책은_관련_없는_문서로_만들어_답하지_않는다() {
        var result = ragService.answer("매장에 방문하면 찢어진 옷을 수선해 주나요? 수선 접수 방법을 알려 주세요.");
        PolicyEvidencePrinter.print(result);

        assertThat(result.reply().status()).isEqualTo(AnswerStatus.NO_EVIDENCE);
        assertThat(result.reply().sources()).isEmpty();
    }

    @Test
    void 반품_조건이_없으면_가능_여부를_단정하지_않고_필요한_정보를_묻는다() {
        var result = ragService.answer("제가 받은 상품을 반품할 수 있는지 확인해 주세요.");
        PolicyEvidencePrinter.print(result);

        assertThat(result.reply().status()).isEqualTo(AnswerStatus.NEEDS_INFORMATION);
        assertThat(result.reply().answer()).isNotBlank();
        assertThat(result.evidence().selectedPolicies()).isNotEmpty();
    }
}
