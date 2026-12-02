package com.alex.mycelialmind.hive;

import javax.annotation.Nullable;

/**
 * Pure tactical helper governing the Synaptic Counter-Adaptation Window:
 * when a MycelialMob blocks or dampens damage via an active {@link AdaptationTrait},
 * its carapace overloads briefly, rewarding players who pivot to a different {@link StimulusType}.
 */
public final class AdaptationCounterWindow {
    public static final int EXPOSURE_WINDOW_TICKS = 60;
    public static final float COUNTER_BREAK_MULTIPLIER = 1.35F;
    public static final float COUNTER_BREAK_BOSS_MULTIPLIER = 1.20F;
    public static final int COUNTER_BREAK_DESYNC_TICKS = 40;
    public static final double COUNTER_BREAK_STIMULUS_BLEED = 2.5D;
    public static final double CAUTERIZATION_ECHO_RADIUS = 6.0D;
    public static final int CAUTERIZATION_ECHO_MAX_TARGETS = 3;
    public static final int CAUTERIZATION_ECHO_EXPOSURE_TICKS = 35;
    public static final int CAUTERIZATION_ECHO_CHUNK_COOLDOWN_TICKS = 120;
    public static final int CAUTERIZATION_ECHO_MOB_IMMUNITY_TICKS = 160;
    public static final float CAUTERIZATION_ECHO_SPORE_PURGE = 6.0F;

    private AdaptationCounterWindow() {
    }

    /**
     * Returns true when an incoming damage stimulus triggers a Counter-Adaptation Break
     * against an actively exposed carapace of a different {@link StimulusType}.
     */
    public static boolean isCounterBreak(
            @Nullable StimulusType exposedStimulus,
            int remainingTicks,
            @Nullable StimulusType incomingStimulus
    ) {
        return exposedStimulus != null
                && remainingTicks > 0
                && incomingStimulus != null
                && incomingStimulus != exposedStimulus;
    }

    /**
     * Returns the damage multiplier applied on a successful Counter-Adaptation Break.
     */
    public static float computeBreakMultiplier(boolean isBoss) {
        return isBoss ? COUNTER_BREAK_BOSS_MULTIPLIER : COUNTER_BREAK_MULTIPLIER;
    }

    /**
     * Returns true when a Counter-Adaptation Break inside a cauterized epigenetic scar can
     * trigger a non-recursive Cauterization Echo wave across up to 3 nearby non-boss hosts.
     */
    public static boolean canTriggerCauterizationEcho(
            boolean isCauterizedScar,
            boolean breakWasFromEcho,
            long nowTick,
            long lastChunkEchoTick
    ) {
        if (!isCauterizedScar || breakWasFromEcho) {
            return false;
        }
        return lastChunkEchoTick < 0L || nowTick - lastChunkEchoTick >= CAUTERIZATION_ECHO_CHUNK_COOLDOWN_TICKS;
    }
}
