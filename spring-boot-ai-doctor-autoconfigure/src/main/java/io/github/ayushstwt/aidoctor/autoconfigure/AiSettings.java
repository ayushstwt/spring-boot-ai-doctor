package io.github.ayushstwt.aidoctor.autoconfigure;

import java.time.Duration;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.Environment;

/**
 * The {@code ai-doctor.ai.*} properties.
 *
 * <p>They are bound by hand, because no application context exists when startup fails.
 * A placeholder that cannot be resolved, such as {@code ${GROQ_API_KEY}} without that
 * variable, counts as not set.
 */
record AiSettings(boolean enabled, String baseUrl, String apiKey, String model, Duration timeout) {

    static final String PREFIX = "ai-doctor.ai";

    static final String DEFAULT_BASE_URL = "https://api.groq.com/openai";

    static final String DEFAULT_MODEL = "openai/gpt-oss-120b";

    static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(15);

    AiSettings {
        baseUrl = valueOr(baseUrl, DEFAULT_BASE_URL);
        apiKey = valueOr(apiKey, "");
        model = valueOr(model, DEFAULT_MODEL);
        timeout = timeout != null && !timeout.isNegative() && !timeout.isZero() ? timeout : DEFAULT_TIMEOUT;
    }

    /** Read on its own, so that other invalid values do not matter while AI is off. */
    static boolean isEnabled(Environment environment) {
        return Binder.get(environment).bind(PREFIX + ".enabled", Boolean.class).orElse(false);
    }

    static AiSettings from(Environment environment) {
        return Binder.get(environment).bind(PREFIX, AiSettings.class)
                .orElseGet(() -> new AiSettings(false, null, null, null, null));
    }

    private static String valueOr(String value, String fallback) {
        return value == null || value.isBlank() || value.startsWith("${") ? fallback : value.strip();
    }

    /** Leaves out the API key, and the base URL because it may carry credentials. */
    @Override
    public String toString() {
        return "AiSettings[enabled=" + enabled + ", model=" + model + ", timeout=" + timeout + "]";
    }
}
