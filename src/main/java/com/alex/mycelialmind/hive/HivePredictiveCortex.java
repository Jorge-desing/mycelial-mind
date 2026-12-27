package com.alex.mycelialmind.hive;

import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;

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
    public static final float ORDER2_ANTICIPATORY_RESIST_MULT = 0.80F;
    public static final float BOSS_ORDER2_ANTICIPATORY_RESIST_MULT = 0.90F;
    public static final float COGNITIVE_SHOCK_DAMAGE_MULT = 1.20F;
    public static final float BOSS_COGNITIVE_SHOCK_DAMAGE_MULT = 1.10F;
    public static final float ORDER2_COGNITIVE_SHOCK_DAMAGE_MULT = 1.28F;
    public static final float BOSS_ORDER2_COGNITIVE_SHOCK_DAMAGE_MULT = 1.14F;
    public static final long COGNITIVE_SHOCK_COOLDOWN_TICKS = 80L;
    public static final long ORDER2_SHOCK_COOLDOWN_TICKS = 100L;
    public static final long COMBO_WINDOW_TICKS = 200L;
    public static final float MIN_TRANSITION_SAMPLES = 2.0F;
    public static final float MIN_ORDER2_SAMPLES = 2.0F;
    private static final float MAX_CELL_WEIGHT = 32.0F;

    private static final String TAG_MATRIX = "Matrix";
    private static final String TAG_MATRIX2 = "Matrix2";
    private static final String TAG_LAST_STIMULUS = "LastStimulus";
    private static final String TAG_PREV_STIMULUS = "PrevStimulus";
    private static final String TAG_LAST_TICK = "LastTick";
    private static final String TAG_SHOCK_UNTIL = "ShockUntil";
    private static final String TAG_SHOCK_COUNT = "ShockCount";
    private static final String TAG_ANTICIPATION_HITS = "AnticipationHits";
    private static final String TAG_ORDER2_HITS = "Order2Hits";
    private static final String TAG_ORDER2_SHOCKS = "Order2Shocks";

    public record Prediction(
            @Nullable StimulusType predictedNext,
            float rawConfidence,
            float effectiveConfidence,
            boolean active,
            boolean poisonedByDeception,
            int order,
            String sequenceLabel) {
        public static final Prediction NONE = new Prediction(null, 0.0F, 0.0F, false, false, 0, "");

        public Prediction(
                @Nullable StimulusType predictedNext,
                float rawConfidence,
                float effectiveConfidence,
                boolean active,
                boolean poisonedByDeception) {
            this(predictedNext, rawConfidence, effectiveConfidence, active, poisonedByDeception, active ? 1 : 0, "");
        }
    }

    public record CombatEvaluation(
            float damageMultiplier,
            boolean anticipatedHit,
            boolean cognitiveShock,
            @Nullable StimulusType predictedNext,
            float confidence,
            int predictionOrder,
            boolean cascadeShock) {
        public static final CombatEvaluation NEUTRAL = new CombatEvaluation(1.0F, false, false, null, 0.0F, 0, false);

        public CombatEvaluation(
                float damageMultiplier,
                boolean anticipatedHit,
                boolean cognitiveShock,
                @Nullable StimulusType predictedNext,
                float confidence) {
            this(
                    damageMultiplier,
                    anticipatedHit,
                    cognitiveShock,
                    predictedNext,
                    confidence,
                    (anticipatedHit || cognitiveShock) ? 1 : 0,
                    false);
        }
    }

    private final float[][] transitions;
    private final float[][] transitions2;

    @Nullable
    private StimulusType prevObserved;

    @Nullable
    private StimulusType lastObserved;

    private long lastTransitionTick = -1L;
    private long cognitiveShockUntilTick = 0L;
    private long shockCount = 0L;
    private long anticipationHits = 0L;
    private long order2Hits = 0L;
    private long order2Shocks = 0L;

    public HivePredictiveCortex() {
        int n = StimulusType.VALUES.size();
        this.transitions = new float[n][n];
        this.transitions2 = new float[n * n][n];
    }

    public synchronized void observeStimulus(@Nullable StimulusType current, long gameTime) {
        if (current == null) {
            return;
        }
        int n = StimulusType.VALUES.size();
        boolean withinComboWindow =
                this.lastTransitionTick >= 0L && (gameTime - this.lastTransitionTick) <= COMBO_WINDOW_TICKS;
        if (this.lastObserved != null) {
            int row = this.lastObserved.ordinal();
            float[] weights = this.transitions[row];
            for (int c = 0; c < weights.length; c++) {
                weights[c] *= 0.96F;
            }
            int col = current.ordinal();
            weights[col] = Math.min(MAX_CELL_WEIGHT, weights[col] + 1.0F);

            if (this.prevObserved != null && withinComboWindow) {
                int row2 = this.prevObserved.ordinal() * n + row;
                float[] weights2 = this.transitions2[row2];
                for (int c = 0; c < weights2.length; c++) {
                    weights2[c] *= 0.94F;
                }
                weights2[col] = Math.min(MAX_CELL_WEIGHT, weights2[col] + 1.0F);
            }
        }
        this.prevObserved = withinComboWindow ? this.lastObserved : null;
        this.lastObserved = current;
        this.lastTransitionTick = gameTime;
    }

    public synchronized Prediction predictNext(
            float cognitiveBandwidth, @Nullable StimulusType activeFalseStimulus, long gameTime) {
        if (activeFalseStimulus != null) {
            return new Prediction(
                    activeFalseStimulus, 0.90F, 0.90F, true, true, 1, "DECOY=>" + activeFalseStimulus.id());
        }
        if (this.lastObserved == null || gameTime < this.cognitiveShockUntilTick) {
            return Prediction.NONE;
        }
        float clampedBw = Math.max(0.0F, Math.min(1.0F, cognitiveBandwidth));
        int n = StimulusType.VALUES.size();
        boolean withinComboWindow =
                this.lastTransitionTick >= 0L && (gameTime - this.lastTransitionTick) <= COMBO_WINDOW_TICKS;

        if (clampedBw >= HiveCognitiveBandwidth.PREDICTIVE_BASE_BANDWIDTH
                && this.prevObserved != null
                && withinComboWindow) {
            int row2 = this.prevObserved.ordinal() * n + this.lastObserved.ordinal();
            Prediction order2 = evaluateRow(
                    this.transitions2[row2],
                    clampedBw,
                    MIN_ORDER2_SAMPLES,
                    2,
                    this.prevObserved.id() + "->" + this.lastObserved.id() + "=>");
            if (order2.active() && order2.predictedNext() != this.prevObserved) {
                return order2;
            }
        }

        return evaluateRow(
                this.transitions[this.lastObserved.ordinal()],
                clampedBw,
                MIN_TRANSITION_SAMPLES,
                1,
                this.lastObserved.id() + "=>");
    }

    private static Prediction evaluateRow(float[] row, float clampedBw, float minSamples, int order, String prefix) {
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
        if (bestIdx < 0 || sum < minSamples) {
            return Prediction.NONE;
        }
        StimulusType predicted = StimulusType.VALUES.get(bestIdx);
        float rawConfidence = Math.max(0.0F, Math.min(1.0F, bestVal / sum));
        float effectiveConfidence = Math.max(0.0F, Math.min(1.0F, rawConfidence * clampedBw));
        boolean active = effectiveConfidence >= PREDICTION_CONFIDENCE_THRESHOLD;
        return new Prediction(
                predicted,
                rawConfidence,
                effectiveConfidence,
                active,
                false,
                active ? order : 0,
                prefix + predicted.id());
    }

    public synchronized CombatEvaluation evaluateIncomingStrike(
            @Nullable StimulusType incoming,
            boolean isBoss,
            float cognitiveBandwidth,
            @Nullable StimulusType activeFalseStimulus,
            long gameTime) {
        Prediction prediction = predictNext(cognitiveBandwidth, activeFalseStimulus, gameTime);
        if (incoming == null || !prediction.active() || prediction.predictedNext() == null) {
            return new CombatEvaluation(
                    1.0F,
                    false,
                    false,
                    prediction.predictedNext(),
                    prediction.effectiveConfidence(),
                    prediction.order(),
                    false);
        }
        boolean isOrder2 = prediction.order() >= 2 && !prediction.poisonedByDeception();
        if (incoming == prediction.predictedNext()) {
            this.anticipationHits++;
            if (isOrder2) {
                this.order2Hits++;
            }
            float mult = isOrder2
                    ? (isBoss ? BOSS_ORDER2_ANTICIPATORY_RESIST_MULT : ORDER2_ANTICIPATORY_RESIST_MULT)
                    : (isBoss ? BOSS_ANTICIPATORY_RESIST_MULT : ANTICIPATORY_RESIST_MULT);
            return new CombatEvaluation(
                    mult,
                    true,
                    false,
                    prediction.predictedNext(),
                    prediction.effectiveConfidence(),
                    prediction.order(),
                    false);
        }
        long cooldown = isOrder2 ? ORDER2_SHOCK_COOLDOWN_TICKS : COGNITIVE_SHOCK_COOLDOWN_TICKS;
        this.cognitiveShockUntilTick = Math.max(this.cognitiveShockUntilTick, gameTime + cooldown);
        int predCol = prediction.predictedNext().ordinal();
        if (this.lastObserved != null) {
            this.transitions[this.lastObserved.ordinal()][predCol] *= 0.55F;
            if (isOrder2 && this.prevObserved != null) {
                int row2 = this.prevObserved.ordinal() * StimulusType.VALUES.size() + this.lastObserved.ordinal();
                this.transitions2[row2][predCol] *= 0.45F;
            }
        }
        this.shockCount++;
        if (isOrder2) {
            this.order2Shocks++;
        }
        float shockMult = isOrder2
                ? (isBoss ? BOSS_ORDER2_COGNITIVE_SHOCK_DAMAGE_MULT : ORDER2_COGNITIVE_SHOCK_DAMAGE_MULT)
                : (isBoss ? BOSS_COGNITIVE_SHOCK_DAMAGE_MULT : COGNITIVE_SHOCK_DAMAGE_MULT);
        return new CombatEvaluation(
                shockMult,
                false,
                true,
                prediction.predictedNext(),
                prediction.effectiveConfidence(),
                prediction.order(),
                isOrder2);
    }

    public synchronized void decayAll(float factor) {
        float clamped = Math.max(0.0F, Math.min(1.0F, factor));
        for (float[] row : this.transitions) {
            for (int c = 0; c < row.length; c++) {
                row[c] = row[c] * clamped < 0.01F ? 0.0F : row[c] * clamped;
            }
        }
        for (float[] row2 : this.transitions2) {
            for (int c = 0; c < row2.length; c++) {
                row2[c] = row2[c] * clamped < 0.01F ? 0.0F : row2[c] * clamped;
            }
        }
    }

    public synchronized void reset() {
        for (float[] row : this.transitions) {
            java.util.Arrays.fill(row, 0.0F);
        }
        for (float[] row2 : this.transitions2) {
            java.util.Arrays.fill(row2, 0.0F);
        }
        this.prevObserved = null;
        this.lastObserved = null;
        this.lastTransitionTick = -1L;
        this.cognitiveShockUntilTick = 0L;
        this.shockCount = 0L;
        this.anticipationHits = 0L;
        this.order2Hits = 0L;
        this.order2Shocks = 0L;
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
        return from != null && to != null ? this.transitions[from.ordinal()][to.ordinal()] : 0.0F;
    }

    public synchronized float getOrder2TransitionWeight(StimulusType prev2, StimulusType prev1, StimulusType next) {
        if (prev2 == null || prev1 == null || next == null) {
            return 0.0F;
        }
        int row2 = prev2.ordinal() * StimulusType.VALUES.size() + prev1.ordinal();
        return this.transitions2[row2][next.ordinal()];
    }

    public synchronized long getOrder2Hits() {
        return this.order2Hits;
    }

    public synchronized long getOrder2Shocks() {
        return this.order2Shocks;
    }

    public synchronized String formatCompact(
            float cognitiveBandwidth, @Nullable StimulusType activeFalseStimulus, long gameTime) {
        Prediction p = predictNext(cognitiveBandwidth, activeFalseStimulus, gameTime);
        String nextStr = p.predictedNext() != null ? p.predictedNext().id() : "none";
        String seqStr = p.sequenceLabel() != null && !p.sequenceLabel().isEmpty() ? p.sequenceLabel() : "-";
        return String.format(
                Locale.ROOT,
                "next=%s ord=%d seq=%s conf=%.2f (raw=%.2f) active=%s%s hits=%d(o2=%d) shocks=%d(o2=%d)",
                nextStr,
                p.order(),
                seqStr,
                p.effectiveConfidence(),
                p.rawConfidence(),
                p.active(),
                p.poisonedByDeception() ? " [POISONED]" : (isInCognitiveShock(gameTime) ? " [SHOCKED]" : ""),
                this.anticipationHits,
                this.order2Hits,
                this.shockCount,
                this.order2Shocks);
    }

    public synchronized CompoundTag saveToTag() {
        CompoundTag tag = new CompoundTag();
        int n = StimulusType.VALUES.size();
        int[] packed = new int[n * n];
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                packed[r * n + c] = Float.floatToRawIntBits(this.transitions[r][c]);
            }
        }
        tag.putIntArray(TAG_MATRIX, packed);
        int[] packed2 = new int[n * n * n];
        for (int r2 = 0; r2 < n * n; r2++) {
            for (int c = 0; c < n; c++) {
                packed2[r2 * n + c] = Float.floatToRawIntBits(this.transitions2[r2][c]);
            }
        }
        tag.putIntArray(TAG_MATRIX2, packed2);
        if (this.prevObserved != null) {
            tag.putString(TAG_PREV_STIMULUS, this.prevObserved.id());
        }
        if (this.lastObserved != null) {
            tag.putString(TAG_LAST_STIMULUS, this.lastObserved.id());
        }
        tag.putLong(TAG_LAST_TICK, this.lastTransitionTick);
        tag.putLong(TAG_SHOCK_UNTIL, this.cognitiveShockUntilTick);
        tag.putLong(TAG_SHOCK_COUNT, this.shockCount);
        tag.putLong(TAG_ANTICIPATION_HITS, this.anticipationHits);
        tag.putLong(TAG_ORDER2_HITS, this.order2Hits);
        tag.putLong(TAG_ORDER2_SHOCKS, this.order2Shocks);
        return tag;
    }

    public synchronized void loadFromTag(@Nullable CompoundTag tag) {
        reset();
        if (tag == null) {
            return;
        }
        var vals = StimulusType.VALUES;
        int n = vals.size();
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
        int[] packed2 = tag.getIntArray(TAG_MATRIX2);
        if (packed2.length == n * n * n) {
            for (int r2 = 0; r2 < n * n; r2++) {
                for (int c = 0; c < n; c++) {
                    float val = Float.intBitsToFloat(packed2[r2 * n + c]);
                    if (Float.isFinite(val) && val > 0.0F) {
                        this.transitions2[r2][c] = Math.min(MAX_CELL_WEIGHT, val);
                    }
                }
            }
        }
        if (tag.contains(TAG_PREV_STIMULUS)) {
            this.prevObserved = parseStimulusById(tag.getString(TAG_PREV_STIMULUS));
        }
        if (tag.contains(TAG_LAST_STIMULUS)) {
            this.lastObserved = parseStimulusById(tag.getString(TAG_LAST_STIMULUS));
        }
        this.lastTransitionTick = tag.getLong(TAG_LAST_TICK);
        this.cognitiveShockUntilTick = Math.max(0L, tag.getLong(TAG_SHOCK_UNTIL));
        this.shockCount = Math.max(0L, tag.getLong(TAG_SHOCK_COUNT));
        this.anticipationHits = Math.max(0L, tag.getLong(TAG_ANTICIPATION_HITS));
        this.order2Hits = Math.max(0L, tag.getLong(TAG_ORDER2_HITS));
        this.order2Shocks = Math.max(0L, tag.getLong(TAG_ORDER2_SHOCKS));
    }

    @Nullable
    private static StimulusType parseStimulusById(String raw) {
        for (StimulusType st : StimulusType.VALUES) {
            if (st.id().equals(raw)) {
                return st;
            }
        }
        return null;
    }
}
