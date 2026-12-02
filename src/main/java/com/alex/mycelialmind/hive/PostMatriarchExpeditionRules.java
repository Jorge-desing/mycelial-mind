package com.alex.mycelialmind.hive;

import java.util.Map;

/** Pure rules used by post-Matriarch expeditions. */
public final class PostMatriarchExpeditionRules {
    public static final int BASE_PALETTE = 0;
    public static final int MELEE_PALETTE = 1;
    public static final int PROJECTILE_PALETTE = 2;
    public static final int FIRE_PALETTE = 3;
    public static final int EXPLOSION_PALETTE = 4;
    public static final int MAGIC_PALETTE = 5;
    public static final int REQUIRED_ROUTE_PULSES = 3;
    public static final int REQUIRED_GARDEN_FOCI = 3;
    public static final long ROUTE_PULSE_COOLDOWN_TICKS = 100L;
    public static final double EPIGENETIC_COUNTER_PROMOTION_REDUCTION = 0.12D;
    public static final double EPIGENETIC_OVERPRESSURE_PROMOTION_BONUS = 0.10D;
    public static final int MAX_EPIGENETIC_COUNTER_TARGETS = 2;
    public static final int MAX_TOTAL_EXTRA_ATTACKERS = 3;
    public static final float EPIGENETIC_PULSE_TRAUMA_COST = 6.0F;
    public static final float GARDEN_FOCUS_SPORE_DRAIN = 8.0F;
    public static final float GARDEN_FOCUS_MIN_REAL_DRAIN = 1.0F;
    public static final double GARDEN_FOCUS_HOMEOSTASIS_CALM = 4.0D;
    public static final float EPIGENETIC_ROUTE_COMPLETE_TRAUMA = 18.0F;
    public static final float EPIGENETIC_GARDEN_COMPLETE_SPORE_DRAIN = 15.0F;
    public static final double EPIGENETIC_GARDEN_COMPLETE_HOMEOSTASIS_CALM = 6.0D;

    private PostMatriarchExpeditionRules() {
    }

    /** The original Matriarch flag is the migration path for worlds created before expeditions existed. */
    public static boolean isUnlocked(HiveMindSavedData hive) {
        return hive != null && hive.isMatriarchDefeated();
    }

    public static int paletteForStimuli(Map<StimulusType, Double> scores) {
        StimulusType dominant = dominantStimulus(scores);
        if (dominant == null) {
            return BASE_PALETTE;
        }
        return switch (dominant) {
            case MELEE -> MELEE_PALETTE;
            case PROJECTILE -> PROJECTILE_PALETTE;
            case FIRE -> FIRE_PALETTE;
            case EXPLOSION -> EXPLOSION_PALETTE;
            case MAGIC -> MAGIC_PALETTE;
        };
    }

    public static StimulusType dominantStimulus(Map<StimulusType, Double> scores) {
        StimulusType dominant = null;
        double highestScore = 0.0;
        for (StimulusType type : StimulusType.values()) {
            double score = scores.getOrDefault(type, 0.0);
            if (Double.isFinite(score) && score > highestScore) {
                dominant = type;
                highestScore = score;
            }
        }
        return dominant;
    }

    public static boolean canStartNextRoutePulse(
            boolean hasActivePylon,
            int nearbyHostiles,
            int pulsesCompleted,
            long gameTime,
            long lastPulseGameTime
    ) {
        return hasActivePylon
                && Math.max(0, nearbyHostiles) == 0
                && pulsesCompleted < REQUIRED_ROUTE_PULSES
                && (pulsesCompleted == 0 || gameTime - lastPulseGameTime >= ROUTE_PULSE_COOLDOWN_TICKS);
    }

    public static boolean routeIsComplete(int pulsesCompleted, int nearbyHostiles) {
        return pulsesCompleted >= REQUIRED_ROUTE_PULSES && Math.max(0, nearbyHostiles) == 0;
    }

    public static boolean gardenIsComplete(int linkedFocusCount) {
        return linkedFocusCount >= REQUIRED_GARDEN_FOCI;
    }

    /**
     * Bounds extra pulse attackers when Cycle pressure coincides with hyper-saturated soil under HYPHAL_OVERLOAD.
     */
    public static int computePulseExtraAttackers(
            int cycleExtraAttackers,
            boolean hyperSaturated,
            boolean hyphalOverloadActive
    ) {
        int base = Math.max(0, cycleExtraAttackers);
        int epigeneticBonus = (hyperSaturated && hyphalOverloadActive) ? 1 : 0;
        return Math.min(MAX_TOTAL_EXTRA_ATTACKERS, base + epigeneticBonus);
    }

    /**
     * Adjusts pulse wave elite promotion chance from local chunk epigenetics, clamped strictly inside [0.0, 0.95].
     */
    public static double computePulsePromotionChance(
            double baseChance,
            boolean cauterizedScar,
            boolean hyperSaturated
    ) {
        double raw = Double.isFinite(baseChance) ? baseChance : 0.0D;
        if (cauterizedScar && !hyperSaturated) {
            raw -= EPIGENETIC_COUNTER_PROMOTION_REDUCTION;
        } else if (hyperSaturated && !cauterizedScar) {
            raw += EPIGENETIC_OVERPRESSURE_PROMOTION_BONUS;
        }
        return Math.max(0.0D, Math.min(0.95D, raw));
    }

    /**
     * Maximum number of newly spawned pulse attackers exposed by a cauterized epigenetic scar.
     */
    public static int computeEpigeneticCounterTargetCap(boolean cauterizedScar) {
        return cauterizedScar ? MAX_EPIGENETIC_COUNTER_TARGETS : 0;
    }

    /**
     * Grants homeostasis stress relief only when a Garden focus actually metabolizes real chunk spore saturation.
     */
    public static double computeGardenHomeostasisRelief(float actualSporeDrained) {
        return (Float.isFinite(actualSporeDrained) && actualSporeDrained >= GARDEN_FOCUS_MIN_REAL_DRAIN)
                ? GARDEN_FOCUS_HOMEOSTASIS_CALM
                : 0.0D;
    }
}
