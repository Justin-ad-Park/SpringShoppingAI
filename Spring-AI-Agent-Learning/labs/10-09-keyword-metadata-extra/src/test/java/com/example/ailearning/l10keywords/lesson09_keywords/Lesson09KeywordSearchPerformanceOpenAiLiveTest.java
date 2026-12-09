package com.example.ailearning.l10keywords.lesson09_keywords;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import com.example.ailearning.l10keywords.lesson09_keywords.support.PolicySearchPrinter;
import com.example.ailearning.l10keywords.lesson09_keywords.support.QdrantSearchBenchmark;
import com.example.ailearning.l10keywords.lesson09_keywords.support.SearchPerformanceTestConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * 기본 8개와 더미 1,000개 추가 후의 검색 시간을 비교하는 선택 실험이다. 실제 OpenAI 임베딩 비용이 발생한다.
 * 시작 시 learning10_keyword_search_performance 컬렉션을 삭제·재생성한다. 상용 서비스에서 사용하면 안 된다.
 * 준비: 저장소 루트에서 {@code bash Spring-AI-Agent-Learning/labs/10-09-keyword-metadata/runShell/start-qdrant.sh}.
 * 종료: 같은 폴더의 {@code stop-qdrant.sh}. 고정 컬렉션을 사용하는 같은 테스트는 동시에 실행하지 않는다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import(SearchPerformanceTestConfiguration.class)
@DirtiesContext
@Timeout(300)
class Lesson09KeywordSearchPerformanceOpenAiLiveTest {
    //private static final int DUMMY_COUNT = 1000;
    private static final int DUMMY_COUNT = 50;
    private static final int TOP_K = 4;
    private static final int PREPARATION_COUNT = 10;
    private static final int SAMPLE_COUNT = 100;
    private static final String QUESTION = "상품이 불량이면 돌려보내는 비용은 누가 부담하나요?";

    @Autowired QdrantSearchBenchmark benchmark;

    @DynamicPropertySource
    static void 비교_전용_컬렉션(DynamicPropertyRegistry registry) {
        registry.add("spring.ai.vectorstore.qdrant.collection-name", () -> "learning10_keyword_search_performance");
    }

    // 1000번 수행 테스트 : 토큰을 낭비하지 않기 위해 꼭 필요한 경우에만 테스트
    // @Test
    void 더미_정책_1000개_추가_전후에_임베딩_통신을_제외하고_기존_두_검색_방식을_비교한다() throws Exception {
        // Given: 질문·문서 수·반환 상한·반복 횟수는 위 상수로 정한다. 측정기는 주입받는다.

        // When: 비교 조건만 전달해 측정하고, 출력 클래스가 결과를 표시한다.
        var comparison = benchmark.compare(QUESTION, DUMMY_COUNT, TOP_K, PREPARATION_COUNT, SAMPLE_COUNT);
        PolicySearchPrinter.printPerformanceComparison(comparison);

        // Then: 문서 수와 검색된 정책을 확인한다.
        // 검색 시간은 비교용으로 출력하며, 테스트의 통과·실패를 결정하지 않는다.
        assertThat(comparison.before().policyCount()).isEqualTo(8);
        assertThat(comparison.after().policyCount()).isEqualTo(8 + DUMMY_COUNT);
        // 문서 추가 전후의 두 방식 모두 준비 실행과 측정에서 미리 만든 질문 벡터를 사용했다.
        assertThat(comparison.embeddingReuseCount()).isEqualTo(2 * 2 * (PREPARATION_COUNT + SAMPLE_COUNT));
        for (var report : List.of(comparison.before(), comparison.after())) {
            assertThat(report.candidateCount()).isEqualTo(4);
            assertThat(report.vectorPolicyIds()).hasSize(TOP_K).first().isEqualTo("return-defect-cost");
            assertThat(report.withFilterPolicyIds())
                    .containsExactlyInAnyOrder("return-deadline", "return-defect-cost", "return-opened", "return-shipping-fee");
        }
    }
}
