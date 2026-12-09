package com.example.ailearning.l10keywords.qdrant;

import static io.qdrant.client.WithPayloadSelectorFactory.enable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import io.qdrant.client.QdrantClient;
import io.qdrant.client.grpc.Collections.CreateCollection;
import io.qdrant.client.grpc.Common.PointId;
import io.qdrant.client.grpc.JsonWithInt.Value;
import io.qdrant.client.grpc.Points.CreateFieldIndexCollection;
import io.qdrant.client.grpc.Points.FieldType;
import io.qdrant.client.grpc.Points.RetrievedPoint;
import io.qdrant.client.grpc.Points.ScrollPoints;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Qdrant 컬렉션 관리·문서 저장·메타데이터 조회를 한곳에서 담당한다. */
@Component
public class QdrantPolicyStore {
    private static final Logger log = LoggerFactory.getLogger(QdrantPolicyStore.class);
    private final QdrantClient qdrantClient;
    private final VectorStore policyVectorStore;
    private final String collectionName;

    public QdrantPolicyStore(QdrantClient qdrantClient, VectorStore policyVectorStore,
            @org.springframework.beans.factory.annotation.Value("${spring.ai.vectorstore.qdrant.collection-name}") String collectionName) {
        this.qdrantClient = qdrantClient;
        this.policyVectorStore = policyVectorStore;
        this.collectionName = collectionName;
    }

    /** 학습용 초기화다. 지정된 컬렉션의 모든 데이터를 삭제하므로 상용 서비스의 시작 코드로 사용하면 안 된다. */
    public void recreateCollection() {
        log.warn("학습용 초기화: 설정된 Qdrant 컬렉션의 기존 정책을 모두 삭제하고 다시 색인합니다. 상용 서비스에 적용하지 마세요.");
        try {
            // Spring AI가 준비한 벡터 차원·거리 계산 설정을 그대로 사용해 빈 컬렉션을 다시 만든다.
            var vectorsConfig = qdrantClient.getCollectionInfoAsync(collectionName, Duration.ofSeconds(10))
                    .get().getConfig().getParams().getVectorsConfig();
            qdrantClient.deleteCollectionAsync(collectionName, Duration.ofSeconds(10)).get();
            qdrantClient.createCollectionAsync(CreateCollection.newBuilder()
                    .setCollectionName(collectionName)
                    .setVectorsConfig(vectorsConfig)
                    .build(), Duration.ofSeconds(10)).get();
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Qdrant 학습용 컬렉션 초기화 중 중단되었습니다.", error);
        } catch (ExecutionException error) {
            throw new IllegalStateException("Qdrant 학습용 컬렉션을 다시 생성하지 못했습니다.", error.getCause());
        }
    }

    /** 필터용 색인을 준비하고, Spring AI로 문서를 임베딩해 Qdrant에 저장한다. */
    public void storePolicies(List<Document> policies) {
        initializeKeywordIndex();
        policyVectorStore.add(policies);
        log.info("학습용 컬렉션을 다시 생성하고 정책 {}개를 색인했습니다.", policies.size());
    }

    private void initializeKeywordIndex() {
        try {
            // 검색 조건에 사용하는 keywords 배열 원소를 인덱싱한다.
            qdrantClient.createPayloadIndexAsync(CreateFieldIndexCollection.newBuilder()
                    .setCollectionName(collectionName)
                    .setFieldName("keywords")
                    .setFieldType(FieldType.FieldTypeKeyword)
                    .setWait(true)
                    .build(), Duration.ofSeconds(10)).get();
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Qdrant 인덱스 준비 중 중단되었습니다.", error);
        } catch (ExecutionException error) {
            throw new IllegalStateException("Qdrant 인덱스를 생성하지 못했습니다.", error.getCause());
        }
    }

    /** 저장된 메타데이터 출력과 정책 수 확인에 사용한다. 벡터는 조회하지 않는다. */
    public List<Document> findAllPolicies() {
        List<Document> storedPolicies = new ArrayList<>();
        PointId nextPageOffset = null;
        try {
            do {
                var request = ScrollPoints.newBuilder()
                        .setCollectionName(collectionName)
                        .setWithPayload(enable(true))
                        .setLimit(100);
                if (nextPageOffset != null) {
                    request.setOffset(nextPageOffset);
                }
                // scroll로 저장된 문서를 읽는다. 페이지가 더 있으면 끝까지 읽는다.
                var page = qdrantClient.scrollAsync(request.build(), Duration.ofSeconds(10)).get();
                page.getResultList().stream().map(this::toPolicyDocument).forEach(storedPolicies::add);
                nextPageOffset = null;
                if (page.hasNextPageOffset()) {
                    nextPageOffset = page.getNextPageOffset();
                }
            } while (nextPageOffset != null);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Qdrant 정책 조회 중 중단되었습니다.", error);
        } catch (ExecutionException error) {
            throw new IllegalStateException("Qdrant 정책 조회에 실패했습니다.", error.getCause());
        }
        // 전체 문서 조회는 관련성 순위가 아니다. 실습 출력이 읽기 쉽도록 정책 ID순으로 정렬한다.
        return storedPolicies.stream()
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
