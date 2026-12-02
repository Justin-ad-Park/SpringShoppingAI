# 실습 12: 평가와 운영 기초

교재에서 읽을 곳 · [12단원 평가와 운영 기초](../../docs/lessons/12-evaluation.md) · [12-7 검색과 답변을 따로 평가하기](../../docs/lessons/12-evaluation/07-retrieval-and-generation.md)

## 소수업과 실행 코드

| 수업 | 구현 | 테스트·확인할 동작 |
|---|---|---|
| 12-1 | [Lesson01RuleBasedEvaluator.evaluate](src/main/java/com/example/ailearning/l12evaluation/lesson01_cases/Lesson01RuleBasedEvaluator.java) | [Lesson01RuleBasedEvaluatorUnitTest](src/test/java/com/example/ailearning/l12evaluation/lesson01_cases/Lesson01RuleBasedEvaluatorUnitTest.java): 모델 없이 기대값을 비교하고 문구 검사를 통과하는 오답 확인 |
| 12-3 | [Lesson03TokenUsageService.ask](src/main/java/com/example/ailearning/l12evaluation/lesson03_usage/Lesson03TokenUsageService.java) | [Lesson03TokenUsageLocalModelTest](src/test/java/com/example/ailearning/l12evaluation/lesson03_usage/Lesson03TokenUsageLocalModelTest.java): 채팅 1회·임베딩 없음 · [Live](src/test/java/com/example/ailearning/l12evaluation/lesson03_usage/Lesson03TokenUsageOpenAiLiveTest.java) |
| 12-5 | [Lesson01EvaluationRunner](src/main/java/com/example/ailearning/l12evaluation/lesson01_cases/Lesson01EvaluationRunner.java)·[RagService](src/main/java/com/example/ailearning/l12evaluation/RagService.java) | [Lesson01EvaluationLocalModelTest](src/test/java/com/example/ailearning/l12evaluation/lesson01_cases/Lesson01EvaluationLocalModelTest.java): 실제 평가 연결·토큰·지연·실패 · [Live](src/test/java/com/example/ailearning/l12evaluation/lesson01_cases/Lesson01EvaluationOpenAiLiveTest.java) |

패키지의 `lessonNN_주제`와 클래스의 `LessonNN`은 해당 소주제 번호입니다.<br>
공통 Application·Controller·도메인·자료형·테스트 보조 코드는 역할 이름을 유지합니다.

[교재·실행·검증 안내](../../docs/lessons/12-evaluation.md)를 먼저 읽습니다.<br>
애플리케이션은 다른 단원·기존 쇼핑 서비스에 의존하지 않습니다.<br>
모든 명령은 저장소 루트에서 실행합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:12-00-evaluation:test --tests com.example.ailearning.l12evaluation.lesson01_cases.Lesson01EvaluationLocalModelTest
./gradlew :Spring-AI-Agent-Learning:labs:12-00-evaluation:bootRun
```

로컬 테스트는 외부 유료 API를 호출하지 않습니다.<br>
실제 실행은 저장소 루트 `.env`를 읽습니다.<br>
필요한 설정값과 한계는 교재를 확인하세요.

## 테스트 선택과 결과 확인

서버와 결과 출력은 [공통 test-support](../../test-support/README.md)를 사용합니다.<br>
이 의존성은 테스트에만 적용됩니다.<br>
각 케이스에서는 약속한 응답·도구 순서·벡터 값과 검증 내용을 읽으세요.

- `Lesson01EvaluationLocalModelTest`: 로컬 고정 응답으로 정상·실패 처리를 재현합니다.
- `Lesson01EvaluationOpenAiLiveTest`: 실제 OpenAI에 연결합니다.<br>
  루트 `.env`가 필요하며 API 사용량이 발생합니다.
- 콘솔에서 테스트 시작 시 빈 줄과 `===== [ 테스트 메서드명 ] ======`을 한 번 출력하고, 그 아래에서 응답·검증 대상 값을 확인합니다.<br>
  출력과 별도로 `assertThat` 검증도 유지합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:12-00-evaluation:test --tests com.example.ailearning.l12evaluation.lesson01_cases.Lesson01EvaluationLocalModelTest
./gradlew :Spring-AI-Agent-Learning:labs:12-00-evaluation:test --tests com.example.ailearning.l12evaluation.lesson01_cases.Lesson01EvaluationOpenAiLiveTest
```

IntelliJ에서는 원하는 테스트 클래스나 한글 메서드의 Run을 선택합니다.<br>
클래스 필터 없이 모듈의 전체 `test`를 실행하면 Live도 포함됩니다.<br>
Live 테스트는 채팅·임베딩의 SDK 요청별 `timeout`을 각각 30초로 설정합니다.<br>
테스트 메서드 전체에는 JUnit의 `@Timeout(180)`을 적용합니다.<br>
요청별 통신 제한과 여러 평가 사례를 실행하는 테스트 전체 제한은 서로 다릅니다.<br>
이 모듈에는 별도의 90초 전체 실행 제한이 없습니다.<br>
임베딩에 `OPENAI_EMBEDDING_MODEL`도 필요합니다.<br>
문서 적재 시에도 외부 임베딩 API 사용량이 발생합니다.

## 선택 실습: 12-7 검색과 답변을 나눠 평가하기

[교재](../../docs/lessons/12-evaluation/07-retrieval-and-generation.md)를 읽고 다음 코드를 확인합니다.<br>
기본 앱의 HTTP API는 유지하며, 선택 실습은 테스트에서 직접 호출합니다.<br>
같은 질문으로 검색 실패, 정답, 필수 문구가 없는 오답, 필수 문구를 포함한 오답을 비교합니다.

| 역할 | 코드 |
|---|---|
| 구현 | [Lesson07RagStageEvaluationService](src/main/java/com/example/ailearning/l12evaluation/lesson07_stages/Lesson07RagStageEvaluationService.java) |
| 고정 응답 모델 테스트 | [Lesson07RagStageEvaluationLocalModelTest](src/test/java/com/example/ailearning/l12evaluation/lesson07_stages/Lesson07RagStageEvaluationLocalModelTest.java) |
| 실제 OpenAI 테스트 | [Lesson07RagStageEvaluationOpenAiLiveTest](src/test/java/com/example/ailearning/l12evaluation/lesson07_stages/Lesson07RagStageEvaluationOpenAiLiveTest.java) |

```bash
./gradlew :Spring-AI-Agent-Learning:labs:12-00-evaluation:test --tests '*Lesson07RagStageEvaluationLocalModelTest'
```

Live 클래스는 별도 선택하며, 루트 `.env`의 OpenAI 설정과 실제 API 사용량이 필요합니다.
