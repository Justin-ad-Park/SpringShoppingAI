package com.example.ailearning.l10keywords;

import com.example.ailearning.l10keywords.lesson09_keywords.Lesson09PolicyIndexingService;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

/**
 * 학습용으로 시작할 때마다 설정된 Qdrant 컬렉션을 삭제하고 정책을 새로 색인한다.
 * 주의: 기존 데이터가 사라지므로 이 초기화 코드를 상용 서비스에 그대로 적용하면 안 된다. 먼저 저장소 루트에서
 * {@code bash Spring-AI-Agent-Learning/labs/10-09-keyword-metadata/runShell/start-qdrant.sh}를 실행한다.
 * 종료는 같은 폴더의 {@code stop-qdrant.sh}. 자세한 명령은 모듈 README 참고.
 */
@SpringBootApplication
public class KeywordMetadataApplication {
    public static void main(String[] args) {
        SpringApplication.run(KeywordMetadataApplication.class, args);
    }

    /** 시작할 때 학습 데이터를 초기화한다. 컬렉션 전체를 삭제하는 학습용 코드이므로 상용 서비스에서 사용하면 안 된다. */
    @Bean
    ApplicationRunner initializePolicyIndex(Lesson09PolicyIndexingService indexingService) {
        return args -> indexingService.recreatePolicyIndex();
    }
}
