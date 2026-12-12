package io.github.ayushstwt.aidoctor.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class FailureReportFactoryTest {

    private final FailureReportFactory factory = new FailureReportFactory();

    @Test
    void describesExceptionAndRootCause() {
        Throwable failure = new IllegalStateException("outer", new IllegalArgumentException("inner"));

        FailureReport report = factory.create(failure);

        assertThat(report.exceptionType()).isEqualTo(IllegalStateException.class.getName());
        assertThat(report.rootCauseType()).isEqualTo(IllegalArgumentException.class.getName());
        assertThat(report.rootCauseMessage()).isEqualTo("inner");
        assertThat(report.causeChain()).containsExactly(
                "java.lang.IllegalStateException: outer",
                "java.lang.IllegalArgumentException: inner");
        assertThat(report.trimmedStackTrace()).startsWith("java.lang.IllegalArgumentException: inner\n\tat ");
    }

    @Test
    void handlesNullMessage() {
        FailureReport report = factory.create(new NullPointerException());

        assertThat(report.rootCauseMessage()).isEqualTo(FailureReportFactory.NO_MESSAGE);
        assertThat(report.causeChain()).containsExactly("java.lang.NullPointerException: (no message)");
    }

    @Test
    void handlesExceptionWhoseGetMessageThrows() {
        Throwable failure = new RuntimeException() {
            @Override
            public String getMessage() {
                throw new IllegalStateException("broken");
            }
        };

        assertThat(factory.create(failure).rootCauseMessage()).isEqualTo(FailureReportFactory.NO_MESSAGE);
    }

    @Test
    void capsDeepCauseChain() {
        Throwable failure = chainOfLength(100);

        FailureReport report = factory.create(failure);

        assertThat(report.causeChain()).hasSize(FailureReportFactory.MAX_CAUSE_DEPTH + 1);
        assertThat(report.causeChain()).last().isEqualTo(FailureReportFactory.CHAIN_TRUNCATED);
        assertThat(report.rootCauseMessage()).isEqualTo("level 20");
    }

    @Test
    void doesNotMarkChainOfExactlyMaximumDepthAsTruncated() {
        FailureReport report = factory.create(chainOfLength(FailureReportFactory.MAX_CAUSE_DEPTH));

        assertThat(report.causeChain()).hasSize(FailureReportFactory.MAX_CAUSE_DEPTH)
                .doesNotContain(FailureReportFactory.CHAIN_TRUNCATED);
    }

    @Test
    void stopsAtCircularCause() {
        Exception first = new Exception("first");
        Exception second = new Exception("second");
        first.initCause(second);
        second.initCause(first);

        FailureReport report = factory.create(first);

        assertThat(report.causeChain()).containsExactly(
                "java.lang.Exception: first",
                "java.lang.Exception: second");
        assertThat(report.rootCauseMessage()).isEqualTo("second");
    }

    @Test
    void trimsStackTraceToDefaultLimit() {
        Throwable failure = withFrames(new RuntimeException("boom"), 100);

        String[] lines = factory.create(failure).trimmedStackTrace().split("\n");

        assertThat(lines).hasSize(FailureReportFactory.DEFAULT_MAX_STACK_TRACE_LINES);
        assertThat(lines[lines.length - 1]).isEqualTo("\t... 72 more lines");
    }

    @Test
    void trimsStackTraceToConfiguredLimit() {
        Throwable failure = withFrames(new RuntimeException("line one\nline two"), 10);

        String trace = new FailureReportFactory(3).create(failure).trimmedStackTrace();

        assertThat(trace.split("\n")).containsExactly(
                "java.lang.RuntimeException: line one line two",
                "\tat example.Type.method0(Type.java:1)",
                "\t... 9 more lines");
    }

    @Test
    void keepsShortStackTraceUntouched() {
        Throwable failure = withFrames(new RuntimeException("boom"), 2);

        assertThat(factory.create(failure).trimmedStackTrace())
                .doesNotContain("more lines")
                .contains("method1");
    }

    @Test
    void rejectsTooSmallLineLimit() {
        assertThatIllegalArgumentException().isThrownBy(() -> new FailureReportFactory(1));
    }

    private static Throwable chainOfLength(int length) {
        Throwable failure = new RuntimeException("level " + length);
        for (int level = length - 1; level >= 1; level--) {
            failure = new RuntimeException("level " + level, failure);
        }
        return failure;
    }

    private static Throwable withFrames(Throwable throwable, int count) {
        StackTraceElement[] frames = new StackTraceElement[count];
        for (int i = 0; i < count; i++) {
            frames[i] = new StackTraceElement("example.Type", "method" + i, "Type.java", i + 1);
        }
        throwable.setStackTrace(frames);
        return throwable;
    }
}
