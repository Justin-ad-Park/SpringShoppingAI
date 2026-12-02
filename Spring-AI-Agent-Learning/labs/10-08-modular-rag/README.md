# 실습 10-08. 모듈형 RAG로 쇼핑 정책 근거 고르기

[10-08 교재](../../docs/lessons/10-rag/08-modular-rag.md) · [Lesson08ModularRagService](src/main/java/com/example/ailearning/l10modular/lesson08_modular/Lesson08ModularRagService.java)

“며칠 전에 받은 상품인데 상자를 안 열었어요. 반품 신청은 언제까지 할 수 있나요?”를 질문합니다.<br>
Spring AI의 `RetrievalAugmentationAdvisor`가 질문을 재작성하고 확장한 뒤 검색합니다. Jev로 목차를 제외하고 남은 정책을 재정렬해, 한 건의 정책을 원래 질문과 함께 최종 답변 모델에 전달합니다.

## 테스트

저장소 루트에서 실행합니다. 아래 명령은 OpenAI·Jev 대역을 사용하므로 API 키가 필요 없습니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-08-modular-rag:test --tests '*Lesson08ModularRagLocalModelTest'
```

[로컬 테스트](src/test/java/com/example/ailearning/l10modular/lesson08_modular/Lesson08ModularRagLocalModelTest.java)에서는 검색 문장 세 개, 선별 요청 세 건과 재정렬 요청 두 건, 최종 모델에 보낸 원문 한 건을 확인합니다.<br>
[Live 테스트](src/test/java/com/example/ailearning/l10modular/lesson08_modular/Lesson08ModularRagOpenAiJevLiveTest.java)는 실제 OpenAI와 Jev를 사용하므로 실행할 때 클래스명을 명시합니다.

## 선택 실습. 중간 결과 출력하기

[단계별 출력 서비스](src/main/java/com/example/ailearning/l10modular/lesson08_modular/Lesson08ModularRagServiceForTrace.java)는 미개봉 반품 기한과 신청 메뉴를 묻는 질문으로 [실습용 정책 세 건](src/main/resources/policies/trace/)을 검색합니다.<br>
고객 질문 원문과 재작성 질문, 확장한 표현 두 개로 각각 검색합니다.<br>
검색 문장, 문서 ID, 선별 결과, 재정렬 점수, 선택한 원문과 최종 답변을 출력합니다.<br>
로컬 테스트와 Live 테스트는 이 서비스를 주입받아 기본 실습과 같은 방식으로 `answer(질문)`을 호출합니다.<br>
[로컬 테스트](src/test/java/com/example/ailearning/l10modular/lesson08_trace/Lesson08ModularRagTraceLocalModelTest.java)를 실행하면 API 키 없이 결과를 확인할 수 있습니다. [단계별 출력 읽는 법](../../docs/lessons/10-rag/08-modular-rag.md#선택-실습-검색-중간-결과를-콘솔에서-보기)

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-08-modular-rag:test --tests '*Lesson08ModularRagTraceLocalModelTest'
```

[단계별 출력 Live 테스트](src/test/java/com/example/ailearning/l10modular/lesson08_trace/Lesson08ModularRagTraceOpenAiJevLiveTest.java)는 로컬 테스트와 같은 질문으로 실제 OpenAI와 Jev를 호출합니다.<br>
루트 `.env` 설정이 필요하며 API 사용량이 발생합니다.<br>
네 문장이 각각 검색에 쓰이고, 선별과 재정렬을 거쳐 ‘반품 접수’ 메뉴까지 알려 주는 정책이 선택되는지 확인합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-08-modular-rag:test --tests '*Lesson08ModularRagTraceOpenAiJevLiveTest'
```

## 직접 실행

루트 `.env`에 다음 값을 설정합니다.

| 환경 변수 | 용도 |
|---|---|
| `OPENAI_API_KEY`, `OPENAI_MODEL` | 검색 문장 재작성·확장, 고객 답변 생성 |
| `OPENAI_EMBEDDING_MODEL` | 정책 적재 및 검색 문장 임베딩 |
| `TYPESAFE_API_KEY` | System One이 연결하는 Jev의 정책 문서 선별·재정렬 |
| `TYPESAFE_DEFAULT_MODEL` | 선택 값. 기본값은 `jev-latest` |

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-08-modular-rag:bootRun
```

기본 포트는 8128입니다. [교재의 실행 명령](../../docs/lessons/10-rag/08-modular-rag.md#직접-실행-미개봉-반품-기간-묻기)으로 `POST /api/rag/modular`에 질문합니다.<br>
`answer`는 최종 채팅 답변이며, `policyContext`는 그 모델에 실제로 보낸 정책 목록입니다.<br>
앱 시작과 질문 처리 과정에서 실제 API 사용량이 발생합니다.
