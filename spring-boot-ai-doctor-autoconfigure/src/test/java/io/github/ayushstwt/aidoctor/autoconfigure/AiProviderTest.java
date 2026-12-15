package io.github.ayushstwt.aidoctor.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.env.MockEnvironment;

@ExtendWith(OutputCaptureExtension.class)
class AiProviderTest {

    private static MockEnvironment env(String... keyValues) {
        MockEnvironment environment = new MockEnvironment();
        for (int i = 0; i < keyValues.length; i += 2) {
            environment.setProperty(keyValues[i], keyValues[i + 1]);
        }
        return environment;
    }

    @Test
    void defaultIsGroqAsBefore() {
        AiSettings settings = AiSettings.from(env());

        assertThat(settings.provider()).isEqualTo(AiProvider.GROQ);
        assertThat(settings.baseUrl()).isEqualTo("https://api.groq.com/openai");
        assertThat(settings.model()).isEqualTo("openai/gpt-oss-120b");
    }

    @Test
    void openAiPreset() {
        AiSettings settings = AiSettings.from(env("ai-doctor.ai.provider", "openai"));

        assertThat(settings.baseUrl()).isEqualTo("https://api.openai.com");
        assertThat(settings.model()).isEqualTo("gpt-6-luna");
    }

    @Test
    void ollamaPreset() {
        AiSettings settings = AiSettings.from(env("ai-doctor.ai.provider", "ollama"));

        assertThat(settings.baseUrl()).isEqualTo("http://localhost:11434");
        assertThat(settings.model()).isEqualTo("llama3.2");
    }

    @Test
    void providerNameIgnoresCaseAndSpaces() {
        assertThat(AiSettings.from(env("ai-doctor.ai.provider", " OpenAI ")).provider()).isEqualTo(AiProvider.OPENAI);
    }

    @Test
    void explicitBaseUrlAndModelAlwaysWin() {
        AiSettings settings = AiSettings.from(env("ai-doctor.ai.provider", "ollama",
                "ai-doctor.ai.base-url", "http://gpu-box:11434", "ai-doctor.ai.model", "qwen3:8b"));

        assertThat(settings.provider()).isEqualTo(AiProvider.OLLAMA);
        assertThat(settings.baseUrl()).isEqualTo("http://gpu-box:11434");
        assertThat(settings.model()).isEqualTo("qwen3:8b");
    }

    @Test
    void customHasNoDefaultsAndNeedsBaseUrlAndModel() {
        AiSettings bare = AiSettings.from(env("ai-doctor.ai.provider", "custom", "ai-doctor.ai.api-key", "k"));
        assertThat(bare.baseUrl()).isEmpty();
        assertThat(bare.model()).isEmpty();
        assertThat(bare.problem()).hasValueSatisfying(problem -> assertThat(problem).contains("base-url", "model"));

        AiSettings complete = AiSettings.from(env("ai-doctor.ai.provider", "custom", "ai-doctor.ai.api-key", "k",
                "ai-doctor.ai.base-url", "http://llm.internal", "ai-doctor.ai.model", "m"));
        assertThat(complete.problem()).isEmpty();
    }

    @Test
    void unknownProviderFallsBackToGroqWithOneWarning(CapturedOutput output) {
        AiSettings settings = AiSettings.from(env("ai-doctor.ai.provider", "mistral"));

        assertThat(settings.provider()).isEqualTo(AiProvider.GROQ);
        assertThat(settings.baseUrl()).isEqualTo("https://api.groq.com/openai");
        assertThat(output.getAll().split("unknown ai-doctor.ai.provider", -1)).hasSize(2);
        assertThat(output.getAll()).doesNotContain("mistral");
    }

    @Test
    void readingWithoutWarningStaysQuiet(CapturedOutput output) {
        AiSettings.from(env("ai-doctor.ai.provider", "mistral"), false);

        assertThat(output.getAll()).doesNotContain("unknown ai-doctor.ai.provider");
    }

    @Test
    void ollamaNeedsNoApiKeyButSendsAPlaceholder(CapturedOutput output) {
        AiSettings ollama = AiSettings.from(env("ai-doctor.ai.provider", "ollama"));

        assertThat(ollama.problem()).isEmpty();
        assertThat(ollama.apiKey()).isEmpty();
        assertThat(ollama.effectiveApiKey()).isEqualTo(AiSettings.PLACEHOLDER_API_KEY);
        assertThat(output.getAll()).doesNotContain("Bearer");
    }

    @Test
    void ollamaUsesTheKeyIfOneIsGiven() {
        AiSettings ollama = AiSettings.from(env("ai-doctor.ai.provider", "ollama", "ai-doctor.ai.api-key", "real"));

        assertThat(ollama.effectiveApiKey()).isEqualTo("real");
    }

    @Test
    void otherProvidersStillNeedAnApiKey() {
        for (String provider : new String[] { "groq", "openai" }) {
            assertThat(AiSettings.from(env("ai-doctor.ai.provider", provider)).problem())
                    .contains("ai-doctor.ai.api-key is not set");
        }
        assertThat(new AiSettings(true, null, "", null, Duration.ofSeconds(1)).effectiveApiKey()).isEmpty();
    }

    @Test
    void onlyOllamaSendsMaxTokens() {
        assertThat(AiProvider.OLLAMA.usesMaxCompletionTokens()).isFalse();
        assertThat(AiProvider.GROQ.usesMaxCompletionTokens()).isTrue();
        assertThat(AiProvider.OPENAI.usesMaxCompletionTokens()).isTrue();
    }

    @Test
    void settingsToStringLeavesOutSecretsAndShowsProvider() {
        String text = AiSettings.from(env("ai-doctor.ai.provider", "openai", "ai-doctor.ai.api-key", "sk-secret"))
                .toString();

        assertThat(text).contains("provider=openai").doesNotContain("sk-secret", "api.openai.com");
    }
}
