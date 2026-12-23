# 10-10-1. 답변 가능한 정책 문서 만들기

**학습 목표** 정책 JSON 한 건을 Spring AI의 `Document`로 바꿀 때 본문, ID, 메타데이터에 어떤 값이 들어가는지 설명합니다.

## 불량 상품을 반품하면 배송비는 누가 낼까요?

고객이 “받은 상품이 불량인데 반품 배송비는 누가 내나요?”라고 물었습니다.<br>
답을 찾으려면 배송비를 누가 내는지와 그 기준이 **어떤 반품에 적용되는지**를 함께 알아야 합니다.<br>
같은 반품이라도 고객이 단순히 마음을 바꾼 경우에는 다른 정책을 확인해야 합니다.

샘플의 [policies.json](../../../../labs/10-10-policy-evidence/src/main/resources/policies.json)에는 불량 상품의 반품 배송비 정책이 다음과 같이 들어 있습니다.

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

`conditions`는 이 정책이 적용되는 상황, `rule`은 그때 고객에게 안내할 내용입니다.<br>
`exceptions`에는 단순 변심처럼 다른 정책을 확인해야 하는 경우를 적습니다.

## JSON 한 건이 검색 문서 한 건이 됩니다

이 실습은 정책 JSON 한 건을 `PolicyArticle` 객체 하나로 읽어 Spring AI의 `Document` 하나로 바꿉니다.<br>
이 교재에서는 벡터 저장소에서 찾을 수 있도록 준비한 이 `Document`를 **검색 문서**라고 부릅니다.

다음은 실제 변환된 검색 문서의 본문(`Document.text`)입니다.

```text
제목: 불량 상품 반품 배송비
적용 조건: 상품에 하자가 있거나 주문한 것과 다른 상품을 받은 경우
규정: 반품 배송비는 판매자가 전액 부담합니다. 고객에게 수거 비용이나 왕복 운임을 청구하지 않습니다.
예외·제한: 단순 변심에는 단순 변심 반품 배송비 정책을 적용합니다.
출처: 반품 정책 > 불량 상품 반품 배송비
```

검색에서 이 정책이 선택되면 이 본문을 고객 질문과 함께 답변 모델에 보냅니다.<br>
모델은 본문에서 **어떤 경우에 판매자가 비용을 내는지** 읽어 고객에게 설명할 수 있습니다.<br>
답변에 어떤 본문을 전달하는지는 [10-10-3](03-grounded-answer.md)에서 다룹니다.

| 검색 문서에서 값이 저장되는 곳 | 이 예의 값과 쓰임 |
|---|---|
| `Document.id` | `return-defect-cost`. Java 코드가 답변에서 인용한 정책을 찾는 데 씁니다. |
| `Document.text` | 위에 보인 제목·적용 조건·규정·예외·출처입니다. 임베딩과 재정렬에 쓰이며, 최종 근거로 선택되면 답변 모델에 전달됩니다. |
| `Document.metadata` | `category`(반품 정책), `title`(불량 상품 반품 배송비), `sourcePath`(반품 정책 > 불량 상품 반품 배송비)를 담습니다. 결과에서 출처를 표시할 때 `sourcePath`를 씁니다. |

![배송비 부담 주체만 있는 검색 문서와 적용 조건·예외·출처를 함께 담은 검색 문서 비교](../img/policy-evidence-document.jpg)

## 파일에서 벡터 저장소로 이어지는 과정

[정책 문서 변환 코드(Lesson01PolicyDocumentReader)](../../../../labs/10-10-policy-evidence/src/main/java/com/example/ailearning/l10evidence/lesson01_documents/Lesson01PolicyDocumentReader.java)의 전체 클래스입니다.<br>
생성자가 파일과 변환 객체를 받아 두면, 앱 시작 시 호출하는 `readDocuments()`가 그 파일을 읽어 검색 문서 목록을 반환합니다.

### 구현 1. JSON 파일을 읽어 검색 문서 목록으로 만들기

```java
package com.example.ailearning.l10evidence.lesson01_documents;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** 파일 읽기·정책 형식 검사·검색 문서 변환을 한 번의 호출로 제공한다. 색인이나 검색은 하지 않는다. */
@Component
public class Lesson01PolicyDocumentReader {
    private final Resource policyFile;
    private final ObjectMapper objectMapper;

    // ① 정책 파일과 JSON 변환 객체를 받는다.
    public Lesson01PolicyDocumentReader(@Value("classpath:policies.json") Resource policyFile, ObjectMapper objectMapper) {
        this.policyFile = policyFile;
        this.objectMapper = objectMapper;
    }

    public List<Document> readDocuments() throws IOException {
        // ② JSON 배열을 정책 객체들로 읽는다.
        PolicyArticle[] policies;
        try (var input = policyFile.getInputStream()) {
            policies = objectMapper.readValue(input, PolicyArticle[].class);
        }
        // ③ 목록에 빠진 항목이나 중복 ID가 있는지 검사한다.
        if (policies == null || policies.length == 0) {
            throw new IllegalArgumentException("정책 파일에 정책을 한 건 이상 준비하세요.");
        }
        if (Arrays.stream(policies).anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("정책 항목에 null을 넣을 수 없습니다.");
        }
        long distinctIdCount = Arrays.stream(policies)
                .map(PolicyArticle::id)
                .distinct()
                .count();
        if (distinctIdCount != policies.length) {
            throw new IllegalArgumentException("정책 ID는 중복될 수 없습니다.");
        }
        // ④ 정책 객체마다 검색 문서를 만들고 목록으로 반환한다.
        return Arrays.stream(policies)
                .map(PolicyArticle::toDocument)
                .toList();
    }
}
```

**① 파일과 JSON 변환 객체 받기**<br>
Spring이 `classpath:policies.json`을 읽을 수 있는 `Resource`와 Jackson의 `ObjectMapper`를 생성자에 전달합니다.<br>
생성자는 두 객체를 필드에 보관합니다.

**② JSON 배열 읽기**<br>
`readDocuments()`가 파일을 열고, `readValue(..., PolicyArticle[].class)`로 JSON 배열을 정책 객체들의 배열로 읽습니다.<br>
`id`, `category`, `title`, `conditions`, `rule`, `exceptions`는 같은 이름의 record 필드에 들어갑니다.<br>
`try (...)`는 읽기가 끝나거나 오류가 발생하면 파일 스트림을 닫습니다.

**③ 적재하기 전에 정책 확인하기**<br>
`PolicyArticle`의 생성자가 JSON을 읽는 중에 필수 항목의 누락과 공백을 검사합니다.<br>
배열을 받은 Reader는 빈 목록, `null` 항목, 중복 ID를 검사합니다.<br>
오류를 발견하면 이 단계에서 예외가 발생하므로, 검색 문서 목록을 반환하기 전에 잘못된 정책을 찾을 수 있습니다.

**④ 검색 문서 목록 만들기**<br>
`map(PolicyArticle::toDocument)`는 각 정책에 `policy -> policy.toDocument()`를 적용하는 것과 같습니다.<br>
변환한 검색 문서를 `toList()`로 모아 반환합니다.<br>
제공된 정책 파일에서는 검색 문서 14건을 만듭니다.

### 구현 2. 정책 객체 한 건을 검색 문서 한 건으로 변환하기

④에서 호출하는 [정책 항목 자료형(PolicyArticle)](../../../../labs/10-10-policy-evidence/src/main/java/com/example/ailearning/l10evidence/lesson01_documents/PolicyArticle.java)의 `toDocument()` 전체입니다.

```java
public Document toDocument() {
    // ⑤ 정책의 출처와 본문을 조립한다.
    String sourcePath = category + " > " + title;
    String policyText = """
            제목: %s
            적용 조건: %s
            규정: %s
            예외·제한: %s
            출처: %s
            """.formatted(title, conditions, rule, exceptions, sourcePath);
    // ⑥ ID, 본문, 메타데이터를 Document에 넣는다.
    return Document.builder()
            .id(id)
            .text(policyText)
            .metadata(Map.of("category", category, "title", title, "sourcePath", sourcePath))
            .build();
}
```

**⑤ 정책 본문과 출처 조립하기**<br>
`category + " > " + title`로 출처 경로를 만들고, `formatted(...)`로 제목·조건·규정·예외·출처를 본문의 `%s` 자리에 순서대로 넣습니다.<br>
이 문자열이 앞에서 본 불량 반품 정책의 본문입니다.

**⑥ 검색 문서 반환하기**<br>
`Document.builder()`는 정책 ID, ⑤의 본문, 분류·제목·출처 메타데이터를 한 건으로 묶습니다.<br>
질문과 비교할 벡터는 다음 단계의 `add(...)`에서 계산합니다.

### 구현 3. 앱 시작 시 임베딩하고 저장소 빈 준비하기

[정책 RAG 구성(PolicyEvidenceConfiguration)](../../../../labs/10-10-policy-evidence/src/main/java/com/example/ailearning/l10evidence/PolicyEvidenceConfiguration.java)의 다음 `@Bean` 메서드를 Spring이 실행합니다.<br>
설정 클래스의 다른 메서드와 import는 생략했습니다.

```java
@Bean
VectorStore policyVectorStore(EmbeddingModel embeddingModel, Lesson01PolicyDocumentReader policyDocumentReader)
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
| `policyVectorStore.add(...)` | **OpenAI 임베딩 API를 호출**해 검색 문서의 벡터를 만들고 검색 문서와 함께 저장 |
| `return policyVectorStore` | 적재가 끝난 저장소를 `VectorStore` 타입의 Spring 빈으로 등록 |

OpenAI starter는 `application.yml`의 `spring.ai.openai.*` 설정을 읽습니다.<br>
`embedding.options.model`은 검색 문서와 검색 질문을 벡터로 바꾸는 모델을 지정합니다.<br>
`chat.options.model`은 답변을 작성하는 모델을 지정합니다.

이후 `Lesson02PolicyEvidenceSearch`의 생성자에 **이 메서드가 반환한 저장소 빈**이 전달됩니다.<br>
따라서 호출자가 매 질문마다 파일 읽기·임베딩·적재를 반복하지 않습니다.<br>
테스트에서 Spring 컨텍스트를 시작할 때도 같은 준비 과정을 사용하므로 로컬 테스트는 그 전에 임베딩 HTTP 대역의 주소와 응답을 준비합니다.

> [!NOTE]
> `@Bean`은 이 샘플의 일반적인 빈 준비 시점에 메서드를 실행합니다.<br>
> `readDocuments()` 자체가 한 번만 실행되도록 잠그는 기능은 아닙니다.<br>
> 앱 메모리 저장소이므로 프로세스를 재시작하면 다시 읽고 임베딩합니다.<br>
> 실제 서비스의 정책 버전·판매자·적용 기간 관리는 운영 확장이며, 이 수업은 하나의 가상 쇼핑몰에서 현재 함께 적용하는 정책을 다룹니다.

## 테스트. 불량 반품 정책이 검색 문서에 담겼는지 확인하기

[단위 테스트(Lesson01PolicyDocumentReaderUnitTest)](../../../../labs/10-10-policy-evidence/src/test/java/com/example/ailearning/l10evidence/lesson01_documents/Lesson01PolicyDocumentReaderUnitTest.java)의 `여섯_카테고리의_정책은_조건과_규정과_출처를_함께_보존한다`를 실행합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-10-policy-evidence:test --tests '*Lesson01PolicyDocumentReaderUnitTest.여섯_카테고리의_정책은_조건과_규정과_출처를_함께_보존한다'
```

**콘솔에서 볼 값** `검색 문서 수:`부터 찾으세요.<br>
먼저 검색 문서 14건 중 한 건의 ID와 메타데이터가 나오고, 이어서 그 문서의 본문이 출력됩니다.

```text
검색 문서 수: 14
검색 문서 ID: return-defect-cost
메타데이터의 sourcePath: 반품 정책 > 불량 상품 반품 배송비
검색 문서로 변환한 정책:
```

이 아래의 본문 다섯 줄에서 ‘적용 조건’의 하자·오배송과 ‘규정’의 판매자 부담을 확인하세요.<br>
본문의 `출처:` 줄과 메타데이터의 `sourcePath`는 이 예제에서 같은 값입니다.

이 단위 테스트는 `readDocuments()`의 반환값을 확인합니다.<br>
저장소 적재와 검색은 10-10-2의 로컬 통합 테스트에서 실행합니다.

**테스트 코드에서 확인하는 값** 정책 14건이 각각 검색 문서로 바뀌었는지, ID가 고유한지, 변환된 본문에 조건·규정·예외가 남았는지 확인합니다.<br>
불량 상품 반품의 출처 경로는 메타데이터에서도 검사합니다.<br>
같은 클래스의 다른 테스트에서는 조건이 없거나 ID가 중복된 JSON을 읽으면 변환이 실패하는지 확인합니다.

> [!NOTE]
> 모든 정책과 수치는 **학습용 가상 규정**입니다.<br>
> 실제 쇼핑몰에 적용할 규정이나 법률 안내가 아닙니다.<br>
> 실서비스에서는 정책 담당자의 승인을 받은 원문을 사용하고, 정책이 달라졌을 때 문서와 색인·평가 질문을 함께 갱신합니다.

이 템플릿은 [Intercom의 독립적으로 이해되는 절·조건 보존 지침](https://www.intercom.com/help/en/articles/7860255-optimizing-content-for-fin), [Zendesk의 템플릿·기술 검토 지침](https://support.zendesk.com/hc/en-us/articles/4408831743258-Best-practices-Developing-content-for-your-knowledge-base)을 참고해 쇼핑 정책에 맞춰 구성했습니다.

다음: [10-10-2. 검색 후보에서 답변 근거 재정렬하기](02-retrieval-reranking.md)
