# 10-2. 검색과 프롬프트 조립을 Advisor에 맡기기

**학습 목표** `QuestionAnswerAdvisor`가 채팅 모델을 호출하기 전에 질문으로 문서를 검색하고, 찾은 원문을 사용자 메시지에 덧붙이는 과정을 설명합니다.

상세 설명 · [7단원 본문](../../book/07-grounded-answers.md)

08단원의 Advisor와 09단원의 검색, 10-1의 표준 문서 적재를 배운 뒤 읽습니다.

## 어떤 일을 대신하는가?

| 필요한 처리 | Advisor 사용한 코드                                |
|---|-----------------------------------------------|
| 질문 벡터 검색 | QuestionAnswerAdvisor가 VectorStore에 검색 요청     |
| 검색 결과를 context 문자열로 조립 | Advisor가 모델에 보낼 프롬프트에 문서를 추가                  |
| 모델 호출 | Service에서는 기존 `user(...).call().content()` 유지 |
| 출처·값 검증과 답변 보류 | 이 단순 예제에는 추가하지 않음. 10-5의 업무 규칙은 별도 책임         |

```mermaid
sequenceDiagram
    actor U as 사용자
    participant S as Lesson02AdvisorRagService
    participant A as Spring AI QuestionAnswerAdvisor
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
검색 요청과 사용자 메시지 조립은 [QuestionAnswerAdvisor 소스](https://github.com/spring-projects/spring-ai/blob/v2.1.0/advisors/spring-ai-vector-store-advisor/src/main/java/org/springframework/ai/chat/client/advisor/vectorstore/QuestionAnswerAdvisor.java#L101)에서 확인할 수 있습니다.

Service 전체는 아래처럼 짧게 유지합니다.<br>
먼저 생성자 끝의 Advisor 설정과 `answer()`를 읽고, 검색 자료는 앞 수업의 Lesson01PolicyDocumentIndexer가 준비합니다.

```java
package com.example.ailearning.l10advisor.lesson02_advisor;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.stereotype.Service;

@org.springframework.context.annotation.Profile("!indexing-only")
@Service
public class Lesson02AdvisorRagService {
    private final ChatClient chatClient;

    public Lesson02AdvisorRagService(ChatClient.Builder builder, SimpleVectorStore policyVectorStore) {
        // 질문 시: Advisor가 검색 결과를 프롬프트에 추가합니다.
        var questionAnswerAdvisor = QuestionAnswerAdvisor.builder(policyVectorStore)
                .searchRequest(SearchRequest.builder()
                        .topK(1)
                        .similarityThreshold(0.7)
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

`topK(1)`은 최대 문서 수, `similarityThreshold(0.7)`은 유사도 기준입니다.<br>
이 수치는 모든 임베딩 모델에 최적인 값이 아니며 실제 질문 세트로 조정합니다.<br>
검색 결과가 비어도 기본 Advisor의 `before()`는 빈 근거로 사용자 메시지를 구성해 다음 Advisor에 넘깁니다.<br>
그래서 이 예제의 빈 검색 테스트에서도 채팅 모델 요청은 1회입니다.<br>
[10-4의 직접 구현](04-custom-generation.md#2-검색-결과에-따라-생성-호출-결정하기)은 서비스에서 빈 검색을 확인해 `NO_CONTEXT`를 반환하므로 채팅 모델을 호출하지 않습니다.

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
짧은 정책에서 미개봉 7일을 근거로 답하는지 관찰하고, 다음에는 정책에 없는 질문을 보내 비교합니다.<br>
모델이 실제로 생성한 문장을 미리 보장하지 않습니다.

## 테스트와 작은 실험

[10-1의 테스트](01-standard-indexing.md)는 문서 분할·적재·검색을 확인합니다.<br>
10-2 로컬 테스트는 반품 기간을 물었을 때 검색 원문이 채팅 모델의 `messages`에 포함되는지 확인합니다.<br>
이어서 근거가 없는 “우주 여행”에서는 채팅 모델 호출이 한 번인지, 공백 질문은 모델 호출 전에 거부되는지도 검사합니다.<br>
고정 서버는 한국어 이해나 의미 검색 품질을 증명하지 않습니다.<br>
실제 모델은 bootRun에서 별도로 관찰합니다.

1. 파일의 기간만 수정하고 재시작합니다.<br>
   새로운 근거가 전달되는지 확인합니다.
2. 현재 정책 파일은 짧아 한 조각만 적재될 수 있습니다.<br>
   이때 `topK`를 1에서 2로 늘려도 문서 수는 늘지 않습니다.<br>
   `topK`가 반환 수의 보장이 아닌 상한임을 설명하세요.
3. 검색 문서가 프롬프트에 들어간 근거는 [Lesson02AdvisorRagLocalModelTest](../../../labs/10-00-rag-advisor/src/test/java/com/example/ailearning/l10advisor/lesson02_advisor/Lesson02AdvisorRagLocalModelTest.java)의 `Reader와_Splitter와_Advisor로_문서를_모델에_전달한다`에서 확인합니다.<br>
   현재 실제 API는 답변만 반환하므로 답변 문자열만으로 검색 결과 수나 전체 프롬프트를 확인할 수는 없습니다.
4. 빈 검색에서도 생성이 실행되는 현재 동작을 확인합니다.<br>
   생성 생략이 필요한 경우에는 뒤의 10-4·5에서 Java 분기를 추가합니다.

## 확인 질문

Advisor를 쓴다고 출처가 올바르고 답변 내용도 정확하다고 결론 내릴 수 있을까요?

<details><summary>해설</summary>
아닙니다.<br>
Advisor는 검색과 문맥 전달을 조합합니다.<br>
출처 확인·답변 품질 평가는 애플리케이션 요구에 맞게 별도로 검증합니다.
</details>

보충: [공식 RAG API](https://docs.spring.io/spring-ai/reference/api/retrieval-augmented-generation.html).

[이전](01-standard-indexing.md) · [다음: 표준 Splitter로 여러 정책이 든 파일 나누기](03-01-standard-indexing-extension.md) · [단원 목차](../10-rag.md) · [학습 방법](../../learning-guide.md)
