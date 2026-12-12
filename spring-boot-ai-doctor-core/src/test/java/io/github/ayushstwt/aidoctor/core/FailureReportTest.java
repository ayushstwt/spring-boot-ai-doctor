package io.github.ayushstwt.aidoctor.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class FailureReportTest {

    @Test
    void copiesCauseChain() {
        List<String> causeChain = new ArrayList<>(List.of("a"));

        FailureReport report = new FailureReport("A", "B", "message", causeChain, "trace");
        causeChain.add("b");

        assertThat(report.causeChain()).containsExactly("a");
        assertThatExceptionOfType(UnsupportedOperationException.class)
                .isThrownBy(() -> report.causeChain().add("c"));
    }

    @Test
    void rejectsNullComponents() {
        assertThatExceptionOfType(NullPointerException.class)
                .isThrownBy(() -> new FailureReport("A", "B", null, List.of(), "trace"));
    }
}
