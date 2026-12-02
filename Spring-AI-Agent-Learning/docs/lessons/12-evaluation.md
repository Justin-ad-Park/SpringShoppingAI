# 12. 평가와 운영 기초: 좋아졌는지 어떻게 확인할까?

**학습 목표** 답변이 정책에 맞는지 Java 검사와 Spring AI의 평가 기능으로 확인하는 방법을 이해합니다. 모델 호출에 걸린 시간, 실패 여부, 토큰 사용량을 어디에서 확인하는지 설명합니다.

> 미개봉 상품은 언제까지 반품할 수 있나요?

정책에는 상품을 받은 날부터 7일 이내라고 되어 있습니다. 모델이 “30일”이라고 답했다면 어디에서 확인할까요? 맞는 답을 얻었더라도 모델 호출에 걸린 시간과 토큰 사용량은 어떻게 알 수 있을까요?

상세 설명 · [7단원 본문](../book/07-grounded-answers.md)

선수 지식은 10단원의 RAG, HTTP 오류와 Java 예외입니다.

## 개념 먼저 이해하기

미개봉 반품 질문에 1초 만에 “수령 후 30일 이내”라고 답했다고 가정해 봅시다.<br>
같은 요청을 보더라도 무엇을 확인하려는지에 따라 살펴볼 값이 달라집니다.

| 무엇을 확인할까요? | 어디를 볼까요? |
|---|---|
| **평가(Evaluation)** · 답변이 정책에 맞을까요? | 답변의 30일을 정책의 7일과 비교합니다. 사람이 기준을 정하고 Java 검사나 평가 모델로 확인할 수 있습니다. [12-1 Java 검사](12-evaluation/01-cases.md) · [12-2 모델 평가](12-evaluation/02-model-judge.md) |
| **관측(Observability)** · 서비스가 어떻게 동작했을까요? | 호출 시간 1초처럼 실행 중 남긴 값을 봅니다. 몇 번 모델을 호출했는지, 몇 토큰을 썼는지도 확인할 수 있습니다. [12-3 토큰 사용량](12-evaluation/03-usage.md) · [12-4 호출 지표](12-evaluation/04-actuator.md) |

| 용어 | 쉬운 설명 | 확인할 질문 |
|---|---|---|
| 평가 사례 | 입력과 기대하는 결과를 함께 정한 예 | 근거가 없을 때 답변을 보류하는가? |
| Evaluator(평가 도구) | 정한 기준에 따라 답변을 검사하는 기능 | 질문과 관련 있고 근거에 맞는가? |
| 관측 | 실행 중 생긴 정보를 모아 동작을 파악하는 일 | 어디서 실패했고 얼마나 걸렸는가? |
| 메트릭(metric) | 횟수·시간·사용량 등을 수치로 측정한 값 | 실패율이나 응답 시간이 늘고 있는가? |
| 토큰 사용량(usage) | 모델이 처리한 입력·출력의 토큰 수 | 같은 기능에서 처리할 정보량이 얼마나 늘었는가? |

Spring AI는 평가 도구와 모델 호출 관련 측정 기능을 제공합니다.<br>
**Actuator(액추에이터)**는 애플리케이션의 상태와 측정값을 조회하도록 돕는 Spring Boot 기능입니다.<br>
토큰 사용량은 비용을 파악할 때 참고할 정보이며, 실제 요금은 모델과 제공 업체의 과금 조건에 따라 달라집니다.

평가 모델을 사용한 판정도 다른 모델의 판단이므로, 점수 하나가 정확성을 보증하지는 않습니다.<br>
중요한 질문, 답변해도 되는 조건, 근거가 없을 때의 기대 행동을 먼저 정하고 사람이 확인할 기준과 연결해야 합니다.

02단원 보충의 타임아웃·재시도와 05단원 보충의 도구 호출 제한 실습도 여기서 다시 활용합니다.<br>
서비스가 질문을 한 번 처리하는 동안 재시도로 실제 모델 서버에는 여러 번 요청할 수 있으므로, 어떤 단계의 횟수와 시간을 측정하는지 구분합니다.

개념 참고: [Spring AI의 평가](https://docs.spring.io/spring-ai/reference/api/testing.html), [관측 기능](https://docs.spring.io/spring-ai/reference/observability/index.html).

## 실습 안내

답변을 만든 모델과 그 답변을 평가하는 모델은 각각 호출합니다.<br>
비용을 살필 때는 생성 요청과 평가 요청의 시간·사용량을 따로 확인합니다.

> [!TIP]
> **[💡 참고] 모델이나 프롬프트를 바꿨을 때**
>
> 변경 전후를 같은 질문과 근거로 비교하고 모델·프롬프트·문서 버전을 기록합니다.<br>
> 평균 점수와 함께 실패 사례와 중요한 업무별 결과도 확인합니다. [12-6 반복 평가와 운영 측정](12-evaluation/06-production-evaluation.md)

| 순서 | 소수업 | 실행 모듈 | 완료 기준 |
|---|---|---|---|
| 1 | [고정 사례로 기준 세우기](12-evaluation/01-cases.md) | `12-00-evaluation` | 질문과 기대 결과를 고정하는 이유와 규칙으로 확인할 수 있는 범위를 설명합니다. |
| 2 | [Evaluator로 모델 응답 평가](12-evaluation/02-model-judge.md) | `12-02-model-evaluation` | `Evaluator`가 모델 판정을 얻는 방식과 고정 규칙 검사와의 차이를 설명합니다. |
| 3 | [채팅 응답 한 번에서 사용량 읽기](12-evaluation/03-usage.md) | `12-00-evaluation` | `ChatResponse`의 입력·출력 토큰 수가 어떤 호출의 사용량을 나타내는지 설명합니다. |
| 4 | [Actuator로 기본 메트릭 조회](12-evaluation/04-actuator.md) | `12-04-observability` | Actuator의 호출·시간·토큰 지표와 개별 응답의 사용량을 구분합니다. |
| 5 | [실패·지연·재시도 관찰](12-evaluation/05-failures.md) | `12-00-evaluation` | 답변 내용 오류·요청 실패·변환 실패를 구분하고 재시도와 경과 시간의 범위를 설명합니다. |
| 선택 6 | [평가 결과로 변경을 판단하고 운영에서 관찰하기](12-evaluation/06-production-evaluation.md) | 설계 보충 | 고정 사례로 변경 효과를 비교하고 품질과 비용·지연의 관계를 해석합니다. |
| 선택 7 | [검색 결과와 답변을 따로 평가하기](12-evaluation/07-retrieval-and-generation.md) | `12-00-evaluation`의 별도 패키지 | 검색 실패와 생성 답변 오류, 문구 검사와 의미 검증의 차이를 설명합니다. |

12-1은 모델 없는 Lesson01RuleBasedEvaluatorUnitTest, 12-3은 usage-only 프로필의 Lesson03TokenUsageService로 시작합니다.<br>
실제 RAG와 규칙·사용량·실패를 결합하는 실행은 12-5입니다.<br>
구현·테스트 대응은 [README](../../labs/12-00-evaluation/README.md)에 있습니다.

[공통 학습 방법](../learning-guide.md) · [전체 교육 계획](../curriculum.md)

## 실행 코드와 테스트

[labs/12-00-evaluation의 실행 안내](../../labs/12-00-evaluation/README.md)를 확인합니다.<br>
먼저 12-1의 규칙 검사만 실행합니다.<br>
명령은 저장소 루트 기준입니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:12-00-evaluation:test --tests '*Lesson01RuleBasedEvaluatorUnitTest'
```

표준 API 추가 수업은 표에 적힌 별도 모듈의 README 명령을 사용합니다.

## 확인 질문

1. `EvaluationResponse.isPass()`가 true이면 근거 문서 자체도 사실이라고 보장되나요?
2. API 요청 성공률이 높으면 답변 품질도 높다고 볼 수 있나요?
3. 생성 모델과 평가 모델을 모두 호출했다면 비용·지연을 어떻게 구분해서 봐야 하나요?

<details>
<summary>해설</summary>

1. 아닙니다.<br>
   평가 기준에 따른 모델의 판정입니다.<br>
   잘못된 원문에 맞는 답변도 통과할 수 있습니다.
2. 아닙니다.<br>
   연결과 실행 성공은 답변 내용의 정확성과 다릅니다.<br>
   품질 평가와 운영 지표를 함께 확인해야 합니다.
3. 각 호출의 사용량과 시간을 구분하고 서비스 전체에서 합산할 범위를 명시합니다.<br>
   임베딩이나 재시도까지 있다면 빠진 호출이 없는지도 확인합니다.

</details>

## 참고 자료

- [Spring AI Evaluation](https://docs.spring.io/spring-ai/reference/api/testing.html) · [Observability](https://docs.spring.io/spring-ai/reference/observability/index.html): 평가 API와 측정 범위의 기준입니다.
- [Canonical / Ubuntu — Spring AI and Observability](https://ubuntu.com/developers/docs/tutorials/java-advanced/spring-ai/springai-observability/): RAG 실행과 메트릭 조회를 연결하는 실습 구성을 참고했습니다.<br>
  해당 자료의 Prometheus 구성을 현재 실습에 추가한 것은 아닙니다.
- [Anthropic — Demystifying evals for AI agents](https://www.anthropic.com/research/demystifying-evals-for-ai-agents): 여러 평가 기준·반복 실행·실제 결과를 분리하는 방법을 참고했습니다.
- [07~13단원 참고 자료 안내](../references.md#0713단원-보강에-사용한-교육-자료)

[이전: 11단원 MCP](11-mcp-workflow-agent.md) · [다음: 13단원 통합](13-shopping-agent.md)
