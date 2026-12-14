package io.github.ayushstwt.aidoctor.autoconfigure;

import io.github.ayushstwt.aidoctor.core.FailureReportFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.Environment;

/**
 * How many lines of the stack trace go into the logged report and to the AI provider.
 *
 * <p>Like {@link AiSettings} they are read by hand. A value that is not a number of at least
 * {@value #MINIMUM} is replaced by the default, with one warning.
 */
final class StackTraceLimits {

    static final String REPORT_PROPERTY = "ai-doctor.max-stack-lines";

    static final String AI_PROPERTY = "ai-doctor.ai.max-stack-lines";

    static final int DEFAULT_AI_LINES = 10;

    /** The line of the exception and one more, the least a report factory accepts. */
    static final int MINIMUM = 2;

    private static final Logger log = LoggerFactory.getLogger(StackTraceLimits.class);

    private StackTraceLimits() {
    }

    /** Lines shown in the logged report. */
    static int report(Environment environment) {
        return read(environment, REPORT_PROPERTY, FailureReportFactory.DEFAULT_MAX_STACK_TRACE_LINES);
    }

    /** Lines sent to the AI provider. */
    static int ai(Environment environment) {
        return read(environment, AI_PROPERTY, DEFAULT_AI_LINES);
    }

    private static int read(Environment environment, String property, int fallback) {
        if (environment == null) {
            return fallback;
        }
        try {
            String value = Binder.get(environment).bind(property, String.class).orElse("").strip();
            if (value.isEmpty()) {
                return fallback;
            }
            int lines = Integer.parseInt(value);
            if (lines >= MINIMUM) {
                return lines;
            }
        }
        catch (RuntimeException ex) {
            // Reported below, together with numbers that are too small
        }
        log.warn("AI Doctor: {} must be a number of at least {}, using {}", property, MINIMUM, fallback);
        return fallback;
    }
}
