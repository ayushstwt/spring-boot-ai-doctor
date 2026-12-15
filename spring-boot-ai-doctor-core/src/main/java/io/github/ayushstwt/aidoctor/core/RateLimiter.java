package io.github.ayushstwt.aidoctor.core;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;

/**
 * Limits how often something may happen: a minimum time between two calls, and a maximum
 * number of calls in any rolling hour. It is thread-safe and takes its time from a
 * {@link Clock}.
 *
 * <p>Only allowed calls are counted. A denied call changes nothing.
 */
public final class RateLimiter {

    private static final Duration WINDOW = Duration.ofHours(1);

    private final Duration minInterval;

    private final int maxPerHour;

    private final Clock clock;

    private final Deque<Instant> calls = new ArrayDeque<>();

    /**
     * @param minInterval minimum time between two allowed calls, zero for none
     * @param maxPerHour  most allowed calls in any rolling hour, at least 1
     */
    public RateLimiter(Duration minInterval, int maxPerHour, Clock clock) {
        Objects.requireNonNull(minInterval, "minInterval");
        if (minInterval.isNegative()) {
            throw new IllegalArgumentException("minInterval must not be negative");
        }
        if (maxPerHour < 1) {
            throw new IllegalArgumentException("maxPerHour must be at least 1");
        }
        this.minInterval = minInterval;
        this.maxPerHour = maxPerHour;
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** Asks for one call. If it is allowed, it is counted. */
    public synchronized Decision tryAcquire() {
        Instant now = clock.instant();
        while (!calls.isEmpty() && !calls.peekFirst().plus(WINDOW).isAfter(now)) {
            calls.removeFirst();
        }
        Duration wait = Duration.ZERO;
        if (!calls.isEmpty()) {
            Duration sinceLast = Duration.between(calls.peekLast(), now);
            if (sinceLast.compareTo(minInterval) < 0) {
                wait = minInterval.minus(sinceLast);
            }
        }
        if (calls.size() >= maxPerHour) {
            Duration untilFree = Duration.between(now, calls.peekFirst().plus(WINDOW));
            if (untilFree.compareTo(wait) > 0) {
                wait = untilFree;
            }
        }
        if (wait.isZero() || wait.isNegative()) {
            calls.addLast(now);
            return Decision.ALLOWED;
        }
        return new Decision(false, secondsRoundedUp(wait));
    }

    private static long secondsRoundedUp(Duration duration) {
        long seconds = duration.getSeconds() + (duration.getNano() > 0 ? 1 : 0);
        return Math.max(1, seconds);
    }

    /**
     * @param allowed           whether the call may go ahead
     * @param retryAfterSeconds when to ask again if it was denied, otherwise 0
     */
    public record Decision(boolean allowed, long retryAfterSeconds) {

        static final Decision ALLOWED = new Decision(true, 0);
    }
}
