package com.alex.mycelialmind.entity.ai.brain.core;

import net.minecraft.server.level.ServerLevel;

import javax.annotation.Nullable;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Adaptive per-{@link ServerLevel} CPU budget governor and dynamic LOD multiplier calculator
 * for {@link HiveBrain}. Never starves bosses or high-priority combat entities near players,
 * while smoothly throttling distant idle entities when brain tick load spikes.
 */
public final class HiveBrainGovernor {
    public static final int DEFAULT_SOFT_BUDGET = 48;
    public static final int DEFAULT_HARD_BUDGET = 96;

    public static final class LevelState {
        private long activeGameTime = Long.MIN_VALUE;
        private int currentTickSteps = 0;
        private int currentTickGovernorSkips = 0;
        private long currentTickNanos = 0L;
        private int lastCompletedSteps = 0;
        private int lastCompletedSkips = 0;
        private double emaTickMicros = 0.0D;

        private void rollIfNeeded(long gameTime) {
            if (this.activeGameTime != gameTime) {
                if (this.activeGameTime != Long.MIN_VALUE) {
                    this.lastCompletedSteps = this.currentTickSteps;
                    this.lastCompletedSkips = this.currentTickGovernorSkips;
                    double sampleMicros = this.currentTickNanos / 1000.0D;
                    this.emaTickMicros = this.emaTickMicros <= 0.0D
                            ? sampleMicros
                            : (this.emaTickMicros * 0.85D + sampleMicros * 0.15D);
                }
                this.activeGameTime = gameTime;
                this.currentTickSteps = 0;
                this.currentTickGovernorSkips = 0;
                this.currentTickNanos = 0L;
            }
        }

        public int activeSteps() {
            return Math.max(this.currentTickSteps, this.lastCompletedSteps);
        }

        public int lastSteps() {
            return this.lastCompletedSteps;
        }

        public int lastSkips() {
            return this.lastCompletedSkips;
        }

        public double emaTickMicros() {
            return this.emaTickMicros;
        }
    }

    private static final Map<ServerLevel, LevelState> LEVEL_STATES = new IdentityHashMap<>();

    private HiveBrainGovernor() {
    }

    public static int computeGovernorLodMultiplier(
            int activeBrainsThisTick,
            int softBudget,
            int hardBudget,
            boolean highPriority,
            boolean nearPlayer) {
        if (highPriority) {
            return 1;
        }
        int safeSoft = Math.max(1, softBudget);
        int safeHard = Math.max(safeSoft + 1, hardBudget);
        if (activeBrainsThisTick < safeSoft) {
            return 1;
        }
        if (activeBrainsThisTick < safeHard) {
            return nearPlayer ? 1 : 2;
        }
        return nearPlayer ? 2 : 4;
    }

    public static boolean shouldAllowTick(
            @Nullable ServerLevel level, int entityId, boolean highPriority, boolean nearPlayer) {
        if (level == null || highPriority) {
            return true;
        }
        LevelState state = getOrCreateState(level);
        long gameTime = level.getGameTime();
        state.rollIfNeeded(gameTime);
        int mult = computeGovernorLodMultiplier(
                state.currentTickSteps, DEFAULT_SOFT_BUDGET, DEFAULT_HARD_BUDGET, false, nearPlayer);
        if (mult <= 1) {
            return true;
        }
        boolean allow = Math.floorMod(gameTime + Math.abs(entityId), mult) == 0L;
        if (!allow) {
            state.currentTickGovernorSkips++;
        }
        return allow;
    }

    public static void recordTick(@Nullable ServerLevel level, long durationNanos) {
        if (level == null) {
            return;
        }
        LevelState state = getOrCreateState(level);
        state.rollIfNeeded(level.getGameTime());
        state.currentTickSteps++;
        state.currentTickNanos += Math.max(0L, durationNanos);
    }

    public static int resolvePressureLevel(@Nullable ServerLevel level) {
        if (level == null) {
            return 0;
        }
        LevelState state = LEVEL_STATES.get(level);
        if (state == null) {
            return 0;
        }
        int active = state.activeSteps();
        if (active >= DEFAULT_HARD_BUDGET) {
            return 2;
        }
        return active >= DEFAULT_SOFT_BUDGET ? 1 : 0;
    }

    public static String formatTelemetry(@Nullable ServerLevel level) {
        if (level == null) {
            return "pressure=NOMINAL steps=0 skips=0 cpu=0.0us";
        }
        LevelState state = LEVEL_STATES.get(level);
        if (state == null) {
            return "pressure=NOMINAL steps=0 skips=0 cpu=0.0us";
        }
        int pressure = resolvePressureLevel(level);
        String label = switch (pressure) {
            case 2 -> "CONSTRAINED";
            case 1 -> "ELEVATED";
            default -> "NOMINAL";
        };
        return String.format(
                Locale.ROOT,
                "pressure=%s steps=%d skips=%d cpu=%.1fus",
                label,
                state.activeSteps(),
                state.lastSkips(),
                state.emaTickMicros());
    }

    public static void clearLevel(@Nullable ServerLevel level) {
        if (level != null) {
            LEVEL_STATES.remove(level);
        }
    }

    public static void clearAll() {
        LEVEL_STATES.clear();
    }

    private static LevelState getOrCreateState(ServerLevel level) {
        return LEVEL_STATES.computeIfAbsent(level, unused -> new LevelState());
    }
}
