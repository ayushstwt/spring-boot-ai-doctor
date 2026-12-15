package io.github.ayushstwt.aidoctor.autoconfigure;

import java.time.Duration;
import java.util.function.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.Environment;

/**
 * The {@code ai-doctor.actuator.ai-summary.*} properties. A value that cannot be used is
 * replaced by its default, with one warning, and never stops the application.
 *
 * @param enabled     whether the summary is on, default {@code false}
 * @param cacheTtl    how long an answer is reused, default 10 minutes
 * @param minInterval least time between two calls to the provider, default 30 seconds
 * @param maxPerHour  most calls to the provider in a rolling hour, default 20
 */
record AiSummarySettings(boolean enabled, Duration cacheTtl, Duration minInterval, int maxPerHour) {

    static final String PREFIX = "ai-doctor.actuator.ai-summary";

    static final Duration DEFAULT_CACHE_TTL = Duration.ofMinutes(10);

    static final Duration DEFAULT_MIN_INTERVAL = Duration.ofSeconds(30);

    static final int DEFAULT_MAX_PER_HOUR = 20;

    private static final Logger log = LoggerFactory.getLogger(AiSummarySettings.class);

    /** Read on its own, so that other invalid values do not matter while the summary is off. */
    static boolean isEnabled(Environment environment) {
        try {
            return Binder.get(environment).bind(PREFIX + ".enabled", Boolean.class).orElse(false);
        }
        catch (RuntimeException ex) {
            log.warn("AI Doctor: {}.enabled must be true or false, using false", PREFIX);
            return false;
        }
    }

    static AiSummarySettings from(Environment environment) {
        Binder binder = Binder.get(environment);
        return new AiSummarySettings(
                isEnabled(environment),
                duration(binder, "cache-ttl", DEFAULT_CACHE_TTL, value -> value.compareTo(Duration.ZERO) > 0,
                        "a duration above zero, such as 10m"),
                duration(binder, "min-interval", DEFAULT_MIN_INTERVAL, value -> !value.isNegative(),
                        "a duration of zero or more, such as 30s"),
                maxPerHour(binder));
    }

    private static Duration duration(Binder binder, String name, Duration fallback, Predicate<Duration> valid,
            String expected) {
        try {
            Duration value = binder.bind(PREFIX + "." + name, Duration.class).orElse(fallback);
            if (valid.test(value)) {
                return value;
            }
        }
        catch (RuntimeException ex) {
            // Reported below, together with values that are out of range
        }
        log.warn("AI Doctor: {}.{} must be {}, using {}", PREFIX, name, expected, fallback);
        return fallback;
    }

    private static int maxPerHour(Binder binder) {
        try {
            int value = binder.bind(PREFIX + ".max-per-hour", Integer.class).orElse(DEFAULT_MAX_PER_HOUR);
            if (value >= 1) {
                return value;
            }
        }
        catch (RuntimeException ex) {
            // Reported below, together with values that are too small
        }
        log.warn("AI Doctor: {}.max-per-hour must be a whole number of at least 1, using {}", PREFIX,
                DEFAULT_MAX_PER_HOUR);
        return DEFAULT_MAX_PER_HOUR;
    }
}
