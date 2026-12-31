package com.alex.mycelialmind.world;

import com.alex.mycelialmind.hive.HiveDoctrine;

/**
 * Pure 3D edaphic physics and pedogenesis engine guiding mycelial spread through
 * porous soil strata, aquifers, thermal trenches, and epigenetic scars.
 */
public final class EdaphicPropagationEngine {
    public static final float DEFAULT_POROSITY = 0.50F;
    public static final float DEFAULT_MOISTURE_RETENTION = 0.45F;
    public static final float DEFAULT_NUTRIENT_YIELD = 0.50F;
    public static final float MIN_BURIED_POROSITY = 0.28F;
    public static final float MIN_WET_FRACTURED_POROSITY = 0.18F;
    public static final float WET_FRACTURE_MOISTURE = 0.65F;
    public static final float THERMAL_DESICCATION_THRESHOLD = 0.15F;
    public static final float AQUIFER_MOSS_MOISTURE = 0.80F;
    public static final float AQUIFER_MOSS_SPORE_SATURATION = 50.0F;
    public static final int AQUIFER_MIN_DEPTH = 6;
    public static final float THERMOTOLERANT_HEAT_FACTOR = 0.35F;
    public static final float HYPHAL_SPROUT_MIN_MOISTURE = 0.70F;
    public static final float HYPHAL_SPROUT_MIN_NUTRIENT = 0.80F;
    public static final int HYPHAL_SPROUT_MAX_BLOCK_LIGHT = 9;

    public enum WeatheringKind {
        AUTO("auto"),
        CREEPING_MYCELIUM("creeping_mycelium"),
        MYCELIAL_STONE("mycelial_stone"),
        ROOT_SAP_MOSS("root_sap_moss"),
        NONE("none");

        private final String id;

        WeatheringKind(String id) {
            this.id = id;
        }

        public String id() {
            return this.id;
        }

        public static WeatheringKind fromId(String raw) {
            if (raw == null || raw.isBlank()) {
                return AUTO;
            }
            String normalized = raw.trim().toLowerCase(java.util.Locale.ROOT);
            for (WeatheringKind value : values()) {
                if (value.id.equals(normalized)) {
                    return value;
                }
            }
            return AUTO;
        }
    }

    public enum PedogenesisOutcome {
        NONE,
        CREEPING_MYCELIUM,
        MYCELIAL_STONE,
        ROOT_SAP_MOSS
    }

    public record EdaphicProfile(
            boolean replaceable,
            float growthMultiplier,
            float porosity,
            float moistureRetention,
            float nutrientYield,
            WeatheringKind targetKind) {
        public static final EdaphicProfile DEFAULT_SUBSTRATE = new EdaphicProfile(
                true, 1.0F, DEFAULT_POROSITY, DEFAULT_MOISTURE_RETENTION, DEFAULT_NUTRIENT_YIELD, WeatheringKind.AUTO);
        public static final EdaphicProfile IMPERMEABLE =
                new EdaphicProfile(false, 0.0F, 0.0F, 0.0F, 0.0F, WeatheringKind.NONE);

        public EdaphicProfile {
            growthMultiplier = clamp(growthMultiplier, 0.0F, 4.0F);
            porosity = clamp(porosity, 0.0F, 1.0F);
            moistureRetention = clamp(moistureRetention, 0.0F, 1.0F);
            nutrientYield = clamp(nutrientYield, 0.0F, 4.0F);
            targetKind = targetKind == null ? WeatheringKind.AUTO : targetKind;
        }
    }

    public record LocalEnvironment(
            boolean exposedToAir,
            boolean walkableCaveHeadroom,
            int adjacentWaterCount,
            int adjacentHeatCount,
            boolean rainingAbove,
            int depthBelowSurface,
            int dyFromSource,
            float sporeSaturation,
            float purificationTrauma,
            boolean cauterizedScar,
            boolean thermotolerant) {
        public LocalEnvironment(
                boolean exposedToAir,
                boolean walkableCaveHeadroom,
                int adjacentWaterCount,
                int adjacentHeatCount,
                boolean rainingAbove,
                int depthBelowSurface,
                int dyFromSource,
                float sporeSaturation,
                float purificationTrauma,
                boolean cauterizedScar) {
            this(
                    exposedToAir,
                    walkableCaveHeadroom,
                    adjacentWaterCount,
                    adjacentHeatCount,
                    rainingAbove,
                    depthBelowSurface,
                    dyFromSource,
                    sporeSaturation,
                    purificationTrauma,
                    cauterizedScar,
                    false);
        }
    }

    private EdaphicPropagationEngine() {}

    public static float computeEffectiveMoisture(EdaphicProfile profile, LocalEnvironment env) {
        if (profile == null || env == null) {
            return 0.0F;
        }
        float moisture = profile.moistureRetention();
        moisture += Math.min(3, Math.max(0, env.adjacentWaterCount())) * 0.28F;
        if (env.rainingAbove()) {
            moisture += 0.20F;
        }
        float heatPenalty = env.thermotolerant() ? 0.45F * THERMOTOLERANT_HEAT_FACTOR : 0.45F;
        moisture -= Math.max(0, env.adjacentHeatCount()) * heatPenalty;
        return clamp(moisture, 0.0F, 1.0F);
    }

    public static boolean canPenetrateSubsoil(EdaphicProfile profile, LocalEnvironment env) {
        if (profile == null || env == null || !profile.replaceable() || profile.growthMultiplier() <= 0.0F) {
            return false;
        }
        if (profile.targetKind() == WeatheringKind.NONE) {
            return false;
        }
        float moisture = computeEffectiveMoisture(profile, env);
        if (env.adjacentHeatCount() > 0 && moisture < THERMAL_DESICCATION_THRESHOLD) {
            return false;
        }
        if (env.cauterizedScar() && profile.targetKind() == WeatheringKind.MYCELIAL_STONE) {
            return false;
        }
        if (env.walkableCaveHeadroom() || env.exposedToAir()) {
            return true;
        }
        if (profile.porosity() >= MIN_BURIED_POROSITY) {
            return true;
        }
        return profile.porosity() >= MIN_WET_FRACTURED_POROSITY && moisture >= WET_FRACTURE_MOISTURE;
    }

    public static float scoreEdaphicCandidate(EdaphicProfile profile, LocalEnvironment env, HiveDoctrine doctrine) {
        if (!canPenetrateSubsoil(profile, env)) {
            return -100.0F;
        }
        float moisture = computeEffectiveMoisture(profile, env);
        float porosityScore = profile.porosity() * 2.4F;
        float moistureScore = moisture * 3.0F;
        float nutrientScore = profile.nutrientYield() * 1.4F;
        float capillaryScore = 0.0F;
        if (env.dyFromSource() > 0 && (moisture >= 0.45F || env.sporeSaturation() >= 35.0F)) {
            capillaryScore = Math.min(1.5F, env.dyFromSource() * 0.12F) + 0.6F;
        } else if (env.dyFromSource() < 0 && env.adjacentWaterCount() > 0) {
            capillaryScore = 0.45F;
        }
        float airBreakBonus = env.walkableCaveHeadroom() ? 6.5F : (env.exposedToAir() ? 1.8F : 0.0F);
        float traumaPenalty = clamp(env.purificationTrauma(), 0.0F, 100.0F) * 0.035F;
        if (env.cauterizedScar()) {
            traumaPenalty += 2.2F;
        }
        float doctrineBoost = doctrine == HiveDoctrine.SIEGE_ASSAULT ? 0.35F : 0.0F;
        float score = (porosityScore + moistureScore + nutrientScore + capillaryScore + airBreakBonus + doctrineBoost)
                        * profile.growthMultiplier()
                - traumaPenalty;
        return Math.max(0.05F, score);
    }

    public static PedogenesisOutcome resolvePedogenesisOutcome(
            EdaphicProfile profile, LocalEnvironment env, HiveDoctrine doctrine) {
        if (!canPenetrateSubsoil(profile, env)) {
            return PedogenesisOutcome.NONE;
        }
        float moisture = computeEffectiveMoisture(profile, env);
        if (profile.targetKind() == WeatheringKind.ROOT_SAP_MOSS) {
            return PedogenesisOutcome.ROOT_SAP_MOSS;
        }
        boolean aquiferCondition = env.adjacentWaterCount() > 0
                && moisture >= AQUIFER_MOSS_MOISTURE
                && env.depthBelowSurface() >= AQUIFER_MIN_DEPTH
                && (doctrine == HiveDoctrine.RECOVERY || env.sporeSaturation() >= AQUIFER_MOSS_SPORE_SATURATION);
        if (aquiferCondition && !env.cauterizedScar()) {
            return PedogenesisOutcome.ROOT_SAP_MOSS;
        }
        if (profile.targetKind() == WeatheringKind.MYCELIAL_STONE) {
            return env.walkableCaveHeadroom()
                    ? PedogenesisOutcome.CREEPING_MYCELIUM
                    : PedogenesisOutcome.MYCELIAL_STONE;
        }
        if (profile.targetKind() == WeatheringKind.CREEPING_MYCELIUM) {
            return PedogenesisOutcome.CREEPING_MYCELIUM;
        }
        if (!env.exposedToAir() && profile.porosity() < 0.55F) {
            return PedogenesisOutcome.MYCELIAL_STONE;
        }
        return PedogenesisOutcome.CREEPING_MYCELIUM;
    }

    public static float computeNodeNutrientGain(EdaphicProfile profile, float effectiveMoisture) {
        if (profile == null || profile.nutrientYield() <= 0.0F) {
            return 0.0F;
        }
        float moistureScale = 0.65F + clamp(effectiveMoisture, 0.0F, 1.0F) * 0.70F;
        return Math.min(4.0F, profile.nutrientYield() * moistureScale);
    }

    public static float computeSporeSaturationDelta(EdaphicProfile profile, float effectiveMoisture) {
        if (profile == null || profile.nutrientYield() <= 0.0F) {
            return 0.0F;
        }
        float raw = 0.9F + profile.nutrientYield() * (0.75F + clamp(effectiveMoisture, 0.0F, 1.0F) * 0.65F);
        return clamp(raw, 0.5F, 5.0F);
    }

    public static int computeEmergenceRollBound(int baseRollBound, float columnMoisture, float columnNutrient) {
        int safeBase = Math.max(10, baseRollBound);
        float excessMoisture = Math.max(0.0F, clamp(columnMoisture, 0.0F, 1.0F) - DEFAULT_MOISTURE_RETENTION);
        float excessNutrient = Math.max(0.0F, clamp(columnNutrient, 0.0F, 2.0F) - DEFAULT_NUTRIENT_YIELD);
        float factor = Math.max(0.45F, 1.0F - excessMoisture * 0.45F - excessNutrient * 0.20F);
        return Math.max(10, Math.round(safeBase * factor));
    }

    public static int computeLocalEdaphicPotentialPercent(EdaphicProfile profile, LocalEnvironment env) {
        if (!canPenetrateSubsoil(profile, env)) {
            return 0;
        }
        float moisture = computeEffectiveMoisture(profile, env);
        float raw =
                (profile.porosity() * 0.35F + moisture * 0.40F + Math.min(1.0F, profile.nutrientYield() * 0.5F) * 0.25F)
                        * profile.growthMultiplier()
                        * 100.0F;
        if (env.cauterizedScar()) {
            raw *= 0.25F;
        }
        return Math.round(clamp(raw, 0.0F, 100.0F));
    }

    public static int computeMaxGrowthSteps(boolean hyperSaturated, HiveDoctrine doctrine, float effectiveMoisture) {
        int steps = 1;
        if (hyperSaturated || doctrine == HiveDoctrine.SIEGE_ASSAULT) {
            steps = 2;
        }
        if (effectiveMoisture >= 0.80F && (hyperSaturated || doctrine == HiveDoctrine.SIEGE_ASSAULT)) {
            steps = 3;
        }
        return steps;
    }

    public static boolean canWeatherDownwardToMycelialStone(
            EdaphicProfile belowProfile, LocalEnvironment env, boolean protectedZone) {
        if (protectedZone || belowProfile == null || env == null || env.cauterizedScar()) {
            return false;
        }
        if (!belowProfile.replaceable() || belowProfile.growthMultiplier() <= 0.0F) {
            return false;
        }
        if (belowProfile.targetKind() != WeatheringKind.MYCELIAL_STONE) {
            return false;
        }
        float moisture = computeEffectiveMoisture(belowProfile, env);
        return moisture >= 0.45F && env.adjacentHeatCount() == 0;
    }

    public static boolean canSproutExploratoryHyphalVein(
            EdaphicProfile profile, LocalEnvironment env, int blockLight, boolean alreadyCapped) {
        if (alreadyCapped || profile == null || env == null || !env.exposedToAir() || env.cauterizedScar()) {
            return false;
        }
        if (blockLight >= HYPHAL_SPROUT_MAX_BLOCK_LIGHT) {
            return false;
        }
        float moisture = computeEffectiveMoisture(profile, env);
        return moisture >= HYPHAL_SPROUT_MIN_MOISTURE && profile.nutrientYield() >= HYPHAL_SPROUT_MIN_NUTRIENT;
    }

    private static float clamp(float value, float min, float max) {
        if (Float.isNaN(value)) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }
}
