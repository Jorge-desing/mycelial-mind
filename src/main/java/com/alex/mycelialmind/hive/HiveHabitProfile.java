package com.alex.mycelialmind.hive;

import java.util.Map;
import javax.annotation.Nullable;

/**
 * Pure immutable continuous multi-habit intensity profile ({@code 0.0F..1.0F})
 * normalized from {@link PlayerHabit} scores ({@value #INTENSITY_START_SCORE}..{@value #INTENSITY_MAX_SCORE}).
 */
public final class HiveHabitProfile {
    public static final double INTENSITY_START_SCORE = 30.0D;
    public static final double INTENSITY_MAX_SCORE = 200.0D;
    public static final float ACTIVE_WEIGHT_THRESHOLD = 0.176F;

    public static final HiveHabitProfile EMPTY = new HiveHabitProfile(new float[PlayerHabit.VALUES.size()]);

    private final float[] weights;

    private HiveHabitProfile(float[] weights) {
        this.weights = weights;
    }

    public static float computeIntensity(double score) {
        if (!Double.isFinite(score) || score <= INTENSITY_START_SCORE) {
            return 0.0F;
        }
        if (score >= INTENSITY_MAX_SCORE) {
            return 1.0F;
        }
        return (float) ((score - INTENSITY_START_SCORE) / (INTENSITY_MAX_SCORE - INTENSITY_START_SCORE));
    }

    public static HiveHabitProfile fromScores(@Nullable Map<PlayerHabit, Double> scores) {
        if (scores == null || scores.isEmpty()) {
            return EMPTY;
        }
        float[] arr = new float[PlayerHabit.VALUES.size()];
        boolean anyNonZero = false;
        for (PlayerHabit habit : PlayerHabit.VALUES) {
            float w = computeIntensity(scores.getOrDefault(habit, 0.0D));
            arr[habit.ordinal()] = w;
            if (w > 0.0F) {
                anyNonZero = true;
            }
        }
        return anyNonZero ? new HiveHabitProfile(arr) : EMPTY;
    }

    public static HiveHabitProfile of(@Nullable Map<PlayerHabit, Float> normalizedWeights) {
        if (normalizedWeights == null || normalizedWeights.isEmpty()) {
            return EMPTY;
        }
        float[] arr = new float[PlayerHabit.VALUES.size()];
        boolean anyNonZero = false;
        for (PlayerHabit habit : PlayerHabit.VALUES) {
            Float raw = normalizedWeights.get(habit);
            float w = (raw != null && Float.isFinite(raw)) ? Math.max(0.0F, Math.min(1.0F, raw)) : 0.0F;
            arr[habit.ordinal()] = w;
            if (w > 0.0F) {
                anyNonZero = true;
            }
        }
        return anyNonZero ? new HiveHabitProfile(arr) : EMPTY;
    }

    public float weight(@Nullable PlayerHabit habit) {
        if (habit == null) {
            return 0.0F;
        }
        return this.weights[habit.ordinal()];
    }

    public boolean isActive(@Nullable PlayerHabit habit) {
        return weight(habit) >= ACTIVE_WEIGHT_THRESHOLD;
    }

    public int quantizeMask() {
        return (bucket(weight(PlayerHabit.SHIELD_TURTLE)))
                | (bucket(weight(PlayerHabit.AERIAL_KITER)) << 2)
                | (bucket(weight(PlayerHabit.TRAP_ENGINEER)) << 4);
    }

    @Nullable
    public PlayerHabit dominantActiveHabit() {
        return secondaryActiveHabit(null);
    }

    @Nullable
    public PlayerHabit secondaryActiveHabit(@Nullable PlayerHabit exclude) {
        PlayerHabit best = null;
        float bestW = 0.0F;
        for (PlayerHabit habit : PlayerHabit.VALUES) {
            if (habit == exclude) {
                continue;
            }
            float w = this.weights[habit.ordinal()];
            if (w >= ACTIVE_WEIGHT_THRESHOLD && w > bestW) {
                bestW = w;
                best = habit;
            }
        }
        return best;
    }

    private static int bucket(float weight) {
        if (weight <= 0.0F) {
            return 0;
        }
        if (weight < 0.35F) {
            return 1;
        }
        if (weight < 0.70F) {
            return 2;
        }
        return 3;
    }
}
