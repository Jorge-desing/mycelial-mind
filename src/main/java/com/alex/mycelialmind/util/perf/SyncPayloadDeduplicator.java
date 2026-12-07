package com.alex.mycelialmind.util.perf;

import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Clean-room per-recipient payload deduplicator with periodic heartbeat resync, suppressing
 * redundant identical sync packets between ticks while forcing immediate delivery on any state delta.
 *
 * @param <K> recipient key type (such as player {@code UUID})
 * @param <P> immutable payload value compared via {@link Objects#equals(Object, Object)}
 */
public final class SyncPayloadDeduplicator<K, P> {
    private final long heartbeatTicks;
    private final ConcurrentHashMap<K, SentRecord<P>> lastSentByKey = new ConcurrentHashMap<>();

    private record SentRecord<P>(P payload, long sentTick) {}

    /**
     * @param heartbeatTicks maximum ticks before resending an unchanged payload (>= 1)
     */
    public SyncPayloadDeduplicator(long heartbeatTicks) {
        if (heartbeatTicks < 1L) {
            throw new IllegalArgumentException("heartbeatTicks must be >= 1, got " + heartbeatTicks);
        }
        this.heartbeatTicks = heartbeatTicks;
    }

    public long heartbeatTicks() {
        return heartbeatTicks;
    }

    /**
     * Returns {@code true} if {@code payload} differs from the last sent payload for {@code key}
     * or the heartbeat interval elapsed, recording the send atomically when approved.
     */
    public boolean shouldSend(K key, P payload, long currentTick) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(payload, "payload");
        boolean[] shouldDeliver = {false};
        lastSentByKey.compute(key, (ignored, prev) -> {
            if (prev != null
                    && Objects.equals(prev.payload(), payload)
                    && currentTick >= prev.sentTick()
                    && (currentTick - prev.sentTick()) < heartbeatTicks) {
                return prev;
            }
            shouldDeliver[0] = true;
            return new SentRecord<>(payload, currentTick);
        });
        return shouldDeliver[0];
    }

    /** Records an out-of-band or forced send (e.g., login or dimension change) to update the baseline. */
    public void recordSent(K key, P payload, long currentTick) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(payload, "payload");
        lastSentByKey.put(key, new SentRecord<>(payload, currentTick));
    }

    /** Evicts tracking state for {@code key} (e.g., on player disconnect). */
    public void invalidate(K key) {
        if (key != null) {
            lastSentByKey.remove(key);
        }
    }

    /** Clears all tracked recipients. */
    public void clear() {
        lastSentByKey.clear();
    }

    /** Returns the number of currently tracked recipients. */
    public int trackedCount() {
        return lastSentByKey.size();
    }
}
