package com.example.ailearning.l10evidence.lesson01_documents;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.ailearning.testsupport.output.TestNamePrinter;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.json.JsonMapper;

class Lesson01PolicyDocumentReaderUnitTest {
    private final JsonMapper objectMapper = JsonMapper.builder().build();

    @BeforeEach
    void 테스트_이름_출력(TestInfo testInfo) {
        TestNamePrinter.printTestName(testInfo);
    }

    @Test
    void 여섯_카테고리의_정책은_조건과_규정과_출처를_함께_보존한다() throws Exception {
        var documents = new Lesson01PolicyDocumentReader(new ClassPathResource("policies.json"), objectMapper)
                .readDocuments();

        assertThat(documents).hasSize(14);
        assertThat(documents).extracting(document -> document.getMetadata().get("category"))
                .containsExactlyInAnyOrderElementsOf(List.of("반품 정책", "반품 정책", "반품 정책", "반품 정책",
                        "환불 정책", "환불 정책", "배송 정책", "배송 정책", "교환 정책", "교환 정책",
                        "쿠폰 정책", "쿠폰 정책", "회원 혜택 정책", "회원 혜택 정책"));
        assertThat(documents).extracting(document -> document.getId()).doesNotHaveDuplicates();
        assertThat(documents).allSatisfy(document -> {
            assertThat(document.getText()).contains("제목:", "적용 조건:", "규정:", "예외·제한:", "출처:",
                    document.getMetadata().get("sourcePath").toString());
        });
        var defectPolicy = documents.stream()
                .filter(document -> document.getId().equals("return-defect-cost"))
                .findFirst().orElseThrow();
        assertThat(defectPolicy.getText()).contains("상품에 하자", "판매자가 전액 부담", "단순 변심");
        assertThat(defectPolicy.getMetadata().get("sourcePath")).isEqualTo("반품 정책 > 불량 상품 반품 배송비");
        System.out.println("검색 문서 수: " + documents.size());
        System.out.println("검색 문서 ID: " + defectPolicy.getId());
        System.out.println("메타데이터의 sourcePath: " + defectPolicy.getMetadata().get("sourcePath"));
        System.out.println("검색 문서로 변환한 정책:\n" + defectPolicy.getText());
    }

    @Test
    void 중복_ID를_가진_정책은_적재_전에_거부한다() {
        var policy = new PolicyArticle("same-id", "반품 정책", "제목", "조건", "규정", "예외");
        var policyFile = new ByteArrayResource(objectMapper.writeValueAsBytes(List.of(policy, policy)));

        assertThatThrownBy(() -> new Lesson01PolicyDocumentReader(policyFile, objectMapper).readDocuments())
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("중복");
    }

    @Test
    void 정책이_없거나_null인_파일을_빈_색인으로_처리하지_않는다() {
        for (String invalidJson : List.of("[]", "null", "[null]")) {
            var policyFile = new ByteArrayResource(invalidJson.getBytes(StandardCharsets.UTF_8));
            assertThatThrownBy(() -> new Lesson01PolicyDocumentReader(policyFile, objectMapper).readDocuments())
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void 적용_조건이_빠진_정책은_문서로_만들지_않는다() {
        var policyFile = new ByteArrayResource("""
                [{"id":"missing-condition","category":"반품 정책","title":"반품",
                  "rule":"규정","exceptions":"예외"}]
                """.getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> new Lesson01PolicyDocumentReader(policyFile, objectMapper).readDocuments())
                .hasMessageContaining("조건");
    }
}
