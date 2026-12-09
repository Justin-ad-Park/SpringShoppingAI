package com.example.ailearning.l10keywords.lesson09_keywords.support.measurement;

import java.util.ArrayList;
import java.util.List;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;

/** 검색 구현과 별개로 준비 실행·시간 수집·통계 계산을 담당한다. */
@Aspect
public class SearchPerformanceAspect {
    public record Latency(int sampleCount, double medianMs, double p95Ms) {}
    public record Measurement<T>(T result, Latency latency) {}

    @FunctionalInterface
    public interface SearchAction<T> {
        T execute() throws Exception;
    }

    // 동시에 실행되는 테스트의 측정값이 섞이지 않도록 현재 스레드의 값만 저장한다.
    private final ThreadLocal<List<Long>> currentSamples = new ThreadLocal<>();

    public <T> Measurement<T> measure(int preparationCount, int sampleCount, SearchAction<T> search) throws Exception {
        if (preparationCount < 0 || sampleCount < 1) {
            throw new IllegalArgumentException("준비 실행은 0회 이상, 측정은 1회 이상이어야 합니다.");
        }
        // 처음 실행할 때의 연결 준비 등이 측정에 미치는 영향을 줄인다. 이 실행 시간은 기록하지 않는다.
        for (int count = 0; count < preparationCount; count++) {
            search.execute();
        }

        List<Long> samples = new ArrayList<>();
        currentSamples.set(samples);
        T lastResult = null;
        try {
            for (int count = 0; count < sampleCount; count++) {
                lastResult = search.execute();
            }
        } finally {
            currentSamples.remove();
        }
        // 프록시를 거치지 않아 측정되지 않은 호출을 0ms로 잘못 보고하지 않는다.
        if (samples.size() != sampleCount) {
            throw new IllegalStateException("AOP가 적용된 Spring 빈의 검색 메서드를 한 번씩 호출해야 합니다.");
        }
        return new Measurement<>(lastResult, summarize(samples));
    }

    @Around("execution(public * com.example.ailearning.l10keywords.lesson09_keywords.Lesson09PolicySearchService.search*(..))")
    public Object recordElapsedTime(ProceedingJoinPoint method) throws Throwable {
        List<Long> samples = currentSamples.get();
        if (samples == null) {
            return method.proceed();
        }
        long startedAt = System.nanoTime();
        Object result = method.proceed();
        samples.add(System.nanoTime() - startedAt);
        return result;
    }

    private Latency summarize(List<Long> samples) {
        List<Double> sorted = samples.stream().map(nanos -> nanos / 1_000_000.0).sorted().toList();
        int middle = sorted.size() / 2;
        double median = sorted.get(middle);
        if (sorted.size() % 2 == 0) {
            median = (sorted.get(middle - 1) + sorted.get(middle)) / 2;
        }
        double p95 = sorted.get((int) Math.ceil(sorted.size() * 0.95) - 1);
        return new Latency(samples.size(), median, p95);
    }
}
