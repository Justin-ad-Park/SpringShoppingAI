package com.example.ailearning.l10evidence.lesson05_followup;

import java.util.List;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.preretrieval.query.transformation.CompressionQueryTransformer;
import org.springframework.stereotype.Component;

/** 앞선 대화에서 생략된 대상이나 조건을 찾아 검색 질문을 보완한다. */
@Component
public class Lesson05FollowUpQuestionRewriter {
    private final CompressionQueryTransformer followUpQuestionTransformer;

    public Lesson05FollowUpQuestionRewriter(CompressionQueryTransformer followUpQuestionTransformer) {
        this.followUpQuestionTransformer = followUpQuestionTransformer;
    }

    public String rewriteForSearch(String question, List<Message> history) {
        if (history.isEmpty()) {
            return question;
        }
        var conversationQuery = Query.builder()
                .text(question)
                .history(history)
                .build();
        return followUpQuestionTransformer.transform(conversationQuery).text();
    }
}
