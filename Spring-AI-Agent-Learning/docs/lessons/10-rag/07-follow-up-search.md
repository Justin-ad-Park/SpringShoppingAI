# 10-7. 이전 대화를 참고해 검색 질문 만들기

**학습 목표** 이 예제에서 이전 대화가 벡터 검색에 자동으로 전달되지 않는 이유를 설명합니다.<br>
앞 대화를 참고해 “그럼 개봉했으면?”을 검색할 수 있는 질문으로 바꿉니다.<br>
검색할 때와 답변을 만들 때 각각 어떤 내용을 보내는지 구분합니다.

선택 읽기 · [실행 환경·저장소·로컬 모델](../../curriculum.md#실행-환경저장소로컬-모델)

07단원의 대화 메시지와 10-4·5의 검색·생성·출처 확인을 배운 뒤 읽는 선택 실습입니다.

## 왜 현재 질문만 검색하면 어려울까?

> **고객** 미개봉 상품의 반품 기간은?<br>
> **상담 챗봇** 수령 후 7일 이내입니다.<br>
> **고객** 그럼 개봉했으면?

벡터 검색에는 코드가 넘긴 문장이 들어갑니다. “그럼 개봉했으면?”만 보내면 앞에서 말한 **상품의 반품**이 빠집니다.<br>
이 예제는 이전 질문·답변 한 쌍과 현재 질문을 모델에 직접 보내 “개봉한 상품의 반품 조건은 무엇인가요?”처럼 맥락 없이도 읽을 수 있는 검색 문장을 받습니다. 이것이 **질문 재작성**입니다.

검색에는 새로 만든 질문을 사용합니다.<br>
답변을 만들 때는 고객이 실제로 한 질문과 앞 대화, 이번 검색에서 찾은 정책을 모델에 보냅니다. 앞 대화는 질문의 대상을 파악하는 데 쓰고, 정책 안내는 이번에 찾은 원문을 근거로 삼도록 요청합니다.

```mermaid
sequenceDiagram
    participant Caller as 호출자
    participant S as Lesson07FollowUpRagService
    participant M as 채팅 모델
    participant R as Lesson04RagService
    participant V as 정책 검색
    Caller->>S: 이전 질문·답변과 현재 질문
    S->>M: 이전 대화와 현재 질문으로 검색 질문 작성
    M-->>S: SearchQuestion 응답 객체
    S->>S: 응답 객체와 검색 질문의 null·빈 문자열 검사
    break 검색 질문을 얻지 못함
        S-->>Caller: IllegalStateException으로 종료
    end
    S->>R: 원래 대화와 검색 질문
    R->>V: 재작성한 질문으로 검색
    V-->>R: 정책 검색 결과
    alt 관련 정책이 있음
        R->>M: 원래 대화와 검색한 정책으로 답변 요청
        M-->>R: 답변과 출처 ID
        R->>R: verifyCitations로 답변 가능 여부·필수값·출처 ID 검사
        R-->>S: ANSWERED 또는 NO_ANSWER 또는 INVALID_CITATION
    else 검색 결과가 비어 있음
        R-->>S: NO_CONTEXT
    end
    S-->>Caller: 검색 질문과 RAG 처리 결과 반환
```

그림의 `break` 경로에서는 질문 임베딩과 답변 생성으로 진행하지 않습니다. 정책 검색 이후의 검사는 [10-4의 반환 순서](04-custom-generation.md#2-검색-결과에-따라-생성-호출-결정하기)를 재사용합니다.

## 검색할 문장과 답변에 필요한 대화를 나눠 보내기

[Lesson07FollowUpRagService 전체 코드](../../../labs/10-03-custom-rag/src/main/java/com/example/ailearning/l10rag/lesson07_followup/Lesson07FollowUpRagService.java)는 기존 모듈의 새 패키지에 있습니다.<br>
별도 Controller 없이 테스트에서 Service를 호출합니다.

1. 첫 채팅 모델 요청에 이전 질문·답변과 현재 질문을 전달합니다.
2. `.entity(SearchQuestion.class)`로 “개봉한 상품의 반품 조건은 무엇인가요?” 같은 검색 질문을 받습니다.<br>
   `SearchQuestion`은 `String question` 하나를 담는 이 실습의 record입니다.
3. 모델이 돌려준 검색 질문이 비어 있으면 Java에서 예외를 던지고 처리를 중단합니다.
4. 기존 `Lesson04RagService.answerWithSearchQuestion()`에 대화와 검색 질문을 따로 전달합니다.

호출 부분을 발췌하면 다음과 같습니다.

```java
var answer = ragService.answerWithSearchQuestion(conversationQuestion, searchQuestion.question());
```

첫 인자인 `conversationQuestion`에는 위 대화 세 줄이 들어 있습니다. 10-4의 서비스는 이 대화에 검색한 정책 원문을 붙여 답변을 요청합니다.<br>
두 번째 인자인 `searchQuestion.question()`은 앞 대화를 참고해 다시 쓴 문장이고, 벡터 검색에 사용합니다.<br>
[10-4의 기본 요청](04-custom-generation.md#2-검색-결과에-따라-생성-호출-결정하기)은 두 인자에 같은 질문을 전달합니다.

## 테스트. 검색 요청과 답변 요청에 들어간 내용 확인하기

### 로컬 테스트

[로컬 테스트](../../../labs/10-03-custom-rag/src/test/java/com/example/ailearning/l10rag/lesson07_followup/Lesson07FollowUpRagLocalModelTest.java)는 위 대화를 사용합니다.<br>
모델의 검색 질문과 최종 답변은 준비된 값이고, `SimpleVectorStore`와 RAG 코드는 실제로 실행합니다. API 키 없이 저장소 루트에서 실행합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-03-custom-rag:test --tests '*Lesson07FollowUpRagLocalModelTest'
```

`이전_대화로_보충한_질문을_검색에_쓰고_원래_질문으로_답한다`의 콘솔에서 **검색 질문과 답변**을 찾습니다.<br>
검증문은 임베딩 요청에 “개봉한 상품의 반품 조건”이 들어가고, 두 번째 채팅 요청에 이전 질문과 “그럼 개봉했으면?”, 검색한 `[return-opened]`가 들어가는지 확인합니다.<br>
`검색_질문이_비면_검색과_답변_생성을_진행하지_않는다`에서는 재작성 요청 1회 뒤에 질문 임베딩과 두 번째 채팅 요청이 생략되는지 검사합니다.

### 실제 모델 테스트 (선택)

[실제 OpenAI 테스트](../../../labs/10-03-custom-rag/src/test/java/com/example/ailearning/l10rag/lesson07_followup/Lesson07FollowUpRagOpenAiLiveTest.java)는 루트 `.env`의 채팅·임베딩 설정을 사용합니다.<br>
테스트가 앱을 시작할 때 문서 임베딩을 호출하며, 질문 검색과 채팅 요청에도 실제 API 사용량이 발생합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-03-custom-rag:test --tests '*Lesson07FollowUpRagOpenAiLiveTest'
```

검색 질문이 비어 있지 않고, 답변 상태가 `ANSWERED`이며, 출처에 `return-opened`가 포함되면 자동 검사를 통과합니다.<br>
출력된 검색 질문이 앞 대화에서 생략된 반품 대상을 제대로 보충했는지는 직접 읽어 확인합니다.

정책을 찾으면 재작성과 답변 생성으로 채팅 모델을 두 번 호출합니다.<br>
검색 질문을 만들었지만 정책을 못 찾으면 재작성용 채팅 요청과 질문 임베딩은 이미 수행했고, 두 번째 채팅 요청인 답변 생성은 생략합니다.

## 확인 질문

이전 답변에 “7일”이라고 적혀 있으면 이번 정책 검색도 생략해도 될까요?

<details>
<summary>해설</summary>

아닙니다.<br>
이전 답변은 대상을 이해할 문맥이고, 현재 정책의 근거를 대신하지 않습니다.<br>
재작성한 질문으로 정책을 검색하고 원문의 조건·예외를 확인해야 합니다.

</details>

[10단원 목차](../10-rag.md) · [기본 검색·생성으로 돌아가기](04-custom-generation.md)
