package io.github.ayushstwt.aidoctor.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * How many beans an application has, and where they come from.
 *
 * @param totalBeans       number of bean definitions
 * @param beansPerPackage  bean count per top-level package, the largest first, at most
 *                         {@link #MAX_PACKAGES} entries
 */
public record BeanSummary(int totalBeans, Map<String, Integer> beansPerPackage) {

    public static final int MAX_PACKAGES = 10;

    static final String DEFAULT_PACKAGE = "(default)";

    /** {@code org.springframework} rather than {@code org}, which would say little. */
    static final int PACKAGE_SEGMENTS = 2;

    public BeanSummary {
        totalBeans = Math.max(0, totalBeans);
        // Copied in order, Map.copyOf would lose the ranking
        beansPerPackage = beansPerPackage == null
                ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(beansPerPackage));
    }

    public static BeanSummary empty() {
        return new BeanSummary(0, Map.of());
    }

    /**
     * @param totalBeans the number of beans, which may be more than {@code typeNames} when the
     *                   type of some beans is not known
     * @param typeNames  class names of the beans, {@code null} entries are skipped
     */
    public static BeanSummary of(int totalBeans, Collection<String> typeNames) {
        Map<String, Integer> counts = new HashMap<>();
        if (typeNames != null) {
            for (String typeName : typeNames) {
                if (typeName != null && !typeName.isBlank()) {
                    counts.merge(topLevelPackage(typeName), 1, Integer::sum);
                }
            }
        }
        List<Map.Entry<String, Integer>> ranked = new ArrayList<>(counts.entrySet());
        ranked.sort(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()));
        Map<String, Integer> top = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : ranked.subList(0, Math.min(MAX_PACKAGES, ranked.size()))) {
            top.put(entry.getKey(), entry.getValue());
        }
        return new BeanSummary(totalBeans, top);
    }

    static String topLevelPackage(String className) {
        int lastDot = className.lastIndexOf('.');
        if (lastDot < 0) {
            return DEFAULT_PACKAGE;
        }
        String[] segments = className.substring(0, lastDot).split("\\.");
        int count = Math.min(PACKAGE_SEGMENTS, segments.length);
        return String.join(".", java.util.Arrays.copyOf(segments, count));
    }
}
