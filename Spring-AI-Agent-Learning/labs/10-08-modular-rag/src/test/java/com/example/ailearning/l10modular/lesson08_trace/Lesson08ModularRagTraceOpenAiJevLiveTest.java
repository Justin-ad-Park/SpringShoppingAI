package com.example.ailearning.l10modular.lesson08_trace;

import com.example.ailearning.l10modular.lesson08_modular.Lesson08ModularRagServiceForTrace;
import com.example.ailearning.testsupport.output.TestNamePrinter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.assertj.core.api.Assertions.assertThat;

/** 저장소 루트 .env를 읽어 실제 OpenAI와 Jev를 호출하는 선택 실습이다. */
// 이 테스트에서는 주입받는 출력 서비스만 정책을 적재한다.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"spring.ai.openai.timeout=30s", "spring.main.lazy-initialization=true"})
@ExtendWith(OutputCaptureExtension.class)
class Lesson08ModularRagTraceOpenAiJevLiveTest {
    private static final String QUESTION = """
            제가 직접 주문한 미개봉 상품입니다.
            받은 날부터 며칠 안에 반품을 신청할 수 있고, 주문 내역에서 어떤 메뉴를 눌러야 하나요?""";

    @Autowired Lesson08ModularRagServiceForTrace traceService;

    @BeforeEach
    void 테스트_이름_출력(TestInfo testInfo) {
        TestNamePrinter.printTestName(testInfo);
    }

    @Test
    @Timeout(180)
    void 실제_OpenAI와_Jev가_세_후보를_선별하고_가장_구체적인_반품_정책으로_답한다(CapturedOutput console) {
        var reply = traceService.answer(QUESTION);

        String output = console.getOut();
        verifyEachQuestionWasSearched(output);
        assertThat(output.lines().filter(line -> line.startsWith("[3. 벡터 검색]")))
                .anySatisfy(line -> assertThat(line).contains("return-sealed", "return-guide", "return-index"));
        assertThat(output.lines().filter(line -> line.startsWith("[5. 선별]")))
                .singleElement().satisfies(line -> {
                    String[] beforeAndAfter = line.split(" → ", 2);
                    assertThat(beforeAndAfter[0]).contains("return-index");
                    assertThat(beforeAndAfter[1]).contains("return-sealed", "return-guide").doesNotContain("return-index");
                });
        assertThat(output.lines().filter(line -> line.startsWith("[6. 재정렬]")))
                .singleElement().satisfies(line -> assertThat(line).containsSubsequence("return-sealed=", "return-guide="));
        assertThat(output).containsSubsequence("[7. 전달할 정책 원문] return-sealed", "‘반품 접수’ 메뉴",
                "[8. 최종 답변]");

        assertThat(reply.policyContext()).extracting(Lesson08ModularRagServiceForTrace.PolicyContext::id)
                .containsExactly("return-sealed");
        assertThat(reply.answer()).contains("14일", "반품 접수");
    }

    private static void verifyEachQuestionWasSearched(String output) {
        String expansionPrefix = "[2. 검색 표현] ";
        var searchQuestions = output.lines()
                .filter(line -> line.startsWith(expansionPrefix))
                .map(line -> line.substring(expansionPrefix.length()))
                .toList();
        assertThat(searchQuestions).hasSize(4).doesNotHaveDuplicates();
        assertThat(searchQuestions.getFirst()).isEqualTo(QUESTION.replace('\n', ' '));
        assertThat(output.lines()).contains("[1. 재작성] " + searchQuestions.get(1));

        // 병렬 검색이 끝나는 순서는 매번 달라질 수 있으므로 문장 목록을 비교한다.
        String searchPrefix = "[3. 벡터 검색] ";
        var searchedQuestions = output.lines()
                .filter(line -> line.startsWith(searchPrefix))
                .map(line -> line.substring(searchPrefix.length(), line.lastIndexOf(" → ")))
                .toList();
        assertThat(searchedQuestions).containsExactlyInAnyOrderElementsOf(searchQuestions);
    }
}
