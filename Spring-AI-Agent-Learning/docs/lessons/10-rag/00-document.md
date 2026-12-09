# 10-0. Spring AI의 Document 이해하기

## 1. Spring AI의 Document란?

Spring AI에서 `Document`는 **AI가 검색하고 활용할 수 있도록 정보를 일정한 형식으로 담아 놓은 데이터 객체**입니다.

일반적으로 Document라고 하면 PDF나 Word 같은 문서 파일을 생각하기 쉽지만, Spring AI의 Document는 글, 이미지, 상품 정보, FAQ 등 다양한 정보를 담을 수 있는 하나의 데이터 단위입니다.

초등학생도 이해할 수 있도록 비유하면, **도서관에서 책의 내용과 특징을 정리해 놓은 정보 카드**라고 생각하면 됩니다.

![Document 정보 카드. 도서-001에 토끼에 관한 글, 분류·출처·페이지, 관련성 점수 0.95가 담겨 있습니다. 미디어는 null입니다.](img/rag-document-card.jpg)

이처럼 Document는 정보의 내용뿐만 아니라, 정보를 구분하기 위한 식별자, 정보에 대한 부가 설명, 검색 관련성 점수 등을 함께 담을 수 있습니다.

## 2. Document의 구성 요소

| 항목 | 우리말 표현 | 쉽게 설명하면 |
|---|---|---|
| `id` | 고유 식별자 | 정보의 주민등록번호 |
| `text` | 텍스트 내용 | 정보에 적혀 있는 글 |
| `media` | 미디어 내용 | 사진, 그림, 소리 등의 정보 |
| `metadata` | 부가 정보 | 정보를 설명하는 꼬리표 |
| `score` | 관련성 점수 | 내가 찾는 정보와 얼마나 관련 있는지 나타내는 점수 |

### ① id — 고유 식별자

각 Document를 서로 구분하기 위한 고유한 번호 또는 이름입니다.<br>
학교에서 이름이 같은 친구가 있더라도 학번이 다르면 구별할 수 있는 것과 같습니다.

```json
"id": "doc-001"
```

내용이 똑같은 Document라도 ID를 다르게 부여하여 각각 관리할 수 있습니다.

### ② text — 텍스트 내용

Document가 담고 있는 실제 글자 정보입니다.<br>
책에 적혀 있는 글, 상품 설명, 회사 업무 매뉴얼, 고객 상담 내용 등이 여기에 해당합니다.

```json
"text": "두부는 콩으로 만든 식품입니다."
```

사진이나 소리 같은 미디어를 담은 Document라면 `text`는 `null`입니다.

### ③ media — 미디어 내용

글자가 아닌 사진, 이미지, 음성 등의 실제 정보를 담는 항목입니다.<br>
예를 들어 두부에 대한 설명이 글로 되어 있다면 `text`에 담고, 두부의 사진이라면 `media`에 담습니다.

![텍스트 Document에는 두부 설명이 text에 담기고 media는 null입니다. 미디어 Document에는 두부 사진이 media에 담기고 text는 null입니다.](img/rag-document-text-media.jpg)

Spring AI의 Document는 `text`와 `media` 중 하나만 담을 수 있습니다.<br>
두 가지를 동시에 담는 구조는 아닙니다.

### ④ metadata — 메타데이터 (부가 정보)

정보 자체의 내용이 아니라, **그 정보를 설명하거나 분류하기 위한 정보**입니다.<br>
도서관의 책에는 책의 내용 외에도 저자, 출판사, 출판일, 책의 종류 등이 있습니다.<br>
이러한 정보가 메타데이터입니다.

예를 들어 쇼핑몰의 상품 정보를 Document로 만든다면 다음과 같이 구성할 수 있습니다.

```json
"metadata": {
  "brand": "풀무원",
  "category": "두부",
  "productId": "10001",
  "price": 3500,
  "source": "상품 상세 페이지"
}
```

메타데이터를 활용하면 다음과 같은 작업이 가능합니다.

- 풀무원 브랜드의 정보만 검색하기
- 두부 카테고리에 해당하는 정보만 검색하기
- 5,000원 이하의 상품만 검색하기
- 검색된 정보의 원본 출처 확인하기

Java에서는 `Map<String, Object>` 형태로 관리합니다.

### ⑤ score — 관련성 점수

**사용자가 찾고 있는 정보와 해당 Document가 얼마나 관련 있는지를 나타내는 점수**입니다.<br>
예를 들어 사용자가 "단백질이 풍부한 음식은 무엇인가요?"라고 검색했다고 가정해 보겠습니다.

![단백질이 풍부한 음식을 검색한 관련성 점수 예시. 두부 0.97, 달걀 0.93, 사과 0.35, 자전거 0.05입니다.](img/rag-document-relevance-scores.jpg)

일반적으로 점수가 높을수록 사용자의 질문과 관련성이 높다는 의미입니다.<br>
Document를 처음 만들었거나 검색 관련성 점수가 부여되지 않았다면 `null`일 수 있습니다.

참고로 점수의 산정 방식과 범위는 검색 엔진이나 유사도 계산 방식에 따라 달라집니다.<br>
반드시 0~1 사이의 값인 것은 아닙니다.

## 3. Java 코드로 표현하면

```java
Document document = Document.builder()
        .id("product-10001")
        .text("풀무원 두부는 콩으로 만든 단백질이 풍부한 식품입니다.")
        .metadata("brand", "풀무원")
        .metadata("category", "두부")
        .metadata("price", 3500)
        .build();
```

이렇게 생성된 Document를 JSON 형태로 표현하면 다음과 같습니다.

```json
{
  "id": "product-10001",
  "text": "풀무원 두부는 콩으로 만든 단백질이 풍부한 식품입니다.",
  "media": null,
  "metadata": {
    "brand": "풀무원",
    "category": "두부",
    "price": 3500
  },
  "score": null
}
```

## 4. RAG에서 Document의 역할

Document는 RAG를 구현할 때 정보를 수집하고, 가공하고, 저장하고, 검색하는 과정에서 사용되는 표준 데이터 객체입니다.

![원본 데이터에서 Document를 읽은 뒤 분할하고 임베딩해 벡터 저장소에 저장합니다. 질문과 관련된 Document를 검색해 채팅 모델에 전달합니다.](img/rag-document-pipeline.jpg)

여기서 중요한 점은 하나의 PDF 파일이 반드시 하나의 Document가 되는 것은 아니라는 것입니다.<br>
긴 문서를 여러 개의 작은 정보 단위(Chunk)로 나누면 각각의 Chunk도 하나의 Document가 될 수 있습니다.

## 5. 핵심 정리

Spring AI의 `Document`는 **AI가 활용할 정보를 표준화된 형태로 담고 전달하기 위한 데이터 객체**입니다.

- **id** · 어떤 정보인가?
- **text** · 어떤 글이 담겨 있는가?
- **media** · 어떤 미디어가 담겨 있는가?
- **metadata** · 그 정보는 어떤 특징을 가지고 있는가?
- **score** · 내가 찾는 정보와 얼마나 관련 있는가?

개발자 관점에서는 다양한 형태의 원본 데이터를 Spring AI의 ETL 및 RAG 처리 과정에서 일관된 방식으로 다루기 위한 공통 데이터 모델이라고 이해하면 됩니다.

[Spring AI 공식 Document API 문서](https://docs.spring.io/spring-ai/docs/current/api/org/springframework/ai/document/Document.html) · [원본 대화](https://chatgpt.com/share/6b0fb841-789c-83ec-acf8-7a9bdb966cce)

[다음 · 10-1. 제공되는 Reader·Splitter로 검색 자료 준비하기](01-standard-indexing.md)
