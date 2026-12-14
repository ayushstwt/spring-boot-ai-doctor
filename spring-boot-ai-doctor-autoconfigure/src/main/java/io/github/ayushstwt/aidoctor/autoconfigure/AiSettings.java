package io.github.ayushstwt.aidoctor.autoconfigure;

import io.github.ayushstwt.aidoctor.core.MaskingOptions;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.Environment;

/**
 * The {@code ai-doctor.ai.*} properties, and the {@code ai-doctor.masking.*} properties that
 * apply to what is sent to the provider.
 *
 * <p>They are bound by hand, because no application context exists when startup fails.
 * A placeholder that cannot be resolved, such as {@code ${GROQ_API_KEY}} without that
 * variable, counts as not set.
 */
record AiSettings(
        boolean enabled,
        String baseUrl,
        String apiKey,
        String model,
        Duration timeout,
        String promptTemplate,
        String promptTemplateLocation,
        MaskingOptions masking) {

    static final String PREFIX = "ai-doctor.ai";

    static final String DEFAULT_BASE_URL = "https://api.groq.com/openai";

    static final String DEFAULT_MODEL = "openai/gpt-oss-120b";

    static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(15);

    static final String MASKING_PREFIX = "ai-doctor.masking";

    /** A comma, except the one in a quantifier such as {@code {2,8}}. */
    private static final Pattern PATTERN_SEPARATOR = Pattern.compile(",(?![0-9]*+\\})");

    AiSettings {
        baseUrl = valueOr(baseUrl, DEFAULT_BASE_URL);
        apiKey = valueOr(apiKey, "");
        model = valueOr(model, DEFAULT_MODEL);
        timeout = timeout != null && !timeout.isNegative() && !timeout.isZero() ? timeout : DEFAULT_TIMEOUT;
        // A template keeps its line breaks and indentation
        promptTemplate = promptTemplate == null ? "" : promptTemplate;
        promptTemplateLocation = valueOr(promptTemplateLocation, "");
        masking = masking != null ? masking : MaskingOptions.defaults();
    }

    /** Settings with the default prompt and masking. */
    AiSettings(boolean enabled, String baseUrl, String apiKey, String model, Duration timeout) {
        this(enabled, baseUrl, apiKey, model, timeout, null, null, null);
    }

    /** Read on its own, so that other invalid values do not matter while AI is off. */
    static boolean isEnabled(Environment environment) {
        return Binder.get(environment).bind(PREFIX + ".enabled", Boolean.class).orElse(false);
    }

    static AiSettings from(Environment environment) {
        Binder binder = Binder.get(environment);
        Properties ai = binder.bind(PREFIX, Properties.class)
                .orElseGet(() -> new Properties(false, null, null, null, null, null, null));
        return new AiSettings(ai.enabled(), ai.baseUrl(), ai.apiKey(), ai.model(), ai.timeout(),
                ai.promptTemplate(), ai.promptTemplateLocation(), masking(binder));
    }

    private static MaskingOptions masking(Binder binder) {
        return new MaskingOptions(
                binder.bind(MASKING_PREFIX + ".emails", Boolean.class).orElse(true),
                binder.bind(MASKING_PREFIX + ".ip-addresses", Boolean.class).orElse(true),
                patterns(binder, MASKING_PREFIX + ".patterns"));
    }

    /**
     * Either one comma-separated value, or a list such as {@code patterns[0]}, whose entries
     * are taken as they are and so may contain any comma.
     */
    private static List<String> patterns(Binder binder, String property) {
        return binder.bind(property, String.class)
                .map(value -> Arrays.stream(PATTERN_SEPARATOR.split(value))
                        .map(String::strip)
                        .filter(pattern -> !pattern.isEmpty())
                        .toList())
                .orElseGet(() -> binder.bind(property, Bindable.listOf(String.class)).orElseGet(List::of));
    }

    private static String valueOr(String value, String fallback) {
        return value == null || value.isBlank() || value.startsWith("${") ? fallback : value.strip();
    }

    /** The properties under {@value #PREFIX} as they are bound. */
    record Properties(
            boolean enabled,
            String baseUrl,
            String apiKey,
            String model,
            Duration timeout,
            String promptTemplate,
            String promptTemplateLocation) {
    }

    /** Leaves out the API key, and the base URL because it may carry credentials. */
    @Override
    public String toString() {
        return "AiSettings[enabled=" + enabled + ", model=" + model + ", timeout=" + timeout + "]";
    }
}
