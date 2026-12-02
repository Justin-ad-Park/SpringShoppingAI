package com.example.ailearning.l10reload.lesson07_reload;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import com.example.ailearning.testsupport.output.TestNamePrinter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.ai.openai.timeout=30s")
class Lesson07PolicyReloadOpenAiLiveTest {
    @Autowired Lesson07PolicyReloadService policyReloadService;

    @BeforeEach
    void 테스트_이름_출력(TestInfo testInfo) {
        TestNamePrinter.printTestName(testInfo);
    }

    @Test
    @Timeout(180)
    void 실제_OpenAI_임베딩으로_갱신된_14일_반품_정책을_찾는다() throws IOException {
        String question = "미개봉 상품의 반품 기간은 수령 후 며칠 이내인가요?";
        var before = policyReloadService.searchPolicies(question).getFirst();

        //새로운 정책 로드
        policyReloadService.loadPolicies(Lesson07PolicyReloadService.AFTER_PATH);

        var after = policyReloadService.searchPolicies(question).getFirst();

        System.out.println("갱신 전 검색 결과: " + before);
        System.out.println("갱신 후 검색 결과: " + after);
        assertThat(before.id()).isEqualTo(after.id()).isEqualTo("return-sealed");
        assertThat(before.text()).contains("7일 이내");
        assertThat(after.text()).contains("14일 이내").doesNotContain("7일 이내");
    }
}
