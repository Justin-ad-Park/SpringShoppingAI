package com.example.ailearning.l10evidence.lesson01_documents;

import java.util.Map;
import java.util.stream.Stream;
import org.springframework.ai.document.Document;

/** 정책 한 건. 조건·규정·예외가 함께 있어야 문서 일부만 검색되어도 적용 범위를 알 수 있다. */
public record PolicyArticle(String id, String category, String title, String conditions,
                            String rule, String exceptions) {
    public PolicyArticle {
        if (Stream.of(id, category, title, conditions, rule, exceptions)
                .anyMatch(field -> field == null || field.isBlank())) {
            throw new IllegalArgumentException("정책의 ID·카테고리·제목·조건·규정·예외를 모두 입력하세요.");
        }
    }

    public Document toDocument() {
        String sourcePath = category + " > " + title;
        String policyText = """
                제목: %s
                적용 조건: %s
                규정: %s
                예외·제한: %s
                출처: %s
                """.formatted(title, conditions, rule, exceptions, sourcePath);
        return Document.builder()
                .id(id)
                .text(policyText)
                .metadata(Map.of("category", category, "title", title, "sourcePath", sourcePath))
                .build();
    }
}
