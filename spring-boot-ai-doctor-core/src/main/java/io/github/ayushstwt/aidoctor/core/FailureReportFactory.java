package io.github.ayushstwt.aidoctor.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Builds a {@link FailureReport} from a {@link Throwable}.
 */
public final class FailureReportFactory {

    /** Default maximum number of lines of the trimmed stack trace. */
    public static final int DEFAULT_MAX_STACK_TRACE_LINES = 30;

    /** Maximum number of exceptions followed along a cause chain. */
    static final int MAX_CAUSE_DEPTH = 20;

    static final String NO_MESSAGE = "(no message)";

    static final String CHAIN_TRUNCATED = "... (further causes omitted)";

    private final int maxStackTraceLines;

    public FailureReportFactory() {
        this(DEFAULT_MAX_STACK_TRACE_LINES);
    }

    /**
     * @param maxStackTraceLines maximum lines of the stack trace, at least 2
     */
    public FailureReportFactory(int maxStackTraceLines) {
        if (maxStackTraceLines < 2) {
            throw new IllegalArgumentException("maxStackTraceLines must be at least 2");
        }
        this.maxStackTraceLines = maxStackTraceLines;
    }

    public FailureReport create(Throwable failure) {
        Objects.requireNonNull(failure, "failure");

        // Identity based, so that exceptions overriding equals() cannot fake a cycle
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        List<String> causeChain = new ArrayList<>();
        Throwable rootCause = failure;
        Throwable current = failure;
        while (current != null && causeChain.size() < MAX_CAUSE_DEPTH && seen.add(current)) {
            causeChain.add(describe(current));
            rootCause = current;
            current = current.getCause();
        }
        // Anything left that was not visited means the depth limit cut the chain short
        if (current != null && !seen.contains(current)) {
            causeChain.add(CHAIN_TRUNCATED);
        }

        return new FailureReport(
                failure.getClass().getName(),
                rootCause.getClass().getName(),
                messageOf(rootCause),
                causeChain,
                trimStackTrace(rootCause));
    }

    private String trimStackTrace(Throwable throwable) {
        StackTraceElement[] frames = throwable.getStackTrace();
        List<String> lines = new ArrayList<>(frames.length + 1);
        lines.add(describe(throwable));
        for (StackTraceElement frame : frames) {
            lines.add("\tat " + frame);
        }
        if (lines.size() > maxStackTraceLines) {
            int kept = maxStackTraceLines - 1;
            int omitted = lines.size() - kept;
            lines = new ArrayList<>(lines.subList(0, kept));
            lines.add("\t... " + omitted + " more lines");
        }
        return String.join("\n", lines);
    }

    /** Single line form, so that a long message cannot push the frames out of the trace. */
    private static String describe(Throwable throwable) {
        return throwable.getClass().getName() + ": " + messageOf(throwable).replaceAll("\\R", " ");
    }

    private static String messageOf(Throwable throwable) {
        try {
            String message = throwable.getMessage();
            return message != null ? message : NO_MESSAGE;
        }
        catch (RuntimeException ex) {
            // A broken custom exception must not prevent the report
            return NO_MESSAGE;
        }
    }
}
