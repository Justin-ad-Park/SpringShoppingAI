package com.example.ailearning.l10followup.lesson06_followup;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class Lesson06FollowUpRagController {
    public record FollowUpQuestion(
            @NotBlank String previousQuestion, @NotBlank String previousAnswer, @NotBlank String currentQuestion) {}

    private final Lesson06FollowUpRagService followUpRagService;

    public Lesson06FollowUpRagController(Lesson06FollowUpRagService followUpRagService) {
        this.followUpRagService = followUpRagService;
    }

    @PostMapping("/api/rag/follow-up")
    public Lesson06FollowUpRagService.Reply answer(@Valid @RequestBody FollowUpQuestion question) {
        return followUpRagService.answer(question.previousQuestion(), question.previousAnswer(), question.currentQuestion());
    }
}
