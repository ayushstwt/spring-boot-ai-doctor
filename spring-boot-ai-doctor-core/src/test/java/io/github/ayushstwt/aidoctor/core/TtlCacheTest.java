package io.github.ayushstwt.aidoctor.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class TtlCacheTest {

    private final MutableClock clock = new MutableClock();

    @Test
    void returnsWhatWasPut() {
        TtlCache<String, String> cache = new TtlCache<>(Duration.ofMinutes(1), 1, clock);
        assertThat(cache.get("a")).isEmpty();

        cache.put("a", "one");

        assertThat(cache.get("a")).contains("one");
    }

    @Test
    void entryExpiresAfterTheTtl() {
        TtlCache<String, String> cache = new TtlCache<>(Duration.ofMinutes(1), 1, clock);
        cache.put("a", "one");

        clock.advance(Duration.ofSeconds(59));
        assertThat(cache.get("a")).contains("one");

        clock.advance(Duration.ofSeconds(1));
        assertThat(cache.get("a")).isEmpty();
    }

    @Test
    void keepsAtMostMaxEntriesAndDropsTheOldest() {
        TtlCache<String, String> cache = new TtlCache<>(Duration.ofMinutes(1), 2, clock);
        cache.put("a", "1");
        cache.put("b", "2");
        cache.put("c", "3");

        assertThat(cache.get("a")).isEmpty();
        assertThat(cache.get("b")).contains("2");
        assertThat(cache.get("c")).contains("3");
    }

    @Test
    void putAgainReplacesAndRestartsTheTtl() {
        TtlCache<String, String> cache = new TtlCache<>(Duration.ofMinutes(1), 1, clock);
        cache.put("a", "old");
        clock.advance(Duration.ofSeconds(50));
        cache.put("a", "new");
        clock.advance(Duration.ofSeconds(50));

        assertThat(cache.get("a")).contains("new");
    }

    @Test
    void clearRemovesEverything() {
        TtlCache<String, String> cache = new TtlCache<>(Duration.ofMinutes(1), 1, clock);
        cache.put("a", "one");
        cache.clear();

        assertThat(cache.get("a")).isEmpty();
    }

    @Test
    void rejectsInvalidArguments() {
        assertThatThrownBy(() -> new TtlCache<String, String>(Duration.ZERO, 1, clock))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TtlCache<String, String>(Duration.ofSeconds(1), 0, clock))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void survivesConcurrentUse() throws Exception {
        TtlCache<Integer, Integer> cache = new TtlCache<>(Duration.ofMinutes(1), 3, clock);
        ExecutorService executor = Executors.newFixedThreadPool(8);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int task = 0; task < 8; task++) {
                int offset = task;
                futures.add(executor.submit(() -> {
                    for (int i = 0; i < 1_000; i++) {
                        cache.put(i % 5, offset);
                        cache.get(i % 5);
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
        long present = java.util.stream.IntStream.range(0, 5).filter(key -> cache.get(key).isPresent()).count();
        assertThat(present).isLessThanOrEqualTo(3);
    }
}
