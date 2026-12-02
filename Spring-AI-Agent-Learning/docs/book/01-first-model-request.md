# 1. 모델에 질문 한 번 보내기

**학습 목표** Spring 애플리케이션과 모델 사이에서 `ChatClient`가 어떤 역할을 하며, 질문이 어디로 가고 답변은 어디에서 오는지 설명합니다.

“스프링이 무엇인가요?”를 `POST /api/chat`으로 보내면 HTTP 200과 “로컬 테스트 모델의 고정 응답입니다.”가 돌아옵니다. 테스트 서버가 받은 요청에는 같은 질문이 `user` 메시지로 한 번 들어 있습니다. 이 두 값을 보면 Spring 애플리케이션의 응답이 어디에서 왔는지 따라갈 수 있습니다.

## 고객 질문은 모델까지 어떻게 갈까?

Spring MVC가 HTTP 요청을 받아 질문을 서비스에 넘깁니다.<br>
서비스는 Spring AI의 `ChatClient`로 질문을 모델에 전달하고, 답변 텍스트를 받아 고객에게 돌려줍니다.<br>
실제 채팅 모델은 입력을 읽고 답변을 생성합니다. 이 실습에서는 여기에 준비된 텍스트를 반환하는 테스트 서버를 연결합니다.

## 응답과 모델 요청은 어디에서 확인할까?

저장소 루트에서 Java 21로 실행합니다. 이 테스트는 모델의 HTTP 응답을 준비한 값으로 대체하므로 API 키가 필요 없습니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:02-00-first-chat:test --tests '*FirstChatLocalModelTest'
```

> [!NOTE]
> **[🧪 실습 확인] HTTP 응답과 모델 요청을 함께 보기**
>
> 정상 질문에서는 HTTP 200과 모델 요청 한 건을, 공백 질문에서는 HTTP 400과 빈 모델 요청 기록을 확인합니다.<br>
> 요청 기록이 비어 있는 이유는 Spring MVC가 입력을 거부해 Service가 실행되지 않았기 때문입니다. [FirstChatLocalModelTest](../../labs/02-00-first-chat/src/test/java/com/example/ailearning/FirstChatLocalModelTest.java)

## 질문이 나가는 줄

[ChatService.ask()](../../labs/02-00-first-chat/src/main/java/com/example/ailearning/ChatService.java)의 전체 메서드입니다.

```java
public String ask(String message) {
    return chatClient
            .prompt()
            .user(message)
            .call()
            .content();
}
```

`.prompt()`에서 모델에 보낼 요청을 구성하고 `.user(message)`에 고객 질문을 담습니다. 이 코드에서 `.call()`은 동기 호출의 응답을 읽을 객체를 반환하며, `.content()`를 호출하면 요청을 처리하고 답변 텍스트를 얻습니다. Controller에서 HTTP를 받는 부분부터 읽으려면 [첫 요청의 Controller와 Service](../lessons/02-first-call.md)를 여세요.

한 요청에 들어갈 수 있는 다른 메시지는 다음 단원에서 직접 비교합니다.

[환경 준비](../lessons/01-setup.md) · [모델과 Spring AI의 역할](../lessons/00-llm-and-spring-ai.md) · [Builder가 주입되는 과정](../lessons/02-first-call/01-constructor-injection.md) · [실습 README](../../labs/02-00-first-chat/README.md)

[목차](../curriculum.md) · [다음 단원: 메시지를 바꾸고 Java 값으로 받기](02-messages-and-values.md)
