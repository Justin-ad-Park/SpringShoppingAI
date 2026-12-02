# 2. 메시지를 바꾸고 Java 값으로 받기

**학습 목표** Spring AI가 시스템 지시를 모델 입력에 적용하는 방식과 모델 응답을 Java 값으로 변환하는 방식을 구분합니다.

첫 단원의 질문은 `user` 메시지 한 개였습니다. 이번에는 같은 클라이언트로 세 번 요청해 시스템 지시가 영어 → 한국어 → 영어로 전송되는지 확인합니다. 그 뒤 “음료 15000원 이하”를 `category=음료`, `maxPrice=15000`인 Java 값으로 받습니다.

## 기본 지시와 이번 요청의 지시

질문을 그대로 두고 답변 언어만 바꾸려면 시스템 메시지를 지정합니다.<br>
예를 들어 평소에는 쉬운 영어로 안내하고 이번 문의만 한국어로 안내할 수 있습니다.<br>
`.defaultSystem(...)`은 클라이언트의 기본 지시를 정하고, `.system(...)`은 이번 모델 요청에 보낼 지시를 정합니다.

### 테스트. 모델에 보낸 지시 확인하기

```bash
./gradlew :Spring-AI-Agent-Learning:labs:02-00-first-chat:test --tests '*SystemMessageDefaultsLocalModelTest' --tests '*PromptMessagesLocalModelTest'
```

[기본 지시 테스트](../../labs/02-00-first-chat/src/test/java/com/example/ailearning/l03prompts/SystemMessageDefaultsLocalModelTest.java)에서 응답 문장과 모델에 전송된 `system` 메시지를 따로 봅니다. 응답은 고정입니다. 영어 지시가 설정된 클라이언트로 두 번째 요청에만 `.system(...)`을 지정하면, 두 번째 요청에는 한국어 지시가 들어가고 세 번째는 다시 영어 지시를 받습니다. 전체 예제는 [ChatClient와 프롬프트](../lessons/03-chatclient-and-prompts.md)에 있습니다.

시스템 지시는 답변 방식, 사용자 메시지는 이번 요청의 내용을 전달합니다. 앞 질문이 자동으로 포함되는지도 [메시지 테스트](../../labs/02-00-first-chat/src/test/java/com/example/ailearning/l03prompts/PromptMessagesLocalModelTest.java)에서 확인할 수 있습니다. 이전 요청의 메시지를 애플리케이션이 어떻게 넣는지는 5단원에서 봅니다.

## Java record로 변환되는 순간

`record`는 관련 값들을 필드로 묶어 전달하는 Java 타입입니다. [SearchConditionExtractor](../../labs/04-00-structured-output/src/main/java/com/example/ailearning/l04structured/SearchConditionExtractor.java)의 두 메서드는 상품 검색 조건을 추출하라는 같은 지시를 씁니다. `.content()`는 응답 문자열을 읽고, `.entity(ProductSearchCondition.class)`는 응답 형식을 모델에 알려 준 뒤 JSON과 같은 구조화 응답을 record로 변환합니다. 로컬 테스트는 모델에게 전달된 메시지에 예상 필드 이름이 있고 최종 HTTP 응답의 값이 `음료`, `15000`인지 확인합니다.

아래는 그 메서드에서 모델 요청과 변환이 연결되는 부분입니다. 변환이 성공하면 별도의 `searchCondition.validate()`가 카테고리와 가격을 검사합니다.

```java
searchCondition = chatClient
        .prompt()
        .system(SEARCH_CONDITION_EXTRACTION_SYSTEM_MESSAGE)
        .user(question)
        .call()
        .entity(ProductSearchCondition.class);
```

이 예제에서 15,000원은 상품 한 개의 가격 상한입니다. 4단원의 총예산은 배송비까지 포함합니다.

### 테스트. Java 값과 검증 결과 확인하기

```bash
./gradlew :Spring-AI-Agent-Learning:labs:04-00-structured-output:test --tests '*StructuredOutputLocalModelTest'
```

| 입력이나 모델 응답 | 먼저 멈추는 곳 | 확인할 HTTP 상태 |
|---|---|---:|
| 고객이 공백 질문을 보냄 | Spring MVC 입력 검증 | 400 |
| 모델이 일반 문장을 보냄 | Service의 `.entity()` 변환과 예외 처리 | 500 |
| 모델이 음수 가격을 JSON에 넣음 | record의 값 검증 | 422 |

[로컬 검증 코드](../../labs/04-00-structured-output/src/test/java/com/example/ailearning/l04structured/StructuredOutputLocalModelTest.java)에서 같은 애플리케이션의 세 경로를 확인합니다. [응답 구조와 값 검증](../lessons/04-structured-output.md) · [메시지 역할 상세](../lessons/00-llm-and-spring-ai/01-prompt-and-messages.md) · [실습 README](../../labs/04-00-structured-output/README.md)

[이전 단원](01-first-model-request.md) · [목차](../curriculum.md) · [다음 단원: 상품 도구를 실행하기](03-product-tools.md)
