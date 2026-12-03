package com.alex.mycelialmind.hive;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Pure rules used by post-Matriarch expeditions. */
public final class PostMatriarchExpeditionRules {
    public static final int BASE_PALETTE = 0;
    public static final int MELEE_PALETTE = 1;
    public static final int PROJECTILE_PALETTE = 2;
    public static final int FIRE_PALETTE = 3;
    public static final int EXPLOSION_PALETTE = 4;
    public static final int MAGIC_PALETTE = 5;
    public static final int REQUIRED_ROUTE_PULSES = 3;
    public static final int REQUIRED_GARDEN_FOCI = 3;
    public static final int REQUIRED_SYNAPSE_SAMPLES = 3;
    public static final long ROUTE_PULSE_COOLDOWN_TICKS = 100L;
    public static final long COUNTER_MEASURE_COOLDOWN_TICKS = 160L;
    public static final int MAX_COUNTER_MEASURES_PER_EXPEDITION = 3;
    public static final int MIN_TRIAD_ENCLAVE_SEPARATION_BLOCKS = 32;
    public static final long MIN_TRIAD_ENCLAVE_SEPARATION_SQ =
            (long) MIN_TRIAD_ENCLAVE_SEPARATION_BLOCKS * MIN_TRIAD_ENCLAVE_SEPARATION_BLOCKS;
    public static final int MIN_TRIAD_ENCLAVE_STABILITY = 50;
    public static final int ENCLAVE_MAX_STABILITY = 100;
    public static final double SYNAPSE_STIMULUS_DECAY_BONUS = 0.25D;
    public static final int TRIAD_CYCLE_SYNTHESIS_BONUS = 60;
    public static final int COUNTER_MEASURE_SYNTHESIS_BONUS = 15;
    public static final double EPIGENETIC_COUNTER_PROMOTION_REDUCTION = 0.12D;
    public static final double EPIGENETIC_OVERPRESSURE_PROMOTION_BONUS = 0.10D;
    public static final int MAX_EPIGENETIC_COUNTER_TARGETS = 2;
    public static final int MAX_TOTAL_EXTRA_ATTACKERS = 3;
    public static final float EPIGENETIC_PULSE_TRAUMA_COST = 6.0F;
    public static final float GARDEN_FOCUS_SPORE_DRAIN = 8.0F;
    public static final float GARDEN_FOCUS_MIN_REAL_DRAIN = 1.0F;
    public static final double GARDEN_FOCUS_HOMEOSTASIS_CALM = 4.0D;
    public static final float EPIGENETIC_ROUTE_COMPLETE_TRAUMA = 18.0F;
    public static final float EPIGENETIC_GARDEN_COMPLETE_SPORE_DRAIN = 15.0F;
    public static final double EPIGENETIC_GARDEN_COMPLETE_HOMEOSTASIS_CALM = 6.0D;
    public static final int PYLON_SIPHON_DRAIN = 6;
    public static final float OVERPRESSURE_VEIN_SPORE_DELTA = 12.0F;
    public static final float OVERPRESSURE_COUNTER_TRAUMA = 6.0F;
    public static final int CORRIDOR_MIN_DISTANCE_BLOCKS = 32;
    public static final long CORRIDOR_MIN_DISTANCE_SQ =
            (long) CORRIDOR_MIN_DISTANCE_BLOCKS * CORRIDOR_MIN_DISTANCE_BLOCKS;
    public static final int CORRIDOR_MAX_DISTANCE_BLOCKS = 256;
    public static final long CORRIDOR_MAX_DISTANCE_SQ =
            (long) CORRIDOR_MAX_DISTANCE_BLOCKS * CORRIDOR_MAX_DISTANCE_BLOCKS;
    public static final int CORRIDOR_MIN_ENDPOINT_STABILITY = 40;
    public static final int CORRIDOR_STRONG_NEIGHBOR_STABILITY = 70;
    public static final int CORRIDOR_STABILITY_SHARE_BONUS = 2;
    public static final int CORRIDOR_CYCLE_SYNTHESIS_BONUS = 15;
    public static final int SIEGE_TRIGGER_STABILITY_THRESHOLD = 45;
    public static final long SIEGE_COOLDOWN_TICKS = 2400L;
    public static final long SIEGE_IMMUNITY_TICKS = 3600L;
    public static final long SIEGE_MAX_DURATION_TICKS = 2400L;
    public static final int SIEGE_REPEL_STABILITY_BONUS = 20;
    public static final int SIEGE_REPEL_NEIGHBOR_BONUS = 6;
    public static final int SIEGE_TIMEOUT_STABILITY_PENALTY = -18;
    public static final int SIEGE_SYNTHESIS_BONUS = 20;
    public static final long TIDAL_EXTRACTION_WINDOW_TICKS = 6000L;
    public static final double THERMAL_SILENCE_COOLDOWN_SCALE = 0.70D;
    public static final double EPIGENETIC_OVERDRIVE_COOLDOWN_SCALE = 0.75D;
    public static final int DIRECTIVE_CYCLE_SYNTHESIS_BONUS = 25;
    public static final int THERMAL_SILENCE_STABILITY_BONUS = 15;
    public static final float EPIGENETIC_OVERDRIVE_SPORE_SURGE = 10.0F;
    public static final float EPIGENETIC_OVERDRIVE_TRAUMA_REWARD = 10.0F;
    public static final double EPIGENETIC_OVERDRIVE_THREAT_RELIEF = 6.0D;
    public static final int ANCHOR_MIN_ENCLAVE_STABILITY = 50;
    public static final int ALL_ANCHOR_MASK = 0b1111;
    public static final int NETHER_THERMAL_STABILITY_PENALTY = -2;
    public static final double NETHER_COUNTER_MEASURE_COOLDOWN_SCALE = 0.80D;
    public static final long MIN_COUNTER_MEASURE_COOLDOWN_TICKS = 80L;
    public static final double NETHER_COLONY_REWARD_MULTIPLIER = 1.20D;
    public static final double END_SIEGE_ELITE_PROMOTION_BONUS = 0.15D;
    public static final int INTERDIMENSIONAL_ANCHOR_SYNTHESIS_STEP = 30;
    public static final double ANCHOR_STIMULUS_DECAY_PER_EXTRA_DIM = 0.10D;
    public static final double DIMENSION_SPECIALIZED_DECAY_BONUS = 0.15D;

    public enum ExpeditionDimensionHazard {
        CORE_HOMEOSTASIS(0, "core_homeostasis", 1 << 0),
        BREACH_CONTAGION(1, "breach_contagion", 1 << 1),
        THERMAL_CORROSION(2, "thermal_corrosion", 1 << 2),
        VOID_DESYNC(3, "void_desync", 1 << 3);

        private final int id;
        private final String key;
        private final int anchorBit;

        ExpeditionDimensionHazard(int id, String key, int anchorBit) {
            this.id = id;
            this.key = key;
            this.anchorBit = anchorBit;
        }

        public int id() {
            return id;
        }

        public String key() {
            return key;
        }

        public int anchorBit() {
            return anchorBit;
        }

        public static ExpeditionDimensionHazard byId(int id) {
            for (ExpeditionDimensionHazard value : values()) {
                if (value.id == id) {
                    return value;
                }
            }
            return CORE_HOMEOSTASIS;
        }

        public static ExpeditionDimensionHazard fromDimensionId(String raw) {
            if (raw == null || raw.isBlank()) {
                return null;
            }
            return switch (raw.strip().toLowerCase(java.util.Locale.ROOT)) {
                case "deep_mycelium", "mycelialmind:deep_mycelium" -> CORE_HOMEOSTASIS;
                case "overworld", "minecraft:overworld" -> BREACH_CONTAGION;
                case "the_nether", "minecraft:the_nether" -> THERMAL_CORROSION;
                case "the_end", "minecraft:the_end" -> VOID_DESYNC;
                default -> null;
            };
        }
    }

    public enum ExpeditionCounterMeasure {
        NONE(0, "none"),
        PYLON_SIPHON(1, "pylon_siphon"),
        SYNAPTIC_INTERFERENCE(2, "synaptic_interference"),
        OVERPRESSURE_VEIN(3, "overpressure_vein");

        private final int id;
        private final String key;

        ExpeditionCounterMeasure(int id, String key) {
            this.id = id;
            this.key = key;
        }

        public int id() {
            return id;
        }

        public String key() {
            return key;
        }

        public static ExpeditionCounterMeasure byId(int id) {
            for (ExpeditionCounterMeasure value : values()) {
                if (value.id == id) {
                    return value;
                }
            }
            return NONE;
        }
    }

    public enum ExpeditionDirective {
        NONE(0, "none"),
        THERMAL_SILENCE(1, "thermal_silence"),
        TIDAL_EXTRACTION(2, "tidal_extraction"),
        EPIGENETIC_OVERDRIVE(3, "epigenetic_overdrive");

        private final int id;
        private final String key;

        ExpeditionDirective(int id, String key) {
            this.id = id;
            this.key = key;
        }

        public int id() {
            return id;
        }

        public String key() {
            return key;
        }

        public static ExpeditionDirective byId(int id) {
            for (ExpeditionDirective value : values()) {
                if (value.id == id) {
                    return value;
                }
            }
            return NONE;
        }

        public static ExpeditionDirective byKey(String raw) {
            if (raw == null || raw.isBlank()) {
                return null;
            }
            String normalized = raw.strip().toLowerCase(java.util.Locale.ROOT);
            for (ExpeditionDirective value : values()) {
                if (value.key.equals(normalized)) {
                    return value;
                }
            }
            return null;
        }
    }

    public record EnclaveSnapshot(int outcomeId, int x, int z, int stability) {
    }

    public record CorridorLink(int indexA, int indexB, int outcomeA, int outcomeB, int distanceBlocks) {
    }

    private PostMatriarchExpeditionRules() {
    }

    /** The original Matriarch flag is the migration path for worlds created before expeditions existed. */
    public static boolean isUnlocked(HiveMindSavedData hive) {
        return hive != null && hive.isMatriarchDefeated();
    }

    public static int paletteForStimuli(Map<StimulusType, Double> scores) {
        StimulusType dominant = dominantStimulus(scores);
        if (dominant == null) {
            return BASE_PALETTE;
        }
        return switch (dominant) {
            case MELEE -> MELEE_PALETTE;
            case PROJECTILE -> PROJECTILE_PALETTE;
            case FIRE -> FIRE_PALETTE;
            case EXPLOSION -> EXPLOSION_PALETTE;
            case MAGIC -> MAGIC_PALETTE;
        };
    }

    public static StimulusType dominantStimulus(Map<StimulusType, Double> scores) {
        StimulusType dominant = null;
        double highestScore = 0.0;
        for (StimulusType type : StimulusType.values()) {
            double score = scores.getOrDefault(type, 0.0);
            if (Double.isFinite(score) && score > highestScore) {
                dominant = type;
                highestScore = score;
            }
        }
        return dominant;
    }

    public static boolean canStartNextRoutePulse(
            boolean hasActivePylon,
            int nearbyHostiles,
            int pulsesCompleted,
            long gameTime,
            long lastPulseGameTime
    ) {
        return hasActivePylon
                && Math.max(0, nearbyHostiles) == 0
                && pulsesCompleted < REQUIRED_ROUTE_PULSES
                && (pulsesCompleted == 0 || gameTime - lastPulseGameTime >= ROUTE_PULSE_COOLDOWN_TICKS);
    }

    public static boolean routeIsComplete(int pulsesCompleted, int nearbyHostiles) {
        return pulsesCompleted >= REQUIRED_ROUTE_PULSES && Math.max(0, nearbyHostiles) == 0;
    }

    public static boolean gardenIsComplete(int linkedFocusCount) {
        return linkedFocusCount >= REQUIRED_GARDEN_FOCI;
    }

    /**
     * Bounds extra pulse attackers when Cycle pressure coincides with hyper-saturated soil under HYPHAL_OVERLOAD.
     */
    public static int computePulseExtraAttackers(
            int cycleExtraAttackers,
            boolean hyperSaturated,
            boolean hyphalOverloadActive
    ) {
        int base = Math.max(0, cycleExtraAttackers);
        int epigeneticBonus = (hyperSaturated && hyphalOverloadActive) ? 1 : 0;
        return Math.min(MAX_TOTAL_EXTRA_ATTACKERS, base + epigeneticBonus);
    }

    /**
     * Adjusts pulse wave elite promotion chance from local chunk epigenetics, clamped strictly inside [0.0, 0.95].
     */
    public static double computePulsePromotionChance(
            double baseChance,
            boolean cauterizedScar,
            boolean hyperSaturated
    ) {
        double raw = Double.isFinite(baseChance) ? baseChance : 0.0D;
        if (cauterizedScar && !hyperSaturated) {
            raw -= EPIGENETIC_COUNTER_PROMOTION_REDUCTION;
        } else if (hyperSaturated && !cauterizedScar) {
            raw += EPIGENETIC_OVERPRESSURE_PROMOTION_BONUS;
        }
        return Math.max(0.0D, Math.min(0.95D, raw));
    }

    /**
     * Maximum number of newly spawned pulse attackers exposed by a cauterized epigenetic scar.
     */
    public static int computeEpigeneticCounterTargetCap(boolean cauterizedScar) {
        return cauterizedScar ? MAX_EPIGENETIC_COUNTER_TARGETS : 0;
    }

    /**
     * Grants homeostasis stress relief only when a Garden focus actually metabolizes real chunk spore saturation.
     */
    public static double computeGardenHomeostasisRelief(float actualSporeDrained) {
        return (Float.isFinite(actualSporeDrained) && actualSporeDrained >= GARDEN_FOCUS_MIN_REAL_DRAIN)
                ? GARDEN_FOCUS_HOMEOSTASIS_CALM
                : 0.0D;
    }

    public static ExpeditionCounterMeasure selectAdaptiveCounterMeasure(
            boolean bastionDominant,
            boolean hyperSaturated,
            boolean hasActivePylon,
            int phaseIndex
    ) {
        return selectAdaptiveCounterMeasure(
                bastionDominant, hyperSaturated, hasActivePylon, phaseIndex, ExpeditionDimensionHazard.CORE_HOMEOSTASIS);
    }

    public static ExpeditionCounterMeasure selectAdaptiveCounterMeasure(
            boolean bastionDominant,
            boolean hyperSaturated,
            boolean hasActivePylon,
            int phaseIndex,
            ExpeditionDimensionHazard hazard
    ) {
        if (hazard == ExpeditionDimensionHazard.VOID_DESYNC) {
            return (Math.max(0, phaseIndex) % 3 == 2 && hasActivePylon)
                    ? ExpeditionCounterMeasure.PYLON_SIPHON
                    : ExpeditionCounterMeasure.SYNAPTIC_INTERFERENCE;
        }
        if (hazard == ExpeditionDimensionHazard.THERMAL_CORROSION && (!bastionDominant || !hasActivePylon)) {
            return ExpeditionCounterMeasure.OVERPRESSURE_VEIN;
        }
        ExpeditionCounterMeasure primary = (bastionDominant && hasActivePylon)
                ? ExpeditionCounterMeasure.PYLON_SIPHON
                : hyperSaturated
                ? ExpeditionCounterMeasure.OVERPRESSURE_VEIN
                : ExpeditionCounterMeasure.SYNAPTIC_INTERFERENCE;
        if (Math.max(0, phaseIndex) % 3 == 2 && primary != ExpeditionCounterMeasure.SYNAPTIC_INTERFERENCE) {
            return ExpeditionCounterMeasure.SYNAPTIC_INTERFERENCE;
        }
        return primary;
    }

    public static boolean canTriggerCounterMeasure(int triggeredCount, long gameTime, long lastTriggerGameTime) {
        return canTriggerCounterMeasure(
                triggeredCount, gameTime, lastTriggerGameTime, ExpeditionDirective.NONE, ExpeditionDimensionHazard.CORE_HOMEOSTASIS);
    }

    public static long computeEffectiveCounterMeasureCooldownTicks(ExpeditionDirective directive) {
        return computeEffectiveCounterMeasureCooldownTicks(directive, ExpeditionDimensionHazard.CORE_HOMEOSTASIS);
    }

    public static long computeEffectiveCounterMeasureCooldownTicks(
            ExpeditionDirective directive,
            ExpeditionDimensionHazard hazard
    ) {
        double raw = COUNTER_MEASURE_COOLDOWN_TICKS;
        if (directive == ExpeditionDirective.THERMAL_SILENCE) {
            raw *= THERMAL_SILENCE_COOLDOWN_SCALE;
        } else if (directive == ExpeditionDirective.EPIGENETIC_OVERDRIVE) {
            raw *= EPIGENETIC_OVERDRIVE_COOLDOWN_SCALE;
        }
        if (hazard == ExpeditionDimensionHazard.THERMAL_CORROSION) {
            raw *= NETHER_COUNTER_MEASURE_COOLDOWN_SCALE;
        }
        return Math.max(MIN_COUNTER_MEASURE_COOLDOWN_TICKS, Math.round(raw));
    }

    public static boolean canTriggerCounterMeasure(
            int triggeredCount,
            long gameTime,
            long lastTriggerGameTime,
            ExpeditionDirective directive
    ) {
        return canTriggerCounterMeasure(
                triggeredCount, gameTime, lastTriggerGameTime, directive, ExpeditionDimensionHazard.CORE_HOMEOSTASIS);
    }

    public static boolean canTriggerCounterMeasure(
            int triggeredCount,
            long gameTime,
            long lastTriggerGameTime,
            ExpeditionDirective directive,
            ExpeditionDimensionHazard hazard
    ) {
        if (triggeredCount < 0 || triggeredCount >= MAX_COUNTER_MEASURES_PER_EXPEDITION) {
            return false;
        }
        long cooldown = computeEffectiveCounterMeasureCooldownTicks(directive, hazard);
        return triggeredCount == 0 || gameTime - lastTriggerGameTime >= cooldown;
    }

    public static boolean canSelectDirective(
            boolean hasActiveExpedition,
            int pulsesCompleted,
            boolean pulseInProgress,
            int linkedFloraCount,
            int synapseSamples
    ) {
        return hasActiveExpedition
                && pulsesCompleted <= 0
                && !pulseInProgress
                && linkedFloraCount <= 0
                && synapseSamples <= 0;
    }

    public static boolean isTidalExtractionWithinWindow(long startedGameTime, long completedGameTime) {
        return completedGameTime >= startedGameTime
                && (completedGameTime - startedGameTime) <= TIDAL_EXTRACTION_WINDOW_TICKS;
    }

    public static List<CorridorLink> computeActiveCorridors(List<EnclaveSnapshot> enclaves) {
        if (enclaves == null || enclaves.size() < 2) {
            return List.of();
        }
        List<CorridorLink> links = new ArrayList<>();
        for (int i = 0; i < enclaves.size(); i++) {
            EnclaveSnapshot a = enclaves.get(i);
            if (a == null || a.stability() < CORRIDOR_MIN_ENDPOINT_STABILITY) {
                continue;
            }
            for (int j = i + 1; j < enclaves.size(); j++) {
                EnclaveSnapshot b = enclaves.get(j);
                if (b == null || b.stability() < CORRIDOR_MIN_ENDPOINT_STABILITY) {
                    continue;
                }
                long distSq = distSq2D(a, b);
                if (distSq >= CORRIDOR_MIN_DISTANCE_SQ && distSq <= CORRIDOR_MAX_DISTANCE_SQ) {
                    int distBlocks = (int) Math.round(Math.sqrt(distSq));
                    links.add(new CorridorLink(i, j, a.outcomeId(), b.outcomeId(), distBlocks));
                }
            }
        }
        return List.copyOf(links);
    }

    public static int countActiveCorridors(List<EnclaveSnapshot> enclaves) {
        return computeActiveCorridors(enclaves).size();
    }

    public static int countCorridorsForIndex(List<EnclaveSnapshot> enclaves, int index) {
        if (enclaves == null || index < 0 || index >= enclaves.size()) {
            return 0;
        }
        int count = 0;
        for (CorridorLink link : computeActiveCorridors(enclaves)) {
            if (link.indexA() == index || link.indexB() == index) {
                count++;
            }
        }
        return count;
    }

    public static boolean hasStrongCorridorNeighbor(List<EnclaveSnapshot> enclaves, int index) {
        if (enclaves == null || index < 0 || index >= enclaves.size()) {
            return false;
        }
        for (CorridorLink link : computeActiveCorridors(enclaves)) {
            int neighborIdx = -1;
            if (link.indexA() == index) {
                neighborIdx = link.indexB();
            } else if (link.indexB() == index) {
                neighborIdx = link.indexA();
            }
            if (neighborIdx >= 0) {
                EnclaveSnapshot neighbor = enclaves.get(neighborIdx);
                if (neighbor != null && neighbor.stability() >= CORRIDOR_STRONG_NEIGHBOR_STABILITY) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean canStartEnclaveSiege(
            boolean peaceful,
            boolean hasActiveSiege,
            long now,
            long lastSiegeEndGameTime,
            long immunityUntilGameTime,
            int enclaveStability,
            boolean underFungalTide,
            boolean triadActive
    ) {
        if (peaceful || hasActiveSiege || now < immunityUntilGameTime) {
            return false;
        }
        if (lastSiegeEndGameTime > 0L && now - lastSiegeEndGameTime < SIEGE_COOLDOWN_TICKS) {
            return false;
        }
        return enclaveStability <= SIEGE_TRIGGER_STABILITY_THRESHOLD || (underFungalTide && triadActive);
    }

    public static boolean canRecordSynapseSample(
            boolean peacefulDifficulty,
            boolean fakePlayer,
            int currentSamples,
            boolean validStage
    ) {
        return !peacefulDifficulty
                && !fakePlayer
                && validStage
                && currentSamples >= 0
                && currentSamples < REQUIRED_SYNAPSE_SAMPLES;
    }

    public static boolean synapseIsComplete(int samplesCollected, int nearbyHostiles) {
        return samplesCollected >= REQUIRED_SYNAPSE_SAMPLES && Math.max(0, nearbyHostiles) == 0;
    }

    public static boolean hasResonantTriad(List<EnclaveSnapshot> enclaves) {
        if (enclaves == null || enclaves.size() < 3) {
            return false;
        }
        List<EnclaveSnapshot> routes = new ArrayList<>();
        List<EnclaveSnapshot> gardens = new ArrayList<>();
        List<EnclaveSnapshot> synapses = new ArrayList<>();
        for (EnclaveSnapshot snap : enclaves) {
            if (snap == null || snap.stability() < MIN_TRIAD_ENCLAVE_STABILITY) {
                continue;
            }
            switch (snap.outcomeId()) {
                case 1 -> routes.add(snap);
                case 2 -> gardens.add(snap);
                case 3 -> synapses.add(snap);
                default -> {
                }
            }
        }
        for (EnclaveSnapshot r : routes) {
            for (EnclaveSnapshot g : gardens) {
                if (distSq2D(r, g) < MIN_TRIAD_ENCLAVE_SEPARATION_SQ) {
                    continue;
                }
                for (EnclaveSnapshot s : synapses) {
                    if (distSq2D(r, s) >= MIN_TRIAD_ENCLAVE_SEPARATION_SQ
                            && distSq2D(g, s) >= MIN_TRIAD_ENCLAVE_SEPARATION_SQ) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static long distSq2D(EnclaveSnapshot a, EnclaveSnapshot b) {
        long dx = (long) a.x() - b.x();
        long dz = (long) a.z() - b.z();
        return dx * dx + dz * dz;
    }

    public static int computeEnclaveStabilityDelta(
            boolean underFungalTide,
            boolean pylonProtected,
            boolean colonyPatrolled
    ) {
        if (underFungalTide) {
            if (pylonProtected && colonyPatrolled) {
                return 1;
            }
            if (pylonProtected || colonyPatrolled) {
                return -1;
            }
            return -4;
        }
        if (pylonProtected && colonyPatrolled) {
            return 5;
        }
        if (pylonProtected || colonyPatrolled) {
            return 2;
        }
        return 0;
    }

    public static int computeEnclaveStabilityDelta(
            boolean underFungalTide,
            boolean pylonProtected,
            boolean colonyPatrolled,
            boolean strongCorridorNeighbor
    ) {
        return computeEnclaveStabilityDelta(
                underFungalTide, pylonProtected, colonyPatrolled, strongCorridorNeighbor, ExpeditionDimensionHazard.CORE_HOMEOSTASIS);
    }

    public static int computeEnclaveStabilityDelta(
            boolean underFungalTide,
            boolean pylonProtected,
            boolean colonyPatrolled,
            boolean strongCorridorNeighbor,
            ExpeditionDimensionHazard hazard
    ) {
        int base = computeEnclaveStabilityDelta(underFungalTide, pylonProtected, colonyPatrolled);
        int corridor = strongCorridorNeighbor ? base + CORRIDOR_STABILITY_SHARE_BONUS : base;
        if (hazard == ExpeditionDimensionHazard.THERMAL_CORROSION && !pylonProtected && !colonyPatrolled) {
            return corridor + NETHER_THERMAL_STABILITY_PENALTY;
        }
        return corridor;
    }

    public static double computeSiegePromotionChance(double baseChance, ExpeditionDimensionHazard hazard) {
        double raw = Double.isFinite(baseChance) ? baseChance : 0.0D;
        if (hazard == ExpeditionDimensionHazard.VOID_DESYNC) {
            raw += END_SIEGE_ELITE_PROMOTION_BONUS;
        }
        return Math.max(0.0D, Math.min(0.95D, raw));
    }

    public static int countAnchoredDimensions(int anchorMask) {
        return Integer.bitCount(anchorMask & ALL_ANCHOR_MASK);
    }

    public static boolean hasInterdimensionalAnchor(int anchorMask) {
        return countAnchoredDimensions(anchorMask) >= 2;
    }

    public static int computeInterdimensionalAnchorSynthesisBonus(int anchorMask) {
        int count = countAnchoredDimensions(anchorMask);
        return count >= 2 ? (count - 1) * INTERDIMENSIONAL_ANCHOR_SYNTHESIS_STEP : 0;
    }

    public static double computeInterdimensionalDecayBonus(int anchorMask) {
        int count = countAnchoredDimensions(anchorMask);
        return count >= 2 ? (count - 1) * ANCHOR_STIMULUS_DECAY_PER_EXTRA_DIM : 0.0D;
    }

    public static double computeDimensionalStimulusDamping(int anchorMask, StimulusType stimulus) {
        if (stimulus == null) {
            return 0.0D;
        }
        if ((stimulus == StimulusType.FIRE || stimulus == StimulusType.EXPLOSION)
                && (anchorMask & ExpeditionDimensionHazard.THERMAL_CORROSION.anchorBit()) != 0) {
            return DIMENSION_SPECIALIZED_DECAY_BONUS;
        }
        if ((stimulus == StimulusType.MAGIC || stimulus == StimulusType.PROJECTILE)
                && (anchorMask & ExpeditionDimensionHazard.VOID_DESYNC.anchorBit()) != 0) {
            return DIMENSION_SPECIALIZED_DECAY_BONUS;
        }
        return 0.0D;
    }

    public static double computeColonyRewardScale(ExpeditionDimensionHazard hazard) {
        return hazard == ExpeditionDimensionHazard.THERMAL_CORROSION ? NETHER_COLONY_REWARD_MULTIPLIER : 1.0D;
    }

    public static double computeSynapseStimulusDecayBonus(int stableSynapseEnclaves) {
        return stableSynapseEnclaves > 0 ? SYNAPSE_STIMULUS_DECAY_BONUS : 0.0D;
    }
}
