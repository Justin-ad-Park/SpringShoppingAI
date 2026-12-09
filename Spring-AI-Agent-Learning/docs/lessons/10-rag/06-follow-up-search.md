# 10-6. 이전 대화를 참고해 검색 질문 만들기

**학습 목표** 이 예제에서 이전 대화가 벡터 검색에 자동으로 전달되지 않는 이유를 설명합니다.<br>
앞 대화를 참고해 “그럼 개봉했으면?”을 검색할 수 있는 질문으로 바꿉니다.<br>
검색할 때와 답변을 만들 때 각각 어떤 내용을 보내는지 구분합니다.

선택 실습 · [품질과 운영 판단](../../curriculum.md#품질과-운영-판단)

07단원의 대화 메시지와 10-4·5의 검색·생성·출처 확인을 배운 뒤 읽는 선택 실습입니다.

## 왜 현재 질문만 검색하면 어려울까?

> **고객** 미개봉 상품의 반품 기간은?<br>
> **상담 챗봇** 수령 후 7일 이내입니다.<br>
> **고객** 그럼 개봉했으면?

벡터 검색에는 코드가 넘긴 문장이 들어갑니다.<br>
“그럼 개봉했으면?”만 보내면 앞에서 말한 **상품의 반품**이 빠집니다.<br>
이 예제는 이전 질문·답변 한 쌍과 현재 질문을 모델에 직접 보내 “개봉한 상품의 반품 조건은 무엇인가요?”처럼 맥락 없이도 읽을 수 있는 검색 문장을 받습니다.<br>
이것이 **질문 재작성**입니다.

검색에는 새로 만든 질문을 사용합니다.<br>
답변을 만들 때는 고객이 실제로 한 질문과 앞 대화, 이번 검색에서 찾은 정책을 모델에 보냅니다.<br>
앞 대화는 질문의 대상을 파악하는 데 쓰고, 정책 안내는 이번에 찾은 원문을 근거로 삼도록 요청합니다.

```mermaid
sequenceDiagram
    participant Caller as 호출자
    participant S as Lesson06FollowUpRagService
    participant M as 채팅 모델
    participant R as PolicyAnswerService
    participant V as 정책 검색
    Caller->>S: 이전 질문·답변과 현재 질문
    S->>M: 이전 대화와 현재 질문으로 검색 질문 작성
    M-->>S: SearchQuestion 응답 객체
    S->>S: 응답 객체와 검색 질문의 null·빈 문자열 검사
    break 검색 질문을 얻지 못함
        S-->>Caller: IllegalStateException으로 종료
    end
    S->>R: 원래 대화와 검색 질문
    R->>V: 재작성한 질문으로 검색
    V-->>R: 정책 검색 결과
    alt 관련 정책이 있음
        R->>M: 원래 대화와 검색한 정책으로 답변 요청
        M-->>R: 답변과 출처 ID
        R->>R: verifyCitations로 답변 가능 여부·필수값·출처 ID 검사
        R-->>S: ANSWERED 또는 NO_ANSWER 또는 INVALID_CITATION
    else 검색 결과가 비어 있음
        R-->>S: NO_CONTEXT
    end
    S-->>Caller: 검색 질문과 RAG 처리 결과 반환
```

그림의 `break` 경로에서는 질문 임베딩과 답변 생성으로 진행하지 않습니다.<br>
정책을 찾아 모델에 보내고 출처를 확인하는 방식은 [10-4](04-custom-generation.md)와 [10-5](05-evidence.md)에서 배운 흐름과 같습니다.

## 검색할 문장과 답변에 필요한 대화를 나눠 보내기

[후속 질문 RAG 서비스 전체 코드(Lesson06FollowUpRagService)](../../../labs/10-06-follow-up-rag/src/main/java/com/example/ailearning/l10followup/lesson06_followup/Lesson06FollowUpRagService.java)는 독립 실습 모듈에 있습니다.<br>
[정책 답변 서비스(PolicyAnswerService)](../../../labs/10-06-follow-up-rag/src/main/java/com/example/ailearning/l10followup/policy/PolicyAnswerService.java)에 10-4·5의 기본 흐름을 옮겼습니다.<br>
테스트는 서비스를 직접 호출하며, HTTP로 실행하려면 [실습 README](../../../labs/10-06-follow-up-rag/README.md)를 참고하세요.

1. 첫 채팅 모델 요청에 이전 질문·답변과 현재 질문을 전달합니다.
2. `.entity(SearchQuestion.class)`로 “개봉한 상품의 반품 조건은 무엇인가요?” 같은 검색 질문을 받습니다.<br>
   `SearchQuestion`은 `String question` 하나를 담는 이 실습의 record입니다.
3. 모델이 돌려준 검색 질문이 비어 있으면 Java에서 예외를 던지고 처리를 중단합니다.
4. 기존 `PolicyAnswerService.answerWithSearchQuestion()`에 대화와 검색 질문을 따로 전달합니다.

호출 부분을 발췌하면 다음과 같습니다.

```java
var answer = ragService.answerWithSearchQuestion(conversationQuestion, searchQuestion.question());
```

첫 인자인 `conversationQuestion`에는 위 대화 세 줄이 들어 있습니다.<br>
이 모듈의 `PolicyAnswerService`는 이 대화에 검색한 정책 원문을 붙여 답변을 요청합니다.<br>
두 번째 인자인 `searchQuestion.question()`은 앞 대화를 참고해 다시 쓴 문장이고, 벡터 검색에 사용합니다.<br>
[10-4의 기본 요청](04-custom-generation.md#2-검색-결과에-따라-생성-호출-결정하기)은 두 인자에 같은 질문을 전달합니다.

### 왜 이전 질문과 답변을 파라미터로 받을까?

첫 예제는 이전 대화 한 쌍을 직접 넘겨 줍니다.<br>
그래야 “미개봉 상품의 반품 기간은?”과 “수령 후 7일 이내입니다.”가 각각 어디에 쓰이는지 한 요청에서 따라갈 수 있습니다.<br>
[08-03의 `MessageChatMemoryAdvisor`](../08-advisors/03-memory.md)는 대화 ID로 이전 메시지를 가져오고, 적용된 모델 요청의 사용자 메시지와 모델 응답을 저장합니다.<br>
검색 질문을 만드는 호출에도 같은 Advisor를 적용하면, “개봉한 상품의 반품 조건은 무엇인가요?”라는 **내부 검색 문장**도 고객과의 대화에 저장됩니다.<br>
아래 메모리 예제에서는 서비스가 읽을 메시지와 저장할 시점을 직접 정합니다.

## 테스트. 검색 요청과 답변 요청에 들어간 내용 확인하기

### 로컬 테스트

[로컬 테스트(Lesson06FollowUpRagLocalModelTest)](../../../labs/10-06-follow-up-rag/src/test/java/com/example/ailearning/l10followup/lesson06_followup/Lesson06FollowUpRagLocalModelTest.java)는 위 대화를 사용합니다.<br>
모델의 검색 질문과 최종 답변은 준비된 값이고, `SimpleVectorStore`와 RAG 코드는 실제로 실행합니다.<br>
API 키 없이 저장소 루트에서 실행합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-06-follow-up-rag:test --tests '*Lesson06FollowUpRagLocalModelTest'
```

`이전_대화로_보충한_질문을_검색에_쓰고_원래_질문으로_답한다`의 콘솔에서 **검색 질문과 답변**을 찾습니다.<br>
검증문은 임베딩 요청에 “개봉한 상품의 반품 조건”이 들어가고, 두 번째 채팅 요청에 이전 질문과 “그럼 개봉했으면?”, 검색한 `[return-opened]`가 들어가는지 확인합니다.<br>
`검색_질문이_비면_검색과_답변_생성을_진행하지_않는다`에서는 재작성 요청 1회 뒤에 질문 임베딩과 두 번째 채팅 요청이 생략되는지 검사합니다.

### 실제 모델 테스트 (선택)

[실제 OpenAI 테스트(Lesson06FollowUpRagOpenAiLiveTest)](../../../labs/10-06-follow-up-rag/src/test/java/com/example/ailearning/l10followup/lesson06_followup/Lesson06FollowUpRagOpenAiLiveTest.java)는 루트 `.env`의 채팅·임베딩 설정을 사용합니다.<br>
테스트가 앱을 시작할 때 문서 임베딩을 호출하며, 질문 검색과 채팅 요청에도 실제 API 사용량이 발생합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-06-follow-up-rag:test --tests '*Lesson06FollowUpRagOpenAiLiveTest'
```

검색 질문이 비어 있지 않고, 답변 상태가 `ANSWERED`이며, 출처에 `return-opened`가 포함되면 자동 검사를 통과합니다.<br>
출력된 검색 질문이 앞 대화에서 생략된 반품 대상을 제대로 보충했는지는 직접 읽어 확인합니다.

정책을 찾으면 재작성과 답변 생성으로 채팅 모델을 두 번 호출합니다.<br>
검색 질문을 만들었지만 정책을 못 찾으면 재작성용 채팅 요청과 질문 임베딩은 이미 수행했고, 두 번째 채팅 요청인 답변 생성은 생략합니다.

## ChatMemory에서 이전 대화를 읽고 고객에게 보낸 답변만 저장하기

[대화 메모리를 사용하는 RAG 서비스(Lesson06MemoryFollowUpRagService)](../../../labs/10-06-follow-up-rag/src/main/java/com/example/ailearning/l10followup/lesson06_memory/Lesson06MemoryFollowUpRagService.java)는 `answer(conversationId, currentQuestion)`으로 **대화 ID와 현재 질문만** 받습니다.<br>
이 예제는 Starter가 준비한 메모리 객체인 `ChatMemory`를 주입받습니다.<br>
동일한 대화 ID로 이전 메시지를 꺼내 검색 질문 재작성과 최종 답변 생성에 사용합니다.

다음은 `answer()`의 핵심 부분입니다.

```java
List<Message> previousMessages = chatMemory.get(conversationId);
String searchQuestion = previousMessages.isEmpty()
        ? currentQuestion
        : rewriteForSearch(previousMessages, currentQuestion);

var reply = policyAnswerService.answerWithSearchQuestion(currentQuestion, searchQuestion, previousMessages);
chatMemory.add(conversationId, List.of(
        new UserMessage(currentQuestion), new AssistantMessage(reply.answer())));
```

첫 질문에는 앞 대화가 없으므로 그대로 검색합니다.<br>
후속 질문부터는 이전 `UserMessage`와 `AssistantMessage`를 `.messages(previousMessages)`로 넣어 검색 질문을 만듭니다.<br>
검색과 출처 확인을 마쳐 고객에게 보낼 답변이 확정되면, 현재 질문과 `reply.answer()`만 대화에 추가합니다.<br>
출처를 확인하지 못해 안내 문구를 반환하는 경우에는 그 안내 문구를 저장합니다.<br>
모델이 처음 작성한 답변과 재작성한 검색 문장은 대화에 남기지 않습니다.

> [!TIP]
> **[💡 참고] Spring AI 2.1에서의 ChatMemory**
>
> 이 실습은 08-03과 연결해 읽을 수 있도록 `ChatMemory`를 사용합니다.<br>
> Spring AI는 2.1부터 이 API를 사용 중단 예정으로 표시했고, 3.0에서 제거할 계획입니다. [Spring AI 공식 문서](https://docs.spring.io/spring-ai/reference/api/chat-memory.html)

### 테스트. 같은 대화에서 두 번 묻고 저장된 메시지 읽기

[로컬 모델 테스트(Lesson06MemoryFollowUpRagLocalModelTest)](../../../labs/10-06-follow-up-rag/src/test/java/com/example/ailearning/l10followup/lesson06_memory/Lesson06MemoryFollowUpRagLocalModelTest.java)는 같은 대화 ID로 “미개봉 상품의 반품 기간은?”과 “그럼 개봉했으면?”을 차례대로 보냅니다.<br>
외부 API 없이 저장소 루트에서 실행합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-06-follow-up-rag:test --tests '*Lesson06MemoryFollowUpRagLocalModelTest'
```

콘솔에서 **후속 질문에 사용한 검색 문장**과 **ChatMemory에 저장된 고객 메시지**를 비교합니다.<br>
저장된 내용에는 두 번의 질문과 고객에게 반환한 답변만 있습니다.

```text
USER: 미개봉 상품의 반품 기간은?
ASSISTANT: 수령 후 7일 이내입니다.
USER: 그럼 개봉했으면?
ASSISTANT: 개봉 상품은 단순 변심 반품이 불가합니다. 불량·오배송의 경우에는 별도로 확인합니다.
```

같은 클래스의 `출처가_확인되지_않으면_모델_답변_대신_고객에게_보인_안내를_저장한다`는 모델이 확인되지 않은 출처를 적었을 때 대화에 어떤 답변이 남는지 확인합니다.<br>
[Live 테스트(Lesson06MemoryFollowUpRagOpenAiLiveTest)](../../../labs/10-06-follow-up-rag/src/test/java/com/example/ailearning/l10followup/lesson06_memory/Lesson06MemoryFollowUpRagOpenAiLiveTest.java)는 같은 흐름을 실제 OpenAI로 실행합니다.<br>
API 사용량이 발생하므로 필요할 때만 `--tests '*Lesson06MemoryFollowUpRagOpenAiLiveTest'`로 선택합니다.

> [!TIP]
> **[💡 참고] 질문을 잘 풀어 써도 검색 결과가 비는 경우**
>
> 실제 실행에서 모델은 후속 요청을 “개봉한 상품의 반품 기간과 조건은 어떻게 되나요?”로 풀어 썼습니다.<br>
> 개봉 반품 정책의 유사도는 약 0.629라서 하한이 0.65일 때는 검색에서 제외됐습니다.<br>
> [10-06의 검색 코드(PolicySearch)](../../../labs/10-06-follow-up-rag/src/main/java/com/example/ailearning/l10followup/policy/PolicySearch.java)는 이 실습 자료에 맞춰 하한을 0.55로 설정합니다.<br>
> 문서나 임베딩 모델을 바꾸면 같은 질문으로 적절한 하한을 다시 확인합니다.

## 확인 질문

이전 답변에 “7일”이라고 적혀 있으면 이번 정책 검색도 생략해도 될까요?

<details>
<summary>해설</summary>

아닙니다.<br>
이전 답변은 대상을 이해할 문맥이고, 현재 정책의 근거를 대신하지 않습니다.<br>
재작성한 질문으로 정책을 검색하고 원문의 조건·예외를 확인해야 합니다.

</details>

[10단원 목차](../10-rag.md) · [이전: 답변 출처 확인](05-evidence.md) · [다음: 정책 갱신](07-policy-reload.md)
