package com.example.ailearning.l10modular.lesson08_modular;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.ailearning.testsupport.output.TestNamePrinter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.ai.openai.timeout=30s")
class Lesson08ModularRagOpenAiJevLiveTest {
    @Autowired Lesson08ModularRagService modularRagService;

    @BeforeEach
    void 테스트_이름_출력(TestInfo testInfo) {
        TestNamePrinter.printTestName(testInfo);
    }

    @Test
    @Timeout(180)
    void 실제_OpenAI와_Jev로_미개봉_반품_근거를_선택해_답한다() {
        var reply = modularRagService.answer("미개봉 상품은 받은 날부터 며칠 이내에 반품을 신청할 수 있나요?");

        System.out.println("최종 답변과 모델에 제공한 정책: " + reply);
        assertThat(reply.answer()).isNotBlank();
        assertThat(reply.policyContext()).extracting(Lesson08ModularRagService.PolicyContext::id)
                .hasSize(1)
                .allMatch(id -> id.equals("return-sealed") || id.equals("return-gift"));
    }
}
