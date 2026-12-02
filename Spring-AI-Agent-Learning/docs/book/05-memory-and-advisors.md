# 5. 후속 질문을 기억하고 호출을 관찰하기

**학습 목표** `ChatMemory`가 다음 모델 요청에 사용할 이전 메시지를 제공하는 방식과 Advisor가 조회·저장 같은 공통 처리를 실행하는 시점을 설명합니다.

먼저 “예산은 3만원입니다.”라고 말하고 “음료로 추천해줘.”라고 요청합니다. 두 번째 모델 요청에 첫 질문과 답변까지 들어 있다면 고객이 예산을 다시 입력할 필요가 없습니다. 어떤 코드가 그 메시지를 준비하는지 확인합니다.

## 두 번째 모델 요청을 펼쳐 보기

```bash
./gradlew :Spring-AI-Agent-Learning:labs:07-00-chat-memory:test --tests '*MemoryLocalModelTest'
```

[메시지 재전달 테스트](../../labs/07-00-chat-memory/src/test/java/com/example/ailearning/l07memory/MemoryLocalModelTest.java)에서 두 번째 요청의 `messages`는 네 항목입니다. 시스템 지시, 이전 사용자 메시지, 이전 모델 답변, 새 사용자 질문 순서입니다. [MemoryChatService](../../labs/07-00-chat-memory/src/main/java/com/example/ailearning/l07memory/MemoryChatService.java)는 대화별 저장 목록을 읽어 질문 앞에 넣고, 정상 응답을 받으면 현재 질문과 답변을 저장합니다. 대화 ID가 같아도 사용자 세션이 다르면 기록은 분리됩니다.

`MemoryChatService.createRequestMessages()`가 모델 입력을 만드는 부분입니다. 대화 ID와 사용자 세션을 조합한 `conversationKey`로 같은 고객의 이전 메시지를 읽습니다.

```java
List<Message> requestMessages = new ArrayList<>();
requestMessages.add(new SystemMessage(SHOPPING_CONVERSATION_INSTRUCTION));
requestMessages.addAll(conversationMemory.get(conversationKey));
requestMessages.add(currentUserMessage);
return requestMessages;
```

이 실습은 기존 `ChatMemory`와 `MessageChatMemoryAdvisor`로 메시지 전달과 저장 시점을 연습합니다.

> [!TIP]
> **[💡 참고] 새 서비스의 대화 메모리 설계**
>
> `ChatMemory`와 `MessageChatMemoryAdvisor`는 Spring AI 2.1.0부터 사용 중단 예정입니다.<br>
> [08-9 선택 실습](../lessons/08-advisors/09-session-memory.md)에서 세션 메모리로 같은 허브티 질문을 처리하고 저장된 메시지를 비교할 수 있습니다. [Spring AI 대화 메모리 이전 안내](https://docs.spring.io/spring-ai/reference/api/chat-memory.html#migrating-to-session-memory)

## 실패한 사용자 질문은 언제 남을까?

```bash
./gradlew :Spring-AI-Agent-Learning:labs:08-00-advisors:test --tests '*Lesson01LoggingLocalModelTest' --tests '*Lesson03MemoryAdvisorLocalModelTest'
```

Advisor는 ChatClient의 처리 흐름에 로깅이나 메시지 전달처럼 여러 요청에서 공통으로 필요한 일을 넣습니다. 먼저 [기본 로거](../lessons/08-advisors/01-built-in.md)로 요청과 응답이 찍히는 위치를 봅니다. 이어서 [메모리 Advisor 테스트](../../labs/08-00-advisors/src/test/java/com/example/ailearning/l08advisors/lesson03_memory/Lesson03MemoryAdvisorLocalModelTest.java)의 실패 케이스를 앞의 Service와 대조합니다.

| 실패 경로 | 코드가 보여 주는 저장 시점 | 테스트에서 보는 값 |
|---|---|---|
| Java가 직접 저장하는 07 예제에서 모델 응답이 비어 HTTP 500 | 정상 답변을 얻은 뒤에 질문과 답변을 저장 | 이력 조회에 성공한 질문·답변 두 개가 남습니다. |
| 08-3에서 모델 대역이 HTTP 503, 앱이 HTTP 500 반환 | 메모리 Advisor가 모델 요청 이전에 사용자 질문을 저장 | 다음에 대역이 받은 모델 요청에 실패한 질문의 “3만원”이 포함됩니다. |

Advisor를 언제 등록할지는 [클라이언트 기본값과 요청별 등록](../lessons/08-advisors/02-registration.md)에서 비교합니다. 한 요청에서 도구를 거쳐 모델에 두 번 요청할 때의 로그는 [Advisor 배치](../lessons/08-advisors/07-tool-loop-order.md), 도구 메시지가 메모리에 들어가는 조건은 [메모리 Advisor 배치](../lessons/08-advisors/08-memory-advisor-order.md)에 있습니다.

[메모리 실습 README](../../labs/07-00-chat-memory/README.md) · [Advisor 실습 README](../../labs/08-00-advisors/README.md)

[이전 단원](04-workflow-and-agent.md) · [목차](../curriculum.md) · [다음 단원: 질문에 맞는 정책을 찾기](06-policy-search.md)
