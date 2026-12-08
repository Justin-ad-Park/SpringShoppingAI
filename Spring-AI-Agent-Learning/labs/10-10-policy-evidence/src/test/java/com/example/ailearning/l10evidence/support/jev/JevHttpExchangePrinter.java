package com.example.ailearning.l10evidence.support.jev;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/** 실제 HTTP 본문의 JSON 들여쓰기만 정리해 출력한다. 헤더·API 키는 출력하지 않는다. */
public final class JevHttpExchangePrinter implements ClientHttpRequestInterceptor {
    private final ObjectMapper objectMapper;

    public JevHttpExchangePrinter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public static boolean isJevRequest(URI uri, HttpMethod method) {
        return HttpMethod.POST.equals(method) && uri.getPath().endsWith("/v1/systemone");
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
        if (!isJevRequest(request.getURI(), request.getMethod())) {
            return execution.execute(request, body);
        }
        ClientHttpResponse response = execution.execute(request, body);
        try {
            byte[] responseBody = response.getBody().readAllBytes();
            String exchangeLog = ("%n===== Jev HTTP 요청·응답 =====%n%s %s%n[요청 본문]%n%s%n"
                    + "[응답 HTTP %d]%n%s%n===== Jev HTTP 요청·응답 끝 =====%n")
                    .formatted(request.getMethod(), request.getURI().getPath(), formatJson(body),
                            response.getStatusCode().value(), formatJson(responseBody));
            printExchange(exchangeLog);
            return response;
        } catch (IOException | RuntimeException error) {
            response.close();
            throw error;
        }
    }

    /** 출력 구간만 순서대로 처리한다. 네트워크 요청·문서 평가는 계속 병렬로 실행한다. */
    private synchronized void printExchange(String exchangeLog) {
        System.out.print(exchangeLog);
    }

    private String formatJson(byte[] body) {
        String json = new String(body, StandardCharsets.UTF_8);
        try {
            return objectMapper.readTree(json).toPrettyString();
        } catch (JacksonException error) {
            // 서버가 JSON 이외의 오류 본문을 반환해도 원래 본문을 확인할 수 있게 한다.
            return json;
        }
    }
}
