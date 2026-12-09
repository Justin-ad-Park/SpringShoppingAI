# 10-2. 검색과 프롬프트 조립을 Advisor에 맡기기

**학습 목표** `QuestionAnswerAdvisor`가 채팅 모델을 호출하기 전에 질문으로 문서를 검색하고, 찾은 원문을 사용자 메시지에 덧붙이는 과정을 설명합니다.

상위 단원 · [10. RAG: 검색한 문서를 근거로 답하기](../10-rag.md)

08단원의 Advisor와 09단원의 검색, 10-1의 표준 문서 적재를 배운 뒤 읽습니다.

## 어떤 일을 대신하는가?

> [!IMPORTANT]
> **[🔑 핵심] 고객 질문으로 정책을 찾아 모델에 함께 보내기**
>
> 고객이 “미개봉 반품 기간이 언제까지야?”라고 물으면 `QuestionAnswerAdvisor`가 그 질문으로 쇼핑몰 정책을 검색합니다.<br>
> 반품 정책을 찾으면, 고객 질문과 찾은 정책의 본문을 같은 사용자 메시지에 담아 채팅 모델에 전달합니다.

| 필요한 처리 | Advisor 사용한 코드                                |
|---|-----------------------------------------------|
| 질문 벡터 검색 | QuestionAnswerAdvisor가 VectorStore에 검색 요청     |
| 검색한 정책 본문 전달 | Advisor가 채팅 모델에 보낼 사용자 메시지에 정책 본문을 추가 |
| 모델 호출 | Service에서는 기존 `user(...).call().content()` 유지 |
| 출처·값 검증과 답변 보류 | 이 단순 예제에는 추가하지 않음. 10-5의 업무 규칙은 별도 책임         |

```mermaid
sequenceDiagram
    actor U as 사용자
    participant S as Lesson02AdvisorRagService
    participant A as QuestionAnswerAdvisor
    participant V as SimpleVectorStore
    participant C as ChatModelCallAdvisor
    participant M as 외부 모델
    U->>S: 반품 기간 질문
    S->>A: 체인을 통해 현재 사용자 메시지 전달
    A->>V: similaritySearch(질문과 검색 조건)
    V-->>A: 관련 문서
    A->>C: 체인에 원문을 덧붙인 요청 전달
    C->>M: 질문과 검색 문서를 담은 프롬프트
    M-->>C: 모델 응답
    C-->>A: 모델 응답 반환
    A-->>S: 모델 응답과 검색 문서 정보 반환
    S-->>U: 답변
```

Spring AI 2.1.0에서 `QuestionAnswerAdvisor.before()`가 검색을 요청하고, 찾은 문서의 본문을 사용자 메시지에 덧붙입니다.<br>
그 요청을 받은 `ChatModelCallAdvisor`가 실제 채팅 모델을 호출합니다.<br>
응답이 돌아오면 `QuestionAnswerAdvisor.after()`가 검색 문서를 응답의 부가 정보에 담고, 이 Service의 `.content()`는 최종 답변의 텍스트를 반환합니다.<br>
검색 요청과 사용자 메시지 조립은 [질문·답변 Advisor 소스(QuestionAnswerAdvisor)](https://github.com/spring-projects/spring-ai/blob/v2.1.0/advisors/spring-ai-vector-store-advisor/src/main/java/org/springframework/ai/chat/client/advisor/vectorstore/QuestionAnswerAdvisor.java#L101)에서 확인할 수 있습니다.

Service 전체는 아래처럼 짧게 유지합니다.<br>
먼저 생성자 끝의 Advisor 설정과 `answer()`를 읽고, 검색 자료는 앞 수업의 Lesson01PolicyDocumentIndexer가 준비합니다.

```java
package com.example.ailearning.l10advisor.lesson02_advisor;

import org.springframework.context.annotation.Profile;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.stereotype.Service;

@Profile("!indexing-only")
@Service
public class Lesson02AdvisorRagService {
    private final ChatClient chatClient;

    public Lesson02AdvisorRagService(ChatClient.Builder builder, SimpleVectorStore policyVectorStore) {
        // 질문 시: Advisor가 검색 결과를 프롬프트에 추가합니다.
        var questionAnswerAdvisor = QuestionAnswerAdvisor.builder(policyVectorStore)
                .searchRequest(SearchRequest.builder()
                        .topK(1)
                        .similarityThreshold(0.5)
                        .build())
                .build();
        chatClient = builder
                .defaultAdvisors(questionAnswerAdvisor)
                .build();
    }

    public String answer(String question) {
        return chatClient
                .prompt()
                .user(question)
                .call()
                .content();
    }
}
```

`topK(1)`은 최대 문서 수, `similarityThreshold(0.5)`은 유사도 기준입니다.<br>
이 수치는 실제 질문 세트로 조정합니다.<br>
이번 반품 예제의 실제 모델 실행에서는 질문 “미개봉 상품의 반품 기간은 며칠인가요?”와 정책 원문의 유사도가 약 0.617로 측정되어, 기존 하한 0.7에서는 관련 문서가 제외됐습니다.<br>
그래서 이 예제의 출발값을 0.5로 조정했습니다.<br>
0.5는 한국어 검색에 공통으로 적합한 값이 아닙니다.<br>
모델·문서·질문이 달라지면 다시 측정해야 하며, 하한을 낮추면 무관한 문서도 들어올 수 있습니다.

## 실제 실행

[실습 모듈 README](../../../labs/10-00-rag-advisor/README.md)의 실행 설정을 준비하고, 저장소 루트에서 명령을 실행합니다.

루트 `.env`의 `OPENAI_API_KEY`, `OPENAI_MODEL`을 사용합니다.<br>
추가로 `OPENAI_EMBEDDING_MODEL`을 파일 또는 실행 환경에 설정합니다.<br>
실제 키를 코드에 적지 않습니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-00-rag-advisor:bootRun
```

다른 터미널에서:

```bash
curl -sS http://127.0.0.1:8103/api/advisor-rag \
  -H 'Content-Type: text/plain; charset=UTF-8' --data-raw '미개봉 반품 기간이 언제까지야?'
```

시작 시 문서 임베딩, 질문 시 검색 임베딩과 Chat 호출이 실제 API를 사용합니다.<br>
답변이 미개봉 상품을 받은 날부터 7일 안에 반품할 수 있다고 안내하는지 확인합니다.<br>
실제 모델이 사용하는 표현은 달라질 수 있습니다.

## 테스트와 작은 실험

테스트 1·2의 기본 Advisor 사례는 [로컬 모델 테스트(Lesson02AdvisorRagLocalModelTest)](../../../labs/10-00-rag-advisor/src/test/java/com/example/ailearning/l10advisor/lesson02_advisor/Lesson02AdvisorRagLocalModelTest.java)에 준비되어 있습니다.<br>
저장소 루트에서 다음 명령을 실행합니다.<br>
이 절의 로컬 테스트는 고정 응답 서버를 사용하며 API 키가 필요 없습니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-00-rag-advisor:test --tests '*Lesson02AdvisorRagLocalModelTest'
```

### 테스트 1. 찾은 정책이 모델에 전달되는지 확인하기

- **질문** “미개봉 반품 기간”
- **실행** 로컬 테스트의 `반품_기간을_물으면_검색한_정책을_모델에_보낸다()`를 봅니다.<br>
  테스트가 위 질문을 보내 검색과 모델 호출을 실행합니다.
- **확인** 테스트의 `messages` 검증에서 “가상 쇼핑몰 반품 정책”과 “7일”을 찾습니다.<br>
  두 문구는 검색한 정책 본문이 모델 요청에 들어갔다는 증거입니다.


### 🔽 실제 Live 테스트의 RequestBody와 답변

<details>
<summary><strong>👉 클릭하여 정책이 포함된 요청 JSON과 답변 펼치기</strong></summary>

2026-12-02에 [실제 OpenAI 테스트(Lesson02AdvisorRagOpenAiLiveTest)](../../../labs/10-00-rag-advisor/src/test/java/com/example/ailearning/l10advisor/lesson02_advisor/Lesson02AdvisorRagOpenAiLiveTest.java)의 `실제_OpenAI로_RAG_Advisor의_답변을_받는다()`를 실제 OpenAI에 실행한 결과입니다.<br>
아래는 `QuestionAnswerAdvisor`가 처리한 뒤 HTTP로 전송한 RequestBody입니다.<br>
JSON 구조와 값을 유지하되 `content`의 줄바꿈을 펼친 **읽기용 표시**이므로 그대로 전송할 수 있는 JSON은 아닙니다.<br>
인증 헤더는 포함하지 않습니다.

```text
{
  "messages": [
    {
      "content": "
        미개봉 상품의 반품 기간은 며칠인가요?

        Context information is below, surrounded by ---------------------

        ---------------------
        가상 쇼핑몰 반품 정책: 미개봉 상품은 수령 후 7일 이내 반품할 수 있습니다. 개봉 상품은 단순 변심 반품이 불가합니다.
        ---------------------

        Given the context and provided history information and not prior knowledge,
        reply to the user comment. If the answer is not in the context, inform
        the user that you can't answer the question.
      ",
      "role": "user"
    }
  ],
  "model": "gpt-4.1-mini"
}
```

이 요청에는 `role: user`인 메시지 하나가 있습니다.<br>
서비스가 `.user(question)`으로 넣은 질문 뒤에 Advisor가 검색한 정책 원문과 답변 지시를 덧붙였습니다.

| 요청 본문에서 볼 부분 | 의미 |
|---|---|
| 첫 줄의 반품 기간 질문 | 서비스가 받은 사용자 질문 |
| 두 구분선 사이의 반품 정책 | 벡터 저장소에서 검색한 원문. 미개봉 7일과 개봉 상품 제한이 함께 전달됨 |
| `Given the context ...` 이후 | 전달한 문맥을 근거로 답하고, 답이 없으면 알리라는 Advisor의 지시 |
| `model` | 이 실행에서 요청한 채팅 모델 `gpt-4.1-mini`. 환경 설정에 따라 달라짐 |

`QuestionAnswerAdvisor`가 기존 질문·답변 쌍을 자동으로 만들어 보내는 것은 아닙니다.<br>
이 예제는 대화 메모리를 연결하지 않았으므로, 현재 질문과 검색 근거를 보내 새 답변을 생성합니다.<br>
검색 전에 만들어 둔 답변을 전송한 것도 아닙니다.

이 요청에 대해 모델이 반환하고 `.content()`로 읽은 답변은 다음과 같습니다.

```text
미개봉 상품의 반품 기간은 수령 후 7일 이내입니다.
```

위 JSON은 **모델에 보낸 요청**이며, 바로 위 문장은 **모델에서 받은 답변**입니다.<br>
현재 서비스와 `/api/advisor-rag`는 답변 문자열을 반환하므로, 사용자 API 응답이 위 RequestBody JSON인 것은 아닙니다.<br>
이번 실행에서는 검색 후보 점수가 약 0.616이었고, 하한 0.5를 통과한 정책이 Context에 포함됐습니다.<br>
테스트는 비어 있지 않은 답변과 실제 전송 본문의 정책 원문 포함을 검사합니다.<br>
답변 전체의 정확성은 원문과 대조해 확인해야 하며, 실제 문장·검색 점수는 실행에 따라 달라질 수 있습니다.

같은 테스트를 다시 실행하려면 저장소 루트에서 다음 명령을 사용합니다.<br>
콘솔의 `검색 후보`, `OpenAI 채팅 RequestBody`, `RAG Advisor 답변`을 함께 읽으세요.<br>
실제 임베딩·채팅 API 사용량이 발생하며, 점수 관찰용 비교 검색 때문에 질문 임베딩 요청이 한 번 더 발생합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-00-rag-advisor:test --tests '*Lesson02AdvisorRagOpenAiLiveTest' --rerun
```

**🔼 ============================= 요청 JSON과 답변 끝**

</details>

### 테스트 2. 검색 결과가 없을 때 두 구현의 모델 호출 비교하기

- **질문** “우주 여행”
- **실행** 기본 Advisor에서 확인할 테스트는 위 명령으로 실행한 `기본_RAG_Advisor는_검색_결과가_없어도_모델을_호출한다`입니다.<br>
  [10-4 로컬 테스트(Lesson04RagLocalModelTest)](../../../labs/10-03-custom-rag/src/test/java/com/example/ailearning/l10rag/lesson04_generation/Lesson04RagLocalModelTest.java)에서도 같은 질문을 사용합니다.<br>
  아래 명령으로 해당 테스트만 실행합니다.

  ```bash
  ./gradlew :Spring-AI-Agent-Learning:labs:10-03-custom-rag:test \
    --tests '*Lesson04RagLocalModelTest.검색_근거가_없으면_답변_모델을_호출하지_않는다'
  ```

- **확인** 두 테스트 모두 “우주 여행”과 관련된 정책을 하나도 찾지 못하는 상황입니다.<br>
  각 콘솔에서 채팅 모델 요청 수를 비교합니다.

  | 구현 | 콘솔에서 볼 값 | 실제 동작 |
  |---|---|---|
  | 10-2 기본 Advisor | `채팅 모델 요청 수: 1` | 앱이 “우주 여행”이라는 질문을 채팅 모델에 한 번 보냅니다. |
  | [10-4 직접 구현](04-custom-generation.md#2-검색-결과에-따라-생성-호출-결정하기) | `답변 상태: NO_CONTEXT`, `채팅 모델 요청 수: 0` | 앱이 “관련 정책 근거가 없습니다.”라고 바로 응답합니다. |

**입력 검증 테스트**도 10-2의 공통 명령으로 실행됩니다.<br>
공백 한 칸을 보내 HTTP 400과 모델 요청 0건을 확인합니다.

### 실험 1. 정책을 바꾸면 답변이 달라지는지 확인하기

- **질문** “미개봉 상품의 반품 기간은 며칠인가요?”
- **실행** [실제 실행](#실제-실행)에서 안내한 루트 `.env` 설정을 준비합니다.<br>
  아래 [Live 테스트(Lesson02AdvisorRagOpenAiLiveTest)](../../../labs/10-00-rag-advisor/src/test/java/com/example/ailearning/l10advisor/lesson02_advisor/Lesson02AdvisorRagOpenAiLiveTest.java)는 실제 OpenAI를 호출하므로 API 사용량이 발생합니다.<br>
  원래 정책으로 명령을 한 번 실행합니다.<br>
  [반품 정책 파일](../../../labs/10-00-rag-advisor/src/main/resources/return-policy.txt)의 “7일”을 “10일”로 바꾼 뒤 같은 명령을 한 번 더 실행합니다.

  ```bash
  ./gradlew :Spring-AI-Agent-Learning:labs:10-00-rag-advisor:test --rerun \
    --tests '*Lesson02AdvisorRagOpenAiLiveTest'
  ```

- **확인** 두 콘솔 출력의 `RAG Advisor 답변`을 읽고, 모델이 안내한 기간이 수령 후 7일에서 수령 후 10일로 바뀌는지 비교합니다.<br>
  Live 테스트는 답변 수신뿐 아니라 요청 본문에 정책 원문이 포함됐는지도 검사합니다.
- **원복** 정책 파일의 반품 기간을 7일로 되돌립니다.

### 실험 2. `topK`를 높이면 검색 결과가 늘어나는지 확인하기

- **질문** “미개봉 반품 기간”
- **실행** IntelliJ에서 `QuestionAnswerAdvisor.before()`를 열고, `similaritySearch(...)` 다음에 실행되는 줄에 중단점을 둡니다.<br>
  [로컬 모델 테스트(Lesson02AdvisorRagLocalModelTest)](../../../labs/10-00-rag-advisor/src/test/java/com/example/ailearning/l10advisor/lesson02_advisor/Lesson02AdvisorRagLocalModelTest.java)의 `반품_기간을_물으면_검색한_정책을_모델에_보낸다()` 메서드를 **Debug**로 실행합니다.<br>
  [Advisor를 적용한 답변 서비스(Lesson02AdvisorRagService)](../../../labs/10-00-rag-advisor/src/main/java/com/example/ailearning/l10advisor/lesson02_advisor/Lesson02AdvisorRagService.java)의 `topK`만 1에서 2로 바꾸고 같은 테스트 메서드를 다시 **Debug**로 실행합니다.
- **확인** 디버거에서 검색 결과를 담은 `documents`의 개수가 두 실행 모두 `1`인지 봅니다.<br>
  이 질문에 맞는 조각이 하나라면 최대 두 조각을 요청해도 하나만 반환됩니다.
- **원복** 서비스 코드의 `topK`를 1로 되돌립니다.

## 확인 질문

“미개봉 반품 기간이 언제까지야?”라는 질문에 답하기 위해 Advisor가 반품 정책을 모델에 보냈습니다.<br>
이것만으로 모델이 정책에 맞는 반품 기간을 안내했다고 판단할 수 있을까요?

<details><summary>해설</summary>
아닙니다.<br>
Advisor는 검색한 정책을 모델에 전달합니다.<br>
안내가 정확한지는 모델의 답변을 정책 원문과 대조해 확인합니다.<br>
이 예에서는 미개봉 상품에 적용되는지, 받은 날부터 7일인지 살펴봅니다.
</details>

보충: [공식 RAG API](https://docs.spring.io/spring-ai/reference/api/retrieval-augmented-generation.html).

[이전](01-standard-indexing.md) · [다음: 표준 Splitter로 여러 정책이 든 파일 나누기](03-01-standard-indexing-extension.md) · [단원 목차](../10-rag.md) · [학습 방법](../../learning-guide.md)
