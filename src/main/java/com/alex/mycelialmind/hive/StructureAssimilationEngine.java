package com.alex.mycelialmind.hive;

import java.util.Locale;

/**
 * Pure, server/client-safe rule engine for Functional Structure Assimilation.
 * Classifies vanilla structure archetypes, evaluates assimilation stages, computes
 * functional hijacking modifiers, and determines Purification/Cauterization counter-rewards.
 */
public final class StructureAssimilationEngine {
    public static final float PARASITIZED_THRESHOLD = 40.0F;
    public static final float HIJACKED_THRESHOLD = 70.0F;
    public static final float MAX_PROGRESS = 100.0F;
    public static final long DEFAULT_CAUTERIZE_TICKS = 6000L;
    public static final long SANCTUM_CAUTERIZE_TICKS = 9000L;

    private StructureAssimilationEngine() {}

    public enum StructureArchetype {
        NONE("none"),
        VILLAGE("village"),
        MINESHAFT("mineshaft"),
        ANCIENT_SANCTUM("ancient_sanctum");

        private final String id;

        StructureArchetype(String id) {
            this.id = id;
        }

        public String id() {
            return id;
        }

        public static StructureArchetype fromId(String raw) {
            if (raw == null || raw.isBlank()) {
                return NONE;
            }
            String normalized = raw.trim().toLowerCase(Locale.ROOT);
            for (StructureArchetype value : values()) {
                if (value.id.equals(normalized)) {
                    return value;
                }
            }
            return NONE;
        }
    }

    public enum AssimilationStage {
        DORMANT("dormant"),
        PARASITIZED("parasitized"),
        HIJACKED("hijacked");

        private final String id;

        AssimilationStage(String id) {
            this.id = id;
        }

        public String id() {
            return id;
        }
    }

    public record PurificationOutcome(
            boolean collapsed,
            StructureArchetype archetype,
            float clearedProgress,
            double threatReduction,
            double magicStimulusReduction,
            float traumaApplied,
            long cauterizeDurationTicks,
            int bonusBiomassCount,
            int bonusChitinCount) {
        public static PurificationOutcome none(StructureArchetype archetype) {
            return new PurificationOutcome(false, archetype, 0.0F, 0.0D, 0.0D, 0.0F, 0L, 0, 0);
        }
    }

    public static StructureArchetype classifyStructureId(String structureId) {
        if (structureId == null || structureId.isBlank()) {
            return StructureArchetype.NONE;
        }
        String lower = structureId.toLowerCase(Locale.ROOT);
        int colon = lower.indexOf(':');
        String path = colon >= 0 ? lower.substring(colon + 1) : lower;
        if (path.contains("village")) {
            return StructureArchetype.VILLAGE;
        }
        if (path.contains("mineshaft")) {
            return StructureArchetype.MINESHAFT;
        }
        if (path.contains("stronghold")
                || path.contains("ancient_city")
                || path.contains("trial_chambers")
                || path.contains("desert_pyramid")
                || path.contains("jungle_pyramid")
                || path.contains("monument")
                || path.contains("mansion")) {
            return StructureArchetype.ANCIENT_SANCTUM;
        }
        return StructureArchetype.NONE;
    }

    public static StructureArchetype classifyBlockSignature(int villageBlocks, int mineshaftBlocks, int sanctumBlocks) {
        int best = Math.max(villageBlocks, Math.max(mineshaftBlocks, sanctumBlocks));
        if (best < 2) {
            return StructureArchetype.NONE;
        }
        if (sanctumBlocks == best) {
            return StructureArchetype.ANCIENT_SANCTUM;
        }
        if (villageBlocks == best) {
            return StructureArchetype.VILLAGE;
        }
        return StructureArchetype.MINESHAFT;
    }

    public static AssimilationStage stageForProgress(float progress) {
        if (progress >= HIJACKED_THRESHOLD) {
            return AssimilationStage.HIJACKED;
        }
        if (progress >= PARASITIZED_THRESHOLD) {
            return AssimilationStage.PARASITIZED;
        }
        return AssimilationStage.DORMANT;
    }

    public static float computeAdvanceDelta(
            StructureArchetype archetype, boolean protectedByPylon, boolean cauterized, float sporeSaturation) {
        if (archetype == null || archetype == StructureArchetype.NONE || protectedByPylon || cauterized) {
            return 0.0F;
        }
        return 6.0F + Math.min(4.0F, Math.max(0.0F, sporeSaturation) * 0.04F);
    }

    public static double computeThreatMultiplier(StructureArchetype archetype, float progress) {
        if (archetype != StructureArchetype.VILLAGE) {
            return 1.0D;
        }
        return switch (stageForProgress(progress)) {
            case HIJACKED -> 1.20D;
            case PARASITIZED -> 1.10D;
            case DORMANT -> 1.0D;
        };
    }

    public static int computeNodeChargeBonus(StructureArchetype archetype, float progress) {
        if (archetype != StructureArchetype.MINESHAFT) {
            return 0;
        }
        return switch (stageForProgress(progress)) {
            case HIJACKED -> 3;
            case PARASITIZED -> 1;
            case DORMANT -> 0;
        };
    }

    public static double computeSanctumMagicPulse(StructureArchetype archetype, float progress) {
        if (archetype != StructureArchetype.ANCIENT_SANCTUM) {
            return 0.0D;
        }
        return switch (stageForProgress(progress)) {
            case HIJACKED -> 4.0D;
            case PARASITIZED -> 1.5D;
            case DORMANT -> 0.0D;
        };
    }

    public static PurificationOutcome evaluatePurification(StructureArchetype archetype, float progress) {
        if (archetype == null || archetype == StructureArchetype.NONE || progress < PARASITIZED_THRESHOLD) {
            return PurificationOutcome.none(archetype == null ? StructureArchetype.NONE : archetype);
        }
        float clamped = Math.min(MAX_PROGRESS, progress);
        return switch (archetype) {
            case VILLAGE -> new PurificationOutcome(
                    true, archetype, clamped, 4.5D, 0.0D, 50.0F, DEFAULT_CAUTERIZE_TICKS, 2, 0);
            case MINESHAFT -> new PurificationOutcome(
                    true, archetype, clamped, 3.0D, 0.0D, 45.0F, DEFAULT_CAUTERIZE_TICKS, 2, 1);
            case ANCIENT_SANCTUM -> new PurificationOutcome(
                    true, archetype, clamped, 3.5D, 18.0D, 55.0F, SANCTUM_CAUTERIZE_TICKS, 1, 0);
            case NONE -> PurificationOutcome.none(StructureArchetype.NONE);
        };
    }
}
