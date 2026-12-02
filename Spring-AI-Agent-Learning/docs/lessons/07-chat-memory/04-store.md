# 07-4. 메시지 조회·전달·저장 연결하기

**학습 목표** `ChatMemory`에서 이전 메시지를 조회해 `ChatClient`에 전달하는 시점과, 새 답변을 저장하는 시점을 구분하고 애플리케이션이 정할 저장 기준을 설명합니다.

상위 단원 · [07. 대화 메모리: 이전 질문과 답변을 다음 프롬프트에 다시 담기](../07-chat-memory.md)

**실행 코드·설정·테스트:** [labs/07-00-chat-memory](../../../labs/07-00-chat-memory/README.md).<br>
저장소 루트에서 해당 README의 명령으로 실행합니다.

**코드 읽기 안내:** 먼저 `chat()`의 처리 순서를 읽고, 아래 표에서 각 메서드의 역할을 확인합니다.<br>
전체 코드는 접힌 영역에서 필요한 메서드부터 읽습니다.

## 코드 읽는 순서

모듈: `labs/07-00-chat-memory`, 패키지: `com.example.ailearning.l07memory`.

1. [MessageView](../../../labs/07-00-chat-memory/src/main/java/com/example/ailearning/l07memory/MessageView.java), [MemoryReply](../../../labs/07-00-chat-memory/src/main/java/com/example/ailearning/l07memory/MemoryReply.java): HTTP에서 관찰할 record
2. [MemoryChatService](../../../labs/07-00-chat-memory/src/main/java/com/example/ailearning/l07memory/MemoryChatService.java): 조회 → 프롬프트 → 호출 → 성공 시 저장
3. [MemoryController](../../../labs/07-00-chat-memory/src/main/java/com/example/ailearning/l07memory/MemoryController.java): 세션 소유자와 대화 ID 연결

### chat()은 처리 순서를 조정합니다

`chat()`은 각 단계의 메서드를 순서대로 호출합니다.<br>
메시지 조합·모델 호출·응답 검증·저장 구현은 각각 별도 메서드에 있습니다.

다음은 실제 `chat()` 메서드입니다.

```java
    public synchronized MemoryReply chat(String owner, String conversationId, String question) {
        String conversationKey = createConversationKey(owner, conversationId);
        UserMessage currentUserMessage = new UserMessage(question);
        List<Message> requestMessages = createRequestMessages(conversationKey, currentUserMessage);
        String answer = callModel(requestMessages);
        validateAnswer(answer);
        saveConversationTurn(conversationKey, currentUserMessage, answer);
        return createMemoryReply(answer, requestMessages, conversationKey);
    }
```

| 메서드 | 역할 | 대화 저장 여부 |
|---|---|---|
| `createRequestMessages(...)` | 이전 메시지를 조회하고 system → 이전 대화 → 현재 질문 순서로 목록 생성 | 저장하지 않음 |
| `callModel(...)` | 전달받은 메시지 목록으로 모델을 호출하고 답변 반환 | 저장하지 않음 |
| `validateAnswer(...)` | null·공백 답변이면 예외 발생 | 저장하지 않음 |
| `saveConversationTurn(...)` | 현재 질문과 답변을 함께 저장 | 저장함 |
| `createMemoryReply(...)` | 답변·전송 메시지·저장 메시지 수를 HTTP 응답 객체로 변환 | 저장하지 않음 |

`createRequestMessages()`는 메시지 목록만 만들고, `callModel()`은 모델 호출만 수행합니다.<br>
응답 검증을 통과한 뒤에만 `saveConversationTurn()`을 호출합니다.<br>
저장 메서드는 모델을 호출하거나 응답 객체를 만들지 않습니다.

<details>
<summary>서비스 전체 코드: 각 메서드의 구현 확인</summary>

```java
package com.example.ailearning.l07memory;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.messages.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.ArrayList;
import java.util.List;

@Service
public class MemoryChatService {
    private static final String SHOPPING_CONVERSATION_INSTRUCTION = """
            쇼핑 대화를 돕습니다. 전달된 이전 메시지와 현재 질문을 참고하세요.
            제공된 정보가 없으면 모른다고 말하세요. 실제 상품 조회 기능은 없습니다.
            """;
    private final ChatClient chatClient;
    private final ChatMemory conversationMemory = MessageWindowChatMemory.builder()
            .maxMessages(6)
            .build();

    public MemoryChatService(ChatClient.Builder builder) {
        this.chatClient = builder.build();
    }

    // 입문용 단일 서버: 같은 대화의 동시 저장 충돌을 막기 위해 요청을 직렬 처리한다.
    public synchronized MemoryReply chat(String owner, String conversationId, String question) {
        String conversationKey = createConversationKey(owner, conversationId);
        UserMessage currentUserMessage = new UserMessage(question);
        List<Message> requestMessages = createRequestMessages(conversationKey, currentUserMessage);
        String answer = callModel(requestMessages);
        validateAnswer(answer);
        saveConversationTurn(conversationKey, currentUserMessage, answer);
        return createMemoryReply(answer, requestMessages, conversationKey);
    }

    private List<Message> createRequestMessages(String conversationKey, UserMessage currentUserMessage) {
        List<Message> requestMessages = new ArrayList<>();
        requestMessages.add(new SystemMessage(SHOPPING_CONVERSATION_INSTRUCTION));
        requestMessages.addAll(conversationMemory.get(conversationKey));
        requestMessages.add(currentUserMessage);
        return requestMessages;
    }

    private String callModel(List<Message> requestMessages) {
        return chatClient
                .prompt()
                .messages(requestMessages)
                .call()
                .content();
    }

    private void validateAnswer(String answer) {
        if (answer == null || answer.isBlank()) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "빈 모델 응답은 저장하지 않습니다.");
        }
    }

    private void saveConversationTurn(String conversationKey, UserMessage currentUserMessage, String answer) {
        conversationMemory.add(conversationKey, List.of(currentUserMessage, new AssistantMessage(answer)));
    }

    private MemoryReply createMemoryReply(String answer, List<Message> requestMessages, String conversationKey) {
        return new MemoryReply(answer, requestMessages
                .stream()
                .map(MessageView::from)
                .toList(), conversationMemory
                .get(conversationKey)
                .size());
    }

    public String chatWithoutMemory(String question) {
        // 메모리 없는 비교 경로: 이전 요청을 조회하거나 저장하지 않는다.
        return chatClient
                .prompt()
                .system(SHOPPING_CONVERSATION_INSTRUCTION)
                .user(question)
                .call()
                .content();
    }

    public synchronized List<MessageView> history(String owner, String conversationId) {
        return conversationMemory
                .get(createConversationKey(owner, conversationId))
                .stream()
                .map(MessageView::from)
                .toList();
    }

    public synchronized void clear(String owner, String conversationId) {
        conversationMemory.clear(createConversationKey(owner, conversationId));
    }

    private String createConversationKey(String owner, String conversationId) {
        // owner는 요청 본문이 아닌 서버 세션에서 가져온다.
        return owner + ":" + conversationId;
    }
}
```

</details>

실제 Spring AI 연결 지점은 `createRequestMessages()`의 `conversationMemory.get(...)`, `callModel()`의 `.messages(requestMessages)`, `saveConversationTurn()`의 `conversationMemory.add(...)`입니다.<br>
메모리를 만들어 놓는 것만으로 ChatClient에 연결되지는 않습니다.<br>
이번에는 코드가 명시적으로 연결합니다.<br>
저장 전에 모델 응답을 확인하므로 실패한 질문만 대화에 남지 않습니다.

### 프레임워크와 서비스가 각각 하는 일

| 처리 | 담당 |
|---|---|
| 이전 메시지의 보관·조회와 창 크기 유지 | Spring AI의 `ChatMemory` 구현과 저장소 |
| system + 이전 대화 + 현재 질문 조합 | 이 예제의 서비스 |
| 모델에 실제 요청 전송 | `ChatClient`와 모델 연동 구현 |
| 빈 답변을 거부하고 성공한 질문·답변만 저장 | 이 예제에서 정한 서비스 정책 |
| 대화 소유자를 확인해 저장 키 구성 | Controller와 서비스 |

`ChatClient`를 한 번 생성해 재사용한다고 이전 대화가 연결되는 것은 아닙니다.<br>
또한 `ChatMemory`를 DB 저장으로 바꾸더라도 `.messages(requestMessages)`로 전달하는 단계는 여전히 필요합니다.

### 왜 이 실습은 모델 답변을 확인한 뒤 저장할까?

Spring AI에는 **`MessageChatMemoryAdvisor`라는 클래스**도 있습니다.<br>
이 클래스는 ChatClient의 모델 호출 과정에 연결되어, 이전 메시지를 읽어 모델 입력에 넣고 현재 질문과 답변을 저장합니다.<br>
이처럼 호출 전후 처리를 연결하는 기능을 Advisor라고 하며, 실제 등록·사용법은 [08-3](../08-advisors/03-memory.md)에서 배웁니다.

Spring AI 2.1.0의 `MessageChatMemoryAdvisor`는 **모델 호출 전에 사용자 질문을 저장**하고, 모델 응답을 받은 뒤 답변을 저장합니다.<br>
따라서 모델 호출이 실패해도 먼저 저장한 질문은 메모리에 남을 수 있습니다.

반면 이번 07단원 실습은 조회 → 모델 입력 구성 → 호출 → 답변 검증 → 저장을 `MemoryChatService.chat()`에서 직접 연결해 각 단계를 배웁니다.<br>
이 샘플에서는 **정상 답변을 받은 질문·답변만 다음 대화에 포함한다**는 정책을 정했습니다.<br>
실패한 질문을 다음 요청에 다시 전달하지 않도록, `callModel()`과 `validateAnswer()`가 성공한 뒤에만 `saveConversationTurn()`을 호출합니다.

| 구현 | 질문·답변 저장 시점 | 모델 호출이 실패하면 |
|---|---|---|
| 07단원의 `MemoryChatService` | 정상 답변을 확인한 뒤 질문·답변을 한꺼번에 저장 | 이번 질문·답변을 추가하지 않음 |
| Spring AI의 `MessageChatMemoryAdvisor` | 호출 전에 질문 저장, 정상 응답 뒤 답변 저장 | 먼저 저장한 질문이 남을 수 있음 |

이 차이는 `ChatMemory` 저장소가 달라서 생기는 것이 아니라 **저장을 호출하는 시점이 다르기 때문**입니다.<br>
07단원의 정책은 샘플에서 선택한 동작이며 Spring AI가 반드시 요구하는 저장 방식은 아닙니다.<br>
직접 저장하는 서비스에 메모리 Advisor를 추가할 때는 저장 책임을 한쪽으로 정해야 같은 메시지를 두 번 저장하지 않습니다.

## 한 번의 후속 요청 처리

```mermaid
sequenceDiagram
    actor User as 사용자
    participant App as Java MemoryChatService
    participant Memory as Spring AI ChatMemory
    participant AI as Spring AI ChatClient
    participant Model as 외부 모델
    User->>App: 세션 쿠키와 대화 ID 및 새 질문
    App->>Memory: get(소유자와 대화 ID로 만든 키)
    Memory-->>App: 이전 user와 assistant 메시지
    App->>App: system과 이전 메시지와 새 user 구성
    App->>AI: messages로 프롬프트 전달
    AI->>Model: 이번 호출의 모든 메시지
    Model-->>AI: 새 답변
    AI-->>App: 답변 문자열
    alt 비어 있지 않은 성공 응답
        App->>Memory: add(새 user와 새 assistant)
        Memory-->>App: 최근 메시지 창 유지
        App-->>User: 답변과 전송 메시지 목록
    else 실패 또는 빈 응답
        App-->>User: 오류 반환하고 저장하지 않음
    end
```

system은 매 요청에서 한 번 추가하고 메모리에는 저장하지 않습니다.<br>
같은 원칙이 중복 저장되는 일을 피합니다.<br>
API 응답의 `storedMessageCount`는 이번 질문·답변을 저장하고 메시지 창 제한을 적용한 뒤 해당 대화에 남은 메시지 개수입니다.<br>
사용자 질문과 모델 답변을 각각 1개로 세며, 누적 저장 횟수가 아닙니다.<br>
API 응답의 `sentMessages`는 이번 프롬프트에 직접 구성한 메시지입니다.<br>
테스트는 **실제 모델 API로 전달된 메시지**도 별도로 확인합니다.

> [!TIP]
> **[💡 참고] 서비스 응답에서 프롬프트를 공개할 범위**
>
> 이 실습은 메시지가 어떻게 구성되는지 확인할 수 있도록 프롬프트를 응답에 담습니다.<br>
> 실제 서비스에서는 사용자 응답에 어떤 정보를 공개할지 따로 정합니다.

<details><summary>보충: 단일 서버에서의 동시 저장과 처리량</summary>

`synchronized`는 이 단일 서버의 메모리 요청을 한 번에 하나씩 처리하여 동시 저장 충돌을 줄이는 일반 Java 장치입니다.<br>
모든 대화가 직렬 처리되어 처리량이 제한됩니다.<br>
분산 서버·영구 저장·세션 만료 정리·대화 수 제한은 구현하지 않은 학습용 구성입니다.

</details>

## 확인 질문

1. ChatMemory에 저장한 이전 대화를 다음 모델 요청에 어떻게 포함하나요?
2. 이 예제처럼 정상 답변을 확인한 뒤 현재 질문·답변을 함께 저장하면, 질문을 호출 전에 저장하는 방식과 실패 시 어떤 차이가 있나요?

<details>
<summary>해설</summary>

1. 같은 대화의 저장 키로 이전 메시지를 조회하고 현재 질문과 함께 프롬프트에 넣어 전달합니다.<br>
   예제에서는 `memory.get(key)`로 읽고 `.messages(messages)`로 포함합니다.<br>
   ChatMemory에 저장하는 것만으로 다음 모델 요청에 자동 전달되지는 않습니다.
2. 이 예제는 비어 있지 않은 정상 답변을 확인한 뒤 질문과 답변을 함께 저장하므로, 모델 호출이 실패하거나 답변이 비면 이번 질문도 저장하지 않습니다.<br>
   질문을 호출 전에 저장한다면 실패 후에도 질문이 남을 수 있습니다.<br>
   저장 시점에 따라 다음 대화가 참고하는 문맥이 달라집니다.

</details>

[이전](01-messages.md) · [다음](05-isolation.md) · [단원 목차](../07-chat-memory.md) · [학습 방법](../../learning-guide.md)
