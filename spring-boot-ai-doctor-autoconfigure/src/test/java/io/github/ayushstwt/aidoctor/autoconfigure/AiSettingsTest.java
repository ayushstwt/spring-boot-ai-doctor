package io.github.ayushstwt.aidoctor.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class AiSettingsTest {

    @Test
    void usesDefaults() {
        AiSettings settings = AiSettings.from(new MockEnvironment());

        assertThat(settings.enabled()).isFalse();
        assertThat(AiSettings.isEnabled(new MockEnvironment())).isFalse();
        assertThat(settings.baseUrl()).isEqualTo("https://api.groq.com/openai");
        assertThat(settings.apiKey()).isEmpty();
        assertThat(settings.model()).isEqualTo("openai/gpt-oss-120b");
        assertThat(settings.timeout()).isEqualTo(Duration.ofSeconds(15));
    }

    @Test
    void bindsConfiguredValues() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("ai-doctor.ai.enabled", "true")
                .withProperty("ai-doctor.ai.base-url", "http://localhost:1234")
                .withProperty("ai-doctor.ai.api-key", "${MY_KEY}")
                .withProperty("MY_KEY", " secret-value ")
                .withProperty("ai-doctor.ai.model", "some-model")
                .withProperty("ai-doctor.ai.timeout", "3s");

        AiSettings settings = AiSettings.from(environment);

        assertThat(AiSettings.isEnabled(environment)).isTrue();
        assertThat(settings).isEqualTo(new AiSettings(
                true, "http://localhost:1234", "secret-value", "some-model", Duration.ofSeconds(3)));
    }

    @Test
    void treatsUnresolvedPlaceholderAndNonPositiveTimeoutAsNotSet() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("ai-doctor.ai.api-key", "${NOT_DEFINED_ANYWHERE}")
                .withProperty("ai-doctor.ai.timeout", "0s");

        AiSettings settings = AiSettings.from(environment);

        assertThat(settings.apiKey()).isEmpty();
        assertThat(settings.timeout()).isEqualTo(AiSettings.DEFAULT_TIMEOUT);
    }

    @Test
    void doesNotPrintApiKeyOrBaseUrl() {
        AiSettings settings = new AiSettings(true, "http://user:pw@proxy", "secret-value", "m", null);

        assertThat(settings.toString()).doesNotContain("secret-value", "proxy");
    }
}
