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
