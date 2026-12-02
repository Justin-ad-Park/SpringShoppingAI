package com.example.ailearning.l10reload.lesson07_reload;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import com.example.ailearning.testsupport.model.OpenAiStubServer;
import com.example.ailearning.testsupport.output.TestNamePrinter;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = "spring.config.import=")
class Lesson07PolicyReloadLocalModelTest {
    private static final String QUESTION = "미개봉 상품 반품 기간은?";
    private static final OpenAiStubServer MODEL = createModelServer();

    @Autowired Lesson07PolicyReloadService policyReloadService;

    @DynamicPropertySource
    static void modelProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.ai.openai.api-key", () -> "local-test-key");
        registry.add("spring.ai.openai.embedding.options.model", () -> "learning-embedding");
        registry.add("spring.ai.openai.base-url", MODEL::getBaseUrl);
    }

    @BeforeEach
    void 테스트_이름_출력(TestInfo testInfo) {
        TestNamePrinter.printTestName(testInfo);
    }

    @AfterAll
    static void 서버_종료() {
        MODEL.close();
    }

    @Test
    void 같은_반품_질문이_정책_갱신_전에는_7일_갱신_후에는_14일을_찾는다() throws IOException {
        var before = policyReloadService.searchPolicies(QUESTION).getFirst();
        policyReloadService.loadPolicies(Lesson07PolicyReloadService.AFTER_PATH);
        try {
            var after = policyReloadService.searchPolicies(QUESTION).getFirst();
            System.out.println("갱신 전 검색 결과: " + before);
            System.out.println("갱신 후 검색 결과: " + after);

            assertThat(before.id()).isEqualTo(after.id()).isEqualTo("return-sealed");
            assertThat(before.text()).contains("7일 이내");
            assertThat(before.source()).isEqualTo("policies/before/return-sealed.md");
            assertThat(after.text()).contains("14일 이내").doesNotContain("7일 이내");
            assertThat(after.source()).isEqualTo("policies/after/return-sealed.md");
        } finally {
            policyReloadService.loadPolicies();
        }
    }

    @Test
    void 새_정책_파일을_찾지_못하면_기존_정책을_계속_검색한다() {
        assertThatThrownBy(() -> policyReloadService.loadPolicies("policies/missing/"))
                .isInstanceOf(IOException.class);
        var current = policyReloadService.searchPolicies(QUESTION).getFirst();
        System.out.println("갱신 실패 후 검색 결과: " + current);
        assertThat(current.text()).contains("7일 이내");
    }

    private static OpenAiStubServer createModelServer() {
        var server = new OpenAiStubServer();
        server
                .embeddings()
                .setVectorFunction(text -> text.contains("반품") ? new float[]{1, 0} : new float[]{0, 1});
        return server;
    }
}
