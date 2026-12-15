package io.github.ayushstwt.aidoctor.core;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class AiSummaryTest {

    private static final Instant NOW = Instant.parse("2026-12-15T10:00:00Z");

    @Test
    void okHasTextAndIsNotCached() {
        AiSummary summary = AiSummary.ok("All fine.", NOW);

        assertThat(summary.status()).isEqualTo(AiSummary.Status.OK);
        assertThat(summary.text()).isEqualTo("All fine.");
        assertThat(summary.generatedAt()).isEqualTo(NOW);
        assertThat(summary.cached()).isFalse();
        assertThat(summary.retryAfterSeconds()).isNull();
    }

    @Test
    void asCachedOnlyChangesTheFlag() {
        AiSummary cached = AiSummary.ok("All fine.", NOW).asCached();

        assertThat(cached.cached()).isTrue();
        assertThat(cached.text()).isEqualTo("All fine.");
        assertThat(cached.generatedAt()).isEqualTo(NOW);
    }

    @Test
    void rateLimitedCarriesRetryAfter() {
        AiSummary summary = AiSummary.rateLimited(42);

        assertThat(summary.status()).isEqualTo(AiSummary.Status.RATE_LIMITED);
        assertThat(summary.retryAfterSeconds()).isEqualTo(42);
        assertThat(summary.text()).isNull();
    }

    @Test
    void disabledAndUnavailableCarryAMessage() {
        assertThat(AiSummary.disabled("hint").status()).isEqualTo(AiSummary.Status.DISABLED);
        assertThat(AiSummary.disabled("hint").message()).isEqualTo("hint");
        assertThat(AiSummary.unavailable("later").status()).isEqualTo(AiSummary.Status.UNAVAILABLE);
    }

    @Test
    void missingStatusCountsAsUnavailable() {
        assertThat(new AiSummary(null, null, null, false, null, null).status())
                .isEqualTo(AiSummary.Status.UNAVAILABLE);
    }
}
