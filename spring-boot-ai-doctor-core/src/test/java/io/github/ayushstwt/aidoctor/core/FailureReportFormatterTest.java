package io.github.ayushstwt.aidoctor.core;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class FailureReportFormatterTest {

    private final FailureReportFormatter formatter = new FailureReportFormatter();

    @Test
    void rendersAllPartsOfReport() {
        FailureReport report = new FailureReport(
                "example.OuterException",
                "example.InnerException",
                "something is missing",
                List.of("example.OuterException: outer", "example.InnerException: something is missing"),
                "example.InnerException: something is missing\n\tat example.Type.method(Type.java:1)");

        assertThat(formatter.format(report))
                .contains("AI Doctor: startup failure report")
                .contains("Exception  : example.OuterException")
                .contains("Root cause : example.InnerException")
                .contains("Message    : something is missing")
                .contains("  1. example.OuterException: outer\n")
                .contains("  2. example.InnerException: something is missing\n")
                .contains("  \tat example.Type.method(Type.java:1)");
    }

    @Test
    void indentsMultiLineMessage() {
        FailureReport report = new FailureReport("A", "B", "first\r\nsecond", List.of(), "trace");

        assertThat(formatter.format(report)).contains("Message    : first\n             second\n");
    }
}
