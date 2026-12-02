# 08-9. 세션 메모리에서 도구 메시지 확인하기 (선택)

**학습 목표** `SessionTurnAdvisor`가 담당하는 고객 요청 한 번과 `SessionMemoryAdvisor`가 처리하는 개별 모델 호출의 차이를 설명하고, 세션에 어떤 메시지가 남는지 확인합니다.

## 같은 허브티 질문으로 비교하기

고객이 “허브티 가격은 얼마인가요?”라고 한 번 묻습니다.<br>
**세션**은 같은 대화의 여러 질문과 답변을 묶는 단위입니다. 테스트에서는 `tea-price`라는 세션 ID를 사용합니다.<br>
이 세션에서 허브티 질문을 받고 최종 답변을 돌려주기까지가 고객 요청 **한 차례(turn)**입니다. 그 안에서 모델은 두 번 호출됩니다.

| 한 차례 안의 처리 | 어떤 Advisor가 무엇을 하나요? |
|---|---|
| 첫 모델 호출 전 | `SessionTurnAdvisor`가 세션을 찾거나 만듭니다. `SessionMemoryAdvisor`는 모델에 보낼 고객 질문을 저장합니다. |
| 첫 모델 응답 후 | 모델이 가격 조회 도구를 요청합니다. `SessionMemoryAdvisor`가 이 요청을 저장합니다. |
| 두 번째 모델 호출 전 | 조회 결과인 `12000`이 새 모델 입력에 들어갑니다. `SessionMemoryAdvisor`가 도구 결과를 저장합니다. |
| 두 번째 모델 응답 후 | `SessionMemoryAdvisor`가 최종 답변을 저장합니다. `SessionTurnAdvisor`가 고객 요청 한 차례를 마무리합니다. |

같은 세션에서 고객이 다음 질문을 하면 새 차례가 시작됩니다.<br>
아래는 [08-8](08-memory-advisor-order.md)과 같은 질문과 도구로 기본 설정에서 저장한 메시지를 비교한 결과입니다.

| 메모리 구성 | 고객 요청 횟수 | 모델 호출 횟수 | 저장된 메시지 |
|---|---|---|---|
| 08-8 `MessageChatMemoryAdvisor` 기본 설정 | 1회 | 2회 | 고객 질문 → 최종 답변 |
| 08-9 `SessionAdvisors` 기본 설정 | 1회 | 2회 | 고객 질문 → 도구 호출 요청 → 도구 실행 결과 → 최종 답변 |

## 세션 연결에 필요한 코드

코드는 [Lesson09SessionMemoryChatService](../../../labs/08-00-advisors/src/main/java/com/example/ailearning/l08advisors/lesson09_sessionmemory/Lesson09SessionMemoryChatService.java)에 있습니다.<br>
테스트는 `InMemorySessionRepository`로 세션을 보관하는 `SessionService`를 준비합니다. 서비스는 이 객체를 받아 두 Advisor를 연결합니다.<br>
아래는 클라이언트를 만드는 부분의 발췌입니다.

```java
this.chatClient = ChatClient.builder(chatModel)
        .defaultSystem("상품 가격은 반드시 제공된 도구로 확인한 뒤 답하세요.")
        .defaultTools(new TeaPriceTools())
        .defaultAdvisors(SessionAdvisors.builder(sessionService).build())
        .build();
```

`SessionAdvisors.builder(sessionService).build()`는 두 Advisor를 기본 `order`로 준비합니다.<br>
각 요청의 `.advisors(SessionAdvisors.session(sessionId))`는 사용할 세션을 지정합니다. 같은 `sessionId`로 다음 질문을 보내면 세션에 남은 메시지를 다음 모델 입력에 사용할 수 있습니다. [Spring AI의 ChatClient 세션 연결 안내](https://docs.spring.io/spring-ai/reference/api/session/chat-client.html)

## 테스트로 확인하기

저장소 루트에서 [Lesson09SessionMemoryLocalModelTest](../../../labs/08-00-advisors/src/test/java/com/example/ailearning/l08advisors/lesson09_sessionmemory/Lesson09SessionMemoryLocalModelTest.java)를 실행합니다.<br>
모델은 로컬 HTTP 대역의 고정 응답을 사용하고, 가격 조회 도구와 세션 메모리는 실제 코드가 동작합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:08-00-advisors:test --tests '*Lesson09SessionMemoryLocalModelTest'
```

콘솔에서 다음 결과를 확인합니다.

```text
모델 호출 횟수: 2
고객 질문: 허브티 가격은 얼마인가요?
도구 호출 요청: getTeaPrice({"productName":"허브티"})
도구 실행 결과: 12000
최종 답변: 허브티 가격은 12000원입니다.
```

테스트는 세션에 저장된 네 메시지의 유형과 순서를 검사합니다.<br>
또한 두 번째 모델 요청에 전달된 `tool_call_id`와 가격이 세션에 저장된 도구 결과와 일치하는지 확인합니다.<br>
비교하려면 [08-8의 기본 `order` 테스트](08-memory-advisor-order.md#2-기본-order-사용자-질문과-최종-답변-저장)를 실행해, 모델 호출 횟수는 같고 저장된 메시지 목록은 어떻게 다른지 확인하세요.

[이전: 메모리 Advisor의 순서 비교](08-memory-advisor-order.md) · [08단원 목차](../08-advisors.md)
