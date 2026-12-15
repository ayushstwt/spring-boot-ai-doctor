package io.github.ayushstwt.aidoctor.core;

import java.util.List;

/**
 * How many auto-configurations matched and how many did not, with a bounded sample of
 * those that did not.
 *
 * @param positiveMatches       configuration classes whose conditions all matched
 * @param negativeMatches       configuration classes with a condition that did not match
 * @param negativeMatchSamples  at most {@link #DEFAULT_MAX_ENTRIES} (or the limit given to
 *                              {@link #of}) of the negative matches
 */
public record ConditionsSummary(
        int positiveMatches,
        int negativeMatches,
        List<NegativeMatch> negativeMatchSamples) {

    public static final int DEFAULT_MAX_ENTRIES = 20;

    /** Longest reason kept, so that a report stays small. */
    public static final int MAX_REASON_LENGTH = 200;

    private static final String ELLIPSIS = "...";

    public ConditionsSummary {
        positiveMatches = Math.max(0, positiveMatches);
        negativeMatches = Math.max(0, negativeMatches);
        negativeMatchSamples = negativeMatchSamples == null ? List.of() : List.copyOf(negativeMatchSamples);
    }

    /** No matches at all, for a report that could not be read. */
    public static ConditionsSummary empty() {
        return new ConditionsSummary(0, 0, List.of());
    }

    /**
     * Keeps the first {@code maxEntries} of the negative matches. The totals are not bounded.
     *
     * @param negatives all negative matches, in the order they are to be shown
     * @param maxEntries how many to keep, a negative number counts as none
     */
    public static ConditionsSummary of(int positiveMatches, List<NegativeMatch> negatives, int maxEntries) {
        List<NegativeMatch> all = negatives == null ? List.of() : negatives;
        int limit = Math.max(0, Math.min(maxEntries, all.size()));
        return new ConditionsSummary(positiveMatches, all.size(), all.subList(0, limit));
    }

    /**
     * A configuration class that was not applied.
     *
     * @param autoConfiguration the fully qualified class name
     * @param reason            why, cut to {@value #MAX_REASON_LENGTH} characters
     */
    public record NegativeMatch(String autoConfiguration, String reason) {

        public NegativeMatch {
            autoConfiguration = autoConfiguration == null ? "" : autoConfiguration;
            reason = shorten(reason);
        }

        private static String shorten(String reason) {
            if (reason == null) {
                return "";
            }
            String text = reason.strip().replaceAll("\\s+", " ");
            if (text.length() <= MAX_REASON_LENGTH) {
                return text;
            }
            return text.substring(0, MAX_REASON_LENGTH - ELLIPSIS.length()) + ELLIPSIS;
        }
    }
}
