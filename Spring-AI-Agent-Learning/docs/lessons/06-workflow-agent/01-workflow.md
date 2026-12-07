# 06-1. Java가 순서를 정하는 Workflow

**학습 목표** Workflow에서 Spring AI의 구조화 응답과 답변 생성이 어느 단계에 쓰이는지, 단계의 순서와 업무 규칙을 애플리케이션이 정한다는 의미를 설명합니다.

상위 단원 · [06. Workflow와 Agent: 다음 행동을 누가 결정할까?](../06-workflow-agent.md)

**실행 코드·설정·테스트:** [labs/06-00-workflow-agent](../../../labs/06-00-workflow-agent/README.md).<br>
저장소 루트에서 해당 README의 명령으로 실행합니다.

**코드 읽기 안내:** 조건 추출 → 상품 검색 → 배송비 계산 → 예산 검증 → 답변 생성 순서로 읽습니다.

## Java가 처리할 질문과 가격 조건

요청: “배송비 포함 3만원 이하인 음료 선물을 추천해줘.”
가상 상품은 05와 같습니다.<br>
허브티 총 15000원, 커피 총 31000원, 텀블러 총 35000원입니다.<br>
**커피는 상품 가격 28000원이지만 배송비를 더하면 예산을 초과**합니다.<br>
이번 `ProductSearchCondition.totalBudget`은 04의 상품 가격 상한과 달리 배송비를 포함한 총예산입니다.<br>
배송 정책은 국내 기본 배송으로 고정하며 지역/주소는 입력받지 않습니다.

조건 추출 프롬프트는 `category`를 `"음료"` 또는 `"생활"` 중 하나로 반환하도록 지정합니다.<br>
카테고리를 말하지 않으면 `null`이며, 두 선택지를 합친 `"음료/생활"`은 허용 값이 아닙니다.<br>
`totalBudget`은 원 단위 정수로 추출하고, 언급하지 않은 예산은 추측하지 않고 `null`로 둡니다.<br>
모델이 잘못된 조건을 반환할 수 있으므로 Java의 `validate()`로 검증한 뒤 조회를 시작합니다.<br>
Hybrid의 조건 추출에도 같은 프롬프트와 검증을 사용합니다.

## Workflow: 코드가 순서를 보장한다

```mermaid
flowchart TD
    W0[Java: 질문 받기] --> W1[모델: 조건 추출만 수행]
    W1 --> W2{Java: 총예산이 있는가}
    W2 -->|없음| WQ[Java: 예산 질문 후 종료]
    W2 -->|있음| W3[Java: 상품 검색]
    W3 --> W4[Java: 후보별 배송비 계산]
    W4 --> W5[Java: 총예산 초과 후보 제외]
    W5 --> W6{Java: 남은 후보가 있는가}
    W6 -->|없음| WE[Java: 결과 없음으로 종료]
    W6 -->|있음| W7[모델: 확정 후보 설명]
    W7 --> W8[Java: 응답 반환]
```

Workflow에도 모델 판단을 넣을 수 있습니다.<br>
여기서는 모델이 조건 값을 추출하지만, 검색·배송비 계산·설명 단계를 실행할 순서는 Java가 정합니다.<br>
프롬프트에 “검색하라”라고 써서 순서를 강제하는 것이 아닙니다.

[ShoppingService.java](../../../labs/06-00-workflow-agent/src/main/java/com/example/ailearning/l06decisions/ShoppingService.java)의 조건 추출과 Workflow 메서드입니다.

```java
    private ProductSearchCondition extractProductSearchCondition(String question) {
        ProductSearchCondition searchCondition = chatClient
                .prompt()
                .system(PRODUCT_SEARCH_CONDITION_EXTRACTION_INSTRUCTION)
                .user(question)
                .call()
                .entity(ProductSearchCondition.class);
        if (searchCondition == null) throw new IllegalStateException("조건이 비었습니다.");
        searchCondition.validate();
        return searchCondition;
    }

    private ExecutionResult runWorkflow(String question) {
        ProductSearchCondition searchCondition = extractProductSearchCondition(question);
        if (searchCondition.totalBudget() == null) return createBudgetQuestion();
        List<Product> products = productCatalog.search(searchCondition.category(), searchCondition.totalBudget());
        List<ProductPriceDetail> candidates = products
                .stream()
                .map(product -> productCatalog.calculatePriceDetail(product.id()))
                .filter(priceDetail -> priceDetail.total() <= searchCondition.totalBudget())
                .toList();
        if (candidates.isEmpty()) return new ExecutionResult("NO_RESULTS", "예산 안의 후보가 없습니다.");
        String answer = chatClient
                .prompt()
                .system("TASK:SUMMARY\nJava가 검증한 후보만 설명하세요.")
                .user("질문: " + question + "\n확정 후보: " + candidates)
                .call()
                .content();
        return new ExecutionResult("COMPLETED", answer);
    }
```

`products.stream().map(...)`은 후보 각각에 배송비를 계산하는 Java 반복이고, `filter`는 총액을 비교합니다.<br>
모델은 `.tools()`를 받지 않으므로 여기서 실제 Java 검색을 요청하지 않습니다.<br>
Controller가 도구를 대신 실행하는 것도 아닙니다.<br>
`ShoppingService.runWorkflow()`가 `ProductCatalog`의 상품 검색·배송비 포함 총액 계산 메서드를 직접 호출합니다.<br>
모델이 도구를 선택하는 다음 수업과 다른 점입니다.


## 확인 질문

모델에는 조건 추출과 답변 생성을 맡기고, 검색·배송비 계산·예산 검증은 정해진 순서로 연결하려면 Workflow를 어떻게 구성해야 하나요?

<details>
<summary>해설</summary>

모델로 카테고리·예산을 추출한 뒤 Java가 상품 검색 → 각 상품의 배송비 포함 총액 계산 → 예산 초과 후보 제외를 실행합니다.<br>
남은 후보가 있을 때 모델에 설명을 요청합니다.

</details>

[이전](../06-workflow-agent.md) · [다음](02-agent.md) · [단원 목차](../06-workflow-agent.md) · [학습 방법](../../learning-guide.md)
