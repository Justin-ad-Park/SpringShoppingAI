# 11. MCP 도구를 사용하는 Workflow·Agent·Hybrid

**학습 목표** Spring AI에서 같은 MCP 도구를 Java가 지정하는 경우와 모델이 선택하는 경우를 구분합니다. 선택한 도구가 어디에서 실행되고, Hybrid에서 Java가 무엇을 검사하는지 설명합니다.

> 1만 5천 원 이하인 음료를 찾고 있어요. 쇼핑몰에서 묶음 배송하는 상품을 종류별로 하나씩 모두 사면 배송비까지 얼마인가요? 총예산은 3만 원이에요.

이 질문에 답하려면 음료를 검색하고, 찾은 상품을 모두 담았을 때의 금액을 계산해야 합니다.<br>
기본 데이터에서는 허브티 P004(9,900원)와 드립 커피 P005(12,500원)에 배송비 3,000원을 더해 **25,400원**입니다.<br>
세 방식에서 비교할 것은 검색과 계산을 **누가 요청하는지**, **누가 금액을 확인하는지**입니다.

선택 읽기 · [원격 도구로 옮기기](../curriculum.md#원격-도구로-옮기기)

선수 지식은 04단원의 구조화 응답, 05단원의 도구 호출과 06단원의 세 실행 방식입니다.

## 개념 먼저 이해하기

**MCP(Model Context Protocol)**는 애플리케이션이 외부의 도구와 자료를 정해진 형식으로 발견하고 사용할 수 있게 하는 통신 규약입니다.<br>
어떤 도구가 있는지, 어떤 입력이 필요한지, 실행 결과가 무엇인지를 공통된 약속으로 주고받습니다.

05단원의 도구가 상담 애플리케이션 안의 상품 기능이었다면, 이번에는 별도 프로그램인 쇼핑 서비스의 기능을 연결합니다.<br>
Spring AI는 도구를 제공하는 쪽과 사용하는 쪽 모두를 만들 수 있도록 지원합니다.

| 용어 | 쉬운 설명 | 이 서비스에서의 역할 |
|---|---|---|
| 통신 규약(protocol) | 프로그램끼리 요청과 결과를 주고받는 약속 | 도구 목록·입력 형식·실행 결과 표현 |
| MCP 서버 | 도구와 자료를 제공하는 프로그램 | 상품 검색과 배송비 계산 기능 제공 |
| MCP 클라이언트 | 서버의 기능을 조회하고 호출하는 부분 | 상담 애플리케이션에서 쇼핑 도구 사용 |
| 호스트(host) | 클라이언트와 모델·화면 등을 포함하는 애플리케이션 | 이번 실습의 상담 애플리케이션 |
| 도구 스키마 | 도구 이름·설명·입력 형식의 정의 | 검색에 필요한 입력 안내 |
| 전송 방식(transport) | MCP 메시지를 실제로 전달하는 통신 방식 | 이 예제의 Streamable HTTP |

```mermaid
sequenceDiagram
    participant App as 상담 서비스의 MCP 클라이언트
    participant Server as 쇼핑 MCP 서버
    participant Service as 상품·배송비 업무 기능
    App->>Server: 사용할 수 있는 도구 목록 요청
    Server-->>App: 도구 이름·설명·입력 형식
    App->>Server: 선택한 도구와 입력값으로 실행 요청
    Server->>Service: 실제 업무 기능 실행
    Service-->>Server: 조회·계산 결과
    Server-->>App: 도구 결과 전달
```

MCP는 **기능을 연결하는 약속**이고, Workflow·Agent는 **다음 행동을 정하는 방식**입니다.<br>
MCP로 연결한 같은 도구를 고정 절차에서도, 모델이 선택하는 방식에서도 사용할 수 있습니다.<br>
실제 도구 실행은 서버의 업무 기능이 담당합니다.

기획할 때는 상담 서비스가 사용할 도구의 범위와 필요한 입력, 결과를 확인하면 무엇을 완료로 볼지를 정합니다.<br>
이 단원에서는 상품을 검색하고 배송비 포함 총액을 계산하며, 실제 장바구니를 변경하는 작업은 수행하지 않습니다.

개념 참고: [Spring AI의 MCP 설명](https://docs.spring.io/spring-ai/reference/api/mcp/mcp-overview.html).

## 실습 안내

먼저 앱을 MCP 서버에 연결해 도구 목록과 배송 정책을 조회합니다.<br>
이후 같은 서버의 검색·계산 도구를 Workflow, Agent, Hybrid에 연결합니다.<br>
계산 도구 `simulateCartPricing`는 06단원처럼 상품별 배송비를 구하는 대신 장바구니 전체의 배송비를 계산합니다. 데모 장바구니는 빈 상태에서 시작하며, 계산한 뒤에도 실제 장바구니는 바뀌지 않습니다.

| 번호 | 부주제 | 완료 기준 |
|---|---|---|
| 11-1 | [MCP는 무엇을 연결할까?](11-mcp-workflow-agent/01-connection.md) | MCP 요청을 전달하는 클라이언트와 도구를 실행하는 서버의 역할을 구분합니다. |
| 11-2 | [모델 없이 MCP 도구 호출](11-mcp-workflow-agent/02-direct-call.md) | MCP 도구 목록 조회와 애플리케이션의 직접 호출이 각각 반환하는 정보를 구분합니다. |
| 11-2 보충 | [제공되는 Provider로 MCP 도구를 모델에 연결](11-mcp-workflow-agent/02-provider-model.md) | 모델이 고른 도구를 Spring AI가 원격으로 호출하는 최소 구성을 설명합니다. |
| 11-3 | [Workflow: Java가 순서를 정하기](11-mcp-workflow-agent/03-workflow.md) | 모델의 조건 해석과 Java가 정하는 MCP 도구 호출 순서·인자를 구분합니다. |
| 11-4 | [Agent: 모델이 도구 선택하기](11-mcp-workflow-agent/04-agent.md) | 도구 설명을 본 모델의 선택이 Spring AI의 원격 도구 실행으로 이어지는 경로를 설명합니다. |
| 11-5 | [Hybrid: Java의 검증 결합](11-mcp-workflow-agent/05-hybrid.md) | 모델의 MCP 도구 선택과 Java의 입력·결과 검증을 구분합니다. |
| 11-6 | [같은 요청으로 비교하고 테스트하기](11-mcp-workflow-agent/06-compare.md) | 실제 호출 기록으로 세 방식의 선택과 검증 범위를 설명합니다. |
| 11-7 (선택) | [원격 도구의 권한과 실패 처리](11-mcp-workflow-agent/07-production-mcp.md) | 도구 발견·실행·업무 완료와 서비스의 권한·재실행 기준을 구분합니다. |

## 실행 코드와 테스트

실행 모듈은 [labs/11-00-mcp-workflow-agent](../../labs/11-00-mcp-workflow-agent/README.md)입니다.<br>
처음에는 [11-2의 배송 정책 조회 테스트](11-mcp-workflow-agent/02-direct-call.md#테스트-모델-없이-배송-정책-조회하기)로 연결을 확인합니다.<br>
로컬 테스트는 MCP 서버를 자동으로 실행하고 모델 응답은 고정합니다.<br>
직접 요청을 보내려면 [11-1에서 두 앱을 실행](11-mcp-workflow-agent/01-connection.md#직접-실행-두-애플리케이션-시작하기)합니다. 빌드 명령은 실행 모듈 README를 참고하세요.

## 확인 질문

1. MCP 도구를 쓰면 다음 행동의 순서는 항상 모델이 정하나요?
2. 모델이 도구를 선택한 뒤 실제로 원격 호출을 보내는 주체는 누구인가요?
3. 서버 도구 목록을 정상 조회했다면 배송비 계산까지 성공한 것인가요?

<details>
<summary>해설</summary>

1. 아닙니다.<br>
   Workflow에서는 Java가 정하고 Agent에서는 모델이 선택합니다.<br>
   MCP는 둘 모두에서 사용할 수 있는 연결 규약입니다.
2. 애플리케이션의 Spring AI 콜백과 MCP 클라이언트가 서버에 전달하고 서버의 업무 코드가 실행합니다.
3. 아닙니다.<br>
   도구 발견과 실행은 별개입니다.<br>
   실제 호출의 응답·오류와 계산 결과의 업무 조건까지 확인해야 합니다.

</details>

## 참고 자료

- [MCP Architecture](https://modelcontextprotocol.io/docs/learn/architecture): 호스트·클라이언트·서버 구분의 기준입니다.<br>
  프로토콜 문서의 최신 확장 전체를 이번 구현이 제공한다는 뜻은 아닙니다.
- [Dan Vega — Build AI-Powered Apps with MCP Clients in Spring AI](https://www.youtube.com/watch?v=TSFkdlreRMQ): 공개 강의 소개에서 원격 서버와 Spring AI 클라이언트를 연결하는 구성을 확인했습니다.<br>
  영상 본문 전체는 확인하지 못했습니다.
- [07~13단원 참고 자료 안내](../references.md#0713단원-보강에-사용한-교육-자료)

[이전: 10단원 RAG](10-rag.md) · [다음: 12단원 평가와 운영](12-evaluation.md) · [전체 교육 계획](../curriculum.md)
