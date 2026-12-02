# 09-1. 텍스트를 숫자 배열로 표현하기

**학습 목표** Spring AI의 `EmbeddingModel`에 텍스트를 전달하면 어떤 값이 돌아오는지, 그 값으로 문장 사이의 유사도를 비교하는 이유를 설명합니다.

상위 단원 · [09. 임베딩과 검색: 텍스트를 숫자로 비교하기](../09-00-embeddings-search.md)

**실행 코드·설정·테스트:** [labs/09-00-embeddings-search](../../../labs/09-00-embeddings-search/README.md).<br>
저장소 루트에서 해당 README의 명령으로 실행합니다.

**코드 읽기 안내:** 벡터 각 숫자에 사람이 단어 뜻을 이름 붙이지 않습니다.<br>
입력 텍스트가 검색 가능한 숫자로 변환된다는 관계만 먼저 이해합니다.

## 왜 문자열 검색만으로는 부족할까?

문서에 “배송비”가 있는데 사용자가 “운송 요금”이라고 묻는 경우를 생각해 보세요.<br>
`text.contains(query)`는 입력 문자열 자체가 문서에 있어야 성공합니다.<br>
임베딩 모델은 텍스트를 숫자 배열인 **벡터**로 바꿉니다.<br>
비슷한 의미가 가까운 방향에 놓이도록 학습한 모델을 사용하면 다른 표현도 검색할 수 있습니다.<br>
실제 의미 검색 품질은 모델·문서·질문에 따라 달라지며 항상 성공하는 것은 아닙니다.

## 새 용어

| 용어 | 뜻 |
|---|---|
| 임베딩(embedding) | 텍스트를 숫자 배열로 표현하는 변환 |
| 벡터(vector) | 텍스트를 표현하는 숫자 배열 |
| 차원(dimensions) | 배열의 숫자 개수. “의미 항목의 개수”라고 고정 해석하지 않음 |

방향을 눈으로 비교하기 위해 ‘운송 요금’ 질문에 `[1, 0]`, ‘배송비’ 정책에 `[0.9, 0.1]`, ‘반품 기간’ 정책에 `[0, 1]`을 붙여 봅시다.<br>
같은 점에서 그리면 ‘운송 요금’과 ‘배송비’는 모두 오른쪽을 향하고, ‘반품 기간’은 위쪽을 향합니다.

![같은 점에서 시작한 화살표 세 개. 운송 요금과 배송비 화살표는 오른쪽을 향해 방향이 가깝고, 반품 기간 화살표는 위쪽을 향합니다.](../img/embedding-vector-directions.jpg)

그림과 숫자는 벡터 방향을 설명하기 위한 예시입니다. 실제 임베딩 모델은 문장마다 수백 개 이상의 숫자를 반환할 수 있습니다.<br>
두 문장의 유사도는 벡터 전체를 비교해 계산합니다.

## 텍스트 하나를 변환하기

[Lesson01EmbeddingService](../../../labs/09-00-embeddings-search/src/main/java/com/example/ailearning/l09search/lesson01_vectors/Lesson01EmbeddingService.java)의 전체 코드입니다.<br>
`EmbeddingModel`은 Starter가 준비한 객체를 주입받습니다.

```java
package com.example.ailearning.l09search.lesson01_vectors;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Service;

/** 09-1: 텍스트 하나의 임베딩만 요청한다. 문서를 적재하지 않는다. */
@Service
public class Lesson01EmbeddingService {
    public record EmbeddingVector(int dimensions, float[] values) {}
    private final EmbeddingModel embeddingModel;

    public Lesson01EmbeddingService(EmbeddingModel embeddingModel) {
        this.embeddingModel = embeddingModel;
    }

    public EmbeddingVector embed(String text) {
        float[] vectorValues = embeddingModel.embed(text);
        return new EmbeddingVector(vectorValues.length, vectorValues);
    }
}
```

## 실행과 확인

같은 모듈에서 `embedding-only` 프로필을 선택하면 검색 Service·Controller를 제외합니다.<br>
따라서 문서를 적재하지 않고 입력 텍스트 하나만 임베딩합니다.

### 로컬 테스트로 호출 흐름 확인

```bash
./gradlew :Spring-AI-Agent-Learning:labs:09-00-embeddings-search:test --tests '*Lesson01EmbeddingOnlyLocalModelTest'
```

[로컬 테스트](../../../labs/09-00-embeddings-search/src/test/java/com/example/ailearning/l09search/lesson01_vectors/Lesson01EmbeddingOnlyLocalModelTest.java)는 시작 시 임베딩 요청이 없고 입력을 보내면 한 번 요청하는지 확인합니다.<br>
로컬 대역 서버는 숫자 3개짜리 고정 벡터를 반환하므로 응답의 `dimensions`는 `3`입니다.

### OpenAI 모델로 벡터 받기

`text-embedding-3-small`은 텍스트를 비교할 수 있도록 숫자 배열로 바꾸는 OpenAI의 다국어 임베딩 모델입니다.<br>
“배송비”와 “운송 요금”처럼 표현이 다른 텍스트도 각각 벡터로 바꿔 유사도를 비교할 수 있습니다. [OpenAI 모델 설명](https://developers.openai.com/api/docs/models/text-embedding-3-small)

이 모델에는 한국어도 입력할 수 있습니다.<br>
OpenAI는 MIRACL에서 이 모델의 다국어 검색 평균 점수를 공개했습니다. [OpenAI 모델 발표](https://openai.com/index/new-embedding-models-and-api-updates/#a-new-small-text-embedding-model)<br>
MIRACL의 데이터셋 상세 표에서는 한국어 질문과 문서가 포함된 것을 확인할 수 있습니다. [MIRACL 데이터셋 상세](https://project-miracl.github.io/#dataset-details)

저장소 루트의 `.env`에 본인의 API 키와 아래 모델 이름을 설정합니다.

```properties
OPENAI_API_KEY=<본인의 OpenAI API 키>
OPENAI_EMBEDDING_MODEL=text-embedding-3-small
```

저장소 루트에서 앱을 실행한 뒤 다른 터미널에서 “배송비”를 보냅니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:09-00-embeddings-search:bootRun --args='--spring.profiles.active=embedding-only'
curl http://127.0.0.1:8099/api/embedding -H 'Content-Type: text/plain; charset=UTF-8' --data-raw '배송비'
```

이 모델은 기본 설정에서 텍스트 하나를 숫자 1,536개로 표현합니다.<br>
응답의 `"dimensions": 1536`은 `values` 배열에 숫자가 1,536개 들어 있다는 뜻입니다.<br>
앱은 모델에서 받은 배열의 길이를 읽어 이 값을 응답에 넣습니다. [OpenAI 임베딩 가이드](https://developers.openai.com/api/docs/guides/embeddings)

서버를 종료하려면 앱을 실행한 터미널에서 Ctrl+C를 누릅니다.

실제 모델 연결은 [Lesson01EmbeddingOnlyOpenAiLiveTest](../../../labs/09-00-embeddings-search/src/test/java/com/example/ailearning/l09search/lesson01_vectors/Lesson01EmbeddingOnlyOpenAiLiveTest.java)를 별도로 실행해 확인합니다.<br>
루트 `.env`가 필요하며 API 사용량이 발생합니다.

> [!TIP]
> **[💡 참고] 한국어 검색에 쓸 모델은 어떻게 고를까?**
>
> `text-embedding-3-small`은 이 교재에서 **실습용으로 선택한 경량 모델**입니다.<br>
> API 비용 부담을 낮추면서 Spring AI로 임베딩을 호출하고 결과를 읽는 방법을 배울 수 있습니다.
>
> 한국어 금융 문서 검색 연구에서 비교한 다섯 가지 검색 방식 중 `text-embedding-3-small`은 세 가지 평가 지표 모두에서 가장 낮은 점수를 받았습니다.<br>
> [Ref.] : [한국어 검색 평가 논문, 표 1](https://hiai.korea.ac.kr/wp-content/uploads/2024/12/Building-Retrieval-Benchmarks-using-Retrieval-Augmented-Generation_ICICPE_2024.pdf#page=2)
>
> 상용 서비스에서 사용할 한국어 지원 모델을 평가할 때는 필요한 문서가 상위 결과에 얼마나 잘 나오는지,<br>
> 검색에 걸리는 시간과 운영 비용은 얼마인지 함께 보고 모델을 고릅니다.<br>
> 실제 고객 문의를 대표하는 질문을 모으고, 질문마다 검색되어야 할 문서를 미리 정합니다.<br>
> 같은 질문과 문서로 후보 모델을 비교해 정확도가 높은 모델과 성능, 비용 등 효율성을 종합적으로 검토해 모델을 결정합니다.
>
> JDL처럼 로컬에 설치하는 벡터 임베딩 모델도 후보로 비교할 수 있습니다.

## 확인 질문

`embed(text)`의 입력과 출력은 무엇이며, 이 실습을 시작할 때 문서 임베딩도 발생하나요?

<details><summary>해설</summary>
입력은 텍스트, 출력은 float 배열이며 길이가 차원입니다.<br>
embedding-only에서는 문서 적재를 하지 않아 실행한 텍스트의 임베딩만 요청합니다.
</details>

[목차](../09-00-embeddings-search.md) · [다음: 기본 벡터 검색](02-store.md)
