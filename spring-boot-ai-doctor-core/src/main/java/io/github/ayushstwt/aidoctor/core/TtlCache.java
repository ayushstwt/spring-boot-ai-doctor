package io.github.ayushstwt.aidoctor.core;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * A small thread-safe cache whose entries expire after a fixed time. It keeps at most
 * {@code maxEntries} entries, the oldest one is dropped to make room.
 *
 * <p>Time comes from a {@link Clock}, so that tests need no sleeping. An expired entry is
 * never returned.
 *
 * @param <K> key type
 * @param <V> value type
 */
public final class TtlCache<K, V> {

    private final Duration ttl;

    private final int maxEntries;

    private final Clock clock;

    private final Map<K, Entry<V>> entries = new LinkedHashMap<>();

    public TtlCache(Duration ttl, int maxEntries, Clock clock) {
        Objects.requireNonNull(ttl, "ttl");
        if (ttl.isNegative() || ttl.isZero()) {
            throw new IllegalArgumentException("ttl must be positive");
        }
        if (maxEntries < 1) {
            throw new IllegalArgumentException("maxEntries must be at least 1");
        }
        this.ttl = ttl;
        this.maxEntries = maxEntries;
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** The value for the key, or empty if there is none or it has expired. */
    public synchronized Optional<V> get(K key) {
        Entry<V> entry = entries.get(key);
        if (entry == null) {
            return Optional.empty();
        }
        if (!clock.instant().isBefore(entry.expiresAt())) {
            entries.remove(key);
            return Optional.empty();
        }
        return Optional.of(entry.value());
    }

    public synchronized void put(K key, V value) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");
        entries.remove(key);
        while (entries.size() >= maxEntries) {
            K oldest = entries.keySet().iterator().next();
            entries.remove(oldest);
        }
        entries.put(key, new Entry<>(value, clock.instant().plus(ttl)));
    }

    public synchronized void clear() {
        entries.clear();
    }

    private record Entry<V>(V value, Instant expiresAt) {
    }
}
