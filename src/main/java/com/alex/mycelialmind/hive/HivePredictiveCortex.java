package com.alex.mycelialmind.hive;

import net.minecraft.nbt.CompoundTag;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * Markovian stimulus transition cortex that learns the player's tactical rhythm
 * ({@code prev -> next} over {@link StimulusType}) scaled by physical cognitive bandwidth.
 *
 * <p>When confidence meets {@link #PREDICTION_CONFIDENCE_THRESHOLD}, hits matching the
 * prediction suffer bounded anticipatory resistance ({@link #ANTICIPATORY_RESIST_MULT}),
 * whereas breaking the pattern triggers diegetic <b>Cognitive Shock</b>
 * ({@link #COGNITIVE_SHOCK_DAMAGE_MULT}) and temporarily destabilizes confidence.
 * Active {@code FalseEngram} deception poisons the hypothesis toward the decoy stimulus.</p>
 */
public final class HivePredictiveCortex {
    public static final float PREDICTION_CONFIDENCE_THRESHOLD = 0.52F;
    public static final float ANTICIPATORY_RESIST_MULT = 0.85F;
    public static final float BOSS_ANTICIPATORY_RESIST_MULT = 0.92F;
    public static final float COGNITIVE_SHOCK_DAMAGE_MULT = 1.20F;
    public static final float BOSS_COGNITIVE_SHOCK_DAMAGE_MULT = 1.10F;
    public static final long COGNITIVE_SHOCK_COOLDOWN_TICKS = 80L;
    public static final float MIN_TRANSITION_SAMPLES = 2.0F;
    private static final float MAX_CELL_WEIGHT = 32.0F;

    private static final String TAG_MATRIX = "Matrix";
    private static final String TAG_LAST_STIMULUS = "LastStimulus";
    private static final String TAG_LAST_TICK = "LastTick";
    private static final String TAG_SHOCK_UNTIL = "ShockUntil";
    private static final String TAG_SHOCK_COUNT = "ShockCount";
    private static final String TAG_ANTICIPATION_HITS = "AnticipationHits";

    public record Prediction(
            @Nullable StimulusType predictedNext,
            float rawConfidence,
            float effectiveConfidence,
            boolean active,
            boolean poisonedByDeception
    ) {
        public static final Prediction NONE = new Prediction(null, 0.0F, 0.0F, false, false);
    }

    public record CombatEvaluation(
            float damageMultiplier,
            boolean anticipatedHit,
            boolean cognitiveShock,
            @Nullable StimulusType predictedNext,
            float confidence
    ) {
        public static final CombatEvaluation NEUTRAL = new CombatEvaluation(1.0F, false, false, null, 0.0F);
    }

    private final float[][] transitions;
    @Nullable
    private StimulusType lastObserved;
    private long lastTransitionTick = -1L;
    private long cognitiveShockUntilTick = 0L;
    private long shockCount = 0L;
    private long anticipationHits = 0L;

    public HivePredictiveCortex() {
        int n = StimulusType.values().length;
        this.transitions = new float[n][n];
    }

    public synchronized void observeStimulus(@Nullable StimulusType current, long gameTime) {
        if (current == null) {
            return;
        }
        if (this.lastObserved != null) {
            int row = this.lastObserved.ordinal();
            float[] weights = this.transitions[row];
            for (int c = 0; c < weights.length; c++) {
                weights[c] *= 0.96F;
            }
            int col = current.ordinal();
            weights[col] = Math.min(MAX_CELL_WEIGHT, weights[col] + 1.0F);
        }
        this.lastObserved = current;
        this.lastTransitionTick = gameTime;
    }

    public synchronized Prediction predictNext(
            float cognitiveBandwidth,
            @Nullable StimulusType activeFalseStimulus,
            long gameTime
    ) {
        if (activeFalseStimulus != null) {
            return new Prediction(activeFalseStimulus, 0.90F, 0.90F, true, true);
        }
        if (this.lastObserved == null || gameTime < this.cognitiveShockUntilTick) {
            return Prediction.NONE;
        }
        float[] row = this.transitions[this.lastObserved.ordinal()];
        float sum = 0.0F;
        float bestVal = 0.0F;
        int bestIdx = -1;
        for (int c = 0; c < row.length; c++) {
            float v = row[c];
            sum += v;
            if (v > bestVal) {
                bestVal = v;
                bestIdx = c;
            }
        }
        if (bestIdx < 0 || sum < MIN_TRANSITION_SAMPLES) {
            return Prediction.NONE;
        }
        float rawConfidence = Math.max(0.0F, Math.min(1.0F, bestVal / sum));
        float clampedBw = Math.max(0.0F, Math.min(1.0F, cognitiveBandwidth));
        float effectiveConfidence = Math.max(0.0F, Math.min(1.0F, rawConfidence * clampedBw));
        boolean active = effectiveConfidence >= PREDICTION_CONFIDENCE_THRESHOLD;
        return new Prediction(
                StimulusType.values()[bestIdx],
                rawConfidence,
                effectiveConfidence,
                active,
                false);
    }

    public synchronized CombatEvaluation evaluateIncomingStrike(
            @Nullable StimulusType incoming,
            boolean isBoss,
            float cognitiveBandwidth,
            @Nullable StimulusType activeFalseStimulus,
            long gameTime
    ) {
        Prediction prediction = predictNext(cognitiveBandwidth, activeFalseStimulus, gameTime);
        if (incoming == null || !prediction.active() || prediction.predictedNext() == null) {
            return new CombatEvaluation(
                    1.0F,
                    false,
                    false,
                    prediction.predictedNext(),
                    prediction.effectiveConfidence());
        }
        if (incoming == prediction.predictedNext()) {
            this.anticipationHits++;
            return new CombatEvaluation(
                    isBoss ? BOSS_ANTICIPATORY_RESIST_MULT : ANTICIPATORY_RESIST_MULT,
                    true,
                    false,
                    prediction.predictedNext(),
                    prediction.effectiveConfidence());
        }
        // Diegetic Counterplay: breaking the predicted attack sequence triggers Cognitive Shock
        this.cognitiveShockUntilTick = Math.max(this.cognitiveShockUntilTick, gameTime + COGNITIVE_SHOCK_COOLDOWN_TICKS);
        if (this.lastObserved != null) {
            this.transitions[this.lastObserved.ordinal()][prediction.predictedNext().ordinal()] *= 0.55F;
        }
        this.shockCount++;
        return new CombatEvaluation(
                isBoss ? BOSS_COGNITIVE_SHOCK_DAMAGE_MULT : COGNITIVE_SHOCK_DAMAGE_MULT,
                false,
                true,
                prediction.predictedNext(),
                prediction.effectiveConfidence());
    }

    public synchronized void decayAll(float factor) {
        float clamped = Math.max(0.0F, Math.min(1.0F, factor));
        for (float[] row : this.transitions) {
            for (int c = 0; c < row.length; c++) {
                row[c] = row[c] * clamped < 0.01F ? 0.0F : row[c] * clamped;
            }
        }
    }

    public synchronized void reset() {
        for (float[] row : this.transitions) {
            java.util.Arrays.fill(row, 0.0F);
        }
        this.lastObserved = null;
        this.lastTransitionTick = -1L;
        this.cognitiveShockUntilTick = 0L;
        this.shockCount = 0L;
        this.anticipationHits = 0L;
    }

    @Nullable
    public synchronized StimulusType getLastObserved() {
        return this.lastObserved;
    }

    public synchronized long getShockCount() {
        return this.shockCount;
    }

    public synchronized long getAnticipationHits() {
        return this.anticipationHits;
    }

    public synchronized boolean isInCognitiveShock(long gameTime) {
        return gameTime < this.cognitiveShockUntilTick;
    }

    public synchronized float getTransitionWeight(StimulusType from, StimulusType to) {
        return (from != null && to != null) ? this.transitions[from.ordinal()][to.ordinal()] : 0.0F;
    }

    public synchronized String formatCompact(
            float cognitiveBandwidth,
            @Nullable StimulusType activeFalseStimulus,
            long gameTime
    ) {
        Prediction p = predictNext(cognitiveBandwidth, activeFalseStimulus, gameTime);
        String nextStr = p.predictedNext() != null ? p.predictedNext().id() : "none";
        return String.format(
                Locale.ROOT,
                "next=%s conf=%.2f (raw=%.2f) active=%s%s hits=%d shocks=%d",
                nextStr,
                p.effectiveConfidence(),
                p.rawConfidence(),
                p.active(),
                p.poisonedByDeception() ? " [POISONED]" : (isInCognitiveShock(gameTime) ? " [SHOCKED]" : ""),
                this.anticipationHits,
                this.shockCount);
    }

    public synchronized CompoundTag saveToTag() {
        CompoundTag tag = new CompoundTag();
        StimulusType[] vals = StimulusType.values();
        int n = vals.length;
        int[] packed = new int[n * n];
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                packed[r * n + c] = Float.floatToRawIntBits(this.transitions[r][c]);
            }
        }
        tag.putIntArray(TAG_MATRIX, packed);
        if (this.lastObserved != null) {
            tag.putString(TAG_LAST_STIMULUS, this.lastObserved.id());
        }
        tag.putLong(TAG_LAST_TICK, this.lastTransitionTick);
        tag.putLong(TAG_SHOCK_UNTIL, this.cognitiveShockUntilTick);
        tag.putLong(TAG_SHOCK_COUNT, this.shockCount);
        tag.putLong(TAG_ANTICIPATION_HITS, this.anticipationHits);
        return tag;
    }

    public synchronized void loadFromTag(@Nullable CompoundTag tag) {
        reset();
        if (tag == null) {
            return;
        }
        StimulusType[] vals = StimulusType.values();
        int n = vals.length;
        int[] packed = tag.getIntArray(TAG_MATRIX);
        if (packed.length == n * n) {
            for (int r = 0; r < n; r++) {
                for (int c = 0; c < n; c++) {
                    float val = Float.intBitsToFloat(packed[r * n + c]);
                    if (Float.isFinite(val) && val > 0.0F) {
                        this.transitions[r][c] = Math.min(MAX_CELL_WEIGHT, val);
                    }
                }
            }
        }
        if (tag.contains(TAG_LAST_STIMULUS)) {
            String raw = tag.getString(TAG_LAST_STIMULUS);
            for (StimulusType st : vals) {
                if (st.id().equals(raw)) {
                    this.lastObserved = st;
                    break;
                }
            }
        }
        this.lastTransitionTick = tag.getLong(TAG_LAST_TICK);
        this.cognitiveShockUntilTick = Math.max(0L, tag.getLong(TAG_SHOCK_UNTIL));
        this.shockCount = Math.max(0L, tag.getLong(TAG_SHOCK_COUNT));
        this.anticipationHits = Math.max(0L, tag.getLong(TAG_ANTICIPATION_HITS));
    }
}
