# 13-8. 상담 전체의 모델 요청 수와 대기 시간 제한하기

**학습 목표** Spring AI에서 모델 요청 한 번의 대기 시간과 도구 반복 횟수를 어디서 제한하는지 설명합니다. 상담 앱이 전체 모델 호출 수와 상담 결과를 기다리는 시간을 별도로 제한하는 이유를 이해합니다.

선택 읽기 · [품질과 운영 판단](../../curriculum.md#품질과-운영-판단)

13-1~4 이후의 선택 실습입니다.

기본 앱과 독립된 [13-08-limited-agent](../../../labs/13-08-limited-agent/README.md)를 실행합니다.<br>
이 모듈은 기본 상담의 스냅샷을 별도 패키지로 보관하므로 기본 코드가 확장에 의존하지 않습니다.<br>
의도·도구·검증·메모리 동작은 같고 실행 제한과 실행 기록(`trace`)이 추가됩니다.

## 검색 요청이 계속되면 어디에서 멈출까?

“3만 원 이하 음료를 추천해줘”라고 했는데 모델이 상품 검색을 계속 요청한다고 가정합니다.<br>
한 번의 OpenAI 응답이 늦을 때는 **모델 요청 한 번의 대기 시간**, 검색 요청이 반복될 때는 **도구 반복에서 실행할 수 있는 횟수**가 문제가 됩니다.<br>
조건 추출부터 조회와 답변까지 얼마나 오래 기다릴지는 **상담 전체의 대기 시간**으로 따로 정합니다. 이 앱은 상담에서 시작한 모델 호출 수도 별도로 셉니다.

| 기본 설정 | 값 | 의미 |
|---|---:|---|
| `learning.limits.max-model-calls` | 8 | 한 쇼핑 에이전트 요청 안의 모델 호출 상한 |
| `learning.limits.timeout-ms` | 20000 | 상담용 실행기가 모델·도구 작업의 결과를 기다리는 최대 시간 |
| `spring.ai.openai.timeout` | 5s | OpenAI API 요청 한 번의 시간 제한 |
| `spring.ai.tools.limits.max-total-tool-calls` | 6 | 한 도구 호출 루프에서 모든 도구를 합친 실행 상한 |
| `spring.ai.openai.chat.max-retries` | 0 | Chat API 자동 재시도 없음 |

모델 API 타임아웃은 Spring AI 표준 설정으로 제한합니다.<br>
전체 에이전트 요청은 의도 추출·도구 선택·도구 실행을 여러 번 거치므로 별도 실행기가 `learning.limits.timeout-ms`를 적용합니다.<br>
두 시간 제한은 범위가 다릅니다.<br>
이 Workflow에는 도구를 사용하는 단계가 하나이므로 도구 횟수 상한은 Spring AI의 전체 도구 제한으로 적용합니다.<br>
`RunState`는 실제 실행된 도구 수를 응답 trace에 기록하지만 같은 제한을 다시 검사하지 않습니다.<br>
도구 호출 단계가 여러 개로 늘어나 한 HTTP 요청 전체에 걸쳐 누적 상한을 적용해야 한다면 애플리케이션 카운터가 추가로 필요합니다.<br>
설정 방법은 [05단원 도구 호출 제한](../05-tool-calling/05-tool-call-limits.md)을 참고하세요.

이 시간 제한은 실행기가 작업의 결과를 기다리는 범위에 적용합니다.<br>
HTTP 요청이 서버에 도착해 대기하는 시간이나 최종 응답을 전송하는 시간까지 포함한 전체 응답 시간을 보장하지는 않습니다.<br>
작업 취소를 요청해도 외부 제공 업체가 이미 수행한 요청과 비용까지 취소되지는 않을 수 있습니다.<br>
`trace.clientCreations`는 이 상담에서 생성한 `ChatClient` 인스턴스 수입니다.<br>
`trace.modelRequestAttempts`는 `ChatModel.call()` 시작 횟수이며 제공 업체 SDK 내부의 HTTP 재시도는 포함하지 않습니다.<br>
`trace.toolExecutions`는 Spring AI 상한을 통과해 실제 도구 코드가 시작된 횟수입니다.<br>
임베딩 요청은 모델 요청 시도 수에 포함하지 않습니다.<br>
기록은 도구 요청과 반환값이며 모델의 내부 사고가 아닙니다.


## 어떤 코드가 추가될까?

| 코드 | 추가 책임 |
|---|---|
| [에이전트 실행 제한 코드(Lesson08LimitedAgentRequestExecutor)](../../../labs/13-08-limited-agent/src/main/java/com/example/ailearning/l13limited/lesson08_limits/Lesson08LimitedAgentRequestExecutor.java) | 별도 작업으로 실행하고 전체 대기 시간 초과 시 취소 요청 |
| [요청별 실행 상태(RunState)](../../../labs/13-08-limited-agent/src/main/java/com/example/ailearning/l13limited/support/RunState.java) | 여러 단계의 모델 요청 시도 수·마감 확인과 실행 내역 보관 |
| [실행 제한을 적용한 상담 워크플로우(Lesson08CounselWorkflow)](../../../labs/13-08-limited-agent/src/main/java/com/example/ailearning/l13limited/lesson08_limits/Lesson08CounselWorkflow.java) | 호출 계측을 위한 ChatModel 포장과 도구 상한 응답 확인 |
| [실행 제한을 적용한 상담 서비스(Lesson08CounselService)](../../../labs/13-08-limited-agent/src/main/java/com/example/ailearning/l13limited/lesson08_limits/Lesson08CounselService.java) | 실행 실패·시간 초과이면 새 대화를 저장하지 않음 |

Spring AI의 API 요청 타임아웃과 도구 호출 상한을 재구현한 것이 아닙니다.<br>
사용자 요청 전체를 제한하는 자체 코드와 제공되는 요청별 설정을 구분합니다.

## 테스트: 상담을 중단하는 조건과 저장 여부 확인하기

```bash
./gradlew :Spring-AI-Agent-Learning:labs:13-08-limited-agent:test --tests '*LocalModelTest'
```

[로컬 모델 테스트(Lesson08LimitedShoppingAgentLocalModelTest)](../../../labs/13-08-limited-agent/src/test/java/com/example/ailearning/l13limited/lesson08_limits/Lesson08LimitedShoppingAgentLocalModelTest.java)는 미리 준비한 응답으로 모델 상한·도구 상한·늦은 답변을 재현합니다.<br>
예를 들어 `시간_초과_뒤에_도착한_응답은_저장하지_않는다`에서는 `TIMEOUT`이 반환된 뒤 대화 이력이 비어 있는지 확인합니다.

### 실험: 도구 호출 상한 4회와 1회 비교하기

같은 상품 검색을 계속 요청하는 고정 응답으로 도구 상한을 재현합니다.<br>
13-8의 앱 설정은 상한 6회이며, 이 로컬 테스트는 `@SpringBootTest`에서 `spring.ai.tools.limits.max-total-tool-calls=4`로 덮어씁니다.<br>
이 실습에서는 테스트 클래스에 선언한 상한을 변경합니다.

저장소 루트에서 반복 검색을 검증하는 메서드만 실행합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:13-08-limited-agent:test \
  --tests '*Lesson08LimitedShoppingAgentLocalModelTest.도구_호출_상한에_도달하면_미완성_대화를_저장하지_않는다'
```

1. 테스트를 실행하고 이 메서드의 검증문에서 상담 응답의 `status=TOOL_LIMIT`, `trace.toolExecutions=4`, `storedMessages=0`을 확인합니다.
2. 테스트 클래스 위의 `spring.ai.tools.limits.max-total-tool-calls`와 이 메서드가 기대하는 `trace.toolExecutions` 값을 각각 4에서 1로 바꿉니다.<br>
   같은 명령을 실행해 실제 도구 실행이 1회로 줄고, 종료 상태와 저장 메시지 수는 그대로인지 확인합니다.
3. 두 값을 4로 복원합니다.<br>
   테스트 상한은 클래스 전체에 적용됩니다. 정상 상담이 도구를 3회 실행하는 다른 테스트는 원래 설정에서 실행합니다.

상한을 낮추면 실제 검색 실행 횟수가 줄어듭니다. 두 경우 모두 반복 요청은 상한에 도달해 `TOOL_LIMIT`으로 끝나므로 이 상담의 메시지는 추가하지 않습니다.

## 직접 실행: 실제 모델로 상담 요청하기

```bash
./gradlew :Spring-AI-Agent-Learning:labs:13-08-limited-agent:bootRun
```

직접 실행과 [Live 테스트(Lesson08LimitedShoppingAgentOpenAiLiveTest)](../../../labs/13-08-limited-agent/src/test/java/com/example/ailearning/l13limited/lesson08_limits/Lesson08LimitedShoppingAgentOpenAiLiveTest.java)는 루트 `.env`를 사용하며 실제 채팅·임베딩 API를 호출합니다.<br>
포트는 8118, 경로는 `/api/counsel/demo`입니다. 요청을 보내는 명령은 [실습 README](../../../labs/13-08-limited-agent/README.md)를 참고하세요.<br>
종료는 Ctrl+C입니다.

## 확인 질문

모델 API 요청 한 번의 타임아웃만으로 상담 전체의 시간이 제한되나요?

<details><summary>해설</summary>
아닙니다.<br>
상담은 의도 추출·여러 도구·후속 모델 요청을 거칩니다.<br>
전체 대기는 실행기가 별도로 제한하며, 취소 요청으로 이미 발생한 외부 비용까지 취소되는 것은 아닙니다.<br>
실패한 결과는 기본 대화 메모리에 추가하지 않습니다.
</details>

[기본 상담으로 돌아가기](04-conversation.md) · [13단원 목차](../13-shopping-agent.md)
