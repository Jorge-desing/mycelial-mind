package com.alex.mycelialmind.hive;

/**
 * Pure, deterministic scaling and scoring engine for Post-Matriarch Hive Cycles.
 */
public final class HiveCycleEngine {
    public static final int BASE_CYCLE_SCORE = 1000;
    public static final int MAX_SPEED_BONUS = 500;
    public static final long SPEED_BONUS_WINDOW_TICKS = 24_000L;
    public static final int DEATH_PENALTY = 120;
    public static final int MIN_CYCLE_SCORE = 250;
    public static final int MAX_SYNTHESIS_SCORE_BONUS = 200;
    public static final long MIN_SYNTHESIS_ELAPSED_TICKS = 200L;

    private HiveCycleEngine() {}

    public static boolean isValidMutatorSelection(int mask) {
        if ((mask & ~HiveCycleMutator.ALL_MASK) != 0) {
            return false;
        }
        int count = HiveCycleMutator.countActive(mask);
        return count >= 1 && count <= HiveCycleMutator.MAX_ACTIVE_MUTATORS;
    }

    public static double computeBossHealthMultiplier(boolean active, int cycleNumber, int mutatorMask) {
        if (!active) {
            return 1.0D;
        }
        int extraCycles = Math.max(0, cycleNumber - 1);
        double cycleBonus = Math.min(1.50D, extraCycles * 0.12D);
        double apexBonus = HiveCycleMutator.PRIMORDIAL_APEX.isActiveIn(mutatorMask) ? 0.25D : 0.0D;
        return 1.0D + cycleBonus + apexBonus;
    }

    public static double computeBossDamageMultiplier(boolean active, int cycleNumber, int mutatorMask) {
        if (!active) {
            return 1.0D;
        }
        int extraCycles = Math.max(0, cycleNumber - 1);
        double cycleBonus = Math.min(0.80D, extraCycles * 0.08D);
        double apexBonus = HiveCycleMutator.PRIMORDIAL_APEX.isActiveIn(mutatorMask) ? 0.15D : 0.0D;
        return 1.0D + cycleBonus + apexBonus;
    }

    public static double computeBossCooldownScale(boolean active, int cycleNumber, int mutatorMask) {
        if (!active) {
            return 1.0D;
        }
        int extraCycles = Math.max(0, cycleNumber - 1);
        double base = HiveCycleMutator.PRIMORDIAL_APEX.isActiveIn(mutatorMask) ? 0.85D : 1.0D;
        double floor = HiveCycleMutator.PRIMORDIAL_APEX.isActiveIn(mutatorMask) ? 0.70D : 0.80D;
        return Math.max(floor, base - extraCycles * 0.02D);
    }

    public static int computeExpeditionExtraAttackers(boolean active, int cycleNumber, int mutatorMask) {
        if (!active) {
            return 0;
        }
        int extra = (HiveCycleMutator.SYNAPTIC_SWARM.isActiveIn(mutatorMask) ? 1 : 0) + (cycleNumber >= 3 ? 1 : 0);
        return Math.min(2, extra);
    }

    public static double computeExpeditionEliteBonus(boolean active, int cycleNumber, int mutatorMask) {
        if (!active) {
            return 0.0D;
        }
        int extraCycles = Math.max(0, cycleNumber - 1);
        double raw = (HiveCycleMutator.SYNAPTIC_SWARM.isActiveIn(mutatorMask) ? 0.20D : 0.0D) + extraCycles * 0.05D;
        return Math.min(0.45D, raw);
    }

    public static double computeLearningMultiplier(boolean active, int cycleNumber, int mutatorMask) {
        if (!active) {
            return 1.0D;
        }
        int extraCycles = Math.max(0, cycleNumber - 1);
        double mutMult = HiveCycleMutator.HYPER_ADAPTATION.isActiveIn(mutatorMask) ? 1.45D : 1.0D;
        return mutMult * (1.0D + Math.min(0.30D, extraCycles * 0.05D));
    }

    public static double computeThresholdScale(boolean active, int mutatorMask) {
        return (active && HiveCycleMutator.HYPER_ADAPTATION.isActiveIn(mutatorMask)) ? 0.85D : 1.0D;
    }

    public static double computeHomeostasisStressMultiplier(boolean active, int cycleNumber, int mutatorMask) {
        if (!active) {
            return 1.0D;
        }
        int extraCycles = Math.max(0, cycleNumber - 1);
        double base = HiveCycleMutator.ACUTE_HOMEOSTASIS.isActiveIn(mutatorMask) ? 1.40D : 1.0D;
        return base + Math.min(0.30D, extraCycles * 0.05D);
    }

    public static double computeHyphalPressureMultiplier(boolean active, int cycleNumber, int mutatorMask) {
        if (!active) {
            return 1.0D;
        }
        int extraCycles = Math.max(0, cycleNumber - 1);
        double base = HiveCycleMutator.HYPHAL_OVERLOAD.isActiveIn(mutatorMask) ? 1.35D : 1.0D;
        return base + Math.min(0.25D, extraCycles * 0.04D);
    }

    public static double computeTideDurationMultiplier(boolean active, int mutatorMask) {
        return (active && HiveCycleMutator.PERPETUAL_TIDE.isActiveIn(mutatorMask)) ? 1.50D : 1.0D;
    }

    /**
     * Scales epigenetic spore pressure across HYPHAL_OVERLOAD and ACUTE_HOMEOSTASIS cycles, capped at 1.50x.
     */
    public static double computeEpigeneticSporePressureMultiplier(boolean active, int cycleNumber, int mutatorMask) {
        if (!active) {
            return 1.0D;
        }
        int extraCycles = Math.max(0, cycleNumber - 1);
        double overload = HiveCycleMutator.HYPHAL_OVERLOAD.isActiveIn(mutatorMask) ? 0.25D : 0.0D;
        double homeostasis = HiveCycleMutator.ACUTE_HOMEOSTASIS.isActiveIn(mutatorMask) ? 0.15D : 0.0D;
        double cycleScale = Math.min(0.15D, extraCycles * 0.03D);
        return Math.min(1.50D, 1.0D + overload + homeostasis + cycleScale);
    }

    /**
     * Computes the bounded Endgame Synthesis bonus at Cycle completion, requiring real elapsed duration
     * ({@link #MIN_SYNTHESIS_ELAPSED_TICKS}) to block instant kill-cheese farming.
     */
    public static int computeEndgameSynthesisBonus(
            boolean cycleActive,
            long elapsedTicks,
            boolean cauterizedScar,
            boolean tacticalEchoActive,
            int completedEnclaves) {
        return computeEndgameSynthesisBonus(
                cycleActive, elapsedTicks, cauterizedScar, tacticalEchoActive, completedEnclaves, false, 0);
    }

    public static int computeEndgameSynthesisBonus(
            boolean cycleActive,
            long elapsedTicks,
            boolean cauterizedScar,
            boolean tacticalEchoActive,
            int completedEnclaves,
            boolean resonantTriadActive,
            int counterMeasuresResolved) {
        return computeEndgameSynthesisBonus(
                cycleActive,
                elapsedTicks,
                cauterizedScar,
                tacticalEchoActive,
                completedEnclaves,
                resonantTriadActive,
                counterMeasuresResolved,
                0,
                0,
                0);
    }

    public static int computeEndgameSynthesisBonus(
            boolean cycleActive,
            long elapsedTicks,
            boolean cauterizedScar,
            boolean tacticalEchoActive,
            int completedEnclaves,
            boolean resonantTriadActive,
            int counterMeasuresResolved,
            int activeCorridors,
            int siegesRepelled,
            int directivesCompleted) {
        return computeEndgameSynthesisBonus(
                cycleActive,
                elapsedTicks,
                cauterizedScar,
                tacticalEchoActive,
                completedEnclaves,
                resonantTriadActive,
                counterMeasuresResolved,
                activeCorridors,
                siegesRepelled,
                directivesCompleted,
                0);
    }

    public static int computeEndgameSynthesisBonus(
            boolean cycleActive,
            long elapsedTicks,
            boolean cauterizedScar,
            boolean tacticalEchoActive,
            int completedEnclaves,
            boolean resonantTriadActive,
            int counterMeasuresResolved,
            int activeCorridors,
            int siegesRepelled,
            int directivesCompleted,
            int anchoredDimensionMask) {
        if (!cycleActive || elapsedTicks < MIN_SYNTHESIS_ELAPSED_TICKS) {
            return 0;
        }
        int enclavePts = Math.min(3, Math.max(0, completedEnclaves)) * 40;
        int scarPts = cauterizedScar ? 40 : 0;
        int echoPts = tacticalEchoActive ? 40 : 0;
        int triadPts = resonantTriadActive ? PostMatriarchExpeditionRules.TRIAD_CYCLE_SYNTHESIS_BONUS : 0;
        int counterPts = Math.min(3, Math.max(0, counterMeasuresResolved))
                * PostMatriarchExpeditionRules.COUNTER_MEASURE_SYNTHESIS_BONUS;
        int corridorPts =
                Math.min(3, Math.max(0, activeCorridors)) * PostMatriarchExpeditionRules.CORRIDOR_CYCLE_SYNTHESIS_BONUS;
        int siegePts = Math.min(2, Math.max(0, siegesRepelled)) * PostMatriarchExpeditionRules.SIEGE_SYNTHESIS_BONUS;
        int directivePts = Math.min(2, Math.max(0, directivesCompleted))
                * PostMatriarchExpeditionRules.DIRECTIVE_CYCLE_SYNTHESIS_BONUS;
        int anchorPts = PostMatriarchExpeditionRules.computeInterdimensionalAnchorSynthesisBonus(anchoredDimensionMask);
        return Math.min(
                MAX_SYNTHESIS_SCORE_BONUS,
                enclavePts
                        + scarPts
                        + echoPts
                        + triadPts
                        + counterPts
                        + corridorPts
                        + siegePts
                        + directivePts
                        + anchorPts);
    }

    public static double computeScoreMultiplier(int cycleNumber, int mutatorMask) {
        int extraCycles = Math.max(0, cycleNumber - 1);
        double mult = 1.0D + extraCycles * 0.25D;
        for (HiveCycleMutator mutator : HiveCycleMutator.values()) {
            if (mutator.isActiveIn(mutatorMask)) {
                mult += mutator.scoreBonusPct() / 100.0D;
            }
        }
        return mult;
    }

    public static int computeCycleScore(int cycleNumber, int mutatorMask, long elapsedTicks, int deathsDuringCycle) {
        return computeCycleScore(cycleNumber, mutatorMask, elapsedTicks, deathsDuringCycle, 0);
    }

    public static int computeCycleScore(
            int cycleNumber, int mutatorMask, long elapsedTicks, int deathsDuringCycle, int synthesisBonus) {
        double mult = computeScoreMultiplier(cycleNumber, mutatorMask);
        int base = (int) Math.round(BASE_CYCLE_SCORE * mult);
        long safeElapsed = Math.max(0L, elapsedTicks);
        int speedBonus = safeElapsed < SPEED_BONUS_WINDOW_TICKS
                ? (int) Math.round(MAX_SPEED_BONUS * (1.0D - (double) safeElapsed / (double) SPEED_BONUS_WINDOW_TICKS))
                : 0;
        int clampedSynthesis = Math.max(0, Math.min(MAX_SYNTHESIS_SCORE_BONUS, synthesisBonus));
        int penalty = Math.max(0, deathsDuringCycle) * DEATH_PENALTY;
        return Math.max(MIN_CYCLE_SCORE, base + speedBonus + clampedSynthesis - penalty);
    }

    public static String resolveRankGrade(int score) {
        if (score >= 2600) {
            return "S+";
        }
        if (score >= 2000) {
            return "S";
        }
        if (score >= 1500) {
            return "A";
        }
        if (score >= 1000) {
            return "B";
        }
        return "C";
    }
}
