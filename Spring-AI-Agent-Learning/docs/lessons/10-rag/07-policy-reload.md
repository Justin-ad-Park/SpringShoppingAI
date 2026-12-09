# 10-7. 변경된 정책을 VectorStore에 업데이트하기

**학습 목표** 정책 파일을 바꿨을 때 검색에 쓰이는 원문과 임베딩을 왜 함께 갱신해야 하는지 설명합니다.<br>
Spring AI의 `VectorStore.add()`로 새 정책을 적재하고, 같은 질문으로 갱신 전후의 결과를 확인합니다.

[실습 모듈 README](../../../labs/10-07-policy-reload/README.md) · [품질과 운영 판단](../../curriculum.md#품질과-운영-판단)

## 파일을 수정했는데 왜 예전 정책이 검색될까?

> 미개봉 상품 반품 기간은?

미개봉 반품 기간이 **수령 후 7일에서 14일로** 바뀌었다고 합시다.<br>
벡터 저장소에는 이미 읽어 둔 정책 본문과 그때 만든 벡터가 있습니다.<br>
파일만 바꾸면 현재 저장소에는 지난 본문과 벡터가 남아 있습니다.<br>
앱이 새 파일을 읽어 문서와 벡터를 다시 준비하면 다음 검색에서 바뀐 정책을 찾을 수 있습니다.

| 준비한 파일 | 언제 읽나요? | 검색 결과 |
|---|---|---|
| [`policies/before/return-sealed.md`](../../../labs/10-07-policy-reload/src/main/resources/policies/before/return-sealed.md) | 앱이 시작될 때 생성자가 `loadPolicies()` 호출 | 수령 후 **7일 이내** |
| [`policies/after/return-sealed.md`](../../../labs/10-07-policy-reload/src/main/resources/policies/after/return-sealed.md) | `loadPolicies("policies/after/")`를 호출할 때 | 수령 후 **14일 이내** |

두 파일 모두 문서 ID는 `return-sealed`입니다.<br>
응답의 `source`로 어느 폴더의 원문을 찾았는지 알 수 있습니다.<br>
이번 실습은 검색한 **원문**을 반환합니다.<br>
기간이 바뀌었는지는 채팅 모델 없이도 바로 확인할 수 있습니다.

## 새 원문과 벡터를 준비한 뒤 검색 저장소 바꾸기

[정책 재적재 서비스(Lesson07PolicyReloadService)](../../../labs/10-07-policy-reload/src/main/java/com/example/ailearning/l10reload/lesson07_reload/Lesson07PolicyReloadService.java)의 생성자는 인자 없이 `loadPolicies()`를 호출합니다.<br>
이 메서드는 기본 경로 `BEFORE_PATH`를 넘깁니다.<br>
`loadPolicies(policyFolder)`는 받은 경로의 Markdown 파일을 각각 하나의 `Document`로 읽고, `add(...)`로 새 저장소에 적재합니다.<br>
Spring AI의 `SimpleVectorStore`는 각 문서의 임베딩을 만들어 본문과 함께 저장합니다.

```java
public int loadPolicies() throws IOException {
    return loadPolicies(BEFORE_PATH);
}

public synchronized int loadPolicies(String policyFolder) throws IOException {
    List<Document> policyDocuments = readPolicyDocuments(policyFolder);
    VectorStore newPolicyStore = SimpleVectorStore.builder(embeddingModel)
            .build();
    // 새 원문과 벡터를 모두 준비한 뒤 검색에 사용할 저장소를 바꾼다.
    newPolicyStore.add(policyDocuments);
    activePolicyStore = newPolicyStore;
    return policyDocuments.size();
}
```

`searchPolicies()`는 현재 `activePolicyStore`에서 검색합니다.<br>
적재를 마친 뒤에만 이 필드를 바꾸므로 새 파일을 읽거나 임베딩하는 도중에는 기존 정책으로 검색할 수 있습니다.<br>
적재가 실패해도 기존 저장소는 유지됩니다.<br>
`volatile`은 갱신된 저장소를 다른 요청 처리 스레드에서 읽을 수 있게 하고, `synchronized`는 여러 갱신 요청을 한 번에 하나씩 처리합니다.

> [!TIP]
> **[💡 참고] 운영 환경에서 정책을 전환할 때**
>
> 이 실습은 앱 메모리의 저장소를 교체합니다.<br>
> 외부 벡터 저장소를 쓰면 새 버전의 문서·벡터를 적재하고, 같은 질문으로 먼저 확인한 뒤 검색 대상을 새 버전으로 전환할 수 있습니다.<br>
> 버전마다 적용일을 기록하고, 전환 뒤 이전 버전은 검색 대상에서 제외합니다.<br>
> 새 자료를 추가만 하면 예전 규정도 함께 검색될 수 있습니다. [Spring AI의 문서 읽기·변환·저장](https://docs.spring.io/spring-ai/reference/api/etl-pipeline.html)

## 테스트. 같은 질문으로 7일과 14일 확인하기

[로컬 모델 테스트(Lesson07PolicyReloadLocalModelTest)](../../../labs/10-07-policy-reload/src/test/java/com/example/ailearning/l10reload/lesson07_reload/Lesson07PolicyReloadLocalModelTest.java)는 임베딩만 로컬 대역으로 바꿉니다.<br>
정책 파일을 읽고 적재하고 검색하는 코드는 실제로 실행합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-07-policy-reload:test --tests '*Lesson07PolicyReloadLocalModelTest'
```

| 테스트 | 콘솔에서 확인 |
|---|---|
| `같은_반품_질문이_정책_갱신_전에는_7일_갱신_후에는_14일을_찾는다` | `갱신 전 검색 결과`는 7일과 `policies/before/`, `갱신 후 검색 결과`는 14일과 `policies/after/`를 보여 줍니다. |
| `새_정책_파일을_찾지_못하면_기존_정책을_계속_검색한다` | 잘못된 폴더로 갱신을 시도해도 `갱신 실패 후 검색 결과`에서 7일을 확인합니다. |

## 직접 실행. 앱을 다시 시작하지 않고 정책 바꾸기

[실습 README](../../../labs/10-07-policy-reload/README.md)에 따라 앱을 시작하고, 같은 질문을 두 번 검색합니다.<br>
실제 실행에서는 문서와 질문의 임베딩에 OpenAI API를 사용합니다.

```bash
curl -sS --get http://127.0.0.1:8127/api/policies/search \
  --data-urlencode 'question=미개봉 상품 반품 기간은?'
curl -sS -X POST http://127.0.0.1:8127/api/policies/reload/after
curl -sS --get http://127.0.0.1:8127/api/policies/search \
  --data-urlencode 'question=미개봉 상품 반품 기간은?'
```

두 검색의 `text`와 `source`를 비교합니다.<br>
이전 정책으로 돌아가려면 `POST /api/policies/reload/before`를 호출합니다.

[이전: 후속 질문 검색](06-follow-up-search.md) · [다음: 모듈형 RAG](08-modular-rag.md) · [10단원 목차](../10-rag.md)
