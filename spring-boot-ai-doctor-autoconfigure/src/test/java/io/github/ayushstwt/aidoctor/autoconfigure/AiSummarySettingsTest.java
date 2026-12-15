package io.github.ayushstwt.aidoctor.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.env.MockEnvironment;

@ExtendWith(OutputCaptureExtension.class)
class AiSummarySettingsTest {

    private static final String P = "ai-doctor.actuator.ai-summary.";

    @Test
    void defaults(CapturedOutput output) {
        AiSummarySettings settings = AiSummarySettings.from(new MockEnvironment());

        assertThat(settings.enabled()).isFalse();
        assertThat(settings.cacheTtl()).isEqualTo(Duration.ofMinutes(10));
        assertThat(settings.minInterval()).isEqualTo(Duration.ofSeconds(30));
        assertThat(settings.maxPerHour()).isEqualTo(20);
        assertThat(output.getAll()).doesNotContain("AI Doctor");
    }

    @Test
    void bindsConfiguredValues() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty(P + "enabled", "true")
                .withProperty(P + "cache-ttl", "2m")
                .withProperty(P + "min-interval", "0s")
                .withProperty(P + "max-per-hour", "5");

        AiSummarySettings settings = AiSummarySettings.from(environment);

        assertThat(settings).isEqualTo(new AiSummarySettings(true, Duration.ofMinutes(2), Duration.ZERO, 5));
    }

    @Test
    void invalidValuesGiveDefaultsAndOneWarningEach(CapturedOutput output) {
        MockEnvironment environment = new MockEnvironment()
                .withProperty(P + "enabled", "maybe")
                .withProperty(P + "cache-ttl", "soon")
                .withProperty(P + "min-interval", "-5s")
                .withProperty(P + "max-per-hour", "0");

        AiSummarySettings settings = AiSummarySettings.from(environment);

        assertThat(settings).isEqualTo(new AiSummarySettings(false, Duration.ofMinutes(10),
                Duration.ofSeconds(30), 20));
        assertThat(output.getAll().split("enabled must be true or false", -1)).hasSize(2);
        assertThat(output.getAll().split("cache-ttl must be", -1)).hasSize(2);
        assertThat(output.getAll().split("min-interval must be", -1)).hasSize(2);
        assertThat(output.getAll().split("max-per-hour must be", -1)).hasSize(2);
        assertThat(output.getAll()).doesNotContain("soon");
    }

    @Test
    void zeroCacheTtlIsInvalid() {
        assertThat(AiSummarySettings.from(new MockEnvironment().withProperty(P + "cache-ttl", "0s")).cacheTtl())
                .isEqualTo(Duration.ofMinutes(10));
    }
}
