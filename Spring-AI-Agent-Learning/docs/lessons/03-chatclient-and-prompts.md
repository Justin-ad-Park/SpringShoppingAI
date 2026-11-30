# 03. ChatClient, 메시지, 프롬프트 이해하기

**학습 목표** `ChatClient`와 요청별 프롬프트의 역할을 구분하고, 기본 시스템 메시지와 이번 요청의 시스템 메시지 중 어떤 값이 모델에 전달되는지 설명합니다.

질문을 그대로 두고 시스템 지시를 영어 → 한국어 → 영어로 바꿔 보냅니다. 대역 서버가 받은 메시지에서 ChatClient의 기본값과 한 요청의 값이 어떻게 적용되는지 확인합니다.

상세 설명 · [2단원 본문](../book/02-messages-and-values.md)

## 한 번에 읽을 범위

아래 세 주제를 순서대로 읽고 실습합니다.<br>
00단원 보충에서 익힌 프롬프트 구성을 02단원의 실행 코드에 적용합니다.<br>
테스트 서버의 내부 구현은 직접 작성하지 않아도 됩니다.

| 순서 | 읽고 해볼 것 | 여기서 확인할 것 |
|---|---|---|
| 1 | ChatClient·ChatModel·Builder | 클라이언트 생성 위치와 요청에서 재사용하는 위치 찾기 |
| 2 | 요청별·기본 응답 원칙 설정 | system/user 전달 확인 후 `.system(...)`과 `.defaultSystem(...)`의 적용 범위 비교 |
| 3 | 기억 없는 두 요청 | 두 번째 요청에 이전 메시지가 없음을 확인 |

[공통 학습 방법](../learning-guide.md)

02단원의 코드와 같은 실습 프로젝트를 사용합니다.<br>
새 라이브러리를 추가하지 않고 메시지 한 줄만 바꿉니다.

선수 내용: [00단원 보충의 역할 개요](00-llm-and-spring-ai/01-prompt-and-messages.md#spring-ai에서-구분하는-네-가지-역할)와 [예시 1·2](00-llm-and-spring-ai/01-prompt-and-messages.md#예시-1-사용자-메시지-하나로-구성한-프롬프트).<br>
메시지 역할, `.prompt().user(...)`·`.system(...)`, `.call().content()`의 기본 구성은 이 보충 문서를 기준으로 읽습니다.<br>
이번 단원은 **클라이언트를 어디에서 만들고 재사용하는지, 코드 변경이 실제 요청에 어떻게 반영되는지**를 확인합니다.

## 1. ChatClient와 ChatModel

| 구분 | 역할 | 지금 직접 작성하는가? |
|---|---|---|
| ChatClient | 요청과 응답 처리를 편하게 구성하는 상위 API | Service에서 사용 |
| ChatModel | 채팅 모델 호출을 표현하는 인터페이스 | Starter가 구현 객체를 준비 |
| OpenAiChatModel: OpenAI용 ChatModel 구현 | 제공 업체의 API와 연결 | Starter가 설정을 바탕으로 구성 |
| 실제 모델 | 입력을 처리해 답변 생성 | 외부 제공 업체에서 실행 |

현재 코드는 `ChatClient.Builder`를 주입받아 `ChatClient`를 만듭니다.<br>
실제 모델이 Java 객체 안에 들어오는 것은 아닙니다.<br>
객체는 외부 모델을 호출하는 연결을 사용합니다.

## 2. Builder는 왜 필요할까?

**Builder**는 여러 설정을 모아 객체를 만드는 방식입니다.<br>
Spring은 설정에 맞는 `ChatClient.Builder`를 준비해 Service 생성자에 전달합니다.

다음은 [ChatService.java](../../labs/02-00-first-chat/src/main/java/com/example/ailearning/ChatService.java)에서 필드·생성자·호출 메서드를 함께 발췌한 코드입니다.<br>
package·import·`@Service`는 생략했습니다.

```java
public class ChatService {
    private final ChatClient chatClient;

    public ChatService(ChatClient.Builder builder) {
        this.chatClient = builder.build();
    }

    public String ask(String message) {
        return chatClient
                .prompt()
                .user(message)
                .call()
                .content();
    }
}
```

- 생성자의 `builder.build()`가 클라이언트를 만들고 `chatClient` 필드에 보관합니다.
- `ask()`는 호출될 때마다 이 필드를 사용합니다.<br>
  요청마다 새 ChatClient를 만드는 코드는 없습니다.
- `ask()`에는 이전 질문·답변을 저장하거나 다음 요청에 추가하는 코드가 없습니다.<br>
  실제 전송 메시지는 4절의 로컬 테스트로 확인합니다.
- Builder를 직접 `new`로 만들지 않은 이유와 OpenAI 연결이 준비되는 과정은 [02단원 생성자 주입 설명](02-first-call/01-constructor-injection.md)에서 다시 확인할 수 있습니다.<br>
  클라이언트 재사용과 대화 기억은 별개의 기능입니다.

## 3. 실습. 요청별 시스템 메시지 보내기

먼저 로컬 테스트로 system과 user 메시지가 한 요청에 담기는지 확인합니다.<br>
API 키가 있다면 같은 지시를 받은 실제 모델의 답변도 비교할 수 있습니다.

### 3.1. 테스트. API 키 없이 system과 user 전달 확인하기

[PromptMessagesLocalModelTest](../../labs/02-00-first-chat/src/test/java/com/example/ailearning/l03prompts/PromptMessagesLocalModelTest.java)의 `system과_user_메시지를_한_요청에_함께_전달한다`를 실행합니다.<br>
`ChatService` 소스는 원본 그대로 두며, 테스트 안에서 같은 요청 구성에 system을 추가합니다.<br>
Spring AI의 실제 어댑터가 로컬 고정 응답 서버로 요청합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:02-00-first-chat:test --tests '*PromptMessagesLocalModelTest.system과_user_메시지를_한_요청에_함께_전달한다'
```

먼저 다음을 예상한 뒤 테스트 코드의 실제 요청 기록과 비교하세요.

| 관찰 대상 | 기대 결과 |
|---|---|
| 모델 HTTP 요청 수 | 1회. 메시지 두 개를 한 프롬프트로 전달 |
| 첫 메시지 | role은 system, content는 튜터 역할과 세 문장 지시 |
| 두 번째 메시지 | role은 user, content는 “DI가 뭐야?” |
| 반환 문장 | 서버에 지정한 고정 응답. 지시 내용과 관계없이 같음 |

이 테스트는 Spring AI가 구성한 요청 메시지를 확인합니다.<br>
모델이 문장 수 지시를 따르는지는 실제 모델의 답변으로 확인할 수 있습니다.

### 3.2. 실험. 로컬 테스트에서 시스템 지시 바꿔 보기

테스트의 `instruction`을 “한 문장으로 설명하세요.”로 바꿉니다.<br>
다시 실행해 system의 content가 바뀌어도 요청은 한 번이고 답변은 그대로인지 확인합니다.<br>
검증문은 같은 `instruction` 변수를 사용하므로 내용 변경도 확인합니다.<br>
실험 후 원래 문구로 복원합니다.

### 3.3. 실험. 실제 모델의 답변 비교하기 (선택)

먼저 [01단원의 루트 .env 설정](01-setup.md#4-실제-모델-연결을-위한-설정-준비)을 준비하세요.<br>
호출에는 비용이 발생할 수 있습니다.

먼저 원본 코드를 실행하고 다른 터미널에서 수정 전 응답을 저장합니다.<br>
이미 서버가 실행 중이면 중복 실행하지 않습니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:02-00-first-chat:bootRun
```

```bash
curl -sS http://127.0.0.1:8091/api/chat \
  -H 'Content-Type: text/plain; charset=UTF-8' \
  --data-raw 'DI가 뭐야?' > /tmp/learning03-before.txt
cat /tmp/learning03-before.txt
```

이제 2절에서 읽은 `ChatService.ask()`의 `chatClient.prompt()` 다음, `.user(message)` 앞에 다음 한 줄을 추가합니다.<br>
아래는 **추가할 줄만 발췌**한 코드입니다.<br>
package·import·생성자·Controller·설정 파일은 02단원 그대로 둡니다.

```java
.system("Spring 입문자를 가르치는 튜터입니다. 쉬운 한국어로 세 문장 이내로 설명하세요.")
```

기본 구성은 [00단원 보충의 예시 2](00-llm-and-spring-ai/01-prompt-and-messages.md#예시-2-여러-메시지로-구성한-프롬프트)와 같습니다.<br>
여기서는 이미 실행한 서비스에 지시를 추가하고, 같은 사용자 질문의 응답이 어떻게 달라지는지 비교합니다.

기존 서버를 Ctrl+C로 종료하고 같은 터미널에서 다시 실행합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:02-00-first-chat:bootRun
```

다른 터미널에서 같은 질문을 보냅니다.

```bash
curl -i http://127.0.0.1:8091/api/chat \
  -H 'Content-Type: text/plain; charset=UTF-8' \
  --data-raw 'DI가 뭐야?'
```

추가 전후 응답을 비교하세요.<br>
길이·단어 난이도·예시가 달라지는지 관찰합니다.<br>
답변이 세 문장을 넘으면 “코드 오류인가, 모델이 지시를 따르지 않은 것인가?”를 나눠 생각합니다.<br>
사용자 질문은 같지만 system 메시지가 추가되어 전체 프롬프트는 달라집니다.<br>
교재의 문장 수 지시는 실험용이며 자동 검증이나 보장을 제공하지 않습니다.

실험 후 system 줄을 제거해 원본으로 되돌리세요.<br>
제공된 로컬 Mock 테스트는 원본의 user 메시지 하나를 검증합니다.<br>
system을 추가한 상태라면 메시지 개수 검사가 실패하므로, 원본으로 복원한 뒤 실행합니다.<br>
되돌린 후 확인합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:02-00-first-chat:test --tests com.example.ailearning.FirstChatLocalModelTest
```

## 4. 모든 요청에 사용할 기본 시스템 메시지 설정하기

여러 질문에 같은 응답 원칙을 적용하려면, ChatClient를 만들 때 Builder의 `defaultSystem(...)`으로 기본 시스템 메시지를 설정할 수 있습니다.<br>
요청에서 사용하는 `.system(...)`과 적용 범위를 구분해 봅시다.

| 메서드 | 설정 위치 | 적용 범위 |
|---|---|---|
| `.defaultSystem(...)` | ChatClient를 만드는 Builder | 생성한 ChatClient의 요청에서 사용할 기본 시스템 메시지 |
| `.system(...)` | `.prompt()`로 구성하는 요청 | 현재 요청의 시스템 메시지. 기본 메시지가 있으면 대체 |

### ① 기본 시스템 메시지 사용하기

아래 코드는 [SystemMessageDefaultsLocalModelTest](../../labs/02-00-first-chat/src/test/java/com/example/ailearning/l03prompts/SystemMessageDefaultsLocalModelTest.java)의 `defaultSystem은_기본값을_제공하고_system은_현재_요청만_대체한다`와 같은 흐름의 실행 예제입니다.<br>
`builder`는 앞서 배운 대로 Spring이 주입한 `ChatClient.Builder`입니다.<br>
같은 실행 모듈의 03단원 전용 `l03prompts` 패키지에 실습 테스트를 분리했습니다.<br>
기존 `ChatService`를 수정하지 않고 테스트에서 별도 ChatClient를 만들어 비교합니다.

```java
ChatClient chatClient = builder
        .defaultSystem("쉬운 영어로 답하세요.")
        .build();

String englishAnswer = chatClient
        .prompt()
        .user("Spring AI가 뭐야?")
        .call()
        .content();

System.out.println(englishAnswer);
```

요청에서 `.system(...)`을 지정하지 않았으므로 **“쉬운 영어로 답하세요.”**가 시스템 메시지로 전달됩니다.

### ② 이번 요청의 시스템 메시지로 대체하기

같은 `chatClient`로 다음 요청을 보냅니다.

```java
String koreanAnswer = chatClient
        .prompt()
        .system("쉬운 한국어로 답하세요.")
        .user("Spring AI가 뭐야?")
        .call()
        .content();

System.out.println(koreanAnswer);
```

이번 요청에는 **“쉬운 한국어로 답하세요.”**가 기본 메시지 대신 전달됩니다.<br>
두 메시지를 합치거나 시스템 메시지 두 개를 보내는 방식이 아닙니다.<br>
영어 답변과 한국어 답변을 모두 원하면 `.system("쉬운 영어로 답하고, 쉬운 한국어 답변도 추가하세요.")`처럼 필요한 지시를 함께 작성합니다.

### ③ 다음 요청에서 기본값이 유지되는지 확인하기

```java
String nextAnswer = chatClient
        .prompt()
        .user("Spring AI가 뭐야?")
        .call()
        .content();

System.out.println(nextAnswer);
```

앞선 `.system(...)`은 그 요청만 설정했으므로 ChatClient의 기본값은 바뀌지 않습니다.<br>
이번 요청에서는 다시 **“쉬운 영어로 답하세요.”**를 사용합니다.

| 요청 | 요청별 `.system(...)` | 모델에 전달되는 시스템 메시지 |
|---|---|---|
| 첫 번째 | 생략 | 쉬운 영어로 답하세요. |
| 두 번째 | 쉬운 한국어로 답하세요. | 쉬운 한국어로 답하세요. |
| 세 번째 | 생략 | 쉬운 영어로 답하세요. |

### 테스트. 세 요청에 들어간 시스템 메시지 확인하기

아래 테스트는 로컬 고정 응답 서버를 사용합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:02-00-first-chat:test --tests 'com.example.ailearning.l03prompts.SystemMessageDefaultsLocalModelTest'
```

> [!NOTE]
> **[🧪 실습 확인] 대역 서버가 받은 시스템 메시지 읽기**
>
> 콘솔에서 요청마다 `system` 메시지 하나와 `user` 메시지 하나를 확인합니다.<br>
> `system` 내용이 위 표의 순서를 따르면 두 번째 요청에서 바꾼 지시가 그 요청에만 적용된 것입니다.<br>
> 대역 서버는 지시와 관계없이 같은 답변을 반환하므로 전송된 메시지로 확인합니다.

## 5. 이전 대화를 보내지 않는 요청

[00단원 보충의 두 단계 대화 예제](00-llm-and-spring-ai/01-prompt-and-messages.md#단순-문장인-assistant-메시지를-chatclient에-전달하기)는 첫 질문·답변을 두 번째 프롬프트에 직접 넣었습니다.<br>
02단원의 `ask()`는 매 요청의 `message`만 전달합니다.<br>
두 구현에서 **이전 메시지를 넣는 코드가 있는지** 비교하세요.<br>
모델이 우연히 이름을 맞히는지는 기억 여부의 확실한 증거가 아닙니다.

### 테스트. 두 번째 모델 요청에 들어간 메시지 확인하기

[PromptMessagesLocalModelTest](../../labs/02-00-first-chat/src/test/java/com/example/ailearning/l03prompts/PromptMessagesLocalModelTest.java)의 `다음_요청에_이전_대화를_자동으로_포함하지_않는다` 테스트는 두 번째 모델 요청에 현재 질문만 들어갔는지 확인합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:02-00-first-chat:test --tests '*PromptMessagesLocalModelTest.다음_요청에_이전_대화를_자동으로_포함하지_않는다'
```

테스트에서 두 번째 모델 요청의 메시지가 한 개이고, 내용이 ‘제 이름이 무엇인가요?’인지 확인합니다.

### 직접 실행. 실제 모델로 같은 질문 보내기 (선택)

[루트 .env 설정](01-setup.md#4-실제-모델-연결을-위한-설정-준비)을 준비한 경우 다음 방법으로 질문을 보낼 수 있습니다.<br>
실행 중인 서버가 있다면 Ctrl+C로 종료합니다.<br>
3.3에서 추가한 system 줄이 남아 있다면 제거하고 원본 코드로 서버를 실행합니다.<br>
소스만 수정해도 이미 실행 중인 서버에 자동 반영되는 것은 아닙니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:02-00-first-chat:bootRun
```

다른 터미널에서 다음 두 요청을 차례로 보냅니다.

```bash
curl -sS http://127.0.0.1:8091/api/chat \
  -H 'Content-Type: text/plain; charset=UTF-8' \
  --data-raw '제 이름은 민수입니다.'

curl -sS http://127.0.0.1:8091/api/chat \
  -H 'Content-Type: text/plain; charset=UTF-8' \
  --data-raw '제 이름이 무엇인가요?'
```

[07단원 대화 메모리](07-chat-memory.md)에서는 이전 대화를 여러 HTTP 요청에 걸쳐 저장·조회하는 구성을 실습합니다.

## 6. 이번 실습에서 프롬프트와 코드의 책임

| 이번 서비스에서 확인할 요구 | 담당하는 위치 | 확인할 점 |
|---|---|---|
| 쉬운 한국어로 세 문장 이내 설명 | 추가한 system 지시 | 실제 응답을 비교. 문장 수를 코드로 검사한 것은 아님 |
| 공백 질문 거부 | 기존 Controller의 입력 검증 | system을 추가하거나 제거해도 입력 검증 코드는 그대로임 |
| 이전 대화 재전달 | 애플리케이션의 메시지 구성 코드 | 현재 ask()에는 없으며, 클라이언트 재사용만으로 추가되지 않음 |

system을 수정하는 작업과 Java의 입력 검증·메시지 저장 기능을 구현하는 작업을 구분하세요.

## 확인 질문

1. `ChatClient.Builder`를 생성자로 받는 이유는 무엇인가요?
2. user 메시지와 system 메시지는 각각 누구의 어떤 내용을 담나요?
3. system 메시지에 “가격을 틀리지 마라”라고 쓰면 가격 검증 코드가 필요 없을까요?
4. 같은 ChatClient 객체를 재사용하면 이전 질문도 기억하나요?
5. 기본 시스템 메시지가 있는 ChatClient에서 이번 요청에 `.system(...)`을 지정하면 어떻게 되나요? 다음 요청에서 생략하면 어떤 메시지를 사용하나요?

<details>
<summary>해설</summary>

1. 자동 설정이 준비한 Builder로 모델 연결이 구성된 ChatClient를 만들기 위해서입니다.
2. user는 사용자의 요청, system은 애플리케이션의 역할·응답 원칙 등을 담습니다.
3. 필요합니다.<br>
   프롬프트 지시는 정확성 보장이 아니므로 실제 데이터와 Java 검증 코드가 필요합니다.
4. 아닙니다.<br>
   ChatClient 재사용만으로 대화 기록이 저장·전달되지는 않습니다.
5. 이번 요청에서는 `.system(...)`의 메시지가 기본 메시지를 대체합니다.<br>
   ChatClient의 기본값 자체는 바뀌지 않으므로, 다음 요청에서 생략하면 기본 시스템 메시지를 사용합니다.

</details>

코드 네 줄을 설명하고 메시지 추가 실험과 기억 실험의 의미를 설명하면 이번 묶음을 마친 것입니다.

보충 읽기: [Chat Client API](https://docs.spring.io/spring-ai/reference/api/chatclient.html)의 프롬프트 구성과 Builder 부분.

[이전: 02](02-first-call.md) · [다음: 04. 구조화 응답](04-structured-output.md) · [학습 지도](../../README.md)
