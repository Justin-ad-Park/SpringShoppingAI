# 실습 10-10. 고객 질문에 답할 정책 찾기

[10-10 교재](../../docs/lessons/10-rag/10-policy-evidence.md)

여섯 카테고리의 가상 정책 14건에서 고객 질문에 답할 근거를 찾습니다. OpenAI 임베딩으로 후보를 검색하고 Jev로 재정렬한 뒤, 선정된 근거만 채팅 모델에 전달합니다. 키워드 선택이나 필터·검색 속도 비교는 넣지 않습니다. **10-9는 별도 모듈로 그대로 유지합니다.**

## 먼저 읽을 코드

| 소주제 | 실행 코드와 진입점 | 확인할 테스트 |
|---|---|---|
| [10-10-1 정책을 검색 문서로 변환](../../docs/lessons/10-rag/10-policy-evidence/01-policy-documents.md) | [Lesson01PolicyDocumentReader](src/main/java/com/example/ailearning/l10evidence/lesson01_documents/Lesson01PolicyDocumentReader.java)의 `readDocuments()` → [PolicyArticle](src/main/java/com/example/ailearning/l10evidence/lesson01_documents/PolicyArticle.java)의 `toDocument()` | [Lesson01PolicyDocumentReaderUnitTest](src/test/java/com/example/ailearning/l10evidence/lesson01_documents/Lesson01PolicyDocumentReaderUnitTest.java)에서 정책 본문·ID·출처 확인 |
| [10-10-2 검색과 재정렬](../../docs/lessons/10-rag/10-policy-evidence/02-retrieval-reranking.md) | [Lesson02PolicyEvidenceSearch](src/main/java/com/example/ailearning/l10evidence/lesson02_retrieval/Lesson02PolicyEvidenceSearch.java)의 `findEvidence(질문)` | [Lesson03PolicyEvidenceLocalModelTest](src/test/java/com/example/ailearning/l10evidence/lesson03_answer/Lesson03PolicyEvidenceLocalModelTest.java)의 `반품_기한이_먼저_검색돼도_배송비_근거를_선정해_답변_모델에_보낸다()`에서 검색 후보와 선정 결과 비교 |
| [10-10-3 선정한 정책으로 답변 만들기](../../docs/lessons/10-rag/10-policy-evidence/03-grounded-answer.md) | [Lesson03PolicyAnswerGenerator](src/main/java/com/example/ailearning/l10evidence/lesson03_answer/Lesson03PolicyAnswerGenerator.java)의 `generateAnswer(...)` | [10-10-2와 같은 테스트의 채팅 요청 출력](../../docs/lessons/10-rag/10-policy-evidence/03-grounded-answer.md#테스트-채팅-모델에-전달한-사용자-메시지-읽기) |
| [10-10-4 답변에 적힌 출처 확인하기](../../docs/lessons/10-rag/10-policy-evidence/04-verify-citations.md) | [Lesson04PolicyCitationVerifier](src/main/java/com/example/ailearning/l10evidence/lesson04_citations/Lesson04PolicyCitationVerifier.java)의 `verify(...)` | [Lesson04PolicyCitationVerifierUnitTest](src/test/java/com/example/ailearning/l10evidence/lesson04_citations/Lesson04PolicyCitationVerifierUnitTest.java)에서 확인한 인용과 보류 상태 |
| [10-10-5 이전 대화로 후속 질문 보완하기 (확장)](../../docs/lessons/10-rag/10-policy-evidence/05-follow-up-question.md) | [Lesson05FollowUpQuestionRewriter](src/main/java/com/example/ailearning/l10evidence/lesson05_followup/Lesson05FollowUpQuestionRewriter.java)의 `rewriteForSearch(...)` | [Lesson05FollowUpQuestionLocalModelTest](src/test/java/com/example/ailearning/l10evidence/lesson05_followup/Lesson05FollowUpQuestionLocalModelTest.java)에서 질문 보완과 답변 생성 요청을 비교 |

[Lesson03PolicyRagService](src/main/java/com/example/ailearning/l10evidence/lesson03_answer/Lesson03PolicyRagService.java)는 질문 보완 → 검색 및 재정렬 → 답변 생성을 연결합니다. 답변 생성기는 모델 응답과 선정한 정책을 인용 검증기에 전달합니다.

[PolicyEvidenceConfiguration](src/main/java/com/example/ailearning/l10evidence/PolicyEvidenceConfiguration.java)은 앱 시작 시 저장소와 재정렬기를 준비합니다. 이후 요청자는 `ragService.answer(...)`를 호출합니다. 테스트 결과는 [PolicyEvidencePrinter](src/test/java/com/example/ailearning/l10evidence/support/PolicyEvidencePrinter.java)가 출력합니다.

## 로컬·단위 테스트

저장소 루트에서 실행합니다. OpenAI·Jev는 HTTP 고정 응답을 사용하며 **외부 API·Docker가 필요 없습니다.**

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-10-policy-evidence:test --tests '*UnitTest' --tests '*LocalModelTest' :Spring-AI-Agent-Learning:labs:10-10-policy-evidence:bootJar
```

| 테스트 | 확인할 내용 |
|---|---|
| [Lesson01PolicyDocumentReaderUnitTest](src/test/java/com/example/ailearning/l10evidence/lesson01_documents/Lesson01PolicyDocumentReaderUnitTest.java) | 여러 카테고리·필수 항목·고유 ID·조건과 원문 보존 |
| [Lesson04PolicyCitationVerifierUnitTest](src/test/java/com/example/ailearning/l10evidence/lesson04_citations/Lesson04PolicyCitationVerifierUnitTest.java) | 인용 연결·알 수 없는 ID·정보 부족·근거 부족 |
| [Lesson03PolicyEvidenceLocalModelTest](src/test/java/com/example/ailearning/l10evidence/lesson03_answer/Lesson03PolicyEvidenceLocalModelTest.java) | 검색과 재정렬의 차이, 복합 질문, 평가 실패, HTTP 계약 |
| [Lesson05FollowUpQuestionLocalModelTest](src/test/java/com/example/ailearning/l10evidence/lesson05_followup/Lesson05FollowUpQuestionLocalModelTest.java) | 이전 대화를 넣은 질문 보완 요청, 보완한 질문의 검색·답변 재사용 |

고정 응답 테스트가 모델의 한국어 판단 정확도를 평가하는 것은 아닙니다.

## 실제 모델 테스트

루트 `.env`에 다음 값을 준비합니다. [공통 설정 안내](../../docs/run-guide.md)를 참고하세요.

| 설정 | 용도 |
|---|---|
| `OPENAI_API_KEY`, `OPENAI_MODEL` | 최종 답변·후속 질문의 검색 문장 구성 |
| `OPENAI_EMBEDDING_MODEL` | 정책 본문과 검색 질문의 임베딩 |
| `TYPESAFE_API_KEY` | System One 연동을 통한 Jev 판단 |
| `TYPESAFE_DEFAULT_MODEL` | 선택. 기본값 `jev-latest` |

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-10-policy-evidence:test --tests '*Lesson03PolicyEvidenceOpenAiJevLiveTest'
```

이전 대화로 검색 질문을 보완하는 예제만 실행하려면 [Lesson05FollowUpQuestionOpenAiJevLiveTest](src/test/java/com/example/ailearning/l10evidence/lesson05_followup/Lesson05FollowUpQuestionOpenAiJevLiveTest.java)를 선택합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-10-policy-evidence:test --tests '*Lesson05FollowUpQuestionOpenAiJevLiveTest'
```

[Live 테스트](src/test/java/com/example/ailearning/l10evidence/lesson03_answer/Lesson03PolicyEvidenceOpenAiJevLiveTest.java)는 앱 시작 시 정책 14건을 한 번 임베딩합니다. 질문마다 검색 질문 임베딩 1회, 후보 최대 8건의 판단모델 호출, 선정된 근거가 있으면 답변 모델 호출 1회가 발생합니다. 이전 대화를 제공한 질문은 검색 질문 변환 모델 호출이 1회 추가됩니다. 모델이 일부 요청을 처리하지 못하면 실제 성공 횟수는 달라질 수 있습니다.

검색 질문 → 후보 유사도 → 선정 근거·판단 점수 → 답변·인용 출처 순서로 출력합니다. 실제 순위·점수·문구는 매 실행에서 달라질 수 있습니다. 외부 API 사용량이 발생하며 1,000개 더미 문서 성능 테스트는 이 모듈에 없습니다.

## Jev HTTP 요청·응답 로그 읽기

로컬·Live 테스트는 [JevHttpLoggingConfiguration](src/test/java/com/example/ailearning/l10evidence/support/JevHttpLoggingConfiguration.java)을 `@Import`로 연결합니다. 로그 구현은 [지원 클래스](src/test/java/com/example/ailearning/l10evidence/support/jev/JevHttpExchangePrinter.java)에 있으며 운영 서비스에는 넣지 않습니다.

`===== Jev HTTP 요청·응답 =====`부터 종료 표시까지가 호출 한 쌍입니다. `[요청 본문]`의 `state.query`는 고객 질문, `state.passage`는 정책 한 건의 본문, `questions.answers_query`는 판단 기준입니다. `[응답 HTTP 200]`의 `answers.answers_query.noul`은 해당 정책의 판단 점수입니다. JSON 들여쓰기만 정리하며 인증 헤더는 출력하지 않습니다.

병렬 호출의 요청·응답이 섞이지 않도록 출력 구간만 순서대로 처리합니다. 출력 순서는 최종 정책 순위와 다를 수 있습니다. [교재의 실제 요청·응답 예시](../../docs/lessons/10-rag/10-policy-evidence/02-retrieval-reranking.md#-실제-jev-api-요청응답-불량-상품-반품-배송비)를 펼쳐 필드와 값을 확인하세요.

[JevHttpLoggingLocalModelTest](src/test/java/com/example/ailearning/l10evidence/support/JevHttpLoggingLocalModelTest.java)는 본문 보존·오류 전달·대상 요청만 출력·병렬 출력의 요청과 응답 대응을 실제 로컬 HTTP로 검사합니다. 앞의 `*LocalModelTest` 실행 명령에 함께 포함됩니다.

## 직접 실행

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-10-policy-evidence:bootRun
```

기본 주소는 `http://127.0.0.1:8130`입니다. Docker·Qdrant를 띄우지 않습니다. 메모리 벡터 저장소는 재시작하면 다시 적재하며 외부 컬렉션을 삭제하지 않습니다.

```bash
curl http://127.0.0.1:8130/api/rag/evidence \
  -H 'Content-Type: application/json' \
  -d '{"question":"불량 상품의 반품 배송비와 카드 환불 기간을 알려 주세요."}'
```

이전 대화가 있으면 다음처럼 전달합니다. 이 API는 전달받은 대화를 참고하며 서버에 저장하지 않습니다.

```json
{
  "question": "그럼 배송비는 누가 내나요?",
  "previousTurns": [
    {
      "question": "받은 상품이 불량이라 반품하고 싶어요.",
      "answer": "불량 상품의 반품 비용 정책을 확인해 드릴게요."
    }
  ]
}
```

응답의 `evidence.candidates`는 최초 검색 결과, `evidence.selectedPolicies`는 답변 모델에 보낸 근거, `reply.sources`는 모델이 실제 인용하고 ID 검사를 통과한 출처입니다. 학습용으로 중간 결과를 함께 반환합니다.

> [!IMPORTANT]
> `ANSWERED`는 답변 구조와 인용 ID 검사를 통과한 샘플 상태입니다. 답변 내용 전체의 사실 검증 완료를 뜻하지 않습니다. 모델 연결·응답 변환·정책 평가 실패는 오류로 전달하며 `NO_EVIDENCE`로 숨기지 않습니다.
