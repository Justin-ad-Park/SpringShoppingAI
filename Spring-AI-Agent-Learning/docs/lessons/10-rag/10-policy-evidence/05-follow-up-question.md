# 10-10-5. 이전 대화로 후속 질문 보완하기

**학습 목표** Spring AI의 `CompressionQueryTransformer`에 이전 대화를 넘겨, 짧은 후속 질문을 그 자체로 의미가 통하는 검색 질문으로 바꾸는 방법을 설명합니다.

## “그럼 배송비는요?”만으로 어떤 배송비인지 알 수 있을까요?

| 대화 순서 | 메시지 |
|---|---|
| 앞선 고객 질문 | 받은 상품이 불량이라 반품하고 싶어요. |
| 앞선 상담 답변 | 불량 반품의 비용 정책을 확인해 드릴게요. |
| 지금 고객 질문 | 그럼 배송비는요? |

마지막 문장만 검색하면 첫 주문의 배송비나 교환 배송비도 후보에 섞일 수 있습니다.<br>
앞선 고객 질문을 읽으면 지금 묻는 비용이 **불량 상품을 반품할 때의 배송비**라는 것을 알 수 있습니다.

Spring AI의 `CompressionQueryTransformer`는 **현재 질문 + 이전 대화**를 채팅 모델에 보내, 앞선 대화가 없어도 뜻이 통하는 질문 하나를 만듭니다.<br>
이 테스트에서는 “불량 상품의 반품 배송비는 누가 부담하나요?”를 반환하도록 준비합니다.<br>
보완된 질문에는 **무엇의 배송비인지만** 드러납니다.<br>
누가 부담하는지는 정책을 찾은 뒤 답합니다. [10-6의 후속 질문 검색](../06-follow-up-search.md)

## 1. 먼저 이번 요청의 질문과 이전 대화 받기

[정책 RAG 서비스(Lesson03PolicyRagService)](../../../../labs/10-10-policy-evidence/src/main/java/com/example/ailearning/l10evidence/lesson03_answer/Lesson03PolicyRagService.java)의 `answer(...)`는 검색 전에 현재 질문과 이전 대화를 질문 보완기에 넘깁니다.<br>
이 실습에서 이전 대화는 호출자가 HTTP 본문의 `previousTurns`에 보냅니다.<br>
실제 JSON 예시는 [실습 README](../../../../labs/10-10-policy-evidence/README.md#직접-실행)에 있습니다.

로컬 테스트는 위 대화를 Java 객체로 준비해 `ragService.answer(request)`에 넘깁니다.<br>
첫 번째 인자는 지금 받은 질문이고, `PreviousTurn`에는 직전에 주고받은 질문과 답변을 한 쌍으로 담습니다.

```java
var request = new PolicyQuestion("그럼 배송비는요?", List.of(new PolicyQuestion.PreviousTurn(
        "받은 상품이 불량이라 반품하고 싶어요.", "불량 반품의 비용 정책을 확인해 드릴게요.")));
```

[정책 질문 자료형(PolicyQuestion)](../../../../labs/10-10-policy-evidence/src/main/java/com/example/ailearning/l10evidence/lesson03_answer/PolicyQuestion.java)의 `historyMessages()` 전체입니다.<br>
서비스는 `rewriteForSearch(request.question(), request.historyMessages())`로 현재 질문과 이 메서드가 반환한 이전 대화를 함께 넘깁니다.

```java
public List<Message> historyMessages() {
    List<Message> messages = new ArrayList<>();
    // ① 이전 질문과 답변을 역할이 있는 메시지로 바꾼다.
    for (var turn : previousTurns) {
        messages.add(new UserMessage(turn.question()));
        messages.add(new AssistantMessage(turn.answer()));
    }
    return messages;
}
```

**① 질문과 답변에 역할 붙이기**<br>
이전 대화의 고객 질문은 `UserMessage`, 그에 대한 답변은 `AssistantMessage`가 됩니다.<br>
예를 들어 “받은 상품이 불량이라 반품하고 싶어요.”와 “불량 반품의 비용 정책을 확인해 드릴게요.”가 이 순서대로 목록에 담깁니다.

## 2. 검색에 사용할 질문 하나를 반환하기

[후속 질문 보완 코드(Lesson05FollowUpQuestionRewriter)](../../../../labs/10-10-policy-evidence/src/main/java/com/example/ailearning/l10evidence/lesson05_followup/Lesson05FollowUpQuestionRewriter.java) 전체입니다.<br>
[정책 RAG 구성(PolicyEvidenceConfiguration)](../../../../labs/10-10-policy-evidence/src/main/java/com/example/ailearning/l10evidence/PolicyEvidenceConfiguration.java)의 `followUpQuestionTransformer(...)`가 생성자에 전달할 Spring AI 변환기를 준비합니다.

```java
package com.example.ailearning.l10evidence.lesson05_followup;

import java.util.List;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.preretrieval.query.transformation.CompressionQueryTransformer;
import org.springframework.stereotype.Component;

/** 앞선 대화에서 생략된 대상이나 조건을 찾아 검색 질문을 보완한다. */
@Component
public class Lesson05FollowUpQuestionRewriter {
    private final CompressionQueryTransformer followUpQuestionTransformer;

    public Lesson05FollowUpQuestionRewriter(CompressionQueryTransformer followUpQuestionTransformer) {
        this.followUpQuestionTransformer = followUpQuestionTransformer;
    }

    public String rewriteForSearch(String question, List<Message> history) {
        // ② 이전 대화가 비어 있으면 현재 질문을 그대로 사용한다.
        if (history.isEmpty()) {
            return question;
        }
        // ③ 현재 질문과 이전 대화를 Query에 함께 담는다.
        var conversationQuery = Query.builder()
                .text(question)
                .history(history)
                .build();
        // ④ 변환 결과에서 검색에 쓸 문장을 꺼낸다.
        return followUpQuestionTransformer.transform(conversationQuery).text();
    }
}
```

**② 이전 대화가 비어 있으면 현재 질문 사용하기**<br>
`history.isEmpty()`가 참이면 메서드는 `question`을 그대로 반환합니다.

**③ 현재 질문과 이전 대화를 함께 넣기**<br>
`.text(question)`에는 “그럼 배송비는요?”가, `.history(history)`에는 ①에서 만든 메시지 목록이 들어갑니다.<br>
이 실습은 이전 대화가 있으면 현재 질문의 길이와 관계없이 두 값을 변환기에 전달합니다.

**④ 변환기가 만든 검색 질문 읽기**<br>
`transform(...)`이 현재 질문과 역할이 표시된 대화를 채팅 모델에 보내고, 반환한 `Query`에서 `.text()`로 보완된 문장을 꺼냅니다.<br>
로컬 테스트에서는 이 문장이 “불량 상품의 반품 배송비는 누가 부담하나요?”입니다. [Spring AI 2.1.0의 변환기 소스(CompressionQueryTransformer)](https://github.com/spring-projects/spring-ai/blob/v2.1.0/spring-ai-rag/src/main/java/org/springframework/ai/rag/preretrieval/query/transformation/CompressionQueryTransformer.java)

## 3. 보완한 질문을 검색과 답변 생성에 재사용하기

[10-10-3의 서비스 코드](03-grounded-answer.md#구현-1-http-요청에서-전체-처리-순서로-들어가기)에서 `answer(...)`는 보완된 질문을 `searchQuestion`으로 받습니다.<br>
이후에는 10-10-2~4에서 본 처리 순서를 그대로 따릅니다.

| 순서 | 모델 또는 Java 코드 | 받는 입력과 반환하는 값 |
|---|---|---|
| 질문 보완 | OpenAI 채팅 모델 | 현재 질문과 이전 대화를 받아 검색할 질문 한 문장을 만듭니다. |
| 후보 검색 | OpenAI 임베딩 모델과 `SimpleVectorStore` | 보완한 질문의 벡터를 구하고 저장한 정책 벡터와 비교합니다. |
| 재정렬 | Jev 판단 모델과 `DecisionDocumentReranker` | 같은 질문과 후보별 정책 본문으로 점수를 받아 근거를 선정합니다. |
| 답변 | OpenAI 채팅 모델, 이어서 Java 인용 확인 | 같은 질문과 선정된 정책으로 답변과 인용 ID를 만들고, Java가 보낸 정책과 ID를 대조합니다. |

이 예에서 **채팅 모델 두 번**은 질문 보완 한 번과 답변 작성 한 번을 가리킵니다.<br>
중간의 임베딩과 Jev 평가 요청도 실행되지만, 채팅 모델 요청 수에는 포함되지 않습니다.<br>
질문을 보완한 뒤 선정된 정책이 0건이라면, [10-10-3의 빈 근거 처리](03-grounded-answer.md#구현-2-선정한-정책을-답변-모델의-입력으로-만들기)에 따라 두 번째 채팅 요청이 생략됩니다.<br>
이 실습은 대화를 서버에 저장하지 않으므로 다음 요청에서도 과거 대화가 필요하면 호출자가 보내야 합니다.

## 테스트. 원래 질문과 보완된 검색 질문 비교하기

[로컬 모델 테스트(Lesson05FollowUpQuestionLocalModelTest)](../../../../labs/10-10-policy-evidence/src/test/java/com/example/ailearning/l10evidence/lesson05_followup/Lesson05FollowUpQuestionLocalModelTest.java)의 `후속_질문은_이전_대상과_조건을_보완한_질문으로_검색하고_답한다()`를 실행합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-10-policy-evidence:test \
  --tests '*Lesson05FollowUpQuestionLocalModelTest.후속_질문은_이전_대상과_조건을_보완한_질문으로_검색하고_답한다'
```

콘솔에서 `채팅 모델 요청 수: 2`를 찾으면, 바로 아래에 로컬 서버가 받은 두 사용자 메시지가 나옵니다.<br>
아래는 각 요청의 입력을 비교할 수 있는 부분만 발췌한 것입니다.

**첫 번째 채팅 요청 (질문 보완)**

```text
Conversation history:
USER: 받은 상품이 불량이라 반품하고 싶어요.
ASSISTANT: 불량 반품의 비용 정책을 확인해 드릴게요.

Follow-up query:
그럼 배송비는요?
```

**두 번째 채팅 요청 (답변 생성)**

```text
질문: 불량 상품의 반품 배송비는 누가 부담하나요?
REFERENCE_START
[return-defect-cost]
제목: 불량 상품 반품 배송비
```

첫 메시지의 `USER:`와 `ASSISTANT:`는 이전 대화를 한 사용자 메시지에 묶을 때 붙인 역할 표기입니다.<br>
이 입력을 받은 로컬 서버는 테스트에 준비된 보완 질문을 반환합니다.<br>
그 문장을 콘솔의 `검색 질문:`에서도 찾을 수 있습니다.<br>
테스트는 **같은 문장**을 임베딩과 Jev에 보냈는지, 두 번째 채팅 요청에는 그 문장과 선정한 정책 ID가 함께 들어갔는지 확인합니다.

[10-10 전체 흐름으로 돌아가기](../10-policy-evidence.md)
