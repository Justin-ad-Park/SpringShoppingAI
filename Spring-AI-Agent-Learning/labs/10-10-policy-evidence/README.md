# 실습 10-10. 고객 질문에 답할 정책 찾기

[교재](../../docs/lessons/10-rag/10-policy-evidence.md) · [문서 작성](../../docs/lessons/10-rag/10-policy-evidence/01-policy-documents.md) · [검색·재정렬](../../docs/lessons/10-rag/10-policy-evidence/02-retrieval-reranking.md) · [답변과 테스트](../../docs/lessons/10-rag/10-policy-evidence/03-grounded-answer.md)

여섯 카테고리의 가상 정책 14건에서 고객 질문에 답할 근거를 찾습니다. OpenAI 임베딩으로 후보를 검색하고 Jev로 재정렬한 뒤, 선정된 근거만 채팅 모델에 전달합니다. 키워드 선택이나 필터·검색 속도 비교는 넣지 않습니다. **10-9는 별도 모듈로 그대로 유지합니다.**

## 먼저 읽을 코드

| 역할 | 코드 | 공개 진입점 |
|---|---|---|
| 요청 흐름 조정 | [Lesson10PolicyRagService](src/main/java/com/example/ailearning/l10evidence/lesson10_evidence/Lesson10PolicyRagService.java) | `answer(질문)` 또는 이전 대화를 담은 `answer(요청)` |
| 문서 읽기·변환 | [PolicyDocumentReader](src/main/java/com/example/ailearning/l10evidence/policy/PolicyDocumentReader.java), [PolicyArticle](src/main/java/com/example/ailearning/l10evidence/policy/PolicyArticle.java) | `readDocuments()` |
| 저장소·모델 연결 | [PolicyEvidenceConfiguration](src/main/java/com/example/ailearning/l10evidence/PolicyEvidenceConfiguration.java) | 앱 시작 시 Spring이 빈 준비 |
| 후보 검색·근거 선정 | [PolicyEvidenceSearch](src/main/java/com/example/ailearning/l10evidence/search/PolicyEvidenceSearch.java) | `findEvidence(질문)` |
| 답변 생성 | [PolicyAnswerGenerator](src/main/java/com/example/ailearning/l10evidence/answer/PolicyAnswerGenerator.java) | `generateAnswer(질문, 선정한 근거)` |
| 인용 ID 검사 | [PolicyCitationVerifier](src/main/java/com/example/ailearning/l10evidence/answer/PolicyCitationVerifier.java) | `verify(모델 응답, 제공한 근거)` |

초기화를 위해 여러 서비스 메서드를 차례로 호출할 필요가 없습니다. 설정이 끝나면 요청자는 `ragService.answer(...)`만 호출합니다. 결과 출력은 테스트의 [PolicyEvidencePrinter](src/test/java/com/example/ailearning/l10evidence/support/PolicyEvidencePrinter.java)가 담당합니다.

## 로컬·단위 테스트

저장소 루트에서 실행합니다. OpenAI·Jev는 HTTP 고정 응답을 사용하며 **외부 API·Docker가 필요 없습니다.**

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-10-policy-evidence:test --tests '*UnitTest' --tests '*LocalModelTest' :Spring-AI-Agent-Learning:labs:10-10-policy-evidence:bootJar
```

| 테스트 | 확인할 내용 |
|---|---|
| [PolicyDocumentReaderUnitTest](src/test/java/com/example/ailearning/l10evidence/policy/PolicyDocumentReaderUnitTest.java) | 여러 카테고리·필수 항목·고유 ID·조건과 원문 보존 |
| [PolicyCitationVerifierUnitTest](src/test/java/com/example/ailearning/l10evidence/answer/PolicyCitationVerifierUnitTest.java) | 인용 연결·알 수 없는 ID·정보 부족·근거 부족 |
| [Lesson10PolicyEvidenceLocalModelTest](src/test/java/com/example/ailearning/l10evidence/lesson10_evidence/Lesson10PolicyEvidenceLocalModelTest.java) | 검색과 재정렬의 차이, 복합 질문, 후속 질문, 평가 실패, HTTP 계약 |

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
./gradlew :Spring-AI-Agent-Learning:labs:10-10-policy-evidence:test --tests '*Lesson10PolicyEvidenceOpenAiJevLiveTest'
```

[Live 테스트](src/test/java/com/example/ailearning/l10evidence/lesson10_evidence/Lesson10PolicyEvidenceOpenAiJevLiveTest.java)는 앱 시작 시 정책 14건을 한 번 임베딩합니다. 질문마다 검색 질문 임베딩 1회, 후보 최대 8건의 판단모델 호출, 선정된 근거가 있으면 답변 모델 호출 1회가 발생합니다. 이전 대화를 제공한 질문은 검색 질문 변환 모델 호출이 1회 추가됩니다. 모델이 일부 요청을 처리하지 못하면 실제 성공 횟수는 달라질 수 있습니다.

검색 질문 → 후보 유사도 → 선정 근거·판단 점수 → 답변·인용 출처 순서로 출력합니다. 실제 순위·점수·문구는 매 실행에서 달라질 수 있습니다. 외부 API 사용량이 발생하며 1,000개 더미 문서 성능 테스트는 이 모듈에 없습니다.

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
