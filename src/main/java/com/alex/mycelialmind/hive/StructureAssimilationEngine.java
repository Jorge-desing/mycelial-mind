package com.alex.mycelialmind.hive;

import java.util.Locale;

/**
 * Pure, server/client-safe rule engine for Functional Structure Assimilation.
 * Classifies vanilla structure archetypes, evaluates assimilation stages, computes
 * functional hijacking modifiers, passive decay, comparator telemetry, and tiered
 * Purification/Cauterization counter-rewards.
 */
public final class StructureAssimilationEngine {
    public static final float PARASITIZED_THRESHOLD = 40.0F;
    public static final float HIJACKED_THRESHOLD = 70.0F;
    public static final float MAX_PROGRESS = 100.0F;
    public static final long DEFAULT_CAUTERIZE_TICKS = 6000L;
    public static final long SANCTUM_CAUTERIZE_TICKS = 9000L;
    public static final long DECAY_INTERVAL_TICKS = 1200L;
    public static final float DECAY_PER_INTERVAL = 2.0F;
    public static final float MAX_ADVANCE_DELTA = 15.0F;
    public static final float MAX_LINKED_NODE_BONUS = 3.0F;
    public static final float LINKED_NODE_BONUS_STEP = 0.75F;
    public static final float MAX_TRAUMA_DAMPING = 0.65F;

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

    public static float clampProgress(float progress) {
        if (!Float.isFinite(progress) || progress <= 0.0F) {
            return 0.0F;
        }
        return Math.min(MAX_PROGRESS, progress);
    }

    private static float sanitizeNonNegative(float value) {
        if (!Float.isFinite(value) || value <= 0.0F) {
            return 0.0F;
        }
        return value;
    }

    public static StructureArchetype classifyStructureId(String structureId) {
        if (structureId == null || structureId.isBlank()) {
            return StructureArchetype.NONE;
        }
        String lower = structureId.toLowerCase(Locale.ROOT);
        int colon = lower.indexOf(':');
        String path = colon >= 0 ? lower.substring(colon + 1) : lower;
        if (path.contains("village") || path.contains("pillager_outpost") || path.contains("igloo")) {
            return StructureArchetype.VILLAGE;
        }
        if (path.contains("mineshaft") || path.contains("trail_ruins")) {
            return StructureArchetype.MINESHAFT;
        }
        if (path.contains("stronghold")
                || path.contains("ancient_city")
                || path.contains("trial_chambers")
                || path.contains("desert_pyramid")
                || path.contains("jungle_pyramid")
                || path.contains("monument")
                || path.contains("mansion")
                || path.contains("swamp_hut")
                || path.contains("ruined_portal")
                || path.contains("fortress")
                || path.contains("bastion")
                || path.contains("end_city")) {
            return StructureArchetype.ANCIENT_SANCTUM;
        }
        return StructureArchetype.NONE;
    }

    public static StructureArchetype classifyBlockSignature(int villageBlocks, int mineshaftBlocks, int sanctumBlocks) {
        int village = Math.max(0, villageBlocks);
        int mineshaft = Math.max(0, mineshaftBlocks);
        int sanctum = Math.max(0, sanctumBlocks);
        int best = Math.max(village, Math.max(mineshaft, sanctum));
        if (best < 2) {
            return StructureArchetype.NONE;
        }
        if (sanctum == best) {
            return StructureArchetype.ANCIENT_SANCTUM;
        }
        if (village == best) {
            return StructureArchetype.VILLAGE;
        }
        return StructureArchetype.MINESHAFT;
    }

    public static AssimilationStage stageForProgress(float progress) {
        float clamped = clampProgress(progress);
        if (clamped >= HIJACKED_THRESHOLD) {
            return AssimilationStage.HIJACKED;
        }
        if (clamped >= PARASITIZED_THRESHOLD) {
            return AssimilationStage.PARASITIZED;
        }
        return AssimilationStage.DORMANT;
    }

    public static float computeAdvanceDelta(
            StructureArchetype archetype, boolean protectedByPylon, boolean cauterized, float sporeSaturation) {
        return computeAdvanceDelta(
                archetype, protectedByPylon, cauterized, sporeSaturation, 0.0F, HiveProgressionTier.AWAKENED, false, 0);
    }

    public static float computeAdvanceDelta(
            StructureArchetype archetype,
            boolean protectedByPylon,
            boolean cauterized,
            float sporeSaturation,
            float purificationTrauma,
            HiveProgressionTier progressionTier,
            boolean inRemission,
            int linkedHostileNodes) {
        if (archetype == null
                || archetype == StructureArchetype.NONE
                || protectedByPylon
                || cauterized
                || inRemission) {
            return 0.0F;
        }
        float base = 6.0F + Math.min(4.0F, sanitizeNonNegative(sporeSaturation) * 0.04F);
        float networkBonus = Math.min(MAX_LINKED_NODE_BONUS, Math.max(0, linkedHostileNodes) * LINKED_NODE_BONUS_STEP);
        float tierMult = tierAdvanceMultiplier(progressionTier);
        float traumaDamping = 1.0F - Math.min(MAX_TRAUMA_DAMPING, sanitizeNonNegative(purificationTrauma) * 0.0065F);
        return Math.min(MAX_ADVANCE_DELTA, Math.max(0.0F, (base + networkBonus) * tierMult * traumaDamping));
    }

    private static float tierAdvanceMultiplier(HiveProgressionTier progressionTier) {
        if (progressionTier == null) {
            return 1.00F;
        }
        return switch (progressionTier) {
            case DORMANT -> 0.80F;
            case AWAKENED -> 1.00F;
            case ADAPTIVE -> 1.15F;
            case OVERMIND -> 1.30F;
        };
    }

    public static float computePassiveDecay(
            float currentProgress, long elapsedTicks, boolean hasActiveHostileNode, boolean cauterized) {
        float clamped = clampProgress(currentProgress);
        if (clamped <= 0.0F) {
            return 0.0F;
        }
        if (cauterized) {
            return clamped;
        }
        if (hasActiveHostileNode || elapsedTicks < DECAY_INTERVAL_TICKS) {
            return 0.0F;
        }
        long intervals = elapsedTicks / DECAY_INTERVAL_TICKS;
        return Math.min(clamped, intervals * DECAY_PER_INTERVAL);
    }

    public static int computeComparatorSignal(StructureArchetype archetype, float progress, boolean cauterized) {
        if (archetype == null || archetype == StructureArchetype.NONE || cauterized) {
            return 0;
        }
        float clamped = clampProgress(progress);
        if (clamped <= 0.0F) {
            return 0;
        }
        return Math.max(1, Math.min(15, (int) Math.ceil((clamped / MAX_PROGRESS) * 15.0F)));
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
        float clamped = clampProgress(progress);
        if (archetype == null || archetype == StructureArchetype.NONE || clamped < PARASITIZED_THRESHOLD) {
            return PurificationOutcome.none(archetype == null ? StructureArchetype.NONE : archetype);
        }
        boolean hijacked = stageForProgress(clamped) == AssimilationStage.HIJACKED;
        return switch (archetype) {
            case VILLAGE -> hijacked
                    ? new PurificationOutcome(true, archetype, clamped, 5.5D, 0.0D, 60.0F, 7200L, 3, 1)
                    : new PurificationOutcome(
                            true, archetype, clamped, 3.5D, 0.0D, 50.0F, DEFAULT_CAUTERIZE_TICKS, 2, 0);
            case MINESHAFT -> hijacked
                    ? new PurificationOutcome(true, archetype, clamped, 4.0D, 0.0D, 55.0F, 7200L, 3, 2)
                    : new PurificationOutcome(
                            true, archetype, clamped, 2.5D, 0.0D, 50.0F, DEFAULT_CAUTERIZE_TICKS, 2, 1);
            case ANCIENT_SANCTUM -> hijacked
                    ? new PurificationOutcome(true, archetype, clamped, 4.5D, 24.0D, 60.0F, 10800L, 2, 1)
                    : new PurificationOutcome(
                            true, archetype, clamped, 3.0D, 14.0D, 50.0F, SANCTUM_CAUTERIZE_TICKS, 1, 0);
            case NONE -> PurificationOutcome.none(StructureArchetype.NONE);
        };
    }
}
