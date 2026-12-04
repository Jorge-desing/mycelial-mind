package com.alex.mycelialmind.entity.ai.brain.core;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * Pure per-entity Hebbian synaptic weights across five tactical axes, persisted inside
 * HiveBrainState NBT and horizontally inherited across nearby allies on death with
 * diegetic corruption support from false-engram deception or purification pylons.
 */
public final class HiveSynapticWeights {
    public static final float NEUTRAL_WEIGHT = 1.0F;
    public static final float MIN_WEIGHT = 0.25F;
    public static final float MAX_WEIGHT = 2.50F;
    public static final int MAX_GENERATION = 12;
    public static final float LEARNING_RATE = 0.18F;
    public static final String NBT_TAG = "SynapticWeights";
    private static final String TAG_GEN = "Gen";

    public enum TacticalAxis {
        FLANK("flk"),
        PRESSURE("prs"),
        KITING("kit"),
        SHELTER("shl"),
        SIEGE("sge");

        private final String shortCode;

        TacticalAxis(String shortCode) {
            this.shortCode = shortCode;
        }

        public String shortCode() {
            return this.shortCode;
        }
    }

    private final float[] weights = new float[TacticalAxis.values().length];
    private int generation = 0;

    public HiveSynapticWeights() {
        reset();
    }

    public void reset() {
        for (int i = 0; i < this.weights.length; i++) {
            this.weights[i] = NEUTRAL_WEIGHT;
        }
        this.generation = 0;
    }

    public float getWeight(@Nullable TacticalAxis axis) {
        if (axis == null) {
            return NEUTRAL_WEIGHT;
        }
        return this.weights[axis.ordinal()];
    }

    public void setWeight(TacticalAxis axis, float value) {
        if (axis != null) {
            this.weights[axis.ordinal()] = clampWeight(value);
        }
    }

    public void reinforce(@Nullable TacticalAxis axis, float rewardDelta) {
        if (axis == null || !Float.isFinite(rewardDelta) || rewardDelta <= 0.0F) {
            return;
        }
        int idx = axis.ordinal();
        this.weights[idx] = clampWeight(this.weights[idx] + rewardDelta * LEARNING_RATE);
    }

    public void penalize(@Nullable TacticalAxis axis, float penaltyDelta) {
        if (axis == null || !Float.isFinite(penaltyDelta) || penaltyDelta <= 0.0F) {
            return;
        }
        int idx = axis.ordinal();
        this.weights[idx] = clampWeight(this.weights[idx] - penaltyDelta * LEARNING_RATE);
    }

    public void applyHomeostaticDecay(float rate) {
        if (!Float.isFinite(rate) || rate <= 0.0F) {
            return;
        }
        float alpha = Math.min(1.0F, rate);
        for (int i = 0; i < this.weights.length; i++) {
            this.weights[i] = clampWeight(this.weights[i] + (NEUTRAL_WEIGHT - this.weights[i]) * alpha);
        }
    }

    /**
     * Blends tactical weights inherited from a dying/regrouping donor. When {@code corrupted}
     * is true (e.g., active FalseEngram deception), high donor weights are inverted below
     * neutral to exploit over-specialization diegetically.
     */
    public boolean absorbInheritance(
            @Nullable HiveSynapticWeights donor, float transferFactor, boolean corrupted) {
        if (donor == null || !Float.isFinite(transferFactor) || transferFactor <= 0.0F) {
            return false;
        }
        float factor = Math.max(0.05F, Math.min(0.75F, transferFactor));
        for (int i = 0; i < this.weights.length; i++) {
            float donorWeight = donor.weights[i];
            float target = corrupted
                    ? clampWeight((2.0F * NEUTRAL_WEIGHT) - donorWeight)
                    : donorWeight;
            this.weights[i] = clampWeight(this.weights[i] + (target - this.weights[i]) * factor);
        }
        if (!corrupted) {
            this.generation = Math.min(MAX_GENERATION, Math.max(this.generation, donor.generation) + 1);
        }
        return true;
    }

    public TacticalAxis dominantAxis() {
        TacticalAxis[] values = TacticalAxis.values();
        int bestIdx = 0;
        float bestWeight = this.weights[0];
        for (int i = 1; i < values.length; i++) {
            if (this.weights[i] > bestWeight) {
                bestWeight = this.weights[i];
                bestIdx = i;
            }
        }
        return values[bestIdx];
    }

    public int generation() {
        return this.generation;
    }

    public boolean isNonDefault() {
        if (this.generation > 0) {
            return true;
        }
        for (float w : this.weights) {
            if (Math.abs(w - NEUTRAL_WEIGHT) > 0.005F) {
                return true;
            }
        }
        return false;
    }

    public void saveToNbt(@Nullable CompoundTag stateTag) {
        if (stateTag == null || !isNonDefault()) {
            return;
        }
        CompoundTag weightsTag = new CompoundTag();
        weightsTag.putInt(TAG_GEN, this.generation);
        TacticalAxis[] values = TacticalAxis.values();
        for (int i = 0; i < values.length; i++) {
            if (Math.abs(this.weights[i] - NEUTRAL_WEIGHT) > 0.005F) {
                weightsTag.putFloat(values[i].name(), this.weights[i]);
            }
        }
        stateTag.put(NBT_TAG, weightsTag);
    }

    public void loadFromNbt(@Nullable CompoundTag stateTag) {
        reset();
        if (stateTag == null || !stateTag.contains(NBT_TAG, Tag.TAG_COMPOUND)) {
            return;
        }
        CompoundTag weightsTag = stateTag.getCompound(NBT_TAG);
        this.generation = Math.max(0, Math.min(MAX_GENERATION, weightsTag.getInt(TAG_GEN)));
        TacticalAxis[] values = TacticalAxis.values();
        for (int i = 0; i < values.length; i++) {
            if (weightsTag.contains(values[i].name(), Tag.TAG_ANY_NUMERIC)) {
                this.weights[i] = clampWeight(weightsTag.getFloat(values[i].name()));
            }
        }
    }

    public String formatCompact() {
        TacticalAxis dom = dominantAxis();
        return dom.shortCode() + "x" + String.format(Locale.ROOT, "%.2f", getWeight(dom))
                + (this.generation > 0 ? " g" + this.generation : "");
    }

    public String formatAll() {
        StringBuilder sb = new StringBuilder();
        TacticalAxis[] values = TacticalAxis.values();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                sb.append(' ');
            }
            sb.append(values[i].shortCode()).append('=')
                    .append(String.format(Locale.ROOT, "%.2f", this.weights[i]));
        }
        sb.append(" gen=").append(this.generation);
        return sb.toString();
    }

    private static float clampWeight(float value) {
        if (!Float.isFinite(value)) {
            return NEUTRAL_WEIGHT;
        }
        return Math.max(MIN_WEIGHT, Math.min(MAX_WEIGHT, value));
    }
}
