package com.example.ailearning.l10followup.lesson06_memory;

import static com.example.ailearning.testsupport.model.OpenAiChatStub.createAssistantTextMessage;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.ailearning.testsupport.model.OpenAiStubServer;
import com.example.ailearning.testsupport.output.TestNamePrinter;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = "spring.config.import=")
class Lesson06MemoryFollowUpRagLocalModelTest {
    private static final String CONVERSATION_ID = "return-counsel";
    private static final String FIRST_QUESTION = "미개봉 상품의 반품 기간은?";
    private static final String FIRST_ANSWER = "수령 후 7일 이내입니다.";
    private static final String FOLLOW_UP_QUESTION = "그럼 개봉했으면?";
    private static final String SEARCH_QUESTION = "개봉한 상품의 반품 조건은 무엇인가요?";
    private static final String FINAL_ANSWER = "개봉 상품은 단순 변심 반품이 불가합니다. 불량·오배송의 경우에는 별도로 확인합니다.";
    private static final OpenAiStubServer MODEL = createModelServer();

    @Autowired Lesson06MemoryFollowUpRagService service;
    @Autowired ChatMemory chatMemory;

    @DynamicPropertySource
    static void modelProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.ai.openai.api-key", () -> "local-test-key");
        registry.add("spring.ai.openai.chat.options.model", () -> "learning-model");
        registry.add("spring.ai.openai.embedding.options.model", () -> "learning-embedding");
        registry.add("spring.ai.openai.base-url", MODEL::getBaseUrl);
    }

    @BeforeEach
    void 테스트_준비(TestInfo testInfo) {
        TestNamePrinter.printTestName(testInfo);
        chatMemory.clear(CONVERSATION_ID);
        MODEL.chat().resetResponsesAndRequests();
    }

    @AfterAll
    static void 서버_종료() {
        MODEL.close();
    }

    @Test
    void 같은_대화의_이전_메시지를_읽고_검색용_문장_없이_최종_답변을_저장한다() {
        // Given: 첫 답변, 후속 질문 재작성, 후속 답변을 순서대로 준비한다.
        MODEL
                .chat()
                .setResponseSequence(
                        createAssistantTextMessage("""
                                {"answerable":true,"answer":"수령 후 7일 이내입니다.","sourceIds":["return-sealed"]}
                                """),
                        createAssistantTextMessage("""
                                {"question":"개봉한 상품의 반품 조건은 무엇인가요?"}
                                """),
                        createAssistantTextMessage("""
                                {"answerable":true,"answer":"개봉 상품은 단순 변심 반품이 불가합니다. 불량·오배송의 경우에는 별도로 확인합니다.","sourceIds":["return-opened"]}
                                """));

        // When: 호출자는 같은 대화 ID와 현재 질문만 넘긴다.
        var firstReply = service.answer(CONVERSATION_ID, FIRST_QUESTION);
        var followUpReply = service.answer(CONVERSATION_ID, FOLLOW_UP_QUESTION);

        // Then: 검색용 문장은 임베딩 요청에, 고객의 메시지는 메모리와 채팅 요청에 들어간다.
        var chatRequests = MODEL.chat().getRequests();
        assertThat(chatRequests).hasSize(3);
        var rewriteMessages = chatRequests.get(1).path("messages");
        var answerMessages = chatRequests.get(2).path("messages");
        var searchInput = MODEL.embeddings().getRequests().getLast().path("input");
        var storedMessages = chatMemory.get(CONVERSATION_ID);

        System.out.println("후속 질문에 사용한 검색 문장: " + searchInput);
        System.out.println("ChatMemory에 저장된 고객 메시지:");
        storedMessages.forEach(message -> System.out.printf("%s: %s%n", message.getMessageType(), message.getText()));

        assertThat(rewriteMessages.toString()).contains(FIRST_QUESTION, FIRST_ANSWER, FOLLOW_UP_QUESTION);
        assertThat(searchInput.toString()).contains(SEARCH_QUESTION);
        assertThat(answerMessages.toString()).contains(FIRST_QUESTION, FIRST_ANSWER, FOLLOW_UP_QUESTION, "[return-opened]")
                .doesNotContain(SEARCH_QUESTION);
        assertThat(firstReply.answer()).isEqualTo(FIRST_ANSWER);
        assertThat(followUpReply.status()).isEqualTo("ANSWERED");
        assertThat(followUpReply.answer()).isEqualTo(FINAL_ANSWER);
        assertThat(storedMessages).extracting(Message::getMessageType)
                .containsExactly(MessageType.USER, MessageType.ASSISTANT, MessageType.USER, MessageType.ASSISTANT);
        assertThat(storedMessages).extracting(Message::getText)
                .containsExactly(FIRST_QUESTION, FIRST_ANSWER, FOLLOW_UP_QUESTION, FINAL_ANSWER);
    }

    @Test
    void 출처가_확인되지_않으면_모델_답변_대신_고객에게_보인_안내를_저장한다() {
        MODEL
                .chat()
                .setResponseMessage(createAssistantTextMessage("""
                        {"answerable":true,"answer":"60일간 반품 가능합니다.","sourceIds":["unknown-policy"]}
                        """));

        var reply = service.answer(CONVERSATION_ID, FIRST_QUESTION);
        var storedMessages = chatMemory.get(CONVERSATION_ID);

        System.out.println("고객에게 보인 안내: " + reply.answer());
        System.out.println("메모리에 저장된 답변: " + storedMessages.getLast().getText());
        assertThat(reply.status()).isEqualTo("INVALID_CITATION");
        assertThat(storedMessages).extracting(Message::getText).containsExactly(FIRST_QUESTION, reply.answer());
        assertThat(reply.answer()).doesNotContain("60일");
    }

    private static OpenAiStubServer createModelServer() {
        var server = new OpenAiStubServer();
        server.embeddings().setVectorFunction(text -> {
            if (text.equals(SEARCH_QUESTION)) {
                // 재작성한 질문과 개봉 반품 정책의 코사인 유사도가 0.60이 되도록 구성한다.
                return new float[]{0, 0.6f, 0, 0.8f};
            }
            if (text.contains("미개봉")) {
                return new float[]{1, 0, 0, 0};
            }
            if (text.contains("개봉")) {
                return new float[]{0, 1, 0, 0};
            }
            return new float[]{0, 0, 1, 0};
        });
        return server;
    }
}
