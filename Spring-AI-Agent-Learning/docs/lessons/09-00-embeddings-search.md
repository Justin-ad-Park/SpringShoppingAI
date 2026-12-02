# 09. 임베딩과 검색: 텍스트를 숫자로 비교하기

**학습 목표** Spring AI에서 질문과 문서가 각각 언제 벡터로 바뀌며, 벡터 저장소가 유사도와 검색 조건을 어떻게 사용해 문서를 반환하는지 설명합니다.

“운송 요금”이 들어간 문장이 없어도 배송비 정책을 찾는 검색을 실행합니다. 질문과 문서를 숫자로 표현하는 임베딩부터, 저장과 검색 범위 설정까지 이어서 살펴봅니다.

상세 설명 · [6단원 본문](../book/06-policy-search.md)

선수 지식은 Java List·record와 외부 모델 API 설정입니다.

## 개념 먼저 이해하기

고객이 “운송 요금”을 검색합니다.<br>
정책에는 같은 내용이 “배송”이라는 표현으로 적혀 있습니다.<br>
이 실습에서 “운송 요금”이라는 글자를 포함한 문서를 찾으면 0건이지만, 의미가 비슷한 문서를 찾으면 배송 정책이 나옵니다. [09-3 검색 결과 비교](09-00-embeddings-search/03-search.md)

이를 위해 임베딩 모델은 문서와 질문을 각각 **숫자 배열**로 바꿉니다.<br>
이 변환을 **임베딩(Embedding)**, 변환한 숫자 배열을 **벡터(vector)**라고 합니다.<br>
벡터 저장소는 이 숫자 배열로 가까운 문서를 찾고, 애플리케이션에는 찾은 정책의 **원문**을 돌려줍니다.

| 용어 | 쉬운 설명 |
|---|---|
| 임베딩 | 내용을 비교할 수 있도록 모델이 텍스트를 숫자 배열로 바꾸는 과정 |
| 벡터 | 임베딩 결과인 숫자 배열 |
| 유사도 | 두 숫자 표현이 얼마나 비슷한지 비교한 값 |
| 벡터 저장소 | 문서의 벡터와 원문·출처 등을 연결해 보관하고 검색하는 곳 |
| 의미 검색 | 질문과 의미가 가까운 내용을 찾는 검색 방식 |

```mermaid
flowchart TD
    D[검색할 문서] --> ED[임베딩 모델로 숫자 표현 만들기]
    ED --> S[문서 원문과 벡터를 저장]
    Q[사용자 질문] --> EQ[같은 임베딩 모델로 숫자 표현 만들기]
    EQ --> C[질문과 문서의 벡터 유사도 비교]
    S --> C
    C --> R[관련 문서 원문과 출처 반환]
```

문서 준비 단계에서 벡터를 만들고, 검색할 때는 질문의 벡터를 만들어 비교합니다.<br>
Spring AI는 임베딩 모델 호출과 벡터 저장소 연결을 돕습니다.<br>
이 수업의 저장소는 애플리케이션 메모리에서 동작하므로 별도 데이터베이스를 설치하지 않습니다.

**유사도가 높다는 것은 내용이 질문과 가깝다는 뜻이며, 문서의 사실 여부나 최신성을 증명하는 점수는 아닙니다.**<br>
기획할 때는 검색할 문서의 범위와 문서 업데이트(문서 품질 유지) 방법, 반드시 적용할 카테고리 같은 조건도 함께 정해야 합니다.

개념 참고: [Spring AI의 임베딩 설명](https://docs.spring.io/spring-ai/reference/api/embeddings.html).

## Spring AI API를 코드와 연결하기

| API | 역할 | 실습에서의 사용 |
|---|---|---|
| `EmbeddingModel` | 텍스트를 벡터로 바꾸는 인터페이스 | `embed(text)`의 `float[]` 관찰 |
| `Document` | 문서 본문·ID·분류 같은 부가 정보를 담는 자료형 | 배송·반품 정책 원문과 분류 보관 |
| `VectorStore` | 여러 벡터 저장소를 같은 메서드로 사용하도록 정의한 인터페이스 | 문서 저장·삭제·유사도 검색 |
| `SimpleVectorStore` | 메모리에서 벡터를 비교하는 구현체 | 별도 DB 없이 검색 원리 실습 |
| `SearchRequest` | 검색할 질문과 조건을 묶는 요청 | 질문·최대 결과 수 등 지정 |

문서를 저장하고 검색하는 기본 흐름은 [09-2](09-00-embeddings-search/02-store.md)에서 코드와 함께 배웁니다.<br>
검색할 문서의 범위를 제한하는 조건은 기본 검색을 배운 뒤 [09-3](09-00-embeddings-search/03-search.md)에서 추가합니다.

### 저장한 정책이 바뀌면 어떻게 할까?

검색 결과는 저장소에 준비한 문서를 기준으로 나옵니다.<br>
정책이 바뀌면 검색에 사용할 문서도 갱신해야 새 내용을 찾을 수 있습니다.<br>
문서나 임베딩 모델을 바꿀 때 무엇을 다시 준비해야 하는지는 [09-2](09-00-embeddings-search/02-store.md)에서 설명하고, 검색 결과 비교는 [09-3](09-00-embeddings-search/03-search.md)에서 실습합니다.

## 실습 안내

처음에는 아래 순서로 하나씩 학습합니다.<br>
전체 코드를 한 번에 이해하거나 보조 코드를 직접 작성할 필요는 없습니다.

| 순서 | 소수업 | 완료 기준 |
|---|---|---|
| 1 | [텍스트를 숫자 배열로 표현하기](09-00-embeddings-search/01-vectors.md) | 텍스트를 벡터로 표현하고 그 값으로 유사도를 비교하는 이유를 설명합니다. |
| 2 | [문서를 넣고 유사한 문서를 찾기](09-00-embeddings-search/02-store.md) | 적재할 문서와 검색에 사용할 질문이 각각 언제 벡터로 바뀌는지 구분합니다. |
| 3 | [검색 결과와 필터 실험](09-00-embeddings-search/03-search.md) | 검색 대상·개수·유사도 조건이 결과에 미치는 영향을 설명합니다. |

각 소수업은 같은 모듈에서 단계별 Service를 사용합니다.<br>
09-1은 embedding-only, 09-2는 basic-search 프로필, 09-3은 기본 실행을 선택합니다.<br>
클래스·테스트 대응은 [실습 README](../../labs/09-00-embeddings-search/README.md)에 있습니다.<br>
표의 순서대로 개념과 실행 코드를 연결하세요.<br>
[공통 학습 방법](../learning-guide.md) · [전체 교육 계획](../curriculum.md)

## 실행 코드와 테스트

[labs/09-00-embeddings-search의 실행 안내](../../labs/09-00-embeddings-search/README.md)를 확인합니다.<br>
이 단원의 기본 구현은 다음 명령으로 테스트·빌드·실행합니다.<br>
명령은 저장소 루트 기준입니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:09-00-embeddings-search:test --tests com.example.ailearning.l09search.lesson03_search.Lesson03SearchLocalModelTest
./gradlew :Spring-AI-Agent-Learning:labs:09-00-embeddings-search:bootJar
./gradlew :Spring-AI-Agent-Learning:labs:09-00-embeddings-search:bootRun
```

로컬 테스트는 고정 벡터로 연결과 검색 조건을 검증합니다.<br>
실제 의미 검색 품질은 실제 모델과 질문 세트로 따로 평가합니다.<br>
`bootRun`은 시작 시 문서 적재부터 외부 임베딩 API를 사용할 수 있습니다.

## 확인 질문

1. 문서를 적재할 때와 검색할 때 각각 무엇을 임베딩하나요?
2. `topK(3)`으로 검색했는데 결과가 1개라면 반드시 오류인가요?
3. 다른 임베딩 모델의 벡터가 같은 길이면 기존 벡터와 섞어 검색해도 되나요?

<details>
<summary>해설</summary>

1. 적재할 때 문서 본문을, 검색할 때 사용자 질문을 임베딩합니다.<br>
   같은 모델의 공간에서 비교하기 위해 두 과정이 필요합니다.
2. 아닙니다.<br>
   3은 상한입니다.<br>
   문서 수나 유사도 하한·필터 때문에 적게 반환될 수 있습니다.
3. 안 됩니다.<br>
   차원이 같아도 숫자가 표현하는 공간이 다를 수 있습니다.<br>
   모델 교체 시 문서 벡터도 다시 생성해야 합니다.

</details>

## 참고 자료

- [Spring AI Vector Databases](https://docs.spring.io/spring-ai/reference/api/vectordbs.html): `VectorStore`와 검색 요청의 기준입니다.
- [Oded Shopen / Spring Blog — AI Meets Spring Petclinic, Part II](https://spring.io/blog/2024/09/27/ai-meets-spring-petclinic-implementing-an-ai-assistant-with-spring-ai-part/): 서로 다른 표현을 의미 검색으로 연결하는 업무 예시를 참고했습니다.<br>
  2024년 코드를 현재 API의 기준으로 사용하지 않습니다.
- [07~13단원 참고 자료 안내](../references.md#0713단원-보강에-사용한-교육-자료)

[이전: 08단원](08-advisors.md) · [다음: 10단원](10-rag.md)

## 같은 검색을 로컬 모델로 실행하기

이 단원의 OpenAI 임베딩을 대신해 내 PC에서 직접 계산하는 방법은 [09단원 선택 보충: DJL 로컬 임베딩](09-01-djl-embeddings.md)에서 학습합니다.<br>
별도 실습 모듈에서 같은 정책 문서와 검색 검증 방식을 사용합니다.

## 검색한 문서로 고객에게 답하려면?

벡터 검색은 저장한 문서 조각을 찾는 기능입니다.<br>
고객 질문에 필요한 답변 문장까지 자동으로 만들어 주지는 않습니다.<br>
[10단원 RAG](10-rag.md)에서는 검색한 원문과 질문을 채팅 LLM에 함께 전달해 답변을 만듭니다.<br>
특히 [10-4](10-rag/04-custom-generation.md)는 여러 정책이 있는 파일에서 관련 항목만 검색하고, 고객 문의에 필요한 답변으로 연결합니다.
