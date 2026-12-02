package com.example.ailearning.l10followup.lesson06_memory;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.ailearning.testsupport.output.TestNamePrinter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.Timeout;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.ai.openai.timeout=30s")
class Lesson06MemoryFollowUpRagOpenAiLiveTest {
    @Autowired Lesson06MemoryFollowUpRagService service;
    @Autowired ChatMemory chatMemory;

    @BeforeEach
    void 테스트_이름_출력(TestInfo testInfo) {
        TestNamePrinter.printTestName(testInfo);
    }

    @Test
    @Timeout(180)
    void 실제_OpenAI로_후속_질문에_답하고_고객과_주고받은_메시지만_저장한다() {
        String conversationId = "return-live";
        String firstQuestion = "미개봉 상품의 반품 기간은?";
        String followUpQuestion = "그럼 개봉했으면?";

        var firstReply = service.answer(conversationId, firstQuestion);
        var followUpReply = service.answer(conversationId, followUpQuestion);
        System.out.println("후속 질문에 사용한 정책: " + followUpReply.sources().stream()
                .map(source -> source.id() + " (" + source.score() + ")")
                .toList());
        var storedMessages = chatMemory.get(conversationId);
        storedMessages.forEach(message -> System.out.printf("%s: %s%n", message.getMessageType(), message.getText()));

        assertThat(firstReply.status()).as("첫 질문의 처리 상태").isEqualTo("ANSWERED");
        assertThat(followUpReply.status()).as("후속 질문의 처리 상태").isEqualTo("ANSWERED");
        assertThat(followUpReply.sources()).anySatisfy(source -> assertThat(source.id()).isEqualTo("return-opened"));
        assertThat(storedMessages).extracting(Message::getText)
                .containsExactly(firstQuestion, firstReply.answer(), followUpQuestion, followUpReply.answer());
    }
}
