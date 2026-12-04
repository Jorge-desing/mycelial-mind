package com.alex.mycelialmind.entity.ai.brain.core;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Per-entity learned weights for HTN {@code (rootId:methodName)} decompositions,
 * persisted inside {@code HiveBrainState} under {@code HtnMethodWeights} and transferable
 * through {@code SYNAPTIC_INHERITANCE}.
 */
public final class HiveHtnMethodWeights {
    public static final float DEFAULT_WEIGHT = 1.00F;
    public static final float MIN_WEIGHT = 0.35F;
    public static final float MAX_WEIGHT = 2.00F;
    private static final int MAX_ENTRIES = 32;
    private static final String NBT_TAG = "HtnMethodWeights";
    private static final String TAG_WEIGHTS = "w";

    private final Map<String, Float> weights = new LinkedHashMap<>();

    public static String key(String rootId, String methodName) {
        return (rootId != null ? rootId : "*") + ":" + (methodName != null ? methodName : "*");
    }

    public synchronized float getWeight(@Nullable String compositeKey) {
        if (compositeKey == null || compositeKey.isBlank()) {
            return DEFAULT_WEIGHT;
        }
        return this.weights.getOrDefault(compositeKey, DEFAULT_WEIGHT);
    }

    public synchronized float getWeight(String rootId, String methodName) {
        return getWeight(key(rootId, methodName));
    }

    public synchronized float reinforce(String compositeKey, float delta) {
        if (compositeKey == null || compositeKey.isBlank() || delta <= 0.0F || Float.isNaN(delta)) {
            return DEFAULT_WEIGHT;
        }
        float cur = getWeight(compositeKey);
        float next = Math.max(MIN_WEIGHT, Math.min(MAX_WEIGHT, cur + delta));
        putBounded(compositeKey, next);
        return next;
    }

    public synchronized float penalize(String compositeKey, float delta) {
        if (compositeKey == null || compositeKey.isBlank() || delta <= 0.0F || Float.isNaN(delta)) {
            return DEFAULT_WEIGHT;
        }
        float cur = getWeight(compositeKey);
        float next = Math.max(MIN_WEIGHT, Math.min(MAX_WEIGHT, cur - delta));
        putBounded(compositeKey, next);
        return next;
    }

    public synchronized boolean absorbInheritance(
            @Nullable HiveHtnMethodWeights donor, float blendRatio, boolean corrupted) {
        if (donor == null || blendRatio <= 0.0F) {
            return false;
        }
        Map<String, Float> snapshot;
        synchronized (donor) {
            if (donor.weights.isEmpty()) {
                return false;
            }
            snapshot = new LinkedHashMap<>(donor.weights);
        }
        float clampedBlend = Math.max(0.05F, Math.min(0.65F, blendRatio));
        boolean changed = false;
        for (Map.Entry<String, Float> entry : snapshot.entrySet()) {
            float donorVal = entry.getValue();
            if (corrupted) {
                donorVal = Math.max(MIN_WEIGHT, Math.min(MAX_WEIGHT, 2.0F - donorVal));
            }
            float cur = getWeight(entry.getKey());
            float blended = cur + (donorVal - cur) * clampedBlend;
            putBounded(entry.getKey(), Math.max(MIN_WEIGHT, Math.min(MAX_WEIGHT, blended)));
            changed = true;
        }
        return changed;
    }

    public synchronized void applyHomeostaticDecay(float rate) {
        float alpha = Math.max(0.0F, Math.min(1.0F, rate));
        for (Map.Entry<String, Float> entry : this.weights.entrySet()) {
            float cur = entry.getValue();
            float blended = cur + (DEFAULT_WEIGHT - cur) * alpha;
            entry.setValue(Math.max(MIN_WEIGHT, Math.min(MAX_WEIGHT, blended)));
        }
    }

    public synchronized void reset() {
        this.weights.clear();
    }

    public synchronized int size() {
        return this.weights.size();
    }

    public synchronized String formatCompact() {
        if (this.weights.isEmpty()) {
            return "{}";
        }
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, Float> entry : this.weights.entrySet()) {
            if (!first) {
                sb.append(", ");
            }
            sb.append(entry.getKey()).append('=').append(String.format(Locale.ROOT, "%.2f", entry.getValue()));
            first = false;
        }
        sb.append('}');
        return sb.toString();
    }

    public synchronized void saveToNbt(CompoundTag brainStateTag) {
        if (brainStateTag == null || this.weights.isEmpty()) {
            return;
        }
        CompoundTag out = new CompoundTag();
        CompoundTag wTag = new CompoundTag();
        for (Map.Entry<String, Float> entry : this.weights.entrySet()) {
            wTag.putFloat(entry.getKey(), entry.getValue());
        }
        out.put(TAG_WEIGHTS, wTag);
        brainStateTag.put(NBT_TAG, out);
    }

    public synchronized void loadFromNbt(@Nullable CompoundTag brainStateTag) {
        this.weights.clear();
        if (brainStateTag == null || !brainStateTag.contains(NBT_TAG, Tag.TAG_COMPOUND)) {
            return;
        }
        CompoundTag in = brainStateTag.getCompound(NBT_TAG);
        if (!in.contains(TAG_WEIGHTS, Tag.TAG_COMPOUND)) {
            return;
        }
        CompoundTag wTag = in.getCompound(TAG_WEIGHTS);
        for (String key : wTag.getAllKeys()) {
            float val = wTag.getFloat(key);
            if (Float.isFinite(val)) {
                putBounded(key, Math.max(MIN_WEIGHT, Math.min(MAX_WEIGHT, val)));
            }
        }
    }

    private void putBounded(String key, float value) {
        if (!this.weights.containsKey(key) && this.weights.size() >= MAX_ENTRIES) {
            String oldest = this.weights.keySet().iterator().next();
            this.weights.remove(oldest);
        }
        this.weights.put(key, value);
    }
}
