package com.example.ailearning.l10reload.lesson07_reload;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Service;

@Service
public class Lesson07PolicyReloadService {
    public static final String BEFORE_PATH = "policies/before/";
    public static final String AFTER_PATH = "policies/after/";

    public record PolicyMatch(String id, String text, String source) {}

    private final EmbeddingModel embeddingModel;
    private final ResourcePatternResolver resourcePatternResolver;
    private volatile VectorStore activePolicyStore;

    public Lesson07PolicyReloadService(EmbeddingModel embeddingModel,
            ResourcePatternResolver resourcePatternResolver) throws IOException {
        this.embeddingModel = embeddingModel;
        this.resourcePatternResolver = resourcePatternResolver;
        loadPolicies();
    }

    public int loadPolicies() throws IOException {
        return loadPolicies(BEFORE_PATH);
    }

    public synchronized int loadPolicies(String policyFolder) throws IOException {
        List<Document> policyDocuments = readPolicyDocuments(policyFolder);
        VectorStore newPolicyStore = SimpleVectorStore.builder(embeddingModel)
                .build();
        // 새 원문과 벡터를 모두 준비한 뒤 검색에 사용할 저장소를 바꾼다.
        newPolicyStore.add(policyDocuments);
        activePolicyStore = newPolicyStore;
        return policyDocuments.size();
    }

    public List<PolicyMatch> searchPolicies(String question) {
        return activePolicyStore
                .similaritySearch(SearchRequest.builder()
                        .query(question)
                        .topK(1)
                        .similarityThreshold(0.65)
                        .build())
                .stream()
                .map(document -> new PolicyMatch(document.getId(), document.getText(),
                        (String) document.getMetadata().get("source")))
                .toList();
    }

    private List<Document> readPolicyDocuments(String policyFolder) throws IOException {
        var policyFiles = resourcePatternResolver.getResources("classpath*:" + policyFolder + "*.md");
        if (policyFiles.length == 0) {
            throw new IOException("정책 파일을 찾을 수 없습니다. " + policyFolder);
        }

        List<Document> documents = new ArrayList<>();
        for (var policyFile : policyFiles) {
            String fileName = policyFile.getFilename();
            String policyId = fileName.substring(0, fileName.length() - ".md".length());
            String policyText = policyFile.getContentAsString(StandardCharsets.UTF_8).strip();
            if (policyText.isBlank()) {
                throw new IOException("정책 본문이 비었습니다. " + fileName);
            }
            documents.add(Document.builder()
                    .id(policyId)
                    .text(policyText)
                    .metadata(Map.of("source", policyFolder + fileName))
                    .build());
        }
        return documents;
    }
}
