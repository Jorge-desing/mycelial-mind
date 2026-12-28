package com.alex.mycelialmind;

import static org.junit.jupiter.api.Assertions.*;

import com.alex.mycelialmind.entity.ai.HiveAiBlackboard;
import com.alex.mycelialmind.entity.ai.HiveTacticalTree;
import com.alex.mycelialmind.entity.ai.HiveUtilityEvaluator;
import com.alex.mycelialmind.entity.ai.brain.btree.HiveBehaviorTree;
import com.alex.mycelialmind.hive.BossCombatArchitectureEngine;
import com.alex.mycelialmind.hive.EvolutionRank;
import com.alex.mycelialmind.hive.HiveBlackboard;
import com.alex.mycelialmind.hive.HiveCampaignDirector;
import com.alex.mycelialmind.hive.HiveCognitiveBandwidth;
import com.alex.mycelialmind.hive.HiveDoctrine;
import com.alex.mycelialmind.hive.HiveHabitProfile;
import com.alex.mycelialmind.hive.HiveInfluenceMap;
import com.alex.mycelialmind.hive.HivePredictiveCortex;
import com.alex.mycelialmind.hive.HiveSquadComposer;
import com.alex.mycelialmind.hive.PlayerHabit;
import com.alex.mycelialmind.hive.StimulusType;
import com.alex.mycelialmind.hive.SynapticCommandSystem;
import com.alex.mycelialmind.world.SynapticNetworkTopology;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class HiveAlgorithmsUnitTest {
    @Test
    void influenceMapPropagatesSamplesAndPrunesOnDecay() {
        HiveInfluenceMap map = new HiveInfluenceMap();
        BlockPos origin = new BlockPos(8, 64, 8);
        map.addInfluence(origin, 0.5F, 0.7F, 1.0F);

        var center = map.sample(origin);
        assertEquals(0.5F, center.control(), 0.01F);
        assertEquals(0.7F, center.threat(), 0.01F);
        assertEquals(1.0F, center.pheromone(), 0.01F);

        var east = map.sample(origin.offset(16, 0, 0));
        assertTrue(east.pheromone() > 0.3F);

        var grad = map.samplePheromoneGradient(origin.offset(-16, 0, 0));
        assertTrue(grad.x > 0.5D);

        for (int i = 0; i < 60; i++) {
            map.stepDecay(0.85F);
        }
        assertEquals(0, map.cellCount());
    }

    @Test
    void utilityResponseCurvesAreMonotonicAndBounded() {
        float low = HiveUtilityEvaluator.responseSigmoid(0.1F, 6.0F, 0.5F);
        float mid = HiveUtilityEvaluator.responseSigmoid(0.5F, 6.0F, 0.5F);
        float high = HiveUtilityEvaluator.responseSigmoid(0.9F, 6.0F, 0.5F);
        assertTrue(low < mid && mid < high);
        assertTrue(low < 0.2F && high > 0.8F);
        assertEquals(0.5F, mid, 0.01F);

        assertEquals(0.25F, HiveUtilityEvaluator.responseExponential(0.5F, 2.0F), 0.001F);
        assertEquals(0.0F, HiveUtilityEvaluator.responseExponential(-1.0F, 2.0F), 0.001F);
        assertEquals(1.0F, HiveUtilityEvaluator.responseExponential(2.0F, 2.0F), 0.001F);
    }

    @Test
    void influenceMapErodesControlAndClampsThreatPressure() {
        HiveInfluenceMap map = new HiveInfluenceMap();
        BlockPos dronePos = new BlockPos(24, 64, 24);
        map.addInfluence(dronePos, 0.80F, 0.0F, 0.0F);
        for (int i = 0; i < 6; i++) {
            map.addInfluence(dronePos, -0.30F, 0.35F, 0.0F);
        }
        var cell = map.sample(dronePos);
        assertEquals(0.0F, cell.control(), 0.001F);
        assertTrue(cell.threat() > 0.8F && cell.threat() <= 1.0F);
    }

    @Test
    void compensatedUtilityVetoesZeroAndAppliesHysteresisOnlyToPositiveScores() {
        assertEquals(0.0F, HiveUtilityEvaluator.compensate(0.0F, 3), 0.0001F);
        float raw = 0.8F * 0.8F * 0.8F;
        float compensated = HiveUtilityEvaluator.compensate(raw, 3);
        assertTrue(compensated > raw && compensated <= 1.0F);

        assertEquals(0.0F, HiveUtilityEvaluator.applyHysteresis(0.0F, true, 0.08F), 0.0001F);
        assertEquals(0.58F, HiveUtilityEvaluator.applyHysteresis(0.50F, true, 0.08F), 0.0001F);
        assertEquals(0.50F, HiveUtilityEvaluator.applyHysteresis(0.50F, false, 0.08F), 0.0001F);
    }

    @Test
    void behaviorTreeReactivePreemptionResetsAndPreservesCooldowns() {
        HiveAiBlackboard bb = new HiveAiBlackboard();
        HiveBehaviorTree<HiveAiBlackboard> tree = HiveTacticalTree.create(bb);

        bb.hasTarget = true;
        bb.distToTarget = 6.0F;
        bb.health01 = 0.90F;
        bb.hiveAlert01 = 0.80F;
        bb.gameTime = 100L;
        bb.chargeCooldownUntil = 500L;
        tree.step();

        assertTrue(bb.activeIntent == HiveAiBlackboard.TacticalIntent.FLANK
                || bb.activeIntent == HiveAiBlackboard.TacticalIntent.KITE);
        assertEquals(0.0F, HiveTacticalTree.scoreCharge(bb), 0.0001F);
        assertEquals(1, bb.runningTicks);

        // Losing target mid-action must preempt Combat branch and reset its running counter
        bb.hasTarget = false;
        bb.hasSharedTarget = true;
        tree.step();
        assertEquals(HiveAiBlackboard.TacticalIntent.PATROL, bb.activeIntent);
        assertTrue(bb.resetCount >= 1);
        assertEquals(500L, bb.chargeCooldownUntil);

        // Low health near a node must preempt Patrol into Regroup
        bb.health01 = 0.20F;
        bb.hasNearestNode = true;
        tree.step();
        assertEquals(HiveAiBlackboard.TacticalIntent.REGROUP, bb.activeIntent);
    }

    @Test
    void tacticalTreeKiteScoringHysteresisAndFungalTideModulation() {
        HiveAiBlackboard bb = new HiveAiBlackboard();
        HiveBehaviorTree<HiveAiBlackboard> tree = HiveTacticalTree.create(bb);

        bb.hasTarget = true;
        bb.isRangedOrKiter = true;
        bb.distToTarget = 3.0F;
        bb.health01 = 0.35F;
        bb.influenceThreat01 = 0.80F;
        bb.gameTime = 200L;
        tree.step();
        assertEquals(HiveAiBlackboard.TacticalIntent.KITE, bb.activeIntent);

        float kiteNormal = HiveTacticalTree.scoreKite(bb);
        float regroupNormal = HiveTacticalTree.scoreRegroup(bb);
        bb.fungalTideActive = true;
        float kiteTide = HiveTacticalTree.scoreKite(bb);
        float regroupTide = HiveTacticalTree.scoreRegroup(bb);
        assertTrue(kiteTide < kiteNormal);
        assertTrue(regroupTide < regroupNormal);

        // Cooldown must veto KITE and hysteresis must NOT revive it
        bb.kiteCooldownUntil = 500L;
        assertEquals(0.0F, HiveTacticalTree.scoreKite(bb), 0.0001F);

        // Hysteresis bonus lifts active CHARGE above equal raw score
        bb.activeIntent = HiveAiBlackboard.TacticalIntent.NONE;
        float chargeWithoutHysteresis = HiveTacticalTree.scoreCharge(bb);
        bb.activeIntent = HiveAiBlackboard.TacticalIntent.CHARGE;
        float chargeWithHysteresis = HiveTacticalTree.scoreCharge(bb);
        if (chargeWithoutHysteresis > 0.0F) {
            assertTrue(chargeWithHysteresis > chargeWithoutHysteresis);
        }
    }

    @Test
    void synapticCommandGeometryAndBallisticLeadAreBounded() {
        assertTrue(SynapticCommandSystem.leaderPriority(true, false, EvolutionRank.BASE, false)
                > SynapticCommandSystem.leaderPriority(false, true, EvolutionRank.ELITE, false));
        assertTrue(SynapticCommandSystem.leaderPriority(false, true, EvolutionRank.BASE, false)
                > SynapticCommandSystem.leaderPriority(false, false, EvolutionRank.ELITE, false));
        assertEquals(-1, SynapticCommandSystem.leaderPriority(false, false, EvolutionRank.ELITE, true));

        Vec3 shooter = new Vec3(0.0D, 64.0D, 0.0D);
        Vec3 target = new Vec3(10.0D, 64.0D, 0.0D);
        Vec3 vel = new Vec3(0.0D, 0.0D, 0.30D);
        Vec3 zeroLead = SynapticCommandSystem.computeBallisticLeadPos(shooter, target, vel, 1.35D, 0.0D);
        assertEquals(target.z, zeroLead.z, 1.0E-5D);

        Vec3 syncedLead = SynapticCommandSystem.computeBallisticLeadPos(
                new Vec3(0.0D, 64.0D, 0.0D),
                new Vec3(40.0D, 64.0D, 0.0D),
                vel,
                1.35D,
                SynapticCommandSystem.MAX_SYNCED_LEAD_SECONDS);
        // Capped at 0.75s * 20 ticks = 15 ticks -> 15 * 0.30 = 4.50
        assertEquals(4.50D, syncedLead.z, 0.05D);

        Vec3 phalanxPos = SynapticCommandSystem.computePhalanxGuardPos(new Vec3(0.0D, 64.0D, 0.0D), target, 3.0D);
        assertEquals(3.0D, phalanxPos.x, 0.05D);

        Vec3 lookEast = new Vec3(1.0D, 0.0D, 0.0D);
        assertTrue(SynapticCommandSystem.isOutsideTargetFov(target, lookEast, new Vec3(5.0D, 64.0D, 0.0D), 0.15D));
        assertFalse(SynapticCommandSystem.isOutsideTargetFov(target, lookEast, new Vec3(15.0D, 64.0D, 0.0D), 0.15D));
        assertTrue(SynapticCommandSystem.isPhalanxFrontHit(lookEast, new Vec3(15.0D, 64.0D, 0.0D), target));
        assertFalse(SynapticCommandSystem.isPhalanxFrontHit(lookEast, new Vec3(5.0D, 64.0D, 0.0D), target));

        Vec3 cutoff = SynapticCommandSystem.computeRetreatCutoffPos(
                target, new Vec3(0.25D, 0.0D, 0.0D), new Vec3(30.0D, 64.0D, 0.0D), 4.0D);
        assertTrue(cutoff.x > target.x && cutoff.x < 30.0D);
    }

    @Test
    void tacticalTreePrioritizesDesyncOverFrenzyAndRegroup() {
        HiveAiBlackboard bb = new HiveAiBlackboard();
        HiveBehaviorTree<HiveAiBlackboard> tree = HiveTacticalTree.create(bb);
        bb.hasTarget = true;
        bb.distToTarget = 10.0F;
        bb.health01 = 0.25F;
        bb.hasNearestNode = true;
        bb.frenzyActive = true;
        bb.gameTime = 100L;
        tree.step();
        assertEquals(HiveAiBlackboard.TacticalIntent.FRENZY_CHARGE, bb.activeIntent);

        bb.desynced = true;
        bb.frenzyActive = false;
        tree.step();
        assertEquals(HiveAiBlackboard.TacticalIntent.DESYNC_SCATTER, bb.activeIntent);
    }

    @Test
    void traumaInfluenceDecaysSlowerAndGuidesDetour() {
        HiveInfluenceMap map = new HiveInfluenceMap();
        BlockPos origin = new BlockPos(8, 64, 8);
        map.addInfluence(origin, 0.0F, 0.80F, 0.0F);
        map.addTrauma(origin, 0.80F);
        assertTrue(map.sample(origin).trauma() >= 0.79F);

        Vec3 escapeFromEast = map.sampleTraumaEscapeVector(origin.offset(16, 0, 0));
        assertTrue(escapeFromEast.x > 0.0D);

        assertTrue(com.alex.mycelialmind.hive.LivingBattlefieldSystem.shouldAvoidTraumaZone(0.70F, false));
        assertFalse(com.alex.mycelialmind.hive.LivingBattlefieldSystem.shouldAvoidTraumaZone(0.70F, true));
        Vec3 detour = com.alex.mycelialmind.hive.LivingBattlefieldSystem.computeTraumaDetourVector(
                new Vec3(5.0D, 0.0D, 0.0D), escapeFromEast, 0.70F);
        assertTrue(detour.lengthSqr() > 0.1D);

        for (int i = 0; i < 6; i++) {
            map.stepDecay(0.85F);
        }
        var decayed = map.sample(origin);
        assertTrue(decayed.trauma() > decayed.threat());
    }

    @Test
    void stimulusAndHabitThresholdsAlignWithDoctrineAndPacingEvaluation() {
        double n1 = com.alex.mycelialmind.config.MycelialConfig.TRAIT_ACTIVATION_THRESHOLD.getDefault();
        double n2 = com.alex.mycelialmind.config.MycelialConfig.TIER2_ACTIVATION_THRESHOLD.getDefault();
        double habit = com.alex.mycelialmind.hive.HiveMindSavedData.HABIT_ACTIVATION_THRESHOLD;

        assertEquals(70.0, n1, 1.0E-6);
        assertEquals(200.0, n2, 1.0E-6);
        assertEquals(60.0, habit, 1.0E-6);
        assertEquals(0.35F, HiveUtilityEvaluator.inverseLerp01((float) n1, 0.0F, (float) n2), 1.0E-5F);
        assertEquals(1.0F, HiveUtilityEvaluator.inverseLerp01((float) n2, 0.0F, (float) n2), 1.0E-5F);

        var hive = new com.alex.mycelialmind.hive.HiveMindSavedData();
        assertEquals(
                com.alex.mycelialmind.hive.HiveDoctrine.DORMANT,
                com.alex.mycelialmind.hive.HiveDoctrine.evaluate(hive, 100L, false));

        hive.addThreatPenalty(20.0);
        assertEquals(
                com.alex.mycelialmind.hive.HiveDoctrine.FORAGING,
                com.alex.mycelialmind.hive.HiveDoctrine.evaluate(hive, 100L, false));
        assertEquals(
                com.alex.mycelialmind.hive.HiveDoctrine.RECOVERY,
                com.alex.mycelialmind.hive.HiveDoctrine.evaluate(hive, 100L, true));

        hive.addThreatPenalty(25.0);
        assertEquals(
                com.alex.mycelialmind.hive.HiveDoctrine.ADAPTIVE_HUNT,
                com.alex.mycelialmind.hive.HiveDoctrine.evaluate(hive, 100L, false));

        hive.triggerFungalTide(100L, 400);
        assertEquals(
                com.alex.mycelialmind.hive.HiveDoctrine.SIEGE_ASSAULT,
                com.alex.mycelialmind.hive.HiveDoctrine.evaluate(hive, 150L, false));

        assertEquals(
                com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT,
                com.alex.mycelialmind.hive.HiveProgressionTier.fromThreat(24.9));
        assertEquals(
                com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED,
                com.alex.mycelialmind.hive.HiveProgressionTier.fromThreat(25.0));
        assertEquals(
                com.alex.mycelialmind.hive.HiveProgressionTier.ADAPTIVE,
                com.alex.mycelialmind.hive.HiveProgressionTier.fromThreat(50.0));
        assertEquals(
                com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND,
                com.alex.mycelialmind.hive.HiveProgressionTier.fromThreat(75.0));
    }

    @Test
    void influenceMapBoundaryDiffusionTraumaEscapeAndClearWork() {
        HiveInfluenceMap map = new HiveInfluenceMap();
        BlockPos origin = new BlockPos(0, 64, 0);
        map.addInfluence(origin, 0.0F, 0.0F, 0.0F);
        assertEquals(1, map.cellCount());

        map.addTrauma(origin, 0.0F);
        map.addTrauma(origin, -0.5F);
        assertEquals(0.0F, map.sample(origin).trauma(), 1.0E-5F);

        // Symmetric trauma plateau returns fallback (0, 0, 1) when >= 0.55F, or ZERO when < 0.55F
        BlockPos plateau = new BlockPos(160, 64, 160);
        map.addTrauma(plateau, 0.80F);
        Vec3 plateauEscape = map.sampleTraumaEscapeVector(plateau);
        assertEquals(0.0D, plateauEscape.x, 1.0E-5D);
        assertEquals(1.0D, plateauEscape.z, 1.0E-5D);

        BlockPos lowTrauma = new BlockPos(480, 64, 480);
        map.addTrauma(lowTrauma, 0.40F);
        assertEquals(Vec3.ZERO, map.sampleTraumaEscapeVector(lowTrauma));

        // Pheromone + threat*0.75F gradient along Z and zero-gradient fallback
        HiveInfluenceMap gradMap = new HiveInfluenceMap();
        gradMap.addInfluence(new BlockPos(0, 64, 16), 0.0F, 0.8F, 0.2F);
        Vec3 zGrad = gradMap.samplePheromoneGradient(new BlockPos(0, 64, 0));
        assertTrue(zGrad.z > 0.5D);
        assertEquals(Vec3.ZERO, gradMap.samplePheromoneGradient(new BlockPos(640, 64, 640)));

        // stepDecay clamps factor < 0 to 0 while trauma + 0.04F decays until pruned
        gradMap.addTrauma(new BlockPos(320, 64, 320), 0.90F);
        gradMap.stepDecay(-1.0F);
        assertTrue(gradMap.sample(new BlockPos(320, 64, 320)).trauma() > 0.01F);
        gradMap.stepDecay(0.0F);
        gradMap.stepDecay(0.0F);
        assertEquals(0, gradMap.cellCount());

        // MAX_CELLS cap and clear()
        for (int i = 0; i < HiveInfluenceMap.MAX_CELLS + 10; i++) {
            map.addTrauma(new BlockPos(i * 16, 64, 1024), 0.5F);
        }
        assertEquals(HiveInfluenceMap.MAX_CELLS, map.cellCount());
        map.clear();
        assertEquals(0, map.cellCount());
    }

    @Test
    void influenceMapDiffusionGradientsAndPruneBoundariesAreExact() {
        HiveInfluenceMap map = new HiveInfluenceMap();
        BlockPos origin = new BlockPos(0, 64, 0);
        map.addInfluence(origin, 0.4F, 0.2F, 0.8F);

        BlockPos[] cardinals = {
            origin.offset(16, 0, 0), origin.offset(-16, 0, 0), origin.offset(0, 0, 16), origin.offset(0, 0, -16)
        };
        for (BlockPos n : cardinals) {
            var c = map.sample(n);
            assertEquals(0.14F, c.control(), 1.0E-4F);
            assertEquals(0.07F, c.threat(), 1.0E-4F);
            assertEquals(0.28F, c.pheromone(), 1.0E-4F);
        }

        // Below 1e-4 diffused threshold must not create neighbor cells
        map.addInfluence(new BlockPos(1024, 64, 1024), 0.0002F, 0.0F, 0.0F);
        assertEquals(0.0F, map.sample(new BlockPos(1040, 64, 1024)).control(), 1.0E-6F);
        map.addInfluence(new BlockPos(1024, 64, 1024), 0.0F, 0.001F, 0.0F);
        assertTrue(map.sample(new BlockPos(1040, 64, 1024)).threat() > 0.0003F);

        // Trauma diffusion & escape gradient
        map.clear();
        BlockPos tCenter = new BlockPos(2048, 64, 0);
        map.addTrauma(tCenter, 0.0F);
        assertEquals(0, map.cellCount());
        map.addTrauma(tCenter, 0.8F);
        assertEquals(0.8F, map.sample(tCenter).trauma(), 1.0E-4F);
        assertEquals(0.20F, map.sample(tCenter.offset(16, 0, 0)).trauma(), 1.0E-4F);
        assertEquals(0.20F, map.sample(tCenter.offset(-16, 0, 0)).trauma(), 1.0E-4F);
        assertEquals(0.20F, map.sample(tCenter.offset(0, 0, 16)).trauma(), 1.0E-4F);
        assertEquals(0.20F, map.sample(tCenter.offset(0, 0, -16)).trauma(), 1.0E-4F);

        Vec3 escapeEast = map.sampleTraumaEscapeVector(tCenter.offset(16, 0, 0));
        assertEquals(1.0D, escapeEast.x, 1.0E-4D);
        assertEquals(0.0D, escapeEast.z, 1.0E-4D);

        Vec3 escapeSouth = map.sampleTraumaEscapeVector(tCenter.offset(0, 0, 16));
        assertEquals(0.0D, escapeSouth.x, 1.0E-4D);
        assertEquals(1.0D, escapeSouth.z, 1.0E-4D);

        map.clear();
        BlockPos sym = new BlockPos(3072, 64, 3072);
        map.addTrauma(sym, 0.54F);
        assertEquals(Vec3.ZERO, map.sampleTraumaEscapeVector(sym));
        map.addTrauma(sym, 0.02F);
        assertEquals(new Vec3(0.0D, 0.0D, 1.0D), map.sampleTraumaEscapeVector(sym));

        // Pheromone + threat composite gradient
        map.clear();
        BlockPos pCenter = new BlockPos(4096, 64, 0);
        map.addInfluence(pCenter.offset(32, 0, 0), 0.0F, 0.4F, 0.5F);
        map.addInfluence(pCenter.offset(0, 0, 32), 0.0F, 0.0F, 0.6F);
        Vec3 g = map.samplePheromoneGradient(pCenter.offset(16, 0, 0));
        assertTrue(g.x > 0.7D && g.z < 0.01D);
        Vec3 gz = map.samplePheromoneGradient(pCenter.offset(0, 0, 16));
        assertTrue(gz.z > 0.7D);

        // Trauma decays slower than control (factor+0.04 capped at 0.98)
        map.clear();
        map.addTrauma(pCenter, 0.5F);
        map.addInfluence(pCenter, 0.5F, 0.0F, 0.0F);
        map.stepDecay(0.5F);
        assertEquals(0.25F, map.sample(pCenter).control(), 1.0E-4F);
        assertEquals(0.27F, map.sample(pCenter).trauma(), 1.0E-4F);
    }

    @Test
    void synapticMimicArchitecturePersonaStanceMutagenAndSabotageRulesHold() {
        var unmasked = com.alex.mycelialmind.hive.SynapticMimicArchitectureEngine.evaluatePersona(
                true, false, true, true, true);
        assertEquals(
                com.alex.mycelialmind.hive.SynapticMimicArchitectureEngine.MimicPersona.UNMASKED_DUELIST, unmasked);
        assertFalse(unmasked.isCovert());

        var desynced = com.alex.mycelialmind.hive.SynapticMimicArchitectureEngine.evaluatePersona(
                false, true, true, false, false);
        assertEquals(
                com.alex.mycelialmind.hive.SynapticMimicArchitectureEngine.MimicPersona.UNMASKED_DUELIST, desynced);

        var saboteur = com.alex.mycelialmind.hive.SynapticMimicArchitectureEngine.evaluatePersona(
                false, false, true, true, false);
        assertEquals(
                com.alex.mycelialmind.hive.SynapticMimicArchitectureEngine.MimicPersona.NETWORK_SABOTEUR, saboteur);

        var spoof = com.alex.mycelialmind.hive.SynapticMimicArchitectureEngine.evaluatePersona(
                false, false, false, true, true);
        assertEquals(com.alex.mycelialmind.hive.SynapticMimicArchitectureEngine.MimicPersona.INFILTRATION_SPOOF, spoof);
        assertTrue(spoof.isCovert());

        var lure = com.alex.mycelialmind.hive.SynapticMimicArchitectureEngine.evaluatePersona(
                false, false, false, false, true);
        assertEquals(com.alex.mycelialmind.hive.SynapticMimicArchitectureEngine.MimicPersona.ECHO_LURE, lure);
        assertTrue(lure.isCovert());

        // Habit counter-stance selection when gear is neutral
        assertEquals(
                com.alex.mycelialmind.entity.SynapticMimicEntity.MimicStance.SPORE_MARKSMAN,
                com.alex.mycelialmind.hive.SynapticMimicArchitectureEngine.evaluateCombatStance(
                        false, false, 0, null, java.util.Set.of(com.alex.mycelialmind.hive.PlayerHabit.HIGH_MOBILITY)));
        assertEquals(
                com.alex.mycelialmind.entity.SynapticMimicEntity.MimicStance.AEGIS_MIRROR,
                com.alex.mycelialmind.hive.SynapticMimicArchitectureEngine.evaluateCombatStance(
                        false,
                        false,
                        0,
                        null,
                        java.util.Set.of(com.alex.mycelialmind.hive.PlayerHabit.SHADOW_INFILTRATOR)));

        // Parasitized SymbioticMutagen mirror selection & clearing on Desync
        assertEquals(
                com.alex.mycelialmind.symbiosis.SymbioticMutagen.KINETIC_STRAFE,
                com.alex.mycelialmind.hive.SynapticMimicArchitectureEngine.selectParasitizedMutagen(
                        java.util.Set.of(
                                com.alex.mycelialmind.symbiosis.SymbioticMutagen.CHITIN_THORNS,
                                com.alex.mycelialmind.symbiosis.SymbioticMutagen.KINETIC_STRAFE),
                        com.alex.mycelialmind.entity.SynapticMimicEntity.MimicStance.SPORE_MARKSMAN,
                        false));
        assertNull(com.alex.mycelialmind.hive.SynapticMimicArchitectureEngine.selectParasitizedMutagen(
                java.util.Set.of(com.alex.mycelialmind.symbiosis.SymbioticMutagen.CHITIN_THORNS),
                com.alex.mycelialmind.entity.SynapticMimicEntity.MimicStance.BLADE_DANCER,
                true));

        // Deceptive false stimulus avoids repeating actual dominant
        assertNotEquals(
                com.alex.mycelialmind.hive.StimulusType.PROJECTILE,
                com.alex.mycelialmind.hive.SynapticMimicArchitectureEngine.selectDeceptiveFalseStimulus(
                        com.alex.mycelialmind.entity.SynapticMimicEntity.MimicStance.SPORE_MARKSMAN,
                        com.alex.mycelialmind.hive.StimulusType.PROJECTILE));

        assertEquals(
                85,
                com.alex.mycelialmind.hive.SynapticMimicArchitectureEngine.computeSymbioticStabilityDrain(
                        100, com.alex.mycelialmind.hive.EvolutionRank.BASE));
        assertEquals(
                75,
                com.alex.mycelialmind.hive.SynapticMimicArchitectureEngine.computeSymbioticStabilityDrain(
                        100, com.alex.mycelialmind.hive.EvolutionRank.ELITE));
        assertEquals(
                1.25F,
                com.alex.mycelialmind.hive.SynapticMimicArchitectureEngine.computeUnmaskShockDamageMultiplier(
                        true, true),
                1.0E-4F);
        assertEquals(
                "mycelialmind:false_engram_injector",
                com.alex.mycelialmind.hive.SynapticMimicArchitectureEngine.computeMimicCounterIntelDropId(
                        com.alex.mycelialmind.hive.EvolutionRank.ELITE, true, 0.10F));
    }

    @Test
    void bossCombatArchitectureSelectionCombosAndCarapaceMathWork() {
        var kit = List.of(
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossAttackId.BEHEMOTH_SEISMIC_CHARGE,
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossAttackId.BEHEMOTH_SEISMIC_SLAM,
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossAttackId.BEHEMOTH_SPORE_RAIN,
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossAttackId.BEHEMOTH_MYCELIAL_SHIELD);

        // Adaptive utility selection: RANGED_KITER + PROJECTILE at 10m favors Seismic Charge gap-closer
        var pickedRanged = com.alex.mycelialmind.hive.BossCombatArchitectureEngine.selectNextAttack(
                kit,
                1,
                10.0D,
                java.util.Map.of(),
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossAttackId.NONE,
                com.alex.mycelialmind.hive.StimulusType.PROJECTILE,
                java.util.Set.of(com.alex.mycelialmind.hive.PlayerHabit.HIGH_MOBILITY),
                false);
        assertEquals(
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossAttackId.BEHEMOTH_SEISMIC_CHARGE,
                pickedRanged);

        // Anti-spam penalty shifts selection away from lastAttack when another eligible option exists
        var pickedAntiSpam = com.alex.mycelialmind.hive.BossCombatArchitectureEngine.selectNextAttack(
                kit,
                1,
                10.0D,
                java.util.Map.of(),
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossAttackId.BEHEMOTH_SEISMIC_CHARGE,
                com.alex.mycelialmind.hive.StimulusType.FIRE,
                java.util.Set.of(),
                false);
        assertEquals(
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossAttackId.BEHEMOTH_SPORE_RAIN,
                pickedAntiSpam);

        // Single-step combo chaining in advanced phases only
        assertEquals(
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossAttackId.NONE,
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.resolveComboFollowUp(
                        com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossAttackId.BEHEMOTH_SEISMIC_CHARGE,
                        1,
                        5.0D,
                        false));
        assertEquals(
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossAttackId.BEHEMOTH_SEISMIC_SLAM,
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.resolveComboFollowUp(
                        com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossAttackId.BEHEMOTH_SEISMIC_CHARGE,
                        2,
                        5.0D,
                        false));
        assertEquals(
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossAttackId.NONE,
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.resolveComboFollowUp(
                        com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossAttackId.BEHEMOTH_SEISMIC_CHARGE,
                        2,
                        5.0D,
                        true));
        assertEquals(
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossAttackId.HIVE_CORE_SPORE_SHOCKWAVE,
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.resolveComboFollowUp(
                        com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossAttackId.HIVE_CORE_SYNAPTIC_SWEEP,
                        3,
                        6.0D,
                        false));
        assertEquals(
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossAttackId.MATRIARCH_SYNAPTIC_STORM,
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.resolveComboFollowUp(
                        com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossAttackId.MATRIARCH_ECHO_TELEPORT,
                        3,
                        6.0D,
                        false));

        // Carapace intact vs broken damage multipliers
        assertEquals(
                7.5F,
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.computeBossPartDamageWithCarapace(
                        false, true, false, false, false, 10.0F),
                1.0E-4F);
        assertEquals(
                10.0F,
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.computeBossPartDamageWithCarapace(
                        false, true, true, false, false, 10.0F),
                1.0E-4F);
        assertEquals(
                13.5F,
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.computeBossPartDamageWithCarapace(
                        true, false, false, false, false, 10.0F),
                1.0E-4F);
        assertEquals(
                15.5F,
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.computeBossPartDamageWithCarapace(
                        true, false, true, false, false, 10.0F),
                1.0E-4F);

        // Phase thresholds
        assertEquals(1, com.alex.mycelialmind.hive.BossCombatArchitectureEngine.resolveBehemothPhase(0.55F));
        assertEquals(2, com.alex.mycelialmind.hive.BossCombatArchitectureEngine.resolveBehemothPhase(0.50F));
        assertEquals(2, com.alex.mycelialmind.hive.BossCombatArchitectureEngine.resolveHiveCorePhase(0.60F, false));
        assertEquals(3, com.alex.mycelialmind.hive.BossCombatArchitectureEngine.resolveHiveCorePhase(0.28F, true));
        assertEquals(3, com.alex.mycelialmind.hive.BossCombatArchitectureEngine.resolveMatriarchPhase(0.20F));

        // Telegraph lock-in, melee goal gating, anti-pillar selection, phase-skip clamp, and scaled carapace
        assertFalse(com.alex.mycelialmind.hive.BossCombatArchitectureEngine.isTelegraphLocked(8));
        assertTrue(com.alex.mycelialmind.hive.BossCombatArchitectureEngine.isTelegraphLocked(7));
        assertFalse(com.alex.mycelialmind.hive.BossCombatArchitectureEngine.isTelegraphLocked(0));
        assertTrue(com.alex.mycelialmind.hive.BossCombatArchitectureEngine.canExecuteMeleeGoal(
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossCombatState.IDLE));
        assertFalse(com.alex.mycelialmind.hive.BossCombatArchitectureEngine.canExecuteMeleeGoal(
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossCombatState.WINDUP));
        assertFalse(com.alex.mycelialmind.hive.BossCombatArchitectureEngine.canExecuteMeleeGoal(
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossCombatState.STAGGERED));

        var antiPillarPick = com.alex.mycelialmind.hive.BossCombatArchitectureEngine.selectNextAttack(
                kit,
                1,
                5.0D,
                java.util.Map.of(),
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossAttackId.NONE,
                null,
                java.util.Set.of(),
                false,
                5.0D);
        assertEquals(
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossAttackId.BEHEMOTH_SPORE_RAIN,
                antiPillarPick);

        // Phase-skip clamp prevents a single 180-damage hit from skipping Behemoth's 50% phase threshold
        float clamped = com.alex.mycelialmind.hive.BossCombatArchitectureEngine.clampPhaseTransitionDamage(
                200.0F, 200.0F, 180.0F, 0.50F);
        assertEquals(100.5F, clamped, 1.0E-4F);

        // Dynamic carapace scaling: solo 1.0x, 2 players +25%, 6 players capped at +100%, multiplied by cycle scale
        assertEquals(
                80.0F,
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.computeScaledCarapaceIntegrity(80.0F, 1, 1.0F),
                1.0E-4F);
        assertEquals(
                100.0F,
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.computeScaledCarapaceIntegrity(80.0F, 2, 1.0F),
                1.0E-4F);
        assertEquals(
                200.0F,
                com.alex.mycelialmind.hive.BossCombatArchitectureEngine.computeScaledCarapaceIntegrity(80.0F, 6, 1.25F),
                1.0E-4F);
    }

    @Test
    void sovereignNexusRedstoneAndHiveBrainUtilityWeightsHold() {
        assertEquals(0, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.sovereignNexusSignal(0, 0, 4, 0));
        assertEquals(1, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.sovereignNexusSignal(0, 0, 4, 1));
        int t1 = com.alex.mycelialmind.util.MycelialRedstoneTelemetry.sovereignNexusSignal(1, 0, 4, 0);
        int t2 = com.alex.mycelialmind.util.MycelialRedstoneTelemetry.sovereignNexusSignal(2, 4, 8, 128);
        int t3 = com.alex.mycelialmind.util.MycelialRedstoneTelemetry.sovereignNexusSignal(3, 12, 12, 512);
        assertTrue(t1 >= 1 && t1 < t2 && t2 < t3 && t3 == 15);
        assertEquals(15, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.sovereignNexusSignal(9, 99, 12, 9999));

        assertEquals(15, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.regenerativeFloraSignal(true));
        assertEquals(5, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.regenerativeFloraSignal(false));

        assertEquals(0.0F, HiveUtilityEvaluator.combatXpChargeBonus(-5), 1.0E-6F);
        assertEquals(0.05F, HiveUtilityEvaluator.combatXpChargeBonus(50), 1.0E-6F);
        assertEquals(0.10F, HiveUtilityEvaluator.combatXpChargeBonus(100), 1.0E-6F);
        assertEquals(0.10F, HiveUtilityEvaluator.combatXpChargeBonus(999), 1.0E-6F);

        assertEquals(
                0.08F, HiveUtilityEvaluator.stimulusKiteOffset(com.alex.mycelialmind.hive.StimulusType.MELEE), 1.0E-6F);
        assertEquals(
                -0.05F,
                HiveUtilityEvaluator.stimulusKiteOffset(com.alex.mycelialmind.hive.StimulusType.PROJECTILE),
                1.0E-6F);
        assertEquals(
                0.0F, HiveUtilityEvaluator.stimulusKiteOffset(com.alex.mycelialmind.hive.StimulusType.MAGIC), 1.0E-6F);
        assertEquals(0.0F, HiveUtilityEvaluator.stimulusKiteOffset(null), 1.0E-6F);

        assertEquals(0.0F, HiveUtilityEvaluator.stimulusRegroupBonus(null, 0), 1.0E-6F);
        assertEquals(
                0.08F,
                HiveUtilityEvaluator.stimulusRegroupBonus(com.alex.mycelialmind.hive.StimulusType.FIRE, 0),
                1.0E-6F);
        assertEquals(
                0.14F,
                HiveUtilityEvaluator.stimulusRegroupBonus(com.alex.mycelialmind.hive.StimulusType.EXPLOSION, 150),
                1.0E-6F);
    }

    @Test
    void cognitiveBandwidthEvaluatesFragmentedReactiveAndPredictiveTiersFromTopology() {
        var fragmented = HiveCognitiveBandwidth.evaluate(null);
        assertEquals(HiveCognitiveBandwidth.CognitiveTier.FRAGMENTED, fragmented.tier());
        assertEquals(HiveCognitiveBandwidth.FRAGMENTED_BANDWIDTH, fragmented.bandwidth(), 1.0E-5F);

        var reactive = HiveCognitiveBandwidth.evaluate(
                new SynapticNetworkTopology.TopologySummary(2, 1, 1, java.util.Set.of()));
        assertEquals(HiveCognitiveBandwidth.CognitiveTier.REACTIVE, reactive.tier());
        assertTrue(reactive.bandwidth() >= 0.45F && reactive.bandwidth() <= 0.65F);

        var predictive = HiveCognitiveBandwidth.evaluate(
                new SynapticNetworkTopology.TopologySummary(4, 4, 1, java.util.Set.of(new BlockPos(0, 64, 0))));
        assertEquals(HiveCognitiveBandwidth.CognitiveTier.PREDICTIVE, predictive.tier());
        assertTrue(predictive.bandwidth() >= 0.85F && predictive.bandwidth() <= 1.00F);
        assertEquals(1, predictive.criticalRelays());
    }

    @Test
    void predictiveCortexLearnsMarkovTransitionsAndAppliesAnticipatoryResistance() {
        HivePredictiveCortex cortex = new HivePredictiveCortex();
        for (int i = 0; i < 4; i++) {
            cortex.observeStimulus(StimulusType.MELEE, 100L + i * 20L);
            cortex.observeStimulus(StimulusType.FIRE, 105L + i * 20L);
        }
        cortex.observeStimulus(StimulusType.MELEE, 200L);

        // Fragmented network (bandwidth 0.20F) suppresses predictive lock below threshold 0.52F
        var fragmentedPred = cortex.predictNext(HiveCognitiveBandwidth.FRAGMENTED_BANDWIDTH, null, 205L);
        assertFalse(fragmentedPred.active());

        // Full predictive network locks onto FIRE after MELEE -> +15% anticipatory resistance
        var fullPred = cortex.predictNext(0.95F, null, 205L);
        assertTrue(fullPred.active());
        assertEquals(StimulusType.FIRE, fullPred.predictedNext());

        var eval = cortex.evaluateIncomingStrike(StimulusType.FIRE, false, 0.95F, null, 206L);
        assertTrue(eval.anticipatedHit());
        assertFalse(eval.cognitiveShock());
        assertEquals(HivePredictiveCortex.ANTICIPATORY_RESIST_MULT, eval.damageMultiplier(), 1.0E-5F);
    }

    @Test
    void predictiveCortexTriggersCognitiveShockOnPatternBreakAndSupportsFalseEngramPoisoning() {
        HivePredictiveCortex cortex = new HivePredictiveCortex();
        for (int i = 0; i < 4; i++) {
            cortex.observeStimulus(StimulusType.MELEE, 10L + i * 20L);
            cortex.observeStimulus(StimulusType.PROJECTILE, 15L + i * 20L);
        }
        cortex.observeStimulus(StimulusType.MELEE, 100L);

        // Break pattern with MAGIC instead of PROJECTILE -> Cognitive Shock (+20% damage)
        var shock = cortex.evaluateIncomingStrike(StimulusType.MAGIC, false, 0.95F, null, 105L);
        assertTrue(shock.cognitiveShock());
        assertFalse(shock.anticipatedHit());
        assertEquals(HivePredictiveCortex.COGNITIVE_SHOCK_DAMAGE_MULT, shock.damageMultiplier(), 1.0E-5F);
        assertTrue(cortex.isInCognitiveShock(110L));
        assertFalse(cortex.predictNext(0.95F, null, 110L).active());

        // False Engram poisoning overrides hypothesis cleanly even during cooldown
        var poisoned = cortex.predictNext(0.20F, StimulusType.EXPLOSION, 110L);
        assertTrue(poisoned.active());
        assertTrue(poisoned.poisonedByDeception());
        assertEquals(StimulusType.EXPLOSION, poisoned.predictedNext());
    }

    @Test
    void predictiveCortexAndCampaignDirectorSurviveNbtRoundTrip() {
        HivePredictiveCortex cortex = new HivePredictiveCortex();
        cortex.observeStimulus(StimulusType.MELEE, 10L);
        cortex.observeStimulus(StimulusType.FIRE, 20L);
        cortex.observeStimulus(StimulusType.MELEE, 30L);
        cortex.observeStimulus(StimulusType.FIRE, 40L);
        CompoundTag cortexTag = cortex.saveToTag();
        HivePredictiveCortex loadedCortex = new HivePredictiveCortex();
        loadedCortex.loadFromTag(cortexTag);
        assertEquals(StimulusType.FIRE, loadedCortex.getLastObserved());
        assertEquals(
                cortex.getTransitionWeight(StimulusType.MELEE, StimulusType.FIRE),
                loadedCortex.getTransitionWeight(StimulusType.MELEE, StimulusType.FIRE),
                1.0E-5F);

        HiveCampaignDirector director = new HiveCampaignDirector();
        director.recordOutcome(HiveCampaignDirector.HiveCampaignOperation.PINCER_ASSAULT, true);
        director.recordOutcome(HiveCampaignDirector.HiveCampaignOperation.PYLON_ATTRITION, false);
        director.selectOperation(
                new HiveCampaignDirector.CampaignContext(
                        HiveDoctrine.ADAPTIVE_HUNT,
                        HiveCognitiveBandwidth.CognitiveTier.PREDICTIVE,
                        HiveBlackboard.PacingPhase.PEAK,
                        65.0D,
                        PlayerHabit.HIGH_MOBILITY,
                        true,
                        false,
                        false),
                200L);
        CompoundTag campTag = director.saveToTag();
        HiveCampaignDirector loadedDirector = new HiveCampaignDirector();
        loadedDirector.loadFromTag(campTag);
        assertEquals(director.getActiveOperation(), loadedDirector.getActiveOperation());
        assertEquals(
                director.getOperationWeight(HiveCampaignDirector.HiveCampaignOperation.PINCER_ASSAULT),
                loadedDirector.getOperationWeight(HiveCampaignDirector.HiveCampaignOperation.PINCER_ASSAULT),
                1.0E-5F);
        assertEquals(1, loadedDirector.getCompletedOps());
        assertEquals(1, loadedDirector.getFailedOps());
    }

    @Test
    void campaignDirectorSelectsOperationsAndAdaptsWeightsFromOutcomes() {
        HiveCampaignDirector director = new HiveCampaignDirector();
        float before = director.getOperationWeight(HiveCampaignDirector.HiveCampaignOperation.PYLON_ATTRITION);
        director.recordOutcome(HiveCampaignDirector.HiveCampaignOperation.PYLON_ATTRITION, true);
        assertTrue(director.getOperationWeight(HiveCampaignDirector.HiveCampaignOperation.PYLON_ATTRITION) > before);

        var opSiege = director.selectOperation(
                new HiveCampaignDirector.CampaignContext(
                        HiveDoctrine.SIEGE_ASSAULT,
                        HiveCognitiveBandwidth.CognitiveTier.PREDICTIVE,
                        HiveBlackboard.PacingPhase.PEAK,
                        82.0D,
                        PlayerHabit.BASTION_BUILDER,
                        true,
                        true,
                        true),
                100L);
        assertEquals(HiveCampaignDirector.HiveCampaignOperation.PYLON_ATTRITION, opSiege);

        // Recovery doctrine overrides even heavily trained PYLON_ATTRITION back toward consolidation
        director.recordOutcome(HiveCampaignDirector.HiveCampaignOperation.PINCER_ASSAULT, false);
        var opRecovery = director.selectOperation(
                new HiveCampaignDirector.CampaignContext(
                        HiveDoctrine.RECOVERY,
                        HiveCognitiveBandwidth.CognitiveTier.REACTIVE,
                        HiveBlackboard.PacingPhase.BUILD_UP,
                        50.0D,
                        null,
                        true,
                        false,
                        false),
                200L);
        assertEquals(HiveCampaignDirector.HiveCampaignOperation.SYNAPTIC_CONSOLIDATION, opRecovery);
    }

    @Test
    void predictiveCortexOrder2LearnsCombosBackoffsByBandwidthAndTriggersCascadeShock() {
        HivePredictiveCortex cortex = new HivePredictiveCortex();
        long tick = 100L;
        for (int i = 0; i < 4; i++) {
            cortex.observeStimulus(StimulusType.FIRE, tick);
            cortex.observeStimulus(StimulusType.MELEE, tick + 10L);
            cortex.observeStimulus(StimulusType.PROJECTILE, tick + 20L);
            tick += 40L;
        }
        // Leave last two steps as FIRE -> MELEE within combo window
        cortex.observeStimulus(StimulusType.FIRE, tick);
        cortex.observeStimulus(StimulusType.MELEE, tick + 10L);

        var order2Pred = cortex.predictNext(HiveCognitiveBandwidth.PREDICTIVE_BASE_BANDWIDTH, null, tick + 15L);
        assertTrue(order2Pred.active());
        assertEquals(2, order2Pred.order());
        assertEquals(StimulusType.PROJECTILE, order2Pred.predictedNext());
        assertTrue(order2Pred.sequenceLabel().contains("fire->melee=>projectile"));

        // Degraded bandwidth (< PREDICTIVE_BASE_BANDWIDTH) backs off to order 1
        var backoffPred = cortex.predictNext(0.60F, null, tick + 15L);
        assertTrue(backoffPred.order() <= 1);

        // Exceeding combo window disables order-2 context
        var stalePred = cortex.predictNext(
                HiveCognitiveBandwidth.PREDICTIVE_BASE_BANDWIDTH,
                null,
                tick + 10L + HivePredictiveCortex.COMBO_WINDOW_TICKS + 1L);
        assertTrue(stalePred.order() <= 1);

        // Breaking order-2 prediction triggers cascade shock and amplified multiplier
        var shockEval = cortex.evaluateIncomingStrike(
                StimulusType.MAGIC, false, HiveCognitiveBandwidth.PREDICTIVE_BASE_BANDWIDTH, null, tick + 15L);
        assertTrue(shockEval.cognitiveShock());
        assertTrue(shockEval.cascadeShock());
        assertEquals(2, shockEval.predictionOrder());
        assertEquals(HivePredictiveCortex.ORDER2_COGNITIVE_SHOCK_DAMAGE_MULT, shockEval.damageMultiplier(), 1.0E-5F);
        assertEquals(1L, cortex.getOrder2Shocks());

        // NBT round-trip preserves order-2 weights and counters
        CompoundTag saved = cortex.saveToTag();
        HivePredictiveCortex restored = new HivePredictiveCortex();
        restored.loadFromTag(saved);
        assertEquals(1L, restored.getOrder2Shocks());
        assertTrue(restored.getOrder2TransitionWeight(StimulusType.FIRE, StimulusType.MELEE, StimulusType.PROJECTILE)
                > 0.0F);
    }

    @Test
    void campaignDirectorFactorsNewHabitsAndThrottlesHtnFieldFeedback() {
        HiveCampaignDirector director = new HiveCampaignDirector();
        var opShield = director.selectOperation(
                new HiveCampaignDirector.CampaignContext(
                        HiveDoctrine.ADAPTIVE_HUNT,
                        HiveCognitiveBandwidth.CognitiveTier.PREDICTIVE,
                        HiveBlackboard.PacingPhase.PEAK,
                        60.0D,
                        PlayerHabit.SHIELD_TURTLE,
                        true,
                        false,
                        false),
                100L);
        assertEquals(HiveCampaignDirector.HiveCampaignOperation.PINCER_ASSAULT, opShield);

        float before = director.getOperationWeight(HiveCampaignDirector.HiveCampaignOperation.PINCER_ASSAULT);
        assertTrue(
                director.recordHtnFieldFeedback(HiveCampaignDirector.HiveCampaignOperation.PINCER_ASSAULT, true, 100L));
        assertFalse(
                director.recordHtnFieldFeedback(HiveCampaignDirector.HiveCampaignOperation.PINCER_ASSAULT, true, 110L));
        assertTrue(director.recordHtnFieldFeedback(
                HiveCampaignDirector.HiveCampaignOperation.PINCER_ASSAULT,
                true,
                100L + HiveCampaignDirector.HTN_FEEDBACK_COOLDOWN_TICKS));
        assertTrue(director.getOperationWeight(HiveCampaignDirector.HiveCampaignOperation.PINCER_ASSAULT) > before);
        assertEquals(2, director.getHtnFeedbackAccepted());
    }

    @Test
    void predictiveCortexSalienceScalingDotDebounceAndSynapticLobotomyWork() {
        float lowSalience = HivePredictiveCortex.computeSalienceWeight(1.0D);
        float highSalience = HivePredictiveCortex.computeSalienceWeight(16.0D);
        assertTrue(highSalience > lowSalience);
        assertEquals(HivePredictiveCortex.MIN_SALIENCE_WEIGHT, HivePredictiveCortex.computeSalienceWeight(-1.0D));

        HivePredictiveCortex cortex = new HivePredictiveCortex();
        long tick = 100L;
        for (int i = 0; i < 4; i++) {
            cortex.observeCombatStimulus(StimulusType.FIRE, tick, 8.0D, false);
            cortex.observeCombatStimulus(StimulusType.MELEE, tick + 10L, 12.0D, false);
            cortex.observeCombatStimulus(StimulusType.PROJECTILE, tick + 20L, 10.0D, false);
            tick += 40L;
        }
        cortex.observeCombatStimulus(StimulusType.FIRE, tick, 8.0D, false);
        cortex.observeCombatStimulus(StimulusType.MELEE, tick + 10L, 12.0D, false);
        // Passive DoT ticks within debounce window or repeating lastObserved must not clobber FIRE->MELEE
        cortex.observeCombatStimulus(StimulusType.FIRE, tick + 12L, 1.0D, true);
        cortex.observeCombatStimulus(StimulusType.MELEE, tick + 14L, 1.0D, true);

        var predBefore = cortex.predictNext(HiveCognitiveBandwidth.PREDICTIVE_BASE_BANDWIDTH, null, tick + 16L);
        assertTrue(predBefore.active());
        assertEquals(2, predBefore.order());
        assertEquals(StimulusType.PROJECTILE, predBefore.predictedNext());

        float order2Before =
                cortex.getOrder2TransitionWeight(StimulusType.FIRE, StimulusType.MELEE, StimulusType.PROJECTILE);
        cortex.applySynapticLobotomy(tick + 20L);
        float order2After =
                cortex.getOrder2TransitionWeight(StimulusType.FIRE, StimulusType.MELEE, StimulusType.PROJECTILE);
        assertTrue(order2After < order2Before * 0.30F);
        assertTrue(cortex.isInCognitiveShock(tick + 25L));
        assertEquals(1L, cortex.getLobotomyCount());

        CompoundTag saved = cortex.saveToTag();
        HivePredictiveCortex restored = new HivePredictiveCortex();
        restored.loadFromTag(saved);
        assertEquals(1L, restored.getLobotomyCount());
    }

    @Test
    void cognitiveBandwidthPenalizesDisconnectedClustersAndDemotesFragmentedIslands() {
        var cohesive = HiveCognitiveBandwidth.evaluate(
                new SynapticNetworkTopology.TopologySummary(4, 4, 1, java.util.Set.of(new BlockPos(0, 64, 0))));
        assertEquals(HiveCognitiveBandwidth.CognitiveTier.PREDICTIVE, cohesive.tier());

        var fragmentedIslands = HiveCognitiveBandwidth.evaluate(
                new SynapticNetworkTopology.TopologySummary(5, 2, 3, java.util.Set.of()));
        assertEquals(HiveCognitiveBandwidth.CognitiveTier.REACTIVE, fragmentedIslands.tier());
        assertTrue(fragmentedIslands.bandwidth() < HiveCognitiveBandwidth.PREDICTIVE_BASE_BANDWIDTH);
    }

    @Test
    void bossCombatEngineFactorsNewHabitsLivePredictionAndCognitiveShock() {
        var kit = List.of(
                BossCombatArchitectureEngine.BossAttackId.BEHEMOTH_SEISMIC_SLAM,
                BossCombatArchitectureEngine.BossAttackId.BEHEMOTH_SPORE_RAIN);
        // Order-2 live prediction (FIRE -> BEHEMOTH_SPORE_RAIN) outweighs historical dominant MELEE
        var chosen = BossCombatArchitectureEngine.selectNextAttack(
                kit,
                1,
                5.0D,
                java.util.Map.of(),
                BossCombatArchitectureEngine.BossAttackId.NONE,
                StimulusType.MELEE,
                java.util.Set.of(PlayerHabit.AERIAL_KITER),
                true,
                0.0D,
                new BossCombatArchitectureEngine.BossCognitiveContext(StimulusType.FIRE, 2, false));
        assertEquals(BossCombatArchitectureEngine.BossAttackId.BEHEMOTH_SPORE_RAIN, chosen);

        // Cognitive shock cancels advanced-phase combo follow-up and widens recovery punish window by 35%
        var normalCombo = BossCombatArchitectureEngine.resolveComboFollowUp(
                BossCombatArchitectureEngine.BossAttackId.BEHEMOTH_SEISMIC_CHARGE, 2, 5.0D, false, false);
        var shockedCombo = BossCombatArchitectureEngine.resolveComboFollowUp(
                BossCombatArchitectureEngine.BossAttackId.BEHEMOTH_SEISMIC_CHARGE, 2, 5.0D, false, true);
        assertEquals(BossCombatArchitectureEngine.BossAttackId.BEHEMOTH_SEISMIC_SLAM, normalCombo);
        assertEquals(BossCombatArchitectureEngine.BossAttackId.NONE, shockedCombo);

        int normalRec = BossCombatArchitectureEngine.resolveEffectiveRecoveryTicks(
                BossCombatArchitectureEngine.BossAttackId.BEHEMOTH_SEISMIC_SLAM, false);
        int shockedRec = BossCombatArchitectureEngine.resolveEffectiveRecoveryTicks(
                BossCombatArchitectureEngine.BossAttackId.BEHEMOTH_SEISMIC_SLAM, true);
        assertTrue(shockedRec > normalRec);
    }

    @Test
    void campaignDirectorPersistsHtnFeedbackCountInNbt() {
        HiveCampaignDirector director = new HiveCampaignDirector();
        assertTrue(director.recordHtnFieldFeedback(
                HiveCampaignDirector.HiveCampaignOperation.PYLON_ATTRITION, true, 100L));
        assertTrue(director.formatCompact().contains("htnFb=1"));

        CompoundTag saved = director.saveToTag();
        HiveCampaignDirector restored = new HiveCampaignDirector();
        restored.loadFromTag(saved);
        assertEquals(1, restored.getHtnFeedbackAccepted());
    }

    @Test
    void habitProfileIntensityAndMultiHabitCampaignFitScaleProportionally() {
        assertEquals(0.0F, HiveHabitProfile.computeIntensity(25.0D), 1.0E-5F);
        assertEquals(0.0F, HiveHabitProfile.computeIntensity(30.0D), 1.0E-5F);
        assertEquals(1.0F, HiveHabitProfile.computeIntensity(250.0D), 1.0E-5F);
        float mid = HiveHabitProfile.computeIntensity(115.0D);
        assertEquals(0.5F, mid, 1.0E-5F);

        HiveHabitProfile profile = HiveHabitProfile.fromScores(java.util.Map.of(
                PlayerHabit.SHIELD_TURTLE, 180.0D,
                PlayerHabit.AERIAL_KITER, 115.0D,
                PlayerHabit.TRAP_ENGINEER, 35.0D));
        assertEquals(PlayerHabit.SHIELD_TURTLE, profile.dominantActiveHabit());
        assertEquals(PlayerHabit.AERIAL_KITER, profile.secondaryActiveHabit(PlayerHabit.SHIELD_TURTLE));
        assertFalse(profile.isActive(PlayerHabit.TRAP_ENGINEER));
        assertNotEquals(0, profile.quantizeMask());

        HiveCampaignDirector director = new HiveCampaignDirector();
        HiveCampaignDirector.CampaignContext multiHabitCtx = new HiveCampaignDirector.CampaignContext(
                HiveDoctrine.ADAPTIVE_HUNT,
                HiveCognitiveBandwidth.CognitiveTier.PREDICTIVE,
                HiveBlackboard.PacingPhase.PEAK,
                60.0D,
                PlayerHabit.SHIELD_TURTLE,
                true,
                false,
                false,
                profile);
        var chosen = director.selectOperation(multiHabitCtx, 200L);
        assertEquals(HiveCampaignDirector.HiveCampaignOperation.PINCER_ASSAULT, chosen);
    }

    @Test
    void multiHabitDeploymentPrimingScalesAndInvertsUnderFalseEngram() {
        HiveHabitProfile profile = HiveHabitProfile.of(java.util.Map.of(
                PlayerHabit.SHIELD_TURTLE, 0.90F,
                PlayerHabit.AERIAL_KITER, 0.75F,
                PlayerHabit.TRAP_ENGINEER, 0.60F));
        var syn = new com.alex.mycelialmind.entity.ai.brain.core.HiveSynapticWeights();
        var htn = new com.alex.mycelialmind.entity.ai.brain.core.HiveHtnMethodWeights();
        assertTrue(HiveSquadComposer.primeSynapticAndHtnWeights(
                syn,
                htn,
                true,
                HiveCampaignDirector.HiveCampaignOperation.PINCER_ASSAULT,
                StimulusType.PROJECTILE,
                2,
                PlayerHabit.SHIELD_TURTLE,
                profile,
                false));
        assertTrue(htn.getWeight("ASSAULT_REFUGE", "shield_breach") > 1.05F);
        assertTrue(htn.getWeight("PREPARE_AMBUSH", "stealth_flank_ambush") > 1.05F);
        assertTrue(htn.getWeight("HUNT_PLAYER", "aerial_intercept") > 1.05F);

        var decSyn = new com.alex.mycelialmind.entity.ai.brain.core.HiveSynapticWeights();
        var decHtn = new com.alex.mycelialmind.entity.ai.brain.core.HiveHtnMethodWeights();
        assertTrue(HiveSquadComposer.primeSynapticAndHtnWeights(
                decSyn,
                decHtn,
                true,
                HiveCampaignDirector.HiveCampaignOperation.PINCER_ASSAULT,
                StimulusType.PROJECTILE,
                2,
                PlayerHabit.SHIELD_TURTLE,
                profile,
                true));
        assertTrue(decHtn.getWeight("HUNT_PLAYER", "aerial_intercept") < 1.0F);
    }
}
