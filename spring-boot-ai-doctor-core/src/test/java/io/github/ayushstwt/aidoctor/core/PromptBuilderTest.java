package io.github.ayushstwt.aidoctor.core;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class PromptBuilderTest {

    private final PromptBuilder builder = new PromptBuilder();

    @Test
    void containsFailureDetailsAndInstructions() {
        String prompt = builder.build(new FailureReport(
                "example.OuterException",
                "example.InnerException",
                "something is missing",
                List.of("example.OuterException: outer", "example.InnerException: something is missing"),
                "\tat example.Type.method(Type.java:1)"));

        assertThat(prompt)
                .contains("plain-language explanation", "likely cause", "steps to fix", "concise")
                .contains("Exception: example.OuterException")
                .contains("Root cause: example.InnerException")
                .contains("something is missing")
                .contains("example.OuterException: outer\nexample.InnerException")
                .contains("\tat example.Type.method(Type.java:1)");
    }

    @Test
    void neverContainsSecrets() {
        Throwable failure = new IllegalStateException(
                "cannot connect to jdbc:postgresql://bob:url-secret@db/app",
                new IllegalArgumentException("password=message-secret token: other-secret\n"
                        + "key gsk_abcdefghij1234567890 rejected"));

        String prompt = builder.build(new FailureReportFactory().create(failure));

        assertThat(prompt)
                .doesNotContain("url-secret", "message-secret", "other-secret", "gsk_abcdefghij")
                .contains("password=****");
    }

    @Test
    void keepsFormatSpecifiersInValues() {
        String prompt = builder.build(new FailureReport("A", "B", "100% %s", List.of(), "trace"));

        assertThat(prompt).contains("100% %s");
    }

    @Test
    void limitsLongValues() {
        String longText = "x".repeat(20_000);

        String prompt = builder.build(new FailureReport("A", "B", longText, List.of(longText), longText));

        assertThat(prompt).contains(PromptBuilder.TRUNCATED);
        assertThat(prompt.length()).isLessThan(PromptBuilder.TEMPLATE.length()
                + PromptBuilder.MAX_MESSAGE_LENGTH + PromptBuilder.MAX_CAUSE_LENGTH
                + PromptBuilder.MAX_STACK_TRACE_LENGTH + 100);
    }
}
