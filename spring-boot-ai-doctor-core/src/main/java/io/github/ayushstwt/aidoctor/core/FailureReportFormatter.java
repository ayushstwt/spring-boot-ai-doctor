package io.github.ayushstwt.aidoctor.core;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Renders a {@link FailureReport} as a readable multi-line text block.
 */
public final class FailureReportFormatter {

    static final String HEADER = "AI Doctor: startup failure report";

    private static final String SEPARATOR = "=".repeat(60);

    static final String AI_HEADER = "AI explanation (experimental, verify before applying):";

    /** Everything that could drive a terminal, keeping tabs and line breaks. */
    private static final Pattern CONTROL_CHARACTERS = Pattern.compile("[\\p{Cc}&&[^\t\r\n]]");

    public String format(FailureReport report) {
        return format(report, Optional.empty());
    }

    /**
     * @param explanation AI explanation to append, if there is one
     */
    public String format(FailureReport report, Optional<String> explanation) {
        Objects.requireNonNull(report, "report");
        Objects.requireNonNull(explanation, "explanation");

        StringBuilder text = new StringBuilder();
        text.append(SEPARATOR).append('\n')
                .append(HEADER).append('\n')
                .append(SEPARATOR).append('\n')
                .append("Exception  : ").append(report.exceptionType()).append('\n')
                .append("Root cause : ").append(report.rootCauseType()).append('\n')
                .append("Message    : ").append(indent(report.rootCauseMessage(), 13)).append('\n')
                .append("Cause chain:").append('\n');

        List<String> causeChain = report.causeChain();
        for (int i = 0; i < causeChain.size(); i++) {
            text.append("  ").append(i + 1).append(". ").append(causeChain.get(i)).append('\n');
        }

        text.append("Root cause stack trace:").append('\n')
                .append("  ").append(indent(report.trimmedStackTrace(), 2)).append('\n');

        explanation.ifPresent(answer -> text.append(AI_HEADER).append('\n')
                .append("  ").append(indent(CONTROL_CHARACTERS.matcher(answer.strip()).replaceAll(""), 2))
                .append('\n'));

        text.append(SEPARATOR);
        return text.toString();
    }

    /** Aligns the continuation lines of a multi-line value. */
    private static String indent(String value, int spaces) {
        return value.replaceAll("\\R", "\n" + " ".repeat(spaces));
    }
}
