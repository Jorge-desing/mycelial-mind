package com.alex.mycelialmind;

import com.alex.mycelialmind.entity.MycelialMob;
import com.alex.mycelialmind.entity.ai.HiveAiBlackboard;
import com.alex.mycelialmind.entity.ai.HiveTacticalTree;
import com.alex.mycelialmind.entity.ai.brain.behaviour.AvoidEntity;
import com.alex.mycelialmind.entity.ai.brain.behaviour.FleeTarget;
import com.alex.mycelialmind.entity.ai.brain.behaviour.ReactToUnreachableTarget;
import com.alex.mycelialmind.entity.ai.brain.behaviour.StrafeTarget;
import com.alex.mycelialmind.entity.ai.brain.btree.HiveBehaviorTree;
import com.alex.mycelialmind.entity.ai.brain.btree.HiveBtDynamicGuardSelector;
import com.alex.mycelialmind.entity.ai.brain.btree.HiveBtLeafTask;
import com.alex.mycelialmind.entity.ai.brain.btree.HiveBtSelector;
import com.alex.mycelialmind.entity.ai.brain.btree.HiveBtSequence;
import com.alex.mycelialmind.entity.ai.brain.btree.HiveBtStatus;
import com.alex.mycelialmind.entity.ai.brain.core.AllApplicableBehaviours;
import com.alex.mycelialmind.entity.ai.brain.core.CustomBehaviour;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainBlackboard;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainGovernor;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainKey;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainScheduler;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainSignal;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainSnapshot;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainTrace;
import com.alex.mycelialmind.entity.ai.brain.core.HiveDeferredPathfinder;
import com.alex.mycelialmind.entity.ai.brain.core.HiveHtnPlanner;
import com.alex.mycelialmind.entity.ai.brain.core.HiveHtnTask;
import com.alex.mycelialmind.entity.ai.brain.core.HiveHtnWorldState;
import com.alex.mycelialmind.entity.ai.brain.core.HiveResourceArbiter;
import com.alex.mycelialmind.entity.ai.brain.core.HiveResourceChannel;
import com.alex.mycelialmind.entity.ai.brain.core.HiveSensoryCortex;
import com.alex.mycelialmind.entity.ai.brain.core.HiveSquadBlackboard;
import com.alex.mycelialmind.entity.ai.brain.core.HiveSynapticWeights;
import com.alex.mycelialmind.entity.ai.brain.core.HiveTacticalPlanner;
import com.alex.mycelialmind.entity.ai.brain.core.UtilitySelectorBehaviour;
import com.alex.mycelialmind.entity.ai.brain.sensor.IncomingProjectilesSensor;
import com.alex.mycelialmind.entity.ai.brain.steering.HiveContextSteering;
import com.alex.mycelialmind.entity.ai.brain.steering.HiveSteeringEngine;
import com.alex.mycelialmind.hive.EvolutionRank;
import com.alex.mycelialmind.hive.HiveDoctrine;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HiveBrainEngineUnitTest {

    @Test
    void sensorSchedulingAlwaysRunsInitiallyAndRespectsScanRate() {
        assertTrue(HiveBrainScheduler.shouldRunSensor(0L, HiveBrainScheduler.INITIAL_TICK_SENTINEL));
        assertTrue(HiveBrainScheduler.shouldRunSensor(100L, HiveBrainScheduler.INITIAL_TICK_SENTINEL));

        long next = HiveBrainScheduler.computeNextTickTime(100L, 20);
        assertEquals(120L, next);
        assertFalse(HiveBrainScheduler.shouldRunSensor(100L, next));
        assertFalse(HiveBrainScheduler.shouldRunSensor(119L, next));
        assertTrue(HiveBrainScheduler.shouldRunSensor(120L, next));
        assertTrue(HiveBrainScheduler.shouldRunSensor(150L, next));

        // Clamps zero/negative scan rates to at least 1 tick and protects against Long.MAX_VALUE overflow
        assertEquals(11L, HiveBrainScheduler.computeNextTickTime(10L, 0));
        assertEquals(11L, HiveBrainScheduler.computeNextTickTime(10L, -5));
        assertEquals(Long.MAX_VALUE, HiveBrainScheduler.computeNextTickTime(Long.MAX_VALUE - 5L, 20));
    }

    @Test
    void cooldownAndTimeoutBoundsHandleNoTimeoutAndOverflow() {
        assertFalse(HiveBrainScheduler.isOnCooldown(0L, HiveBrainScheduler.INITIAL_TICK_SENTINEL));

        long cooldownEnd = HiveBrainScheduler.computeCooldownFinishedAt(50L, 40);
        assertEquals(90L, cooldownEnd);
        assertTrue(HiveBrainScheduler.isOnCooldown(50L, cooldownEnd));
        assertTrue(HiveBrainScheduler.isOnCooldown(89L, cooldownEnd));
        assertFalse(HiveBrainScheduler.isOnCooldown(90L, cooldownEnd));

        assertEquals(HiveBrainScheduler.INITIAL_TICK_SENTINEL,
                HiveBrainScheduler.computeCooldownFinishedAt(50L, 0));
        assertEquals(HiveBrainScheduler.INITIAL_TICK_SENTINEL,
                HiveBrainScheduler.computeCooldownFinishedAt(50L, -10));
        assertEquals(Long.MAX_VALUE,
                HiveBrainScheduler.computeCooldownFinishedAt(Long.MAX_VALUE - 2L, 10));

        // Timeout handling including Integer.MAX_VALUE (noTimeout) and zero runtime
        long noTimeoutEnd = HiveBrainScheduler.computeEndTimestamp(100L, Integer.MAX_VALUE);
        assertEquals(Long.MAX_VALUE, noTimeoutEnd);
        assertFalse(HiveBrainScheduler.isTimedOut(Long.MAX_VALUE, noTimeoutEnd));

        long zeroEnd = HiveBrainScheduler.computeEndTimestamp(100L, 0);
        assertEquals(100L, zeroEnd);
        assertFalse(HiveBrainScheduler.isTimedOut(100L, zeroEnd));
        assertTrue(HiveBrainScheduler.isTimedOut(101L, zeroEnd));

        long clampedNegEnd = HiveBrainScheduler.computeEndTimestamp(100L, -5);
        assertEquals(100L, clampedNegEnd);
        assertEquals(Long.MAX_VALUE, HiveBrainScheduler.computeEndTimestamp(Long.MAX_VALUE - 3L, 10));
    }

    @Test
    void weightedSelectionAndSequentialProgressionAreDeterministic() {
        assertEquals(-1, HiveBrainScheduler.selectWeightedIndex(null, 0));
        assertEquals(-1, HiveBrainScheduler.selectWeightedIndex(new int[0], 0));
        assertEquals(-1, HiveBrainScheduler.selectWeightedIndex(new int[]{0, -3, 0}, 5));

        int[] weights = {1, 0, 3, -2, 2}; // total positive weight = 6 (indices 0:[0], 2:[1,2,3], 4:[4,5])
        assertEquals(0, HiveBrainScheduler.selectWeightedIndex(weights, 0));
        assertEquals(2, HiveBrainScheduler.selectWeightedIndex(weights, 1));
        assertEquals(2, HiveBrainScheduler.selectWeightedIndex(weights, 3));
        assertEquals(4, HiveBrainScheduler.selectWeightedIndex(weights, 4));
        assertEquals(4, HiveBrainScheduler.selectWeightedIndex(weights, 5));
        assertEquals(0, HiveBrainScheduler.selectWeightedIndex(weights, 6));
        assertTrue(HiveBrainScheduler.selectWeightedIndex(weights, Integer.MIN_VALUE) >= 0);

        assertEquals(-1, HiveBrainScheduler.nextSequentialIndex(0, 0));
        assertEquals(1, HiveBrainScheduler.nextSequentialIndex(0, 3));
        assertEquals(2, HiveBrainScheduler.nextSequentialIndex(1, 3));
        assertEquals(-1, HiveBrainScheduler.nextSequentialIndex(2, 3));
    }

    @Test
    void incomingProjectilesSensorHeadingHelperDistinguishesApproachingAndRecedingProjectiles() {
        Vec3 entityPos = new Vec3(6.0D, 64.0D, 0.0D);
        Vec3 projPos = new Vec3(0.0D, 64.0D, 0.0D);

        assertTrue(IncomingProjectilesSensor.isProjectileHeadingToward(
                projPos, new Vec3(1.5D, 0.0D, 0.0D), entityPos, IncomingProjectilesSensor.DEFAULT_MIN_HEADING_DOT));
        assertFalse(IncomingProjectilesSensor.isProjectileHeadingToward(
                projPos, new Vec3(0.0D, 0.0D, 1.5D), entityPos, IncomingProjectilesSensor.DEFAULT_MIN_HEADING_DOT));
        assertFalse(IncomingProjectilesSensor.isProjectileHeadingToward(
                projPos, new Vec3(-1.5D, 0.0D, 0.0D), entityPos, IncomingProjectilesSensor.DEFAULT_MIN_HEADING_DOT));
        // Stationary / embedded projectile below speed squared threshold
        assertFalse(IncomingProjectilesSensor.isProjectileHeadingToward(
                projPos, new Vec3(0.1D, 0.0D, 0.0D), entityPos, IncomingProjectilesSensor.DEFAULT_MIN_HEADING_DOT));
        // Coincident position while in flight
        assertTrue(IncomingProjectilesSensor.isProjectileHeadingToward(
                entityPos, new Vec3(0.8D, 0.0D, 0.0D), entityPos, IncomingProjectilesSensor.DEFAULT_MIN_HEADING_DOT));
        assertFalse(IncomingProjectilesSensor.isProjectileHeadingToward(null, Vec3.ZERO, entityPos, 0.35D));
    }

    @Test
    void reactToUnreachableWindowHelperChecksExactBoundary() {
        assertFalse(ReactToUnreachableTarget.hasExceededUnreachableWindow(100L, 100L, 40L));
        assertFalse(ReactToUnreachableTarget.hasExceededUnreachableWindow(139L, 100L, 40L));
        assertTrue(ReactToUnreachableTarget.hasExceededUnreachableWindow(140L, 100L, 40L));
        assertTrue(ReactToUnreachableTarget.hasExceededUnreachableWindow(200L, 100L, 40L));
        assertFalse(ReactToUnreachableTarget.hasExceededUnreachableWindow(100L, -1L, 40L));
        assertFalse(ReactToUnreachableTarget.hasExceededUnreachableWindow(100L, 50L, -1L));
    }

    @Test
    void newBehavioursSensorsAndMemoryIdExposeConfiguredPropertiesAndFluentChains() {
        IncomingProjectilesSensor<MycelialMob> sensor = new IncomingProjectilesSensor<MycelialMob>()
                .setRadius(18.5D);
        assertEquals(18.5D, sensor.getRadius(), 1.0E-4D);
        sensor.setRadius(0.1D);
        assertEquals(1.0D, sensor.getRadius(), 1.0E-4D);

        ReactToUnreachableTarget<MycelialMob> react = new ReactToUnreachableTarget<MycelialMob>()
                .afterTicks(25L)
                .clearAttackTarget(true);
        assertEquals(25L, react.getUnreachableThresholdTicks());
        assertTrue(react.isClearAttackTarget());

        StrafeTarget<MycelialMob> strafe = new StrafeTarget<MycelialMob>()
                .strafeDistance(14.0F)
                .speedMod(1.15F);
        assertEquals(14.0F, strafe.getStrafeDistance(), 1.0E-4F);
        assertEquals(1.15F, strafe.getSpeedMod(), 1.0E-4F);

        AvoidEntity<MycelialMob> avoid = new AvoidEntity<MycelialMob>()
                .noCloserThan(9.5F)
                .speedModifier(1.3F);
        assertEquals(9.5F, avoid.getNoCloserThan(), 1.0E-4F);
        assertEquals(1.3F, avoid.getSpeedModifier(), 1.0E-4F);

        FleeTarget<MycelialMob> flee = new FleeTarget<MycelialMob>()
                .fleeDistance(15.0F)
                .speedModifier(1.4F);
        assertEquals(15.0F, flee.getFleeDistance(), 1.0E-4F);
        assertEquals(1.4F, flee.getSpeedModifier(), 1.0E-4F);

        assertEquals(0.35D, IncomingProjectilesSensor.DEFAULT_MIN_HEADING_DOT, 1.0E-6D);
    }

    @Test
    void phasedSensorTicksDayWindowsAndUtilitySelectionWithHysteresisWorkDeterministically() {
        // Phased sensor offsets distribute entities across scanRate buckets without overflow
        assertEquals(101L, HiveBrainScheduler.computePhasedFirstTickTime(100L, 1, 7));
        assertEquals(101L, HiveBrainScheduler.computePhasedFirstTickTime(100L, 20, 0));
        assertEquals(106L, HiveBrainScheduler.computePhasedFirstTickTime(100L, 20, 5));
        assertEquals(118L, HiveBrainScheduler.computePhasedFirstTickTime(100L, 20, -3));
        assertEquals(Long.MAX_VALUE, HiveBrainScheduler.computePhasedFirstTickTime(Long.MAX_VALUE - 2L, 20, 5));

        // Minecraft 24000-tick day normalization and window matching (normal & overnight wrap)
        assertEquals(0, HiveBrainScheduler.normalizeDayTick(24000L));
        assertEquals(18000, HiveBrainScheduler.normalizeDayTick(-6000L));
        assertTrue(HiveBrainScheduler.isTickWithinWindow(6000, 1000, 12000));
        assertFalse(HiveBrainScheduler.isTickWithinWindow(13000, 1000, 12000));
        assertTrue(HiveBrainScheduler.isTickWithinWindow(23000, 22000, 2000));
        assertTrue(HiveBrainScheduler.isTickWithinWindow(500, 22000, 2000));
        assertFalse(HiveBrainScheduler.isTickWithinWindow(12000, 22000, 2000));

        // Utility selection with threshold, hysteresis bonus, NaN handling, and preemption
        assertEquals(-1, HiveBrainScheduler.selectHighestUtilityIndex(null, -1, 0.1F, 0.1F));
        assertEquals(-1, HiveBrainScheduler.selectHighestUtilityIndex(new float[]{0.05F, Float.NaN}, -1, 0.1F, 0.1F));

        float[] scores = {0.60F, 0.65F, Float.NaN};
        assertEquals(1, HiveBrainScheduler.selectHighestUtilityIndex(scores, -1, 0.1F, 0.10F));
        // Running index 0 gets +0.10 hysteresis (0.70 > 0.65), so it holds against 0.65
        assertEquals(0, HiveBrainScheduler.selectHighestUtilityIndex(scores, 0, 0.1F, 0.10F));
        // Once index 1 exceeds 0.70 (0.75 > 0.70), it preempts index 0
        scores[1] = 0.75F;
        assertEquals(1, HiveBrainScheduler.selectHighestUtilityIndex(scores, 0, 0.1F, 0.10F));
        // Running index below minThreshold gets NO hysteresis rescue
        scores[0] = 0.05F;
        scores[1] = 0.12F;
        assertEquals(1, HiveBrainScheduler.selectHighestUtilityIndex(scores, 0, 0.10F, 0.50F));
    }

    @Test
    void utilitySelectorAndReactiveAllApplicableExposeFluentConfiguration() {
        var b1 = new CustomBehaviour<MycelialMob>(mob -> {});
        var b2 = new CustomBehaviour<MycelialMob>(mob -> {});

        var selector = new UtilitySelectorBehaviour<MycelialMob>()
                .minScoreThreshold(0.05F)
                .hysteresisBonus(0.15F)
                .continuousPreemption(false)
                .add(b1, mob -> 0.5F)
                .add(b2, mob -> 0.8F);

        assertEquals(0.05F, selector.getMinScoreThreshold(), 1.0E-5F);
        assertEquals(0.15F, selector.getHysteresisBonus(), 1.0E-5F);
        assertFalse(selector.isContinuousPreemption());
        assertEquals(2, selector.getChildBehaviours().size());

        var allDefault = new AllApplicableBehaviours<MycelialMob>(b1, b2);
        assertFalse(allDefault.isReEvaluateStoppedChildren());
        allDefault.reEvaluateStoppedChildren(true);
        assertTrue(allDefault.isReEvaluateStoppedChildren());
    }

    @Test
    void nativeBehaviorTreeCompositesPreemptAndTrackLifecycleWithoutExternalDeps() {
        final class TestBb {
            boolean highPriority = false;
            int stepCount = 0;
            int endedCount = 0;
            int activeBranch = 0;
        }

        TestBb bb = new TestBb();
        var highLeaf = new HiveBtLeafTask<TestBb>() {
            @Override
            protected HiveBtStatus run(TestBb state) {
                state.activeBranch = 1;
                state.stepCount++;
                return HiveBtStatus.RUNNING;
            }

            @Override
            protected void end(TestBb state) {
                state.endedCount++;
            }
        }.setGuard(state -> state.highPriority);

        var lowLeaf = new HiveBtLeafTask<TestBb>() {
            @Override
            protected HiveBtStatus run(TestBb state) {
                state.activeBranch = 2;
                state.stepCount++;
                return HiveBtStatus.RUNNING;
            }

            @Override
            protected void end(TestBb state) {
                state.endedCount++;
            }
        };

        var dynamic = new HiveBtDynamicGuardSelector<TestBb>()
                .addChild(highLeaf)
                .addChild(lowLeaf);
        var tree = new HiveBehaviorTree<>(dynamic, bb);

        assertEquals(HiveBtStatus.RUNNING, tree.step());
        assertEquals(2, bb.activeBranch);
        assertEquals(0, bb.endedCount);

        bb.highPriority = true;
        assertEquals(HiveBtStatus.RUNNING, tree.step());
        assertEquals(1, bb.activeBranch);
        assertEquals(1, bb.endedCount);

        tree.reset();
        assertEquals(2, bb.endedCount);
        assertEquals(HiveBtStatus.FRESH, tree.getStatus());

        // Sequence & Selector check
        int[] seqOrder = {0};
        var seq = new HiveBtSequence<TestBb>()
                .addChild(new HiveBtLeafTask<>() {
                    @Override
                    protected HiveBtStatus run(TestBb state) {
                        seqOrder[0] += 1;
                        return HiveBtStatus.SUCCEEDED;
                    }
                })
                .addChild(new HiveBtLeafTask<>() {
                    @Override
                    protected HiveBtStatus run(TestBb state) {
                        seqOrder[0] += 10;
                        return HiveBtStatus.SUCCEEDED;
                    }
                });
        var selector = new HiveBtSelector<TestBb>()
                .addChild(new HiveBtLeafTask<TestBb>() {
                    @Override
                    protected HiveBtStatus run(TestBb state) {
                        return HiveBtStatus.FAILED;
                    }
                })
                .addChild(seq);
        assertEquals(HiveBtStatus.SUCCEEDED, new HiveBehaviorTree<>(selector, bb).step());
        assertEquals(11, seqOrder[0]);
    }

    @Test
    void nativeSteeringEngineProducesBoundedSeparationArrivePursuitRepulsionAndAttackSlots() {
        double[] nx = {2.0D};
        double[] nz = {0.0D};
        Vec3 sep = HiveSteeringEngine.computeSeparation(0.0D, 0.0D, nx, nz, 1, 8.0D, 4.0D);
        assertTrue(sep.x < 0.0D && Math.abs(sep.z) < 1.0E-6D);

        Vec3 coh = HiveSteeringEngine.computeCohesion(0.0D, 0.0D, nx, nz, 1, 2.0D);
        assertEquals(2.0D, coh.x, 1.0E-5D);

        Vec3 arriveFar = HiveSteeringEngine.computeArrive(
                0.0D, 0.0D, 0.0D, 0.0D, 10.0D, 0.0D, 0.6D, 3.5D, 2.2D, 4.0D, 0.15D);
        assertEquals(4.0D, arriveFar.x, 1.0E-5D);

        Vec3 arriveInside = HiveSteeringEngine.computeArrive(
                0.0D, 0.0D, 0.0D, 0.0D, 0.2D, 0.0D, 0.6D, 3.5D, 2.2D, 4.0D, 0.15D);
        assertEquals(0.0D, arriveInside.length(), 1.0E-6D);

        Vec3 pursuit = HiveSteeringEngine.computePursuit(0.0D, 0.0D, 5.0D, 0.0D, 0.0D, 1.0D, 2.0D, 3.0D);
        assertTrue(pursuit.x > 0.0D && pursuit.z > 0.0D);

        Vec3 evade = HiveSteeringEngine.computeEvade(0.0D, 0.0D, 5.0D, 0.0D, 0.0D, 1.0D, 2.0D, 3.0D);
        assertTrue(evade.x < 0.0D && evade.z < 0.0D);

        Vec3 pylonRepel = HiveSteeringEngine.computePylonRepulsion(3.0D, 0.0D, 0.0D, 0.0D, 6.0D, 1.0D);
        assertEquals(0.5D, pylonRepel.x, 1.0E-5D);

        Vec3 slot0 = HiveSteeringEngine.computeAttackSlotPosition(10.0D, 64.0D, 10.0D, 0, 4, 2.0D, 0.0D);
        Vec3 slot1 = HiveSteeringEngine.computeAttackSlotPosition(10.0D, 64.0D, 10.0D, 1, 4, 2.0D, 0.0D);
        assertEquals(12.0D, slot0.x, 1.0E-5D);
        assertEquals(12.0D, slot1.z, 1.0E-5D);

        Vec3 blended = HiveSteeringEngine.computeBlendedSwarmSteering(
                true, 0.0D, 0.0D, 0.0D, 0.0D, 8.0D, 0.0D,
                nx, nz, new double[]{0.0D}, new double[]{0.0D}, 1,
                true, 0.0D, 2.0D, 2.2D);
        assertTrue(blended.length() <= 2.2001D);
    }

    @Test
    void lodTickingAndTacticalTreeDoctrineTraumaAndGrudgeSignalsWorkCleanly() {
        assertTrue(HiveBrainScheduler.shouldTickBrainWithLod(0L, 5, 13L, false, false));
        assertTrue(HiveBrainScheduler.shouldTickBrainWithLod(10L, 5, 13L, true, false));
        assertTrue(HiveBrainScheduler.shouldTickBrainWithLod(10L, 5, 13L, false, true));
        assertTrue(HiveBrainScheduler.shouldTickBrainWithLod(10L, 3, 13L, false, false)); // (13+3)%4==0
        assertFalse(HiveBrainScheduler.shouldTickBrainWithLod(10L, 2, 13L, false, false)); // (13+2)%4==1

        HiveAiBlackboard bb = new HiveAiBlackboard();
        bb.hasTarget = true;
        bb.distToTarget = 8.0F;
        bb.health01 = 0.80F;
        float baseCharge = HiveTacticalTree.scoreCharge(bb);

        bb.doctrine = HiveDoctrine.SIEGE_ASSAULT;
        bb.hasTargetGrudge = true;
        bb.evolutionRank = EvolutionRank.ELITE;
        assertTrue(HiveTacticalTree.scoreCharge(bb) > baseCharge);

        bb.hasNearestNode = true;
        bb.health01 = 0.35F;
        float baseRegroup = HiveTacticalTree.scoreRegroup(bb);
        bb.doctrine = HiveDoctrine.RECOVERY;
        bb.influenceTrauma01 = 0.80F;
        assertTrue(HiveTacticalTree.scoreRegroup(bb) > baseRegroup);
    }

    @Test
    void hiveBrainKeyBlackboardTtlCooldownsAndNbtRoundTripWorkWithoutRegistryBootstrap() {
        HiveBrainKey<String> ephemeralKey = HiveBrainKey.of("test_ephemeral_tag", String.class);
        HiveBrainKey<Integer> intKey = HiveBrainKey.persistentInt("test_persistent_kills");
        HiveBrainKey<String> strKey = HiveBrainKey.persistentString("test_persistent_note");
        HiveBrainKey<BlockPos> posKey = HiveBrainKey.persistentBlockPos("test_persistent_anchor");
        HiveBrainKey<UUID> uuidKey = HiveBrainKey.persistentUuid("test_persistent_target");

        HiveBrainBlackboard board = new HiveBrainBlackboard();
        board.set(ephemeralKey, "temp");
        board.set(intKey, 7);
        board.setExpiring(strKey, "alert", 20, 100L);
        BlockPos anchor = new BlockPos(12, 64, -8);
        UUID targetId = UUID.fromString("12345678-1234-5678-9abc-123456789abc");
        board.set(posKey, anchor);
        board.set(uuidKey, targetId);
        board.setCooldown("slam", 100L, 40);

        assertEquals("temp", board.get(ephemeralKey, 100L));
        assertEquals(7, board.get(intKey, 100L));
        assertEquals("alert", board.get(strKey, 119L));
        assertTrue(board.isOnCooldown("slam", 100L));
        assertEquals(40L, board.getRemainingCooldown("slam", 100L));
        assertEquals(1, board.getActiveCooldownCount(100L));

        CompoundTag saved = board.saveToNbt(new CompoundTag(), 110L);
        HiveBrainBlackboard reloaded = new HiveBrainBlackboard();
        reloaded.loadFromNbt(saved);

        assertNull(reloaded.get(ephemeralKey, 110L));
        assertEquals(7, reloaded.get(intKey, 110L));
        assertEquals("alert", reloaded.get(strKey, 119L));
        assertNull(reloaded.get(strKey, 120L));
        assertEquals(anchor, reloaded.get(posKey, 200L));
        assertEquals(targetId, reloaded.get(uuidKey, 200L));
        assertTrue(reloaded.isOnCooldown("slam", 110L));
        assertEquals(30L, reloaded.getRemainingCooldown("slam", 110L));
        assertFalse(reloaded.isOnCooldown("slam", 140L));

        assertEquals(0, reloaded.pruneExpired(200L)); // get/isOnCooldown already lazily pruned expired entries
        reloaded.setExpiring(ephemeralKey, "x", 5, 200L);
        reloaded.setCooldown("temp_cd", 200L, 5);
        assertEquals(2, reloaded.pruneExpired(205L));
        reloaded.remove(posKey);
        assertFalse(reloaded.has(posKey, 200L));
    }

    @Test
    void hiveBrainSignalFactoriesLodWakeWindowAndSnapshotFormatWorkDeterministically() {
        BlockPos origin = new BlockPos(5, 70, -3);
        HiveBrainSignal acoustic = HiveBrainSignal.acousticPulse(origin, null, Float.NaN, 150L);
        assertEquals(HiveBrainSignal.SignalType.ACOUSTIC_PULSE, acoustic.type());
        assertEquals(origin, acoustic.sourcePos());
        assertEquals(0.0F, acoustic.intensity());
        assertFalse(acoustic.urgent());
        assertEquals("acoustic", acoustic.tag());

        HiveBrainSignal desync = HiveBrainSignal.desyncTriggered(100, 200L);
        assertEquals(HiveBrainSignal.SignalType.DESYNC_TRIGGERED, desync.type());
        assertTrue(desync.urgent());
        assertEquals(100.0F, desync.intensity());

        long wakeUntil = HiveBrainScheduler.computeLodWakeUntil(100L, 40);
        assertEquals(140L, wakeUntil);
        assertEquals(HiveBrainScheduler.INITIAL_TICK_SENTINEL, HiveBrainScheduler.computeLodWakeUntil(100L, 0));
        assertEquals(Long.MAX_VALUE, HiveBrainScheduler.computeLodWakeUntil(Long.MAX_VALUE - 5L, 40));

        // entityId=2, gameTime=139 -> (139+2)%4=1 (normally throttled), but woken until 140
        assertTrue(HiveBrainScheduler.shouldTickBrainWithLod(10L, 2, 139L, wakeUntil, false, false));
        assertFalse(HiveBrainScheduler.shouldTickBrainWithLod(10L, 2, 141L, wakeUntil, false, false));

        HiveBrainSnapshot snapshot = new HiveBrainSnapshot(
                "", null, 12L, 50L, 6L, 3L, null, "", List.of("fight:Melee"), 2, 4, true);
        String formatted = snapshot.formatCompact();
        assertTrue(formatted.contains("act=none"));
        assertTrue(formatted.contains("prof=default"));
        assertTrue(formatted.contains("sig=3 (NONE)"));
        assertTrue(formatted.contains("cd=2"));
        assertTrue(formatted.contains("lodSkip=6"));
        assertTrue(formatted.contains("PAUSED"));
    }

    @Test
    void hiveResourceChannelArbiterPreemptsLowerPriorityAndReleasesCleanly() {
        HiveResourceArbiter arbiter = new HiveResourceArbiter();
        Object low = new Object();
        Object conflict = new Object();
        Object high = new Object();

        int moveLookMask = HiveResourceChannel.maskOf(HiveResourceChannel.MOVE, HiveResourceChannel.LOOK);
        assertEquals("MOVE|LOOK", HiveResourceChannel.formatMask(moveLookMask));

        assertTrue(arbiter.acquire(low, moveLookMask, 1, null));
        assertEquals(low, arbiter.getOwner(HiveResourceChannel.MOVE));
        assertEquals(low, arbiter.getOwner(HiveResourceChannel.LOOK));
        assertFalse(arbiter.canAcquire(conflict, HiveResourceChannel.MOVE.bit(), 1));
        assertFalse(arbiter.acquire(conflict, HiveResourceChannel.MOVE.bit(), 1, null));

        List<Object> displaced = new ArrayList<>();
        assertTrue(arbiter.acquire(high, HiveResourceChannel.MOVE.bit(), 5, displaced::add));
        assertEquals(1, displaced.size());
        assertEquals(low, displaced.get(0));
        assertEquals(high, arbiter.getOwner(HiveResourceChannel.MOVE));
        assertNull(arbiter.getOwner(HiveResourceChannel.LOOK));

        arbiter.release(high);
        assertEquals(0, arbiter.occupiedMask());
        assertEquals("NONE", arbiter.formatOccupied());
    }

    @Test
    void hiveBrainTraceRingBufferMaintainsChronologicalOrderAndCapacity() {
        HiveBrainTrace trace = new HiveBrainTrace(4);
        assertEquals(4, trace.capacity());
        assertEquals(0, trace.size());
        assertNull(trace.latest());

        for (int i = 0; i < 6; i++) {
            trace.record(100L + i, HiveBrainTrace.EventKind.SIGNAL, "ev_" + i);
        }

        assertEquals(4, trace.size());
        List<HiveBrainTrace.Entry> entries = trace.recentEntries();
        assertEquals(4, entries.size());
        assertEquals("ev_2", entries.get(0).detail());
        assertEquals("ev_3", entries.get(1).detail());
        assertEquals("ev_4", entries.get(2).detail());
        assertEquals("ev_5", entries.get(3).detail());
        assertEquals("ev_5", trace.latest().detail());
        assertTrue(trace.latest().format().contains("[t=105] SIGNAL: ev_5"));

        trace.clear();
        assertEquals(0, trace.size());
        assertNull(trace.latest());
    }

    @Test
    void hiveBrainSchedulerLodMultiplierSupportsFullCadenceAndDeepSleep() {
        // Multiplier 0 disables LOD throttling cleanly
        for (long t = 0L; t < 8L; t++) {
            assertTrue(HiveBrainScheduler.shouldTickBrainWithLod(
                    10L, 2, t, HiveBrainScheduler.INITIAL_TICK_SENTINEL, 0, false, false));
        }

        // Multiplier 1 = 1-in-4; Multiplier 2 = 1-in-8
        assertTrue(HiveBrainScheduler.shouldTickBrainWithLod(
                10L, 1, 11L, HiveBrainScheduler.INITIAL_TICK_SENTINEL, 1, false, false));
        assertFalse(HiveBrainScheduler.shouldTickBrainWithLod(
                10L, 1, 11L, HiveBrainScheduler.INITIAL_TICK_SENTINEL, 2, false, false));
        assertTrue(HiveBrainScheduler.shouldTickBrainWithLod(
                10L, 1, 15L, HiveBrainScheduler.INITIAL_TICK_SENTINEL, 2, false, false));
    }

    @Test
    void sensoryCortexTracksMultimodalContactsDecaysConfidenceAndPredictsPosition() {
        HiveSensoryCortex cortex = new HiveSensoryCortex();
        UUID playerId = UUID.randomUUID();
        cortex.recordContact(
                playerId, 10.0D, 64.0D, 20.0D,
                0.5D, 0.0D, 0.0D,
                1.0F, HiveSensoryCortex.Modality.VISUAL, 100L, false);
        assertEquals(1, cortex.contactCount());

        HiveSensoryCortex.Contact top = cortex.getStrongestContact(100L);
        double[] predicted = HiveSensoryCortex.predictPosition(top, 106L);
        assertEquals(13.0D, predicted[0], 1.0E-4D);
        assertEquals(20.0D, predicted[2], 1.0E-4D);

        float decayed = top.effectiveConfidence(140L);
        assertTrue(decayed < 1.0F && decayed > 0.3F);

        cortex.markDecoyAt(10.0D, 64.0D, 20.0D, 2.0D, 140L);
        assertTrue(cortex.getStrongestContact(140L).decoySuspected());

        int pruned = cortex.decayAll(500L);
        assertEquals(1, pruned);
        assertEquals(0, cortex.contactCount());
    }

    @Test
    void synapticWeightsReinforceDecayInheritAndCorruptDeterministically() {
        HiveSynapticWeights donor = new HiveSynapticWeights();
        donor.reinforce(HiveSynapticWeights.TacticalAxis.FLANK, 3.0F);
        assertTrue(donor.getWeight(HiveSynapticWeights.TacticalAxis.FLANK) > 1.4F);
        assertEquals(HiveSynapticWeights.TacticalAxis.FLANK, donor.dominantAxis());

        HiveSynapticWeights receiver = new HiveSynapticWeights();
        assertTrue(receiver.absorbInheritance(donor, 0.50F, false));
        assertTrue(receiver.getWeight(HiveSynapticWeights.TacticalAxis.FLANK) > 1.15F);
        assertEquals(1, receiver.generation());

        HiveSynapticWeights deceived = new HiveSynapticWeights();
        assertTrue(deceived.absorbInheritance(donor, 0.50F, true));
        assertTrue(deceived.getWeight(HiveSynapticWeights.TacticalAxis.FLANK) < 1.0F);
        assertEquals(0, deceived.generation());

        CompoundTag stateTag = new CompoundTag();
        receiver.saveToNbt(stateTag);
        HiveSynapticWeights restored = new HiveSynapticWeights();
        restored.loadFromNbt(stateTag);
        assertEquals(receiver.getWeight(HiveSynapticWeights.TacticalAxis.FLANK),
                restored.getWeight(HiveSynapticWeights.TacticalAxis.FLANK), 1.0E-4F);
        assertEquals(1, restored.generation());

        restored.applyHomeostaticDecay(0.5F);
        assertTrue(restored.getWeight(HiveSynapticWeights.TacticalAxis.FLANK)
                < receiver.getWeight(HiveSynapticWeights.TacticalAxis.FLANK));
    }

    @Test
    void tacticalPlannerSelectsPlansAdvancesStepsAndHandlesInterrupts() {
        HiveSynapticWeights weights = new HiveSynapticWeights();
        weights.reinforce(HiveSynapticWeights.TacticalAxis.FLANK, 2.5F);
        HiveTacticalPlanner planner = new HiveTacticalPlanner();

        HiveTacticalPlanner.PlanContext pincerCtx = new HiveTacticalPlanner.PlanContext(
                true, 1.0F, 0.90F, 3, true, false, false, false, 0.0F, weights);
        assertTrue(planner.selectPlan(pincerCtx, 100L));
        assertEquals(HiveTacticalPlanner.PlanId.PINCER_CONVERGENCE, planner.getActivePlanId());
        assertEquals(HiveTacticalPlanner.StepKind.FLANK_RING, planner.getCurrentStep());
        assertEquals(3, planner.getStepCount());

        assertEquals(HiveTacticalPlanner.OUTCOME_IN_PROGRESS, planner.advanceStep(101L, true, false));
        assertEquals(HiveTacticalPlanner.StepKind.SIGNAL_DISTRACTION, planner.getCurrentStep());
        assertEquals(HiveTacticalPlanner.OUTCOME_IN_PROGRESS, planner.advanceStep(102L, true, false));
        assertEquals(HiveTacticalPlanner.OUTCOME_SUCCESS, planner.advanceStep(103L, true, false));
        assertEquals(HiveTacticalPlanner.PlanId.NONE, planner.getActivePlanId());
        assertEquals(1L, planner.getCompletedPlans());

        HiveTacticalPlanner.PlanContext searchCtx = new HiveTacticalPlanner.PlanContext(
                false, 0.65F, 0.85F, 0, false, false, false, false, 0.0F, weights);
        assertTrue(planner.selectPlan(searchCtx, 130L));
        assertEquals(HiveTacticalPlanner.PlanId.SENSORY_SEARCH, planner.getActivePlanId());
        assertTrue(planner.interruptAndClear(135L, "desync"));
        assertEquals(1L, planner.getAbortedPlans());
        assertEquals(HiveTacticalPlanner.PlanId.NONE, planner.getActivePlanId());
    }

    @Test
    void contextSteeringResolves2DHazardAvoidanceAnd3DAltitudeClearance() {
        double[] hx = {5.0D};
        double[] hy = {64.0D};
        double[] hz = {0.0D};
        double[] hr = {6.0D};

        Vec3 dir2d = HiveContextSteering.computeContextDirection2D(
                0.0D, 0.0D, 10.0D, 0.0D,
                hx, hz, hr, 1,
                null, null, 0, 0.0F);
        assertTrue(dir2d.lengthSqr() > 0.95D && dir2d.lengthSqr() < 1.05D);
        // Should steer laterally/away from direct central hazard rather than straight into +X
        assertTrue(Math.abs(dir2d.z) > 0.1D || dir2d.x < 0.95D);

        Vec3 dir3d = HiveContextSteering.computeContextDirection3D(
                0.0D, 64.0D, 0.0D,
                10.0D, 64.0D, 0.0D,
                hx, hy, hz, hr, 1, 2.0D);
        assertTrue(dir3d.lengthSqr() > 0.95D && dir3d.lengthSqr() < 1.05D);
        assertTrue(dir3d.y > 0.2D, "3D context steering must lift over horizontal hazard");
    }

    @Test
    void brainGovernorScalesLodUnderBudgetPressureWithoutStarvingHighPriority() {
        assertEquals(1, HiveBrainGovernor.computeGovernorLodMultiplier(20, 48, 96, false, false));
        assertEquals(1, HiveBrainGovernor.computeGovernorLodMultiplier(60, 48, 96, true, false));
        assertEquals(1, HiveBrainGovernor.computeGovernorLodMultiplier(60, 48, 96, false, true));
        assertEquals(2, HiveBrainGovernor.computeGovernorLodMultiplier(60, 48, 96, false, false));
        assertEquals(2, HiveBrainGovernor.computeGovernorLodMultiplier(110, 48, 96, false, true));
        assertEquals(4, HiveBrainGovernor.computeGovernorLodMultiplier(110, 48, 96, false, false));
        assertEquals(1, HiveBrainGovernor.computeGovernorLodMultiplier(150, 48, 96, true, false));
    }

    @Test
    void utilitySelectorDefaultInertiaAndTimeSlicingPreventThrashing() {
        UtilitySelectorBehaviour<MycelialMob> selector = new UtilitySelectorBehaviour<>();
        assertEquals(UtilitySelectorBehaviour.RECOMMENDED_INERTIA_BONUS, selector.getHysteresisBonus(), 1.0E-5F);
        assertEquals(0.15F, selector.getHysteresisBonus(), 1.0E-5F);
        assertEquals(1, selector.getEvalIntervalTicks());

        selector.amortized();
        assertEquals(10, selector.getEvalIntervalTicks());

        // Current branch (index 0) at 0.55 + 0.15 inertia = 0.70 beats challenger at 0.65 (no thrash)
        float[] holdScores = {0.55F, 0.65F};
        assertEquals(0, HiveBrainScheduler.selectHighestUtilityIndex(
                holdScores, 0, selector.getMinScoreThreshold(), selector.getHysteresisBonus()));

        // Challenger reaching 0.80 > 0.70 wins cleanly
        float[] switchScores = {0.55F, 0.80F};
        assertEquals(1, HiveBrainScheduler.selectHighestUtilityIndex(
                switchScores, 0, selector.getMinScoreThreshold(), selector.getHysteresisBonus()));
    }

    @Test
    void htnPlannerDecomposesCompositeTasksAndSupportsBacktracking() {
        HiveHtnTask.HiveHtnDomain domain = HiveHtnTask.createDefaultHiveDomain();

        // ASSAULT_REFUGE when near pylon with breacher role -> probes, breaches, strikes
        HiveHtnWorldState assaultState = new HiveHtnWorldState()
                .set(HiveHtnWorldState.KEY_HAS_TARGET, true)
                .set(HiveHtnWorldState.KEY_NEAR_PYLON, true)
                .set(HiveHtnWorldState.KEY_HP_RATIO, 0.90F)
                .set(HiveHtnWorldState.KEY_NEARBY_ALLIES, 2)
                .set(HiveHtnWorldState.KEY_SQUAD_ROLE, "BREACHER");
        var assaultPlan = HiveHtnPlanner.planBest(domain, assaultState);
        assertFalse(assaultPlan.isEmpty());
        assertEquals("PROBE_DEFENSE", assaultPlan.peekFirst().id());

        // ASSAULT_REFUGE fallback method when target missing & sensory low -> empty vs backtracking
        HiveHtnWorldState ambushState = new HiveHtnWorldState()
                .set(HiveHtnWorldState.KEY_HAS_TARGET, true)
                .set(HiveHtnWorldState.KEY_NEAR_PYLON, false)
                .set(HiveHtnWorldState.KEY_HP_RATIO, 0.95F)
                .set(HiveHtnWorldState.KEY_NEARBY_ALLIES, 2)
                .set(HiveHtnWorldState.KEY_SQUAD_ROLE, "FLANKER");
        var ambushPlan = HiveHtnPlanner.planBest(domain, ambushState);
        assertTrue(ambushPlan.size() >= 2);
        assertEquals("MOVE_FLANK_SLOT", ambushPlan.peekFirst().id());

        // Replan gating: urgent signals trigger immediate replan; damage only when queue empty
        assertTrue(HiveHtnPlanner.shouldReplanOnSignal(HiveBrainSignal.SignalType.ALLY_ALERT, false));
        assertTrue(HiveHtnPlanner.shouldReplanOnSignal(HiveBrainSignal.SignalType.DESYNC_TRIGGERED, false));
        assertFalse(HiveHtnPlanner.shouldReplanOnSignal(HiveBrainSignal.SignalType.DAMAGE_TAKEN, false));
        assertTrue(HiveHtnPlanner.shouldReplanOnSignal(HiveBrainSignal.SignalType.DAMAGE_TAKEN, true));
    }

    @Test
    void squadRoleAllocatorBalancesVanguardFlankerRangedAndBreacher() {
        UUID u1 = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID u2 = UUID.fromString("00000000-0000-0000-0000-000000000002");
        UUID u3 = UUID.fromString("00000000-0000-0000-0000-000000000003");
        UUID u4 = UUID.fromString("00000000-0000-0000-0000-000000000004");
        List<HiveSquadBlackboard.MemberCandidate> squad = List.of(
                new HiveSquadBlackboard.MemberCandidate(u1, 100, false, false),
                new HiveSquadBlackboard.MemberCandidate(u2, 50, true, false),
                new HiveSquadBlackboard.MemberCandidate(u3, 40, false, true),
                new HiveSquadBlackboard.MemberCandidate(u4, 10, false, false)
        );
        var roles = HiveSquadBlackboard.assignRolesForMembers(squad);
        assertEquals(HiveSquadBlackboard.SquadTacticalRole.VANGUARD, roles.get(u1));
        assertEquals(HiveSquadBlackboard.SquadTacticalRole.RANGED_SUPPORT, roles.get(u2));
        assertEquals(HiveSquadBlackboard.SquadTacticalRole.BREACHER, roles.get(u3));
        assertEquals(HiveSquadBlackboard.SquadTacticalRole.FLANKER, roles.get(u4));
    }

    @Test
    void deferredPathfinderFiltersInvalidGeometryAndPreservesHazardClearance() {
        BlockPos mobPos = new BlockPos(0, 64, 0);
        BlockPos hazardPos = new BlockPos(5, 64, 0);
        List<BlockPos> candidates = List.of(
                new BlockPos(2, 72, 0),    // rejected by maxDeltaY (8 > 3)
                new BlockPos(4, 64, 0),    // too close to hazard (1m < 8m)
                new BlockPos(-6, 64, 0),   // walkable and far from hazard
                new BlockPos(10, 64, 10)   // blocked by walkable predicate
        );
        BlockPos chosen = HiveDeferredPathfinder.selectBestGeometricCandidate(
                mobPos.getX() + 0.5D, mobPos.getY(), mobPos.getZ() + 0.5D,
                candidates, 6.0D, 3.0D,
                pos -> !(pos.getX() == 10 && pos.getZ() == 10),
                hazardPos, 8.0D);
        assertEquals(new BlockPos(-6, 64, 0), chosen);
    }

    @Test
    void hiveHtnWorldStateCopyIsolationAndFormatQueueCompactWorkCleanly() {
        HiveHtnWorldState base = new HiveHtnWorldState()
                .set(HiveHtnWorldState.KEY_HAS_TARGET, true)
                .set(HiveHtnWorldState.KEY_HP_RATIO, 0.8F)
                .set(HiveHtnWorldState.KEY_NEARBY_ALLIES, 2);
        HiveHtnWorldState clone = base.copy();
        clone.set(HiveHtnWorldState.KEY_DESYNCED, true);
        clone.set(HiveHtnWorldState.KEY_HP_RATIO, 0.2F);

        assertFalse(base.getBool(HiveHtnWorldState.KEY_DESYNCED));
        assertEquals(0.8F, base.getFloat(HiveHtnWorldState.KEY_HP_RATIO, 0.0F), 1.0E-5F);
        assertTrue(clone.getBool(HiveHtnWorldState.KEY_DESYNCED));
        assertEquals(0.2F, clone.getFloat(HiveHtnWorldState.KEY_HP_RATIO, 1.0F), 1.0E-5F);

        assertEquals("EMPTY", HiveHtnPlanner.formatQueueCompact(null));
        var plan = HiveHtnPlanner.planBest(HiveHtnTask.createDefaultHiveDomain(), base);
        assertTrue(HiveHtnPlanner.formatQueueCompact(plan).contains("(rem="));
    }
}
