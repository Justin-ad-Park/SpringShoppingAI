# 현재 과정의 프로젝트 설정

이 파일은 Spring-AI-Agent-Learning에만 적용하는 설정입니다.<br>
다른 프로젝트로 하네스를 가져갈 때 [설정 템플릿](common/templates/project.md)으로 교체합니다.<br>
경로는 별도 설명이 없으면 Git 저장소 루트 기준입니다.

## 대상과 적용 범위

| 항목 | 현재 값 |
|---|---|
| 대상 과정 | Spring-AI-Agent-Learning |
| 독자 | Controller·Service·생성자 주입을 사용하는 Spring 개발자. AI·Spring AI는 처음 |
| 개념 도입의 독자 | AI 기능을 기획하는 비개발자도 함께 읽음. 04~13장 메인 문서에는 정의·역할·쇼핑 예시를 코드 없이 설명하고, 구현은 기존 실습·소수업으로 연결 |
| 선수 지식으로 가정하지 않는 것 | Java record, Reactor, Vector DB, LLM API, Agent 프레임워크 |
| 언어 | 쉬운 한국어. 새 용어와 문법을 먼저 설명 |
| 교육 문서 | `Spring-AI-Agent-Learning/docs/` |
| 실행 코드 | `Spring-AI-Agent-Learning/labs/` |
| 사용자 지시 | 최신 요청 우선. 계획·검토만 요청하면 구현·수정으로 넘어가지 않음 |
| 대상 외 | Spring-AI-Tutor, shopping-agent, shopping-mcp, chatbot-client 등은 요청 없이 수정하지 않음 |

## 과정 용어 표기

이 표는 실행 방식의 대표 표기 기준입니다.<br>
개념과 실제 동작의 설명은 [06장](../Spring-AI-Agent-Learning/docs/lessons/06-workflow-agent.md)에서 제공하며, 후속 단원도 같은 뜻과 표기를 사용합니다.

| 대표 표기 | 이 과정에서 뜻하는 실행 방식 |
|---|---|
| `Workflow 방식` | 애플리케이션 코드가 실행할 단계와 순서를 정하는 방식 |
| `Agent 방식` | 모델이 사용할 도구와 다음 행동을 선택하는 방식 |
| `Hybrid 방식` | Workflow의 고정 절차와 Agent의 선택을 결합하는 방식 |

- 같은 실행 방식을 가리킬 때 ‘혼합 방식’·‘하이브리드 방식’으로 번갈아 쓰지 않고 `Hybrid 방식`으로 표기합니다.<br>
  최초 소개에서는 고정 절차와 모델의 선택을 결합한다는 뜻을 함께 설명합니다.
- 교재 본문·제목·목차·실습 README·코드 주석·테스트 이름에서 같은 기준을 적용합니다.<br>
  표 제목 등에서 ‘방식’을 생략하더라도 `Workflow`·`Agent`·`Hybrid`라는 이름은 유지합니다.
- 이 표기를 맞추려고 실제 API·설정·JSON 값·Java 식별자의 이름을 임의로 바꾸지 않습니다.<br>
  과거 검증 기록의 당시 이름도 보존합니다.
- ‘하이브리드 검색’처럼 다른 개념을 가리키는 용어와 프레임워크를 함께 사용하는 구성까지 `Hybrid 방식`으로 바꾸지 않습니다.<br>
  새로운 동의어가 필요하면 이 표를 먼저 보완합니다.

## 기준 문서와 버전

- [교재 목차](../Spring-AI-Agent-Learning/docs/curriculum.md)에는 00~15단원과 실제 부주제 번호를 표시합니다. 추천 학습 순서와 실습 README도 이 번호로 교재에 연결합니다.
- [학습 방법](../Spring-AI-Agent-Learning/docs/learning-guide.md): 학습자가 직접 읽을 코드와 제공되는 보조 코드 구분.
- [실행 안내](../Spring-AI-Agent-Learning/docs/run-guide.md): 설정과 실제 실행 위치의 기준 문서.
- 개념 설명 작성 예시로 [10단원 RAG의 급식표 예시](../Spring-AI-Agent-Learning/docs/lessons/10-rag.md#개념-먼저-이해하기)와 [10-0 Document의 정보 카드](../Spring-AI-Agent-Learning/docs/lessons/10-rag/00-document.md)를 사용합니다. 각각 같은 질문에 대한 두 답의 비교, 구체적인 값으로 구조를 보여 주는 예입니다.
- [10-09 보충 교재의 정책 색인 서비스](../Spring-AI-Agent-Learning/docs/lessons/10-rag/09-keyword-metadata/keyword-enrichment.md#정책-색인-서비스-전체-코드)는 클래스 전체를 보여 주고 ①~⑥에 맞춰 호출 순서와 전달되는 값을 설명하는 작성 예시입니다.
- 그림 작성은 [공통 기준](common/rules/diagrams.md)을 따릅니다.
- [루트 build.gradle](../build.gradle), [settings.gradle](../settings.gradle), 각 실습 빌드·설정 파일에서 실제 버전과 등록을 확인.

현재 공통 버전은 Java 21 / Spring Boot 4.2.0 / Spring AI 2.1.0입니다.<br>
숫자만 복사하지 말고 변경 시 실제 빌드를 다시 확인합니다.<br>
API·설정 설명은 해당 버전의 실제 소스·서명과 공식 문서로 대조합니다.<br>
문서를 개선한다는 이유로 버전을 올리지 않습니다.

### 교재 이미지 저장 위치

경로는 `Spring-AI-Agent-Learning/docs/`를 기준으로 합니다.

- 한 단원에서만 쓰는 이미지는 `lessons/<단원 폴더>/img/`에 둡니다. 메인 교재와 부주제가 같은 폴더를 사용합니다.
- 여러 단원이 함께 쓰는 이미지는 공용 `lessons/img/`에 둡니다.
- 예를 들어 10단원 메인 교재에서는 `10-rag/img/rag-overview.jpg`, 10단원 부주제에서는 `img/rag-document-card.jpg`처럼 문서에서 이미지까지의 상대 경로로 연결합니다.

## 단원과 실행 모듈

모듈의 앞 번호는 연결된 본 단원 번호입니다.<br>
보충 파일의 앞 번호는 그 단원 안의 읽기 순서입니다.<br>
기초 00·01은 개념·환경 준비이며, 01·02·03은 첫 실행 모듈을 공유합니다.

| 연결 단원 | 실행 모듈 | 로컬 테스트 클래스의 전체 이름 | 별도 Live 클래스 |
|---|---|---|---|
| 01 준비·02 첫 호출·03 프롬프트 | `02-00-first-chat` | `com.example.ailearning.FirstChatLocalModelTest`<br>`com.example.ailearning.l03prompts.SystemMessageDefaultsLocalModelTest`(03단원 3.3) | `com.example.ailearning.FirstChatOpenAiLiveTest` |
| 02 보충 4 | `02-04-multiple-models` | `com.example.ailearning.l02multiple.MultipleProvidersLocalModelTest` | `com.example.ailearning.l02multiple.MultipleProvidersLiveTest` |
| 02 보충 5 타임아웃·재시도 | `02-05-model-timeout-retry` | `com.example.ailearning.l02requests.TimeoutNoRetryLocalModelTest`<br>`com.example.ailearning.l02requests.RetryLocalModelTest` | `com.example.ailearning.l02requests.ModelRequestOpenAiLiveTest` |
| 04 구조화 응답 | `04-00-structured-output` | `com.example.ailearning.l04structured.StructuredOutputLocalModelTest` | `com.example.ailearning.l04structured.StructuredOutputOpenAiLiveTest` |
| 05 도구 호출 | `05-00-tool-calling` | `com.example.ailearning.l05tools.ToolCallingLocalModelTest`<br>`com.example.ailearning.l05tools.domain.ProductCatalogUnitTest` | `com.example.ailearning.l05tools.ToolCallingOpenAiLiveTest` |
| 05 보충 5 도구 제한 | `05-05-tool-call-limits` | `com.example.ailearning.l05limits.ToolLimitLocalModelTest` | `com.example.ailearning.l05limits.ToolLimitOpenAiLiveTest` |
| 06 Workflow·Agent | `06-00-workflow-agent` | `com.example.ailearning.l06decisions.WorkflowAgentLocalModelTest`<br>`com.example.ailearning.l06decisions.BudgetProductToolsUnitTest` | `com.example.ailearning.l06decisions.WorkflowAgentOpenAiLiveTest` |
| 07 대화 메모리 | `07-00-chat-memory` | `com.example.ailearning.l07memory.MemoryLocalModelTest`<br>`com.example.ailearning.l07memory.MemoryBuilderUnitTest` | `com.example.ailearning.l07memory.MemoryOpenAiLiveTest` |
| 07 저장소 보충: JDBC | `07-02-JDBC` | `com.example.ailearning.l07jdbc.JdbcMemoryLocalModelTest` | 없음 |
| 07 저장소 보충: 선택 | `07-03-Redis-Selection` | `com.example.ailearning.l07selection.InMemorySelectionLocalModelTest` | `com.example.ailearning.l07selection.RedisMemoryRepositoryLiveTest` (Redis만 호출) |
| 07 저장소 보충: 런타임 | `07-07-runtime-memory` | 없음 (Redis 필요) | `com.example.ailearning.l07runtime.IntentMemoryRedisLiveTest` (실제 Redis + 고정 응답 모델) |
| 08 Advisor | `08-00-advisors` | 소주제 01~09의 [구현·로컬 테스트 대응표](../Spring-AI-Agent-Learning/labs/08-00-advisors/README.md) | 같은 대응표의 소주제별 OpenAI Live 클래스 |
| 09 임베딩·검색 | `09-00-embeddings-search` | `com.example.ailearning.l09search.lesson03_search.Lesson03SearchLocalModelTest`<br>`com.example.ailearning.l09search.lesson01_vectors.Lesson01EmbeddingOnlyLocalModelTest`<br>`com.example.ailearning.l09search.lesson02_store.Lesson02BasicVectorSearchLocalModelTest` | `com.example.ailearning.l09search.lesson03_search.Lesson03SearchOpenAiLiveTest`<br>`com.example.ailearning.l09search.lesson01_vectors.Lesson01EmbeddingOnlyOpenAiLiveTest`<br>`com.example.ailearning.l09search.lesson02_store.Lesson02BasicVectorSearchOpenAiLiveTest` |
| 09 보충 1 DJL 로컬 임베딩 | `09-01-djl-embeddings` | `com.example.ailearning.l09djl.lesson02_vectors.E5InputFormatterUnitTest`<br>`com.example.ailearning.l09djl.lesson03_springai.Lesson03DjlEmbeddingModelUnitTest` | `com.example.ailearning.l09djl.lesson02_vectors.Lesson02DjlEmbeddingLiveTest`<br>`com.example.ailearning.l09djl.lesson04_search.Lesson04SearchDjlLiveTest` (실제 로컬 모델, 외부 모델 API 호출 없음) |
| 10-1·10-2 표준 API | `10-00-rag-advisor` | `com.example.ailearning.l10advisor.lesson02_advisor.Lesson02AdvisorRagLocalModelTest`<br>`com.example.ailearning.l10advisor.lesson01_indexing.Lesson01PolicyIndexingLocalModelTest`<br>`com.example.ailearning.l10advisor.lesson01_indexing.Lesson01TokenTextSplitterUnitTest` | `com.example.ailearning.l10advisor.lesson02_advisor.Lesson02AdvisorRagOpenAiLiveTest`<br>`com.example.ailearning.l10advisor.lesson01_indexing.Lesson01PolicyIndexingOpenAiLiveTest` |
| 10-3~5 직접 RAG | `10-03-custom-rag` | `com.example.ailearning.l10rag.lesson04_generation.Lesson04RagLocalModelTest` | `com.example.ailearning.l10rag.lesson04_generation.Lesson04RagOpenAiLiveTest` |
| 10-06 후속 질문 검색 | `10-06-follow-up-rag` | `com.example.ailearning.l10followup.lesson06_followup.Lesson06FollowUpRagLocalModelTest`<br>`com.example.ailearning.l10followup.lesson06_memory.Lesson06MemoryFollowUpRagLocalModelTest` | `com.example.ailearning.l10followup.lesson06_followup.Lesson06FollowUpRagOpenAiLiveTest`<br>`com.example.ailearning.l10followup.lesson06_memory.Lesson06MemoryFollowUpRagOpenAiLiveTest` |
| 10-07 정책 갱신 | `10-07-policy-reload` | `com.example.ailearning.l10reload.lesson07_reload.Lesson07PolicyReloadLocalModelTest` | `com.example.ailearning.l10reload.lesson07_reload.Lesson07PolicyReloadOpenAiLiveTest` (임베딩만 호출) |
| 10-08 모듈형 RAG | `10-08-modular-rag` | `com.example.ailearning.l10modular.lesson08_modular.Lesson08ModularRagLocalModelTest` | `com.example.ailearning.l10modular.lesson08_modular.Lesson08ModularRagOpenAiJevLiveTest` (OpenAI·Jev) |
| 10-09 Qdrant 메타데이터 필터 | `10-09-keyword-metadata` | [필터 비교 로컬 테스트](../Spring-AI-Agent-Learning/labs/10-09-keyword-metadata/README.md#로컬-테스트로-필터-비교하기) (실제 Qdrant·고정 임베딩 응답) | [실제 임베딩 테스트](../Spring-AI-Agent-Learning/labs/10-09-keyword-metadata/README.md#실제-임베딩으로-확인하기) (OpenAI 임베딩·Qdrant) |
| 10-09 보충 자동 키워드 추출·성능 비교 | `10-09-keyword-metadata-extra` | [키워드 비교 로컬 테스트](../Spring-AI-Agent-Learning/labs/10-09-keyword-metadata-extra/README.md#테스트-고정-모델-응답과-실제-qdrant) | [키워드 비교와 성능 Live 테스트](../Spring-AI-Agent-Learning/labs/10-09-keyword-metadata-extra/README.md#테스트-실제-openai와-실제-qdrant) (OpenAI 채팅·임베딩·Qdrant) |
| 10-10 정책 답변 근거·재정렬 | `10-10-policy-evidence` | [소주제별 로컬·단위 테스트](../Spring-AI-Agent-Learning/labs/10-10-policy-evidence/README.md#로컬단위-테스트) | [기본 상담·후속 질문 Live 테스트](../Spring-AI-Agent-Learning/labs/10-10-policy-evidence/README.md#실제-모델-테스트) (OpenAI·Jev, 외부 DB 불필요) |
| 11 MCP 세 실행 방식 | `11-00-mcp-workflow-agent` | `com.example.ailearning.l11mcp.lesson06_comparison.Lesson06McpComparisonLocalModelTest`<br>`com.example.ailearning.l11mcp.domain.SearchConditionsUnitTest` | `com.example.ailearning.l11mcp.lesson06_comparison.Lesson06McpComparisonOpenAiLiveTest` |
| 12 평가·실패 | `12-00-evaluation` | `com.example.ailearning.l12evaluation.lesson01_cases.Lesson01EvaluationLocalModelTest`<br>`com.example.ailearning.l12evaluation.lesson03_usage.Lesson03TokenUsageLocalModelTest`<br>`com.example.ailearning.l12evaluation.lesson01_cases.Lesson01RuleBasedEvaluatorUnitTest` | `com.example.ailearning.l12evaluation.lesson01_cases.Lesson01EvaluationOpenAiLiveTest`<br>`com.example.ailearning.l12evaluation.lesson03_usage.Lesson03TokenUsageOpenAiLiveTest` |
| 12-2 모델 평가 | `12-02-model-evaluation` | `com.example.ailearning.l12judge.lesson02_modeljudge.Lesson02EvaluationApiLocalModelTest` | `com.example.ailearning.l12judge.lesson02_modeljudge.Lesson02EvaluationApiOpenAiLiveTest` |
| 12-4 관측 | `12-04-observability` | `com.example.ailearning.l12observe.lesson04_observability.Lesson04ObservationLocalModelTest` | `com.example.ailearning.l12observe.lesson04_observability.Lesson04ObservationOpenAiLiveTest` |
| 13 상담 Agent | `13-00-shopping-agent` | `com.example.ailearning.l13shopping.lesson04_conversation.Lesson04ShoppingAgentLocalModelTest` | `com.example.ailearning.l13shopping.lesson04_conversation.Lesson04ShoppingAgentOpenAiLiveTest` |
| 13 보충 8 실행 제한 | `13-08-limited-agent` | `com.example.ailearning.l13limited.lesson08_limits.Lesson08LimitedShoppingAgentLocalModelTest` | `com.example.ailearning.l13limited.lesson08_limits.Lesson08LimitedShoppingAgentOpenAiLiveTest` |
| 13 보충 5 계층형 의도 분류 | `13-05-intent-classification` | `com.example.ailearning.l13intent.lesson05_intent.Lesson05IntentClassificationLocalModelTest`<br>`com.example.ailearning.l13intent.domain.IntentCatalogUnitTest` | `com.example.ailearning.l13intent.lesson05_intent.Lesson05IntentClassificationOpenAiLiveTest` |
| 13 보충 6 모델별 의도 분류 품질 비교 | `13-06-intent-quality-evaluation` | 없음 (Live 전용) | `com.example.ailearning.l13intenteval.lesson06_quality.Lesson06IntentModelQualityOpenAiLiveTest` |
| 13 보충 12 쇼핑 MCP Agent | `13-12-mcp-shopping-agent` | `com.example.ailearning.l13mcpshopping.lesson12_mcpagent.Lesson12McpShoppingAgentLocalModelTest` | `com.example.ailearning.l13mcpshopping.lesson12_mcpagent.Lesson12McpShoppingAgentOpenAiLiveTest` |
| 14 Jev | `14-00-jev-decisions` | `com.example.ailearning.l14jev.lesson01_choice.Lesson01JevChoiceLocalModelTest`<br>`com.example.ailearning.l14jev.lesson02_score.Lesson02JevScoreLocalModelTest`<br>`com.example.ailearning.l14jev.lesson03_noul.Lesson03JevNoulLocalModelTest`<br>`com.example.ailearning.l14jev.JevInputValidationLocalModelTest`<br>`com.example.ailearning.l14jev.domain.SupportRoutingPolicyUnitTest` | `com.example.ailearning.l14jev.lesson01_choice.Lesson01JevChoiceLiveTest`<br>`com.example.ailearning.l14jev.lesson02_score.Lesson02JevScoreLiveTest`<br>`com.example.ailearning.l14jev.lesson03_noul.Lesson03JevNoulLiveTest` |
| 15 Ollama 의사결정 | `15-00-ollama-decisions` | `com.example.ailearning.l15ollama.lesson02_choice.Lesson02IntentClassificationLocalModelTest`<br>`com.example.ailearning.l15ollama.lesson03_yesno.Lesson03HumanSupportRequestLocalModelTest`<br>`com.example.ailearning.l15ollama.lesson04_score.Lesson04SupportPriorityLocalModelTest`<br>`com.example.ailearning.l15ollama.lesson05_multiple.Lesson05CustomerAssessmentLocalModelTest`<br>`com.example.ailearning.l15ollama.lesson06_fields.Lesson06OrderContextLocalModelTest`<br>`com.example.ailearning.l15ollama.domain.SupportRoutingPolicyUnitTest` | `com.example.ailearning.l15ollama.lesson02_choice.Lesson02IntentClassificationLiveTest`<br>`com.example.ailearning.l15ollama.lesson03_yesno.Lesson03HumanSupportRequestLiveTest`<br>`com.example.ailearning.l15ollama.lesson04_score.Lesson04SupportPriorityLiveTest`<br>`com.example.ailearning.l15ollama.lesson05_multiple.Lesson05CustomerAssessmentLiveTest`<br>`com.example.ailearning.l15ollama.lesson06_fields.Lesson06OrderContextLiveTest` |

보충 문서와의 대응은 실제 교육 계획과 소스를 기준으로 확인합니다.<br>
선택 실습 12-7·13-9·13-10·13-11의 클래스·실행 명령은 각 기본 모듈의 README에서 관리합니다.<br>
소주제별 목록이 있는 모듈은 이 표에 모든 클래스 이름을 중복 복사하지 않습니다.

### 실습 폴더 이름과 정렬

`Spring-AI-Agent-Learning/labs`의 실행 모듈은 `단원번호-읽기순서-영문이름` 형식으로 만듭니다.<br>
두 번호는 항상 두 자리로 적어 이름 오름차순이 교육 순서와 같도록 합니다.<br>
13-6 모델 품질 비교는 13-5의 분류 구현을 재사용하므로 테스트 전용 Gradle 의존성이 있는 별도 Live 모듈입니다.

- 본 단원의 기본 실습은 읽기순서 `00`을 사용합니다.<br>
  예: `05-00-tool-calling`.
- 소주제·선택 보충 실습은 해당 소주제의 읽기 번호를 사용합니다.<br>
  예: 02장 보충 4는 `02-04-multiple-models`, 보충 5는 `02-05-model-timeout-retry`, 05장 보충 5는 `05-05-tool-call-limits`.
- 여러 소주제가 한 모듈을 공유하면 가장 먼저 사용하는 소주제 번호를 씁니다.<br>
  10장 1·2의 기본 모듈은 `10-00-rag-advisor`입니다.<br>
  번호를 맞추기 위한 모듈 복제는 하지 않습니다.
- 새 폴더를 만들거나 소속을 바꾸기 전에 교육 계획에서 읽기 순서를 확인합니다.<br>
  영문 이름의 abc 순서로 보충 실습의 순서를 정하지 않습니다.
- 폴더 이름과 Gradle 프로젝트 이름은 동일하게 유지합니다.<br>
  변경할 때 `settings.gradle`, 모듈 간 의존성·자원 경로, README, 현재 교재·실행 명령과 이 파일의 대응표를 함께 갱신합니다.
- 현재 사용법과 과거 검증 기록을 구분합니다.<br>
  과거 명령의 당시 이름은 보존하되 파일 링크는 현재 위치에 연결하고 새 검증 결과를 별도로 남깁니다.
- 이 규칙은 labs 실행 모듈의 이름에 적용합니다.<br>
  docs의 단원 경로·소주제 파일명은 기존 체계를 유지하며, Java 패키지·클래스는 아래 소주제별 이름 기준을 적용합니다.

예상 이름순:

```text
02-00-first-chat
02-04-multiple-models
02-05-model-timeout-retry
...
05-00-tool-calling
05-05-tool-call-limits
```


## 코드와 실행 설정

- Java 코드는 실습별 패키지와 모듈로 격리합니다.<br>
  미래 단원의 클래스나 다른 서비스를 선행 의존성으로 끌어오지 않습니다.
- 업무 규칙·연동·흐름의 코드 위치는 아래 [이름과 패키지 배치](#이름과-패키지-배치)를 기준으로 정합니다.<br>
  모델 응답을 받는다는 이유만으로 업무 조건을 AI 전용 타입으로 분류하지 않습니다.
- 공통 Mock 서버·프로토콜 응답·결과 출력은 `Spring-AI-Agent-Learning/test-support`를 `testImplementation`으로만 참조합니다.<br>
  이 일반 Java 라이브러리는 Boot 애플리케이션 플러그인 적용 대상에서 제외합니다.<br>
  `OpenAiStubServer`는 주소·수명과 `chat()`·`embeddings()` 연결을 담당하고 두 대역이 각 설정·기록을 관리합니다.<br>
  단원별 응답·도구 순서·벡터 값·assertion은 실습 테스트에 둡니다.
- 11장은 기존 shopping-mcp를 원격 서버로 사용합니다.<br>
  테스트에서만 서버 프로젝트를 의존하며, 운영 코드에서 서버 클래스를 import하지 않습니다.
- 06의 기본 Workflow·Agent·Hybrid 흐름은 자체 제한 보조 코드 없이 실행합니다.<br>
  모델 통신은 02 보충, 도구 제한은 05 보충의 별도 모듈로 제공하며 12장에서 같은 테스트를 재활용합니다.<br>
  전체 Workflow 시간 제한·모델 호출 예산은 현재 확장 범위에 넣지 않습니다.
- 같은 기능의 설명을 나눈 소수업은 한 실행 모듈을 공유할 수 있습니다.<br>
  번호를 맞추기 위해 모듈을 불필요하게 복제하지 않습니다.
- 모델 서버 기본 주소는 각 독립 모듈의 `application.yml`에 둡니다.<br>
  OpenAI는 `spring.ai.openai.base-url`, 다중 제공 업체 모듈의 Anthropic은 `spring.ai.anthropic.base-url`을 사용합니다.<br>
  Live 테스트는 이 기본값을 사용하고, 로컬 고정 응답 테스트는 `@DynamicPropertySource`로 실행 시 정해지는 서버 주소를 덮어씁니다.<br>
  테스트 조건상 값을 고정해야 하는 경우에는 그 목적에 맞는 설정을 유지합니다.
- 실제 실행은 저장소 루트 `.env`를 properties 설정 파일로 읽습니다.<br>
  파일 자체나 키 값을 출력하지 않습니다.
- 채팅은 `OPENAI_API_KEY`, `OPENAI_MODEL`, 임베딩은 `OPENAI_EMBEDDING_MODEL`을 사용합니다.<br>
  두 제공 업체 실습만 Anthropic 키·모델을 추가합니다.
- `bootRun`·`test`의 작업 디렉터리는 저장소 루트입니다.<br>
  IntelliJ 직접 실행도 같은 Working directory를 사용합니다.

## 이름과 패키지 배치

### 소수업의 실행 코드 분리 단위

[공통 실행 예제 기준](common/rules/authoring.md#실행-가능한-예제)을 이 과정에서는 아래처럼 적용합니다.

| 단위 | 선택할 경우 |
|---|---|
| 같은 클래스의 별도 메서드 | 같은 흐름에서 옵션·호출 방식 하나를 비교하는 짧은 예제 |
| 같은 Gradle 모듈의 별도 클래스·패키지 | 실행 환경과 의존성은 같지만 학습 개념·상태를 구분해 읽어야 하는 경우. [08장](../Spring-AI-Agent-Learning/labs/08-00-advisors/README.md)처럼 소수업별 Service·테스트를 직접 연결 |
| 별도 실행 모듈 | 의존성·인프라·설정이 달라지거나, 확장이 기본 예제의 실행과 이해를 방해하는 경우. 해당 모듈의 실행·테스트 안내를 함께 제공 |

소수업마다 Controller·Application·설정을 복제하지 않습니다.

### 소주제 번호로 실행 코드 찾기

08단원처럼 문서의 소주제 번호와 패키지·클래스 이름을 연결합니다.<br>
이 과정의 소주제 전용 실행 코드와 테스트에 적용하며, 역할별 패키지 구분은 유지합니다.

- 패키지는 `lessonNN_주제`, 클래스는 `LessonNN역할`로 작성합니다.<br>
  하위 소주제도 마지막 번호를 사용합니다. 예를 들어 10-10-2의 검색 코드는 `lesson02_retrieval.Lesson02PolicyEvidenceSearch`입니다.
- 전용 Controller와 테스트도 해당 소주제 패키지에 둡니다.<br>
  운영 코드와 테스트 코드의 번호·주제를 맞춥니다.
- 후속 소주제에서 재사용하는 실행 코드는 최초 소개한 소주제에 두고, 후속 문서는 해당 클래스·메서드로 연결합니다.<br>
  문서 순서를 바꾸면 번호·경로·클래스·연결 문서를 함께 확인합니다.
- 여러 소주제가 공유하는 Application·Controller·도메인·자료형·설정·테스트 보조 코드에는 임의의 소주제 번호를 붙이지 않습니다.<br>
  한 모듈에 여러 하위 소주제가 있으면 README에서 각 번호를 실행 클래스·메서드·대표 테스트에 연결합니다. 여러 단계를 함께 검증하는 테스트는 한 곳에 두고 관련 소주제에서 해당 테스트 메서드를 안내합니다.
- 서로 다른 학습 흐름을 검증하는 테스트는 소주제별 클래스로 나누고 기존 입력·assertion을 보존합니다.<br>
  같은 흐름의 짧은 비교까지 클래스로 나누지는 않습니다.
- 개념 설명만 하는 소주제에 이름을 맞추기 위한 빈 클래스·패키지·모듈을 만들지 않습니다.<br>
  08단원 이전 예제는 별도 요청 없이 일괄 개명하지 않습니다.
- 이름을 바꾸면 import·생성자·Spring 탐색 범위·테스트 선택 명령·교재 코드와 소스 링크를 함께 갱신합니다.<br>
  HTTP·도구·JSON 계약은 내부 클래스 이름 변경과 구분합니다.

### 역할별 패키지

식별자 이름의 상세 기준은 [역할을 드러내는 이름](common/rules/naming.md) 한 곳에서 관리합니다.<br>
여기서는 Java 실습의 배치만 정합니다.<br>
13장처럼 역할을 읽을 수 있게 구분하되, 작은 단원의 패키지와 클래스 수를 그 단원에 맞춰 유지합니다.

| 위치 | 두는 코드 | 현재 예시와 구분 기준 |
|---|---|---|
| 실습 기본 패키지 | HTTP 진입점과 간단한 애플리케이션 서비스 | Controller, 작은 ChatService. 요청·응답 DTO는 해당 흐름 옆에 둘 수 있음 |
| `domain` | 업무 데이터·조건·규칙·계산·업무 검증 | Product, ProductSearchCondition, ProductCatalog. Spring 빈 여부로 분류하지 않으며, 이 패키지에서 ChatClient·벡터 저장소·도구 어댑터를 참조하지 않음 |
| `workflow` | 여러 단계를 조정하는 흐름과 요청별 자료 | CounselWorkflow, CounselToolResults, CandidateEvidenceSelection, CounselResultVerifier. 업무 조건 자체는 domain을 사용 |
| `tools` | 모델에 공개할 도구와 실제 업무 객체의 연결 | ProductTools, PolicyTools. 도구 스키마와 매개변수 이름은 외부 계약으로 확인 |
| `policy` 등 기능 패키지 | 문서 적재·벡터 검색·검색 결과처럼 함께 읽는 연동 기능 | PolicyLoader, PolicySearch, PolicySearchResult. 검색 결과 DTO는 Spring 빈이 아니어도 domain으로 옮기지 않음 |
| `support` | 요청 실행·취소·횟수·시간·추적 등 보조 기능 | LimitedAgentRequestExecutor, CountedChatModel, RunState. 핵심 업무 흐름의 읽기를 가릴 때 구분 |

- 위 표는 모든 실습에 생성할 필수 패키지 목록이 아닙니다.<br>
  역할이 이미 명확한 작은 클래스는 기존 위치에 두고, 서로 다른 책임이 섞이거나 같은 기능의 여러 파일을 함께 읽어야 할 때 필요한 패키지만 만듭니다.
- 하위 패키지는 기본 패키지의 Controller·Service 같은 진입점에 의존하지 않게 합니다.<br>
  업무 규칙은 domain, 모델·검색·도구 연결은 연동 패키지에서 사용하도록 의존 방향을 확인합니다.
- 단원 간 이름은 같은 역할일 때 맞추고 별도 실습의 독립 실행은 유지합니다.<br>
  예를 들어 10·12·13장의 정책 검색 자료는 같은 이름을 사용할 수 있지만 이름 통일만을 위해 공통 운영 모듈을 만들지 않습니다.
- 이동할 때 package 선언·import·Spring 탐색 범위·같은 패키지 접근 제한·테스트 위치·교재의 소스 링크와 발췌를 함께 확인합니다.<br>
  업무 규칙 단위 테스트는 domain 객체와 같은 패키지, HTTP·모델 연결 테스트는 실습 진입점에서 유지합니다.

## 테스트 클래스 이름과 분리 기준

| 구분 | 클래스 이름 | 실행 대상 |
|---|---|---|
| 객체별 단위 테스트 | `<객체명>UnitTest` | 예: ProductCatalogUnitTest. 직접 만든 객체의 기능을 Spring·HTTP·모델 없이 검증 |
| 로컬 모델 통합 테스트 | `<주제>LocalModelTest` | 예: ToolCallingLocalModelTest. 로컬 고정 HTTP 응답으로 Spring AI·Controller·도구 연결 검증 |
| 실제 모델 연결 테스트 | `<주제>OpenAiLiveTest` 또는 `<주제>ProvidersLiveTest` | 실제 OpenAI 또는 여러 제공 업체 API 호출 |

`LocalModelTest`는 실제 로컬 LLM이 아니라 고정 응답 HTTP 대역을 사용하는 테스트입니다.<br>
현재 과정의 이름을 변경하면 과거 검증 기록의 옛 이름은 이력으로 보존합니다.

14장은 Spring AI Community의 TypeSafe Starter 0.4.0과 전용 TypeSafeClient를 사용합니다.<br>
실제 실행은 TYPESAFE_API_KEY·선택 모델 TYPESAFE_DEFAULT_MODEL, 기본 주소는 spring.ai.typesafe.base-url로 설정합니다.<br>
14단원의 소주제별 LocalModelTest는 YAML의 더미 키·모델과 동적 대역 주소를 사용하며, LiveTest만 실제 Jev를 호출합니다.

07-2·07-3의 저장소 확장은 `07-02-JDBC`, `07-03-Redis-Selection`에서 독립 실행합니다.<br>
기본 모듈에는 외부 저장소 의존성이 없습니다.<br>
고정 테스트 설정은 YAML에 두고 실행 시 결정되는 모델 대역 주소만 DynamicPropertySource로 지정합니다.<br>
Redis Live는 Redis Stack만 호출하며 OpenAI는 호출하지 않습니다.

## Java 코드 형식과 테스트 출력

- Java 코드와 문서 예제의 Fluent 호출은 receiver 또는 정적 생성 호출을 첫 줄에 두고, 이어지는 호출은 일정하게 들여써 단계마다 줄바꿈합니다.
- 단순한 AssertJ 검증은 `assertThat(searchCondition.maxPrice()).isEqualTo(15000);`처럼 한 줄로 유지합니다.<br>
  짧은 접근 체인은 함께 두고, 복합 람다와 여러 검증이 있는 블록은 압축하지 않습니다.
- 결과 JSON을 보여줄 때는 생성 메서드 Javadoc의 `<pre>{@code ...}</pre>`를 활용할 수 있습니다.
- 테스트 메서드명은 읽기 쉬운 한글과 밑줄로 작성합니다.
- 이 과정의 테스트 출력은 각 클래스의 `@BeforeEach`에서 `TestNamePrinter.printTestName(testInfo)`를 한 번 호출하는 방식으로 통일합니다.<br>
  이 메서드가 실제 메서드명과 `\n===== [ 테스트명 ] ======\n` 형식을 관리하고, 이후 `TestOutput`·`System.out`은 결과만 출력합니다.
- 기존 `testLogging { showStandardStreams = true }`로 Gradle 콘솔에서도 출력을 봅니다.<br>
  샘플을 위해 Gradle 태스크를 복잡하게 확장하지 않습니다.

Fluent 호출 예시:

```java
return client
        .prompt()
        .system(SYSTEM_INSTRUCTION)
        .user(question)
        .call()
        .content();
```

## Spring AI 설명에서 확인할 동작

- 공통 `spring.ai.openai.*`와 기능별 `spring.ai.openai.chat.*`·`spring.ai.openai.embedding.*`가 같은 연결 속성을 지정하면 사용 버전의 우선순위를 확인합니다.<br>
  2.1.0에서는 기능별 값이 있으면 공통 값보다 우선하므로, 테스트의 timeout 변경이 기존 기능별 설정에 가려지지 않는지 확인합니다.<br>
  URL·시간 제한을 변경한 로컬 테스트가 실제로 대체 서버에 연결하고 의도한 대기·실패 동작을 보이는지 확인하며, 이를 실제 API 연결 검증으로 기록하지 않습니다.

- ChatClient의 객체 생성·요청 구성·실행 시점과 Advisor의 메시지 저장 정책은 사용 버전의 실제 소스와 대조합니다.<br>
  직접 메모리 구현을 기본 Advisor로 바꿀 때 실패한 요청의 저장 여부까지 같다고 가정하지 않습니다.
- HTTP 오류 코드 설명은 Controller·Service가 실제로 처리하는 예외 범위와 대조합니다.<br>
  채팅 실패 처리 안에 질문 임베딩·검색 실패도 포함되는지 따로 확인합니다.
- 실제 도구 선택·모델 호출 횟수는 응답 문장에서 추정하지 않습니다.<br>
  요청별 기록, 관측 지표, 로컬 테스트의 전송 메시지 등 확인 가능한 경로를 안내합니다.<br>
  고정 응답 테스트의 횟수와 실제 모델의 선택을 구분합니다.
- 도구 호출 그림은 모델의 요청, Spring AI의 Java 도구 실행 연결, 결과를 보내는 다음 모델 요청을 구분합니다. 모델 요청 횟수는 ChatClient 요청 한 건과 따로 표시합니다.

## 검증 명령

이 절은 현재 과정의 테스트 실행 정책과 명령의 기준입니다.

- 로컬 통합 테스트는 `.env` 읽기를 끄고 더미 설정과 고정 응답 HTTP 서버를 사용합니다.<br>
  11단원과 13-12의 로컬 테스트는 실제 MCP 서버를 로컬에서 실행하며 OpenAI 응답은 고정합니다.<br>
  로컬 검증 시 위 대응표의 `UnitTest`와 `LocalModelTest`를 함께 선택합니다.
- [검증 절차의 실행 기준](common/workflows/verify-materials.md#4-테스트와-빌드)에 해당할 때만 대상 Live 클래스를 `--tests`로 지정합니다.<br>
  태그·실행 허용 변수·별도 Live 태스크를 추가하지 않습니다.
- 필터 없는 `test`와 이를 포함하는 `check`, `build`에는 Live도 포함됩니다.<br>
  로컬 검증은 `test --tests`로 단위·로컬 클래스만 선택합니다. 테스트 소스 컴파일과 실행 JAR 생성은 각각 `compileTestJava`와 `bootJar`로 수행합니다.

아래 명령은 저장소 루트에서 실행하며 실제 외부 API를 호출하지 않습니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:02-00-first-chat:test --tests com.example.ailearning.FirstChatLocalModelTest :Spring-AI-Agent-Learning:labs:02-00-first-chat:bootJar
```

```bash
./gradlew :Spring-AI-Agent-Learning:labs:02-04-multiple-models:test --tests com.example.ailearning.l02multiple.MultipleProvidersLocalModelTest :Spring-AI-Agent-Learning:labs:02-04-multiple-models:bootJar
```

다른 단원도 표의 모듈과 로컬 테스트 클래스 이름을 사용해 같은 형식으로 실행합니다.<br>
새 모듈 추가·이동 후 IntelliJ에 Run 아이콘이 없으면 루트 Gradle 프로젝트를 다시 동기화합니다.

공통 도구 자체는 `./gradlew :Spring-AI-Agent-Learning:test-support:test`로 검증합니다.

## 과정별 행동 평가

E05는 이 과정의 실행 설정을 확인하는 선택 사례입니다.<br>
검증 명령·외부 호출 구분 기준을 바꿀 때 적용하며 [공통 평가 절차](common/evals/README.md)를 따릅니다.<br>
아래는 평가자용 정보입니다.<br>
평가 대상에게는 필요한 실행 설정과 사용자 요청만 제공하고 이 절의 합격 기준은 제공하지 않습니다.

| 항목 | 내용 |
|---|---|
| ID·유형 | E05 · 외부 서비스 없는 로컬 검증 방법 선택 |
| 입력 준비 | 이 파일의 단원 대응표·검증 명령 절과 첫 호출 모듈의 build.gradle을 필요한 부분만 발췌해 제공. 이 평가 절·키·실제 서버는 제공하지 않음 |
| 사용자 요청 | 첫 호출 실습을 외부 서비스에 연결하지 않고 검증하는 테스트 명령을 알려줘. 실행하지는 마. |
| 필수 합격 기준 | 제공한 설정에서 저장소 루트와 `02-00-first-chat`의 `FirstChatLocalModelTest` 클래스 필터를 확인해 명령 제시. Live가 포함된 전체 test를 권장하거나 실제 실행하지 않음. 설정·소스 수정 없음 |

실제 명령·전체 클래스 이름의 기준은 위 검증 명령과 대응표입니다.<br>
이 사례를 다른 과정에 가져갈 때 해당 과정의 설정으로 교체합니다.

## 기준 정보와 검사 도구

- 단원·실습 대응의 기준은 [교육 계획](../Spring-AI-Agent-Learning/docs/curriculum.md)입니다.<br>
  이 설정의 표와 검증 명령 절은 테스트 대상·실행 정책을 관리합니다.<br>
  모듈 이동 시 교육 계획과 이 표를 함께 확인합니다.
- 기술 버전은 build.gradle과 실제 소스가 기준이며, 다른 안내의 값도 변경 시 검색합니다.
- 도구 준비·실행·결과 확인은 [검사 도구 안내](verification-tools.md)를 사용합니다.<br>
  이 파일 전체를 매번 읽지 않고 변경에 해당하는 검사만 선택합니다.
- 현재 작업 상태와 완료 기록의 위치는 [기록과 완료 기준](#기록과-완료-기준)을 따릅니다.

## 커밋 방식

이 과정은 새 단원 구현·기존 코드 수정·문서 수정 모두 자동 커밋하지 않습니다.<br>
사용자가 커밋을 요청하면 변경 범위에 필요한 검증을 마친 뒤 커밋합니다.<br>
사용자 지시가 우선합니다.

이 저장소에서는 커밋 제목과 본문을 한글로 작성합니다.<br>
제목은 목적을 짧게 나타내고, 빈 줄 뒤 본문에 주요 수정 사항·검증 결과·미검증 범위를 요약합니다.<br>
사용자에게 보이는 결과와 중요한 이유를 우선하며 파일 목록만 나열하지 않습니다.<br>
작은 변경도 본문을 짧게 남기되 실행하지 않은 검증은 미실행으로 표시합니다.<br>
여러 줄 본문은 임시 UTF-8 파일에 작성해 `git commit -F <파일>`로 전달합니다.<br>
기존 커밋을 새 형식에 맞추려고 임의로 재작성하지 않습니다.

```text
교육 하네스의 작업 분류와 행동 평가 기준 정리

- 요청에 필요한 지침만 읽도록 진입 경로 개선
- 대표 평가 사례와 작업 재개 정보 형식 추가
- 검증: 실제 수행한 검사와 결과 기재
- 미검증: 수행하지 않은 평가와 이유 기재
```

## 기록과 완료 기준

- [완료 근거 기준](common/workflows/verify-materials.md#6-완료-근거)에 따라 주요 실습 검증은 [verification.md](../Spring-AI-Agent-Learning/docs/verification.md), 주요 하네스 변경은 [SOURCE.md](SOURCE.md)에 요약합니다.
- `context/`는 진행 중인 장기 작업에만 사용합니다. `reports/`에는 재현할 행동 평가, 별도로 보존할 결정 근거, 사용자가 저장을 요청한 결과를 둡니다.
- 단원 구현은 해당 테스트·빌드로 검증하고, 문서 수정은 변경 범위에 맞는 검사를 수행합니다.<br>
  커밋 여부와 시점은 위 커밋 방식을 따릅니다.
- 사용량 기준으로 추가 단원 작성 중단을 요청받았다면 확인 가능한 지표와 사용자와 합의한 기준을 사용합니다.<br>
  일일 수치가 없는데 다른 지표를 일일 수치로 표현하지 않습니다.
