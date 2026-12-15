package io.github.ayushstwt.aidoctor.autoconfigure;

import java.util.Locale;
import java.util.Optional;

/**
 * Presets for {@code ai-doctor.ai.provider}. A preset only supplies the default base URL and
 * model, {@code ai-doctor.ai.base-url} and {@code ai-doctor.ai.model} always win.
 *
 * <p>All of them are called through the same OpenAI-compatible client. Spring AI adds
 * {@code /v1/chat/completions} to the base URL.
 */
enum AiProvider {

    GROQ("groq", "https://api.groq.com/openai", "openai/gpt-oss-120b", true, true),

    /**
     * No default model: OpenAI changes its models often and none could be confirmed to work with
     * {@code max_completion_tokens}, so {@code ai-doctor.ai.model} must be set.
     */
    OPENAI("openai", "https://api.openai.com", "", true, true),

    /**
     * A local Ollama server. Its OpenAI-compatible API ignores the key, and it documents
     * {@code max_tokens}, not {@code max_completion_tokens}.
     */
    OLLAMA("ollama", "http://localhost:11434", "llama3.2", false, false),

    /** No defaults: the base URL and the model must be set. */
    CUSTOM("custom", "", "", true, true);

    static final AiProvider DEFAULT = GROQ;

    private final String id;

    private final String baseUrl;

    private final String model;

    private final boolean requiresApiKey;

    private final boolean usesMaxCompletionTokens;

    AiProvider(String id, String baseUrl, String model, boolean requiresApiKey, boolean usesMaxCompletionTokens) {
        this.id = id;
        this.baseUrl = baseUrl;
        this.model = model;
        this.requiresApiKey = requiresApiKey;
        this.usesMaxCompletionTokens = usesMaxCompletionTokens;
    }

    String id() {
        return id;
    }

    String defaultBaseUrl() {
        return baseUrl;
    }

    String defaultModel() {
        return model;
    }

    boolean requiresApiKey() {
        return requiresApiKey;
    }

    /** Whether the limit is sent as {@code max_completion_tokens}, otherwise as {@code max_tokens}. */
    boolean usesMaxCompletionTokens() {
        return usesMaxCompletionTokens;
    }

    /** Empty for a name that is not a preset, case and surrounding spaces do not matter. */
    static Optional<AiProvider> find(String name) {
        String wanted = name.strip().toLowerCase(Locale.ROOT);
        for (AiProvider provider : values()) {
            if (provider.id.equals(wanted)) {
                return Optional.of(provider);
            }
        }
        return Optional.empty();
    }
}
