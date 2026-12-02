package com.example.ailearning.l10modular.lesson08_trace;

import com.example.ailearning.l10modular.lesson08_modular.Lesson08ModularRagServiceForTrace;
import com.example.ailearning.testsupport.model.OpenAiStubServer;
import com.example.ailearning.testsupport.output.TestNamePrinter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.ai.decision.DecisionModel;
import org.springframework.ai.decision.DecisionPrompt;
import org.springframework.ai.decision.DecisionResponse;
import org.springframework.ai.decision.answer.YesNoAnswer;
import org.springframework.ai.decision.input.FieldsInput;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static com.example.ailearning.testsupport.model.OpenAiChatStub.createAssistantTextMessage;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = Lesson08ModularRagTraceLocalModelTest.ModelConfiguration.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"spring.config.import=", "spring.ai.model.decision=none",
                "spring.ai.openai.api-key=local-test-key", "spring.ai.openai.chat.options.model=learning-chat",
                "spring.ai.openai.embedding.options.model=learning-embedding"})
@ExtendWith(OutputCaptureExtension.class)
class Lesson08ModularRagTraceLocalModelTest {
    private static final OpenAiStubServer MODEL = createModelStub();
    private static final String QUESTION = """
            제가 직접 주문한 미개봉 상품입니다.
            받은 날부터 며칠 안에 반품을 신청할 수 있고, 주문 내역에서 어떤 메뉴를 눌러야 하나요?""";
    private static final String REWRITTEN = "일반 주문 미개봉 상품의 반품 신청 기간과 주문 내역 메뉴";
    private static final String EXPANSION_ONE = "미개봉 상품의 수령일 기준 반품 기한과 접수 방법";
    private static final String EXPANSION_TWO = "포장을 열지 않은 상품의 반품 기한과 주문 상세 화면 메뉴";
    private static final String ANSWER = "수령 후 14일 이내에 주문 내역의 ‘반품 접수’ 메뉴에서 신청하세요.";

    @Autowired Lesson08ModularRagServiceForTrace traceService;

    @Configuration(proxyBeanMethods = false)
    @TestComponent
    @EnableAutoConfiguration
    @Import(Lesson08ModularRagServiceForTrace.class)
    static class ModelConfiguration {
        @Bean
        DecisionModel traceDecisionModel() {
            return Lesson08ModularRagTraceLocalModelTest::fixedDecision;
        }
    }

    private static OpenAiStubServer createModelStub() {
        var model = new OpenAiStubServer();
        // 서비스 생성자에서 정책을 임베딩하므로 테스트 시작 전에 벡터 응답을 정한다.
        model
                .embeddings()
                .setVectorFunction(text -> text.contains("반품") ? new float[]{1, 0} : new float[]{0, 1});
        return model;
    }

    @DynamicPropertySource
    static void modelAddress(DynamicPropertyRegistry registry) {
        registry.add("spring.ai.openai.base-url", MODEL::getBaseUrl);
    }

    @BeforeEach
    void 테스트_이름_출력(TestInfo testInfo) {
        TestNamePrinter.printTestName(testInfo);
    }

    @AfterAll
    static void 모델_대역_종료() {
        MODEL.close();
    }

    @Test
    void 미개봉_반품_질문의_검색부터_최종_답변까지_단계별_결과를_출력한다(CapturedOutput console) throws IOException {
        MODEL
                .chat()
                .setResponseSequence(
                        createAssistantTextMessage(REWRITTEN),
                        createAssistantTextMessage(EXPANSION_ONE + "\n" + EXPANSION_TWO),
                        createAssistantTextMessage(ANSWER));
        String sealedReturnPolicyBody = new ClassPathResource("policies/trace/return-sealed.md")
                .getContentAsString(StandardCharsets.UTF_8)
                .strip();

        var reply = traceService.answer(QUESTION);

        String originalQuestionLine = QUESTION.replace('\n', ' ');
        assertThat(console.getOut()).containsSubsequence(
                "[1. 재작성] " + REWRITTEN,
                "[2. 검색 표현] " + originalQuestionLine,
                "[2. 검색 표현] " + REWRITTEN,
                "[2. 검색 표현] " + EXPANSION_ONE,
                "[2. 검색 표현] " + EXPANSION_TWO,
                "[3. 벡터 검색]", "[4. 결과 병합]", "[5. 선별]",
                "[6. 재정렬] [return-sealed=0.98, return-guide=0.75]",
                "[7. 전달할 정책 원문] return-sealed", sealedReturnPolicyBody,
                "[8. 최종 답변] " + ANSWER);
        for (String searchQuestion : List.of(originalQuestionLine, REWRITTEN, EXPANSION_ONE, EXPANSION_TWO)) {
            assertThat(console.getOut()).contains("[3. 벡터 검색] " + searchQuestion + " → ");
        }
        assertThat(MODEL.embeddings().getRequests())
                .anySatisfy(request -> assertThat(request.path("input").get(0).asString()).isEqualTo(QUESTION));

        assertThat(reply.answer()).isEqualTo(ANSWER);
        assertThat(reply.policyContext()).extracting(Lesson08ModularRagServiceForTrace.PolicyContext::id)
                .containsExactly("return-sealed");
        var modelRequests = MODEL.chat().getRequests();
        assertThat(modelRequests).hasSize(3);
        String finalPrompt = modelRequests.getLast().path("messages").get(1).path("content").asString();
        assertThat(finalPrompt).contains(QUESTION, sealedReturnPolicyBody)
                .doesNotContain("미개봉 반품 도움말 목차", "일반 주문 미개봉 반품 안내");
    }

    // 문서를 선별하고 재정렬하는 코드는 Spring AI가 실행하며 모델의 판정만 고정한다.
    private static DecisionResponse fixedDecision(DecisionPrompt prompt) {
        var input = (FieldsInput) prompt.getInstructions();
        String passage = (String) input.getFields().get("passage");
        var response = DecisionResponse.builder(prompt);
        for (String question : prompt.getQuestions().keySet()) {
            double probability = switch (question) {
                case "contains_prompt_injection", "contradicts_query_premise" -> 0.01;
                case "is_relevant" -> 0.95;
                case "contains_answer_evidence" -> passage.contains("반품 도움말 목차") ? 0.05 : 0.95;
                case "answers_query" -> passage.contains("반품 접수’ 메뉴") ? 0.98 : 0.75;
                default -> throw new IllegalArgumentException("준비하지 않은 판정 질문: " + question);
            };
            response.answer(question, YesNoAnswer.builder().probability(probability).build());
        }
        return response.build();
    }
}
