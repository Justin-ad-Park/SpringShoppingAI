package com.example.ailearning.l10reload.lesson07_reload;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/policies")
public class Lesson07PolicyReloadController {
    private final Lesson07PolicyReloadService policyReloadService;

    public Lesson07PolicyReloadController(Lesson07PolicyReloadService policyReloadService) {
        this.policyReloadService = policyReloadService;
    }

    @GetMapping("/search")
    public List<Lesson07PolicyReloadService.PolicyMatch> search(@RequestParam @NotBlank String question) {
        return policyReloadService.searchPolicies(question);
    }

    @PostMapping("/reload/{version}")
    public Map<String, Integer> reload(@PathVariable String version) throws IOException {
        String policyFolder = switch (version) {
            case "before" -> Lesson07PolicyReloadService.BEFORE_PATH;
            case "after" -> Lesson07PolicyReloadService.AFTER_PATH;
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "before 또는 after를 지정하세요.");
        };
        return Map.of("loadedPolicies", policyReloadService.loadPolicies(policyFolder));
    }
}
