package com.example.ailearning.l10modular.lesson08_modular;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class Lesson08ModularRagController {
    private final Lesson08ModularRagService modularRagService;

    public Lesson08ModularRagController(Lesson08ModularRagService modularRagService) {
        this.modularRagService = modularRagService;
    }

    @PostMapping(path = "/api/rag/modular", consumes = MediaType.TEXT_PLAIN_VALUE)
    public Lesson08ModularRagService.Reply answer(@RequestBody @NotBlank @Size(max = 2000) String customerQuestion) {
        return modularRagService.answer(customerQuestion);
    }
}
