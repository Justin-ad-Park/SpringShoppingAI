# 10-9. 키워드로 후보를 좁힌 뒤 질문으로 정책 검색하기

**학습 목표** 메타데이터 필터와 인덱스로 벡터 검색 범위를 줄이는 원리를 이해하고, Spring AI와 Qdrant에서 적용하는 방법을 익힙니다.

> [!WARNING]
> **[⚠️ 주의] 학습용 초기화 — 시작할 때 기존 컬렉션의 데이터를 삭제합니다**
>
> 앱과 Live 테스트는 시작할 때마다 `learning10_keyword_policies`를 삭제·재생성하고 정책을 새로 색인합니다.<br>
> 로컬 테스트도 별도의 고정 컬렉션 `learning10_keyword_policies_local`을 같은 방식으로 초기화합니다.<br>
> **기존 정책·키워드·벡터가 모두 사라지므로 이 시작 코드를 상용 서비스에 그대로 적용하면 안 됩니다.**<br>
> 삭제 후 모델 호출이 실패해도 이전 데이터가 복구되는 것은 아닙니다.<br>
> 상용 서비스는 저장된 데이터를 보존하고 필요한 변경분을 별도로 반영해야 합니다. 이 실습은 학습 흐름을 단순하게 보여 주기 위한 구성입니다.<br>
> 앱·Live를 다시 시작할 때마다 키워드 추출과 문서 임베딩에 OpenAI API 사용량이 발생합니다.

## 1. 문서가 방대한 경우 메타데이터 색인으로 범위를 줄인 후 벡터 유사도 검색을 해서 성능을 높일 수 있다.

벡터 유사도 검색은 **질문과 문서를 숫자 벡터로 표현하고, 두 벡터가 얼마나 가까운지 비교해 관련 문서를 찾는 방법**입니다.<br>
텍스트를 이런 벡터로 바꾸는 작업을 **임베딩(embedding)**이라고 합니다.<br>
비슷한 뜻이라면 서로 다른 단어로 표현해도 찾을 수 있다는 점이 특징입니다.<br>
기초 예시는 [09-1](../09-00-embeddings-search/01-vectors.md)에서 복습할 수 있습니다.

상품 설명·배송 안내·반품 규정처럼 다양한 문서가 방대하게 저장되어 있다고 생각해 봅시다.<br>
조건 없이 벡터 검색을 하면 이 문서들 전체가 검색 결과로 선택될 수 있는 범위에 들어갑니다.<br>
반품 문서만 필요한 상황이라면 **반품 문서를 먼저 골라 검색 범위를 줄인 뒤, 그 안에서 질문과 의미가 가까운 문서를 찾는 방식**으로 검색 부담을 줄일 수 있습니다.

이때 문서를 먼저 고르는 기준으로 **메타데이터**를 사용합니다.<br>
메타데이터는 본문과 함께 저장하는 분류·출처·키워드 같은 부가 정보이며, 이 수업에서는 `keywords`라는 필드에 키워드 목록을 담습니다.<br>
또한 저장소에 `keywords`의 **색인(인덱스)**을 미리 만들어, 특정 키워드를 가진 문서 ID를 효율적으로 찾을 수 있게 합니다.<br>
이 실습에서는 `반품`이라는 값으로 `return-deadline`, `return-defect-cost`, `return-opened`, `return-shipping-fee` 정책을 찾습니다.<br>
이름은 각 정책 파일명에서 가져온 메타데이터의 `policy_id` 값입니다.

![문서의 본문·임베딩 벡터·메타데이터 구성과 keywords 색인으로 반품 후보를 고른 뒤 질문으로 벡터 유사도 검색을 하는 과정](img/keyword-metadata-index-search.jpg)

*그림은 이 실습의 정책 파일 8개와 2026-12-07 Live 테스트에서 기록한 키워드·검색 순위에 맞췄습니다. 문서 벡터의 실제 숫자는 생략했으며, 색인의 내부 자료구조는 원리를 설명하도록 단순화했습니다. 추출 키워드와 검색 순위는 실행마다 달라질 수 있습니다.*

그림은 **미리 준비하는 작업**과 **검색 요청마다 수행하는 두 단계**로 읽습니다.

1. **미리 준비 — 본문·문서 벡터·메타데이터 저장과 색인 생성**<br>
   벡터 저장소는 문서의 본문, 본문을 임베딩한 벡터, 메타데이터를 함께 관리합니다.<br>
   그림의 `return-defect-cost` 정책은 본문에 불량 반품 비용을 설명하고, 해당 실행에서 추출한 `keywords`는 `[반품, 상품, 비용, 배송비, 판매자]`입니다.<br>
   저장소에 `keywords` 색인을 만들면 `반품`이라는 값으로 이 정책을 포함한 후보 문서들을 찾을 수 있습니다.
2. **1차 선택 — 메타데이터 색인으로 후보 문서 찾기**<br>
   저장소는 `keywords` 목록에 `반품`이 포함된다는 조건으로 색인을 조회해 위의 네 정책을 선택합니다.<br>
   이 단계에서는 **저장된 키워드 값이 조건과 일치하는지**로 후보를 고르며, 질문과 문서의 의미가 얼마나 가까운지는 계산하지 않습니다.<br>
   단순 변심 반품 신청 기한·불량 상품 반품 비용·개봉 상품 반품 제한·단순 변심 반품 배송비 문서가 모두 남아 있고, 아직 관련성 순위는 없습니다.
3. **2차 검색 — 선택된 후보 안에서 벡터 유사도로 순위 정하기**<br>
   “상품이 불량이면 돌려보내는 비용은 누가 부담하나요?”라는 질문을 임베딩하고, 저장소가 앞서 선택한 후보 범위 안에서 벡터 검색을 수행합니다.<br>
   기록된 결과는 `return-defect-cost` → `return-shipping-fee` → `return-opened` → `return-deadline` 순입니다.<br>
   같은 `반품` 키워드를 가진 네 문서 중에서도, 질문이 묻는 불량 상품의 반품 비용을 설명한 문서가 1위입니다.

즉, **메타데이터 필터는 검색 결과로 선택할 수 있는 문서를 고르고, 벡터 유사도 검색은 그 문서들의 관련성 순위를 정합니다.**<br>
메타데이터 색인은 첫 단계에서 조건에 맞는 후보를 효율적으로 찾도록 돕습니다.<br>
방대한 문서 중 필요한 후보가 소수라면 벡터 검색 범위를 크게 줄일 수 있지만, 후보 수의 감소가 곧 같은 비율의 응답 시간 단축을 뜻하지는 않습니다.<br>
실제 속도는 데이터 크기·조건·저장소의 검색 방식에 따라 달라지며, [9절](#9-성능과-검색-품질의-결과-해석)에서 실습 결과를 해석합니다.

## 2. 메타데이터: 본문을 설명하는 부가 정보

**메타데이터(metadata)는 데이터의 내용·분류·출처 같은 특징을 설명하기 위해 함께 관리하는 부가 정보**입니다.<br>
도서관에서 책의 본문과 함께 저자·분류·출판일을 관리하는 것과 같습니다.

Spring AI의 `Document`는 본문을 `text`에, 부가 정보를 `metadata`에 담습니다.<br>
다음은 그림의 `return-defect-cost` 정책에서 본문과 메타데이터를 발췌한 예시입니다.<br>
본문은 첫 번째 안내 문장만 표시하고, 키워드는 그림과 같은 Live 테스트 기록을 사용했습니다.<br>
`excerpt_keywords` 등 다른 메타데이터 필드는 생략했습니다.

```json
{
  "text": "상품에 하자가 있거나 주문한 것과 다른 상품을 받은 경우 반품 배송비는 판매자가 전액 부담합니다.",
  "metadata": {
    "policy_id": "return-defect-cost",
    "title": "불량 상품 반품 비용",
    "keywords": [
      "반품",
      "상품",
      "비용",
      "배송비",
      "판매자"
    ]
  }
}
```

`text`는 고객에게 안내할 근거가 되는 문장입니다.<br>
`metadata`의 `title`은 문서의 제목이고, `keywords`는 문서의 핵심 내용을 나타내는 단어 목록입니다.<br>
Java에서는 메타데이터를 `Map<String, Object>`로 관리하므로 문자열뿐 아니라 위와 같은 목록도 값으로 넣을 수 있습니다.

`title`, `keywords`는 애플리케이션에서 정한 필드명입니다.<br>
본문과 부가 정보를 분리하면 본문을 그대로 보존하면서 제목·출처·키워드 같은 값을 검색 조건이나 결과 표시에 활용할 수 있습니다.<br>
`Document`의 다른 구성 요소는 [10-0](00-document.md)에서 확인합니다.

### 키워드는 문서를 어떤 값으로 설명할까?

**키워드(keyword)는 문서의 핵심 주제나 내용을 나타내는 단어 또는 짧은 표현**입니다.<br>
위 문서에서 `반품`은 주제를, `비용`·`배송비`·`판매자` 등은 본문에 등장하는 세부 내용을 나타냅니다.<br>
하나의 문서에 여러 키워드가 있을 수 있으므로 목록으로 관리합니다.

키워드는 사람이 정하거나 모델로 추출할 수 있습니다.<br>
이 수업의 코드는 채팅 모델로 키워드를 추출한 뒤 `metadata`의 `keywords`에 목록으로 저장합니다.<br>
추출 방법은 개념을 배운 뒤 [7절의 코드](#7-spring-ai와-샘플-코드로-연결하기)에서 다룹니다.

## 5. Qdrant 소개 : 오픈소스 벡터 데이터베이스이자 검색엔진

**Qdrant(큐드런트)는 숫자 벡터를 저장하고, 입력한 벡터와 가까운 데이터를 찾아주는 오픈소스 벡터 데이터베이스이자 검색 엔진**입니다.<br>
문서를 벡터로 바꾸어 저장하면 질문도 같은 방식으로 벡터로 바꿔, 의미가 가까운 문서를 검색하는 데 사용할 수 있습니다.<br>
예를 들어 “불량 상품 반품 배송비”라는 문서를 저장했다면 “고장 난 물건을 돌려보내는 택배비”라는 질문으로도 관련 문서를 찾을 수 있습니다.<br>
같은 글자가 있는지만 검사하는 대신 문서와 질문을 표현한 벡터의 가까움을 이용하기 때문입니다. [Spring AI 공식 문서의 Qdrant 소개](https://docs.spring.io/spring-ai/reference/api/vectordbs/qdrant.html)

데이터베이스에 벡터와 원문을 함께 보관하면 검색할 때마다 문서 벡터를 다시 만들 필요가 없습니다.<br>
Qdrant는 저장된 벡터를 대상으로 검색하고, 선택한 문서의 ID·원문·메타데이터를 결과와 함께 돌려줄 수 있습니다.<br>
이 실습에서는 애플리케이션과 별도로 Qdrant 서버를 기존 Docker Desktop의 컨테이너로 실행합니다.

### 가까운 벡터 찾기와 조건으로 범위 제한하기

Qdrant의 기본 검색 기능은 **입력 벡터에 가까운 이웃을 찾아 반환하는 것**입니다.<br>
가까운 이웃을 `k`개 찾는 검색을 **k-NN(k-nearest neighbors, 최근접 이웃 검색)**이라고 부릅니다.<br>
이 수업에서는 질문에 가까운 문서들을 찾는 데 해당하며, Spring AI의 `topK`로 반환 개수의 상한을 정합니다.

많은 벡터에서 가까운 이웃을 효율적으로 찾기 위해 Qdrant는 **HNSW라는 벡터 인덱스 방식**을 사용합니다.<br>
HNSW는 벡터들을 연결한 여러 층의 탐색 구조를 만들고, 큰 범위에서 가까운 영역을 찾은 뒤 더 세밀한 층으로 내려가며 탐색하는 방법입니다.<br>
실제 검색에서는 데이터 크기와 필터 조건에 따라 인덱스 탐색이나 직접 비교 등 적절한 방법이 선택됩니다. [Qdrant 벡터 인덱스 설명](https://qdrant.tech/documentation/manage-data/indexing/#vector-index)

여기에 **메타데이터 필터링**을 결합할 수 있습니다.<br>
예를 들어 키워드가 `반품`인 문서만 선택할 수 있도록 제한하면서, 질문 벡터에 가까운 문서들을 찾습니다.<br>
메타데이터 필터용 인덱스는 조건에 맞는 문서를 파악하는 역할이고, 벡터 검색용 인덱스는 가까운 벡터를 찾는 역할입니다.<br>
이 두 기능의 결합이 이번 수업에서 Qdrant를 사용하는 핵심 이유입니다.

### 임베딩 모델·Spring AI·Qdrant의 역할

이 실습에서 문서의 의미를 숫자로 변환하는 작업은 임베딩 모델이 수행합니다.<br>
Spring AI와 Qdrant는 그 벡터를 저장·검색하는 과정에서 다음 역할을 맡습니다.

| 구성 요소 | 역할 |
|---|---|
| `EmbeddingModel` | 문서·질문을 벡터로 변환하는 모델 호출 |
| Spring AI의 `QdrantVectorStore` | Java의 `Document`·검색 요청을 받아 임베딩 호출과 Qdrant 통신을 연결하고 결과를 Document로 반환 |
| Qdrant 서버 | 벡터·본문·메타데이터를 보관하고, 필터 조건과 벡터의 가까움을 이용해 검색 |

`QdrantVectorStore`는 애플리케이션 안의 Java 객체이고, Qdrant는 그 객체가 접속하는 데이터베이스 서버입니다.<br>
Starter는 통신에 필요한 객체를 준비하고, 서버는 별도의 시작 스크립트로 실행합니다.

앞에서 사용한 `SimpleVectorStore`는 애플리케이션 메모리에서 문서를 보관하고 벡터를 비교했습니다.<br>
Qdrant를 사용하면 애플리케이션은 저장·조회 요청을 외부 저장소 서버로 보냅니다.

| 구분 | 앞 수업의 `SimpleVectorStore` | 이번 실습의 Qdrant |
|---|---|---|
| 실행 위치 | Java 애플리케이션 내부 | 별도 컨테이너 |
| 데이터 보관 | 예제에서 만든 메모리 저장소 | Qdrant 저장 공간과 연결된 Docker 볼륨 |
| 이 수업과 관련된 기능 | 앞 수업의 기본 검색·필터 복습 | 키워드 배열 원소 조회, 필터용 인덱스, 벡터 검색 |
| Spring AI에서 사용하는 방법 | `SimpleVectorStore` 구현체 | `QdrantVectorStore` 구현체 |

두 구현체는 Spring AI의 `VectorStore` 인터페이스로 문서 적재·유사도 검색을 사용할 수 있습니다.<br>
배열 원소의 일치 조회처럼 저장소 고유의 기능은 해당 저장소의 지원 방식도 확인해야 합니다.<br>
이번에는 그 기능을 제공하는 Qdrant를 사용합니다.

### 컬렉션과 payload는 저장 구조의 이름입니다

Qdrant의 **컬렉션(collection)**은 같은 벡터 차원과 유사도 설정으로 관리할 문서들을 모아 두는 저장 단위입니다.<br>
문서 한 건은 ID·벡터·**payload**를 가진 항목으로 저장됩니다.<br>
payload는 본문과 메타데이터 같은 부가 값을 담는 영역입니다.

비교할 문서와 질문은 같은 임베딩 모델과 차원으로 벡터를 만들어야 합니다.<br>
차원은 벡터 배열의 길이이며, 모델이 다르면 차원이 같아도 의미를 같은 기준으로 비교할 수 없습니다.

이 실습의 `QdrantVectorStore`는 Spring AI의 값을 다음처럼 저장합니다.

| 애플리케이션에서 준비한 값 | Qdrant에 저장되는 위치 |
|---|---|
| `Document.id` | 문서를 구분하는 ID |
| 문서 본문으로 만든 임베딩 | 문서의 벡터 |
| `Document.text` | payload의 `doc_content` |
| `Document.metadata`의 `keywords` | payload의 `keywords` |
| `Document.metadata`의 `policy_id`·`title` | payload의 같은 이름 필드 |

`policy_id`는 파일명에서 얻는 읽기 쉬운 정책 식별자입니다.<br>
1차에서 선택한 정책들을 2차 검색에 전달할 때 사용합니다.<br>
`Document.id`는 저장소에서 문서를 구분하는 ID이며, 샘플은 Spring AI Qdrant 구현에 맞춰 파일명에서 일정한 UUID(정해진 형식의 고유 식별자)를 만듭니다.<br>
예제 파일의 전체 목록은 실습 부분에서 소개합니다.

Qdrant의 **`keyword` 타입 인덱스**는 문자열 값의 일치 조건에 사용하는 필터용 인덱스입니다.<br>
이 실습은 `keywords`와 `policy_id` 필드를 이 타입으로 인덱싱합니다.<br>
`keywords`는 애플리케이션의 필드명이고, `keyword`는 Qdrant의 인덱스 타입명입니다.

### Spring AI에서 Qdrant를 연결하는 방법

다음 의존성이 Qdrant 연동과 Spring Boot 자동 구성을 제공합니다.<br>
[실제 build.gradle](../../../labs/10-09-keyword-metadata/build.gradle)의 발췌입니다.

```groovy
implementation 'org.springframework.ai:spring-ai-starter-vector-store-qdrant'
```

[application.yml](../../../labs/10-09-keyword-metadata/src/main/resources/application.yml)의 연결 설정은 다음과 같습니다.

```yaml
spring:
  ai:
    vectorstore:
      qdrant:
        host: ${QDRANT_HOST:127.0.0.1}
        port: ${QDRANT_GRPC_PORT:6334}
        use-tls: false
        collection-name: learning10_keyword_policies
        initialize-schema: true
```

위 설정은 모두 `spring.ai.vectorstore.qdrant` 아래에 둡니다.<br>
각 항목은 다음을 정합니다.

| 설정 | 의미와 실습에서의 사용 |
|---|---|
| `host`·`port` | Qdrant 서버에 접속할 주소와 gRPC 포트. 기본 실습 주소는 `127.0.0.1:6334` |
| `use-tls` | 암호화된 연결을 사용할지 지정. 로컬 컨테이너는 `false` |
| `collection-name` | 문서를 저장하고 검색할 컬렉션 이름 |
| `initialize-schema` | 컬렉션이 없을 때 생성하도록 할지 지정. 기본값은 `false`이며 실습은 `true` |

Starter의 자동 구성은 이 설정을 읽어 Qdrant 클라이언트와 `QdrantVectorStore` 빈을 준비합니다.<br>
Service는 `VectorStore` 타입을 생성자에서 주입받아 사용합니다.<br>
이때 문서·질문 벡터를 생성할 `EmbeddingModel` 빈도 필요하며, 이 모듈은 OpenAI Starter로 준비합니다.<br>
컬렉션을 자동 생성할 때 기본 유사도 방식은 코사인이며, 벡터 차원은 `dimensions` 설정 또는 임베딩 모델의 차원을 사용합니다.<br>
공식 문서는 컬렉션을 미리 준비하는 방법을 권장하며, 이번 실습은 `initialize-schema: true`로 초기 준비를 간소화했습니다.<br>
**키워드 필드의 인덱스는 샘플 코드에서 별도로 생성**합니다.<br>
[Spring AI Qdrant 연동](https://docs.spring.io/spring-ai/reference/api/vectordbs/qdrant.html)

### 연결한 저장소의 최소 사용 방법

`policyVectorStore`가 주입받은 `VectorStore`이고 `policies`가 준비한 Document 목록이라면, 기본 적재·검색 호출은 다음과 같습니다.<br>
아래는 필터를 추가하기 전 API 사용법을 설명하는 최소 예시입니다.

```java
policyVectorStore.add(policies);

List<Document> foundPolicies = policyVectorStore.similaritySearch(SearchRequest.builder()
        .query("상품이 불량이면 돌려보내는 비용은 누가 부담하나요?")
        .topK(policies.size())
        .build());
```

`add()`는 문서 벡터를 만들어 본문·메타데이터와 함께 저장합니다.<br>
`similaritySearch()`는 질문 벡터를 만들어 Qdrant에 검색을 요청하고, 본문·메타데이터·유사도 점수를 가진 Document 목록을 반환합니다.<br>
7절에서는 이 기본 검색에 키워드 후보 조회와 범위 조건을 추가합니다.

> [!TIP]
> **[💡 참고] 본문의 연결 포트와 관리 화면 포트**
>
> Spring AI는 클라이언트·서버 통신 방식인 gRPC의 포트 `6334`로 Qdrant에 연결합니다.<br>
> REST API와 관리 화면은 `6333`을 사용합니다.<br>
> 실행·종료 스크립트, Docker 볼륨, 포트 변경 방법은 [Qdrant 실행 안내](../../../labs/10-09-keyword-metadata/runShell/README.md)에 있습니다.

## 6. 저장 준비와 검색 요청의 전체 흐름

키워드와 문서 벡터는 저장할 때 준비해 두고, 검색할 때 다시 사용합니다.<br>
이 실습에서 OpenAI는 키워드와 벡터를 만들고, Qdrant는 저장된 값을 조회하고 검색합니다.

### 저장 준비에서 수행하는 작업

이 학습용 애플리케이션은 시작할 때 고정 이름의 컬렉션을 삭제하고 빈 컬렉션으로 다시 만듭니다.<br>
그다음 아래 작업을 매번 수행해 정책 8개를 새로 저장합니다.<br>
검색하는 동안에는 이렇게 저장한 키워드와 문서 벡터를 사용합니다.

| 순서 | 처리 주체와 작업 | 다음 단계에 전달할 값 |
|---|---|---|
| 1 | 애플리케이션이 `TextReader`로 파일 읽기 | `List<Document>` |
| 2 | `KeywordMetadataEnricher`가 채팅 모델에 문서별 키워드 요청 | 문서의 `excerpt_keywords` 문자열 |
| 3 | 애플리케이션이 추출 문자열을 나누고 정리 | 문서의 `keywords` 목록 |
| 4 | 애플리케이션이 Qdrant 필터용 인덱스 준비 | `keywords`·`policy_id` 인덱스 |
| 5 | `VectorStore.add()`가 임베딩 모델 호출과 Qdrant 저장 연결 | 문서 벡터·본문·메타데이터 |

### 검색 요청마다 수행하는 작업

| 순서 | 처리 주체와 작업 | 결과 |
|---|---|---|
| 1차 | Qdrant가 키워드 조건에 맞는 문서 조회 | 여러 후보 문서. 유사도 점수 없음 |
| 범위 전달 | 애플리케이션이 후보의 `policy_id` 목록 추출 | 2차 검색의 ID 조건 |
| 2차 | Spring AI가 질문을 임베딩하고 Qdrant에 ID 조건과 함께 전달 | 후보 안에서 점수순으로 검색한 문서 |

1차 조회에서는 모델을 호출하지 않습니다.<br>
2차에서는 **질문 벡터를 새로 만들고 저장된 문서 벡터와 비교**합니다.<br>
문서를 다시 임베딩하거나 키워드를 다시 추출하지 않습니다.

## 7. Spring AI와 샘플 코드로 연결하기

이제 위 흐름을 실제 코드에 연결합니다.<br>
아래 API와 샘플 메서드를 구분해 읽습니다.

| 구분 | 기능·코드 | 하는 일 |
|---|---|---|
| Spring AI 제공 | `TextReader.read()` | 파일을 Document 목록으로 읽음 |
| Spring AI 제공 | `KeywordMetadataEnricher.apply()` | 모델이 추출한 키워드를 문서에 추가 |
| Spring AI 제공 | `VectorStore.add()`·`similaritySearch()` | 임베딩 호출과 저장·검색을 연결 |
| Qdrant 제공 | 인덱스 생성·`scroll` | 필터 검색 구조 준비와 메타데이터만으로 조회 |
| 샘플에서 작성 | `Lesson09PolicyIndexingService` | 파일 읽기·키워드 추출·색인 생성·문서 저장으로 검색 준비 |
| 샘플에서 작성 | `Lesson09PolicySearchService` | 저장된 정책에서 후보 조회와 벡터 검색 |

`Lesson09PolicyIndexingService`는 **검색할 정책을 준비하고 저장하는 역할**, `Lesson09PolicySearchService`는 **저장된 정책을 조회하는 역할**입니다.<br>
애플리케이션이 시작할 때 색인 Service가 학습용 컬렉션을 초기화하고 정책을 저장하며, 테스트는 검색 Service로 조회합니다.

### 7-1. 파일을 읽고 키워드 추출하기

`TextReader`의 최소 사용 예시입니다.<br>
`ClassPathResource`는 이 모듈의 resources 안에 있는 파일을 가리킵니다.

```java
var resource = new ClassPathResource("policies/return-defect-cost.txt");
List<Document> policies = new TextReader(resource).read();
```

파일 내용을 담은 문서 한 개가 목록으로 반환됩니다.<br>
[Lesson09PolicyIndexingService](../../../labs/10-09-keyword-metadata/src/main/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09PolicyIndexingService.java)의 내부 메서드 `readPolicies()`는 폴더의 각 파일을 읽어 하나의 목록으로 모으고, 파일명으로 `policy_id`, 첫 줄로 `title`을 추가합니다.<br>
각 파일이 짧은 정책 하나이므로 이번에는 청크로 더 나누지 않습니다.

다음은 Spring AI 키워드 추출 기능의 최소 사용 예시입니다.<br>
`chatModel`은 주입받은 채팅 모델이며 `5`는 모델에 요청할 키워드 수입니다.

```java
var keywordMetadataEnricher = new KeywordMetadataEnricher(chatModel, 5);
List<Document> enrichedPolicies = keywordMetadataEnricher.apply(policies);
```

`apply()`는 문서마다 모델을 호출하고, 응답 문자열을 기존 문서의 `metadata`에 `excerpt_keywords`라는 키로 추가합니다.<br>
반환되는 값도 Document 목록입니다.<br>
여기까지는 키워드를 추출하는 단계이며 저장소 적재는 다음 단계에서 실행합니다.

최소 예시의 기본 프롬프트 대신, 실제 Service는 다음 생성자로 한국어 추출 지시를 전달합니다.<br>
실제 생성자의 발췌입니다.

```java
keywordMetadataEnricher = new KeywordMetadataEnricher(
        chatModel, new PromptTemplate(KEYWORD_EXTRACTION_INSTRUCTION));
```

`PromptTemplate`은 문서 본문을 넣어 모델에 보낼 요청을 만드는 틀입니다.<br>
`KEYWORD_EXTRACTION_INSTRUCTION`은 해당 Service에 정의한 문자열 상수로, 한국어 명사 3~5개를 쉼표로 구분해 추출하고 큰 주제의 명사를 포함하도록 요청합니다.<br>
템플릿의 `{context_str}` 자리에 Enricher가 각 문서의 본문을 넣습니다.

### 7-2. 모델의 문자열을 검색용 목록으로 바꾸기

그림과 같은 실행에서 `return-defect-cost` 정책에 추가된 값은 다음 문자열입니다.

```json
{
  "excerpt_keywords": "반품, 상품, 비용, 배송비, 판매자"
}
```

배열 원소로 조회하려면 이 값을 목록으로 바꿔 저장해야 합니다.<br>
Service 내부의 `enrichKeywords()`에서 빈 값 검증을 생략하고 변환·대입 부분을 발췌했습니다.

```java
List<String> keywords = Arrays.stream(extractedKeywords.split(","))
        .map(String::strip)
        .filter(keyword -> !keyword.isEmpty())
        .distinct()
        .toList();
// 빈 목록 검증 부분 생략
policy.getMetadata().put("keywords", keywords);
```

`split(",")`가 쉼표로 나누고, `map(String::strip)`이 각 원소 앞뒤 공백을 지웁니다.<br>
`filter`는 빈 원소를 제외하고 `distinct`는 중복을 제거합니다.<br>
마지막 `toList()`가 목록을 만듭니다.<br>
모델 원문은 남기므로 변환 뒤의 **메타데이터 부분**은 다음처럼 됩니다.

```json
{
  "excerpt_keywords": "반품, 상품, 비용, 배송비, 판매자",
  "keywords": [
    "반품",
    "상품",
    "비용",
    "배송비",
    "판매자"
  ]
}
```

위 두 JSON은 같은 실행에서 문자열을 목록으로 바꾼 모습을 보여 줍니다.<br>
모델이 항상 같은 단어·개수를 반환하는 것은 아닙니다.<br>
코드가 추출하지 않은 단어를 임의로 보충하지는 않습니다.

### 7-3. 학습용 컬렉션을 시작할 때마다 새로 만들고 색인하기

[Lesson09PolicyIndexingService.recreatePolicyIndex()](../../../labs/10-09-keyword-metadata/src/main/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09PolicyIndexingService.java)는 기존 컬렉션을 삭제·재생성한 뒤 파일 읽기·키워드 추가·색인을 수행합니다.<br>
실제 메서드에서 로그 출력만 생략한 발췌입니다.

```java
public void recreatePolicyIndex() throws IOException {
    policyMetadataSearch.recreateCollection();
    List<Document> policies = readPolicies();
    List<Document> policiesWithKeywords = enrichKeywords(policies);
    policyMetadataSearch.initializeKeywordIndexes();
    policyVectorStore.add(policiesWithKeywords);
}
```

처음의 `recreateCollection()`은 **설정된 컬렉션 전체를 삭제하고 다시 생성하는 샘플 메서드**입니다.<br>
Qdrant SDK를 사용하며, Spring AI가 준비한 벡터 차원·유사도 설정을 읽어 새 컬렉션에도 동일하게 적용합니다.<br>
컬렉션 이름은 바꾸지 않으므로 이전 실행이 강제 종료되어도 다음 시작에서 같은 컬렉션을 초기화합니다.<br>
`readPolicies()`와 `enrichKeywords()`는 이 Service 내부에서만 사용하는 `private` 메서드입니다.<br>
`initializeKeywordIndexes()`는 샘플 메서드로, Qdrant Java 클라이언트 라이브러리(SDK)를 사용해 `keywords`와 `policy_id` 필드에 `keyword` 인덱스를 만듭니다.<br>
`policyVectorStore.add()`는 Spring AI API로, 키워드를 추가한 문서를 임베딩하고 본문·메타데이터와 함께 Qdrant에 저장합니다.<br>
테스트가 출력할 메타데이터와 전체 정책 수는 검색 Service의 `findAllPolicies()`로 저장소에서 읽습니다.

이 초기화 메서드를 시작 시 호출하는 코드는 [KeywordMetadataApplication](../../../labs/10-09-keyword-metadata/src/main/java/com/example/ailearning/l10keywords/KeywordMetadataApplication.java)에 있습니다.

```java
@Bean
ApplicationRunner initializePolicyIndex(Lesson09PolicyIndexingService indexingService) {
    return args -> indexingService.recreatePolicyIndex();
}
```

`ApplicationRunner`는 Spring Boot가 애플리케이션 시작 과정에서 빈 준비를 마친 뒤 한 번 실행하는 초기화 코드입니다.<br>
`@Bean`으로 등록한 람다는 실행 시 색인 Service를 호출합니다.<br>
앱을 다시 시작하면 기존 컬렉션을 삭제하고 다시 색인합니다.<br>
`@SpringBootTest`도 애플리케이션을 시작하므로 같은 초기화 과정을 거칩니다.<br>
`initialize-schema: true`는 컬렉션이 없을 때 Spring AI가 준비하는 설정입니다.<br>
이 설정 자체가 기존 데이터를 삭제하는 것은 아니며, 이 실습의 `recreateCollection()`이 별도로 삭제·재생성을 수행합니다.

시작 로그에서 삭제를 알리는 경고와 정책 8개를 색인한 결과를 확인합니다.<br>
로그 메시지 부분을 발췌하면 다음과 같습니다.

```text
학습용 초기화: 설정된 Qdrant 컬렉션의 기존 정책을 모두 삭제하고 다시 색인합니다. 상용 서비스에 적용하지 마세요.
학습용 컬렉션을 다시 생성하고 정책 8개를 색인했습니다.
```

종료 시에는 컬렉션을 남겨 Dashboard에서 결과를 확인할 수 있게 합니다.<br>
다음 앱·테스트 시작 때 같은 컬렉션을 초기화하므로 종료 시 정리 코드의 실행 여부에 의존하지 않습니다.

### 7-4. 키워드로 여러 후보 조회하기

애플리케이션은 다음 샘플 메서드를 호출합니다.<br>
입력은 검색할 키워드이고, 반환값은 Qdrant에서 조회한 Document 목록입니다.

```java
List<Document> candidates = searchService.findKeywordCandidates("반품");
```

[QdrantPolicyMetadataSearch](../../../labs/10-09-keyword-metadata/src/main/java/com/example/ailearning/l10keywords/qdrant/QdrantPolicyMetadataSearch.java)는 내부에서 다음 Qdrant 조건을 만듭니다.<br>
`addMust`는 반드시 만족해야 하는 조건을 추가하고, `matchKeyword`는 지정 필드 값과 입력 문자열의 일치를 검사합니다.

```java
Filter keywordFilter = Filter.newBuilder()
        .addMust(matchKeyword("keywords", keyword))
        .build();
```

이 조건으로 Qdrant의 `scroll`을 호출해 문서를 조회합니다.<br>
`scroll`은 질문 벡터가 없는 조회 기능입니다.<br>
보조 코드는 여러 페이지를 끝까지 읽고 Qdrant 응답을 Document로 변환합니다.<br>
첫 학습에서는 **입력 키워드 → 후보 문서 목록**의 관계를 확인하고, 페이지 처리의 자세한 구현은 위 소스에서 확인합니다.

후보 문서의 `score`는 `null`입니다.<br>
샘플이 정책 ID순으로 정렬해 출력하지만, 아직 질문과의 관련성 순위는 아닙니다.

### 7-5. 조회한 후보 안에서 질문으로 유사도 검색하기

1차 결과를 그대로 2차 검색에 전달합니다.

```java
List<Document> foundPolicies = searchService.searchWithinCandidates(
        candidates, "상품이 불량이면 돌려보내는 비용은 누가 부담하나요?", candidates.size());
```

`searchWithinCandidates()`는 후보 문서에서 ID를 읽어 조건을 만듭니다.<br>
실제 코드의 발췌입니다.

```java
List<Object> candidatePolicyIds = candidates.stream()
        .map(policy -> policy.getMetadata().get("policy_id"))
        .distinct()
        .toList();
var candidateFilter = new FilterExpressionBuilder()
        .in("policy_id", candidatePolicyIds)
        .build();
```

`candidatePolicyIds`는 1차에서 선택한 정책 ID 목록입니다.<br>
여기서 `in`은 문서의 **단일 `policy_id` 값이 그 목록 중 하나인지** 검사합니다.<br>
1차의 키워드 배열 원소 조회와 구분합니다.<br>
`List<Object>`는 메타데이터 값과 이 빌더가 받는 목록 타입에 맞춘 선언이며, 이 샘플의 실제 ID 값은 문자열입니다.

이 조건과 질문을 Spring AI에 함께 전달합니다.

```java
return policyVectorStore.similaritySearch(SearchRequest.builder()
        .query(question)
        .filterExpression(candidateFilter)
        .similarityThreshold(SearchRequest.SIMILARITY_THRESHOLD_ACCEPT_ALL)
        .topK(topK)
        .build());
```

`FilterExpressionBuilder`로 만든 조건은 Spring AI의 공통 필터 표현식입니다.<br>
`QdrantVectorStore`가 이를 Qdrant가 이해하는 필터로 변환해 서버에 전달합니다.<br>
Qdrant 전용 조회 API를 직접 사용한 1차 `scroll`과, Spring AI API로 조건을 전달하는 이 2차 검색을 구분해 읽습니다. [공식 메타데이터 필터링 설명](https://docs.spring.io/spring-ai/reference/api/vectordbs/qdrant.html#_metadata_filtering)

- `query`는 임베딩할 질문입니다.
- `filterExpression`은 Qdrant에서 적용할 후보 ID 조건입니다.<br>
  검색한 뒤 Java에서 범위 밖 결과를 지우는 방식이 아닙니다.
- `similarityThreshold`는 결과를 남길 유사도 하한입니다.<br>
  이번 비교는 후보의 순위를 보기 위해 하한을 모두 허용합니다.
- `topK`는 반환할 문서 수의 상한입니다.<br>
  호출 예시의 `candidates.size()`는 그림처럼 후보 네 개의 순위를 모두 받겠다는 뜻입니다.

1차 후보가 비어 있으면 이 샘플은 빈 목록을 반환하며 질문 임베딩과 2차 검색을 생략합니다.<br>
전체 정책으로 검색 범위를 자동 확대하지 않습니다.

## 8. 테스트로 개념과 동작 확인하기

### 실습에서 사용할 정책

이제 앞서 배운 필터와 유사도 검색을 함께 실행합니다.<br>
[정책 파일 폴더](../../../labs/10-09-keyword-metadata/src/main/resources/policies)의 파일 하나가 짧은 정책 하나입니다.<br>
금액·기한은 교육용 가상 정책이며 앞 단원과 독립된 데이터입니다.

| 정책 ID | 내용 |
|---|---|
| `return-deadline` | 단순 변심 반품은 수령 후 7일 이내 신청 |
| `return-shipping-fee` | 단순 변심 반품은 구매자가 왕복 6,000원 부담 |
| `return-defect-cost` | 불량 상품 반품 배송비는 판매자가 전액 부담 |
| `return-opened` | 개봉 위생 용품은 단순 변심 반품 제한 |
| `delivery-period` | 일반 배송은 영업일 기준 2~3일 |
| `delivery-island` | 도서산간 추가 운임 3,000원 |
| `refund-period` | 환불 승인 후 영업일 기준 3일 이내 처리 시작 |
| `refund-method` | 결제 수단에 따라 카드 취소·계좌 입금 |

애플리케이션이 시작되면 학습용 컬렉션을 새로 생성하고 색인을 준비합니다.<br>
테스트의 `@BeforeAll`은 색인을 실행하지 않고 검색 Service로 저장된 정책을 읽어 출력합니다.<br>
이후 검색 테스트의 흐름은 다음과 같습니다.

```java
var indexedPolicies = searchService.findAllPolicies();

var candidates = searchService.findKeywordCandidates("반품");
var foundPolicies = searchService.searchWithinCandidates(
        candidates, "상품이 불량이면 돌려보내는 비용은 누가 부담하나요?", candidates.size());
```

### 테스트 1. 고정 응답으로 저장 값과 범위 제한 확인하기

[실습 README의 준비 안내](../../../labs/10-09-keyword-metadata/README.md#준비)에 따라 기존 Docker Desktop에서 Qdrant를 시작합니다.<br>
저장소 루트에서 아래 테스트를 실행합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-09-keyword-metadata:test --tests '*Lesson09KeywordMetadataLocalModelTest'
```

[로컬 테스트](../../../labs/10-09-keyword-metadata/src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09KeywordMetadataLocalModelTest.java)는 키워드·임베딩 HTTP 응답을 고정하며, Qdrant 저장·조회·유사도 검색은 실제 컨테이너에서 실행합니다.<br>
OpenAI API 키는 필요 없습니다.<br>
고정 응답은 앱 시작 전에 설정하고, `learning10_keyword_policies_local` 컬렉션을 삭제·재생성해 검증합니다.<br>
앱·Live와 다른 컬렉션을 사용하므로 실제 모델로 만든 정책과 고정 벡터가 섞이지 않습니다.<br>
종료 시에는 삭제하지 않아 결과를 확인할 수 있으며, 다음 실행에서 같은 이름의 컬렉션을 초기화합니다.

| 입력·실행 | 확인할 결과 | 개념·코드와의 연결 |
|---|---|---|
| 키워드 문자열에 공백과 중복을 넣어 적재 | 원문과 정리된 `keywords` 목록이 함께 저장됨 | 문자열을 나누고 중복을 제거한 7-2의 처리 |
| `반품` 키워드로 1차 조회 | 네 반품 정책이 반환되고 모델 요청 수는 증가하지 않음 | 메타데이터 필터는 벡터 없이 저장된 값으로 조회 |
| 같은 필드에서 `도서산간`으로 조회 | 배송 정책 한 개가 반환됨 | 키워드 값이 바뀌어도 같은 목록 필드를 사용 |
| 이전 문서를 하나 더 저장한 뒤 초기화 메서드 재호출 | 이전 문서는 사라지고 정책 파일 8개를 다시 모델로 처리해 저장 | 기존 컬렉션을 삭제하고 새로 색인하는 학습용 시작 절차 |
| 같은 질문·`topK=4`로 전체 정책 검색과 반품 후보 검색을 각각 실행 | 고정 벡터 설정에서 전체 검색은 배송·환불 정책 4개, 반품 후보 검색은 반품 정책 4개를 반환 | 반환 상한은 같게 하고 키워드로 검색 범위를 제한하는 효과 비교 |
| 없는 키워드 `우주정거장`으로 조회 | 빈 후보·빈 결과, 질문 임베딩 생략 | 후보가 없는 경우의 반환 흐름 |

로컬 비교 테스트는 배송·환불 정책이 전체 검색의 상위에 나오도록 벡터를 고정합니다.<br>
`topK=4`로 조건을 맞췄을 때 키워드로 제한한 검색만 반품 정책 4개를 반환하는지 확인합니다.<br>
두 검색 모두 같은 인덱스가 준비된 저장소를 사용하며, 비교하는 것은 **키워드 조건으로 검색 범위를 제한했는지**입니다.<br>
이 결과를 실제 모델의 정확도 향상이나 인덱스 자체의 성능 개선으로 해석하지 않습니다.

> [!TIP]
> **[🛠️ 실습 팁] 먼저 1차 후보 목록을 확인하세요.**
>
> 순위가 예상과 다르다면 원하는 정책이 후보에 들어왔는지부터 확인합니다.<br>
> 1차에서 제외된 정책은 2차 유사도 검색에서도 선택될 수 없습니다.

### 테스트 2. 실제 모델로 매번 정책을 준비하고 질문별 순위 비교하기

루트 `.env`에 `OPENAI_API_KEY`, `OPENAI_MODEL`, `OPENAI_EMBEDDING_MODEL`을 준비하고 실행합니다.<br>
실제 API 사용량이 발생합니다.<br>
추가 환경·종료 명령은 [실습 README](../../../labs/10-09-keyword-metadata/README.md)에 있습니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-09-keyword-metadata:test --tests '*Lesson09KeywordMetadataOpenAiLiveTest'
```

[Live 테스트](../../../labs/10-09-keyword-metadata/src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09KeywordMetadataOpenAiLiveTest.java)는 앱과 같은 `learning10_keyword_policies` 컬렉션의 정책을 검색합니다.<br>
시작할 때마다 같은 이름의 컬렉션을 삭제·재생성하고 실제 OpenAI로 키워드를 추출하고 문서를 임베딩합니다.<br>
정책 8개는 해당 실행의 세 테스트가 함께 사용하고, 종료 후에도 컬렉션을 남겨 둡니다.<br>
`@BeforeAll`은 저장된 메타데이터를 읽어 출력하는 역할만 합니다.<br>
재실행할 때도 키워드 추출·문서 임베딩·질문 임베딩 모두 실제 OpenAI API 사용량이 발생합니다.<br>
같은 반품 후보 목록에 세 질문을 넣어 다음 정책이 1위인지 검증합니다.

비교 테스트와 앞 절의 호출 예시는 전체 순위를 보여 주기 위해 전체 검색의 `topK`를 정책 수로, 후보 내 검색의 `topK`를 후보 수로 지정합니다.<br>
그림도 같은 실행의 후보 네 개와 검색 순위를 모두 표시했습니다.

| 질문 | 기대하는 1위 | 결과를 해석하는 근거 |
|---|---|---|
| 상품이 불량이면 돌려보내는 비용은 누가 부담하나요? | `return-defect-cost` | 불량 배송비 부담 주체를 설명 |
| 마음이 바뀌었는데 받은 뒤 며칠 안에 반품을 신청해야 하나요? | `return-deadline` | 신청 가능한 기간을 설명 |
| 단순히 마음이 바뀌어서 보내면 왕복 배송비는 얼마인가요? | `return-shipping-fee` | 단순 변심 반품 금액을 설명 |

실행 결과는 **전체 정책 수 → 1차 후보와 키워드 → 질문별 순위** 순서로 읽습니다.<br>
같은 질문을 전체 정책에서 검색한 결과도 함께 출력하므로, 필터가 제외한 문서와 남은 후보의 순위를 비교할 수 있습니다.

2026-12-07의 실제 검증에서는 전체 8개 중 반품 후보 4개가 선택됐고, 세 질문 모두 위 표의 정책이 1위였습니다.<br>
상세 점수와 시간은 아래 실행 발췌에서 확인합니다.

### 🔽 실제 OpenAI·Qdrant 실행 결과

2026-12-07에 `gpt-4.1-mini`로 키워드를 추출하고 `text-embedding-3-small`로 임베딩했습니다. Qdrant 1.18.2에서 실행한 콘솔의 첫 질문 결과를 발췌했습니다. 모델의 키워드·점수·시간은 실행마다 달라질 수 있습니다.

<details>
<summary><strong>👉 클릭하여 후보 수와 전체·후보 검색 결과 펼치기</strong></summary>

```text
검색 범위: 전체 8개 → 후보 4개 | 1차 조회 2.54ms

질문: 상품이 불량이면 돌려보내는 비용은 누가 부담하나요?

[비교: 필터 없는 전체 검색] 8개
- return-defect-cost | 불량 상품 반품 비용 | keywords=[반품, 상품, 비용, 배송비, 판매자] | score=0.5094989538192749
- return-shipping-fee | 단순 변심 반품 배송비 | keywords=[반품, 변심, 배송비, 구매자, 환불] | score=0.4167698621749878
- return-opened | 개봉 상품 반품 제한 | keywords=[반품, 개봉, 위생, 용품, 하자] | score=0.36845719814300537
- return-deadline | 단순 변심 반품 신청 기한 | keywords=[반품, 신청, 기한, 수령일, 상태] | score=0.33270275592803955
- delivery-island | 도서산간 추가 배송비 | keywords=[배송, 도서산간, 추가, 배송비, 우편번호] | score=0.28876104950904846
- delivery-period | 일반 배송 기간 | keywords=[배송, 기간, 지역, 결제, 운송장] | score=0.2444646656513214
- refund-period | 검수 완료 후 환불 처리 기간 | keywords=[환불, 검수, 처리, 기간, 영업일] | score=0.22193029522895813
- refund-method | 결제 수단별 환불 방법 | keywords=[환불, 결제, 카드, 계좌, 일정] | score=0.1776932030916214

[2차: 후보 안에서 유사도 검색] 4개
- return-defect-cost | 불량 상품 반품 비용 | keywords=[반품, 상품, 비용, 배송비, 판매자] | score=0.5094989538192749
- return-shipping-fee | 단순 변심 반품 배송비 | keywords=[반품, 변심, 배송비, 구매자, 환불] | score=0.4167698621749878
- return-opened | 개봉 상품 반품 제한 | keywords=[반품, 개봉, 위생, 용품, 하자] | score=0.36845719814300537
- return-deadline | 단순 변심 반품 신청 기한 | keywords=[반품, 신청, 기한, 수령일, 상태] | score=0.33270275592803955
참고 시간: 전체 검색 452.92ms | 후보 검색 320.29ms | 1·2차 합계 322.82ms
```

같은 후보 네 개에서 나머지 두 질문의 1위는 각각 `return-deadline`, `return-shipping-fee`였습니다. 전체 검색에서도 세 질문의 1위는 같았습니다. 이 실행은 후보 범위 제한과 질문별 순위를 확인한 것이며, 필터가 정답률이나 응답 속도를 높였다는 근거는 아닙니다.

**🔼 ============================= 실제 검색 결과 끝**

</details>


## 9. 성능과 검색 품질의 결과 해석

필터와 인덱스는 검색 대상을 효율적으로 제한하기 위한 수단입니다.<br>
위 실행의 `8개 → 4개`는 선택 가능한 문서 범위가 줄었다는 근거입니다.<br>
현재 테스트가 확인한 것은 후보 조회·범위 제한·질문별 순위이며, 실제 응답 속도가 항상 개선된다는 보장은 아닙니다.

시간 출력에는 질문 임베딩 API 통신도 포함됩니다.<br>
또 두 단계를 보여 주기 위해 후보 문서를 조회하고 다시 검색하므로 왕복 통신이 추가됩니다.<br>
작은 데이터의 단발 시간으로 개선율을 계산하기보다, 실제 서비스에서는 같은 질문 벡터·반환 개수·데이터 조건을 맞추고 반복 측정해야 합니다.

> [!TIP]
> **[💡 참고] 두 단계로 관찰하는 실습과 운영 요청**
>
> 이 실습은 중간 후보를 확인하려고 두 번 조회합니다.<br>
> 중간 문서 목록이 필요 없는 서비스에서는 키워드 조건과 벡터 검색을 한 요청으로 결합해 중간 전송을 줄일 수 있습니다.

모델이 `반품` 대신 `반송`만 추출하면 정확한 일치 조건으로는 해당 문서를 선택하지 못합니다.<br>
키워드가 지나치게 좁거나 누락되면 필요한 문서도 제외됩니다.<br>
추출 프롬프트와 키워드 표준화, 사용자가 선택할 필터의 범위를 데이터에 맞게 검토해야 합니다.

이 샘플은 실제 키워드의 누락이나 기대한 1위 정책의 오류를 테스트 실패로 드러냅니다.<br>
키워드 조건으로 검색 범위를 줄이는 효과와 필요한 문서를 보존하는지는 함께 확인해야 합니다.

## 확인 질문

1. 본문과 메타데이터는 어떤 관계이며, `keywords` 목록을 메타데이터로 저장하는 이유는 무엇인가요?
2. 메타데이터 필터로 여러 문서를 선택한 뒤에도 질문을 이용한 유사도 검색이 필요한 이유는 무엇인가요?
3. 필터 조건을 정하는 것과 그 필드에 인덱스를 만드는 것은 어떻게 다른가요?
4. 이 실습에서 키워드 추출·문서 임베딩·질문 임베딩은 각각 언제 수행하나요?
5. 후보 수가 줄어든 결과와 실제 응답 속도 개선을 구분해야 하는 이유는 무엇인가요?

### 🔽 확인 질문 해설

<details>
<summary><strong>👉 클릭하여 해설 펼치기</strong></summary>

1. 본문은 문서의 실제 내용이고 메타데이터는 그 문서를 설명하는 분류·출처 등의 부가 정보입니다.<br>
   키워드 목록을 메타데이터로 저장하면 본문을 그대로 보존하면서 저장된 단어를 필터 조건으로 사용할 수 있습니다.
2. 필터는 조건을 만족하는 문서의 범위를 정합니다.<br>
   그 안에 기한·비용 등 여러 내용이 남을 수 있으므로, 질문 벡터와 비교해 관련성 순위를 정합니다.
3. 필터는 선택 조건이고 인덱스는 그 조건에 맞는 문서를 효율적으로 찾기 위한 검색 구조입니다.<br>
   메타데이터 필드를 저장했다고 모든 필드의 인덱스가 자동 생성되는 것은 아닙니다.<br>
   이 샘플은 `keywords`와 `policy_id`에 인덱스를 별도로 준비합니다.
4. 이 학습용 앱은 시작할 때마다 컬렉션을 초기화하고 문서별 키워드를 추출하며 문서 벡터를 새로 저장합니다.<br>
   해당 실행의 검색에서는 저장된 키워드와 문서 벡터를 사용합니다.<br>
   1차 키워드 조회는 모델을 호출하지 않습니다.<br>
   후보가 있으면 2차 검색에서 질문을 임베딩해 저장된 문서 벡터와 비교합니다.
5. 후보 범위 외에도 인덱스·저장소의 검색 방법·임베딩 통신·조회 횟수가 시간에 영향을 줍니다.<br>
   후보 수 감소는 범위 제한의 근거이며, 속도는 조건을 맞춘 별도 측정으로 확인해야 합니다.

**🔼 ============================= 확인 질문 해설 끝**

</details>

## 참고 자료

- [Spring AI ETL Pipeline — KeywordMetadataEnricher](https://docs.spring.io/spring-ai/reference/api/etl-pipeline.html): 문서 변환과 `excerpt_keywords` 저장 형식.
- [Spring AI Qdrant 연동](https://docs.spring.io/spring-ai/reference/api/vectordbs/qdrant.html): Qdrant 개념과 HNSW·근접 검색, 연결 전제, Starter 자동 구성, 컬렉션·차원 설정, 기본 적재·검색과 공통 필터 변환을 설명할 때 참고했습니다.
- [Qdrant Filtering](https://qdrant.tech/documentation/search/filtering/): 배열 원소 일치 조건과 메타데이터만 조회하는 `scroll`.
- [Qdrant Indexing](https://qdrant.tech/documentation/manage-data/indexing/): 필터 필드의 payload 인덱스와 검색 방식 선택.
- [Qdrant Local Quickstart](https://qdrant.tech/documentation/quickstart/): Docker 실행과 REST·gRPC·관리 화면.

[09-2 벡터 저장소 복습](../09-00-embeddings-search/02-store.md) · [10-1 문서 적재 복습](01-standard-indexing.md) · [10단원 목차](../10-rag.md) · [다음: 11단원 MCP](../11-mcp-workflow-agent.md)
