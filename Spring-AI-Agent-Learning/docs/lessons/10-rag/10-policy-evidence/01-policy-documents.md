# 10-10-1. 답변 가능한 정책 문서 만들기

[10-10 전체 흐름](../10-policy-evidence.md)에서 문서를 준비하는 단계입니다. 어떤 검색 모델을 사용하더라도 원문에 적용 조건이 없으면 올바른 정책 적용이 어렵습니다.

## 정책 한 건에 무엇을 함께 담을까?

**문서 조각(chunk)**은 검색하고 모델에 전달하는 내용의 단위입니다. “배송비는 고객 부담입니다”만 저장하면 불량 상품과 단순 변심 중 어느 경우인지 알 수 없습니다. **한 가지 정책 판단에 필요한 조건과 규정을 함께 담은 문서**를 검색 단위로 사용합니다.

![적용 조건이 누락된 문서와 조건·규정·예외·출처를 함께 담은 정책 문서 비교](../img/policy-evidence-document.jpg)

그림의 `적용 조건`은 규정을 적용할 상황, `규정`은 그 상황에서 안내할 내용입니다. `예외·제한`은 적용 범위를 좁히거나 다른 정책을 확인해야 하는 경우입니다. `출처`는 고객과 개발자가 규정의 위치를 다시 찾을 수 있는 경로입니다.

## 본문과 메타데이터를 나누어 보관하기

본문은 모델이 읽을 근거이고, **메타데이터**는 그 문서를 식별·분류·추적하기 위해 함께 보관하는 값입니다. `반품 정책 > 불량 상품 반품 배송비`에서 `반품 정책`은 카테고리, `불량 상품 반품 배송비`는 해당 정책의 제목입니다. 이 경로는 문서의 위치를 보여 주며 고객의 질문을 미리 분류하는 값으로 사용하지 않습니다.

샘플은 [policies.json](../../../../labs/10-10-policy-evidence/src/main/resources/policies.json)에 다음 형식으로 정책을 준비합니다.

```json
{
  "id": "return-defect-cost",
  "category": "반품 정책",
  "title": "불량 상품 반품 배송비",
  "conditions": "상품에 하자가 있거나 주문한 것과 다른 상품을 받은 경우",
  "rule": "반품 배송비는 판매자가 전액 부담합니다. 고객에게 수거 비용이나 왕복 운임을 청구하지 않습니다.",
  "exceptions": "단순 변심에는 단순 변심 반품 배송비 정책을 적용합니다."
}
```

`id`는 코드가 인용을 대조하는 고유값입니다. `category + " > " + title`로 출처 경로를 만듭니다. 사람이 읽는 경로를 바꿔도 ID는 유지할 수 있습니다.

| 저장 위치 | 포함하는 값 | 사용하는 주체 |
|---|---|---|
| `Document.id` | `return-defect-cost` | Java 출처 검사 |
| `Document.text` | 제목·조건·규정·예외·출처 경로 | 임베딩 모델, 판단모델, 채팅 모델 |
| `Document.metadata` | `category`, `title`, `sourcePath` | 결과 출력과 문서 추적 |

제목을 메타데이터에만 두면 모델이 받는 본문에서 제목이 빠질 수 있습니다. 이 예제는 제목과 출처 경로를 본문에도 포함해 각 정책을 독립적으로 이해할 수 있게 합니다. 긴 원문을 요약하거나 새로운 정책을 생성하는 LLM 호출은 하지 않습니다.

> [!TIP]
> 긴 정책은 먼저 소제목을 기준으로 나누고 조건·규정·예외가 분리되지 않는지 확인하세요. 짧고 완결된 정책은 그대로 한 문서로 사용하면 됩니다. 예상 질문을 보강하더라도 질문 예시가 승인된 규정을 대신해서는 안 됩니다.

문서의 **업무 범위**도 조건에 넣습니다. 예를 들어 제주 추가 운임은 `주문 상품을 최초 배송하는 경우`라고 적고 반품·교환에는 적용하지 않음을 명시합니다. 모두 배송비라는 단어를 포함하더라도 최초 배송 운임을 반품에 그대로 적용하면 잘못된 답변이 됩니다.

## 파일에서 벡터 저장소로 이어지는 과정

[PolicyDocumentReader](../../../../labs/10-10-policy-evidence/src/main/java/com/example/ailearning/l10evidence/policy/PolicyDocumentReader.java)의 `readDocuments()`가 파일 읽기·필수 항목 검사·`Document` 변환을 한 번의 호출로 수행합니다. 아래 코드는 실제 클래스에서 단계별로 발췌했습니다. import와 단계 사이의 검사 코드를 생략한 발췌는 해당 위치에서 밝힙니다.

### 구현 1. JSON 파일을 정책 객체 배열로 읽기

파일 위치와 JSON 변환 객체는 생성자에서 받습니다.

```java
public PolicyDocumentReader(@Value("classpath:policies.json") Resource policyFile, ObjectMapper objectMapper) {
    this.policyFile = policyFile;
    this.objectMapper = objectMapper;
}
```

`classpath:policies.json`은 모듈의 `src/main/resources/policies.json`을 가리킵니다. Spring은 이 파일을 읽을 수 있는 `Resource`와 JSON 변환을 담당하는 Jackson `ObjectMapper`를 전달합니다. **생성자는 이 객체들을 보관하며, 파일 읽기는 `readDocuments()`를 호출할 때 수행합니다.**

`readDocuments()`의 첫 부분은 다음과 같습니다.

```java
PolicyArticle[] policies;
try (var input = policyFile.getInputStream()) {
    policies = objectMapper.readValue(input, PolicyArticle[].class);
}
```

`PolicyArticle[].class`는 JSON 배열을 `PolicyArticle` 객체들의 배열로 읽으라는 뜻입니다. 파일의 `id`, `category`, `title`, `conditions`, `rule`, `exceptions`가 같은 이름의 record 필드에 들어갑니다. `try (...)`는 읽기가 끝나거나 예외가 나면 파일 스트림을 닫습니다.

정책 객체의 생성자는 필수 항목이 `null`이거나 공백이면 거부합니다. 이어서 Reader가 빈 정책 목록·`null` 항목·중복 ID를 검사합니다. 따라서 잘못된 정책으로 빈 저장소를 만든 뒤 질문을 받는 대신 적재 단계에서 오류를 알립니다. 이 과정에는 LLM이 관여하지 않습니다.

### 구현 2. 정책 객체 한 건을 Document 한 건으로 변환하기

[PolicyArticle](../../../../labs/10-10-policy-evidence/src/main/java/com/example/ailearning/l10evidence/policy/PolicyArticle.java)의 `toDocument()` 전체입니다.

```java
public Document toDocument() {
    String sourcePath = category + " > " + title;
    String policyText = """
            제목: %s
            적용 조건: %s
            규정: %s
            예외·제한: %s
            출처: %s
            """.formatted(title, conditions, rule, exceptions, sourcePath);
    return Document.builder()
            .id(id)
            .text(policyText)
            .metadata(Map.of("category", category, "title", title, "sourcePath", sourcePath))
            .build();
}
```

`formatted(...)`가 `%s` 자리에 제목·조건·규정·예외·출처 경로를 순서대로 넣습니다. `Document.builder()`는 이 본문과 ID·메타데이터를 가진 문서를 만듭니다. **문서 객체를 만드는 시점에는 벡터를 계산하지 않습니다.**

앞의 불량 반품 JSON 한 건에서 만들어지는 `Document.text`는 다음과 같습니다.

```text
제목: 불량 상품 반품 배송비
적용 조건: 상품에 하자가 있거나 주문한 것과 다른 상품을 받은 경우
규정: 반품 배송비는 판매자가 전액 부담합니다. 고객에게 수거 비용이나 왕복 운임을 청구하지 않습니다.
예외·제한: 단순 변심에는 단순 변심 반품 배송비 정책을 적용합니다.
출처: 반품 정책 > 불량 상품 반품 배송비
```

Reader의 마지막 부분은 배열의 각 정책에 이 변환을 적용합니다. 앞의 유효성 검사 부분은 생략한 발췌입니다.

```java
return Arrays.stream(policies)
        .map(PolicyArticle::toDocument)
        .toList();
```

`PolicyArticle::toDocument`는 `policy -> policy.toDocument()`라는 람다와 같은 역할입니다. `map(...)`에 정책 하나를 문서 하나로 바꾸는 메서드를 전달하고, `toList()`로 결과를 모읍니다. 준비한 정책이 14건이므로 반환값은 **`Document` 14건의 목록**입니다. 호출자는 JSON을 읽은 다음 별도로 출처를 붙이거나 본문을 조립할 필요가 없습니다.

### 구현 3. 앱 시작 시 임베딩하고 저장소 빈 준비하기

[PolicyEvidenceConfiguration](../../../../labs/10-10-policy-evidence/src/main/java/com/example/ailearning/l10evidence/PolicyEvidenceConfiguration.java)의 다음 `@Bean` 메서드를 Spring이 실행합니다. 설정 클래스의 다른 메서드와 import는 생략했습니다.

```java
@Bean
VectorStore policyVectorStore(EmbeddingModel embeddingModel, PolicyDocumentReader policyDocumentReader)
        throws IOException {
    var policyVectorStore = SimpleVectorStore.builder(embeddingModel)
            .build();
    // 학습용 메모리 저장소다. 재시작하면 다시 임베딩하며 외부 DB의 기존 데이터를 삭제하지 않는다.
    policyVectorStore.add(policyDocumentReader.readDocuments());
    return policyVectorStore;
}
```

| 호출 | 실제 수행하는 작업 |
|---|---|
| 메서드 매개변수 | Spring이 OpenAI `EmbeddingModel` 빈과 앞서 만든 Reader 빈을 전달 |
| `SimpleVectorStore.builder(...).build()` | 전달받은 임베딩 모델을 사용하는 빈 메모리 저장소 생성 |
| `readDocuments()` | 정책 파일을 읽고 `List<Document>` 반환 |
| `policyVectorStore.add(...)` | **OpenAI 임베딩 API를 호출**해 문서의 벡터를 만들고 문서와 함께 저장 |
| `return policyVectorStore` | 적재가 끝난 저장소를 `VectorStore` 타입의 Spring 빈으로 등록 |

임베딩 모델은 OpenAI starter가 `application.yml`의 `spring.ai.openai.*` 설정을 바탕으로 준비합니다. 그중 `embedding.options.model`이 문서·검색 질문을 벡터로 바꾸는 모델입니다. 답변을 작성하는 `chat.options.model`과 용도가 다릅니다.

이후 `PolicyEvidenceSearch`의 생성자에 **이 메서드가 반환한 저장소 빈**이 전달됩니다. 따라서 호출자가 매 질문마다 파일 읽기·임베딩·적재를 반복하지 않습니다. 테스트에서 Spring 컨텍스트를 시작할 때도 같은 준비 과정을 사용하므로 로컬 테스트는 그 전에 임베딩 HTTP 대역의 주소와 응답을 준비합니다.

> [!NOTE]
> `@Bean`은 이 샘플의 일반적인 빈 준비 시점에 메서드를 실행합니다. `readDocuments()` 자체가 한 번만 실행되도록 잠그는 기능은 아닙니다. 앱 메모리 저장소이므로 프로세스를 재시작하면 다시 읽고 임베딩합니다. 실제 서비스의 정책 버전·판매자·적용 기간 관리는 운영 확장이며, 이 수업은 하나의 가상 쇼핑몰에서 현재 함께 적용하는 정책을 다룹니다.

## 테스트: 템플릿이 실제 검색 문서로 유지되는지 확인하기

[PolicyDocumentReaderUnitTest](../../../../labs/10-10-policy-evidence/src/test/java/com/example/ailearning/l10evidence/policy/PolicyDocumentReaderUnitTest.java)는 여러 카테고리와 고유 ID를 확인하고, 각 문서의 조건·규정·예외·출처가 본문에 남는지 검사합니다. 형식이 잘못되거나 같은 ID가 중복되면 시작 단계에서 오류를 알립니다.

> [!NOTE]
> 모든 정책과 수치는 **학습용 가상 규정**입니다. 실제 쇼핑몰에 적용할 규정이나 법률 안내가 아닙니다. 실서비스에서는 정책 담당자의 승인을 받은 원문을 사용하고, 정책이 달라졌을 때 문서와 색인·평가 질문을 함께 갱신합니다.

이 템플릿은 [Intercom의 독립적으로 이해되는 절·조건 보존 지침](https://www.intercom.com/help/en/articles/7860255-optimizing-content-for-fin), [Zendesk의 템플릿·기술 검토 지침](https://support.zendesk.com/hc/en-us/articles/4408831743258-Best-practices-Developing-content-for-your-knowledge-base)을 참고해 쇼핑 정책에 맞춰 구성했습니다.

다음: [10-10-2. 검색 후보에서 답변 근거 재정렬하기](02-retrieval-reranking.md)
