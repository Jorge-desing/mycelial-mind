package com.alex.mycelialmind;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.alex.mycelialmind.hive.PostMatriarchExpeditionRules;
import com.alex.mycelialmind.hive.StimulusType;
import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PostMatriarchExpeditionRulesTest {
    @Test
    void dominantStimulusSelectsStableFloraPalette() {
        assertEquals(
                PostMatriarchExpeditionRules.BASE_PALETTE, PostMatriarchExpeditionRules.paletteForStimuli(Map.of()));

        Map<StimulusType, Double> scores = new EnumMap<>(StimulusType.class);
        scores.put(StimulusType.PROJECTILE, 25.0);
        scores.put(StimulusType.FIRE, 40.0);
        assertEquals(PostMatriarchExpeditionRules.FIRE_PALETTE, PostMatriarchExpeditionRules.paletteForStimuli(scores));

        scores.put(StimulusType.MAGIC, 40.0);
        assertEquals(
                PostMatriarchExpeditionRules.FIRE_PALETTE,
                PostMatriarchExpeditionRules.paletteForStimuli(scores),
                "Tied scores keep the first StimulusType order for a repeatable color.");
    }

    @Test
    void routePulsesRequirePylonClearAreaAndCooldown() {
        assertFalse(PostMatriarchExpeditionRules.canStartNextRoutePulse(false, 0, 0, 0L, 0L));
        assertFalse(PostMatriarchExpeditionRules.canStartNextRoutePulse(true, 1, 0, 0L, 0L));
        assertTrue(PostMatriarchExpeditionRules.canStartNextRoutePulse(true, 0, 0, 0L, 0L));
        assertFalse(PostMatriarchExpeditionRules.canStartNextRoutePulse(true, 0, 1, 99L, 0L));
        assertTrue(PostMatriarchExpeditionRules.canStartNextRoutePulse(
                true, 0, 1, PostMatriarchExpeditionRules.ROUTE_PULSE_COOLDOWN_TICKS, 0L));
        assertFalse(PostMatriarchExpeditionRules.canStartNextRoutePulse(
                true, 0, PostMatriarchExpeditionRules.REQUIRED_ROUTE_PULSES, 1000L, 0L));
        assertFalse(PostMatriarchExpeditionRules.routeIsComplete(3, 1));
        assertTrue(PostMatriarchExpeditionRules.routeIsComplete(3, 0));
    }

    @Test
    void gardenCompletesAfterThreeLinkedFloraFoci() {
        assertFalse(PostMatriarchExpeditionRules.gardenIsComplete(2));
        assertTrue(PostMatriarchExpeditionRules.gardenIsComplete(3));
        assertTrue(PostMatriarchExpeditionRules.gardenIsComplete(4));
    }

    @Test
    void epigeneticPulseAndGardenRulesRespectBoundsAndAntiCheese() {
        assertEquals(1, PostMatriarchExpeditionRules.computePulseExtraAttackers(1, false, true));
        assertEquals(2, PostMatriarchExpeditionRules.computePulseExtraAttackers(1, true, true));
        assertEquals(
                PostMatriarchExpeditionRules.MAX_TOTAL_EXTRA_ATTACKERS,
                PostMatriarchExpeditionRules.computePulseExtraAttackers(5, true, true));

        assertEquals(0.18D, PostMatriarchExpeditionRules.computePulsePromotionChance(0.30D, true, false), 1.0E-6);
        assertEquals(0.40D, PostMatriarchExpeditionRules.computePulsePromotionChance(0.30D, false, true), 1.0E-6);
        assertEquals(0.0D, PostMatriarchExpeditionRules.computePulsePromotionChance(0.05D, true, false), 1.0E-6);
        assertEquals(0.95D, PostMatriarchExpeditionRules.computePulsePromotionChance(0.92D, false, true), 1.0E-6);
        assertEquals(0.0D, PostMatriarchExpeditionRules.computePulsePromotionChance(Double.NaN, false, false), 1.0E-6);

        assertEquals(
                PostMatriarchExpeditionRules.MAX_EPIGENETIC_COUNTER_TARGETS,
                PostMatriarchExpeditionRules.computeEpigeneticCounterTargetCap(true));
        assertEquals(0, PostMatriarchExpeditionRules.computeEpigeneticCounterTargetCap(false));

        assertEquals(0.0D, PostMatriarchExpeditionRules.computeGardenHomeostasisRelief(0.0F), 1.0E-6);
        assertEquals(0.0D, PostMatriarchExpeditionRules.computeGardenHomeostasisRelief(0.9F), 1.0E-6);
        assertEquals(0.0D, PostMatriarchExpeditionRules.computeGardenHomeostasisRelief(Float.NaN), 1.0E-6);
        assertEquals(
                PostMatriarchExpeditionRules.GARDEN_FOCUS_HOMEOSTASIS_CALM,
                PostMatriarchExpeditionRules.computeGardenHomeostasisRelief(4.5F),
                1.0E-6);
    }

    @Test
    void synapseCounterMeasuresTriadAndStabilityEnforceAntiCheese() {
        // SYNAPSE anti-cheese: Peaceful or FakePlayer rejected; valid stages 0..2 accepted up to 3 samples
        assertFalse(PostMatriarchExpeditionRules.canRecordSynapseSample(true, false, 0, true));
        assertFalse(PostMatriarchExpeditionRules.canRecordSynapseSample(false, true, 0, true));
        assertFalse(PostMatriarchExpeditionRules.canRecordSynapseSample(false, false, 3, true));
        assertTrue(PostMatriarchExpeditionRules.canRecordSynapseSample(false, false, 1, true));
        assertFalse(PostMatriarchExpeditionRules.synapseIsComplete(3, 1));
        assertTrue(PostMatriarchExpeditionRules.synapseIsComplete(3, 0));

        // Adaptive countermeasures: choice & bounded cooldown/cap
        assertEquals(
                PostMatriarchExpeditionRules.ExpeditionCounterMeasure.PYLON_SIPHON,
                PostMatriarchExpeditionRules.selectAdaptiveCounterMeasure(true, true, true, 0));
        assertEquals(
                PostMatriarchExpeditionRules.ExpeditionCounterMeasure.OVERPRESSURE_VEIN,
                PostMatriarchExpeditionRules.selectAdaptiveCounterMeasure(false, true, false, 1));
        assertEquals(
                PostMatriarchExpeditionRules.ExpeditionCounterMeasure.SYNAPTIC_INTERFERENCE,
                PostMatriarchExpeditionRules.selectAdaptiveCounterMeasure(true, true, true, 2));
        assertTrue(PostMatriarchExpeditionRules.canTriggerCounterMeasure(0, 10L, 0L));
        assertFalse(PostMatriarchExpeditionRules.canTriggerCounterMeasure(1, 100L, 0L));
        assertTrue(PostMatriarchExpeditionRules.canTriggerCounterMeasure(
                1, PostMatriarchExpeditionRules.COUNTER_MEASURE_COOLDOWN_TICKS, 0L));
        assertFalse(PostMatriarchExpeditionRules.canTriggerCounterMeasure(
                PostMatriarchExpeditionRules.MAX_COUNTER_MEASURES_PER_EXPEDITION, 1000L, 0L));

        // Resonant Triad requires all 3 outcomes, >= 50 stability, and >= 32m separation pairwise
        var stacked = java.util.List.of(
                new PostMatriarchExpeditionRules.EnclaveSnapshot(1, 0, 0, 100),
                new PostMatriarchExpeditionRules.EnclaveSnapshot(2, 10, 0, 100),
                new PostMatriarchExpeditionRules.EnclaveSnapshot(3, 40, 0, 100));
        assertFalse(PostMatriarchExpeditionRules.hasResonantTriad(stacked));

        var lowStability = java.util.List.of(
                new PostMatriarchExpeditionRules.EnclaveSnapshot(1, 0, 0, 100),
                new PostMatriarchExpeditionRules.EnclaveSnapshot(2, 40, 0, 40),
                new PostMatriarchExpeditionRules.EnclaveSnapshot(3, 0, 40, 100));
        assertFalse(PostMatriarchExpeditionRules.hasResonantTriad(lowStability));

        var validTriad = java.util.List.of(
                new PostMatriarchExpeditionRules.EnclaveSnapshot(1, 0, 0, 80),
                new PostMatriarchExpeditionRules.EnclaveSnapshot(2, 32, 0, 70),
                new PostMatriarchExpeditionRules.EnclaveSnapshot(3, 0, 32, 50));
        assertTrue(PostMatriarchExpeditionRules.hasResonantTriad(validTriad));

        // Enclave stability & SYNAPSE stimulus decay bonus
        assertEquals(-4, PostMatriarchExpeditionRules.computeEnclaveStabilityDelta(true, false, false));
        assertEquals(5, PostMatriarchExpeditionRules.computeEnclaveStabilityDelta(false, true, true));
        assertEquals(7, PostMatriarchExpeditionRules.computeEnclaveStabilityDelta(false, true, true, true));
        assertEquals(
                PostMatriarchExpeditionRules.SYNAPSE_STIMULUS_DECAY_BONUS,
                PostMatriarchExpeditionRules.computeSynapseStimulusDecayBonus(1),
                1.0E-6);
        assertEquals(0.0D, PostMatriarchExpeditionRules.computeSynapseStimulusDecayBonus(0), 1.0E-6);
    }

    @Test
    void corridorsDirectivesAndLiveSiegeRulesEnforceAntiCheese() {
        var net = java.util.List.of(
                new PostMatriarchExpeditionRules.EnclaveSnapshot(1, 0, 0, 80),
                new PostMatriarchExpeditionRules.EnclaveSnapshot(2, 48, 0, 50),
                new PostMatriarchExpeditionRules.EnclaveSnapshot(3, 24, 0, 90),
                new PostMatriarchExpeditionRules.EnclaveSnapshot(3, 96, 0, 35),
                new PostMatriarchExpeditionRules.EnclaveSnapshot(2, 350, 0, 95));
        var links = PostMatriarchExpeditionRules.computeActiveCorridors(net);
        assertEquals(1, links.size());
        assertEquals(0, links.get(0).indexA());
        assertEquals(1, links.get(0).indexB());
        assertEquals(48, links.get(0).distanceBlocks());
        assertFalse(PostMatriarchExpeditionRules.hasStrongCorridorNeighbor(net, 0));
        assertTrue(PostMatriarchExpeditionRules.hasStrongCorridorNeighbor(net, 1));

        assertTrue(PostMatriarchExpeditionRules.canSelectDirective(true, 0, false, 0, 0));
        assertFalse(PostMatriarchExpeditionRules.canSelectDirective(false, 0, false, 0, 0));
        assertFalse(PostMatriarchExpeditionRules.canSelectDirective(true, 1, false, 0, 0));
        assertFalse(PostMatriarchExpeditionRules.canSelectDirective(true, 0, true, 0, 0));
        assertFalse(PostMatriarchExpeditionRules.canSelectDirective(true, 0, false, 1, 0));
        assertFalse(PostMatriarchExpeditionRules.canSelectDirective(true, 0, false, 0, 1));

        assertEquals(
                160L,
                PostMatriarchExpeditionRules.computeEffectiveCounterMeasureCooldownTicks(
                        PostMatriarchExpeditionRules.ExpeditionDirective.NONE));
        assertEquals(
                112L,
                PostMatriarchExpeditionRules.computeEffectiveCounterMeasureCooldownTicks(
                        PostMatriarchExpeditionRules.ExpeditionDirective.THERMAL_SILENCE));
        assertEquals(
                120L,
                PostMatriarchExpeditionRules.computeEffectiveCounterMeasureCooldownTicks(
                        PostMatriarchExpeditionRules.ExpeditionDirective.EPIGENETIC_OVERDRIVE));
        assertTrue(PostMatriarchExpeditionRules.canTriggerCounterMeasure(
                1, 112L, 0L, PostMatriarchExpeditionRules.ExpeditionDirective.THERMAL_SILENCE));

        assertTrue(PostMatriarchExpeditionRules.isTidalExtractionWithinWindow(1000L, 7000L));
        assertFalse(PostMatriarchExpeditionRules.isTidalExtractionWithinWindow(1000L, 7001L));

        assertFalse(PostMatriarchExpeditionRules.canStartEnclaveSiege(true, false, 5000L, 0L, 0L, 20, false, false));
        assertFalse(PostMatriarchExpeditionRules.canStartEnclaveSiege(false, true, 5000L, 0L, 0L, 20, false, false));
        assertFalse(
                PostMatriarchExpeditionRules.canStartEnclaveSiege(false, false, 3000L, 0L, 4000L, 20, false, false));
        assertFalse(
                PostMatriarchExpeditionRules.canStartEnclaveSiege(false, false, 2000L, 1000L, 0L, 20, false, false));
        assertTrue(PostMatriarchExpeditionRules.canStartEnclaveSiege(false, false, 5000L, 1000L, 0L, 45, false, false));
        assertTrue(PostMatriarchExpeditionRules.canStartEnclaveSiege(false, false, 5000L, 1000L, 0L, 90, true, true));
    }

    @Test
    void interdimensionalHazardsAndResonantAnchorsEnforceBounds() {
        assertEquals(
                PostMatriarchExpeditionRules.ExpeditionDimensionHazard.CORE_HOMEOSTASIS,
                PostMatriarchExpeditionRules.ExpeditionDimensionHazard.fromDimensionId("mycelialmind:deep_mycelium"));
        assertEquals(
                PostMatriarchExpeditionRules.ExpeditionDimensionHazard.BREACH_CONTAGION,
                PostMatriarchExpeditionRules.ExpeditionDimensionHazard.fromDimensionId("minecraft:overworld"));
        assertEquals(
                PostMatriarchExpeditionRules.ExpeditionDimensionHazard.THERMAL_CORROSION,
                PostMatriarchExpeditionRules.ExpeditionDimensionHazard.fromDimensionId("minecraft:the_nether"));
        assertEquals(
                PostMatriarchExpeditionRules.ExpeditionDimensionHazard.VOID_DESYNC,
                PostMatriarchExpeditionRules.ExpeditionDimensionHazard.fromDimensionId("minecraft:the_end"));
        assertEquals(null, PostMatriarchExpeditionRules.ExpeditionDimensionHazard.fromDimensionId("custom:unknown"));

        assertEquals(
                128L,
                PostMatriarchExpeditionRules.computeEffectiveCounterMeasureCooldownTicks(
                        PostMatriarchExpeditionRules.ExpeditionDirective.NONE,
                        PostMatriarchExpeditionRules.ExpeditionDimensionHazard.THERMAL_CORROSION));
        assertEquals(
                90L,
                PostMatriarchExpeditionRules.computeEffectiveCounterMeasureCooldownTicks(
                        PostMatriarchExpeditionRules.ExpeditionDirective.THERMAL_SILENCE,
                        PostMatriarchExpeditionRules.ExpeditionDimensionHazard.THERMAL_CORROSION));

        assertEquals(
                PostMatriarchExpeditionRules.ExpeditionCounterMeasure.SYNAPTIC_INTERFERENCE,
                PostMatriarchExpeditionRules.selectAdaptiveCounterMeasure(
                        true, true, true, 0, PostMatriarchExpeditionRules.ExpeditionDimensionHazard.VOID_DESYNC));
        assertEquals(
                PostMatriarchExpeditionRules.ExpeditionCounterMeasure.OVERPRESSURE_VEIN,
                PostMatriarchExpeditionRules.selectAdaptiveCounterMeasure(
                        false,
                        false,
                        false,
                        0,
                        PostMatriarchExpeditionRules.ExpeditionDimensionHazard.THERMAL_CORROSION));

        assertEquals(
                -6,
                PostMatriarchExpeditionRules.computeEnclaveStabilityDelta(
                        true,
                        false,
                        false,
                        false,
                        PostMatriarchExpeditionRules.ExpeditionDimensionHazard.THERMAL_CORROSION));
        assertEquals(
                5,
                PostMatriarchExpeditionRules.computeEnclaveStabilityDelta(
                        false,
                        true,
                        true,
                        false,
                        PostMatriarchExpeditionRules.ExpeditionDimensionHazard.THERMAL_CORROSION));
        assertEquals(
                0.30D,
                PostMatriarchExpeditionRules.computeSiegePromotionChance(
                        0.15D, PostMatriarchExpeditionRules.ExpeditionDimensionHazard.VOID_DESYNC),
                1.0E-6);
        assertEquals(
                0.95D,
                PostMatriarchExpeditionRules.computeSiegePromotionChance(
                        0.90D, PostMatriarchExpeditionRules.ExpeditionDimensionHazard.VOID_DESYNC),
                1.0E-6);
        assertEquals(
                1.20D,
                PostMatriarchExpeditionRules.computeColonyRewardScale(
                        PostMatriarchExpeditionRules.ExpeditionDimensionHazard.THERMAL_CORROSION),
                1.0E-6);

        int oneDim = PostMatriarchExpeditionRules.ExpeditionDimensionHazard.CORE_HOMEOSTASIS.anchorBit();
        int twoDims = oneDim | PostMatriarchExpeditionRules.ExpeditionDimensionHazard.THERMAL_CORROSION.anchorBit();
        int fourDims = PostMatriarchExpeditionRules.ALL_ANCHOR_MASK;
        assertEquals(1, PostMatriarchExpeditionRules.countAnchoredDimensions(oneDim));
        assertFalse(PostMatriarchExpeditionRules.hasInterdimensionalAnchor(oneDim));
        assertEquals(0, PostMatriarchExpeditionRules.computeInterdimensionalAnchorSynthesisBonus(oneDim));
        assertEquals(0.0D, PostMatriarchExpeditionRules.computeInterdimensionalDecayBonus(oneDim), 1.0E-6);

        assertTrue(PostMatriarchExpeditionRules.hasInterdimensionalAnchor(twoDims));
        assertEquals(30, PostMatriarchExpeditionRules.computeInterdimensionalAnchorSynthesisBonus(twoDims));
        assertEquals(90, PostMatriarchExpeditionRules.computeInterdimensionalAnchorSynthesisBonus(fourDims));
        assertEquals(0.30D, PostMatriarchExpeditionRules.computeInterdimensionalDecayBonus(fourDims), 1.0E-6);
        assertEquals(
                PostMatriarchExpeditionRules.DIMENSION_SPECIALIZED_DECAY_BONUS,
                PostMatriarchExpeditionRules.computeDimensionalStimulusDamping(twoDims, StimulusType.FIRE),
                1.0E-6);
        assertEquals(
                0.0D,
                PostMatriarchExpeditionRules.computeDimensionalStimulusDamping(twoDims, StimulusType.MAGIC),
                1.0E-6);
        assertEquals(
                PostMatriarchExpeditionRules.DIMENSION_SPECIALIZED_DECAY_BONUS,
                PostMatriarchExpeditionRules.computeDimensionalStimulusDamping(fourDims, StimulusType.MAGIC),
                1.0E-6);
    }

    @Test
    void ecosystemSynergyEngineCoversSapDiplomacyMutagensLootAndPacing() {
        // Sap infusion cooldown boundaries
        assertTrue(com.alex.mycelialmind.hive.EcosystemSynergyEngine.canApplyInfusion(0L, 100L, 1200L));
        assertFalse(com.alex.mycelialmind.hive.EcosystemSynergyEngine.canApplyInfusion(1000L, 2199L, 1200L));
        assertTrue(com.alex.mycelialmind.hive.EcosystemSynergyEngine.canApplyInfusion(1000L, 2200L, 1200L));

        // Strain diplomacy siege mediation & dual-hostile high-risk reward
        var alliedBoth = com.alex.mycelialmind.hive.EcosystemSynergyEngine.computeDiplomacySiegeModifiers(60, 80);
        assertEquals(-0.16D, alliedBoth.elitePromotionDelta(), 1.0E-6);
        assertEquals(8, alliedBoth.repelStabilityBonus());
        assertFalse(alliedBoth.hostileLootBonus());

        var hostileBoth = com.alex.mycelialmind.hive.EcosystemSynergyEngine.computeDiplomacySiegeModifiers(-50, -40);
        assertEquals(0.16D, hostileBoth.elitePromotionDelta(), 1.0E-6);
        assertEquals(0, hostileBoth.repelStabilityBonus());
        assertTrue(hostileBoth.hostileLootBonus());

        // Asymmetric Mutagen dilemmas across dimensional hazards
        int pyroMask = com.alex.mycelialmind.hive.EcosystemSynergyEngine.computeMutagenBit(
                com.alex.mycelialmind.symbiosis.SymbioticMutagen.PYRO_GLAND);
        var pyroNether = com.alex.mycelialmind.hive.EcosystemSynergyEngine.computeMutagenExpeditionModifiers(
                pyroMask, PostMatriarchExpeditionRules.ExpeditionDimensionHazard.THERMAL_CORROSION);
        var pyroEnd = com.alex.mycelialmind.hive.EcosystemSynergyEngine.computeMutagenExpeditionModifiers(
                pyroMask, PostMatriarchExpeditionRules.ExpeditionDimensionHazard.VOID_DESYNC);
        assertEquals(-0.06D, pyroNether.elitePromotionDelta(), 1.0E-6);
        assertEquals(4, pyroNether.repelStabilityBonus());
        assertEquals(0.06D, pyroEnd.elitePromotionDelta(), 1.0E-6);

        int arcaneMask = com.alex.mycelialmind.hive.EcosystemSynergyEngine.computeMutagenBit(
                com.alex.mycelialmind.symbiosis.SymbioticMutagen.ARCANE_SYNAPSE);
        var arcaneEnd = com.alex.mycelialmind.hive.EcosystemSynergyEngine.computeMutagenExpeditionModifiers(
                arcaneMask, PostMatriarchExpeditionRules.ExpeditionDimensionHazard.VOID_DESYNC);
        assertEquals(-0.06D, arcaneEnd.elitePromotionDelta(), 1.0E-6);
        assertEquals(3.0D, arcaneEnd.completionThreatCalm(), 1.0E-6);

        // Contextual loot tiers & Act 1 milestone-25 promotion cap
        assertEquals(
                com.alex.mycelialmind.hive.EcosystemSynergyEngine.DimensionalRewardTier.NETHER_RESIN,
                com.alex.mycelialmind.hive.EcosystemSynergyEngine.rewardTierForHazard(
                        PostMatriarchExpeditionRules.ExpeditionDimensionHazard.THERMAL_CORROSION));
        assertEquals(1, com.alex.mycelialmind.hive.EcosystemSynergyEngine.computeContextualLootCount(false, false));
        assertEquals(2, com.alex.mycelialmind.hive.EcosystemSynergyEngine.computeContextualLootCount(true, true));
        assertEquals(
                com.alex.mycelialmind.hive.EcosystemSynergyEngine.ACT1_FIRST_WAVE_PROMO_CAP,
                com.alex.mycelialmind.hive.EcosystemSynergyEngine.calibrateWavePromotionChance(0.45D, 25, false),
                1.0E-6);
        assertEquals(
                0.45D,
                com.alex.mycelialmind.hive.EcosystemSynergyEngine.calibrateWavePromotionChance(0.45D, 25, true),
                1.0E-6);
        assertEquals(
                0.45D,
                com.alex.mycelialmind.hive.EcosystemSynergyEngine.calibrateWavePromotionChance(0.45D, 75, false),
                1.0E-6);
        assertEquals(
                com.alex.mycelialmind.hive.EcosystemSynergyEngine.ACT2_SECOND_WAVE_PROMO_CAP,
                com.alex.mycelialmind.hive.EcosystemSynergyEngine.calibrateWavePromotionChance(0.45D, 50, false),
                1.0E-6);
        assertEquals(
                com.alex.mycelialmind.hive.EcosystemSynergyEngine.ACT2_SECOND_WAVE_PROMO_CAP,
                com.alex.mycelialmind.hive.EcosystemSynergyEngine.calibrateWavePromotionChance(0.65D, 50, false, false),
                1.0E-6);
        assertEquals(
                0.65D,
                com.alex.mycelialmind.hive.EcosystemSynergyEngine.calibrateWavePromotionChance(0.65D, 50, false, true),
                1.0E-6);

        // Wave-2 field synergies: Deception backlash, Dialect siege desync cooldown, and Tactical Boss loot
        var decCalm = com.alex.mycelialmind.hive.EcosystemSynergyEngine.computeDeceptionSiegeModifiers(true, 30.0D);
        var decBacklash = com.alex.mycelialmind.hive.EcosystemSynergyEngine.computeDeceptionSiegeModifiers(true, 60.0D);
        assertEquals(-0.08D, decCalm.elitePromotionDelta(), 1.0E-6);
        assertEquals(60, decCalm.initialDesyncTicks());
        assertFalse(decCalm.triggersCognitiveBacklash());
        assertTrue(decBacklash.triggersCognitiveBacklash());

        assertFalse(com.alex.mycelialmind.hive.EcosystemSynergyEngine.canDisruptSiegeByDialect(true, 0L, 1000L));
        assertFalse(com.alex.mycelialmind.hive.EcosystemSynergyEngine.canDisruptSiegeByDialect(false, 1000L, 1599L));
        assertTrue(com.alex.mycelialmind.hive.EcosystemSynergyEngine.canDisruptSiegeByDialect(false, 1000L, 1600L));

        assertTrue(com.alex.mycelialmind.hive.EcosystemSynergyEngine.shouldGrantBehemothTacticalBonus(
                true, false, true, false));
        assertFalse(com.alex.mycelialmind.hive.EcosystemSynergyEngine.shouldGrantBehemothTacticalBonus(
                false, false, true, true));
        assertFalse(com.alex.mycelialmind.hive.EcosystemSynergyEngine.shouldGrantBehemothTacticalBonus(
                true, true, true, true));
        assertTrue(com.alex.mycelialmind.hive.EcosystemSynergyEngine.shouldGrantRootKeeperPurifiedBonus(
                true, false, false, true));
        assertFalse(com.alex.mycelialmind.hive.EcosystemSynergyEngine.shouldGrantRootKeeperPurifiedBonus(
                true, false, false, false));
    }
}
