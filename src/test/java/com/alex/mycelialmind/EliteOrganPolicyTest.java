package com.alex.mycelialmind;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.alex.mycelialmind.hive.EliteOrganPolicy;
import com.alex.mycelialmind.hive.EliteOrganPolicy.EliteOrganArchetype;
import com.alex.mycelialmind.hive.EvolutionRank;
import org.junit.jupiter.api.Test;

class EliteOrganPolicyTest {
    @Test
    void resolvesArchetypesForAllEliteSpeciesAndNoneForUnknown() {
        assertEquals(EliteOrganArchetype.VANGUARD_CREST, EliteOrganPolicy.resolveArchetype("chitin_brute"));
        assertEquals(EliteOrganArchetype.VANGUARD_CREST, EliteOrganPolicy.resolveArchetype("colony_warden"));
        assertEquals(EliteOrganArchetype.VANGUARD_CREST, EliteOrganPolicy.resolveArchetype("root_keeper"));
        assertEquals(EliteOrganArchetype.SYNAPTIC_RESONATOR, EliteOrganPolicy.resolveArchetype("synapse_weaver"));
        assertEquals(EliteOrganArchetype.SYNAPTIC_RESONATOR, EliteOrganPolicy.resolveArchetype("spore_architect"));
        assertEquals(EliteOrganArchetype.BROOD_VENT, EliteOrganPolicy.resolveArchetype("goliath_carrier"));
        assertEquals(EliteOrganArchetype.BROOD_VENT, EliteOrganPolicy.resolveArchetype("sporeling"));
        assertEquals(EliteOrganArchetype.PREDATOR_SAIL, EliteOrganPolicy.resolveArchetype("mycelial_stalker"));
        assertEquals(EliteOrganArchetype.PREDATOR_SAIL, EliteOrganPolicy.resolveArchetype("burrower"));
        assertEquals(EliteOrganArchetype.NONE, EliteOrganPolicy.resolveArchetype("spore_behemoth"));
        assertEquals(EliteOrganArchetype.NONE, EliteOrganPolicy.resolveArchetype(""));
        assertEquals(EliteOrganArchetype.NONE, EliteOrganPolicy.resolveArchetype(null));
    }

    @Test
    void vanguardCrestMitigatesWhenActiveAndBecomesVulnerableWhenDisrupted() {
        assertEquals(
                1.0F,
                EliteOrganPolicy.incomingDamageScale(
                        EvolutionRank.BASE, EliteOrganArchetype.VANGUARD_CREST, false, false),
                1e-5F);
        assertEquals(
                EliteOrganPolicy.VANGUARD_ACTIVE_DAMAGE_SCALE,
                EliteOrganPolicy.incomingDamageScale(
                        EvolutionRank.ELITE, EliteOrganArchetype.VANGUARD_CREST, false, false),
                1e-5F);
        assertEquals(
                EliteOrganPolicy.VANGUARD_DISRUPTED_DAMAGE_SCALE,
                EliteOrganPolicy.incomingDamageScale(
                        EvolutionRank.ELITE, EliteOrganArchetype.VANGUARD_CREST, true, false),
                1e-5F);
        assertEquals(
                EliteOrganPolicy.VANGUARD_DISRUPTED_DAMAGE_SCALE,
                EliteOrganPolicy.incomingDamageScale(
                        EvolutionRank.ELITE, EliteOrganArchetype.VANGUARD_CREST, false, true),
                1e-5F);
    }

    @Test
    void predatorSailScalesMeleeDamageOnlyForElite() {
        assertEquals(
                1.0F,
                EliteOrganPolicy.meleeDamageMultiplier(
                        EvolutionRank.MUTATED, EliteOrganArchetype.PREDATOR_SAIL, false, false),
                1e-5F);
        assertEquals(
                EliteOrganPolicy.PREDATOR_ACTIVE_MELEE_MULT,
                EliteOrganPolicy.meleeDamageMultiplier(
                        EvolutionRank.ELITE, EliteOrganArchetype.PREDATOR_SAIL, false, false),
                1e-5F);
        assertEquals(
                EliteOrganPolicy.PREDATOR_DISRUPTED_MELEE_MULT,
                EliteOrganPolicy.meleeDamageMultiplier(
                        EvolutionRank.ELITE, EliteOrganArchetype.PREDATOR_SAIL, true, false),
                1e-5F);
    }

    @Test
    void synapticResonatorAndBroodVentRespectCadenceAndDisruption() {
        assertTrue(EliteOrganPolicy.shouldEmitSynapticRelayPulse(
                EvolutionRank.ELITE, EliteOrganArchetype.SYNAPTIC_RESONATOR, false, false, 0));
        assertFalse(EliteOrganPolicy.shouldEmitSynapticRelayPulse(
                EvolutionRank.ELITE, EliteOrganArchetype.SYNAPTIC_RESONATOR, false, false, 20));
        assertTrue(EliteOrganPolicy.shouldEmitSynapticRelayPulse(
                EvolutionRank.ELITE, EliteOrganArchetype.SYNAPTIC_RESONATOR, false, false, 40));
        assertFalse(EliteOrganPolicy.shouldEmitSynapticRelayPulse(
                EvolutionRank.ELITE, EliteOrganArchetype.SYNAPTIC_RESONATOR, true, false, 40));

        assertEquals(
                EliteOrganPolicy.BROOD_VENT_HEAL_AMOUNT,
                EliteOrganPolicy.broodVentHealAmount(
                        EvolutionRank.ELITE, EliteOrganArchetype.BROOD_VENT, false, false, 80),
                1e-5F);
        assertEquals(
                0.0F,
                EliteOrganPolicy.broodVentHealAmount(
                        EvolutionRank.ELITE, EliteOrganArchetype.BROOD_VENT, false, false, 40),
                1e-5F);
        assertEquals(
                0.0F,
                EliteOrganPolicy.broodVentHealAmount(
                        EvolutionRank.ELITE, EliteOrganArchetype.BROOD_VENT, false, true, 80),
                1e-5F);

        assertTrue(EliteOrganPolicy.isOrganDisrupted(EvolutionRank.ELITE, EliteOrganArchetype.BROOD_VENT, true, false));
        assertFalse(EliteOrganPolicy.isOrganActive(EvolutionRank.ELITE, EliteOrganArchetype.BROOD_VENT, true, false));
    }
}
