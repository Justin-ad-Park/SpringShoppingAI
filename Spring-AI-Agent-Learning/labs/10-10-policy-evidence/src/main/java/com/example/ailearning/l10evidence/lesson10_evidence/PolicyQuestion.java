package com.example.ailearning.l10evidence.lesson10_evidence;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.ArrayList;
import java.util.List;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;

/** 현재 질문과 호출자가 전달한 이전 대화. 이 실습은 서버에 대화를 저장하지 않는다. */
public record PolicyQuestion(@NotBlank String question, List<@Valid PreviousTurn> previousTurns) {
    public record PreviousTurn(@NotBlank String question, @NotBlank String answer) {}

    public PolicyQuestion {
        if (previousTurns == null) {
            previousTurns = List.of();
        }
        previousTurns = List.copyOf(previousTurns);
    }

    public List<Message> historyMessages() {
        List<Message> messages = new ArrayList<>();
        for (var turn : previousTurns) {
            messages.add(new UserMessage(turn.question()));
            messages.add(new AssistantMessage(turn.answer()));
        }
        return messages;
    }
}
