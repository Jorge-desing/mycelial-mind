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

    public record EnclaveSnapshot(int outcomeId, int x, int z, int stability) {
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
        if (triggeredCount < 0 || triggeredCount >= MAX_COUNTER_MEASURES_PER_EXPEDITION) {
            return false;
        }
        return triggeredCount == 0 || gameTime - lastTriggerGameTime >= COUNTER_MEASURE_COOLDOWN_TICKS;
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

    public static double computeSynapseStimulusDecayBonus(int stableSynapseEnclaves) {
        return stableSynapseEnclaves > 0 ? SYNAPSE_STIMULUS_DECAY_BONUS : 0.0D;
    }
}
