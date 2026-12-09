package com.example.ailearning.l10keywords.lesson09_keywords.support.measurement;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.ai.embedding.EmbeddingModel;

/** 성능 비교 중인 질문의 실제 벡터만 재사용한다. 검색 구현과 정책 문서 임베딩은 바꾸지 않는다. */
@Aspect
public class QuestionEmbeddingCache {
    private final EmbeddingModel embeddingModel;
    private final ThreadLocal<PreparedEmbedding> currentEmbedding = new ThreadLocal<>();

    public QuestionEmbeddingCache(EmbeddingModel embeddingModel) {
        this.embeddingModel = embeddingModel;
    }

    /** 시간을 재기 전에 실제 모델로 벡터를 만든다. try 블록을 벗어나면 재사용을 종료한다. */
    public PreparedEmbedding prepare(String question) {
        if (currentEmbedding.get() != null) {
            throw new IllegalStateException("이미 다른 질문의 임베딩을 재사용하고 있습니다.");
        }
        var prepared = new PreparedEmbedding(question, embeddingModel.embed(question));
        currentEmbedding.set(prepared);
        return prepared;
    }

    @Around("execution(* org.springframework.ai.embedding.EmbeddingModel+.embed(java.lang.String)) && args(question)")
    public Object reuseQuestionEmbedding(ProceedingJoinPoint method, String question) throws Throwable {
        PreparedEmbedding prepared = currentEmbedding.get();
        if (prepared == null) {
            return method.proceed();
        }
        if (!prepared.question.equals(question)) {
            throw new IllegalArgumentException("성능 비교에는 미리 준비한 질문만 사용해야 합니다.");
        }
        prepared.reuseCount++;
        return prepared.vector;
    }

    public class PreparedEmbedding implements AutoCloseable {
        private final String question;
        private final float[] vector;
        private int reuseCount;

        private PreparedEmbedding(String question, float[] vector) {
            this.question = question;
            this.vector = vector;
        }

        public int dimensions() {
            return vector.length;
        }

        public int reuseCount() {
            return reuseCount;
        }

        @Override
        public void close() {
            currentEmbedding.remove();
        }
    }
}
