package com.alex.mycelialmind.util.perf;

import java.util.Arrays;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Clean-room fixed-capacity 2-way set-associative cache for pure reference-identity flyweight
 * predicates (such as {@code BlockState} or {@code Block} eligibility checks).
 *
 * <p>Each bucket retains two immutable MRU slots so alternating hash collisions never thrash
 * the cache and steady-state cache hits incur zero heap allocations without locking reads.
 *
 * @param <T> flyweight key type compared by reference identity ({@code ==})
 */
public final class DirectMappedPredicateCache<T> {
    private final int mask;
    private final Slot<T>[] way0;
    private final Slot<T>[] way1;
    private final Predicate<T> predicate;

    private record Slot<T>(T key, boolean value) {}

    /**
     * Creates a 2-way set-associative cache whose total slot capacity must be a positive power of two.
     *
     * @param capacity total number of slots across both ways (power of two, >= 2)
     * @param predicate pure predicate evaluated on cache misses
     */
    @SuppressWarnings("unchecked")
    public DirectMappedPredicateCache(int capacity, Predicate<T> predicate) {
        if (capacity < 2 || (capacity & (capacity - 1)) != 0) {
            throw new IllegalArgumentException("capacity must be a power of two >= 2, got " + capacity);
        }
        this.predicate = Objects.requireNonNull(predicate, "predicate");
        int buckets = capacity >>> 1;
        this.mask = buckets - 1;
        this.way0 = (Slot<T>[]) new Slot<?>[buckets];
        this.way1 = (Slot<T>[]) new Slot<?>[buckets];
    }

    /**
     * Returns the cached boolean result for {@code key}, evaluating the underlying predicate on miss.
     */
    public boolean get(T key) {
        if (key == null) {
            return predicate.test(null);
        }
        int bucket = mixIndex(System.identityHashCode(key)) & mask;
        Slot<T> s0 = way0[bucket];
        if (s0 != null && s0.key() == key) {
            return s0.value();
        }
        Slot<T> s1 = way1[bucket];
        if (s1 != null && s1.key() == key) {
            return s1.value();
        }
        boolean computed = predicate.test(key);
        way1[bucket] = s0;
        way0[bucket] = new Slot<>(key, computed);
        return computed;
    }

    /** Clears all cached entries across both ways. */
    public void clear() {
        Arrays.fill(way0, null);
        Arrays.fill(way1, null);
    }

    /** Returns the fixed total power-of-two slot capacity. */
    public int capacity() {
        return way0.length << 1;
    }

    private static int mixIndex(int hash) {
        int h = hash ^ (hash >>> 16);
        h *= 0x85ebca6b;
        return h ^ (h >>> 13);
    }
}
