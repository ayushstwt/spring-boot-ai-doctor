package io.github.ayushstwt.aidoctor.core;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A snapshot of the running application. It is deterministic, nothing in it comes from an AI.
 *
 * @param libraryVersion version of AI Doctor, {@code unknown} when it cannot be found
 * @param settings       the {@code ai-doctor.*} settings that are safe to show
 * @param conditions     auto-configuration matches
 * @param beans          bean counts
 * @param errors         short notes about sections that could not be built, empty if none
 */
public record DiagnosticsReport(
        String libraryVersion,
        Map<String, String> settings,
        ConditionsSummary conditions,
        BeanSummary beans,
        List<String> errors) {

    public DiagnosticsReport {
        libraryVersion = libraryVersion == null || libraryVersion.isBlank() ? "unknown" : libraryVersion;
        settings = settings == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(settings));
        conditions = conditions == null ? ConditionsSummary.empty() : conditions;
        beans = beans == null ? BeanSummary.empty() : beans;
        errors = errors == null ? List.of() : List.copyOf(errors);
    }
}
