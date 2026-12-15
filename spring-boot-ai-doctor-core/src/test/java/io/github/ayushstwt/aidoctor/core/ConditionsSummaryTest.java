package io.github.ayushstwt.aidoctor.core;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.ayushstwt.aidoctor.core.ConditionsSummary.NegativeMatch;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ConditionsSummaryTest {

    @Test
    void keepsOnlyTheFirstEntriesButCountsAll() {
        List<NegativeMatch> negatives = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            negatives.add(new NegativeMatch("com.example.Auto" + i, "no class"));
        }

        ConditionsSummary summary = ConditionsSummary.of(7, negatives, 20);

        assertThat(summary.positiveMatches()).isEqualTo(7);
        assertThat(summary.negativeMatches()).isEqualTo(50);
        assertThat(summary.negativeMatchSamples()).hasSize(20);
        assertThat(summary.negativeMatchSamples().get(0).autoConfiguration()).isEqualTo("com.example.Auto0");
    }

    @Test
    void negativeLimitCountsAsNone() {
        ConditionsSummary summary = ConditionsSummary.of(0, List.of(new NegativeMatch("A", "r")), -1);

        assertThat(summary.negativeMatches()).isEqualTo(1);
        assertThat(summary.negativeMatchSamples()).isEmpty();
    }

    @Test
    void truncatesLongReasons() {
        NegativeMatch match = new NegativeMatch("A", "x".repeat(1000));

        assertThat(match.reason()).hasSize(ConditionsSummary.MAX_REASON_LENGTH).endsWith("...");
    }

    @Test
    void keepsShortReasonsAndCollapsesWhitespace() {
        assertThat(new NegativeMatch("A", "  did not\n find   it ").reason()).isEqualTo("did not find it");
    }

    @Test
    void nullsBecomeEmpty() {
        NegativeMatch match = new NegativeMatch(null, null);
        ConditionsSummary summary = new ConditionsSummary(-1, -1, null);

        assertThat(match.autoConfiguration()).isEmpty();
        assertThat(match.reason()).isEmpty();
        assertThat(summary).isEqualTo(ConditionsSummary.empty());
    }

    @Test
    void samplesCannotBeChanged() {
        ConditionsSummary summary = ConditionsSummary.of(0, List.of(new NegativeMatch("A", "r")), 5);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> summary.negativeMatchSamples().clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
