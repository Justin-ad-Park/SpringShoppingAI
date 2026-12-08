package com.example.ailearning.l10evidence.support;

import com.example.ailearning.l10evidence.support.jev.JevHttpExchangePrinter;
import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import tools.jackson.databind.ObjectMapper;

/** 테스트에서만 Jev HTTP 본문 출력을 연결한다. 운영 설정과 검색 서비스는 변경하지 않는다. */
@TestConfiguration(proxyBeanMethods = false)
public class JevHttpLoggingConfiguration {
    @Bean
    RestClientCustomizer printJevHttpExchanges(ObjectMapper objectMapper) {
        var printer = new JevHttpExchangePrinter(objectMapper);
        return builder -> builder
                // 출력 후에도 Spring AI가 응답 본문을 다시 읽을 수 있게 Jev 응답만 버퍼링한다.
                .bufferContent(JevHttpExchangePrinter::isJevRequest)
                .requestInterceptor(printer);
    }
}
