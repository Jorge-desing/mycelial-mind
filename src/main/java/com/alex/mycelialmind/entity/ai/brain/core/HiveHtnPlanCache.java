package com.alex.mycelialmind.entity.ai.brain.core;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;

/**
 * Bounded LRU cache mapping discretized {@link HiveHtnWorldState} signatures to planned
 * HTN sequences, reducing repetitive tree expansion under steady-state combat conditions.
 */
public final class HiveHtnPlanCache {
    public static final int DEFAULT_MAX_ENTRIES = 256;

    public record Signature(
            String archetype,
            String rootId,
            String campaignOp,
            String role,
            String dominantHabit,
            int habitProfileMask,
            int predictionOrder,
            int hpBucket,
            int flagsMask,
            int bandwidthTierOrdinal) {
        public static Signature fromState(String archetype, String rootId, HiveHtnWorldState state) {
            float hp = state != null ? state.getFloat(HiveHtnWorldState.KEY_HP_RATIO, 1.0F) : 1.0F;
            int hpBucket = Math.max(0, Math.min(4, (int) Math.floor(hp * 4.99F)));
            int flags = 0;
            if (state != null) {
                if (state.getBool(HiveHtnWorldState.KEY_HAS_TARGET)) flags |= 1;
                if (state.getBool(HiveHtnWorldState.KEY_NEAR_PYLON)) flags |= 1 << 1;
                if (state.getBool(HiveHtnWorldState.KEY_HAS_NODE)) flags |= 1 << 2;
                if (state.getBool(HiveHtnWorldState.KEY_DESYNCED)) flags |= 1 << 3;
                if (state.getBool(HiveHtnWorldState.KEY_FRENZY)) flags |= 1 << 4;
                if (state.getInt(HiveHtnWorldState.KEY_NEARBY_ALLIES, 0) > 0) flags |= 1 << 5;
                if (state.getFloat(HiveHtnWorldState.KEY_SENSORY_CONF, 0.0F) >= 0.20F) flags |= 1 << 6;
                if (state.getBool(HiveHtnWorldState.KEY_RAID_ACTIVE)) flags |= 1 << 7;
                if (state.getBool(HiveHtnWorldState.KEY_NEEDS_REST)) flags |= 1 << 8;
                if (state.getBool(HiveHtnWorldState.KEY_HAS_COLONY_ORDER)) flags |= 1 << 9;
                if (state.getBool(HiveHtnWorldState.KEY_FRACTURED)) flags |= 1 << 10;
                if (state.getBool(HiveHtnWorldState.KEY_COGNITIVE_SHOCK)) flags |= 1 << 11;
            }
            int bwOrdinal = state != null ? state.getInt(HiveHtnWorldState.KEY_BANDWIDTH_TIER, 2) : 2;
            int predOrder = state != null ? state.getInt(HiveHtnWorldState.KEY_PREDICTION_ORDER, 0) : 0;
            String op = state != null ? state.getString(HiveHtnWorldState.KEY_CAMPAIGN_OP, "") : "";
            String role = state != null ? state.getString(HiveHtnWorldState.KEY_SQUAD_ROLE, "") : "";
            String habit = state != null ? state.getString(HiveHtnWorldState.KEY_DOMINANT_HABIT, "") : "";
            int habitMask = state == null
                    ? 0
                    : (bucketWeight(state.getFloat(HiveHtnWorldState.KEY_HABIT_SHIELD, 0.0F)))
                            | (bucketWeight(state.getFloat(HiveHtnWorldState.KEY_HABIT_AERIAL, 0.0F)) << 2)
                            | (bucketWeight(state.getFloat(HiveHtnWorldState.KEY_HABIT_TRAP, 0.0F)) << 4);
            return new Signature(
                    archetype != null ? archetype : "",
                    rootId != null ? rootId : "",
                    op,
                    role,
                    habit,
                    habitMask,
                    predOrder,
                    hpBucket,
                    flags,
                    bwOrdinal);
        }

        private static int bucketWeight(float weight) {
            if (weight <= 0.0F) return 0;
            if (weight < 0.35F) return 1;
            if (weight < 0.70F) return 2;
            return 3;
        }
    }

    private final int maxEntries;
    private final Map<Signature, HiveHtnPlanner.HtnPlan> cache;
    private long hits = 0L;
    private long misses = 0L;

    public HiveHtnPlanCache() {
        this(DEFAULT_MAX_ENTRIES);
    }

    public HiveHtnPlanCache(int maxEntries) {
        this.maxEntries = Math.max(16, maxEntries);
        this.cache = new LinkedHashMap<>(64, 0.75F, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Signature, HiveHtnPlanner.HtnPlan> eldest) {
                return size() > HiveHtnPlanCache.this.maxEntries;
            }
        };
    }

    @Nullable
    public synchronized HiveHtnPlanner.HtnPlan get(@Nullable Signature sig) {
        if (sig == null) {
            return null;
        }
        HiveHtnPlanner.HtnPlan stored = this.cache.get(sig);
        if (stored == null) {
            this.misses++;
            return null;
        }
        this.hits++;
        return new HiveHtnPlanner.HtnPlan(
                new ArrayDeque<>(stored.primitives()),
                stored.rootId(),
                List.copyOf(stored.methodTrace()),
                stored.score(),
                0);
    }

    public synchronized void put(@Nullable Signature sig, @Nullable HiveHtnPlanner.HtnPlan plan) {
        if (sig != null && plan != null && !plan.primitives().isEmpty()) {
            this.cache.put(
                    sig,
                    new HiveHtnPlanner.HtnPlan(
                            new ArrayDeque<>(plan.primitives()),
                            plan.rootId(),
                            List.copyOf(plan.methodTrace()),
                            plan.score(),
                            plan.expansionsUsed()));
        }
    }

    public synchronized void invalidate(@Nullable Signature sig) {
        if (sig != null) {
            this.cache.remove(sig);
        }
    }

    public synchronized void clear() {
        this.cache.clear();
    }

    public synchronized int size() {
        return this.cache.size();
    }

    public synchronized long hits() {
        return this.hits;
    }

    public synchronized long misses() {
        return this.misses;
    }

    public synchronized double hitRate() {
        long total = this.hits + this.misses;
        return total > 0L ? (double) this.hits / total : 0.0D;
    }
}
