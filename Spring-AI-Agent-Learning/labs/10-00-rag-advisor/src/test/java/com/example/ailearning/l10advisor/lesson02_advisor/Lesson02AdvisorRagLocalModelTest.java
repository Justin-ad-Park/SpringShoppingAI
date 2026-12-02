package com.example.ailearning.l10advisor.lesson02_advisor;

import com.example.ailearning.testsupport.output.TestNamePrinter;
import com.example.ailearning.testsupport.output.TestOutput;
import com.example.ailearning.testsupport.http.LocalTestHttpClient;
import com.example.ailearning.testsupport.model.OpenAiStubServer;
import static com.example.ailearning.testsupport.model.OpenAiChatStub.createAssistantTextMessage;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import java.net.http.HttpResponse;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.config.import=")
class Lesson02AdvisorRagLocalModelTest {
    private final TestOutput output = new TestOutput();

    @RegisterExtension
    final LocalTestHttpClient appClient = new LocalTestHttpClient(() -> this.port, output);

    @BeforeEach
    void 테스트_이름_출력(TestInfo testInfo) {
        TestNamePrinter.printTestName(testInfo);
    }

    static final OpenAiStubServer MODEL = createModelServer();
    @Value("${local.server.port}") int port;
    @DynamicPropertySource static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.ai.openai.api-key", () -> "local-test-key");
        registry.add("spring.ai.openai.chat.options.model", () -> "learning-model");
        registry.add("spring.ai.openai.embedding.options.model", () -> "learning-embedding");
        registry.add("spring.ai.openai.base-url", MODEL::getBaseUrl);
    }
    @BeforeEach void reset() { MODEL
            .chat()
            .resetResponsesAndRequests(); }
    @AfterAll static void stop() { MODEL.close(); }

    @Test void 반품_기간을_물으면_검색한_정책을_모델에_보낸다() throws Exception {
        // Given: RAG Advisor가 받을 가짜 모델의 최종 답변 설정
        MODEL
                .chat()
                .setResponseMessage(createAssistantTextMessage("미개봉 반품은 7일 이내입니다."));

        // When: 정책 질문을 Advisor RAG API에 전달
        var response = ask("미개봉 반품 기간");

        // Then: 문서 임베딩과 검색 근거가 실제 모델 요청에 연결됐는지 검증
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("7일");
        assertThat(MODEL.chat().getRequests()).hasSize(1);
        assertThat(MODEL.chat().getRequests().getFirst().path("messages").toString()).contains("가상 쇼핑몰 반품 정책", "7일");
        assertThat(MODEL.embeddings().getRequests().toString()).contains("가상 쇼핑몰", "미개봉 반품 기간");
    }
    @Test void 기본_RAG_Advisor는_검색_결과가_없어도_모델을_호출한다() throws Exception {
        // Given: 검색 근거가 없는 질문에 대한 가짜 모델 답변 설정
        MODEL
                .chat()
                .setResponseMessage(createAssistantTextMessage("관련 근거가 없습니다."));

        // When: 관련 문서가 없는 질문을 기본 RAG Advisor에 전달
        var response = ask("우주 여행");

        // Then: 검색 근거가 없어도 모델을 호출하되 관련 정책을 프롬프트에 넣지 않는지 검증
        output.printValue("채팅 모델 요청 수", MODEL.chat().getRequests().size());
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(MODEL.chat().getRequests()).hasSize(1);
        assertThat(MODEL.chat().getRequests().getFirst().path("messages").toString()).doesNotContain("수령 후 7일");
    }
    @Test void 공백_질문은_모델을_호출하지_않는다() throws Exception {
        assertThat(ask(" ").statusCode()).isEqualTo(400);
        assertThat(MODEL.chat().getRequests()).isEmpty();
    }
    HttpResponse<String> ask(String question) throws Exception {
        return appClient.postText("/api/advisor-rag", question);
    }

    private static OpenAiStubServer createModelServer() {
        var server = new OpenAiStubServer();
        server
                .embeddings()
                .setVectorFunction(text -> {
                    // 정책 문서 [0,1,0]과 유사도 0.6인 질문: 정확히 일치하지 않아도 하한 0.5를 통과해야 한다.
                    if (text.equals("미개봉 반품 기간")) return new float[]{0.8f, 0.6f, 0};
                    if (text.contains("배송") || text.contains("운송")) return new float[]{1, 0, 0};
                    if (text.contains("반품") || text.contains("개봉")) return new float[]{0, 1, 0};
                    return new float[]{0, 0, 1};
                });
        server
                .chat()
                .setTokenUsage(10, 5);
        return server;
    }
}
