# 12-4. Actuator로 모델 호출과 토큰 지표 관찰하기

**학습 목표** Spring AI가 남긴 모델 요청 횟수·시간·토큰 지표를 Actuator에서 어떻게 해석하며, 한 응답의 사용량과 여러 호출의 누적 수치를 어떻게 구분하는지 설명합니다.

선택 읽기 · [품질과 운영 판단](../../curriculum.md#품질과-운영-판단)

**실행 코드·설정·테스트:** [labs/12-04-observability](../../../labs/12-04-observability/README.md).<br>
저장소 루트에서 해당 README의 명령으로 실행합니다.

선수 지식은 02단원의 첫 호출과 12-3에서 배운 응답 사용량입니다.

## 답변 품질과 시스템 동작은 다른 질문

평가는 “근거에 맞는 답인가?”를 묻습니다.<br>
관측은 “몇 번 호출했고 얼마나 걸렸나?”를 묻습니다.<br>
답이 맞아도 너무 느릴 수 있고, 빨리 응답했어도 내용은 틀릴 수 있습니다.

| 이름 | 이번에 이해할 의미 |
|---|---|
| Micrometer | 호출 시간·횟수 같은 측정값을 기록하는 Spring 생태계의 계측 기반 |
| Actuator metrics | 측정값을 HTTP로 조회하는 Spring Boot 엔드포인트 |
| 메트릭 | 여러 요청의 횟수·시간·사용량을 집계한 값 |

이번 실행 실습은 **Actuator의 HTTP 엔드포인트에서 메트릭을 조회하는 방법**에 집중합니다.<br>
12-3에서 받은 한 응답의 usage가 여기서는 여러 요청의 누적 지표가 됩니다.

## Java 코드는 첫 호출 그대로

[관측 정보를 남기는 채팅 서비스(Lesson04ObservedChatService)](../../../labs/12-04-observability/src/main/java/com/example/ailearning/l12observe/lesson04_observability/Lesson04ObservedChatService.java) 전체입니다.

```java
package com.example.ailearning.l12observe.lesson04_observability;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

@Service
public class Lesson04ObservedChatService {
    private final ChatClient chatClient;
    public Lesson04ObservedChatService(ChatClient.Builder builder) { chatClient = builder.build(); }

    public String ask(String question) {
        return chatClient
                .prompt()
                .user(question)
                .call()
                .content();
    }
}
```

측정용 변수나 타이머를 직접 추가하지 않았습니다.<br>
Spring AI가 모델 호출을 계측하고,
Spring Boot의 Micrometer 연결이 그 측정값을 메트릭으로 기록합니다.<br>
Actuator 의존성은 이미 저장소 루트의 공통 의존성에 포함되어 있습니다.<br>
새로 볼 설정은 `application.yml` 끝의 아래 부분뿐입니다.

```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,metrics
```

학습용 서버는 127.0.0.1에 바인딩합니다.<br>
이 설정으로 프롬프트 본문 로깅을 켜거나 API 키를 노출하는 엔드포인트를 추가하지 않습니다.

```mermaid
sequenceDiagram
    actor U as 학습자
    participant C as Lesson04ObservedChatService
    participant AI as Spring AI
    participant M as 외부 모델
    participant R as Micrometer
    participant A as Actuator
    U->>C: 질문
    C->>AI: call 요청
    AI->>M: 모델 요청
    M-->>AI: 답변과 usage
    AI->>R: 기본 호출 시간과 토큰 사용량 기록
    AI-->>C: 답변
    C-->>U: 답변 텍스트
    U->>A: metrics 조회
    A->>R: 현재 측정값 조회
    R-->>A: 누적 값
    A-->>U: JSON 지표
```

그림은 계측 책임을 요약합니다.<br>
측정값 조회는 새로운 Chat 요청을 만들지 않습니다.

## 테스트: 한 번의 모델 요청이 지표에 어떻게 쌓이는지 확인

[로컬 모델 테스트(Lesson04ObservationLocalModelTest)](../../../labs/12-04-observability/src/test/java/com/example/ailearning/l12observe/lesson04_observability/Lesson04ObservationLocalModelTest.java)는 로컬 모델 서버가 입력 10·출력 5토큰을 반환하게 준비합니다.<br>
저장소 루트에서 아래 테스트를 실행한 뒤, 검증문에서 모델 요청 타이머가 증가하고 전체 토큰이 15만큼 늘어나는지 확인합니다. 지표만 조회할 때는 모델 요청이 추가되지 않습니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:12-04-observability:test --tests com.example.ailearning.l12observe.lesson04_observability.Lesson04ObservationLocalModelTest
```

## 직접 실행: 질문을 보낸 뒤 Actuator 지표 읽기

이 절의 앱은 루트 `.env`의 `OPENAI_API_KEY`와 `OPENAI_MODEL`로 실제 OpenAI를 호출합니다.<br>
앱을 시작한 뒤 다른 터미널에서 질문을 보내고, 이어서 세 지표 주소를 조회합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:12-04-observability:bootRun
```

```bash
curl -sS http://127.0.0.1:8105/api/observed-chat \
  -H 'Content-Type: text/plain; charset=UTF-8' --data-raw 'Spring의 DI를 한 문장으로 설명해줘'

curl -sS http://127.0.0.1:8105/actuator/metrics
curl -sS http://127.0.0.1:8105/actuator/metrics/gen_ai.client.operation
curl -sS 'http://127.0.0.1:8105/actuator/metrics/gen_ai.client.token.usage?tag=gen_ai.token.type:total'
```

> [!TIP]
> **[🛠️ 실습 팁] 앱이 떠 있는데 개별 지표가 404일 때**
>
> 모델을 한 번도 호출하지 않았다면 지표가 아직 등록되지 않았을 수 있습니다.<br>
> 먼저 `/api/observed-chat`에 질문을 한 번 보낸 뒤 지표 주소를 다시 조회합니다.

응답의 measurements에서 다음을 봅니다.

| 지표 | 통계 | 읽는 방법 |
|---|---|---|
| `gen_ai.client.operation` | COUNT | 실제 모델 요청 수 |
| 같은 지표 | TOTAL_TIME | 기록된 모델 요청 시간 합계. HTTP 전체 응답 시간과는 다름 |
| `gen_ai.client.token.usage` | COUNT | total 태그를 선택한 토큰 누적 수. 요청 개수가 아님 |

태그 필터를 지정하지 않으면 여러 모델·입출력 종류가 함께 집계될 수 있습니다.<br>
이 버전에는 input·output·total 세 종류가 있으므로 모두 더하면 입력+출력과 total을 중복 합산합니다.<br>
위 명령처럼 `gen_ai.token.type:total`을 선택해서 합계만 읽습니다.<br>
`availableTags`를 읽고 필요할 때 범위를 좁힙니다.<br>
이번에는 한 모델·도구 없는 호출만 관찰합니다.<br>
질문을 한 번 더 보내고 COUNT와 토큰이 증가하는지 비교하세요.<br>
모델을 재시도하거나 도구 루프를 사용한다면 사용자 요청 수와 모델 요청 수가 달라질 수 있습니다.

실제 토큰은 모델 응답에 따라 달라지며 이 값만으로 정확한 청구액을 확정하지 않습니다.

> [!TIP]
> **[💡 참고] 재시작 이후에도 지표를 보려면**
>
> 이 실습의 Micrometer 누적 지표는 프로세스 메모리에 보관되어 앱을 재시작하면 초기화됩니다.<br>
> 장기간 지표를 보려면 수집한 값을 별도로 보관하는 구성이 필요합니다.

## 확인 질문

`gen_ai.client.token.usage`에서 `gen_ai.token.type=total`로 조회한 COUNT가 15이면 모델을 15번 호출했다는 뜻인가요?

<details><summary>해설</summary>
아닙니다.<br>
선택한 태그 범위의 누적 총 토큰 수가 15라는 뜻입니다.<br>
모델 호출 수는 `gen_ai.client.operation`의 COUNT를 별도로 확인합니다.<br>
같은 COUNT라도 지표에 따라 세는 대상이 다릅니다.
</details>

보충: [공식 Observability](https://docs.spring.io/spring-ai/reference/observability/index.html).

[이전](03-usage.md) · [다음](05-failures.md) · [단원 목차](../12-evaluation.md) · [학습 방법](../../learning-guide.md)
