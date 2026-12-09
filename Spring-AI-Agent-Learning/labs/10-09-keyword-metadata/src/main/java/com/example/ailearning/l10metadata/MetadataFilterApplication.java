package com.example.ailearning.l10metadata;

import com.example.ailearning.l10metadata.lesson09_metadata.Lesson09PolicyDocuments;
import io.qdrant.client.QdrantClient;
import io.qdrant.client.grpc.Points.CreateFieldIndexCollection;
import io.qdrant.client.grpc.Points.FieldType;
import java.time.Duration;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class MetadataFilterApplication {
    public static void main(String[] args) {
        SpringApplication.run(MetadataFilterApplication.class, args);
    }

    @Bean
    ApplicationRunner indexSamplePolicies(QdrantClient qdrantClient, VectorStore policyVectorStore,
            @Value("${spring.ai.vectorstore.qdrant.collection-name}") String collectionName) {
        return args -> {
            // Qdrant SDK로 정책 유형의 정확한 일치 조건에 사용할 색인을 준비한다.
            qdrantClient.createPayloadIndexAsync(CreateFieldIndexCollection.newBuilder()
                    .setCollectionName(collectionName)
                    .setFieldName("policy_type")
                    .setFieldType(FieldType.FieldTypeKeyword)
                    .setWait(true)
                    .build(), Duration.ofSeconds(10)).get();

            // Spring AI가 정책 본문을 임베딩하고 같은 ID의 문서를 추가하거나 갱신한다.
            policyVectorStore.add(Lesson09PolicyDocuments.createPolicies());
        };
    }
}
