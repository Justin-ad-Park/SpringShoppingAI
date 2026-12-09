# 10-03-01. 파일 출처를 붙이고 토큰 수로 나누기

**학습 목표** `TokenTextSplitter`의 토큰 기준이 검색용 청크의 크기에 미치는 영향과, 원본 경로를 메타데이터로 남기면 검색 결과에서 출처를 어떻게 찾을 수 있는지 설명합니다.

상위 단원 · [10. RAG: 검색한 문서를 근거로 답하기](../10-rag.md)

## 10-1의 읽기와 분할을 다시 사용하기

[10-1](01-standard-indexing.md)에서는 `TextReader`가 `return-policy.txt`를 읽고, `TokenTextSplitter`가 나눈 조각을 벡터 저장소에 넣었습니다.<br>
이번에는 입력을 [return-policies.md](../../../labs/10-03-custom-rag/src/main/resources/policies/return-policies.md)로 바꿉니다.<br>
`TextReader`로 Markdown의 글자와 줄바꿈을 그대로 읽고, 각 청크에서 원본 파일을 확인할 수 있도록 경로를 추가합니다.

[표준 정책 청크 로더(Lesson0301StandardPolicyChunkLoader)](../../../labs/10-03-custom-rag/src/main/java/com/example/ailearning/l10rag/lesson0301_standardchunking/Lesson0301StandardPolicyChunkLoader.java)의 전체 메서드입니다.

```java
public List<Document> loadPolicyChunks(String policyPath, int chunkSize) {
    var policyReader = new TextReader(new ClassPathResource(policyPath));
    policyReader.getCustomMetadata().put("sourcePath", policyPath);
    List<Document> policyDocuments = policyReader.get();

    var policySplitter = TokenTextSplitter.builder()
            .withChunkSize(chunkSize)
            .withMinChunkSizeChars(40)
            .build();
    return policySplitter.apply(policyDocuments);
}
```

- `getCustomMetadata().put("sourcePath", policyPath)`는 읽은 문서에 클래스패스 기준 경로를 추가합니다.
- `TextReader`가 기본으로 넣는 `source`에는 파일 이름이 담깁니다.<br>
  Splitter는 원문의 메타데이터를 청크에 복사합니다.
- `withChunkSize(chunkSize)`는 한 청크의 목표 토큰 수를 지정합니다.
- `withMinChunkSizeChars(40)`은 앞쪽에서 잘라 너무 짧아지는 것을 피하면서 문장부호로 경계를 조정할 기준입니다.<br>
  이 비교에서는 두 호출 모두 40으로 맞춥니다.

> [!TIP]
> **[💡 참고] 문장 중간에서도 청크가 나뉠 수 있습니다**
>
> `40`은 글자 수로, 문장부호나 줄바꿈에서 잘랐을 때 앞 조각이 너무 짧아지는지 판단하는 기준입니다.<br>
> `120`은 청크를 만들 때 먼저 가져오는 토큰 수입니다.<br>
> 예를 들어 긴 반품 안내 문장의 처음 120토큰 안에 마침표·물음표·느낌표나 줄바꿈이 없다면, 120토큰을 가져온 위치에서 잘라 한 문장이 두 청크에 걸칠 수 있습니다. [Spring AI 2.1.0의 토큰 단위 분할 소스(TokenTextSplitter)](https://github.com/spring-projects/spring-ai/blob/v2.1.0/spring-ai-commons/src/main/java/org/springframework/ai/transformer/splitter/TokenTextSplitter.java#L203-L279)
>
> **`TokenTextSplitter`의 문장부호 설정 발췌**
>
> ```java
> private static final List<Character> DEFAULT_PUNCTUATION_MARKS = List.of('.', '?', '!', '\n');
> ```

## 테스트. 같은 정책 파일을 두 청크 크기로 나눠 비교하기

반품 정책 파일에는 미개봉 반품, 개봉 반품, 환불 정책이 들어 있습니다.<br>
같은 파일을 800토큰과 120토큰 기준으로 나누면 청크 수와 내용은 어떻게 달라질까요? 각 청크에서 원본 파일도 찾을 수 있을까요?

저장소 루트에서 아래 명령을 실행합니다.<br>
읽기와 분할만 수행하므로 API 키가 필요 없습니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-03-custom-rag:test --tests '*Lesson0301StandardPolicyChunkLoaderUnitTest'
```

[단위 테스트(Lesson0301StandardPolicyChunkLoaderUnitTest)](../../../labs/10-03-custom-rag/src/test/java/com/example/ailearning/l10rag/lesson0301_standardchunking/Lesson0301StandardPolicyChunkLoaderUnitTest.java)가 같은 파일을 800토큰과 120토큰으로 각각 나눕니다.<br>
교재의 파일이나 설정을 수정할 필요 없이 한 번 실행해 두 출력을 비교합니다.

| 목표 크기 | 콘솔에 출력되는 값 | 테스트 코드의 검증 |
|---|---|---|
| 800토큰 | 청크 1개와 그 청크의 본문·파일 경로 `policies/return-policies.md` | 청크가 하나이고, 본문에 미개봉 반품·개봉 반품·환불 제목이 모두 있으며, 파일 경로가 원본과 일치하는지 확인합니다. |
| 120토큰 | 청크 5개와 각 청크의 본문·파일 경로 `policies/return-policies.md` | 각 청크의 본문이 비어 있지 않고 대체 문자 `�`가 없는지 확인합니다. 각 파일 경로가 원본과 일치하는지도 확인합니다. |

테스트는 같은 파일을 두 설정으로 나눈 뒤, 120토큰 설정의 청크 수가 800토큰 설정의 청크 수보다 많은지 확인합니다.

> [!TIP]
> **[💡 참고] 청크 경계에서 문자가 깨지는 이유**
>
> UTF-8에서는 한글 ‘반’과 이모지 ‘🛒’처럼 한 문자가 여러 바이트로 표현될 수 있습니다.<br>
> 그 바이트들이 청크 경계 양쪽으로 갈리면, 각 청크를 글자로 되돌릴 때 원래 글자 대신 대체 문자 `�`(U+FFFD)가 나타날 수 있습니다.<br>
> 이 테스트는 120토큰으로 나눈 청크를 현재 방식대로 UTF-8로 변환했을 때 대체 문자 `�`가 생겼는지 확인합니다.

> [!NOTE]
> **[🧪 실습 확인] 청크 개수와 함께 분할 경계 읽기**
>
> 120토큰으로 나눈 콘솔에서 두 번째 청크 끝의 `## return-opened`, 세 번째 청크의 본문, 네 번째 청크의 접수 안내를 찾습니다.<br>
> 같은 정책의 제목·본문·안내가 서로 다른 검색 조각에 들어간 것을 확인할 수 있습니다.

## 다음 단계에서 제목 경계를 쓰는 이유

파일 경로만으로도 어떤 문서를 검색했는지 알 수 있습니다.<br>
쇼핑 상담에서 **어느 정책 항목을 근거로 답했는지** 표시하려면 `return-opened` 같은 항목 ID가 필요합니다.<br>
[10-03-02](03-02-custom-indexing.md)에서는 같은 파일을 `##` 제목별로 나누고, 각 제목을 ID로 지정해 조건과 예외를 같은 청크에 넣습니다.<br>
이후 임베딩하고 저장하는 순서는 10-1에서 배운 흐름과 같습니다.

[이전: Advisor로 답하기](02-standard-advisor.md) · [다음: 제목을 기준으로 나누기](03-02-custom-indexing.md) · [단원 목차](../10-rag.md)
