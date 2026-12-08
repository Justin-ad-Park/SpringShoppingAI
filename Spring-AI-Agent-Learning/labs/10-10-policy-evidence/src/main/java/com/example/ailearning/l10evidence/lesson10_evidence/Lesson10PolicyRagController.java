package com.example.ailearning.l10evidence.lesson10_evidence;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class Lesson10PolicyRagController {
    private final Lesson10PolicyRagService ragService;

    public Lesson10PolicyRagController(Lesson10PolicyRagService ragService) {
        this.ragService = ragService;
    }

    @PostMapping("/api/rag/evidence")
    public PolicyRagResult answer(@Valid @RequestBody PolicyQuestion question) {
        return ragService.answer(question);
    }
}
