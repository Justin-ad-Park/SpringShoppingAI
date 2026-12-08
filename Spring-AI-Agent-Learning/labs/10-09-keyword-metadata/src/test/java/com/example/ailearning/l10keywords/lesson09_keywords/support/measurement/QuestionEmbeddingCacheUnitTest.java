package com.example.ailearning.l10keywords.lesson09_keywords.support.measurement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import com.example.ailearning.testsupport.output.TestNamePrinter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;

class QuestionEmbeddingCacheUnitTest {
    private EmbeddingModel target;
    private EmbeddingModel embeddingModel;
    private QuestionEmbeddingCache cache;

    @BeforeEach
    void 재사용_AOP를_실제_프록시에_연결한다(TestInfo testInfo) {
        TestNamePrinter.printTestName(testInfo);
        target = mock(EmbeddingModel.class);
        cache = new QuestionEmbeddingCache(target);
        var proxyFactory = new AspectJProxyFactory(target);
        proxyFactory.addAspect(cache);
        embeddingModel = proxyFactory.getProxy();
    }

    @Test
    void 질문은_한_번만_임베딩하고_비교가_끝나면_원래_모델_호출로_돌아간다() {
        // Given: 실제 모델의 응답만 고정한다.
        String question = "반품 비용은?";
        float[] vector = {0.2f, 0.8f};
        when(target.embed(question)).thenReturn(vector);

        // When: 준비한 질문을 반복해 임베딩한다.
        try (var prepared = cache.prepare(question)) {
            assertThat(embeddingModel.embed(question)).containsExactly(vector);
            assertThat(embeddingModel.embed(question)).containsExactly(vector);

            // Then: 같은 벡터를 두 번 재사용했고, 실제 모델은 준비할 때 한 번만 호출했다.
            assertThat(prepared.reuseCount()).isEqualTo(2);
            verify(target, times(1)).embed(question);
        }
        embeddingModel.embed(question);
        verify(target, times(2)).embed(question);
    }

    @Test
    void 정책_문서의_일괄_임베딩은_재사용하지_않고_원래_모델에_전달한다() {
        // Given: 비교 질문의 벡터와 문서 일괄 임베딩 응답을 구분한다.
        when(target.embed("반품 비용은?")).thenReturn(new float[]{1, 0});
        var texts = List.of("배송 정책", "반품 정책");
        var documentVectors = List.of(new float[]{0, 1}, new float[]{1, 1});
        when(target.embed(texts)).thenReturn(documentVectors);

        // When / Then: 문서 적재에 사용하는 오버로드는 모델 호출을 그대로 수행한다.
        try (var prepared = cache.prepare("반품 비용은?")) {
            assertThat(embeddingModel.embed(texts)).isSameAs(documentVectors);
            assertThat(prepared.reuseCount()).isZero();
            verify(target).embed(texts);
        }
    }

    @Test
    void 준비하지_않은_질문으로_비교하면_몰래_API를_호출하지_않고_오류로_알린다() {
        // Given: 반품 비용 질문만 준비했다.
        when(target.embed("반품 비용은?")).thenReturn(new float[]{1, 0});

        // When / Then: 다른 질문의 임베딩 통신이 측정에 섞이지 않도록 실패시킨다.
        try (var prepared = cache.prepare("반품 비용은?")) {
            assertThatThrownBy(() -> embeddingModel.embed("배송 기간은?"))
                    .isInstanceOf(IllegalArgumentException.class);
            verify(target, never()).embed("배송 기간은?");
        }
    }
}
