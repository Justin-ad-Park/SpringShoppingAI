package com.example.ailearning.l10rag.lesson0301_standardchunking;

import com.example.ailearning.testsupport.output.TestNamePrinter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import static org.assertj.core.api.Assertions.assertThat;

class Lesson0301StandardPolicyChunkLoaderUnitTest {
    @BeforeEach
    void 테스트_이름_출력(TestInfo testInfo) {
        TestNamePrinter.printTestName(testInfo);
    }

    @Test
    void 같은_반품_정책의_토큰_크기를_줄이면_청크가_늘어나고_파일_출처는_유지된다() {
        var loader = new Lesson0301StandardPolicyChunkLoader();
        String policyPath = "policies/return-policies.md";

        var largeChunks = loader.loadPolicyChunks(policyPath, 800);
        var smallerChunks = loader.loadPolicyChunks(policyPath, 120);

        System.out.println("\n===Large chunks ====");
        largeChunks.forEach(largeChunk -> System.out.println("[LG Chunks]" + largeChunk));

        System.out.println("\n===Small chunks ====");
        smallerChunks.forEach(SmallChunk -> System.out.println("[SM Chunks]" + SmallChunk));

        System.out.printf("\n\n800 토큰 기준 청크 수: %d%n", largeChunks.size());
        assertThat(largeChunks).singleElement().satisfies(chunk -> {
            //System.out.printf("파일 출처: %s%n", chunk.getMetadata().get("sourcePath"));
            assertThat(chunk.getText()).contains("## return-sealed", "## return-opened", "## refund");
            assertThat(chunk.getMetadata()).containsEntry("sourcePath", policyPath);
        });

        System.out.printf("120 토큰 기준 청크 수: %d%n", smallerChunks.size());
//        for (var chunk : smallerChunks) {
//            System.out.printf("파일 출처: %s%n%s%n%n", chunk.getMetadata().get("sourcePath"), chunk.getText());
//        }
        assertThat(smallerChunks).hasSizeGreaterThan(largeChunks.size());
        assertThat(smallerChunks).allSatisfy(chunk -> {
            // 한글 한 글자의 바이트가 청크 경계에서 갈리면 텍스트로 되돌릴 때 �(U+FFFD)가 생길 수 있다.
            // 각 청크에 이 대체 문자가 없는지 검사해 글자가 깨진 흔적을 확인한다.
            assertThat(chunk.getText()).isNotBlank().doesNotContain("\uFFFD");
            assertThat(chunk.getMetadata()).containsEntry("sourcePath", policyPath);
        });
    }
}
