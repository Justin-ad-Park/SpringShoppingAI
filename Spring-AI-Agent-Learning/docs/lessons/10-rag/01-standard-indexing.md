# 10-1. 제공되는 Reader·Splitter로 검색 자료 준비하기

**학습 목표** RAG에서 질문을 받기 전에 문서를 적재하는 이유와, Spring AI의 `TextReader`·`TokenTextSplitter`·벡터 저장소가 적재 과정에서 맡는 일을 설명합니다.

상위 단원 · [10. RAG: 검색한 문서를 근거로 답하기](../10-rag.md)

09단원의 검색을 이어서, 파일에서 읽은 정책을 대화 모델 호출 없이 검색할 수 있는지 로컬 테스트로 확인합니다.

## 왜 문서를 먼저 준비할까?

정책 문의에 답하려면 모델에 전달할 정책 원문을 먼저 찾을 수 있어야 합니다.<br>
09단원에서는 Java가 짧은 Document를 직접 만들었고, 여기서는 리소스 파일을 읽어 검색 자료로 준비합니다.<br>
긴 파일 전체를 한 문서로 비교하면 필요한 부분이 묻힐 수 있어 검색할 조각으로 나눕니다.

## 읽기·분할·적재 역할 연결하기

| 기능 | 제공되는 클래스 | 결과 |
|---|---|---|
| 파일 읽기 | `TextReader` | 본문을 담은 `Document` 목록 |
| 분할 | `TokenTextSplitter` | 토큰 수를 기준으로 나눈 검색용 `Document` 목록 |
| 임베딩·저장 | `SimpleVectorStore` | 질문으로 검색할 수 있는 자료 |

> [!TIP]
> **[💡 참고] Spring AI의 `Document`에는 무엇이 들어갈까요?**
>
> 학교 도서관에서 “책을 며칠 동안 빌릴 수 있어요?”라는 질문에 답하기 위해 도서관 안내문을 검색한다고 생각해 봅시다.<br>
> Spring AI의 `Document` 하나에는 안내문 전체나 검색하기 좋게 나눈 한 부분을 담을 수 있습니다.
>
> | 항목 | 쉽게 풀어 보면 |
> |---|---|
> | `id` | 자료를 서로 구별하는 고유 번호나 이름입니다. 예를 들어 대출 안내에는 `library-loan`, 반납 안내에는 `library-return`을 붙일 수 있습니다. |
> | `text` | “책은 7일 동안 빌릴 수 있습니다.” 같은 실제 글입니다. 사진이나 소리 자료라면 이 칸은 `null`입니다. |
> | `media` | 도서관 안내 지도 사진이나 음성 안내처럼 글 이외의 자료입니다. 글로 된 안내문이라면 이 칸은 `null`입니다. |
> | `metadata` | 자료에 붙이는 설명입니다. 예를 들어 `source`에는 “학교 도서관 이용 안내”, `page`에는 “2쪽”을 적어 어디서 나온 자료인지 알려 줄 수 있습니다. |
> | `score` | 검색 질문과 자료가 얼마나 관련 있는지 나타내는 숫자입니다. 아직 점수를 매기지 않았다면 `null`입니다. |
>
> `null`은 그 칸에 값이 없다는 뜻입니다.<br>
> `Document` 하나는 `text`와 `media` 중 한 가지에 내용을 담습니다.<br>
> 이 실습은 반품 정책을 `text`에 담습니다.
>
> [10-0.<br>
> Spring AI의 Document 이해하기](00-document.md)에서 필드별 예시와 RAG 흐름을 그림으로 확인할 수 있습니다.

## TokenTextSplitter는 왜 쓰고, 어디에 연결할까?

반품 기한과 배송비가 한 파일에 있어도, 반품을 묻는 질문에는 반품에 관한 부분을 따로 찾고 싶습니다.<br>
검색 대상으로 쓰는 원문의 조각을 **청크(chunk)**라고 합니다.<br>
`TokenTextSplitter`는 파일을 읽은 뒤, 임베딩하기 전에 문서 본문을 검색할 크기의 청크로 나눕니다.

Spring AI 2.1.0에서 `builder().build()`의 목표 크기는 **청크당 800토큰**입니다.<br>
토큰은 토크나이저가 텍스트를 나눈 단위로, 한 토큰의 길이는 글자 수로 고정돼 있지 않습니다.<br>
원문이 목표 크기 이내면 보통 한 조각으로 남고, 더 길면 목표 크기 안의 적절한 문장부호를 찾아 경계를 앞당길 수 있습니다.<br>
청크에는 원문 텍스트가 담기며 토큰 수 계산과 분할은 Java에서 실행됩니다.

이 예제에서 `policyReader.get()`은 파일을 담은 `List<Document>`를 반환합니다.<br>
`policySplitter.apply(policyDocuments)`는 청크의 `List<Document>`를 만들고, `policyVectorStore.add(policyChunks)`가 청크를 임베딩해 저장합니다.<br>
청크 목표 크기를 바꿀 때는 빌더에서 `.withChunkSize(...)`를 사용합니다.<br>
청크가 작으면 답에 가까운 부분을 따로 검색할 수 있지만, 조건과 예외가 서로 다른 청크에 놓일 수도 있습니다. [Spring AI 문서 분할 안내](https://docs.spring.io/spring-ai/reference/api/etl-pipeline.html)

## 실행 코드

[정책 문서 적재 코드(Lesson01PolicyDocumentIndexer)](../../../labs/10-00-rag-advisor/src/main/java/com/example/ailearning/l10advisor/lesson01_indexing/Lesson01PolicyDocumentIndexer.java)의 전체 코드입니다.<br>
`@Bean`으로 준비한 저장소를 다음 수업의 Service가 생성자로 받습니다.

```java
package com.example.ailearning.l10advisor.lesson01_indexing;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.reader.TextReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.core.io.ClassPathResource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.util.List;

/** 표준 Reader·Splitter로 검색 자료를 준비한다. 채팅 모델은 호출하지 않는다. */
@Configuration(proxyBeanMethods = false)
public class Lesson01PolicyDocumentIndexer {
    @Bean
    public SimpleVectorStore policyVectorStore(EmbeddingModel embeddingModel) {
        var policyReader = new TextReader(new ClassPathResource("return-policy.txt"));
        var policySplitter = TokenTextSplitter.builder()
                .build();
        List<Document> policyDocuments = policyReader.get();
        List<Document> policyChunks = policySplitter.apply(policyDocuments);

        var policyVectorStore = SimpleVectorStore.builder(embeddingModel)
                .build();
        policyVectorStore.add(policyChunks);
        return policyVectorStore;
    }
}
```

## 원문 파일에서 벡터 저장소까지

`new ClassPathResource("return-policy.txt")`는 애플리케이션의 클래스패스에서 정책 파일을 찾습니다.<br>
원문은 [src/main/resources/return-policy.txt](../../../labs/10-00-rag-advisor/src/main/resources/return-policy.txt)에 있습니다.

`policyDocuments`와 `policyChunks`에 각각 어떤 데이터가 들어오는지 확인합니다.

| 순서 | 호출 | 입력 → 출력 또는 처리 |
|---|---|---|
| 1 | `policyReader.get()` | 파일을 읽어 본문과 메타데이터를 가진 `List<Document>` 반환 |
| 2 | `policySplitter.apply(...)` | 읽은 문서 목록을 받아 검색할 조각의 `List<Document>` 반환 |
| 3 | `policyVectorStore.add(...)` | 조각 목록의 본문을 임베딩해 벡터 저장소에 적재 |

같은 Document 타입이어도 1번은 읽은 원문이고 2번은 분할한 조각이라는 차이가 있습니다.<br>
짧은 파일이면 분할 결과가 한 개일 수도 있으며, 조각 수를 늘리는 것 자체가 목표는 아닙니다.

Spring은 이 `@Bean` 메서드가 반환한 저장소를 빈으로 등록합니다.<br>
다음 수업의 Service는 같은 저장소를 주입받아 질문마다 검색합니다.<br>
질문을 받을 때마다 원문을 다시 읽어 적재하는 구조가 아닙니다.<br>
이 실습은 시작 시 적재하고 프로세스 메모리에 보관하므로 재시작하면 다시 임베딩하며, 실제 API 사용량이 발생합니다.

## 채팅 없이 적재 검증하기

로컬 테스트는 적재한 문서를 “반품”으로 검색하고, 결과에 반품 기한인 “7일”이 들어 있는지 확인합니다.

[로컬 모델 테스트(Lesson01PolicyIndexingLocalModelTest)](../../../labs/10-00-rag-advisor/src/test/java/com/example/ailearning/l10advisor/lesson01_indexing/Lesson01PolicyIndexingLocalModelTest.java)는 `indexing-only` 프로필로 답변용 Service·Controller를 제외합니다.<br>
고정 임베딩 응답으로 문서 검색을 확인하고 채팅 호출이 없음을 검증합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-00-rag-advisor:test --tests '*Lesson01PolicyIndexingLocalModelTest' --tests '*Lesson01TokenTextSplitterUnitTest'
```

[단위 테스트(Lesson01TokenTextSplitterUnitTest)](../../../labs/10-00-rag-advisor/src/test/java/com/example/ailearning/l10advisor/lesson01_indexing/Lesson01TokenTextSplitterUnitTest.java)는 긴 문서의 분할만 검증합니다.<br>
외부 모델 API는 호출하지 않습니다.

실제 모델 연결은 [실제 OpenAI 테스트(Lesson01PolicyIndexingOpenAiLiveTest)](../../../labs/10-00-rag-advisor/src/test/java/com/example/ailearning/l10advisor/lesson01_indexing/Lesson01PolicyIndexingOpenAiLiveTest.java)를 별도로 실행해 확인합니다.<br>
루트 `.env`가 필요하며 API 사용량이 발생합니다.

## 실행 결과에서 확인할 것

로컬 적재 테스트에서는 적재한 정책 원문이 검색되는지, 임베딩 요청 기록이 있는지와 채팅 요청이 없는지를 확인합니다.<br>
분할 단위 테스트에서는 긴 입력이 여러 Document로 나뉘는지 확인합니다.<br>
하나의 짧은 정책이 검색됐다는 결과만으로 긴 문서의 분할까지 검증했다고 해석하지 않습니다.

## 확인 질문

문서 내용이 바뀌면 질문만 다시 보내면 될까요?

<details><summary>해설</summary>
읽기·분할·임베딩 적재를 다시 해야 검색 자료에 반영됩니다.<br>
이 단계는 채팅 모델을 호출하지 않습니다.
</details>

[목차](../10-rag.md) · [다음: Advisor로 답하기](02-standard-advisor.md)

같은 Reader와 Splitter를 여러 항목이 들어 있는 Markdown 정책에 적용해 보려면 [10-03-01.<br>
파일 출처를 붙이고 토큰 수로 나누기](03-01-standard-indexing-extension.md)를 읽으세요.
