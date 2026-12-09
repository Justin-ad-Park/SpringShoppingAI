# Spring AI 실습서 목차

Java로 Spring 애플리케이션을 만들어 본 개발자를 위한 실습서입니다. 한 쇼핑 상담을 예로 삼아 Spring AI가 모델을 호출하고, 도구·메모리·검색을 연결하는 방식을 배웁니다.

> **고객** “배송비 포함 3만원 이하 음료를 추천하고 미개봉 반품 기간도 알려줘.”
>
> **상담 앱** 허브티의 총액은 15,000원이고, 미개봉 상품은 수령 후 7일 이내 반품할 수 있다고 안내합니다.

기본 상담 실습에서 Java가 상품 금액과 실제로 찾은 정책을 확인하고 위 답을 조립합니다. 처음에는 모델에 질문을 한 번 보내는 곳부터 시작합니다. 저장소 루트에서 Java 21과 Gradle Wrapper로 필수 실습을 실행할 수 있습니다. [02. 첫 모델 호출](lessons/02-first-call.md) · [실행 환경](run-guide.md)

## 처음 읽는 순서

- **첫 모델 호출** · [00](lessons/00-llm-and-spring-ai.md) → [01](lessons/01-setup.md) → [02](lessons/02-first-call.md)
- **메시지와 에이전트** · [03](lessons/03-chatclient-and-prompts.md) → [04](lessons/04-structured-output.md) → [05](lessons/05-tool-calling.md) → [06](lessons/06-workflow-agent.md)
- **대화와 문서 근거** · [07](lessons/07-chat-memory.md) → [08](lessons/08-advisors.md) → [09](lessons/09-00-embeddings-search.md) → [10](lessons/10-rag.md)
- **쇼핑 상담 통합** · [13](lessons/13-shopping-agent.md)의 기본 실습부터 시작합니다. 원격 도구는 [11](lessons/11-mcp-workflow-agent.md), 평가·관측은 [12](lessons/12-evaluation.md), 의사결정 모델은 [14](lessons/14-jev.md)·[15](lessons/15-ollama-decisions.md)에서 선택해 읽습니다.

## 전체 단원과 부주제

단원과 부주제 번호는 교재 제목과 같습니다. 실습 모듈명과 실행 방법은 각 교재에서 확인할 수 있습니다.

### [00. LLM과 Spring AI는 각각 무엇을 할까?](lessons/00-llm-and-spring-ai.md)

- [00 보충 1. 프롬프트·메시지·역할 이해하기](lessons/00-llm-and-spring-ai/01-prompt-and-messages.md)
- 선택 읽기 · [기존 Spring 쇼핑몰의 AI 에이전트에 Spring AI를 선택한 이유](lessons/00-llm-and-spring-ai/02-WhySpringAI.md)
- 선택 읽기 · [Spring AI와 LangChain: 어떤 기준으로 선택할까?](lessons/00-llm-and-spring-ai/01-SpringAIvsLangChain.md)

### [01. 환경과 프로젝트 준비](lessons/01-setup.md)

### [02. 첫 모델 호출: 질문 하나와 문자열 응답](lessons/02-first-call.md)

- [02-1. ChatService 생성자에 OpenAI용 Builder가 전달되기까지](lessons/02-first-call/01-constructor-injection.md)
- [02-2. 테스트 코드 읽기 (선택)](lessons/02-first-call/02-test-code.md)
- [02-3. 실제 모델 호출](lessons/02-first-call/03-live-model-call.md)
- [02 보충 4. 서로 다른 제공 업체의 모델을 함께 사용하기](lessons/02-first-call/04-multiple-models.md)
- [02 보충 5. 모델 요청 타임아웃과 재시도](lessons/02-first-call/05-model-timeout-retry.md)

### [03. ChatClient, 메시지, 프롬프트 이해하기](lessons/03-chatclient-and-prompts.md)

### [04. 구조화 응답: record로 받고 값 검증하기](lessons/04-structured-output.md)

- [04-0. Spring Boot가 준비해 주는 웹 실행 환경](lessons/04-structured-output/00-web-request-basics.md)
- [04-1. entity() 변환 실패가 HTTP 500이 되는 과정](lessons/04-structured-output/01-entity-conversion-500.md)
- [04-2. validate()의 예외가 HTTP 422가 되는 과정](lessons/04-structured-output/02-value-validation-422.md)
- [04-3. @NotBlank 입력 검증이 HTTP 400이 되는 과정](lessons/04-structured-output/03-input-validation-400.md)

### [05. Tool Calling: 모델이 요청하고 Java가 실행한다](lessons/05-tool-calling.md)

- [05-1. 모델 없이 상품 서비스를 호출하기](lessons/05-tool-calling/01-java.md)
- [05-2. Java 메서드를 도구로 제공하기](lessons/05-tool-calling/02-tools.md)
- [05-3. 도구 결과가 모델로 돌아가는 과정](lessons/05-tool-calling/03-loop.md)
- [05-4. Spy로 실제 도구 호출 순서와 인자 검증하기](lessons/05-tool-calling/04-spy-and-inorder.md)
- [05 보충 5. Spring AI로 도구 호출 횟수 제한하기](lessons/05-tool-calling/05-tool-call-limits.md)

### [06. Workflow와 Agent: 다음 행동을 누가 결정할까?](lessons/06-workflow-agent.md)

- [06-1. Java가 순서를 정하는 Workflow](lessons/06-workflow-agent/01-workflow.md)
- [06-2. 모델이 다음 도구를 고르는 Agent](lessons/06-workflow-agent/02-agent.md)
- [06-3. 고정 조건과 모델의 도구 선택 결합하기](lessons/06-workflow-agent/03-hybrid.md)
- [06-4. 테스트 검증 코드 읽기 (선택)](lessons/06-workflow-agent/04-test-assertions.md)

### [07. 대화 메모리: 이전 질문과 답변을 다음 프롬프트에 다시 담기](lessons/07-chat-memory.md)

- [07-1. 이전 대화와 저장소 생성·연결](lessons/07-chat-memory/01-messages.md)
- [07-2. JDBC 자동 구성: 독립 앱으로 저장소 연결하기](lessons/07-chat-memory/02-jdbcRepository.md)
- [07-3. YAML로 Redis 또는 InMemory 선택하기](lessons/07-chat-memory/03-RepositorySelection.md)
- [07-4. 메시지 조회·전달·저장 연결하기](lessons/07-chat-memory/04-store.md)
- [07-5. 대화 구분·삭제·메시지 창 관찰](lessons/07-chat-memory/05-isolation.md)
- [07-6. 상용 서비스의 대화 저장과 재사용](lessons/07-chat-memory/06-production-memory.md)
- [07-7. 의도에 따라 대화 저장소 선택하기 (선택 실습)](../labs/07-07-runtime-memory/README.md)
- [07 보충 1. 기본 시스템 메시지와 메시지 창](lessons/07-add1-메지시_추가개념.md)

### [08. Advisor: AI 호출에 필요한 공통 기능 연결하기](lessons/08-advisors.md)

- [08-1. 기본 제공 Advisor로 요청·응답 로그 남기기](lessons/08-advisors/01-built-in.md)
- [08-2. 모든 요청의 기본 설정과 이번 요청의 추가 설정](lessons/08-advisors/02-registration.md)
- [08-3. 메모리 Advisor로 후속 대화 연결하기](lessons/08-advisors/03-memory.md)
- [08-4. Advisor 하나의 요청 전·응답 후 처리](lessons/08-advisors/04-chain.md)
- [08-5. 두 Advisor의 order와 반환 순서](lessons/08-advisors/05-advisor-order.md)
- [08-6. 도구 실행 결과로 모델에 다시 요청하기](lessons/08-advisors/06-tool-loop.md)
- [08-7. 도구 반복을 기준으로 Advisor 배치하기](lessons/08-advisors/07-tool-loop-order.md)
- [08-8. 메모리 Advisor의 order와 저장 메시지 비교하기](lessons/08-advisors/08-memory-advisor-order.md)
- [08-9. 세션 메모리에서 도구 메시지 확인하기 (선택)](lessons/08-advisors/09-session-memory.md)

### [09. 임베딩과 검색: 텍스트를 숫자로 비교하기](lessons/09-00-embeddings-search.md)

- [09-1. 텍스트를 숫자 배열로 표현하기](lessons/09-00-embeddings-search/01-vectors.md)
- [09-2. 문서를 넣고 query와 topK로 검색하기](lessons/09-00-embeddings-search/02-store.md)
- [09-3. 검색 결과와 필터 실험](lessons/09-00-embeddings-search/03-search.md)
- [09 보충 1. DJL 로컬 임베딩: 내 PC에서 한국어 문서를 벡터로 바꾸기](lessons/09-01-djl-embeddings.md)
  - [09 보충 1-1. 로컬 임베딩 모델 준비](lessons/09-01-djl-embeddings/01-model-setup.md)
  - [09 보충 1-2. DJL로 질문과 문서를 벡터로 바꾸기](lessons/09-01-djl-embeddings/02-vectors.md)
  - [09 보충 1-3. DJL 임베딩을 Spring AI에 연결하기](lessons/09-01-djl-embeddings/03-spring-ai.md)
  - [09 보충 1-4. 로컬 모델로 정책 문서 검색하기](lessons/09-01-djl-embeddings/04-search.md)

### [10. RAG: 검색한 문서를 근거로 답하기](lessons/10-rag.md)

- [10-0. Spring AI의 Document 이해하기](lessons/10-rag/00-document.md)
- [10-1. 제공되는 Reader·Splitter로 검색 자료 준비하기](lessons/10-rag/01-standard-indexing.md)
- [10-2. 검색과 프롬프트 조립을 Advisor에 맡기기](lessons/10-rag/02-standard-advisor.md)
- [10-03-01. 파일 출처를 붙이고 토큰 수로 나누기](lessons/10-rag/03-01-standard-indexing-extension.md)
- [10-03-02. 정책 제목별로 나누고 항목 출처 붙이기](lessons/10-rag/03-02-custom-indexing.md)
- [10-4. 검색한 정책을 모델에 보내 답변 만들기](lessons/10-rag/04-custom-generation.md)
- [10-5. 출처를 확인하고 답변을 보류하기](lessons/10-rag/05-evidence.md)
- [10-6. 이전 대화를 참고해 검색 질문 만들기](lessons/10-rag/06-follow-up-search.md)
- [10-7. 변경된 정책을 VectorStore에 업데이트하기](lessons/10-rag/07-policy-reload.md)
- [10-8. 모듈형 RAG로 쇼핑 정책 근거 고르기](lessons/10-rag/08-modular-rag.md)
- [10-9. Qdrant에서 정책 유형으로 벡터 검색 범위 좁히기](lessons/10-rag/09-keyword-metadata.md)
  - [10-9 보충. Spring AI로 문서 키워드 추출하기](lessons/10-rag/09-keyword-metadata/keyword-enrichment.md)
  - [10-9 보충. 조건을 맞춰 Qdrant 검색 시간 비교하기](lessons/10-rag/09-keyword-metadata/search-performance.md)
- [10-10. 고객 질문에 답할 정책 찾기: 재정렬과 근거 기반 답변](lessons/10-rag/10-policy-evidence.md)
  - [10-10-1. 답변 가능한 정책 문서 만들기](lessons/10-rag/10-policy-evidence/01-policy-documents.md)
  - [10-10-2. 검색 후보에서 답변 근거 재정렬하기](lessons/10-rag/10-policy-evidence/02-retrieval-reranking.md)
  - [10-10-3. 선정한 정책으로 답변 만들기](lessons/10-rag/10-policy-evidence/03-grounded-answer.md)
  - [10-10-4. 답변에 적힌 출처 확인하기](lessons/10-rag/10-policy-evidence/04-verify-citations.md)
  - [10-10-5. 이전 대화로 후속 질문 보완하기 (확장)](lessons/10-rag/10-policy-evidence/05-follow-up-question.md)

### [11. MCP 도구를 사용하는 Workflow·Agent·Hybrid](lessons/11-mcp-workflow-agent.md)

- [11-1. MCP는 무엇을 연결할까?](lessons/11-mcp-workflow-agent/01-connection.md)
- [11-2. 모델 없이 MCP 도구 호출하기](lessons/11-mcp-workflow-agent/02-direct-call.md)
- [11-2 보충. 원격 도구를 모델이 선택하도록 연결하기](lessons/11-mcp-workflow-agent/02-provider-model.md)
- [11-3. Workflow: Java가 도구 호출 순서를 정하기](lessons/11-mcp-workflow-agent/03-workflow.md)
- [11-4. Agent: 모델이 MCP 도구를 선택하기](lessons/11-mcp-workflow-agent/04-agent.md)
- [11-5. Hybrid: Java의 검증과 모델의 도구 선택 결합](lessons/11-mcp-workflow-agent/05-hybrid.md)
- [11-6. 같은 요청으로 세 방식 비교하기](lessons/11-mcp-workflow-agent/06-compare.md)
- [11-7. 원격 도구의 권한과 실패 처리](lessons/11-mcp-workflow-agent/07-production-mcp.md)

### [12. 평가와 운영 기초: 좋아졌는지 어떻게 확인할까?](lessons/12-evaluation.md)

- [12-1. 고정 사례와 품질 평가의 기준](lessons/12-evaluation/01-cases.md)
- [12-2. Evaluator로 답변을 평가하는 모델 호출하기](lessons/12-evaluation/02-model-judge.md)
- [12-3. 응답 한 번에서 답변과 토큰 사용량 읽기](lessons/12-evaluation/03-usage.md)
- [12-4. Actuator로 모델 호출과 토큰 지표 관찰하기](lessons/12-evaluation/04-actuator.md)
- [12-5. 실패·지연·재시도 관찰](lessons/12-evaluation/05-failures.md)
- [12-6. 평가 결과로 변경을 판단하고 운영에서 관찰하기](lessons/12-evaluation/06-production-evaluation.md)
- [12-7. 검색 결과와 답변을 따로 평가하기](lessons/12-evaluation/07-retrieval-and-generation.md)

### [13. 작은 쇼핑 상담 Agent — 배운 개념 연결하기](lessons/13-shopping-agent.md)

- [13-1. 통합하기 전에 책임 지도 그리기](lessons/13-shopping-agent/01-map.md)
- [13-2. 의도 추출과 허용 도구 선택](lessons/13-shopping-agent/02-intent.md)
- [13-3. 조회한 사실로 최종 결과 확인](lessons/13-shopping-agent/03-verify.md)
- [13-4. 검증 결과를 저장하고 후속 질문 처리하기](lessons/13-shopping-agent/04-conversation.md)
- [13-5. AWS 예제를 참고해 대분류·소분류 의도 분류하기](lessons/13-shopping-agent/05-intent-classification.md)
- [13-6. 같은 질문으로 의도 분류 모델 비교하기](lessons/13-shopping-agent/06-intent-quality-evaluation.md)
- [13-7. 상담 예제를 상용 기능으로 확장할 때의 경계](lessons/13-shopping-agent/07-production-agent.md)
- [13-8. 상담 전체의 모델 요청 수와 대기 시간 제한하기](lessons/13-shopping-agent/08-execution-limits.md)
- [13-9. 복합 요청에서 빠진 결과 확인하기](lessons/13-shopping-agent/09-result-completeness.md)
- [13-10. 상품 추천과 반품 안내를 한 질문에서 처리하기](lessons/13-shopping-agent/10-shopping-and-return.md)
- [13-11. 모델이 질문하고 도구를 선택하는 쇼핑 Agent](lessons/13-shopping-agent/11-model-led-shopping-agent.md)
- [13-12. 쇼핑 Agent에 기존 MCP 서버 연결하기](lessons/13-shopping-agent/12-mcp-shopping-agent.md)

### [14. Jev: 고객 메시지를 선택·점수·확률로 판단하기](lessons/14-jev.md)

- [14-1. Choice로 쇼핑 의도 분류하기](lessons/14-jev/01-choice-intent.md)
- [14-2. Score로 상담 우선순위 정하기](lessons/14-jev/02-score-priority.md)
- [14-3. Noul로 상담원 연결 요청 판별하기](lessons/14-jev/03-noul-human-support.md)

### [15. Ollama: 내 PC의 모델로 고객 요청 판단하기](lessons/15-ollama-decisions.md)

- [15-1. Ollama를 설치하고 로컬 의사결정 모델 준비하기](lessons/15-ollama-decisions/01-install-and-run.md)
- [15-2. Choice로 쇼핑 의도 분류하기](lessons/15-ollama-decisions/02-customer-decisions.md)
- [15-3. Yes/No로 상담원 연결 요청 판단하기](lessons/15-ollama-decisions/03-yes-no.md)
- [15-4. Score로 상담 시급성 평가하기](lessons/15-ollama-decisions/04-score.md)
- [15-5. 여러 질문을 한 번에 보내기](lessons/15-ollama-decisions/05-multiple-questions.md)
- [15-6. 주문 정보와 고객 메시지를 함께 전달하기](lessons/15-ollama-decisions/06-fields-input.md)

## 더 읽기

### 원격 도구로 옮기기

06단원 뒤에 [11-1 MCP 연결](lessons/11-mcp-workflow-agent/01-connection.md), [11-2 직접 호출](lessons/11-mcp-workflow-agent/02-direct-call.md), [11-2 보충 모델에 도구 연결](lessons/11-mcp-workflow-agent/02-provider-model.md)을 읽습니다. 13단원 기본 상담을 실행했다면 [13-11 로컬 도구를 고르는 Agent](lessons/13-shopping-agent/11-model-led-shopping-agent.md)와 [13-12 MCP Agent](lessons/13-shopping-agent/12-mcp-shopping-agent.md)를 비교할 수 있습니다.

### 품질과 운영 판단

10단원에서 검색과 답변 생성을 익힌 뒤 [12-7 검색 결과와 답변 평가](lessons/12-evaluation/07-retrieval-and-generation.md)를 읽습니다. 모델 요청의 속도와 실패를 확인하려면 [12-4 호출 지표](lessons/12-evaluation/04-actuator.md), [12-5 실패·지연·재시도](lessons/12-evaluation/05-failures.md)로 이어집니다.

### 모델의 판단을 별도 기능으로 만들기

04단원의 구조화 응답을 배운 뒤 [13-5 계층형 의도 분류](lessons/13-shopping-agent/05-intent-classification.md)와 [13-6 모델별 분류 평가](lessons/13-shopping-agent/06-intent-quality-evaluation.md)를 읽을 수 있습니다. 이어서 [14 Jev](lessons/14-jev.md) 또는 [15 로컬 Ollama](lessons/15-ollama-decisions.md)에서 판단값을 받는 방법을 비교합니다.

### 실행 환경·저장소·로컬 모델

첫 모델 호출 뒤에는 02단원의 다중 모델 연결과 타임아웃·재시도 보충을, 도구 호출을 배운 뒤에는 05단원의 호출 제한 보충을 읽습니다. 대화 메모리를 배운 뒤에는 07단원의 저장소 보충을, 벡터 검색을 배운 뒤에는 09단원의 DJL 보충을 실행할 수 있습니다.

## 주제로 찾아보기

| 찾는 질문이나 증상 | 읽을 절 |
|---|---|
| Spring Boot가 `ChatClient.Builder`를 어디서 준비할까? | [02-1 생성자에 주입되는 과정](lessons/02-first-call/01-constructor-injection.md) |
| `defaultSystem()`에 요청의 `system()`을 더하면? | [03 기본 시스템 지시 바꾸기](lessons/03-chatclient-and-prompts.md#4-모든-요청에-사용할-기본-시스템-메시지-설정하기) |
| 400·422·500 중 왜 이 상태가 나왔을까? | [04 응답 변환과 검증 실패](lessons/04-structured-output.md#5-실패는-테스트로-확인하기) |
| 한 번 질문했는데 모델이 왜 두 번 호출될까? | [05-3 도구 결과를 돌려보내기](lessons/05-tool-calling/03-loop.md) |
| 대화 메모리에 도구 메시지가 없을까? | [08-8 메모리 Advisor의 배치](lessons/08-advisors/08-memory-advisor-order.md) |
| 검색 결과가 0건인데 모델이 호출될까? | [10-2 두 구현의 모델 호출 비교](lessons/10-rag/02-standard-advisor.md#테스트-2-검색-결과가-없을-때-두-구현의-모델-호출-비교하기) |
| 문구 검사를 통과했는데 답이 틀릴까? | [12-7 검색과 답변을 따로 평가하기](lessons/12-evaluation/07-retrieval-and-generation.md) |
| 추천 상품은 맞는데 반품 안내가 빠졌을까? | [13-9 복합 요청의 누락 확인](lessons/13-shopping-agent/09-result-completeness.md) |

[교재를 읽고 테스트를 확인하는 방법](learning-guide.md) · [실행 환경](run-guide.md) · [외부 자료](references.md)
