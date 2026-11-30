# Spring AI 실습서 목차

Java로 Spring 애플리케이션을 만들어 본 개발자를 위한 실습서입니다. 같은 쇼핑 상담을 좁은 문제부터 구현해 봅니다.

> **고객** “배송비 포함 3만원 이하 음료를 추천하고 미개봉 반품 기간도 알려줘.”
>
> **상담 앱** 허브티의 총액은 15,000원이고, 미개봉 상품은 수령 후 7일 이내 반품할 수 있다고 안내합니다.

기본 상담 실습에서 Java가 상품 금액과 실제로 찾은 정책을 확인하고 위 답을 조립합니다. 처음에는 모델에 질문을 한 번 보내는 곳부터 시작합니다. 저장소 루트에서 Java 21과 Gradle Wrapper로 필수 실습을 실행할 수 있습니다. [첫 번째 실습](book/01-first-model-request.md) · [실행 환경](run-guide.md)

## 처음 읽는 순서

1. [모델에 질문 한 번 보내기](book/01-first-model-request.md) — HTTP 200과 모델에 전달된 질문 한 건을 확인합니다.
2. [메시지를 바꾸고 Java 값으로 받기](book/02-messages-and-values.md) — 실제로 전송된 시스템 지시와 응답을 변환한 record를 읽습니다.
3. [상품 도구를 실행하기](book/03-product-tools.md) — 직접 Java로 조회하는 경우와 모델이 같은 도구를 요청하는 경우를 비교합니다.
4. [다음 일을 누가 결정하는가](book/04-workflow-and-agent.md) — 같은 금액 조건에서 Workflow, Agent, Hybrid가 처리하는 범위를 나눠 봅니다.
5. [후속 질문을 기억하고 호출을 관찰하기](book/05-memory-and-advisors.md) — 다음 모델 요청이 이전 대화를 받는 경로와 Advisor가 저장하는 시점을 확인합니다.
6. [질문에 맞는 정책을 찾기](book/06-policy-search.md) — “운송 요금”을 문자열과 벡터로 각각 검색합니다.
7. [정책을 근거로 답하거나 보류하기](book/07-grounded-answers.md) — 검색, 생성, 출처 확인 각각이 실패하는 경우를 실행합니다.
8. [쇼핑 상담 한 건을 끝까지 검증하기](book/08-complete-counsel.md) — 상품과 반품 안내를 확인하고, 올바른 값과 빠짐없는 답변을 구분합니다.

## 더 읽기

### 원격 도구로 옮기기

4단원 뒤 [MCP 연결](lessons/11-mcp-workflow-agent/01-connection.md) → [모델 없이 직접 조회](lessons/11-mcp-workflow-agent/02-direct-call.md) → [모델이 원격 도구를 선택](lessons/11-mcp-workflow-agent/02-provider-model.md) 순으로 읽습니다. [세 가지 실행 방식 비교](lessons/11-mcp-workflow-agent/06-compare.md)와 [원격 장애·권한](lessons/11-mcp-workflow-agent/07-production-mcp.md)이 뒤따릅니다.

8단원 뒤에는 [복합 요청을 Workflow로 처리](lessons/13-shopping-agent/10-shopping-and-return.md)하고 [Agent가 질문과 도구를 선택](lessons/13-shopping-agent/11-model-led-shopping-agent.md)하는 예제를 비교합니다. 다음으로 [같은 세 상담의 MCP 버전](lessons/13-shopping-agent/12-mcp-shopping-agent.md)을 실행할 수 있습니다.

### 품질과 운영 판단

7단원 뒤 [모델로 답변 평가하기](lessons/12-evaluation/02-model-judge.md), [토큰 사용량](lessons/12-evaluation/03-usage.md), [Actuator](lessons/12-evaluation/04-actuator.md), [모델 호출 실패 분류](lessons/12-evaluation/05-failures.md)를 읽습니다. 운영 단계의 [RAG](lessons/10-rag/06-production-rag.md), [평가](lessons/12-evaluation/06-production-evaluation.md), [상담 서비스의 경계](lessons/13-shopping-agent/07-production-agent.md), [상담 실행 제한과 추적](lessons/13-shopping-agent/08-execution-limits.md)은 각각 어떤 동작을 운영에서 추가로 확인할지 다룹니다.

### 모델의 판단을 별도 기능으로 만들기

2단원 뒤 [계층형 의도 분류](lessons/13-shopping-agent/05-intent-classification.md), 7단원 뒤 [모델별 분류 품질 평가](lessons/13-shopping-agent/06-intent-quality-evaluation.md)를 읽습니다. 그다음 [Jev](lessons/14-jev.md) 또는 [로컬 Ollama](lessons/15-ollama-decisions.md)로 의도, 점수, 추가 지원 여부를 판단하는 실습을 선택할 수 있습니다.

### 실행 환경·저장소·로컬 모델

- 첫 호출을 해 본 뒤 [여러 모델 연결](lessons/02-first-call/04-multiple-models.md), [타임아웃과 재시도](lessons/02-first-call/05-model-timeout-retry.md), [Spring AI 선택 기준](lessons/00-llm-and-spring-ai/02-WhySpringAI.md), [LangChain과의 비교](lessons/00-llm-and-spring-ai/01-SpringAIvsLangChain.md)
- 도구 호출을 해 본 뒤 [실제 도구 호출 기록](lessons/05-tool-calling/04-spy-and-inorder.md), [도구 반복 상한](lessons/05-tool-calling/05-tool-call-limits.md)
- 대화 메시지를 넘겨 본 뒤 [메시지 창의 동작](lessons/07-add1-메지시_추가개념.md), [JDBC 저장](lessons/07-chat-memory/02-jdbcRepository.md), [Redis와 인메모리 선택](lessons/07-chat-memory/03-RepositorySelection.md), [요청마다 저장소 선택](../labs/07-07-runtime-memory/README.md), [대화 저장 설계](lessons/07-chat-memory/06-production-memory.md)
- 관련 정책을 찾아 본 뒤 [DJL 로컬 임베딩](lessons/09-01-djl-embeddings.md), [후속 질문의 검색어 보완](lessons/10-rag/07-follow-up-search.md)

## 주제로 찾아보기

| 찾는 질문이나 증상 | 읽을 절 |
|---|---|
| Spring Boot가 `ChatClient.Builder`를 어디서 준비할까? | [생성자에 주입되는 과정](lessons/02-first-call/01-constructor-injection.md) |
| `defaultSystem()`에 요청의 `system()`을 더하면? | [기본 시스템 지시 바꾸기](lessons/03-chatclient-and-prompts.md) |
| 400·422·500 중 왜 이 상태가 나왔을까? | [Java 값으로 받기](book/02-messages-and-values.md) |
| 한 번 질문했는데 모델이 왜 두 번 호출될까? | [도구 결과를 돌려보내기](book/03-product-tools.md) |
| 대화 메모리에 도구 메시지가 없을까? | [08-8 메모리 Advisor의 배치](lessons/08-advisors/08-memory-advisor-order.md) |
| 검색 결과가 0건인데 모델이 호출될까? | [근거가 없을 때 호출 여부](book/07-grounded-answers.md) |
| 문구 검사를 통과했는데 답이 틀릴까? | [검색과 답변을 따로 평가하기](lessons/12-evaluation/07-retrieval-and-generation.md) |
| 추천 상품은 맞는데 반품 안내가 빠졌을까? | [통합 상담의 누락 확인](book/08-complete-counsel.md) |

실습 명령과 옵션은 각 단원에서 연결한 모듈 README에서 찾습니다. [교재를 읽고 테스트를 확인하는 방법](learning-guide.md) · [외부 자료](references.md)
