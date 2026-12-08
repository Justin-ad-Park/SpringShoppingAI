package com.example.ailearning.l10evidence.lesson03_answer;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class Lesson03PolicyRagController {
    private final Lesson03PolicyRagService ragService;

    public Lesson03PolicyRagController(Lesson03PolicyRagService ragService) {
        this.ragService = ragService;
    }

    @PostMapping("/api/rag/evidence")
    public PolicyRagResult answer(@Valid @RequestBody PolicyQuestion question) {
        return ragService.answer(question);
    }
}
