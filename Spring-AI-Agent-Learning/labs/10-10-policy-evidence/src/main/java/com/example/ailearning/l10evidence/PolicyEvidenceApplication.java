package com.example.ailearning.l10evidence;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** 가상 쇼핑 정책을 메모리에 적재한다. 앱 시작 시 OpenAI 임베딩 API를 호출한다. */
@SpringBootApplication
public class PolicyEvidenceApplication {
    public static void main(String[] args) {
        SpringApplication.run(PolicyEvidenceApplication.class, args);
    }
}
