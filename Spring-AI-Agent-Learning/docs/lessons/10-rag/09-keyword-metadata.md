# 10-9. Qdrant에서 정책 유형으로 벡터 검색 범위 좁히기

**학습 목표** Spring AI가 질문과 메타데이터 조건을 Qdrant에 함께 전달할 때, 어떤 문서가 검색 대상에 들어가는지 설명합니다.

## 반품 배송비를 물었는데 최초 배송비 정책이 검색되면?

고객이 “불량 상품을 돌려보낼 때 배송비는 누가 내나요?”라고 물었습니다.<br>
최초 배송비 정책과 불량 반품 정책에는 모두 배송비가 나옵니다.<br>
둘 다 질문과 의미가 비슷해도, 실제 안내에 필요한 것은 **반품할 때의 배송비**입니다.

## Qdrant는 무엇을 할까?

**Qdrant는 문서의 벡터를 저장하고, 질문 벡터와 가까운 문서를 찾는 오픈소스 벡터 데이터베이스입니다.**<br>
이 실습에서는 문서의 벡터와 함께 정책 원문과 정책 유형도 보관합니다.<br>
그래서 비슷한 문서를 찾으면 그 문서의 원문과 유형을 함께 돌려받을 수 있습니다.

앞 단원의 `SimpleVectorStore`는 Spring 애플리케이션의 메모리에서 문서를 저장하고 검색했습니다.<br>
이번에는 **Qdrant를 Docker 컨테이너에서 별도 서버로 실행**합니다.<br>
애플리케이션은 앞에서 배운 `VectorStore` 인터페이스를 사용하고, 그 구현체인 Spring AI의 `QdrantVectorStore`가 Qdrant 서버에 저장·검색을 요청합니다. [Spring AI의 Qdrant 소개](https://docs.spring.io/spring-ai/reference/api/vectordbs/qdrant.html)

예를 들어 고객이 “불량 상품을 돌려보낼 때 배송비는 누가 내나요?”라고 물으면, 임베딩 모델이 질문을 벡터로 바꿉니다.<br>
Spring AI는 그 벡터와 정책 유형 조건을 Qdrant에 보내고, Qdrant는 조건을 만족하는 문서 가운데 질문 벡터와 가까운 정책을 찾습니다.

## 정책 유형으로 검색할 범위 정하기

쇼핑몰이 관리하는 문서에 이미 정책 유형이 있다면, 검색할 때 그 값을 조건으로 넘길 수 있습니다.<br>
예를 들어 문서에 반품이면 `RETURN`, 최초 배송이면 `DELIVERY`를 붙여 두고, 반품 정책만 필요할 때 `policy_type = RETURN`을 조건으로 줍니다.

> [!IMPORTANT]
> **[🔑 핵심] 필터는 검색할 수 있는 문서를 제한합니다**
>
> 검색 대상에서 빠진 문서는 질문의 답을 담고 있어도 결과에 나오지 않습니다.

[09-3에서 배운 메타데이터 필터](../09-00-embeddings-search/03-search.md)와 같은 Spring AI API를 사용합니다.

## 1. 원문에 정책 유형 붙이기

[정책 문서 코드(Lesson09PolicyDocuments)](../../../labs/10-09-keyword-metadata/src/main/java/com/example/ailearning/l10metadata/lesson09_metadata/Lesson09PolicyDocuments.java)의 정책 세 건입니다.<br>
`policy_id`는 콘솔에서 문서를 알아보는 값이고, `policy_type`은 필터에서 사용하는 값입니다.

| 정책 ID | `policy_type` | 이 문서에서 알려 주는 것 |
|---|---|---|
| `delivery-island` | `DELIVERY` | 최초 배송비에 도서산간 추가 요금이 붙는 경우 |
| `return-defect-cost` | `RETURN` | 불량 반품 배송비를 누가 부담하는지 |
| `return-deadline` | `RETURN` | 미개봉 상품의 반품 신청 기한 |

```java
// createPolicy(...)에서 본문과 식별자를 지정한 뒤 정책 유형을 함께 담습니다.
.metadata(Map.of("policy_id", policyId, "policy_type", policyType))
```

## 2. Qdrant에 색인 준비하고 문서 저장하기

### `VectorStore`를 주입받으면 왜 Qdrant에 연결될까?

[build.gradle](../../../labs/10-09-keyword-metadata/build.gradle)에서 임베딩 모델과 벡터 저장소에 필요한 Starter를 각각 추가합니다.

```groovy
implementation 'org.springframework.ai:spring-ai-starter-model-openai'
implementation 'org.springframework.ai:spring-ai-starter-vector-store-qdrant'
```

OpenAI Starter는 `OPENAI_EMBEDDING_MODEL` 설정을 읽어 문서와 질문을 벡터로 바꿀 `EmbeddingModel`을 준비합니다.<br>
Qdrant Starter는 아래 [application.yml](../../../labs/10-09-keyword-metadata/src/main/resources/application.yml)의 연결 설정과 그 모델을 사용해 `QdrantVectorStore`를 준비합니다.<br>
그래서 [검색 서비스(Lesson09PolicySearchService)](../../../labs/10-09-keyword-metadata/src/main/java/com/example/ailearning/l10metadata/lesson09_metadata/Lesson09PolicySearchService.java)의 생성자가 `VectorStore`를 요청하면, Spring은 그 인터페이스를 구현한 `QdrantVectorStore`를 주입합니다.

```yaml
spring:
  ai:
    vectorstore:
      qdrant:
        host: ${QDRANT_HOST:127.0.0.1}
        port: ${QDRANT_GRPC_PORT:6334}
        use-tls: false
        collection-name: learning10_policy_type_metadata
        initialize-schema: true
```

**컬렉션**은 정책을 함께 보관하는 단위입니다.<br>
`host`와 `port`는 실행 중인 Qdrant의 접속 주소를 정하고, `collection-name`은 사용할 컬렉션을 지정합니다.<br>
`initialize-schema: true`이면 `QdrantVectorStore`가 컬렉션이 없을 때 생성합니다.<br>
이 예제는 컬렉션의 벡터 크기인 차원을 따로 지정하지 않아, 새 컬렉션을 만들 때 임베딩 모델의 차원을 사용합니다.<br>
문서와 질문은 같은 임베딩 모델과 같은 차원 설정으로 변환해야 서로 비교할 수 있습니다. [09-2의 벡터 저장과 검색 설명](../09-00-embeddings-search/02-store.md#용어를-spring-ai-코드에-연결하기)

#### `vectorStore()` 빈은 어디에서 등록될까?

Qdrant Starter가 가져오는 자동 설정 JAR에는 `AutoConfiguration.imports` 파일이 있습니다.<br>
`@SpringBootApplication`으로 자동 설정을 켜면 Spring Boot가 이 목록에 등록된 `QdrantVectorStoreAutoConfiguration`을 불러옵니다.<br>
이 클래스의 `vectorStore()`가 공식 문서의 수동 설정 예제와 같은 역할을 맡아 저장소 빈을 등록합니다. [Spring AI Qdrant 자동 설정](https://docs.spring.io/spring-ai/reference/api/vectordbs/qdrant.html#_auto_configuration)

아래는 실습이 사용하는 Spring AI 2.1.0 JAR에서 확인한 `vectorStore()`의 핵심 코드입니다.<br>
관측·배치 등의 추가 파라미터와 빌더 옵션은 생략했습니다.

```java
// 원본 클래스 QdrantVectorStoreAutoConfiguration
@Bean
@ConditionalOnMissingBean
public QdrantVectorStore vectorStore(EmbeddingModel embeddingModel,
        QdrantVectorStoreProperties properties, QdrantClient qdrantClient /* 추가 인자 생략 */) {
    var builder = QdrantVectorStore.builder(qdrantClient, embeddingModel)
            .collectionName(properties.getCollectionName())
            .contentFieldName(properties.getContentFieldName())
            .initializeSchema(properties.isInitializeSchema());
    // 추가 옵션 적용 생략
    return builder.build();
}
```

`properties`에는 `application.yml`의 `spring.ai.vectorstore.qdrant` 설정이 들어갑니다.<br>
아래는 두 메서드가 읽는 값을 발췌한 것입니다.

```yaml
spring:
  ai:
    vectorstore:
      qdrant:
        collection-name: learning10_policy_type_metadata
        initialize-schema: true
```

`properties.getCollectionName()`은 `collection-name`의 `learning10_policy_type_metadata`를 읽고, `properties.isInitializeSchema()`는 `initialize-schema`의 `true`를 읽습니다.<br>
Spring은 이 메서드가 반환한 `QdrantVectorStore`를 `vectorStore` 빈으로 관리합니다.<br>
`@ConditionalOnMissingBean`은 같은 반환 타입의 빈을 애플리케이션에서 따로 등록하지 않은 경우에 이 기본 설정을 사용한다는 조건입니다.<br>
IntelliJ에서 `QdrantVectorStoreAutoConfiguration` 클래스를 열면 생략한 인자와 옵션도 확인할 수 있습니다.

#### 검색 서비스는 어떻게 같은 저장소를 사용할까?

[검색 서비스(Lesson09PolicySearchService)](../../../labs/10-09-keyword-metadata/src/main/java/com/example/ailearning/l10metadata/lesson09_metadata/Lesson09PolicySearchService.java)의 생성자와 필드 선언입니다.

```java
@Service
public class Lesson09PolicySearchService {
    private final VectorStore policyVectorStore;

    public Lesson09PolicySearchService(VectorStore policyVectorStore) {
        this.policyVectorStore = policyVectorStore;
    }

    // 검색 메서드 생략
}
```

Spring은 이 서비스를 만들 때 자동 설정이 등록한 `QdrantVectorStore` 빈을 생성자에 넘깁니다.<br>
`this.policyVectorStore = policyVectorStore`는 생성자가 받은 객체의 참조를 필드에 보관합니다.<br>
이후 `search(...)`는 이 필드로 `similaritySearch(...)`를 호출합니다.

[앱 시작 코드(MetadataFilterApplication)](../../../labs/10-09-keyword-metadata/src/main/java/com/example/ailearning/l10metadata/MetadataFilterApplication.java)의 `indexSamplePolicies(...)`도 같은 `VectorStore` 빈을 파라미터로 받습니다.<br>
이 메서드가 반환한 `ApplicationRunner`는 그 참조를 보관하고, Spring Boot가 시작 과정에서 `run()`을 실행할 때 `add(...)`로 정책을 적재합니다. [Spring Boot의 ApplicationRunner 실행 시점](https://docs.spring.io/spring-boot/reference/features/spring-application.html#features.spring-application.command-line-runner)

별도 범위를 지정하지 않은 `@Bean`의 기본 범위는 **싱글턴**입니다.<br>
Spring 컨테이너가 `QdrantVectorStore` 인스턴스 하나를 관리하므로, 시작 작업과 검색 서비스가 각자 주입받아도 같은 객체를 사용합니다.<br>
따라서 검색 서비스는 시작 작업이 정책을 적재한 Qdrant 컬렉션에 조회를 요청합니다. [Spring의 싱글턴 빈 범위](https://docs.spring.io/spring-framework/reference/core/beans/factory-scopes.html#beans-factory-scopes-singleton)

### 정책 유형 색인을 만들고 `Document` 저장하기

컬렉션이 준비된 뒤, [앱 시작 코드(MetadataFilterApplication)](../../../labs/10-09-keyword-metadata/src/main/java/com/example/ailearning/l10metadata/MetadataFilterApplication.java)는 `policy_type` 필터용 색인을 만들고 정책을 저장합니다.<br>
필드 색인은 Qdrant SDK의 `QdrantClient`로 요청하고, 문서 저장은 Spring AI의 `VectorStore`로 요청합니다.

| 코드 | 하는 일 |
|---|---|
| Qdrant SDK의 `createPayloadIndexAsync(...)` | Qdrant에 저장하는 `policy_type` 필드에 문자열 일치 조건을 위한 `keyword` 색인을 준비합니다. |
| Spring AI의 `VectorStore.add(...)` | 문서 본문을 임베딩하고, 문서와 메타데이터를 Qdrant에 저장합니다. |

Qdrant에서 정책 한 건은 ID, 벡터, **페이로드(payload)**로 저장됩니다.<br>
페이로드는 원문과 메타데이터가 들어가는 부분입니다.<br>
불량 반품 배송비 정책 한 건을 저장하면 앞에서 만든 `Document`의 값이 다음처럼 연결됩니다.

| Spring AI에서 준비한 값 | Qdrant에 저장되는 값 |
|---|---|
| `Document.id` | `return-defect-cost`에서 매번 똑같이 만든 UUID. Qdrant에서 저장 항목을 식별합니다. |
| 문서를 임베딩한 결과 | 질문 벡터와 비교할 문서 벡터 |
| `Document.text` | 페이로드의 `doc_content`에 담긴 불량 반품 배송비 원문 |
| `Document.metadata` | 페이로드의 `policy_id=return-defect-cost`와 `policy_type=RETURN` |

`policy_id`는 학습자가 결과에서 어떤 정책인지 확인할 때 보는 값입니다.<br>
`policy_type`은 문자열 필터로 검색 범위를 정할 때 쓰며, 앞에서 만든 색인은 Qdrant가 그 값에 맞는 문서를 찾도록 돕습니다. [Qdrant의 메타데이터 색인](https://qdrant.tech/documentation/manage-data/indexing/#payload-index)

## 3. 질문과 필터를 한 번에 전달하기

[검색 서비스(Lesson09PolicySearchService)](../../../labs/10-09-keyword-metadata/src/main/java/com/example/ailearning/l10metadata/lesson09_metadata/Lesson09PolicySearchService.java)의 메서드입니다.

```java
public List<Document> search(String question, int topK, String policyType) {
    var searchRequest = SearchRequest.builder()
            .query(question)
            .topK(topK);

    if (policyType != null) {
        var policyTypeFilter = new FilterExpressionBuilder()
                .eq("policy_type", policyType)
                .build();
        searchRequest.filterExpression(policyTypeFilter);
    }

    return policyVectorStore.similaritySearch(searchRequest.build());
}
```

세 번째 인자에 `null`을 넘기면 유형 조건 없이, `"RETURN"`을 넘기면 반품 정책 안에서 검색합니다.<br>
`add(...)`에서 만든 문서 벡터는 Qdrant에 있으므로, `similaritySearch(...)`를 실행할 때는 **이번 질문만 임베딩합니다.**<br>
Spring AI의 `QdrantVectorStore`는 `.eq("policy_type", policyType)`으로 만든 공통 필터를 Qdrant 형식으로 바꿔 질문 벡터와 같은 검색 요청에 담습니다. [Spring AI의 Qdrant 메타데이터 필터](https://docs.spring.io/spring-ai/reference/api/vectordbs/qdrant.html#_metadata_filtering)

검색이 끝나면 Spring AI는 정책 원문, 메타데이터, 점수를 담은 `List<Document>`를 반환합니다.<br>
[Live 테스트 코드(Lesson09MetadataFilterOpenAiLiveTest)](../../../labs/10-09-keyword-metadata/src/test/java/com/example/ailearning/l10metadata/lesson09_metadata/Lesson09MetadataFilterOpenAiLiveTest.java)는 `getMetadata()`에서 `policy_id`를 읽고, `getScore()`에서 질문과 정책의 유사도 점수를 읽어 콘솔에 함께 표시합니다.

## 테스트. 필터가 도움이 될 때와 필요한 문서를 놓칠 때

[실습 준비](../../../labs/10-09-keyword-metadata/README.md#준비)에 따라 Qdrant를 띄운 뒤, [로컬 테스트 코드(Lesson09MetadataFilterLocalModelTest)](../../../labs/10-09-keyword-metadata/src/test/java/com/example/ailearning/l10metadata/lesson09_metadata/Lesson09MetadataFilterLocalModelTest.java)를 실행합니다.<br>
OpenAI 임베딩 응답만 고정하고 저장과 검색은 실제 Qdrant에서 실행합니다.<br>
두 테스트의 질문은 도입에서 본 불량 반품 배송비 질문입니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-09-keyword-metadata:test --tests '*Lesson09MetadataFilterLocalModelTest'
```

| 테스트 | 테스트에서 준비하는 조건 | 콘솔에서 비교할 결과 |
|---|---|---|
| `반품으로_검색_범위를_좁히면_불량_반품_배송비_정책을_찾는다()` | `topK=1`. 최초 배송비 문서가 전체 검색에서 먼저 나오도록 벡터를 준비합니다. | 전체 검색은 `delivery-island`, `RETURN` 필터는 `return-defect-cost`를 반환합니다. |
| `필요한_정책에_유형이_빠지면_반품_필터에서_제외된다()` | `topK=3`. 불량 반품 정책의 원문은 그대로 두고 `policy_type`만 빼고 저장합니다. | 전체 검색에 `return-defect-cost`가 있습니다. `RETURN` 필터로 찾으면 `return-deadline`만 남습니다. |

두 번째 결과에 반품 정책이 한 건 남아도 배송비 질문에는 답할 수 없습니다.<br>
검색 품질을 비교할 때는 결과 건수와 함께 **질문에 필요한 정책이 결과에 남았는지**를 확인합니다.<br>
실제 임베딩으로 필터를 확인하는 방법은 [Live 테스트 안내](../../../labs/10-09-keyword-metadata/README.md#실제-임베딩으로-확인하기)에 있습니다.

> [!TIP]
> **[💡 참고] 여러 정책을 묻는 질문의 검색 조건**
>
> “반품 배송비와 카드 환불 기간을 알려줘”처럼 필요한 근거가 두 문서에 나뉘어 있으면, 두 유형을 모두 요구하는 조건 때문에 각각의 문서가 제외될 수 있습니다.<br>
> 두 유형 중 하나를 허용해 검색하거나, 질문을 나눠 필요한 정책을 각각 찾을 수 있습니다.<br>
> 실제 질문에 필요한 근거를 얼마나 찾았는지 비교해 방식을 선택합니다. [Qdrant의 복수 값 조건](https://qdrant.tech/documentation/search/filtering/#match-any)

## 선택 보충

- [Spring AI로 문서에서 키워드 추출하기](09-keyword-metadata/keyword-enrichment.md)
- [조건을 맞춰 Qdrant 검색 시간 비교하기](09-keyword-metadata/search-performance.md)

두 보충 실습은 [별도 Gradle 모듈](../../../labs/10-09-keyword-metadata-extra/README.md)에서 실행합니다.

[10단원 목차](../10-rag.md) · [다음: 찾은 후보에서 답변 근거 고르기](10-policy-evidence.md)
