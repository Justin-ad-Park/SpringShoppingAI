# 13. 작은 쇼핑 상담 Agent — 배운 개념 연결하기

**학습 목표** Spring AI로 고객의 조건을 읽고, 상품과 정책을 조회하고, 이전 대화를 다음 질문에 사용하는 흐름을 이해합니다. 모델이 고른 결과 중 Java가 무엇을 확인하는지 설명합니다.

> 배송비 포함 3만 원 이하 음료를 추천하고 미개봉 반품 기간도 알려줘.

상세 설명 · [8단원 본문](../book/08-complete-counsel.md)

선수 지식은 04~12단원의 구조화 응답·도구·실행 방식·메모리·검색·평가입니다.

## 개념 먼저 이해하기

위 질문에 답하려면 두 가지 정보를 찾아야 합니다.

| 고객이 알고 싶은 것 | 어디에서 확인할까요? |
|---|---|
| 배송비까지 3만 원 이하인 음료 | 상품 검색과 가격 계산 도구로 확인합니다. 기본 상담의 허브티 총액은 15,000원입니다. |
| 미개봉 반품 신청 기간 | 정책 검색으로 미개봉 반품 정책을 찾습니다. 예제에서 근거로 쓰는 문서의 ID는 `return-sealed`입니다. |

이 상담에서는 모델이 질문에서 조건을 읽고 필요한 도구를 고릅니다.<br>
애플리케이션은 조회 결과를 받아 예산과 정책 출처를 확인한 뒤 답변을 준비합니다.<br>
여러 기능의 역할을 나누어 한 요청을 처리하는 구성을 **오케스트레이션(orchestration)**이라고 부릅니다.

다음에 “예산을 4만 원으로 바꿔줘”라고 하면 앱은 이전 대화와 새 질문을 함께 보냅니다.<br>
모델은 이전에 요청한 상품 조건을 참고하면서 새 예산을 읽을 수 있습니다.

| 기능 | 담당 역할 | 기획에서 정할 내용 |
|---|---|---|
| 의도 분류(intent classification) | 모델이 요청의 목적과 조건을 해석 | 상품 추천·정책 안내 중 무엇을 처리할지 |
| 도구 선택과 정보 조회 | 모델이 필요한 조회를 요청하고 서비스가 실행 | 업무별로 사용할 수 있는 도구와 실제 데이터의 출처 |
| 결과 검증 | 코드가 실제 조회 사실과 예산·출처 조건을 확인 | 어떤 결과를 사용자에게 제공할 수 있는지 |
| 대화 연결 | 애플리케이션이 이전 질문·답변을 다음 요청에 전달 | 유지할 조건과 성공·실패 때 저장할 내용 |

전체 흐름은 조건 해석 → 필요한 정보 조회 → 결과 검증 → 답변과 대화 저장으로 구성합니다.<br>
그중 조회할 도구를 고르는 부분에 모델의 판단을 활용하므로, 고정 절차와 Agent를 결합한 Hybrid 방식입니다.

Spring AI는 모델 연결·도구 호출·대화 메시지 같은 구성 요소를 제공합니다.<br>
어떤 작업을 묶을지, 결과를 어떤 기준으로 확정할지는 서비스 설계의 책임입니다.<br>
이번 통합 실습의 범위는 상품 추천과 정책 안내이며, 주문 확정·결제 같은 변경 기능을 추가하려면 실행 도구와 사용자 확인 절차를 별도로 설계해야 합니다.

개념 참고: [Spring AI의 모델·도구를 결합한 처리 방식](https://docs.spring.io/spring-ai/reference/api/effective-agents.html).

## 용어와 앞 단원의 API 연결

| 용어·기능 | 쉬운 뜻 | 이번 구현과 연결 |
|---|---|---|
| 의도·조건 | 고객이 원하는 업무와 예산·카테고리 | `.entity(Intent.class)`로 받고 Java 검증 |
| 후보 선택 | 모델이 추천할 상품·근거의 ID를 고르는 일 | `CandidateEvidenceSelection` |
| 실제 조회 결과 | 이번 요청에서 도구가 반환한 데이터 | `CounselToolResults` |
| 출처 | 검색한 정책 원문과 그 식별값 | `PolicySearchResult`와 선택한 `sourceIds` |
| 검증된 상담 결과 | 조회 사실·예산 등 현재 검사 범위를 통과한 결과 | `Lesson03CounselResultVerifier`와 `CounselResult` |

`Intent`, `CounselResult`, 검증 상태는 **이 샘플이 정의한 자료형과 정책**입니다.<br>
Spring AI의 표준 Agent 상태나 필수 클래스가 아닙니다.<br>
Spring AI가 제공하는 것은 `ChatClient`, 구조화 변환, 도구 호출, `ChatMemory`, 임베딩·검색 등의 연결 기능입니다.

예를 들어 모델이 P01을 골랐더라도 이번 요청의 배송비 조회 기록에 P01이 없다면 Java는 그대로 채택하지 않습니다.<br>
조회 결과가 있어야 총액을 검사할 수 있습니다.<br>
반면 현재 검증이 “요청한 모든 항목에 답했다”까지 보장하지는 않습니다.<br>
[13-3](13-shopping-agent/03-verify.md)의 한계를 함께 읽습니다.

## 실습 안내

첫 로컬 테스트는 모델이 상품과 정책을 고르도록 응답을 준비합니다.<br>
앱이 조회한 상품의 총액과 정책 ID가 기준을 충족하면 `VERIFIED`를 반환합니다.<br>
이 상태가 뜻하는 범위는 [13-3](13-shopping-agent/03-verify.md)에서, 정책 안내가 빠지는 경우는 [13-9](13-shopping-agent/09-result-completeness.md)에서 확인합니다.

상품 데이터·검색·가격 계산과 `Intent`의 상담 조건을 [domain 패키지](../../labs/13-00-shopping-agent/src/main/java/com/example/ailearning/l13shopping/domain)에 모았습니다.<br>
모델 호출과 도구 연결 코드는 기존 단원 패키지에서 읽습니다.

먼저 04~12를 학습하고, 각 단원에서 배운 기능을 하나의 상담 흐름으로 연결합니다.<br>
명령은 모두 SpringShoppingAI 저장소 루트에서 실행합니다.<br>
이 단원의 상품 도구는 애플리케이션 내부에서 실행합니다.<br>
원격 도구를 사용하는 세 방식은 [11단원 MCP](11-mcp-workflow-agent.md)에서 독립적으로 실행합니다.


## 세 단계로 실행하기

| 단계 | 먼저 확인할 것 | 읽을 코드·테스트 |
|---|---|---|
| 1. 한 번의 상담 | 조건 추출 → 도구 조회 → 실제 사실 검증 | `Lesson02CounselWorkflow.processCounselRequest()`와 동기 상담 테스트. 이전 대화는 빈 목록으로 전달 |
| 2. 후속 대화 | 변경하지 않은 예산·카테고리 유지와 저장 시점 | 13-4의 `Lesson04CounselService`와 후속 질문 테스트 |
| 선택 3. 실행 제한 | 모델 요청 수·전체 대기 제한과 늦은 응답 처리 | 별도 [13-8](13-shopping-agent/08-execution-limits.md)의 구현·테스트 |

첫 단계는 아래 테스트 하나로 시작합니다.<br>
고정 HTTP 응답을 사용하므로 실제 API 키가 필요하지 않습니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:13-00-shopping-agent:test --tests 'com.example.ailearning.l13shopping.lesson04_conversation.Lesson04ShoppingAgentLocalModelTest.상담_흐름은_대화_저장이나_별도_실행기_없이_직접_호출할_수_있다'
```


## 작은 수업으로 나누어 읽기

처음에는 아래 순서로 하나씩 학습합니다.<br>
전체 코드를 한 번에 이해하거나 보조 코드를 직접 작성할 필요는 없습니다.

| 순서 | 소수업 | 완료 기준 |
|---|---|---|
| 1 | [통합하기 전에 책임 지도 그리기](13-shopping-agent/01-map.md) | 한 상담에서 구조화 응답·도구·메모리가 쓰이는 단계와 각 단계의 책임을 설명합니다. |
| 2 | [의도 추출과 허용 도구 선택](13-shopping-agent/02-intent.md) | 모델의 요청 해석과 도구 선택, Java가 허용 도구를 정하는 역할을 구분합니다. |
| 3 | [조회한 사실로 최종 결과 확인](13-shopping-agent/03-verify.md) | 금액과 ID를 대조하는 방법, `VERIFIED`가 확인하는 범위를 설명합니다. |
| 4 | [대화 저장과 통합 시나리오 관찰](13-shopping-agent/04-conversation.md) | 후속 질문의 메시지 구성과 실행 결과에 따른 메모리 저장 시점을 설명합니다. |

위 네 소수업은 이 단원의 기본 실습 모듈을 함께 사용합니다.<br>
표의 순서대로 개념과 실행 코드를 연결하세요.<br>
[공통 학습 방법](../learning-guide.md) · [전체 교육 계획](../curriculum.md)

## 선택 실습과 보충

### 복합 요청을 끝까지 처리하기

1. [13-9 누락 확인](13-shopping-agent/09-result-completeness.md)에서 기본 검증을 통과한 상담에 상품이나 정책이 빠졌는지 확인합니다.
2. [13-10 Workflow](13-shopping-agent/10-shopping-and-return.md)에서 두 업무에 필요한 정보를 확인합니다. 모델이 개봉 여부를 추출하지 못하면 Java가 다시 묻고, 정보가 충분하면 두 업무를 차례로 처리합니다.
3. [13-11 로컬 도구 Agent](13-shopping-agent/11-model-led-shopping-agent.md)에서 모델이 고객에게 무엇을 물을지, 어떤 도구를 쓸지 정하는 과정을 봅니다.
4. [13-12 MCP 도구 Agent](13-shopping-agent/12-mcp-shopping-agent.md)에서 13-11의 세 질문을 다시 실행하며, 선택된 도구가 `shopping-mcp`에서 실행되는 경로를 확인합니다.

### 실행 제한, 운영 설계, 의도 분류

[13-8 실행 제한과 추적](13-shopping-agent/08-execution-limits.md)은 별도 `13-08-limited-agent` 모듈에서 모델 요청 수·도구 상한·전체 대기 시간·실패 뒤 미저장을 검증합니다.<br>
기본 상담과 분리해 실행합니다.

[13-7 상담 예제를 상용 기능으로 확장할 때의 경계](13-shopping-agent/07-production-agent.md)는 현재 샘플의 보장 범위를 바탕으로 복합 요청 누락·최신 데이터·변경 작업·평가 기준을 설계하는 보충입니다.<br>
기본 실습에 별도 프레임워크나 주문 기능을 추가하지 않습니다.

[13-5 대분류·소분류로 상담 의도 분류하기](13-shopping-agent/05-intent-classification.md)는 대분류 10개·소분류 총 40개인 별도 실습입니다.<br>
고객이 원하는 일인 의도·처리에 필요한 정보·실제 업무 실행을 구분한 뒤 AWS 공식 예제의 의도 트리를 Spring AI로 구현합니다.<br>
전체 목록에서 대분류·소분류 조합을 한 번에 받고 코드 검증과 미확정 처리를 배웁니다.<br>
상용 사례와 품질 평가는 뒤에서 읽으며, 기본 상담 코드에 의존하지 않습니다.

[13-6 의도 분류 모델 품질 비교](13-shopping-agent/06-intent-quality-evaluation.md)는 13-5의 분류표·프롬프트를 재사용해 저비용 OpenAI 모델 세 가지를 같은 최대 5개 질문으로 비교하는 별도 Live 실습입니다.<br>
고정된 기대 결과와 일치한 비율을 출력하며, 기본 분류 실습과 실행 모듈을 분리합니다.

## 실행 코드와 테스트

[labs/13-00-shopping-agent의 실행 안내](../../labs/13-00-shopping-agent/README.md)를 확인합니다.<br>
이 단원의 기본 구현은 다음 명령으로 테스트·빌드·실행합니다.<br>
명령은 저장소 루트 기준입니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:13-00-shopping-agent:test --tests com.example.ailearning.l13shopping.lesson04_conversation.Lesson04ShoppingAgentLocalModelTest
./gradlew :Spring-AI-Agent-Learning:labs:13-00-shopping-agent:bootJar
./gradlew :Spring-AI-Agent-Learning:labs:13-00-shopping-agent:bootRun
```

로컬 테스트는 고정 응답으로 흐름과 검증·저장 정책을 재현합니다.<br>
실제 의도 해석·도구 선택·검색 품질은 실제 모델 평가로 확인합니다.<br>
`bootRun`은 시작 시 정책 임베딩과 상담 과정에서 외부 API를 사용할 수 있습니다.

## 확인 질문

1. 모델이 선택한 상품 ID를 Java가 다시 확인해야 하는 이유는 무엇인가요?
2. 검증된 ID·금액이 있다는 것과 사용자의 복합 요청을 모두 처리했다는 것은 같은가요?
3. 기본 상담에서 실행 제한까지 배우려면 어떤 실습으로 이동하나요?

<details>
<summary>해설</summary>

1. 모델이 만든 값만으로 실제 조회 여부와 현재 가격을 증명할 수 없기 때문입니다.<br>
   이번 도구 결과와 조건을 대조합니다.
2. 다릅니다.<br>
   유효한 상품만 답하고 함께 요청한 정책을 누락할 수 있습니다.<br>
   전체 요청의 완료를 판단하려면 필요한 결과 항목도 따로 확인해야 합니다.
3. 선택 보충 13-8의 독립 모듈로 이동합니다.<br>
   기본 상담은 일반 ChatClient와 동기 Workflow로 먼저 이해합니다.

</details>

## 참고 자료

- [Anthropic — Building effective agents](https://www.anthropic.com/research/building-effective-agents): 고정 흐름과 모델 선택의 구분, 단순한 구성에서 시작하는 설계 기준을 참고했습니다.
- [Microsoft — Spring AI for Beginners](https://github.com/microsoft/Spring-AI-for-Beginners): 개별 기능을 RAG·도구·MCP·Agent로 연결하는 공개 교육 과정의 학습 구성을 참고했습니다.<br>
  Azure 배포 코드를 옮긴 것은 아닙니다.
- [07~13단원 참고 자료 안내](../references.md#0713단원-보강에-사용한-교육-자료): 확인 범위와 버전 차이를 설명합니다.<br>
  13-5·6의 기존 출처는 각 소수업에서 확인합니다.

[이전: 12단원](12-evaluation.md) · [다음: 14단원 Jev](14-jev.md) · [전체 교육 계획](../curriculum.md)
