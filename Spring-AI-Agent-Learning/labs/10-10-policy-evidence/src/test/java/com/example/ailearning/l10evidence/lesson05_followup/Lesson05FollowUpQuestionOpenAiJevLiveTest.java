package com.example.ailearning.l10evidence.lesson05_followup;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.ailearning.l10evidence.AnswerStatus;
import com.example.ailearning.l10evidence.lesson02_retrieval.PolicyPassage;
import com.example.ailearning.l10evidence.lesson03_answer.Lesson03PolicyRagService;
import com.example.ailearning.l10evidence.lesson03_answer.PolicyQuestion;
import com.example.ailearning.l10evidence.support.JevHttpLoggingConfiguration;
import com.example.ailearning.l10evidence.support.PolicyEvidencePrinter;
import com.example.ailearning.testsupport.output.TestNamePrinter;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** 실제 OpenAI와 Jev를 연결해 이전 대화가 반품 정책 검색·답변에 반영되는지 확인한다. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import(JevHttpLoggingConfiguration.class)
@Timeout(180)
class Lesson05FollowUpQuestionOpenAiJevLiveTest {
    @Autowired Lesson03PolicyRagService ragService;

    @BeforeEach
    void 테스트_이름_출력(TestInfo testInfo) {
        TestNamePrinter.printTestName(testInfo);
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
}
