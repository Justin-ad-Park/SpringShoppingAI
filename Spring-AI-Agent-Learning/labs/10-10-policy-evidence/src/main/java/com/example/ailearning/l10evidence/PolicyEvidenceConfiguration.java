package com.example.ailearning.l10evidence;

import com.example.ailearning.l10evidence.lesson01_documents.Lesson01PolicyDocumentReader;
import java.io.IOException;
import java.time.Duration;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.decision.DecisionModel;
import org.springframework.ai.decision.question.YesNoQuestion;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.rag.postretrieval.document.DecisionDocumentReranker;
import org.springframework.ai.rag.preretrieval.query.transformation.CompressionQueryTransformer;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 문서 적재와 Spring AI 구성 요소의 연결만 담당한다. 질문 처리 중에는 다시 적재하지 않는다. */
@Configuration
@EnableConfigurationProperties(PolicyRetrievalSettings.class)
public class PolicyEvidenceConfiguration {
    @Bean
    VectorStore policyVectorStore(EmbeddingModel embeddingModel, Lesson01PolicyDocumentReader policyDocumentReader)
            throws IOException {
        var policyVectorStore = SimpleVectorStore.builder(embeddingModel)
                .build();
        // 학습용 메모리 저장소다. 재시작하면 다시 임베딩하며 외부 DB의 기존 데이터를 삭제하지 않는다.
        policyVectorStore.add(policyDocumentReader.readDocuments());
        return policyVectorStore;
    }

    @Bean
    DecisionDocumentReranker policyReranker(DecisionModel decisionModel, PolicyRetrievalSettings settings) {
        var evidenceQuestion = YesNoQuestion.builder()
                .text("Does passage contain direct evidence to answer all or part of query, including evidence "
                        + "that corrects a false premise? The business operation must match: returning an item, "
                        + "exchanging it, and initial delivery are different operations. "
                        + "Read applicability conditions and exceptions together.")
                .whenYes("The passage states a rule, condition, exception or fact that directly answers at least "
                        + "one part of the query about the SAME operation, or corrects its premise. "
                        + "Partial evidence for a multi-part query counts.")
                .whenNo("Only the general topic matches, or the rule is for a different operation. "
                        + "Exchange shipping rules do not answer return shipping questions. "
                        + "Initial delivery charges do not answer return shipping questions. "
                        + "Merely saying another policy applies provides no answer to the requested rule.")
                .build();
        return DecisionDocumentReranker.builder(decisionModel)
                .question(evidenceQuestion)
                .minimumScore(settings.minimumEvidenceScore())
                .topK(settings.selectedCount())
                .timeout(Duration.ofSeconds(20))
                .concurrency(4)
                .build();
    }

    @Bean
    CompressionQueryTransformer followUpQuestionTransformer(ChatClient.Builder builder) {
        return CompressionQueryTransformer.builder()
                .chatClientBuilder(builder.clone())
                .build();
    }
}
