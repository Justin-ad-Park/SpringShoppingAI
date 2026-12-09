# 10-9. 메타데이터 필터로 원하는 유형의 정책만 검색하기

**학습 목표** 문서에 저장한 정책 유형을 필터 조건으로 지정해, 원하는 유형의 정책 안에서 벡터 검색을 수행할 수 있습니다.

## 메타데이터 필터로 검색할 문서 유형 지정하기

이번 수업에서는 **문서의 유형을 조건으로 지정하고, 그 유형에 속한 문서 안에서만 벡터 검색하는 방법**을 배웁니다.<br>
예를 들어 “불량 상품을 돌려보낼 때 배송비는 누가 내나요?”라는 질문에는 처음 상품을 보낼 때의 배송비 정책과 반품 배송비 정책이 모두 비슷해 보일 수 있습니다.<br>
**메타데이터 필터**로 반품 유형을 지정하면 반품 정책 안에서만 질문과 의미가 가까운 문서를 찾을 수 있습니다.

## 1. 원문에 정책 유형 붙이기

이 실습은 정책 한 건을 Spring AI의 `Document` 하나로 만듭니다.<br>
`text`에는 정책 원문을 넣고, `metadata`에는 원문과 함께 보관할 정보를 **이름과 값의 쌍**으로 담습니다.

- `policy_id`는 `return-defect-cost`처럼 콘솔에서 어떤 정책인지 구별하는 값입니다.
- `policy_type`은 검색 범위를 정하는 데 사용하는 정책 분류입니다.<br>
  이 실습에서는 반품 정책에 `RETURN`, 최초 배송 정책에 `DELIVERY`를 넣습니다.

[정책 문서 코드(Lesson09PolicyDocuments)](../../../labs/10-09-keyword-metadata/src/main/java/com/example/ailearning/l10metadata/lesson09_metadata/Lesson09PolicyDocuments.java)에 정의된 정책 세 건에서 `text`와 `metadata`를 꺼내 JSON으로 표현하면 다음과 같습니다.

```json
[
  {
    "text": "도서산간으로 상품을 보낼 때 최초 배송비에 5,000원이 추가됩니다.",
    "metadata": {
      "policy_id": "delivery-island",
      "policy_type": "DELIVERY"
    }
  },
  {
    "text": "불량 상품을 반품할 때 배송비는 판매자가 부담합니다.",
    "metadata": {
      "policy_id": "return-defect-cost",
      "policy_type": "RETURN"
    }
  },
  {
    "text": "미개봉 상품은 수령 후 14일 이내에 반품을 신청할 수 있습니다.",
    "metadata": {
      "policy_id": "return-deadline",
      "policy_type": "RETURN"
    }
  }
]
```

`Lesson09PolicyDocuments`의 `createPolicyDocument(...)`는 정책 ID, 유형, 원문을 받아 `Document` 한 건을 만듭니다.

```java
private static Document createPolicyDocument(String policyId, String policyType, String text) {
    return Document.builder()
            .id(UUID.nameUUIDFromBytes(policyId.getBytes(StandardCharsets.UTF_8)).toString())
            .text(text)
            .metadata(Map.of("policy_id", policyId, "policy_type", policyType))
            .build();
}
```

불량 반품 배송비 정책 한 건을 만들 때 각 줄에 들어가는 값은 다음과 같습니다.

- `.id(...)`는 `return-defect-cost`에서 매번 같은 UUID를 만들어 저장소에서 문서를 식별하는 ID로 지정합니다.
- `.text(text)`는 “불량 상품을 반품할 때 배송비는 판매자가 부담합니다.”라는 원문을 담습니다.
- `.metadata(...)`는 JSON 예시처럼 `policy_id`에 `return-defect-cost`, `policy_type`에 `RETURN`을 담습니다.
- `.build()`는 이 값들을 담은 `Document`를 반환합니다.

### 검색 조건으로 정책 유형 사용하기

위 예시에서 `metadata` 안의 `policy_type`이 `RETURN`인 정책은 **불량 반품 배송비**와 **미개봉 반품 신청 기한**입니다.<br>
`RETURN`을 필터로 지정하면 이 두 정책 안에서 벡터 검색을 합니다.<br>
Spring AI에서는 아래와 같이 질문과 유형 조건을 같은 검색 요청에 담습니다.<br>
`policyVectorStore`를 준비하는 과정과 실제 검색 메서드는 2~3절에서 다룹니다.

```java
var returnPolicyFilter = new FilterExpressionBuilder()
        .eq("policy_type", "RETURN")
        .build();

var policies = policyVectorStore.similaritySearch(SearchRequest.builder()
        .query("불량 상품을 돌려보낼 때 배송비는 누가 내나요?")
        .filterExpression(returnPolicyFilter)
        .topK(1)
        .build());
```

`.eq("policy_type", "RETURN")`은 저장된 정책 유형이 `RETURN`과 같은지 확인하는 조건입니다.<br>
`.filterExpression(...)`으로 검색 범위를 지정하고, `.query(...)`로 그 안에서 찾을 내용을 전달합니다.<br>
`.topK(1)`은 결과를 최대 한 건 받는다는 뜻입니다.<br>
샘플은 `RETURN` 조건을 코드에서 지정합니다.<br>
고객 질문을 읽고 정책 유형을 자동으로 선택하는 분류는 별도 기능입니다.

## 필터 사용 전후 비교하기

**상황(Given)** — 같은 저장소에 최초 배송 추가 요금, 불량 반품 배송비, 미개봉 반품 신청 기한의 세 정책이 있습니다.<br>
질문은 “불량 상품을 돌려보낼 때 배송비는 누가 내나요?”이고, 두 검색 모두 결과를 최대 한 건 받습니다.

아래는 [로컬 테스트(Lesson09MetadataFilterLocalModelTest)](../../../labs/10-09-keyword-metadata/src/test/java/com/example/ailearning/l10metadata/lesson09_metadata/Lesson09MetadataFilterLocalModelTest.java)의 비교 조건과 기대 결과입니다.<br>
필터의 효과를 분명히 확인하려고 **전체 검색에서는 최초 배송비 정책이 1위가 되도록 임베딩 벡터를 고정**합니다.

| 조건·실행(When) | 결과(Then) |
|---|---|
| 유형 필터 없이 같은 질문으로 검색합니다. | 세 정책을 대상으로 유사도를 비교하므로, 이 테스트에서는 최초 배송 추가 요금 정책이 반환됩니다. |
| `policy_type = RETURN` 조건을 함께 넣어 검색합니다. | 최초 배송 정책은 제외되고, 두 반품 정책 중 질문에 더 가까운 불량 반품 배송비 정책이 반환됩니다. |

두 결과의 차이는 **검색 대상에 최초 배송 정책을 포함했는지**입니다.<br>
필터를 지정하면 다른 유형의 문서가 더 높은 유사도를 갖더라도 결과에 들어오지 않습니다.<br>
실제 임베딩 모델의 순위는 달라질 수 있으므로, 필터가 없는 검색에서 항상 잘못된 문서를 찾는다는 뜻은 아닙니다.

> [!IMPORTANT]
> **[🔑 핵심] 정책 유형이 정확하게 저장되어 있어야 합니다**
>
> 필터는 조건에 맞지 않는 문서를 검색 대상에서 제외합니다.<br>
> 필요한 반품 문서에 `RETURN`이 빠져 있어도 그 문서는 결과에 나오지 않습니다.<br>
> 뒤의 두 번째 테스트에서 유형 값이 누락된 경우도 확인합니다.

## 검색과 필터를 처리하는 Qdrant

**Qdrant는 문서의 벡터를 저장하고, 질문 벡터와 가까운 문서를 찾는 오픈소스 벡터 데이터베이스입니다.**<br>
이 실습에서는 문서 벡터와 함께 정책 원문과 정책 유형도 보관하므로, 검색 결과에서 원문과 유형을 함께 읽을 수 있습니다.

앞 단원의 `SimpleVectorStore`는 Spring 애플리케이션의 메모리에 문서를 저장하고 검색했습니다.<br>
이번에는 **Qdrant를 Docker 컨테이너에서 별도 서버로 실행**합니다.<br>
애플리케이션은 같은 `VectorStore` 인터페이스를 사용하고, 그 구현체인 Spring AI의 `QdrantVectorStore`가 Qdrant 서버에 저장·검색을 요청합니다. [Spring AI의 Qdrant 소개](https://docs.spring.io/spring-ai/reference/api/vectordbs/qdrant.html)

검색할 때 임베딩 모델이 질문을 벡터로 바꾸면, Spring AI는 **질문 벡터와 정책 유형 조건을 한 검색 요청에 담아** Qdrant에 보냅니다.<br>
Qdrant는 조건에 맞는 문서 안에서 벡터 유사도로 결과를 고릅니다.

[09-3에서 배운 메타데이터 필터](../09-00-embeddings-search/03-search.md)와 같은 Spring AI API를 사용합니다.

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
