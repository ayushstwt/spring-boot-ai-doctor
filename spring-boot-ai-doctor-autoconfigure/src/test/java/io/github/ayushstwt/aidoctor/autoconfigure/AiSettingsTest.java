package io.github.ayushstwt.aidoctor.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.ayushstwt.aidoctor.core.MaskingOptions;
import java.time.Duration;
import java.util.List;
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
        assertThat(settings.promptTemplate()).isEmpty();
        assertThat(settings.promptTemplateLocation()).isEmpty();
        assertThat(settings.masking()).isEqualTo(MaskingOptions.defaults());
    }

    @Test
    void bindsPromptTemplateAndMasking() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("ai-doctor.ai.prompt-template", "  first\n{message}\n")
                .withProperty("ai-doctor.ai.prompt-template-location", " classpath:p.txt ")
                .withProperty("ai-doctor.masking.emails", "false")
                .withProperty("ai-doctor.masking.ip-addresses", "false")
                .withProperty("ai-doctor.masking.patterns", "CUST-\\d{2,8}, ORD-\\d{3,},, x{2}");

        AiSettings settings = AiSettings.from(environment);

        assertThat(settings.promptTemplate()).isEqualTo("  first\n{message}\n");
        assertThat(settings.promptTemplateLocation()).isEqualTo("classpath:p.txt");
        assertThat(settings.masking()).isEqualTo(
                new MaskingOptions(false, false, List.of("CUST-\\d{2,8}", "ORD-\\d{3,}", "x{2}")));
    }

    @Test
    void bindsIndexedPatternsUnsplit() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("ai-doctor.masking.patterns[0]", "[a,b]+")
                .withProperty("ai-doctor.masking.patterns[1]", "c");

        assertThat(AiSettings.from(environment).masking().extraPatterns()).containsExactly("[a,b]+", "c");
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
