# 13-1. 통합하기 전에 책임 지도 그리기

**학습 목표** 한 번의 상담에서 Spring AI가 고객 조건을 읽고 도구에 연결하는 시점을 설명합니다. 모델이 고른 결과를 Java가 어디에서 확인하고, 언제 대화를 저장하는지 구분합니다.

상위 단원 · [13. 작은 쇼핑 상담 Agent — 배운 개념 연결하기](../13-shopping-agent.md)

**실행 코드·설정·테스트:** [labs/13-00-shopping-agent](../../../labs/13-00-shopping-agent/README.md).<br>
저장소 루트에서 해당 README의 명령으로 실행합니다.

**코드 읽기 안내:** 새 추상화부터 읽지 말고 상품·정책·대화라는 세 데이터의 출처를 먼저 확인합니다.

## 1. 무엇을 연결할까요?

> 배송비 포함 3만 원 이하 음료를 추천하고 미개봉 반품 기간도 알려줘.

[첫 로컬 테스트](../13-shopping-agent.md#세-단계로-실행하기)에서는 모델이 고른 허브티의 배송비 포함 총액 15,000원과 미개봉 반품 정책 ID `return-sealed`를 실제 조회 결과에서 확인합니다.<br>
`VERIFIED`가 확인한 범위는 [13-3](03-verify.md)에서, 같은 질문에서 정책 답변이 빠지는 경우는 [13-9](09-result-completeness.md)에서 살펴봅니다.<br>
“생활용품으로 바꿔줘”처럼 앞선 대화를 알아야 처리할 수 있는 질문은 [13-4](04-conversation.md)에서 이어서 봅니다.

| 이미 배운 개념 | 복습 단원 | 이번 코드의 역할 |
|---|---|---|
| 구조화 응답 | 04 | `Intent`로 업무·조건 추출, `CandidateEvidenceSelection`으로 최종 ID 선택 |
| Tool Calling | 05 | `ProductTools`, `PolicyTools`를 모델에 제공 |
| Workflow와 Agent | 06 | 바깥 순서와 검증은 Java, 안쪽 도구 선택은 모델 |
| 대화 메모리 | 07 | 이전 user/assistant를 다음 프롬프트에 포함 |
| Advisor | 08 | 자동 도구 루프를 복습. 이번 메모리는 저장 시점을 직접 제어 |
| 임베딩·RAG | 09~10 | `PolicySearch`가 검색한 실제 정책만 근거로 사용 |
| 평가와 실패 관찰 | 12 | 정상·실패 시나리오와 요청별 실행 기록 확인 |

이 예제는 **Hybrid 구조**입니다.<br>
추출 → 도구 선택 → 검증 → 저장이라는 바깥 Workflow는 Java가 고정합니다.<br>
도구 선택 구간에서는 모델이 상품 검색·배송비·정책 중 다음 행동을 선택합니다.<br>
프롬프트에 순서를 적어서 바깥 흐름을 강제하는 방식이 아닙니다.

## 2. 구조와 실행 흐름

처음에는 그림에서 `Lesson02CounselWorkflow` → 상품·정책 도구 → `CounselToolResults` → `Lesson03CounselResultVerifier`의 경로를 따라가세요.<br>
`Lesson04CounselService`는 검증 결과를 대화 메모리에 저장합니다.<br>
실행 제한은 별도 [13-8](08-execution-limits.md)에서 추가합니다.<br>
클래스 전체를 먼저 암기할 필요는 없습니다.

클래스 그림에서는 상담 서비스가 어떤 객체를 사용하는지 살펴봅니다. 실행 순서와 판단 주체는 처리 흐름 그림에서 확인합니다.

```mermaid
classDiagram
    Lesson04CounselService --> Lesson02CounselWorkflow : 상담 실행
    Lesson02CounselWorkflow --> Intent : 조건 추출
    Lesson04CounselService --> ChatMemory : 이전 대화 조회와 확정 저장
    Lesson02CounselWorkflow --> ProductTools : 상품 도구 제공
    Lesson02CounselWorkflow --> PolicyTools : 정책 도구 제공
    Lesson02CounselWorkflow --> CounselToolResults : 요청별 조회 결과 기록
    Lesson02CounselWorkflow --> Lesson03CounselResultVerifier : 선택 결과 검증
    ProductTools --> ProductCatalog : 가격과 배송비 조회
    ProductTools --> CounselToolResults : 조회 결과 기록
    PolicyTools --> PolicySearch : 정책 벡터 검색
    PolicyTools --> CounselToolResults : 근거 기록
```

`CounselToolResults`는 **이번 요청에서 도구가 조회한 결과를 모아 두는 객체**입니다.<br>
대화 메모리와 다릅니다.<br>
메모리는 이전 대화를 재사용하고, `CounselToolResults`는 이번 답변의 상품 ID·출처 ID를 `Lesson03CounselResultVerifier`가 검사할 수 있게 보관합니다.<br>
도구 객체와 이 기록은 요청마다 새로 만들므로 다른 요청의 조회 사실을 섞지 않습니다.

```mermaid
flowchart TD
    A[Java: 이전 대화와 현재 질문 조립] --> B[모델: Intent 추출]
    B --> C{Java: 유효한 업무와 조건인가?}
    C -->|아니오| F[Java: 실패 응답과 기존 메모리 유지]
    C -->|예| D{Java: 상품 추천인데 예산이 없는가?}
    D -->|예| Q[Java: 예산 질문과 대화 저장]
    D -->|아니오| T[Java: 업무별 허용 도구 제공]
    T --> M[모델: 다음 도구와 인자 또는 최종 ID 선택]
    M --> E{Java: 도구 요청인가?}
    E -->|예| R[Spring AI와 Java: 도구 실행과 결과 반환]
    R --> M
    E -->|아니오| V{Java: 실제 조회 ID와 예산 조건이 맞는가?}
    V -->|아니오| F
    V -->|예| S[Java: 실제 금액과 정책 원문 표시 후 대화 저장]
```

그림의 정상 결과에는 확인된 결과 없음도 포함합니다.<br>
검증되지 않은 상품 선택은 실패로 보류합니다.<br>
이 그림은 기본 상담입니다.<br>
전체 실행 시간·횟수 제한은 별도 [13-8](08-execution-limits.md)에서 추가합니다.

## 3. 코드 읽는 순서

실행 모듈: [13-00-shopping-agent](../../../labs/13-00-shopping-agent/README.md).<br>
패키지: `com.example.ailearning.l13shopping`.

1. [상품 카탈로그(ProductCatalog)](../../../labs/13-00-shopping-agent/src/main/java/com/example/ailearning/l13shopping/domain/ProductCatalog.java): 05와 같은 상품·배송비 규칙.
2. [정책 검색 코드(PolicySearch)](../../../labs/13-00-shopping-agent/src/main/java/com/example/ailearning/l13shopping/policy/PolicySearch.java), [정책 로더(PolicyLoader)](../../../labs/13-00-shopping-agent/src/main/java/com/example/ailearning/l13shopping/policy/PolicyLoader.java), [정책 검색 결과 자료형(PolicySearchResult)](../../../labs/13-00-shopping-agent/src/main/java/com/example/ailearning/l13shopping/policy/PolicySearchResult.java): 09~10의 문서 적재·검색.
3. [고객 의도 열거형(Intent)](../../../labs/13-00-shopping-agent/src/main/java/com/example/ailearning/l13shopping/domain/Intent.java), [상담 도구 결과 모음(CounselToolResults)](../../../labs/13-00-shopping-agent/src/main/java/com/example/ailearning/l13shopping/workflow/CounselToolResults.java), [선정된 검색 근거 자료형(CandidateEvidenceSelection)](../../../labs/13-00-shopping-agent/src/main/java/com/example/ailearning/l13shopping/workflow/CandidateEvidenceSelection.java): 추출한 조건·실제 조회 사실·모델이 선택한 ID 구분.
4. [상품 조회 도구(ProductTools)](../../../labs/13-00-shopping-agent/src/main/java/com/example/ailearning/l13shopping/tools/ProductTools.java), [정책 조회 도구(PolicyTools)](../../../labs/13-00-shopping-agent/src/main/java/com/example/ailearning/l13shopping/tools/PolicyTools.java): 도구 실행과 결과 기록.
5. [쇼핑 상담 워크플로우(Lesson02CounselWorkflow)](../../../labs/13-00-shopping-agent/src/main/java/com/example/ailearning/l13shopping/lesson02_intent/Lesson02CounselWorkflow.java): 다음 [13-2](02-intent.md)의 `processCounselRequest()`, [상담 결과 검증 코드(Lesson03CounselResultVerifier)](../../../labs/13-00-shopping-agent/src/main/java/com/example/ailearning/l13shopping/lesson03_verification/Lesson03CounselResultVerifier.java)의 검증을 읽고, [13-4](04-conversation.md)에서 `Lesson04CounselService.chat()`의 저장·실패 처리를 확인합니다.
6. [상담 요청 컨트롤러(Lesson04CounselController)](../../../labs/13-00-shopping-agent/src/main/java/com/example/ailearning/l13shopping/lesson04_conversation/Lesson04CounselController.java): 07과 같은 쿠키 세션 소유자와 대화 ID.


## 확인 질문

이전 대화와 이번 요청의 실제 조회 결과는 각각 무엇에 사용하며, 왜 서로 구분해 관리해야 하나요?

<details>
<summary>해설</summary>

이전 대화는 후속 질문의 의도와 유지할 조건을 해석하는 문맥이고, 이번 조회 결과는 선택한 상품·정책이 실제로 확인됐는지 검증하는 근거입니다.<br>
과거 답변을 이번에 조회한 사실로 취급하면 현재 확인하지 않은 ID나 금액을 확인된 사실로 잘못 취급할 수 있습니다.<br>
예제는 대화 메모리와 요청별 `CounselToolResults`를 구분해 이 역할을 나눕니다.

</details>

[이전](../13-shopping-agent.md) · [다음](02-intent.md) · [단원 목차](../13-shopping-agent.md) · [학습 방법](../../learning-guide.md)
