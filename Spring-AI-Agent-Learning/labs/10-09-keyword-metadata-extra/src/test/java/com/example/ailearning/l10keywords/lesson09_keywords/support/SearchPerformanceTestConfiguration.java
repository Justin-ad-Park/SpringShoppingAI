package com.example.ailearning.l10keywords.lesson09_keywords.support;

import com.example.ailearning.l10keywords.lesson09_keywords.support.measurement.SearchPerformanceAspect;
import com.example.ailearning.l10keywords.lesson09_keywords.support.measurement.QuestionEmbeddingCache;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.context.annotation.Import;

/** 성능 비교에서만 기존 서비스의 측정 AOP와 질문 임베딩 재사용을 연결한다. */
@TestConfiguration(proxyBeanMethods = false)
@EnableAspectJAutoProxy
@Import({QdrantSearchBenchmark.class, SearchPerformanceAspect.class, QuestionEmbeddingCache.class})
public class SearchPerformanceTestConfiguration {}
