package io.github.ayushstwt.aidoctor.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;

class DiagnosticsReportTest {

    @Test
    void nullsBecomeEmptySections() {
        DiagnosticsReport report = new DiagnosticsReport(null, null, null, null, null);

        assertThat(report.libraryVersion()).isEqualTo("unknown");
        assertThat(report.settings()).isEmpty();
        assertThat(report.conditions()).isEqualTo(ConditionsSummary.empty());
        assertThat(report.beans()).isEqualTo(BeanSummary.empty());
        assertThat(report.errors()).isEmpty();
    }

    @Test
    void keepsTheOrderOfSettingsAndCannotBeChanged() {
        Map<String, String> settings = new java.util.LinkedHashMap<>();
        settings.put("b", "1");
        settings.put("a", "2");

        DiagnosticsReport report = new DiagnosticsReport("0.4.0", settings, null, null, null);

        assertThat(report.settings().keySet()).containsExactly("b", "a");
        assertThatThrownBy(() -> report.settings().put("c", "3")).isInstanceOf(UnsupportedOperationException.class);
    }
}
