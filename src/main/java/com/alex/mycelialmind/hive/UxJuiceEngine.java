package com.alex.mycelialmind.hive;

/**
 * Pure, common-safe mathematical helpers for UX/Juice animations, camera micro-shake,
 * perimeter status vignettes, smoothed HUD bars, and diegetic station render states.
 */
public final class UxJuiceEngine {
    public static final float MAX_SHAKE_DEGREES = 2.5F;
    public static final float MAX_VIGNETTE_ALPHA = 0.20F;
    public static final float MAX_FOV_PULSE_DEGREES = 6.0F;
    public static final float MAX_DAMAGE_ROLL_DEGREES = 3.2F;

    public enum JuiceCueType {
        WEAKPOINT_CRIT((byte) 0, 0.34F, -2.4F, 0xFFE8FF66, 7, 0),
        CARAPACE_BREAK((byte) 1, 0.72F, -4.8F, 0xFFFF9E2C, 10, 0),
        PROJECTILE_DEFLECT((byte) 2, 0.28F, 1.8F, 0xFF72EFDD, 6, 0),
        RELIC_PULSE((byte) 3, 0.48F, 3.2F, 0xFF00F5D4, 7, 0),
        MYCORRHIZAL_TRAVEL((byte) 4, 0.54F, 5.0F, 0xFF56E39F, 8, 0),
        BOSS_TELEGRAPH((byte) 5, 0.30F, -1.8F, 0xFFFF4D6D, 5, 26),
        AMBUSH_ALERT((byte) 6, 0.24F, 0.0F, 0xFFD946EF, 4, 20);

        private static final JuiceCueType[] BY_ID = values();

        private final byte id;
        private final float defaultTrauma;
        private final float defaultFovKickDeg;
        private final int reticleArgb;
        private final int flashDurationTicks;
        private final int arcDurationTicks;

        JuiceCueType(
                byte id,
                float defaultTrauma,
                float defaultFovKickDeg,
                int reticleArgb,
                int flashDurationTicks,
                int arcDurationTicks) {
            this.id = id;
            this.defaultTrauma = defaultTrauma;
            this.defaultFovKickDeg = defaultFovKickDeg;
            this.reticleArgb = reticleArgb;
            this.flashDurationTicks = flashDurationTicks;
            this.arcDurationTicks = arcDurationTicks;
        }

        public byte id() {
            return id;
        }

        public float defaultTrauma() {
            return defaultTrauma;
        }

        public float defaultFovKickDeg() {
            return defaultFovKickDeg;
        }

        public int reticleArgb() {
            return reticleArgb;
        }

        public int flashDurationTicks() {
            return flashDurationTicks;
        }

        public int arcDurationTicks() {
            return arcDurationTicks;
        }

        public static JuiceCueType fromId(byte id) {
            int idx = id & 0xFF;
            if (idx >= 0 && idx < BY_ID.length) {
                return BY_ID[idx];
            }
            return RELIC_PULSE;
        }
    }

    public record FovPulseState(float offsetDeg, float velocityDegPerTick) {
        public static final FovPulseState ZERO = new FovPulseState(0.0F, 0.0F);
    }

    public record VignetteState(int argb, float alpha) {}

    public record StationVisualState(float speedMultiplier, float bobAmplitude, int tintArgb) {}

    public record TurretVisualState(float aimLerpSpeed, int tintArgb) {}

    private UxJuiceEngine() {}

    public static float computeShakeDecay(float current, float decayPerTick) {
        if (!Float.isFinite(current) || current <= 0.0F) {
            return 0.0F;
        }
        float decay = Float.isFinite(decayPerTick) ? Math.max(0.0F, decayPerTick) : 0.0F;
        return Math.max(0.0F, current - decay);
    }

    public static float[] computeShakeAngles(float intensity, float timeTicks, float scale) {
        if (!Float.isFinite(intensity) || !Float.isFinite(scale) || intensity <= 0.0F || scale <= 0.0F) {
            return new float[] {0.0F, 0.0F, 0.0F};
        }
        float clampedIntensity = Math.min(1.0F, intensity);
        float clampedScale = Math.min(1.0F, scale);
        float amplitude = Math.min(MAX_SHAKE_DEGREES, clampedIntensity * clampedScale * MAX_SHAKE_DEGREES);
        if (amplitude <= 0.001F) {
            return new float[] {0.0F, 0.0F, 0.0F};
        }
        float safeTime = Float.isFinite(timeTicks) ? timeTicks : 0.0F;
        float yaw = clampAngle((float) Math.sin(safeTime * 2.7F) * amplitude * 0.65F);
        float pitch = clampAngle((float) Math.cos(safeTime * 3.3F) * amplitude * 0.55F);
        float roll = clampAngle((float) Math.sin(safeTime * 4.1F + 0.8F) * amplitude);
        return new float[] {yaw, pitch, roll};
    }

    private static float clampAngle(float angle) {
        return Math.max(-MAX_SHAKE_DEGREES, Math.min(MAX_SHAKE_DEGREES, angle));
    }

    private static float clamp01(float value) {
        if (!Float.isFinite(value) || value <= 0.0F) {
            return 0.0F;
        }
        return Math.min(1.0F, value);
    }

    /**
     * Quadratic trauma camera shake (`trauma^2`) using non-repeating multi-frequency harmonics.
     */
    public static float[] computeTraumaShake(float trauma, float timeTicks, float scale) {
        float t = clamp01(trauma);
        float s = clamp01(scale);
        if (t <= 0.0F || s <= 0.0F) {
            return new float[] {0.0F, 0.0F, 0.0F};
        }
        float amplitude = Math.min(MAX_SHAKE_DEGREES, (t * t) * s * MAX_SHAKE_DEGREES);
        if (amplitude <= 0.001F) {
            return new float[] {0.0F, 0.0F, 0.0F};
        }
        float safeTime = Float.isFinite(timeTicks) ? timeTicks : 0.0F;
        float yaw = clampAngle(
                (float) (Math.sin(safeTime * 2.3F) * 0.65D + Math.sin(safeTime * 5.7F) * 0.35D) * amplitude * 0.55F);
        float pitch = clampAngle(
                (float) (Math.cos(safeTime * 2.9F) * 0.70D + Math.cos(safeTime * 6.1F) * 0.30D) * amplitude * 0.48F);
        float roll = clampAngle((float) (Math.sin(safeTime * 3.7F + 0.8F) * 0.75D + Math.cos(safeTime * 7.3F) * 0.25D)
                * amplitude
                * 0.85F);
        return new float[] {yaw, pitch, roll};
    }

    /**
     * Directional roll impulse toward/away from damage lateral vector (`lateralSign` in [-1, 1]), scaled by trauma^2.
     */
    public static float computeDirectionalDamageRoll(float trauma, float lateralSign, float scale) {
        float t = clamp01(trauma);
        float s = clamp01(scale);
        if (t <= 0.0F || s <= 0.0F || !Float.isFinite(lateralSign)) {
            return 0.0F;
        }
        float clampedLateral = Math.max(-1.0F, Math.min(1.0F, lateralSign));
        float roll = clampedLateral * (t * t) * s * MAX_DAMAGE_ROLL_DEGREES;
        return Math.max(-MAX_DAMAGE_ROLL_DEGREES, Math.min(MAX_DAMAGE_ROLL_DEGREES, roll));
    }

    /**
     * Advances a punctual spring-damped FOV pulse back toward exact 0.0F with zero continuous breathing.
     */
    public static FovPulseState stepFovPulse(FovPulseState current, float stiffness, float damping) {
        if (current == null || !Float.isFinite(current.offsetDeg()) || !Float.isFinite(current.velocityDegPerTick())) {
            return FovPulseState.ZERO;
        }
        float k = Float.isFinite(stiffness) && stiffness > 0.0F ? stiffness : 0.28F;
        float damp = Float.isFinite(damping) && damping > 0.0F ? Math.min(0.99F, damping) : 0.68F;
        float accel = -k * current.offsetDeg();
        float nextVel = (current.velocityDegPerTick() + accel) * damp;
        float nextOffset =
                Math.max(-MAX_FOV_PULSE_DEGREES, Math.min(MAX_FOV_PULSE_DEGREES, current.offsetDeg() + nextVel));
        if (Math.abs(nextOffset) < 0.02F && Math.abs(nextVel) < 0.02F) {
            return FovPulseState.ZERO;
        }
        return new FovPulseState(nextOffset, nextVel);
    }

    public static float computeClampedFovDelta(float offsetDeg, float scale) {
        float s = clamp01(scale);
        if (s <= 0.0F || !Float.isFinite(offsetDeg)) {
            return 0.0F;
        }
        float scaled = offsetDeg * s;
        return Math.max(-MAX_FOV_PULSE_DEGREES, Math.min(MAX_FOV_PULSE_DEGREES, scaled));
    }

    /**
     * Computes player-relative horizontal bearing in [-PI, +PI] radians:
     * 0 = dead ahead, +PI/2 = right, -PI/2 = left, +/-PI = behind.
     */
    public static float computeRelativeThreatBearingRad(double playerYawDeg, double dx, double dz) {
        if (!Double.isFinite(dx) || !Double.isFinite(dz) || !Double.isFinite(playerYawDeg)) {
            return 0.0F;
        }
        double distSq = dx * dx + dz * dz;
        if (distSq < 1e-6D) {
            return 0.0F;
        }
        double invDist = 1.0D / Math.sqrt(distSq);
        double dirX = dx * invDist;
        double dirZ = dz * invDist;
        double yawRad = Math.toRadians(playerYawDeg);
        // Minecraft yaw: 0 = +Z, 90 = -X -> forward = (-sin(yaw), cos(yaw)), right = (-cos(yaw), -sin(yaw))
        double fwdX = -Math.sin(yawRad);
        double fwdZ = Math.cos(yawRad);
        double rightX = -Math.cos(yawRad);
        double rightZ = -Math.sin(yawRad);
        double forwardDot = dirX * fwdX + dirZ * fwdZ;
        double rightDot = dirX * rightX + dirZ * rightZ;
        return (float) Math.atan2(rightDot, forwardDot);
    }

    /**
     * Smooth quadratic fade-out alpha in [0, 1] for brief crosshair cues (returns 0.0F at rest).
     */
    public static float computeReticleFlashAlpha(float ticksRemaining, float maxTicks) {
        if (!Float.isFinite(ticksRemaining)
                || !Float.isFinite(maxTicks)
                || ticksRemaining <= 0.0F
                || maxTicks <= 0.0F) {
            return 0.0F;
        }
        float t = Math.min(1.0F, ticksRemaining / maxTicks);
        return t * t;
    }

    /**
     * Fast kick and smooth exponential decay for in-world station recoil/recharge animations.
     */
    public static float computeStationRecoilOffset(float ticksSincePulse, float durationTicks, float maxKick) {
        if (!Float.isFinite(ticksSincePulse)
                || !Float.isFinite(durationTicks)
                || !Float.isFinite(maxKick)
                || ticksSincePulse < 0.0F
                || durationTicks <= 0.0F
                || maxKick == 0.0F
                || ticksSincePulse >= durationTicks) {
            return 0.0F;
        }
        float progress = ticksSincePulse / durationTicks;
        float envelope = 1.0F - progress;
        return maxKick * envelope * envelope;
    }

    /**
     * Computes ultra-subtle static perimeter status vignette (continuous breathing removed).
     */
    public static VignetteState computeVignetteState(
            boolean infected, boolean sporeRot, boolean suppressed, boolean highThreat, float pulsePhase, float scale) {
        if (!Float.isFinite(scale) || scale <= 0.0F) {
            return new VignetteState(0, 0.0F);
        }
        float clampedScale = Math.min(1.0F, scale);

        int baseRgb;
        float rawAlpha;
        if (sporeRot) {
            baseRgb = 0x9D4EDD;
            rawAlpha = 0.18F;
        } else if (infected) {
            baseRgb = 0x6EEB83;
            rawAlpha = 0.15F;
        } else if (suppressed) {
            baseRgb = 0x00F5D4;
            rawAlpha = 0.12F;
        } else if (highThreat) {
            baseRgb = 0xE63946;
            rawAlpha = 0.08F;
        } else {
            return new VignetteState(0, 0.0F);
        }
        float alpha = Math.max(0.0F, Math.min(MAX_VIGNETTE_ALPHA, rawAlpha * clampedScale));
        int alphaByte = Math.round(alpha * 255.0F) & 0xFF;
        return new VignetteState((alphaByte << 24) | (baseRgb & 0x00FFFFFF), alpha);
    }

    public static float lerpBarValue(float displayed, float target, float factor) {
        if (!Float.isFinite(target)) {
            return 0.0F;
        }
        if (!Float.isFinite(displayed)) {
            return target;
        }
        float t = Float.isFinite(factor) ? Math.max(0.0F, Math.min(1.0F, factor)) : 1.0F;
        if (Math.abs(target - displayed) < 0.005F) {
            return target;
        }
        return displayed + (target - displayed) * t;
    }

    public static float computeBarPulseAlpha(float delta) {
        if (!Float.isFinite(delta) || Math.abs(delta) < 0.01F) {
            return 0.0F;
        }
        return Math.min(1.0F, Math.abs(delta) * 0.25F);
    }

    public static StationVisualState computePylonVisualState(int charge, int maxCharge) {
        if (charge <= 0 || maxCharge <= 0) {
            return new StationVisualState(0.0F, 0.0F, 0xA06E7885);
        }
        float ratio = (float) charge / (float) maxCharge;
        if (ratio <= 0.20F) {
            return new StationVisualState(0.70F, 0.014F, 0xEBFFB703);
        }
        return new StationVisualState(1.60F, 0.025F, 0xEB82F5FF);
    }

    public static TurretVisualState computeTurretVisualState(int ammo, int maxAmmo, boolean jammed, int tier) {
        if (jammed || ammo <= 0 || maxAmmo <= 0) {
            return new TurretVisualState(0.06F, 0xFFE63946);
        }
        if (ammo <= 6) {
            return new TurretVisualState(0.14F, 0xFFFFB703);
        }
        int healthyTint = tier >= 3 ? 0xF5FFE182 : 0xF58CF5FF;
        return new TurretVisualState(tier >= 3 ? 0.24F : 0.18F, healthyTint);
    }

    public static StationVisualState computeBenchVisualState(
            int effectiveLabTier, boolean hasOutput, boolean blockedByAct) {
        if (blockedByAct) {
            return new StationVisualState(0.60F, 0.008F, 0xEBFFB703);
        }
        if (hasOutput) {
            return new StationVisualState(2.80F, 0.024F, 0xEB72EFDD);
        }
        float speed = 1.40F + Math.max(0, effectiveLabTier - 1) * 0.50F;
        int tint = effectiveLabTier >= 3 ? 0xEBFFD166 : (effectiveLabTier == 2 ? 0xEB9DE0AD : 0xEB78FFDC);
        return new StationVisualState(speed, 0.015F, tint);
    }
}
