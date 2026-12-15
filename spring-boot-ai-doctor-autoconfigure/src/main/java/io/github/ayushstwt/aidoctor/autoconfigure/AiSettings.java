package io.github.ayushstwt.aidoctor.autoconfigure;

import io.github.ayushstwt.aidoctor.core.MaskingOptions;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
        AiProvider provider,
        String baseUrl,
        String apiKey,
        String model,
        Duration timeout,
        String promptTemplate,
        String promptTemplateLocation,
        MaskingOptions masking) {

    static final String PREFIX = "ai-doctor.ai";

    static final String DEFAULT_BASE_URL = AiProvider.DEFAULT.defaultBaseUrl();

    static final String DEFAULT_MODEL = AiProvider.DEFAULT.defaultModel();

    /** Sent when a provider needs no key, but the client insists on one. It is a placeholder. */
    static final String PLACEHOLDER_API_KEY = "ollama";

    private static final Logger log = LoggerFactory.getLogger(AiSettings.class);

    static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(15);

    static final String MASKING_PREFIX = "ai-doctor.masking";

    /** A comma, except the one in a quantifier such as {@code {2,8}}. */
    private static final Pattern PATTERN_SEPARATOR = Pattern.compile(",(?![0-9]*+\\})");

    AiSettings {
        provider = provider != null ? provider : AiProvider.DEFAULT;
        baseUrl = valueOr(baseUrl, provider.defaultBaseUrl());
        apiKey = valueOr(apiKey, "");
        model = valueOr(model, provider.defaultModel());
        timeout = timeout != null && !timeout.isNegative() && !timeout.isZero() ? timeout : DEFAULT_TIMEOUT;
        // A template keeps its line breaks and indentation
        promptTemplate = promptTemplate == null ? "" : promptTemplate;
        promptTemplateLocation = valueOr(promptTemplateLocation, "");
        masking = masking != null ? masking : MaskingOptions.defaults();
    }

    /** Settings of the default provider with the default prompt and masking. */
    AiSettings(boolean enabled, String baseUrl, String apiKey, String model, Duration timeout) {
        this(enabled, baseUrl, apiKey, model, timeout, null, null, null);
    }

    /** Settings of the default provider. */
    AiSettings(boolean enabled, String baseUrl, String apiKey, String model, Duration timeout,
            String promptTemplate, String promptTemplateLocation, MaskingOptions masking) {
        this(enabled, null, baseUrl, apiKey, model, timeout, promptTemplate, promptTemplateLocation, masking);
    }

    /** Read on its own, so that other invalid values do not matter while AI is off. */
    static boolean isEnabled(Environment environment) {
        return Binder.get(environment).bind(PREFIX + ".enabled", Boolean.class).orElse(false);
    }

    /** Warns once if {@code ai-doctor.ai.provider} is not a known preset. */
    static AiSettings from(Environment environment) {
        return from(environment, true);
    }

    static AiSettings from(Environment environment, boolean warn) {
        Binder binder = Binder.get(environment);
        Properties ai = binder.bind(PREFIX, Properties.class)
                .orElseGet(() -> new Properties(false, null, null, null, null, null, null, null));
        return new AiSettings(ai.enabled(), provider(ai.provider(), warn), ai.baseUrl(), ai.apiKey(), ai.model(),
                ai.timeout(), ai.promptTemplate(), ai.promptTemplateLocation(), masking(binder));
    }

    /** A blank value is the default provider. An unknown one is too, with a warning. */
    private static AiProvider provider(String name, boolean warn) {
        if (name == null || name.isBlank() || name.startsWith("${")) {
            return AiProvider.DEFAULT;
        }
        return AiProvider.find(name).orElseGet(() -> {
            if (warn) {
                log.warn("AI Doctor: unknown {}.provider, using {}. Known providers: groq, openai, ollama, custom",
                        PREFIX, AiProvider.DEFAULT.id());
            }
            return AiProvider.DEFAULT;
        });
    }

    /**
     * Why AI cannot be used with these settings, or empty if it can. Never repeats a value.
     */
    java.util.Optional<String> problem() {
        // A preset without a default, such as custom without a base URL or openai without a model
        List<String> missing = new java.util.ArrayList<>();
        if (baseUrl.isEmpty()) {
            missing.add(PREFIX + ".base-url");
        }
        if (model.isEmpty()) {
            missing.add(PREFIX + ".model");
        }
        if (!missing.isEmpty()) {
            return java.util.Optional.of(String.join(" and ", missing)
                    + (missing.size() == 1 ? " is" : " are") + " required for provider " + provider.id());
        }
        if (provider.requiresApiKey() && apiKey.isEmpty()) {
            return java.util.Optional.of(PREFIX + ".api-key is not set");
        }
        return java.util.Optional.empty();
    }

    /** The key to send. A provider without keys gets a placeholder, which is never logged or shown. */
    String effectiveApiKey() {
        return apiKey.isEmpty() && !provider.requiresApiKey() ? PLACEHOLDER_API_KEY : apiKey;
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
            String provider,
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
        return "AiSettings[enabled=" + enabled + ", provider=" + provider.id() + ", model=" + model + ", timeout=" + timeout + "]";
    }
}
