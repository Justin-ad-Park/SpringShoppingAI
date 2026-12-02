package com.example.ailearning.l10modular.lesson08_modular;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.decision.DecisionModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.rag.generation.augmentation.ContextualQueryAugmenter;
import org.springframework.ai.rag.generation.augmentation.QueryAugmenter;
import org.springframework.ai.rag.postretrieval.document.DecisionDocumentFilter;
import org.springframework.ai.rag.postretrieval.document.DecisionDocumentReranker;
import org.springframework.ai.rag.postretrieval.document.DocumentPostProcessor;
import org.springframework.ai.rag.preretrieval.query.expansion.MultiQueryExpander;
import org.springframework.ai.rag.preretrieval.query.expansion.QueryExpander;
import org.springframework.ai.rag.preretrieval.query.transformation.QueryTransformer;
import org.springframework.ai.rag.preretrieval.query.transformation.RewriteQueryTransformer;
import org.springframework.ai.rag.retrieval.join.ConcatenationDocumentJoiner;
import org.springframework.ai.rag.retrieval.join.DocumentJoiner;
import org.springframework.ai.rag.retrieval.search.DocumentRetriever;
import org.springframework.ai.rag.retrieval.search.VectorStoreDocumentRetriever;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Service;

/** 10-08 선택 실습용 서비스. 이 빈을 처음 사용할 때 정책을 적재한다. */
@Service
@Lazy
public class Lesson08ModularRagServiceForTrace {
    private static final String TRACE_POLICY_DIRECTORY = "policies/trace/";
    private static final String ORIGINAL_CUSTOMER_QUESTION = "trace.originalCustomerQuestion";

    public record PolicyContext(String id, String source) {}
    public record Reply(String answer, List<PolicyContext> policyContext) {}

    private final ChatClient chatClient;
    private final RetrievalAugmentationAdvisor ragAdvisor;

    public Lesson08ModularRagServiceForTrace(ChatClient.Builder chatClientBuilder, EmbeddingModel embeddingModel,
            DecisionModel decisionModel, ResourcePatternResolver resourcePatternResolver,
            @Qualifier("applicationTaskExecutor") TaskExecutor taskExecutor) throws IOException {
        chatClient = chatClientBuilder.build();
        var searchQuestionClientBuilder = chatClientBuilder.clone();
        var policyVectorStore = SimpleVectorStore.builder(embeddingModel)
                .build();
        policyVectorStore.add(readPolicies(resourcePatternResolver));

        var queryRewriter = RewriteQueryTransformer.builder()
                .chatClientBuilder(searchQuestionClientBuilder)
                .build();
        var queryExpander = MultiQueryExpander.builder()
                .chatClientBuilder(searchQuestionClientBuilder)
                .numberOfQueries(2)
                .includeOriginal(true)
                .build();
        var policyRetriever = VectorStoreDocumentRetriever.builder()
                .vectorStore(policyVectorStore)
                .topK(3)
                // 세 후보를 넓게 검색해 Jev가 실제 답변 근거를 선별하는 과정을 살펴본다.
                .similarityThreshold(SearchRequest.SIMILARITY_THRESHOLD_ACCEPT_ALL)
                .build();
        var policyJoiner = new ConcatenationDocumentJoiner();
        var policyFilter = DecisionDocumentFilter.builder(decisionModel)
                .executor(taskExecutor)
                .failClosed(true)
                .build();
        // 선별을 통과한 모든 문서의 점수를 출력한 뒤 최종 한 건을 고른다.
        var policyReranker = DecisionDocumentReranker.builder(decisionModel)
                .executor(taskExecutor)
                .build();
        var policyContextAugmenter = ContextualQueryAugmenter.builder()
                .allowEmptyContext(false)
                .build();

        // 각 단계의 실행 결과를 콘솔에 출력하는 객체를 등록한다.
        ragAdvisor = RetrievalAugmentationAdvisor.builder()
                    .queryTransformers(withRewriteOutput(queryRewriter))
                .queryExpander(withExpansionOutput(queryExpander))
                .documentRetriever(withSearchOutput(policyRetriever))
                .documentJoiner(withJoinOutput(policyJoiner))
                .documentPostProcessors(withFilterOutput(policyFilter), withRankingOutput(policyReranker))
                .queryAugmenter(withSelectedPolicyOutput(policyContextAugmenter))
                .taskExecutor(taskExecutor)
                .build();
    }

    public Reply answer(String question) {
        System.out.println("[고객 질문] " + question);
        ChatResponse response = chatClient
                .prompt()
                .system("쇼핑 정책에서 확인한 내용만 한국어로 안내하세요.")
                .user(question)
                .advisors(spec -> spec.advisors(ragAdvisor)
                        .param(ORIGINAL_CUSTOMER_QUESTION, question))
                .call()
                .chatResponse();
        String answer = response.getResult().getOutput().getText();
        System.out.println("[8. 최종 답변] " + answer);
        return new Reply(answer, getPolicyContexts(response));
    }

    /** 답변에 사용한 정책의 ID와 파일 경로를 응답에 담는다. */
    private static List<PolicyContext> getPolicyContexts(ChatResponse chatResponse) {
        List<Document> selectedPolicies = chatResponse.getMetadata().get(RetrievalAugmentationAdvisor.DOCUMENT_CONTEXT);
        return selectedPolicies.stream()
                .map(policy -> new PolicyContext(policy.getId(), (String) policy.getMetadata().get("source")))
                .toList();
    }

    private static List<Document> readPolicies(ResourcePatternResolver resourcePatternResolver) throws IOException {
        var policyFiles = resourcePatternResolver.getResources("classpath*:" + TRACE_POLICY_DIRECTORY + "*.md");
        if (policyFiles.length == 0) {
            throw new IOException(TRACE_POLICY_DIRECTORY + " 폴더에서 정책 파일을 찾을 수 없습니다.");
        }
        List<Document> policies = new ArrayList<>();
        for (var policyFile : policyFiles) {
            String fileName = policyFile.getFilename();
            String policyId = fileName.substring(0, fileName.length() - ".md".length());
            String body = policyFile.getContentAsString(StandardCharsets.UTF_8).strip();
            policies.add(new Document(policyId, body, Map.of("source", TRACE_POLICY_DIRECTORY + fileName)));
        }
        return policies;
    }

    /** 재작성한 문장을 출력한 뒤 확장 단계에 넘기는 변환기를 만든다. */
    private static QueryTransformer withRewriteOutput(QueryTransformer queryRewriter) {
        return question -> {
            Query rewrittenQuestion = queryRewriter.transform(question);
            System.out.println("[1. 재작성] " + singleLine(rewrittenQuestion.text()));
            return rewrittenQuestion;
        };
    }

    /** 고객 원문을 재작성·확장 문장과 함께 검색 목록에 넣고 출력한다. */
    private static QueryExpander withExpansionOutput(QueryExpander queryExpander) {
        return rewrittenQuestion -> {
            String customerQuestionText = (String) rewrittenQuestion.context().get(ORIGINAL_CUSTOMER_QUESTION);
            Query customerQuestion = rewrittenQuestion.mutate().text(customerQuestionText).build();

            // 재작성이나 확장 결과에 똑같은 문장이 있으면 한 번만 검색한다.
            var searchQuestions = new LinkedHashSet<Query>();
            searchQuestions.add(customerQuestion);
            searchQuestions.addAll(queryExpander.expand(rewrittenQuestion));
            searchQuestions.forEach(question -> System.out.println("[2. 검색 표현] " + singleLine(question.text())));
            return List.copyOf(searchQuestions);
        };
    }

    /** 검색 문장과 그 문장으로 찾은 정책 ID를 출력하는 문서 검색기를 만든다. */
    private static DocumentRetriever withSearchOutput(DocumentRetriever policyRetriever) {
        return question -> {
            List<Document> foundPolicies = policyRetriever.retrieve(question);
            System.out.printf("[3. 벡터 검색] %s → %s%n", singleLine(question.text()), policyIds(foundPolicies));
            return foundPolicies;
        };
    }

    /** 검색 결과를 합치고 중복을 제거한 뒤 남은 정책 ID를 출력하는 병합기를 만든다. */
    private static DocumentJoiner withJoinOutput(DocumentJoiner policyJoiner) {
        return policiesPerQuestion -> {
            List<Document> candidates = policyJoiner.join(policiesPerQuestion);
            System.out.println("[4. 결과 병합] " + policyIds(candidates));
            return candidates;
        };
    }

    /** 선별 전과 후의 정책 ID를 나란히 출력하는 후처리기를 만든다. */
    private static DocumentPostProcessor withFilterOutput(DocumentPostProcessor policyFilter) {
        return (question, candidates) -> {
            List<Document> filteredPolicies = policyFilter.process(question, candidates);
            System.out.printf("[5. 선별] %s → %s%n", policyIds(candidates), policyIds(filteredPolicies));
            return filteredPolicies;
        };
    }

    /** 선별을 통과한 정책을 점수순으로 출력하고, 상위 한 건을 넘기는 후처리기를 만든다. */
    private static DocumentPostProcessor withRankingOutput(DocumentPostProcessor policyReranker) {
        return (question, filteredPolicies) -> {
            List<Document> rankedPolicies = policyReranker.process(question, filteredPolicies);
            var scores = rankedPolicies.stream()
                    .map(policy -> "%s=%s".formatted(policy.getId(),
                            policy.getMetadata().get(DecisionDocumentReranker.SCORE_METADATA_KEY)))
                    .toList();
            System.out.println("[6. 재정렬] " + scores);
            return rankedPolicies.stream().limit(1).toList();
        };
    }

    /** 선택된 정책의 ID와 본문을 출력하고 답변 모델의 입력을 만드는 객체를 반환한다. */
    private static QueryAugmenter withSelectedPolicyOutput(QueryAugmenter policyContextAugmenter) {
        return (question, selectedPolicies) -> {
            selectedPolicies.forEach(policy -> System.out.printf(
                    "[7. 전달할 정책 원문] %s%n%s%n", policy.getId(), policy.getText()));
            return policyContextAugmenter.augment(question, selectedPolicies);
        };
    }

    private static List<String> policyIds(List<Document> policies) {
        return policies.stream().map(Document::getId).toList();
    }

    private static String singleLine(String text) {
        return text.replaceAll("\\R", " ");
    }
}
