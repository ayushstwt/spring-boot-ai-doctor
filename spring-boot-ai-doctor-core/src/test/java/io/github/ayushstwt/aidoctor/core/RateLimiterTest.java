package io.github.ayushstwt.aidoctor.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.ayushstwt.aidoctor.core.RateLimiter.Decision;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;

class RateLimiterTest {

    private final MutableClock clock = new MutableClock();

    @Test
    void firstCallIsAllowed() {
        Decision decision = new RateLimiter(Duration.ofSeconds(30), 5, clock).tryAcquire();

        assertThat(decision.allowed()).isTrue();
        assertThat(decision.retryAfterSeconds()).isZero();
    }

    @Test
    void minimumIntervalDeniesWithRetryAfter() {
        RateLimiter limiter = new RateLimiter(Duration.ofSeconds(30), 5, clock);
        limiter.tryAcquire();

        clock.advance(Duration.ofSeconds(10));
        Decision denied = limiter.tryAcquire();

        assertThat(denied.allowed()).isFalse();
        assertThat(denied.retryAfterSeconds()).isEqualTo(20);

        clock.advance(Duration.ofSeconds(20));
        assertThat(limiter.tryAcquire().allowed()).isTrue();
    }

    @Test
    void retryAfterIsRoundedUp() {
        RateLimiter limiter = new RateLimiter(Duration.ofSeconds(30), 5, clock);
        limiter.tryAcquire();
        clock.advance(Duration.ofMillis(29_500));

        assertThat(limiter.tryAcquire().retryAfterSeconds()).isEqualTo(1);
    }

    @Test
    void deniedCallDoesNotRestartTheInterval() {
        RateLimiter limiter = new RateLimiter(Duration.ofSeconds(30), 5, clock);
        limiter.tryAcquire();
        clock.advance(Duration.ofSeconds(20));
        limiter.tryAcquire();
        clock.advance(Duration.ofSeconds(10));

        assertThat(limiter.tryAcquire().allowed()).isTrue();
    }

    @Test
    void hourlyCapDeniesUntilTheOldestCallLeavesTheWindow() {
        RateLimiter limiter = new RateLimiter(Duration.ZERO, 3, clock);
        for (int i = 0; i < 3; i++) {
            assertThat(limiter.tryAcquire().allowed()).isTrue();
            clock.advance(Duration.ofMinutes(1));
        }

        Decision denied = limiter.tryAcquire();
        assertThat(denied.allowed()).isFalse();
        // The first call was 3 minutes ago, it leaves the window in 57 minutes
        assertThat(denied.retryAfterSeconds()).isEqualTo(57 * 60);

        clock.advance(Duration.ofMinutes(57));
        assertThat(limiter.tryAcquire().allowed()).isTrue();
    }

    @Test
    void windowRollsOver() {
        RateLimiter limiter = new RateLimiter(Duration.ZERO, 2, clock);
        limiter.tryAcquire();
        limiter.tryAcquire();
        assertThat(limiter.tryAcquire().allowed()).isFalse();

        clock.advance(Duration.ofHours(1));

        assertThat(limiter.tryAcquire().allowed()).isTrue();
        assertThat(limiter.tryAcquire().allowed()).isTrue();
        assertThat(limiter.tryAcquire().allowed()).isFalse();
    }

    @Test
    void retryAfterIsTheLongerOfBothRules() {
        RateLimiter limiter = new RateLimiter(Duration.ofSeconds(30), 1, clock);
        limiter.tryAcquire();
        clock.advance(Duration.ofSeconds(5));

        assertThat(limiter.tryAcquire().retryAfterSeconds()).isEqualTo(3_595);
    }

    @Test
    void neverAllowsMoreThanTheCapUnderConcurrency() throws Exception {
        RateLimiter limiter = new RateLimiter(Duration.ZERO, 10, clock);
        AtomicInteger allowed = new AtomicInteger();
        ExecutorService executor = Executors.newFixedThreadPool(8);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < 100; i++) {
                futures.add(executor.submit(() -> {
                    if (limiter.tryAcquire().allowed()) {
                        allowed.incrementAndGet();
                    }
                }));
            }
            for (Future<?> future : futures) {
                future.get();
            }
        }
        finally {
            executor.shutdownNow();
        }
        assertThat(allowed).hasValue(10);
    }

    @Test
    void rejectsInvalidArguments() {
        assertThatThrownBy(() -> new RateLimiter(Duration.ofSeconds(-1), 1, clock))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RateLimiter(Duration.ZERO, 0, clock))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
