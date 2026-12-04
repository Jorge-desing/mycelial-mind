package com.alex.mycelialmind.entity.ai.brain.core;

import javax.annotation.Nullable;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Pure clean-room multimodal sensory belief buffer with confidence decay and bounded
 * velocity extrapolation so HiveBrain entities investigate last-known contacts and react
 * to decoys or stealth breaks without omniscient wallhack targeting.
 */
public final class HiveSensoryCortex {
    public static final int MAX_CONTACTS = 8;
    public static final float PRUNE_THRESHOLD = 0.05F;
    public static final long MAX_EXTRAPOLATION_TICKS = 12L;
    public static final double MAX_EXTRAPOLATION_BLOCKS = 4.0D;

    public enum Modality {
        VISUAL(0.012F),
        ACOUSTIC(0.016F),
        TELEPATHIC(0.010F),
        OLFACTORY(0.008F);

        private final float decayPerTick;

        Modality(float decayPerTick) {
            this.decayPerTick = decayPerTick;
        }

        public float decayPerTick() {
            return this.decayPerTick;
        }
    }

    public static final class Contact {
        @Nullable
        private UUID entityId;
        private double x;
        private double y;
        private double z;
        private double vx;
        private double vy;
        private double vz;
        private float confidence;
        private Modality modality;
        private long lastSeenTick;
        private boolean decoySuspected;

        private Contact(
                @Nullable UUID entityId,
                double x,
                double y,
                double z,
                double vx,
                double vy,
                double vz,
                float confidence,
                Modality modality,
                long lastSeenTick,
                boolean decoySuspected) {
            update(entityId, x, y, z, vx, vy, vz, confidence, modality, lastSeenTick, decoySuspected);
        }

        private void update(
                @Nullable UUID entityId,
                double x,
                double y,
                double z,
                double vx,
                double vy,
                double vz,
                float confidence,
                Modality modality,
                long lastSeenTick,
                boolean decoySuspected) {
            this.entityId = entityId;
            this.x = x;
            this.y = y;
            this.z = z;
            this.vx = sanitizeDelta(vx);
            this.vy = sanitizeDelta(vy);
            this.vz = sanitizeDelta(vz);
            this.confidence = clamp01(confidence);
            this.modality = Objects.requireNonNull(modality, "modality");
            this.lastSeenTick = Math.max(0L, lastSeenTick);
            this.decoySuspected = decoySuspected;
        }

        @Nullable
        public UUID entityId() {
            return this.entityId;
        }

        public double x() {
            return this.x;
        }

        public double y() {
            return this.y;
        }

        public double z() {
            return this.z;
        }

        public double vx() {
            return this.vx;
        }

        public double vy() {
            return this.vy;
        }

        public double vz() {
            return this.vz;
        }

        public float confidence() {
            return this.confidence;
        }

        public Modality modality() {
            return this.modality;
        }

        public long lastSeenTick() {
            return this.lastSeenTick;
        }

        public boolean decoySuspected() {
            return this.decoySuspected;
        }

        public float effectiveConfidence(long gameTime) {
            long age = Math.max(0L, gameTime - this.lastSeenTick);
            return Math.max(0.0F, this.confidence - age * this.modality.decayPerTick());
        }
    }

    private final Contact[] slots = new Contact[MAX_CONTACTS];
    private int count = 0;

    public void recordContact(
            @Nullable UUID entityId,
            double x,
            double y,
            double z,
            double vx,
            double vy,
            double vz,
            float confidence,
            Modality modality,
            long gameTime,
            boolean decoySuspected) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z) || modality == null) {
            return;
        }
        float clamped = clamp01(confidence);
        if (clamped < PRUNE_THRESHOLD) {
            return;
        }
        int matchIdx = findMatchingSlot(entityId, x, y, z, modality);
        if (matchIdx >= 0) {
            Contact existing = this.slots[matchIdx];
            float mergedConf = Math.max(clamped, existing.effectiveConfidence(gameTime) * 0.90F);
            existing.update(entityId, x, y, z, vx, vy, vz, mergedConf, modality, gameTime, decoySuspected);
            return;
        }
        if (this.count < MAX_CONTACTS) {
            this.slots[this.count++] = new Contact(
                    entityId, x, y, z, vx, vy, vz, clamped, modality, gameTime, decoySuspected);
            return;
        }
        int weakestIdx = 0;
        float weakestScore = Float.MAX_VALUE;
        for (int i = 0; i < this.count; i++) {
            float score = this.slots[i].effectiveConfidence(gameTime);
            if (score < weakestScore) {
                weakestScore = score;
                weakestIdx = i;
            }
        }
        if (clamped >= weakestScore) {
            this.slots[weakestIdx].update(
                    entityId, x, y, z, vx, vy, vz, clamped, modality, gameTime, decoySuspected);
        }
    }

    public int decayAll(long gameTime) {
        int removed = 0;
        int i = 0;
        while (i < this.count) {
            Contact c = this.slots[i];
            float eff = c.effectiveConfidence(gameTime);
            if (eff < PRUNE_THRESHOLD) {
                this.slots[i] = this.slots[this.count - 1];
                this.slots[this.count - 1] = null;
                this.count--;
                removed++;
            } else {
                i++;
            }
        }
        return removed;
    }

    public void markDecoyAt(double x, double y, double z, double radius, long gameTime) {
        double rSq = Math.max(0.25D, radius * radius);
        for (int i = 0; i < this.count; i++) {
            Contact c = this.slots[i];
            double dx = c.x - x;
            double dy = c.y - y;
            double dz = c.z - z;
            if ((dx * dx + dy * dy + dz * dz) <= rSq) {
                float lowered = Math.min(c.effectiveConfidence(gameTime), 0.25F);
                c.update(c.entityId, c.x, c.y, c.z, c.vx, c.vy, c.vz,
                        lowered, c.modality, gameTime, true);
            }
        }
    }

    @Nullable
    public Contact getStrongestContact(long gameTime) {
        Contact best = null;
        float bestScore = PRUNE_THRESHOLD;
        for (int i = 0; i < this.count; i++) {
            Contact c = this.slots[i];
            float eff = c.effectiveConfidence(gameTime);
            if (c.decoySuspected) {
                eff *= 0.35F;
            }
            if (eff >= bestScore) {
                bestScore = eff;
                best = c;
            }
        }
        return best;
    }

    public float getHighestConfidence(long gameTime) {
        Contact best = getStrongestContact(gameTime);
        return best != null ? best.effectiveConfidence(gameTime) : 0.0F;
    }

    public static double[] predictPosition(Contact contact, long gameTime) {
        if (contact == null) {
            return new double[]{0.0D, 0.0D, 0.0D};
        }
        long dt = Math.max(0L, Math.min(MAX_EXTRAPOLATION_TICKS, gameTime - contact.lastSeenTick));
        double dx = contact.vx * dt;
        double dy = contact.vy * dt * 0.35D;
        double dz = contact.vz * dt;
        double horizLenSq = dx * dx + dz * dz;
        double maxSq = MAX_EXTRAPOLATION_BLOCKS * MAX_EXTRAPOLATION_BLOCKS;
        if (horizLenSq > maxSq && horizLenSq > 1.0E-6D) {
            double scale = MAX_EXTRAPOLATION_BLOCKS / Math.sqrt(horizLenSq);
            dx *= scale;
            dz *= scale;
        }
        return new double[]{contact.x + dx, contact.y + dy, contact.z + dz};
    }

    public int contactCount() {
        return this.count;
    }

    public void clear() {
        for (int i = 0; i < this.count; i++) {
            this.slots[i] = null;
        }
        this.count = 0;
    }

    public String formatCompact(long gameTime) {
        Contact best = getStrongestContact(gameTime);
        if (best == null) {
            return "contacts=" + this.count + " (none)";
        }
        int pct = Math.round(best.effectiveConfidence(gameTime) * 100.0F);
        return String.format(
                Locale.ROOT,
                "contacts=%d top=%s@%d%% (%.1f,%.1f,%.1f)%s",
                this.count,
                best.modality.name(),
                pct,
                best.x,
                best.y,
                best.z,
                best.decoySuspected ? " [DECOY?]" : "");
    }

    private int findMatchingSlot(
            @Nullable UUID entityId, double x, double y, double z, Modality modality) {
        for (int i = 0; i < this.count; i++) {
            Contact existing = this.slots[i];
            if (entityId != null && entityId.equals(existing.entityId)) {
                return i;
            }
            if (entityId == null && existing.entityId == null && existing.modality == modality) {
                double dx = existing.x - x;
                double dy = existing.y - y;
                double dz = existing.z - z;
                if ((dx * dx + dy * dy + dz * dz) <= 9.0D) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static float clamp01(float value) {
        if (!Float.isFinite(value)) {
            return 0.0F;
        }
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    private static double sanitizeDelta(double v) {
        if (!Double.isFinite(v)) {
            return 0.0D;
        }
        return Math.max(-1.5D, Math.min(1.5D, v));
    }
}
