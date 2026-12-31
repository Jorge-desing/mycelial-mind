package com.alex.mycelialmind.hive;

import java.util.Set;

/**
 * Pure deterministic tactical policy turning non-boss ELITE ornaments into reactive biomechanical organs.
 *
 * <p>All state reads come from {@code MycelialMob}'s already-synced telemetry
 * ({@link EvolutionRank#ELITE}, {@code isDesynced()}, adaptation exposure window, frenzy, phalanx).
 * No new network packets are required.</p>
 */
public final class EliteOrganPolicy {
    public enum EliteOrganArchetype {
        NONE,
        VANGUARD_CREST,
        SYNAPTIC_RESONATOR,
        BROOD_VENT,
        PREDATOR_SAIL
    }

    public static final float VANGUARD_ACTIVE_DAMAGE_SCALE = 0.88F;
    public static final float VANGUARD_DISRUPTED_DAMAGE_SCALE = 1.15F;
    public static final float PREDATOR_ACTIVE_MELEE_MULT = 1.14F;
    public static final float PREDATOR_DISRUPTED_MELEE_MULT = 0.88F;
    public static final int SYNAPTIC_RELAY_INTERVAL_TICKS = 40;
    public static final int BROOD_VENT_INTERVAL_TICKS = 80;
    public static final float BROOD_VENT_HEAL_AMOUNT = 1.0F;

    private static final Set<String> VANGUARD_CREST_IDS = Set.of("chitin_brute", "colony_warden", "root_keeper");
    private static final Set<String> SYNAPTIC_RESONATOR_IDS =
            Set.of("synapse_weaver", "spore_architect", "synaptic_mimic", "mycelial_chimera");
    private static final Set<String> BROOD_VENT_IDS =
            Set.of("goliath_carrier", "pyro_shroom", "sporeling", "acid_spitter");
    private static final Set<String> PREDATOR_SAIL_IDS = Set.of("mycelial_stalker", "burrower", "leech_parasite");

    private EliteOrganPolicy() {}

    public static EliteOrganArchetype resolveArchetype(String entityPath) {
        if (entityPath == null || entityPath.isEmpty()) {
            return EliteOrganArchetype.NONE;
        }
        if (VANGUARD_CREST_IDS.contains(entityPath)) {
            return EliteOrganArchetype.VANGUARD_CREST;
        }
        if (SYNAPTIC_RESONATOR_IDS.contains(entityPath)) {
            return EliteOrganArchetype.SYNAPTIC_RESONATOR;
        }
        if (BROOD_VENT_IDS.contains(entityPath)) {
            return EliteOrganArchetype.BROOD_VENT;
        }
        if (PREDATOR_SAIL_IDS.contains(entityPath)) {
            return EliteOrganArchetype.PREDATOR_SAIL;
        }
        return EliteOrganArchetype.NONE;
    }

    public static boolean isOrganActive(
            EvolutionRank rank, EliteOrganArchetype archetype, boolean desynced, boolean adaptationExposed) {
        return rank == EvolutionRank.ELITE
                && archetype != null
                && archetype != EliteOrganArchetype.NONE
                && !desynced
                && !adaptationExposed;
    }

    public static boolean isOrganDisrupted(
            EvolutionRank rank, EliteOrganArchetype archetype, boolean desynced, boolean adaptationExposed) {
        return rank == EvolutionRank.ELITE
                && archetype != null
                && archetype != EliteOrganArchetype.NONE
                && (desynced || adaptationExposed);
    }

    public static float incomingDamageScale(
            EvolutionRank rank, EliteOrganArchetype archetype, boolean desynced, boolean adaptationExposed) {
        if (rank != EvolutionRank.ELITE || archetype != EliteOrganArchetype.VANGUARD_CREST) {
            return 1.0F;
        }
        return (desynced || adaptationExposed) ? VANGUARD_DISRUPTED_DAMAGE_SCALE : VANGUARD_ACTIVE_DAMAGE_SCALE;
    }

    public static float meleeDamageMultiplier(
            EvolutionRank rank, EliteOrganArchetype archetype, boolean desynced, boolean adaptationExposed) {
        if (rank != EvolutionRank.ELITE || archetype != EliteOrganArchetype.PREDATOR_SAIL) {
            return 1.0F;
        }
        return (desynced || adaptationExposed) ? PREDATOR_DISRUPTED_MELEE_MULT : PREDATOR_ACTIVE_MELEE_MULT;
    }

    public static boolean shouldEmitSynapticRelayPulse(
            EvolutionRank rank,
            EliteOrganArchetype archetype,
            boolean desynced,
            boolean adaptationExposed,
            long tickCount) {
        return archetype == EliteOrganArchetype.SYNAPTIC_RESONATOR
                && isOrganActive(rank, archetype, desynced, adaptationExposed)
                && Math.floorMod(tickCount, SYNAPTIC_RELAY_INTERVAL_TICKS) == 0;
    }

    public static float broodVentHealAmount(
            EvolutionRank rank,
            EliteOrganArchetype archetype,
            boolean desynced,
            boolean adaptationExposed,
            long tickCount) {
        return archetype == EliteOrganArchetype.BROOD_VENT
                        && isOrganActive(rank, archetype, desynced, adaptationExposed)
                        && Math.floorMod(tickCount, BROOD_VENT_INTERVAL_TICKS) == 0
                ? BROOD_VENT_HEAL_AMOUNT
                : 0.0F;
    }
}
