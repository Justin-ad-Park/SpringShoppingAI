package com.example.ailearning.l08advisors.lesson09_sessionmemory;

import com.example.ailearning.l08advisors.lesson08_memoryorder.TeaPriceTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionAdvisors;

/** 08-9에서 같은 허브티 가격 도구를 사용하며 대화는 세션에 보관한다. */
public class Lesson09SessionMemoryChatService {
    private final ChatClient chatClient;

    public Lesson09SessionMemoryChatService(ChatModel chatModel, SessionService sessionService) {
        this.chatClient = ChatClient.builder(chatModel)
                .defaultSystem("상품 가격은 반드시 제공된 도구로 확인한 뒤 답하세요.")
                .defaultTools(new TeaPriceTools())
                .defaultAdvisors(SessionAdvisors.builder(sessionService).build())
                .build();
    }

    public String chat(String sessionId, String question) {
        return chatClient
                .prompt()
                .user(question)
                .advisors(SessionAdvisors.session(sessionId))
                .call()
                .content();
    }
}
