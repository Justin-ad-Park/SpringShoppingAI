package com.example.ailearning.l08advisors.lesson09_sessionmemory;

import com.example.ailearning.testsupport.model.OpenAiStubServer;
import com.example.ailearning.testsupport.output.TestNamePrinter;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static com.example.ailearning.testsupport.model.OpenAiChatStub.createAssistantTextMessage;
import static com.example.ailearning.testsupport.model.OpenAiChatStub.createAssistantToolCallMessage;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = Lesson09SessionMemoryLocalModelTest.ModelConfiguration.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = "spring.config.import=")
@ActiveProfiles("test")
class Lesson09SessionMemoryLocalModelTest {
    private static final OpenAiStubServer MODEL = new OpenAiStubServer();

    @Autowired
    ChatModel chatModel;

    @TestConfiguration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    static class ModelConfiguration {}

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
    void 고객_질문_한_번에_모델을_두_번_호출하고_도구_메시지도_세션에_저장한다() {
        // Given: 첫 응답은 가격 조회 요청, 두 번째 응답은 최종 답변이다.
        String sessionId = "tea-price";
        String question = "허브티 가격은 얼마인가요?";
        MODEL
                .chat()
                .setResponseSequence(
                        createAssistantToolCallMessage("price-1", "getTeaPrice", "{\"productName\":\"허브티\"}"),
                        createAssistantTextMessage("허브티 가격은 12000원입니다."));
        SessionService sessionService = DefaultSessionService.builder()
                .sessionRepository(InMemorySessionRepository.builder().build())
                .build();
        var service = new Lesson09SessionMemoryChatService(chatModel, sessionService);

        // When: 서비스에는 고객 질문을 한 번만 전달한다.
        String answer = service.chat(sessionId, question);

        // Then: 실제 모델 요청 횟수와 그 요청에서 세션에 저장된 메시지를 확인한다.
        var modelRequests = MODEL.chat().getRequests();
        var messages = sessionService.getActiveMessages(sessionId);
        System.out.println("모델 호출 횟수: " + modelRequests.size());
        assertThat(modelRequests).hasSize(2);
        assertThat(messages).extracting(Message::getMessageType)
                .containsExactly(MessageType.USER, MessageType.ASSISTANT, MessageType.TOOL, MessageType.ASSISTANT);

        var toolCall = ((AssistantMessage) messages.get(1)).getToolCalls().getFirst();
        var toolResult = ((ToolResponseMessage) messages.get(2)).getResponses().getFirst();
        System.out.println("고객 질문: " + messages.getFirst().getText());
        System.out.printf("도구 호출 요청: %s(%s)%n", toolCall.name(), toolCall.arguments());
        System.out.println("도구 실행 결과: " + toolResult.responseData());
        System.out.println("최종 답변: " + messages.getLast().getText());

        assertThat(messages.getFirst().getText()).isEqualTo(question);
        assertThat(toolCall.name()).isEqualTo("getTeaPrice");
        assertThat(toolCall.arguments()).contains("허브티");
        assertThat(toolResult.id()).isEqualTo(toolCall.id());
        assertThat(toolResult.responseData()).contains("12000");
        assertThat(messages.getLast().getText()).isEqualTo(answer);

        // 두 번째 모델 요청의 도구 결과와 세션에 남은 결과를 비교한다.
        var sentToolResult = modelRequests.getLast()
                .path("messages")
                .valueStream()
                .filter(message -> message.path("role").asString().equals("tool"))
                .findFirst()
                .orElseThrow();
        assertThat(sentToolResult.path("tool_call_id").asString()).isEqualTo(toolResult.id());
        assertThat(sentToolResult.path("content").asString()).isEqualTo(toolResult.responseData());
    }
}
