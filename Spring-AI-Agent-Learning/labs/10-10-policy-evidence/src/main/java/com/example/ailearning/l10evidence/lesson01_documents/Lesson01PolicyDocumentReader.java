package com.example.ailearning.l10evidence.lesson01_documents;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** 파일 읽기·정책 형식 검사·검색 문서 변환을 한 번의 호출로 제공한다. 색인이나 검색은 하지 않는다. */
@Component
public class Lesson01PolicyDocumentReader {
    private final Resource policyFile;
    private final ObjectMapper objectMapper;

    public Lesson01PolicyDocumentReader(@Value("classpath:policies.json") Resource policyFile, ObjectMapper objectMapper) {
        this.policyFile = policyFile;
        this.objectMapper = objectMapper;
    }

    public List<Document> readDocuments() throws IOException {
        PolicyArticle[] policies;
        try (var input = policyFile.getInputStream()) {
            policies = objectMapper.readValue(input, PolicyArticle[].class);
        }
        if (policies == null || policies.length == 0) {
            throw new IllegalArgumentException("정책 파일에 정책을 한 건 이상 준비하세요.");
        }
        if (Arrays.stream(policies).anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("정책 항목에 null을 넣을 수 없습니다.");
        }
        long distinctIdCount = Arrays.stream(policies)
                .map(PolicyArticle::id)
                .distinct()
                .count();
        if (distinctIdCount != policies.length) {
            throw new IllegalArgumentException("정책 ID는 중복될 수 없습니다.");
        }
        return Arrays.stream(policies)
                .map(PolicyArticle::toDocument)
                .toList();
    }
}
