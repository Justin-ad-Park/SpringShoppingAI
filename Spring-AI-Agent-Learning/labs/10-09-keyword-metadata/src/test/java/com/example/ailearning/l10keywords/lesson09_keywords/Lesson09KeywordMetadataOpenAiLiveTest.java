package com.example.ailearning.l10keywords.lesson09_keywords;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.util.List;
import java.util.stream.Stream;
import com.example.ailearning.l10keywords.lesson09_keywords.support.PolicySearchPrinter;
import com.example.ailearning.testsupport.output.TestNamePrinter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

/**
 * 앱 시작 시 고정 이름의 학습용 컬렉션을 삭제·재생성하고 실제 OpenAI로 정책을 새로 색인한다.
 * 데이터가 삭제되는 학습용 구성으로 상용 서비스에는 적용하지 않는다. 루트 .env의 OpenAI 설정이 필요하다.
 * 검색 결과를 검증하는 클래스다. 같은 벡터로 시간을 비교하려면 Lesson09KeywordSearchPerformanceOpenAiLiveTest를 실행한다.
 * 준비: 저장소 루트에서 {@code bash Spring-AI-Agent-Learning/labs/10-09-keyword-metadata/runShell/start-qdrant.sh}.
 * 종료: 같은 폴더의 {@code stop-qdrant.sh}. 실행하면 OpenAI API 사용량이 발생한다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Timeout(300)
class Lesson09KeywordMetadataOpenAiLiveTest {
    private static final List<String> EXPECTED_RETURN_IDS = List.of(
            "return-deadline", "return-defect-cost", "return-opened", "return-shipping-fee");

    @Autowired Lesson09PolicySearchService searchService;
    @Autowired Environment environment;

    @BeforeAll
    @Timeout(300)
    void 모델_설정_출력() {
        System.out.printf("키워드 추출 모델: %s | 임베딩 모델: %s%n",
                environment.getProperty("spring.ai.openai.chat.options.model"),
                environment.getProperty("spring.ai.openai.embedding.options.model"));
    }

    @BeforeEach
    void 테스트_이름_출력(TestInfo testInfo) {
        TestNamePrinter.printTestName(testInfo);
    }

    @ParameterizedTest(name = "{index}: {0} → {1}")
    @MethodSource("policySearchCases")
    void 전체_벡터_검색과_키워드_필터_포함_검색의_결과를_비교한다(String question, String expectedPolicyId) {
        // Given: 검색 조건은 키워드 '반품'과 질문이며, 반환 상한은 4개다.
        String keyword = "반품";

        // When: 같은 질문과 topK로 ① 전체 검색과 ③ 키워드 필터 포함 검색을 비교한다.
        var vectorResults = searchService.searchByVector(question, 4);
        var withFilterResults = searchService.searchWithKeywordFilter(keyword, question, 4);
        PolicySearchPrinter.printSearchComparison(question, vectorResults, withFilterResults);

        // Then: ①은 전체에서 최대 4개를 반환하고, ③은 반품 정책 안에서 질문에 맞는 정책을 1위로 찾는다.
        assertThat(vectorResults).hasSize(4);
        assertThat(withFilterResults).extracting(policy -> policy.getMetadata().get("policy_id"))
                .containsExactlyInAnyOrderElementsOf(EXPECTED_RETURN_IDS);
        assertThat(withFilterResults.getFirst().getMetadata().get("policy_id")).isEqualTo(expectedPolicyId);
    }

    // 질문과 기대하는 1위만 추가하면 같은 검증을 독립된 테스트로 실행한다.
    private static Stream<Arguments> policySearchCases() {
        return Stream.of(
                arguments("상품이 불량이면 돌려보내는 비용은 누가 부담하나요?", "return-defect-cost"),
                arguments("마음이 바뀌었는데 받은 뒤 며칠 안에 반품을 신청해야 하나요?", "return-deadline"),
                arguments("단순히 마음이 바뀌어서 보내면 왕복 배송비는 얼마인가요?", "return-shipping-fee"));
    }

    @Test
    void 일치하는_키워드가_없으면_전체_정책으로_검색_범위를_넓히지_않는다() {
        // Given / When: ③을 저장되지 않은 키워드로 검색한다.
        var withFilterResults = searchService.searchWithKeywordFilter("우주정거장", "신청 기한은?", 4);
        PolicySearchPrinter.printSearchResult("신청 기한은?", withFilterResults);

        // Then: 키워드 조건에 일치하는 문서가 없으므로 빈 결과다.
        assertThat(withFilterResults).isEmpty();
    }
}
