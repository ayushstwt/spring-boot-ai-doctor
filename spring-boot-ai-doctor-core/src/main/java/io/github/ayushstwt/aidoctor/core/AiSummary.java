package io.github.ayushstwt.aidoctor.core;

import java.time.Instant;

/**
 * The answer of the optional AI summary of the diagnostics. It always has a {@link Status}, so
 * that a caller can tell a summary from the reason why there is none.
 *
 * @param status            what happened
 * @param text              the summary, only with {@link Status#OK}, otherwise {@code null}
 * @param generatedAt       when the text was produced by the provider, {@code null} without text
 * @param cached            whether the text comes from the cache and not from a new call
 * @param message           a short hint when there is no summary, never a request, a key or the
 *                          message of an exception
 * @param retryAfterSeconds with {@link Status#RATE_LIMITED}, when to ask again, otherwise
 *                          {@code null}
 */
public record AiSummary(
        Status status,
        String text,
        Instant generatedAt,
        boolean cached,
        String message,
        Long retryAfterSeconds) {

    public enum Status {
        /** There is a summary. */
        OK,
        /** The feature is switched off. */
        DISABLED,
        /** Asked too often, see {@code retryAfterSeconds}. */
        RATE_LIMITED,
        /** Switched on, but no summary could be made right now. */
        UNAVAILABLE
    }

    public AiSummary {
        status = status == null ? Status.UNAVAILABLE : status;
    }

    public static AiSummary ok(String text, Instant generatedAt) {
        return new AiSummary(Status.OK, text, generatedAt, false, null, null);
    }

    public static AiSummary disabled(String message) {
        return new AiSummary(Status.DISABLED, null, null, false, message, null);
    }

    public static AiSummary rateLimited(long retryAfterSeconds) {
        return new AiSummary(Status.RATE_LIMITED, null, null, false,
                "Too many requests, try again later", retryAfterSeconds);
    }

    public static AiSummary unavailable(String message) {
        return new AiSummary(Status.UNAVAILABLE, null, null, false, message, null);
    }

    /** The same summary, marked as served from the cache. */
    public AiSummary asCached() {
        return new AiSummary(status, text, generatedAt, true, message, retryAfterSeconds);
    }
}
