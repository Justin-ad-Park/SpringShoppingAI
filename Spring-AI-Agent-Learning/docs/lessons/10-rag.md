# 10. RAG: 검색한 문서를 근거로 답하기

**학습 목표** RAG에서 문서 적재와 질문에 대한 검색·답변 생성이 어떻게 이어지는지 이해하고, Spring AI가 맡는 일과 애플리케이션이 정하는 근거 사용 기준을 구분합니다.

반품 정책이 검색되면 그 원문이 모델 입력에 들어갑니다. 검색할 근거가 없을 때 표준 Advisor는 이 실습에서 모델을 한 번 호출하고, 직접 구성한 서비스는 보류 응답을 반환합니다.

상세 설명 · [7단원 본문](../book/07-grounded-answers.md)

선수 지식은 04단원의 구조화 응답, 08단원의 Advisor와 09단원의 검색입니다.

## 개념 먼저 이해하기

**RAG(Retrieval-Augmented Generation, 검색 증강 생성)**는 질문과 관련된 자료를 먼저 검색하고, 그 자료를 모델에게 함께 전달해 답변을 만드는 방식입니다.<br>
모델이 이미 학습한 지식에 더해 회사의 정책·상품 설명 같은 자료를 참고하게 할 때 사용합니다.

예를 들어 쇼핑몰의 미개봉 반품 기간을 묻는 질문이라면, 먼저 해당 쇼핑몰의 정책 문서를 검색합니다.<br>
그 원문을 질문과 함께 모델에 전달하고, 모델은 제공된 내용을 바탕으로 답변을 작성합니다.

| 용어 | 쉬운 설명 | 역할 |
|---|---|---|
| 검색(retrieval) | 질문에 관련된 자료를 찾는 단계 | 반품 규정 문서 찾기 |
| 청크(chunk) | 검색하기 좋게 나눈 문서의 한 부분 | 반품 조건에 관한 절 |
| 참고 문맥(context) | 답변을 위해 이번 요청에 함께 보낸 자료 | 검색된 정책 원문 |
| 생성(generation) | 모델이 질문과 자료를 읽고 답변을 작성하는 단계 | 규정을 쉬운 문장으로 설명 |
| 출처 | 답변에 사용한 자료를 확인할 수 있는 정보 | 정책 문서 이름과 해당 부분의 식별값 |

```mermaid
flowchart LR
    Q[사용자 질문] --> S[서비스: 관련 문서 검색]
    S --> C{참고할 문서가 있는가}
    C -->|있음| P[서비스: 질문과 검색 원문을 함께 전달]
    P --> M[모델이 근거를 바탕으로 답변 생성]
    M --> A[서비스: 출처를 확인해 답변 제공]
    C -->|없음| H[서비스: 근거 부족으로 답변 보류]
```

09단원의 의미 검색이 관련 자료를 찾는 기능이라면, RAG는 그 결과를 모델의 답변 생성까지 연결합니다.<br>
RAG의 검색에는 키워드 검색 등도 쓸 수 있으며, 이 교재에서는 09단원의 의미 검색을 활용합니다.<br>
Spring AI는 검색 결과를 요청에 포함하도록 직접 구성하거나, Advisor로 연결하는 방법을 제공합니다.

긴 정책 파일을 사용하더라도 원본 전체를 모델에 보낼 필요는 없습니다.<br>
[10-03-01](10-rag/03-01-standard-indexing-extension.md)에서는 여러 정책이 든 파일에 표준 Splitter를 적용합니다.<br>
[10-03-02](10-rag/03-02-custom-indexing.md)에서는 같은 파일을 제목별로 나눠 저장하고, [10-4](10-rag/04-custom-generation.md)에서는 질문과 관련된 항목만 검색해 채팅 모델에 전달합니다.<br>
모델은 전달받은 원문에서 질문에 필요한 답변을 작성합니다.

자료를 전달하는 것은 모델 자체를 새로 학습시키는 작업과 다릅니다.<br>
정책이 바뀌면 검색에 사용하는 문서와 저장소도 갱신해야 합니다.<br>
또한 **RAG를 적용하거나 출처를 표시했다는 이유만으로 모든 답변이 정확해지는 것은 아닙니다.** 잘못 검색했을 때와 근거가 없을 때의 처리, 실제 원문과 답변의 일치 여부를 확인하는 기준이 필요합니다.

개념 참고: [Spring AI의 RAG 설명](https://docs.spring.io/spring-ai/reference/api/retrieval-augmented-generation.html).

## Spring AI API를 코드와 연결하기

| API | 역할 | 이 단원의 위치 |
|---|---|---|
| `TextReader` | 텍스트 자원을 `Document`로 읽기 | 10-1의 표준 적재 |
| `TokenTextSplitter` | 긴 문서를 검색·전달할 조각으로 나누기 | 10-1의 분할 |
| `VectorStore` / `SearchRequest` | 문서를 적재하고 조건에 맞는 근거 검색 | 09단원 복습과 10-4의 직접 검색 |
| `ChatClient` | 질문과 근거를 모델에 전달해 답변 요청 | 10-4의 직접 연결 |
| `QuestionAnswerAdvisor` | 검색과 검색 원문의 프롬프트 포함을 연결 | 10-2의 표준 연결 |

Reader는 모델에 답변을 요청하지 않습니다.<br>
Splitter도 임베딩 모델이 아니며 문서를 조각으로 나눕니다.<br>
문서 적재에서 임베딩이 실행되고, 사용자 질문에서는 검색용 임베딩과 답변 생성 호출이 각각 생길 수 있습니다.

### 같은 질문을 두 구현에서 비교하기

“미개봉 상품의 반품 기간은?”이라는 질문을 보내면 먼저 정책 원문을 검색합니다.<br>
직접 구현은 근거가 비었을 때 생성 호출을 건너뛰고 보류하도록 구성했습니다.<br>
반면 10-2의 간단한 `QuestionAnswerAdvisor` 예제는 빈 검색이어도 생성 호출이 발생합니다.<br>
두 구현이 같은 업무 정책까지 제공한다고 가정하지 않습니다.

본문의 source ID 검사는 검색된 ID를 사용했는지 확인하는 검사입니다.<br>
그 원문이 최신인지, 답변의 모든 주장이 원문과 맞는지는 별도의 평가 항목입니다.<br>
바뀐 원문을 검색에 반영하는 방법은 [10-7의 정책 갱신 실습](10-rag/07-policy-reload.md)에서 확인합니다.

## 실습 안내

선수 지식: 04의 구조화 응답, 08의 Advisor, 09의 검색.<br>
먼저 **제공되는 Reader·Splitter·Advisor로 RAG를 실행**합니다.<br>
그다음 출처 ID와 답변 보류 규칙이 필요한 경우 문서 적재·문맥 조립·검증을 직접 구성합니다.

| 순서 | 소수업 | 실행 모듈 | 완료 기준 |
|---|---|---|---|
| 1 | [표준 Reader·Splitter로 적재](10-rag/01-standard-indexing.md) | `10-00-rag-advisor` | 문서 적재에서 원문 읽기·분할·임베딩·저장이 맡는 일을 설명합니다. |
| 2 | [QuestionAnswerAdvisor로 답하기](10-rag/02-standard-advisor.md) | `10-00-rag-advisor` | `QuestionAnswerAdvisor`가 언제 검색하고 어떤 메시지에 원문을 추가하는지 설명합니다. |
| 3-1 | [파일 출처를 붙이고 토큰 수로 나누기](10-rag/03-01-standard-indexing-extension.md) | `10-03-custom-rag` | 토큰 기준이 청크 크기에 미치는 영향과 검색 결과에 출처가 남는 이유를 설명합니다. |
| 3-2 | [정책 제목별로 나누고 항목 출처 붙이기](10-rag/03-02-custom-indexing.md) | `10-03-custom-rag` | 토큰 수 분할과 제목 기준 분할의 차이 및 Spring AI `Document`의 공통 역할을 설명합니다. |
| 4 | [검색한 정책을 모델에 보내 답변 만들기](10-rag/04-custom-generation.md) | `10-03-custom-rag` | 찾은 정책을 모델에 보내는 방법과, 검색 결과가 없을 때 채팅 모델 호출을 생략하는 흐름을 설명합니다. |
| 5 | [출처 확인과 답변 보류](10-rag/05-evidence.md) | `10-03-custom-rag` | 앱이 출처 ID를 확인하는 방법과 사람이 답변을 정책 원문과 비교하는 방법을 구분합니다. |
| 선택 6 | [후속 질문을 검색 질문으로 바꾸기](10-rag/06-follow-up-search.md) | [10-06-follow-up-rag](../../labs/10-06-follow-up-rag/README.md) | 이전 대화가 검색에 어떻게 반영되는지, 검색과 답변에 각각 무엇을 보내는지 설명합니다. |
| 선택 7 | [변경된 정책을 VectorStore에 업데이트하기](10-rag/07-policy-reload.md) | [10-07-policy-reload](../../labs/10-07-policy-reload/README.md) | 새 정책을 적재한 뒤 같은 질문의 검색 원문이 7일에서 14일로 바뀌는 이유를 설명합니다. |
| 선택 8 | [모듈형 RAG로 쇼핑 정책 근거 고르기](10-rag/08-modular-rag.md) | [10-08-modular-rag](../../labs/10-08-modular-rag/README.md) | 검색 질문 재작성·문서 선별·재정렬을 연결하고, 답변 모델에 전달할 정책을 고르는 과정을 설명합니다. |


[공통 학습 방법](../learning-guide.md) · [전체 교육 계획](../curriculum.md)

## 실행 코드와 테스트

기본 실행은 [표준 RAG README](../../labs/10-00-rag-advisor/README.md), 추가 검증 구현은 [직접 구성 RAG README](../../labs/10-03-custom-rag/README.md)를 사용합니다.<br>
각 소수업에는 읽을 클래스·테스트를 연결했습니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-00-rag-advisor:test --tests '*LocalModelTest' --tests '*UnitTest'
./gradlew :Spring-AI-Agent-Learning:labs:10-00-rag-advisor:bootRun
```

테스트는 외부 모델을 호출하지 않습니다.<br>
`bootRun`은 루트 `.env`의 채팅·임베딩 모델과 키를 사용해 실제 API를 호출합니다.<br>
기본 앱은 시작 시 자료를 임베딩합니다.

## 확인 질문

1. 정책 원문이 바뀌었을 때 모델을 다시 학습시키면 이 RAG 저장소도 자동으로 갱신되나요?
2. 검색된 출처 ID를 사용했다는 것만으로 답변 전체가 정확하다고 볼 수 있나요?
3. 검색 결과가 없을 때 답변을 보류하는 책임은 어디에 두어야 하나요?

<details>
<summary>해설</summary>

1. 아닙니다.<br>
   이 RAG는 모델 학습과 별도로 문서를 적재합니다.<br>
   변경된 원문을 반영하고 오래된 검색 자료를 갱신해야 합니다.
2. 아닙니다.<br>
   ID 검사는 참조한 자료의 범위만 확인합니다.<br>
   최신성·질문 적합성·주장과 원문의 일치는 별도 확인 대상입니다.
3. 서비스의 업무 정책으로 정하고 해당 RAG 구성에 구현·검증해야 합니다.<br>
   기본 Advisor가 직접 구현의 보류 정책까지 대신한다고 가정하지 않습니다.

</details>

## 참고 자료

- [Spring AI RAG](https://docs.spring.io/spring-ai/reference/api/retrieval-augmented-generation.html): 표준 API와 확장 흐름의 기준입니다.
- [Christian Tzolov / Spring Blog — Modular RAG](https://spring.io/blog/2026/10/02/spring-ai-modular-rag-typesafe-jev/): 검색된 문서가 주제와 비슷해도 답변 근거로 유용하지 않을 수 있다는 설명을 참고했습니다.<br>
  해당 글의 확장 모듈은 이번 실습에 추가하지 않습니다.
- [07~13단원 참고 자료 안내](../references.md#0713단원-보강에-사용한-교육-자료)

[이전: 09단원](09-00-embeddings-search.md) · [다음: 11단원](11-mcp-workflow-agent.md)
