# 11-6. 같은 요청으로 세 방식 비교하기

**학습 목표** 같은 MCP 도구를 쓰는 Workflow·Agent·Hybrid에서 선택과 검증의 책임이 어떻게 달라지고, 실제 호출 기록으로 그 차이를 어디까지 확인할 수 있는지 설명합니다.

선택 읽기 · [원격 도구로 옮기기](../../curriculum.md#원격-도구로-옮기기)

1만 5천 원 이하 음료를 종류별로 한 개씩 담고, 배송비를 포함한 금액을 묻는 사례입니다.<br>
세 방식 모두 MCP에서 25,400원을 계산할 수 있습니다. 아래에서는 **다음 도구에 넘긴 인자**, **모델에게 돌려준 결과**, **고객에게 표시한 답변**을 봅니다.

| 항목 | Workflow | Agent | Hybrid |
|---|---|---|---|
| 검색 조건 | 모델 추출 후 Java 사용 | 모델이 호출 인자 구성 | 추출·검증한 값으로 Java가 고정 |
| 도구 순서 | Java 코드 | 모델 선택 | 모델 선택, 실행 전 Java 검사 |
| 검색 결과 전체 계산 | Java가 ID 목록 전달 | 프롬프트로 요청 | Java가 ID 목록 검사 |
| 최종 금액 표시 | MCP 결과로 Java 작성 | 모델 답변 | MCP 결과로 Java 작성 |
| 총예산 검사 | Java | 모델 지시 | Java |

세 방식 중 누가 **도구 호출을 시작하는지**는 서비스에서 확인할 수 있습니다.<br>
Workflow는 `executeTool(...)`을 직접 호출하고, Agent와 Hybrid는 `createToolCallbacks()`로 만든 콜백을 모델 요청에 등록합니다.<br>
Hybrid에선 같은 콜백을 쓰되, MCP에 보내기 전에 Java가 검색 조건을 확정하고 계산에 전달할 상품 ID를 검사합니다.<br>
세 방식 모두 실제 원격 실행과 결과 기록은 [MCP 도구 실행 코드(McpToolExecutor)](../../../labs/11-00-mcp-workflow-agent/src/main/java/com/example/ailearning/l11mcp/tools/McpToolExecutor.java)의 기록용 콜백을 거칩니다.

## 기록에서 확인하기

세 API의 `toolCalls`는 실제 성공한 MCP 호출의 이름·전송 인자·결과입니다.<br>
예상 순서를 출력한 문자열이 아닙니다.<br>
실패하거나 상한에서 차단된 호출은 성공 기록에 포함되지 않습니다.<br>
기본 상품에서는 검색 결과의 P004·P005가 계산 인자의 `additionalProductIds`에 모두 들어가는지 확인합니다.

## 테스트: 세 방식의 호출 비교하기

아래 세 테스트는 음료 검색과 배송비 포함 금액이라는 같은 상황에서 각 방식의 동작을 확인합니다.<br>
로컬 사례마다 질문 문구와 고정 모델 응답이 다릅니다.<br>
묶음 명령을 실행한 뒤, 아래 표의 호출 인자·모델 입력·고객 답변을 나란히 확인합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:11-00-mcp-workflow-agent:test \
  --tests '*Lesson03McpWorkflowLocalModelTest.Workflow는_검색된_두_상품의_ID를_모두_계산에_전달한다' \
  --tests '*Lesson04McpAgentLocalModelTest.Agent가_선택한_원격_도구의_결과가_다음_모델_입력에_포함된다' \
  --tests '*Lesson05McpHybridLocalModelTest.Hybrid는_검색_조건을_고정하고_잘못된_답변_대신_실제_총액을_사용한다'
```

| 방식 | 테스트 메서드 | 검증문에서 볼 값 |
|---|---|---|
| Workflow | [로컬 테스트(Lesson03McpWorkflowLocalModelTest)](../../../labs/11-00-mcp-workflow-agent/src/test/java/com/example/ailearning/l11mcp/lesson03_workflow/Lesson03McpWorkflowLocalModelTest.java)의 `Workflow는_검색된_두_상품의_ID를_모두_계산에_전달한다` | 두 번째 `toolCalls`의 `additionalProductIds`가 `["P004","P005"]`입니다. |
| Agent | [로컬 테스트(Lesson04McpAgentLocalModelTest)](../../../labs/11-00-mcp-workflow-agent/src/test/java/com/example/ailearning/l11mcp/lesson04_agent/Lesson04McpAgentLocalModelTest.java)의 `Agent가_선택한_원격_도구의_결과가_다음_모델_입력에_포함된다` | 마지막 모델 요청의 `messages`에 도구 결과 `25400`이 들어갑니다. |
| Hybrid | [로컬 테스트(Lesson05McpHybridLocalModelTest)](../../../labs/11-00-mcp-workflow-agent/src/test/java/com/example/ailearning/l11mcp/lesson05_hybrid/Lesson05McpHybridLocalModelTest.java)의 `Hybrid는_검색_조건을_고정하고_잘못된_답변_대신_실제_총액을_사용한다` | 전송한 검색 인자의 `maxPrice`는 `15000`, 최종 `answer`의 금액은 `25400`입니다. |

세 로컬 테스트는 [11-2의 MCP 테스트 서버 시작·연결·종료 과정](02-direct-call.md#mcp-테스트-서버는-언제-시작하고-종료할까)을 공유합니다.

### 테스트: 입력이 없거나 도구가 실패하는 경우

```bash
./gradlew :Spring-AI-Agent-Learning:labs:11-00-mcp-workflow-agent:test --tests '*LocalModelTest' --tests '*UnitTest'
```

| 로컬 테스트 상황 | 확인하는 동작 |
|---|---|
| SearchConditionsUnitTest의 가격·카테고리 경계 검증 | Spring·모델·MCP 없이 객체 규칙 확인 |
| 모델 없이 배송 정책 조회 | 실제 MCP 연결, 모델 요청 0회 |
| 일부 상품만 계산 | 실행 전 거부 |
| 총예산 20,000원 | OVER_BUDGET |
| Workflow의 정보 부족·검색 결과 없음 | 필요한 조건이 없으면 검색을, 빈 검색 결과면 계산 호출을 생략 |
| Hybrid의 빈 검색 결과 | 이후 모델이 계산을 생략하거나 빈 장바구니를 계산해도 `NO_RESULTS`. 0원 구매 성공으로 표시하지 않음 |
| 인사·무한 검색 요청 | 도구 생략·호출 상한 |
| 계산 생략·MCP 도구 실패·공백 질문 | UNVERIFIED·도구 오류 전파·입력 거부 |

## 실제 OpenAI 테스트

루트 `.env` 설정을 준비한 뒤 아래 세 클래스를 실행합니다.<br>
세 Live 테스트는 공통으로 정의한 질문을 실제 OpenAI에 보냅니다.

[Workflow Live 테스트(Lesson03McpWorkflowOpenAiLiveTest)](../../../labs/11-00-mcp-workflow-agent/src/test/java/com/example/ailearning/l11mcp/lesson03_workflow/Lesson03McpWorkflowOpenAiLiveTest.java) · [Agent Live 테스트(Lesson04McpAgentOpenAiLiveTest)](../../../labs/11-00-mcp-workflow-agent/src/test/java/com/example/ailearning/l11mcp/lesson04_agent/Lesson04McpAgentOpenAiLiveTest.java) · [Hybrid Live 테스트(Lesson05McpHybridOpenAiLiveTest)](../../../labs/11-00-mcp-workflow-agent/src/test/java/com/example/ailearning/l11mcp/lesson05_hybrid/Lesson05McpHybridOpenAiLiveTest.java)

```bash
./gradlew :Spring-AI-Agent-Learning:labs:11-00-mcp-workflow-agent:test \
  --tests '*Lesson03McpWorkflowOpenAiLiveTest' \
  --tests '*Lesson04McpAgentOpenAiLiveTest' \
  --tests '*Lesson05McpHybridOpenAiLiveTest'
```

실제 모델 선택은 비결정적이므로 테스트가 실패하면 출력의 도구 인자와 결과부터 확인합니다.<br>
Agent는 마지막 호출을 계산 도구로 가정하지 않고, `simulateCartPricing` 호출 기록 중 기대 총액이 있는지 검사합니다.<br>
금액 assertions는 고정된 서버 상품·배송 정책 기준입니다.<br>
전체 `test`에도 Live가 포함되므로 로컬 검증은 반드시 클래스 필터를 사용합니다.

## 실패와 제한

도구 호출은 요청당 `learning.mcp.max-tool-calls`(기본 6회)로 제한합니다.<br>
MCP 요청 한 번은 3초, 모델 요청 한 번은 15초의 대기 제한이 있습니다.<br>
이 제한은 전체 요청의 절대 마감이나 외부 서버 작업의 취소 보장을 뜻하지 않습니다.<br>
검증 거부·호출 상한·연결 실패는 이 실습의 기본 Spring 오류 처리로 HTTP 500이 됩니다.<br>
상세 오류 처리 확장은 다음 평가·운영 단원에서 다룹니다.<br>
클라이언트 초기화 중 서버가 없으면 애플리케이션 시작이 실패할 수도 있습니다.<br>
주소·8082 포트와 서버 실행 여부를 먼저 확인하세요.

## 확인 질문

MCP에 연결했다는 사실만으로 Agent라고 할 수 있을까요?

<details><summary>해설</summary>
아닙니다.<br>
MCP는 연결 방식입니다.<br>
어떤 도구를 다음에 사용할지 모델이 판단하는지 실행 코드를 봐야 합니다.
</details>


[11단원 목차](../11-mcp-workflow-agent.md)
