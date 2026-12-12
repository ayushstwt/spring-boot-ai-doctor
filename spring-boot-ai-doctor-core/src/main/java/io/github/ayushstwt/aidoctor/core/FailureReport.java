package io.github.ayushstwt.aidoctor.core;

import java.util.List;
import java.util.Objects;

/**
 * Immutable description of a failure.
 *
 * @param exceptionType     class name of the thrown exception
 * @param rootCauseType     class name of the deepest cause that was inspected
 * @param rootCauseMessage  message of that cause, never {@code null}
 * @param causeChain        one line per exception, outermost first
 * @param trimmedStackTrace stack trace of the root cause, limited in length
 */
public record FailureReport(
        String exceptionType,
        String rootCauseType,
        String rootCauseMessage,
        List<String> causeChain,
        String trimmedStackTrace) {

    public FailureReport {
        Objects.requireNonNull(exceptionType, "exceptionType");
        Objects.requireNonNull(rootCauseType, "rootCauseType");
        Objects.requireNonNull(rootCauseMessage, "rootCauseMessage");
        Objects.requireNonNull(trimmedStackTrace, "trimmedStackTrace");
        causeChain = List.copyOf(causeChain);
    }
}
