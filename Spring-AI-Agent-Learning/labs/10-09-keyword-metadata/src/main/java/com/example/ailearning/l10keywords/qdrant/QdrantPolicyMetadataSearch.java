package com.example.ailearning.l10keywords.qdrant;

import static io.qdrant.client.ConditionFactory.matchKeyword;
import static io.qdrant.client.WithPayloadSelectorFactory.enable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import io.qdrant.client.QdrantClient;
import io.qdrant.client.grpc.Common.Filter;
import io.qdrant.client.grpc.Common.PointId;
import io.qdrant.client.grpc.JsonWithInt.Value;
import io.qdrant.client.grpc.Points.CreateFieldIndexCollection;
import io.qdrant.client.grpc.Points.FieldType;
import io.qdrant.client.grpc.Points.RetrievedPoint;
import io.qdrant.client.grpc.Points.ScrollPoints;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

/** Spring AI 공통 API에 없는, Qdrant 전용 메타데이터 조회와 인덱스 생성을 담당한다. */
@Component
public class QdrantPolicyMetadataSearch {
    private final QdrantClient qdrantClient;
    private final String collectionName;

    public QdrantPolicyMetadataSearch(QdrantClient qdrantClient,
            @org.springframework.beans.factory.annotation.Value("${spring.ai.vectorstore.qdrant.collection-name}") String collectionName) {
        this.qdrantClient = qdrantClient;
        this.collectionName = collectionName;
    }

    public void initializeKeywordIndexes() {
        try {
            // keywords 배열 원소와 2차 검색의 policy_id 조건을 각각 인덱싱한다.
            for (String fieldName : List.of("keywords", "policy_id")) {
                qdrantClient.createPayloadIndexAsync(CreateFieldIndexCollection.newBuilder()
                        .setCollectionName(collectionName)
                        .setFieldName(fieldName)
                        .setFieldType(FieldType.FieldTypeKeyword)
                        .setWait(true)
                        .build(), Duration.ofSeconds(10)).get();
            }
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Qdrant 인덱스 준비 중 중단되었습니다.", error);
        } catch (ExecutionException error) {
            throw new IllegalStateException("Qdrant 인덱스를 생성하지 못했습니다.", error.getCause());
        }
    }

    public List<Document> findPoliciesByKeyword(String keyword) {
        Filter keywordFilter = Filter.newBuilder()
                .addMust(matchKeyword("keywords", keyword))
                .build();
        List<Document> candidates = new ArrayList<>();
        PointId nextPageOffset = null;
        try {
            do {
                var request = ScrollPoints.newBuilder()
                        .setCollectionName(collectionName)
                        .setFilter(keywordFilter)
                        .setWithPayload(enable(true))
                        .setLimit(100);
                if (nextPageOffset != null) {
                    request.setOffset(nextPageOffset);
                }
                // scroll은 벡터 없이 조건에 맞는 문서를 조회한다. 페이지가 더 있으면 끝까지 읽는다.
                var page = qdrantClient.scrollAsync(request.build(), Duration.ofSeconds(10)).get();
                page.getResultList().stream().map(this::toPolicyDocument).forEach(candidates::add);
                nextPageOffset = null;
                if (page.hasNextPageOffset()) {
                    nextPageOffset = page.getNextPageOffset();
                }
            } while (nextPageOffset != null);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Qdrant 키워드 조회 중 중단되었습니다.", error);
        } catch (ExecutionException error) {
            throw new IllegalStateException("Qdrant 키워드 조회에 실패했습니다.", error.getCause());
        }
        // 1차 결과는 관련성 순위가 아니다. 실습 출력이 읽기 쉽도록 정책 ID순으로 정렬한다.
        return candidates.stream()
                .sorted(Comparator.comparing(policy -> (String) policy.getMetadata().get("policy_id")))
                .toList();
    }

    private Document toPolicyDocument(RetrievedPoint storedPolicy) {
        Map<String, Value> payload = storedPolicy.getPayloadMap();
        List<String> keywords = payload.get("keywords").getListValue().getValuesList().stream()
                .map(Value::getStringValue)
                .toList();
        // QdrantVectorStore는 메타데이터를 payload 최상위에, 본문을 doc_content에 저장한다.
        return Document.builder()
                .id(storedPolicy.getId().getUuid())
                .text(payload.get("doc_content").getStringValue())
                .metadata(Map.of(
                        "policy_id", payload.get("policy_id").getStringValue(),
                        "title", payload.get("title").getStringValue(),
                        "excerpt_keywords", payload.get("excerpt_keywords").getStringValue(),
                        "keywords", keywords))
                .build();
    }
}
