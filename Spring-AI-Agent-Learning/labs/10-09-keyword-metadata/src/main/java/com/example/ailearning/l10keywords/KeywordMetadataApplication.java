package com.example.ailearning.l10keywords;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 10-9는 테스트를 실행 진입점으로 사용한다. 먼저 저장소 루트에서
 * {@code bash Spring-AI-Agent-Learning/labs/10-09-keyword-metadata/runShell/start-qdrant.sh}를 실행한다.
 * 종료는 같은 폴더의 {@code stop-qdrant.sh}. 자세한 명령은 모듈 README 참고.
 */
@SpringBootApplication
public class KeywordMetadataApplication {
    public static void main(String[] args) {
        SpringApplication.run(KeywordMetadataApplication.class, args);
    }
}
