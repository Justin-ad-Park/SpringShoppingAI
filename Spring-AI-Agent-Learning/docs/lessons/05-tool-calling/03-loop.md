# 05-3. 도구 결과가 모델로 돌아가는 과정

**학습 목표** Spring AI가 도구 요청을 받은 뒤 실행 결과를 다시 모델에 보내는 방식과, 한 사용자 질문에서 모델 요청이 여러 번 생기는 이유를 설명합니다.

“15000원 이하 음료 찾아줘” 한 건에서 첫 모델 응답은 상품 검색 도구를 요청합니다. Java가 조회를 끝내면 다음 모델 요청에 조회 결과와 호출 ID가 함께 들어갑니다.

상세 설명 · [3단원 본문](../../book/03-product-tools.md)

**실행 코드·설정·테스트:** [labs/05-00-tool-calling](../../../labs/05-00-tool-calling/README.md).<br>
저장소 루트에서 해당 README의 명령으로 실행합니다.

**코드 읽기 안내:** 도구 등록은 호출 강제가 아닙니다.<br>
모델이 바로 답한 실행과 도구를 요청한 실행을 비교합니다.

## 한 번의 사용자 요청에서 생기는 일

```mermaid
sequenceDiagram
    actor User as 사용자
    participant App as Java ToolChatService
    participant AI as Spring AI ChatClient
    participant Model as 외부 모델
    participant Tool as Java ShoppingTools
    User->>App: 15000원 이하 음료 찾아줘
    App->>AI: 질문과 tools 등록
    AI->>Model: 메시지와 도구 설명
    Model-->>AI: searchProducts 호출 요청과 인자
    AI->>Tool: searchProducts 실행
    Tool-->>AI: 실제 카탈로그 조회 결과
    AI->>Model: tool 역할 메시지로 결과 전달
    Model-->>AI: 사용자에게 보낼 최종 답변
    AI-->>App: 답변 문자열
    App-->>User: HTTP 응답
```

이 그림은 **모델이 검색 도구를 한 번 선택한 경우**입니다.<br>
인사는 도구 없이 끝날 수 있고 배송비 질문은 추가 호출이 생길 수 있습니다.<br>
Spring AI 2.1.0의 도구 루프가 이 반복을 처리합니다.

지금은 사용법을 익히고 Advisor 구조는 08단원에서 배웁니다.<br>
최상위 `.call().content()` 한 번에도 실제 모델 요청은 여러 번 발생할 수 있습니다.

## 읽는 순서와 실행

폴더 `labs/05-00-tool-calling`, 패키지 `com.example.ailearning.l05tools`를 열어보세요.<br>
Product → ProductPriceDetail → ProductCatalog → ShoppingTools → ToolChatService → [ToolController](../../../labs/05-00-tool-calling/src/main/java/com/example/ailearning/l05tools/ToolController.java) 순서입니다.

명령은 모두 저장소 루트에서 실행합니다.<br>
`bootRun` 전에는 [01단원 루트 .env 설정](../01-setup.md#4-실제-모델-연결을-위한-설정-준비)를 설정하고 도구 호출을 지원하는 Chat 모델을 선택합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:05-00-tool-calling:test --tests com.example.ailearning.l05tools.ToolCallingLocalModelTest
./gradlew :Spring-AI-Agent-Learning:labs:05-00-tool-calling:bootRun
```

먼저 모델 없는 Java 호출입니다.

```bash
curl --get http://127.0.0.1:8095/api/tools/direct \
  --data-urlencode 'category=음료' --data-urlencode 'maxPrice=15000'
curl http://127.0.0.1:8095/api/tools/shipping/P02
```

각각 P01만 포함한 상품 목록, P02의 `shippingFee=3000`, `total=31000`을 기대합니다.<br>
그다음 모델이 도구를 선택하도록 요청합니다.

```bash
curl -i http://127.0.0.1:8095/api/tools/chat \
  -H 'Content-Type: text/plain; charset=UTF-8' \
  --data-raw '15000원 이하 음료를 찾아줘.'
```

실제 자연어 문장은 고정되지 않습니다.<br>
검색 결과에 허브티가 있는지 확인하세요.
종료는 Ctrl+C입니다.<br>
실제 모델 호출 비용이 발생할 수 있습니다.<br>
로컬 테스트는 실제 키 없이 고정 응답 서버를 사용합니다.

## 실험: 누가 결정하는가?

| 바꿀 것 | 관찰할 것 |
|---|---|
| 질문을 “안녕”으로 변경 | 도구 없이 답할 수 있음 |
| 질문 뒤에 “허브티의 배송비 포함 가격도 알려줘.” 추가 | 답변에서 상품 가격과 배송비가 구분되는지 확인. 실제 호출은 05-4의 기록에서 확인 |
| 서비스에서 `.tools(shoppingTools)` 줄 제거 | 프롬프트에 조회 지시가 있어도 실제 Java 도구는 실행할 수 없음 |
| Java 배송비 기준 변경 | 모델 프롬프트 수정 없이 계산 결과가 달라짐. 실험 후 원복 |

현재 `/api/tools/chat`은 답변 문자열만 반환합니다.<br>
답변만 보고 도구 선택이나 모델 요청 횟수를 확정할 수는 없습니다.

> [!NOTE]
> **[🧪 실습 확인] 도구 결과를 보낸 두 번째 모델 요청**
>
> 로컬 테스트의 `모델이_요청한_도구를_실행하고_결과를_다시_전달한다`에서 `MODEL.chat().getRequests()`를 확인합니다.<br>
> 검색 도구를 실행한 흐름에서는 모델 요청이 두 건이고, 두 번째 요청에 도구 결과가 들어갑니다.<br>
> 인사에 바로 답하도록 고정한 흐름에서는 요청이 한 건입니다.

실제 모델이 요청한 도구의 실행은 [05-4의 Spy 로그](04-spy-and-inorder.md#실행)에서 이름·인자·순서로 확인합니다.<br>
06단원의 HTTP 응답에서는 최종 문장과 후보를 비교하고, 실제 카탈로그 호출 기록은 [06단원 Live 테스트 안내](../../../labs/06-00-workflow-agent/README.md#실제-모델-연결)의 콘솔 로그로 확인합니다.<br>
모델 HTTP 요청 수는 고정 응답 테스트 서버의 요청 기록으로 확인하며, 카탈로그 호출 횟수와 구분합니다.<br>
코드를 바꾸는 실험은 서버를 종료한 뒤 다시 시작하고, 실험 후 원복한 코드로도 재시작합니다.

[ToolCallingLocalModelTest](../../../labs/05-00-tool-calling/src/test/java/com/example/ailearning/l05tools/ToolCallingLocalModelTest.java)는 HTTP 직접 조회 시 모델 요청 0회, 도구 선택 시 결과 재전달, 배송비 근거, 도구 없는 답변과 입력 거부를 확인합니다.<br>
외부 API만 고정 서버로 바꾸고 실제 Spring AI가 콜백을 실행합니다.<br>
가짜 모델은 언어를 이해하지 않습니다.<br>
실제 모델의 도구 선택 품질을 입증하는 테스트는 아닙니다.<br>
잘못된 인자·존재하지 않는 상품은 Java가 거부합니다.<br>
이 입문 실습은 외부 오류의 상세 업무 응답 변환을 추가하지 않아 일반 500으로 보일 수 있습니다.

## 선택: 실제 도구 호출 기록 검증하기

[05-4. Spy로 실제 도구 호출 순서와 인자 검증하기](04-spy-and-inorder.md)에서 `@MockitoSpyBean`의 준비 조건, `InOrder`·`toolCallOrder`의 역할, 인사할 때의 도구 미사용 검증을 설명합니다.<br>
`verify()`는 도구를 다시 실행하는 코드가 아니라 질문 처리 후 남은 호출 기록을 검사하는 코드입니다.

## 확인 질문

1. 모델이 Java 메서드를 직접 실행하나요?
2. calculateShipping에 상품 가격 대신 상품 ID만 받는 이유는 무엇인가요?
3. 도구 설명만 프롬프트에 쓰고 `.tools()`는 생략해도 실행될까요?
4. 검색 도구를 한 번 사용한 그림에서 외부 모델 요청이 두 번 필요한 이유는 무엇인가요?

<details>
<summary>해설</summary>

1. 아닙니다.<br>
   모델은 도구 이름과 인자를 담은 호출 요청을 생성하고, 애플리케이션의 Spring AI가 Java 메서드를 실행합니다.
2. 애플리케이션이 상품 ID로 신뢰할 수 있는 카탈로그 가격을 조회해 계산하도록 하기 위해서입니다.
3. 아닙니다.<br>
   도구 설명만으로는 Java 메서드를 실행할 수 없으며 `.tools()`로 실행할 도구를 등록해야 합니다.
4. 첫 요청에서 모델이 검색 도구 호출을 요구하고, 도구를 실행한 뒤 두 번째 요청으로 검색 결과를 전달해 최종 답변을 받기 때문입니다.

</details>

직접 호출과 도구 루프의 차이를 시퀀스로 설명할 수 있으면 완료입니다.

보충: [공식 Tool Calling](https://docs.spring.io/spring-ai/reference/api/tools.html)의 정의·Quick Start.

[이전](02-tools.md) · [다음: 선택 보충](04-spy-and-inorder.md) · [단원 목차](../05-tool-calling.md) · [학습 방법](../../learning-guide.md)
