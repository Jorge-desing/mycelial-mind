package com.alex.mycelialmind.entity.ai.brain.core;

import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;

/**
 * Per-{@link ServerLevel} global HTN replan budget capping full decompositions per server tick
 * (default {@value #MAX_PLANS_PER_TICK}) to guarantee stable 20 TPS even during large swarms.
 */
public final class HiveHtnBudget {
    public static final int MAX_PLANS_PER_TICK = 6;

    private static final class LevelBudget {
        private long tick = Long.MIN_VALUE;
        private int usedThisTick = 0;
        private long totalGranted = 0L;
        private long totalDenied = 0L;

        private boolean tryAcquire(long gameTime, int limit) {
            if (gameTime != this.tick) {
                this.tick = gameTime;
                this.usedThisTick = 0;
            }
            if (this.usedThisTick < limit) {
                this.usedThisTick++;
                this.totalGranted++;
                return true;
            }
            this.totalDenied++;
            return false;
        }
    }

    private static final Map<Object, LevelBudget> LEVEL_BUDGETS = new IdentityHashMap<>();

    private HiveHtnBudget() {}

    public static synchronized boolean tryAcquire(@Nullable ServerLevel level, long gameTime) {
        return tryAcquire(level, gameTime, MAX_PLANS_PER_TICK);
    }

    public static synchronized boolean tryAcquire(@Nullable ServerLevel level, long gameTime, int maxPlansPerTick) {
        if (level == null) {
            return true;
        }
        return tryAcquireForBucket(level, gameTime, maxPlansPerTick);
    }

    public static synchronized boolean tryAcquireForBucket(
            @Nullable Object bucketKey, long gameTime, int maxPlansPerTick) {
        if (bucketKey == null) {
            return true;
        }
        LevelBudget state = LEVEL_BUDGETS.computeIfAbsent(bucketKey, unused -> new LevelBudget());
        return state.tryAcquire(gameTime, Math.max(1, maxPlansPerTick));
    }

    public static synchronized long getGrantedCount(@Nullable Object levelOrBucket) {
        LevelBudget state = levelOrBucket != null ? LEVEL_BUDGETS.get(levelOrBucket) : null;
        return state != null ? state.totalGranted : 0L;
    }

    public static synchronized long getDeniedCount(@Nullable Object levelOrBucket) {
        LevelBudget state = levelOrBucket != null ? LEVEL_BUDGETS.get(levelOrBucket) : null;
        return state != null ? state.totalDenied : 0L;
    }

    public static synchronized String formatTelemetry(@Nullable Object levelOrBucket) {
        LevelBudget state = levelOrBucket != null ? LEVEL_BUDGETS.get(levelOrBucket) : null;
        if (state == null) {
            return "htnBudget=0/0";
        }
        return String.format(
                Locale.ROOT,
                "htnBudget=%d/%d(denied=%d)",
                state.totalGranted,
                state.totalGranted + state.totalDenied,
                state.totalDenied);
    }

    public static synchronized void clearLevel(@Nullable Object levelOrBucket) {
        if (levelOrBucket != null) {
            LEVEL_BUDGETS.remove(levelOrBucket);
        }
    }

    public static synchronized void clearAll() {
        LEVEL_BUDGETS.clear();
    }
}
