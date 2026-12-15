package io.github.ayushstwt.aidoctor.autoconfigure;

import io.github.ayushstwt.aidoctor.core.ConditionsSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.Environment;

/**
 * Limits of the {@code aidoctor} endpoint. A value that is not a whole number of at least
 * {@value #MINIMUM} is replaced by the default, with one warning.
 */
final class ActuatorLimits {

    static final String MAX_CONDITIONS_PROPERTY = "ai-doctor.actuator.max-conditions";

    static final int MINIMUM = 1;

    private static final Logger log = LoggerFactory.getLogger(ActuatorLimits.class);

    private ActuatorLimits() {
    }

    /** How many negative matches the endpoint lists. */
    static int maxConditions(Environment environment) {
        int fallback = ConditionsSummary.DEFAULT_MAX_ENTRIES;
        if (environment == null) {
            return fallback;
        }
        try {
            String value = Binder.get(environment).bind(MAX_CONDITIONS_PROPERTY, String.class).orElse("").strip();
            if (value.isEmpty()) {
                return fallback;
            }
            int limit = Integer.parseInt(value);
            if (limit >= MINIMUM) {
                return limit;
            }
        }
        catch (RuntimeException ex) {
            // Reported below, together with numbers that are too small
        }
        log.warn("AI Doctor: {} must be a number of at least {}, using {}", MAX_CONDITIONS_PROPERTY, MINIMUM, fallback);
        return fallback;
    }
}
