package com.example.ailearning.l10keywords.lesson09_keywords;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import com.example.ailearning.l10keywords.qdrant.QdrantPolicyStore;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.document.Document;
import org.springframework.ai.model.transformer.KeywordMetadataEnricher;
import org.springframework.ai.reader.TextReader;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

/** 정책 파일을 읽고 키워드를 추출한 뒤, 검색에 필요한 색인과 문서를 Qdrant에 저장한다. */
@Service
public class Lesson09PolicyIndexingService {
    private static final String KEYWORD_EXTRACTION_INSTRUCTION = """
            다음 쇼핑 정책에서 한국어 키워드를 3~5개 추출하세요.
            첫 키워드는 제목과 본문에 등장하는 큰 주제를 나타내는 단일 명사로 작성하세요.
            나머지는 핵심 조건을 나타내는 명사로 작성하세요.
            복합 어구는 핵심 명사로 나누세요. 예를 들어 '배송 기간'은 '배송, 기간'으로 작성하세요.
            정책에 실제 등장하는 명사를 우선 사용하고, 설명이나 목록 기호 없이 쉼표로만 구분하세요.

            정책 원문:
            {context_str}
            """;

    private final KeywordMetadataEnricher keywordMetadataEnricher;
    private final QdrantPolicyStore policyStore;

    public Lesson09PolicyIndexingService(ChatModel chatModel, QdrantPolicyStore policyStore) {
        keywordMetadataEnricher = new KeywordMetadataEnricher(
                chatModel, new PromptTemplate(KEYWORD_EXTRACTION_INSTRUCTION));
        this.policyStore = policyStore;
    }

    /** 학습용으로 기존 컬렉션을 삭제하고 매번 새로 색인한다. 상용 서비스에서는 시작 시 데이터를 삭제하면 안 된다. */
    public void recreatePolicyIndex() throws IOException {
        policyStore.recreateCollection();
        List<Document> policies = readPolicies();
        List<Document> policiesWithKeywords = enrichKeywords(policies);
        policyStore.storePolicies(policiesWithKeywords);
    }

    /** 파일 하나가 정책 하나다. 각 정책이 짧으므로 이번 실습에서는 청크로 나누지 않는다. */
    private List<Document> readPolicies() throws IOException {
        var resources = new PathMatchingResourcePatternResolver().getResources("classpath:policies/*.txt");
        Arrays.sort(resources, Comparator.comparing(resource -> resource.getFilename()));
        List<Document> policies = new ArrayList<>();
        for (var resource : resources) {
            String policyId = resource.getFilename().replace(".txt", "");
            Document policy = new TextReader(resource).read().getFirst();
            policies.add(policy.mutate()
                    // Spring AI의 QdrantVectorStore에 맞춰 파일명에서 매번 같은 UUID를 만든다.
                    .id(UUID.nameUUIDFromBytes(policyId.getBytes(StandardCharsets.UTF_8)).toString())
                    .metadata("policy_id", policyId)
                    .metadata("title", policy.getText().lines().findFirst().orElseThrow())
                    .build());
        }
        return policies;
    }

    private List<Document> enrichKeywords(List<Document> policies) {
        // Spring AI가 각 문서에 모델을 한 번씩 호출하고 excerpt_keywords 문자열을 추가한다.
        List<Document> enrichedPolicies = keywordMetadataEnricher.apply(policies);
        for (Document policy : enrichedPolicies) {
            String extractedKeywords = (String) policy.getMetadata().get("excerpt_keywords");
            String policyId = (String) policy.getMetadata().get("policy_id");
            // 모델의 원문은 남기고, 배열 원소 검색에 사용할 목록을 별도 필드에 저장한다.
            policy.getMetadata().put("keywords", parseKeywords(extractedKeywords, policyId));
        }
        return enrichedPolicies;
    }

    /** 추출 문자열을 검증하고 공백·빈 원소·중복을 정리한 목록으로 바꾼다. */
    private List<String> parseKeywords(String extractedKeywords, String policyId) {
        if (extractedKeywords == null || extractedKeywords.isBlank()) {
            throw new IllegalStateException("키워드 추출 결과가 없습니다: " + policyId);
        }
        List<String> keywords = Arrays.stream(extractedKeywords.split(","))
                .map(String::strip)
                .filter(keyword -> !keyword.isEmpty())
                .distinct()
                .toList();
        if (keywords.isEmpty()) {
            throw new IllegalStateException("검색 가능한 키워드가 없습니다: " + policyId);
        }
        return keywords;
    }
}
