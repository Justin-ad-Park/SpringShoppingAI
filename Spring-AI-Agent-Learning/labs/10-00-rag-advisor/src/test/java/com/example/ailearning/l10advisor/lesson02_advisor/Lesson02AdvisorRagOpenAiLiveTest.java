package com.example.ailearning.l10advisor.lesson02_advisor;

import com.example.ailearning.testsupport.output.TestNamePrinter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.ai.openai.http.okhttp.OpenAiHttpClientBuilderCustomizer;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.SearchRequest;
import okio.Buffer;
import tools.jackson.databind.ObjectMapper;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

// 실제 OpenAI를 호출합니다. 저장소 루트 .env를 사용하며 API 사용량이 발생합니다.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.ai.openai.timeout=30s"
})
@Import(Lesson02AdvisorRagOpenAiLiveTest.RequestBodyOutputConfiguration.class)
class Lesson02AdvisorRagOpenAiLiveTest {
    @BeforeEach
    void 테스트_이름_출력(TestInfo testInfo) {
        TestNamePrinter.printTestName(testInfo);
    }

    @Autowired Lesson02AdvisorRagService service;
    @Autowired SimpleVectorStore policyVectorStore;
    @Autowired AtomicReference<String> chatRequestBody;

    @Test
    @Timeout(180)
    void 실제_OpenAI로_RAG_Advisor의_답변을_받는다() {
        String question = "미개봉 상품의 반품 기간은 며칠인가요?";
        // 비교용 검색은 하한 없이 점수를 관찰한다. 이 조회만큼 질문 임베딩이 한 번 더 발생한다.
        var candidates = policyVectorStore.similaritySearch(SearchRequest.builder()
                .query(question)
                .topK(1)
                .similarityThreshold(0.0)
                .build());
        for (var candidate : candidates) {
            System.out.printf("검색 후보: score=%s, text=%s%n", candidate.getScore(), candidate.getText());
        }
        assertThat(candidates).isNotEmpty();
        String answer = service.answer(question);
        System.out.printf("RAG Advisor 답변: %s%n", answer);
        // HTTP 전송 본문에서 Advisor가 실제 정책을 넣었는지 검사한다. 답변의 전체 문장은 고정하지 않는다.
        assertThat(answer).isNotBlank();
        assertThat(chatRequestBody.get()).isNotNull();
        String sentContent = new ObjectMapper().readTree(chatRequestBody.get())
                .path("messages").get(0).path("content").asString();
        assertThat(sentContent).contains(question, "가상 쇼핑몰 반품 정책", "수령 후 7일", "개봉 상품");
    }

    /** 이 Live 테스트에서만 실제 채팅 HTTP 요청 본문을 출력한다. */
    @TestConfiguration(proxyBeanMethods = false)
    static class RequestBodyOutputConfiguration {
        @Bean
        AtomicReference<String> chatRequestBody() {
            return new AtomicReference<>();
        }

        @Bean
        OpenAiHttpClientBuilderCustomizer printChatRequestBody(AtomicReference<String> chatRequestBody) {
            return builder -> builder.interceptor(chain -> {
                var request = chain.request();
                if (request.url().encodedPath().endsWith("/chat/completions") && request.body() != null) {
                    var buffer = new Buffer();
                    request.body().writeTo(buffer);
                    // 인증 헤더와 임베딩 요청은 출력하지 않는다. 전송 본문은 변경하지 않는다.
                    String requestJson = buffer.readUtf8();
                    chatRequestBody.set(requestJson);
                    System.out.println("OpenAI 채팅 RequestBody:");
                    System.out.println(new ObjectMapper().readTree(requestJson).toPrettyString());
                }
                return chain.proceed(request);
            });
        }
    }

}
