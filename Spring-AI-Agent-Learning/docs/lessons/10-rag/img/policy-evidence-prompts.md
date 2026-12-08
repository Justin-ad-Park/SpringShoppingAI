# 10-10 삽화 생성 프롬프트

교재 본문이 아닌 삽화 재제작용 기록입니다. 내장 `image_gen`으로 생성한 뒤 하네스의 JPG 저장 스크립트로 변환했습니다. 변환 후 글자와 관계를 직접 확인했습니다.

## 정책 문서 카드

저장 파일: [policy-evidence-document.jpg](policy-evidence-document.jpg)

```text
Use case: scientific-educational. Asset type: Korean Spring AI textbook raster illustration, landscape 1536x1024. Create a clean, professional educational infographic on white background, flat editorial illustration with document cards and a helpful small shopping customer-support robot, large legible Korean typography. Main teaching question: why a policy passage must retain its condition, rule, exception, and source together. Title verbatim "답변 근거가 온전히 담긴 정책 문서". Left small stack of fragmented paper with labels "조건 누락", "규정만 분리" and a question mark. Right one large tidy document card, clearly visually dominant, with exactly these texts: "불량 상품 반품 배송비", "적용 조건", "상품 하자 또는 다른 상품 수령", "규정", "반품 배송비는 판매자가 부담", "예외·제한", "단순 변심에는 별도 정책 적용", "출처", "반품 정책 > 불량 상품 반품 배송비". Use five distinct lightly tinted horizontal blocks inside card; large dark navy readable type, restrained teal and amber accents. Thin connector arrow from left fragmented paper to right complete card labelled "조건과 규정을 함께 보관". Footer one short caption verbatim "검색된 문서만 읽어도 적용 조건과 규정을 이해할 수 있어야 합니다". No charts, no numeric performance claims, no watermark, no company logo. Do not depict filtering or performance benchmarking. Leave generous margins and prevent text overflow.
```

## 검색과 재정렬의 차이

저장 파일: [policy-evidence-reranking.jpg](policy-evidence-reranking.jpg)

```text
Use case: scientific-educational. Asset type: landscape Korean textbook illustration, 1536x1024, white background, clean editorial flat art, dark navy legible large Korean labels and teal/amber accents. Main teaching question: what is the difference between finding similar policy passages and selecting passages that answer a customer's question? Title verbatim "비슷한 문서에서 답할 수 있는 근거로". Layout three large numbered panels left to right, with a shopping support customer speech bubble above reading "불량 상품을 돌려보낼 때 배송비는 누가 내나요?". Panel 1 labelled "1. 벡터 검색", show three equal document cards labelled "반품 신청 기한", "불량 상품 반품 배송비", "단순 변심 반품 배송비". Small caption "의미가 가까운 정책 후보". Arrow right to panel2 labelled "2. 답변 근거 재정렬", draw magnifier comparing a question and documents, label "배송비 부담 주체를 설명하는가?". Emphasize selected document "불량 상품 반품 배송비"; other two papers remain visible but subdued; no red deletion icon (reranking is not guaranteed deletion). Arrow right to panel3 labelled "3. 근거 기반 답변", friendly shopping assistant robot presents a large response card "불량 상품의 반품 배송비는 판매자가 부담합니다." and small visible source line "출처: 반품 정책 > 불량 상품 반품 배송비". Footer caption "검색은 후보를 찾고, 재정렬은 질문에 답할 근거를 우선합니다". Diagram is conceptual, no arrows suggesting the customer provides a keyword, no keywords, no filters, no speed or accuracy numbers, no watermark. Plenty of whitespace, keep all text inside bounds, source caption readable.
```
