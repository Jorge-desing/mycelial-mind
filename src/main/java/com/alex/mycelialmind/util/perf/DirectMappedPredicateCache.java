package com.alex.mycelialmind.util.perf;

import java.util.Arrays;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Clean-room fixed-capacity direct-mapped cache for pure reference-identity flyweight predicates
 * (such as {@code BlockState} or {@code Block} eligibility checks), eliminating repeated predicate evaluation
 * without dynamic bucket allocation on cache hits.
 *
 * @param <T> flyweight key type compared by reference identity ({@code ==})
 */
public final class DirectMappedPredicateCache<T> {
    private final int mask;
    private final Slot<T>[] table;
    private final Predicate<T> predicate;

    private record Slot<T>(T key, boolean value) {}

    /**
     * Creates a direct-mapped cache whose capacity must be a positive power of two.
     *
     * @param capacity number of slots (power of two, >= 2)
     * @param predicate pure predicate evaluated on cache misses
     */
    @SuppressWarnings("unchecked")
    public DirectMappedPredicateCache(int capacity, Predicate<T> predicate) {
        if (capacity < 2 || (capacity & (capacity - 1)) != 0) {
            throw new IllegalArgumentException("capacity must be a power of two >= 2, got " + capacity);
        }
        this.predicate = Objects.requireNonNull(predicate, "predicate");
        this.mask = capacity - 1;
        this.table = (Slot<T>[]) new Slot<?>[capacity];
    }

    /**
     * Returns the cached boolean result for {@code key}, evaluating the underlying predicate on miss.
     */
    public boolean get(T key) {
        if (key == null) {
            return predicate.test(null);
        }
        int idx = mixIndex(System.identityHashCode(key)) & mask;
        Slot<T> slot = table[idx];
        if (slot != null && slot.key() == key) {
            return slot.value();
        }
        boolean computed = predicate.test(key);
        table[idx] = new Slot<>(key, computed);
        return computed;
    }

    /** Clears all cached entries. */
    public void clear() {
        Arrays.fill(table, null);
    }

    /** Returns the fixed power-of-two slot capacity. */
    public int capacity() {
        return table.length;
    }

    private static int mixIndex(int hash) {
        int h = hash ^ (hash >>> 16);
        h *= 0x85ebca6b;
        return h ^ (h >>> 13);
    }
}
