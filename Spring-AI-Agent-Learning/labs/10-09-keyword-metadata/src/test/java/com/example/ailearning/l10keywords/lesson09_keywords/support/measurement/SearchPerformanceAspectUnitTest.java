package com.example.ailearning.l10keywords.lesson09_keywords.support.measurement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import com.example.ailearning.l10keywords.lesson09_keywords.Lesson09PolicySearchService;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;

class SearchPerformanceAspectUnitTest {
    @Test
    void 미리_실행한_횟수는_측정에서_제외하고_검색_결과를_그대로_반환한다() throws Exception {
        // Given: 기존 검색 서비스에 실제 AOP 프록시를 적용한다. 저장소 응답만 고정한다.
        var performance = new SearchPerformanceAspect();
        var vectorStore = mock(VectorStore.class);
        var policies = List.of(new Document("반품 정책"));
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(policies);
        var target = new Lesson09PolicySearchService(vectorStore);
        var proxyFactory = new AspectJProxyFactory(target);
        proxyFactory.addAspect(performance);
        Lesson09PolicySearchService searchService = proxyFactory.getProxy();

        // When: 기존 서비스 메서드를 2회 미리 실행하고 3회만 측정한다.
        var measurement = performance.measure(2, 3, () -> searchService.searchByVector("반품 비용은?", 4));

        // Then: 총 실행은 5회지만 통계에 사용한 시간은 3개이며, 검색 결과는 바뀌지 않는다.
        verify(vectorStore, times(5)).similaritySearch(any(SearchRequest.class));
        assertThat(measurement.result()).isSameAs(policies);
        assertThat(measurement.latency().sampleCount()).isEqualTo(3);
        assertThat(measurement.latency().medianMs()).isGreaterThanOrEqualTo(0);
        assertThat(measurement.latency().p95Ms()).isGreaterThanOrEqualTo(measurement.latency().medianMs());
    }

    @Test
    void 검색이_실패하면_측정값으로_대체하지_않고_원래_예외를_전달한다() {
        // Given: 기존 검색 서비스의 저장소 호출에서 예외가 발생한다.
        var performance = new SearchPerformanceAspect();
        var vectorStore = mock(VectorStore.class);
        var failure = new IllegalStateException("검색 실패");
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenThrow(failure);
        var target = new Lesson09PolicySearchService(vectorStore);
        var proxyFactory = new AspectJProxyFactory(target);
        proxyFactory.addAspect(performance);
        Lesson09PolicySearchService searchService = proxyFactory.getProxy();

        // When / Then: 호출자에게 원래 검색 실패가 전달된다.
        assertThatThrownBy(() -> performance.measure(0, 3, () -> searchService.searchByVector("반품 비용은?", 4)))
                .isSameAs(failure);
    }

    @Test
    void AOP를_거치지_않은_호출은_성공한_측정으로_보고하지_않는다() {
        // Given: 프록시를 사용하지 않고 기존 서비스를 직접 생성한다.
        var performance = new SearchPerformanceAspect();
        var searchService = new Lesson09PolicySearchService(mock(VectorStore.class));

        // When / Then: 실제 시간을 수집하지 못했음을 오류로 알린다.
        assertThatThrownBy(() -> performance.measure(0, 3, () -> searchService.searchByVector("반품 비용은?", 4)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Spring 빈");
    }
}
