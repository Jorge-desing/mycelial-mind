package com.alex.mycelialmind.entity.ai.brain.hive;

import com.alex.mycelialmind.entity.AcidSpitterEntity;
import com.alex.mycelialmind.entity.BurrowerEntity;
import com.alex.mycelialmind.entity.ChitinBruteEntity;
import com.alex.mycelialmind.entity.ColonyWardenEntity;
import com.alex.mycelialmind.entity.MycelialMob;
import com.alex.mycelialmind.entity.MycelialStalkerEntity;
import com.alex.mycelialmind.entity.PyroShroomEntity;
import com.alex.mycelialmind.entity.SporeArchitectEntity;
import com.alex.mycelialmind.entity.SporeRaptorEntity;
import com.alex.mycelialmind.entity.SporelingEntity;
import com.alex.mycelialmind.entity.SynapseWeaverEntity;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBehaviour;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrain;
import com.alex.mycelialmind.entity.ai.brain.core.HiveDeferredPathfinder;
import com.alex.mycelialmind.entity.ai.brain.core.HiveHtnDomains;
import com.alex.mycelialmind.entity.ai.brain.core.HiveHtnExecutorBehaviour;
import com.alex.mycelialmind.entity.ai.brain.core.HiveHtnWorldState;
import com.alex.mycelialmind.entity.ai.brain.core.HiveResourceChannel;
import com.alex.mycelialmind.entity.ai.brain.core.HiveSquadBlackboard;
import com.alex.mycelialmind.hive.HiveBlackboard;
import com.alex.mycelialmind.hive.HiveHabitProfile;
import com.alex.mycelialmind.hive.PlayerHabit;
import com.alex.mycelialmind.registry.ModMemoryTypes;
import com.mojang.datafixers.util.Pair;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;

/**
 * Factory supplying real Brain {@link HiveBehaviour} primitive handlers for hostile
 * {@link MycelialMob}s driven by {@link HiveHtnExecutorBehaviour}. Handlers write
 * {@link MemoryModuleType#WALK_TARGET} (never direct {@code moveTo}) via
 * {@link HiveDeferredPathfinder} and read shared squad targets without extra raytraces.
 */
public final class HiveHtnBehaviours {
    private HiveHtnBehaviours() {}

    public static String resolveArchetypeId(MycelialMob mob) {
        if (mob instanceof MycelialStalkerEntity) return HiveHtnDomains.ID_STALKER;
        if (mob instanceof ChitinBruteEntity) return HiveHtnDomains.ID_BRUTE;
        if (mob instanceof AcidSpitterEntity) return HiveHtnDomains.ID_SPITTER;
        if (mob instanceof BurrowerEntity) return HiveHtnDomains.ID_BURROWER;
        if (mob instanceof PyroShroomEntity) return HiveHtnDomains.ID_PYRO;
        if (mob instanceof SynapseWeaverEntity) return HiveHtnDomains.ID_WEAVER;
        if (mob instanceof SporeArchitectEntity) return HiveHtnDomains.ID_ARCHITECT;
        if (mob instanceof ColonyWardenEntity) return HiveHtnDomains.ID_WARDEN;
        if (mob instanceof SporelingEntity) return HiveHtnDomains.ID_SPORELING;
        if (mob instanceof SporeRaptorEntity) return HiveHtnDomains.ID_RAPTOR;
        return HiveHtnDomains.ID_DEFAULT_HOSTILE;
    }

    public static HiveHtnWorldState buildHostileWorldState(
            ServerLevel level, MycelialMob entity, @Nullable HiveBrain<MycelialMob> brain, long gameTime) {
        LivingEntity target = entity.getTarget();
        boolean hasLosTarget = target != null && target.isAlive() && entity.hasLineOfSight(target);
        boolean hasSharedTarget = brain != null && brain.hasMemory(ModMemoryTypes.SHARED_TARGET_POS.get());
        float healthRatio = entity.getMaxHealth() > 0.0F
                ? Math.max(0.0F, Math.min(1.0F, entity.getHealth() / entity.getMaxHealth()))
                : 1.0F;
        Integer alliesMem = brain != null ? brain.getMemory(ModMemoryTypes.NEARBY_ALLY_COUNT.get()) : null;
        int nearbyAllies = alliesMem != null ? alliesMem : 0;
        boolean hasNode = brain != null && brain.hasMemory(ModMemoryTypes.NEAREST_NODE_POS.get());
        boolean nearPylon = brain != null && brain.hasMemory(ModMemoryTypes.NEAREST_PYLON_POS.get());
        float trauma = HiveBlackboard.getInfluenceMap(level)
                .sample(entity.blockPosition())
                .trauma();
        float sensoryConf = brain != null ? brain.getSensoryCortex().getHighestConfidence(gameTime) : 0.0F;
        var squadRole = HiveSquadBlackboard.getAssignedRole(level, entity.getUUID());
        boolean fractured = HiveSquadBlackboard.isMemberFractured(level, entity.getUUID(), gameTime);
        int bwTier = HiveBlackboard.getCognitiveBandwidth(level).tier().ordinal();
        String campaignOp = HiveBlackboard.getActiveCampaignOperation(level).name();
        HiveBlackboard.PredictiveSnapshot predSnap = HiveBlackboard.getPredictiveSnapshot(level);
        HiveHabitProfile habitProfile =
                predSnap.habitProfile() != null ? predSnap.habitProfile() : HiveHabitProfile.EMPTY;

        return new HiveHtnWorldState()
                .set(HiveHtnWorldState.KEY_ARCHETYPE, resolveArchetypeId(entity))
                .set(
                        HiveHtnWorldState.KEY_HAS_TARGET,
                        hasLosTarget || hasSharedTarget || (target != null && target.isAlive()))
                .set(HiveHtnWorldState.KEY_SENSORY_CONF, sensoryConf)
                .set(HiveHtnWorldState.KEY_HP_RATIO, healthRatio)
                .set(HiveHtnWorldState.KEY_NEARBY_ALLIES, nearbyAllies)
                .set(HiveHtnWorldState.KEY_NEAR_PYLON, nearPylon)
                .set(HiveHtnWorldState.KEY_HAS_NODE, hasNode)
                .set(HiveHtnWorldState.KEY_DESYNCED, entity.isDesynced())
                .set(HiveHtnWorldState.KEY_FRENZY, entity.isFrenzyActive())
                .set(HiveHtnWorldState.KEY_FRACTURED, fractured)
                .set(HiveHtnWorldState.KEY_TRAUMA, trauma)
                .set(HiveHtnWorldState.KEY_BANDWIDTH_TIER, bwTier)
                .set(HiveHtnWorldState.KEY_SQUAD_ROLE, squadRole != null ? squadRole.name() : "")
                .set(HiveHtnWorldState.KEY_CAMPAIGN_OP, campaignOp)
                .set(
                        HiveHtnWorldState.KEY_PREDICTED_STIMULUS,
                        predSnap.predictedStimulus() != null
                                ? predSnap.predictedStimulus().id()
                                : "")
                .set(HiveHtnWorldState.KEY_PREDICTION_ORDER, predSnap.predictionOrder())
                .set(HiveHtnWorldState.KEY_COGNITIVE_SHOCK, predSnap.cognitiveShockActive())
                .set(
                        HiveHtnWorldState.KEY_DOMINANT_HABIT,
                        predSnap.dominantHabit() != null
                                ? predSnap.dominantHabit().name()
                                : "")
                .set(HiveHtnWorldState.KEY_HABIT_SHIELD, habitProfile.weight(PlayerHabit.SHIELD_TURTLE))
                .set(HiveHtnWorldState.KEY_HABIT_AERIAL, habitProfile.weight(PlayerHabit.AERIAL_KITER))
                .set(HiveHtnWorldState.KEY_HABIT_TRAP, habitProfile.weight(PlayerHabit.TRAP_ENGINEER))
                .set(HiveHtnWorldState.KEY_HABIT_MEDIC, habitProfile.weight(PlayerHabit.COMBAT_MEDIC))
                .set(HiveHtnWorldState.KEY_HABIT_MOBILITY, habitProfile.weight(PlayerHabit.HIGH_MOBILITY))
                .set(HiveHtnWorldState.KEY_HABIT_BASTION, habitProfile.weight(PlayerHabit.BASTION_BUILDER))
                .set(HiveHtnWorldState.KEY_HABIT_SHADOW, habitProfile.weight(PlayerHabit.SHADOW_INFILTRATOR));
    }

    public static HiveHtnExecutorBehaviour<MycelialMob> createHostileExecutor(MycelialMob mob) {
        String arch = resolveArchetypeId(mob);
        HiveHtnExecutorBehaviour<MycelialMob> exec = new HiveHtnExecutorBehaviour<MycelialMob>()
                .withArchetypeId(arch)
                .withWorldStateSupplier((lvl, e) -> buildHostileWorldState(lvl, e, e.getHiveBrain(), lvl.getGameTime()))
                .withOutcomeFeedback((lvl, rootId, success, gameTime) -> {
                    var activeOp = HiveBlackboard.getActiveCampaignOperation(lvl);
                    if (activeOp.htnDirectiveHint().equals(rootId)) {
                        com.alex.mycelialmind.hive.HiveMindSavedData.get(lvl)
                                .getCampaignDirector()
                                .recordHtnFieldFeedback(activeOp, success, gameTime);
                    }
                });
        exec.registerHandler("FLANK_RING", new FlankRingBehaviour());
        exec.registerHandler("CONVERGE_STRIKE", new ConvergeStrikeBehaviour());
        exec.registerHandler("BREAK_LOS", new BreakLosBehaviour());
        exec.registerHandler("REGROUP_NODE", new RegroupNodeBehaviour());
        exec.registerHandler("PROBE_DEFENSE", new ProbeDefenseBehaviour());
        exec.registerHandler("JAM_OR_BREACH", new JamOrBreachBehaviour());
        exec.registerHandler("INVESTIGATE_CONTACT", new InvestigateContactBehaviour());
        exec.registerHandler("SIGNAL_DISTRACTION", new SignalDistractionBehaviour());
        exec.registerHandler("COUNTER_PRESSURE", new CounterPressureBehaviour());
        exec.registerHandler("KEEP_RANGE", new KeepRangeBehaviour());
        exec.registerHandler("SUPPORT_ALLY", new SupportAllyBehaviour());
        exec.registerHandler("SURFACE_BEHIND_TARGET", new SurfaceBehindTargetBehaviour());
        exec.registerHandler("ORBIT_ELEVATED", new OrbitElevatedBehaviour());
        exec.registerHandler("DIVE_BALLAST_STRIKE", new DiveBallastStrikeBehaviour());
        return exec;
    }

    @Nullable
    private static BlockPos resolveObjectivePos(ServerLevel level, MycelialMob mob, long gameTime) {
        LivingEntity target = mob.getTarget();
        if (target != null && target.isAlive()) {
            return target.blockPosition();
        }
        var shared = HiveSquadBlackboard.readSharedTarget(level, mob.getUUID(), gameTime);
        if (shared != null) {
            return shared.targetPos();
        }
        return HiveBrainBridge.getSharedTargetPos(mob);
    }

    private static void writeWalkTarget(MycelialMob mob, BlockPos dest, float speed, int closeEnough) {
        if (dest != null) {
            mob.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(dest, speed, closeEnough));
        }
    }

    private abstract static class WalkPrimitiveBehaviour extends HiveBehaviour<MycelialMob> {
        protected WalkPrimitiveBehaviour() {
            requireChannels(HiveResourceChannel.MOVE);
            channelPriority(35);
            runFor(mob -> 45);
        }

        @Override
        protected List<Pair<MemoryModuleType<?>, MemoryStatus>> getMemoryRequirements() {
            return List.of();
        }

        @Override
        protected boolean shouldKeepRunning(MycelialMob mob) {
            return !mob.isDesynced() || allowsWhileDesynced();
        }

        protected boolean allowsWhileDesynced() {
            return false;
        }

        protected final void chaseTargetOrObjective(
                ServerLevel level, MycelialMob mob, long gameTime, float speed, int closeEnough, boolean fallback) {
            LivingEntity target = mob.getTarget();
            if (target != null && target.isAlive()) {
                mob.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, target);
                writeWalkTarget(mob, target.blockPosition(), speed, closeEnough);
            } else if (fallback) {
                BlockPos obj = resolveObjectivePos(level, mob, gameTime);
                writeWalkTarget(mob, obj, 1.15F, 1);
            }
        }
    }

    private static final class FlankRingBehaviour extends WalkPrimitiveBehaviour {
        @Override
        protected void start(ServerLevel level, MycelialMob mob, long gameTime) {
            BlockPos targetPos = resolveObjectivePos(level, mob, gameTime);
            if (targetPos == null) {
                return;
            }
            boolean preferRight = (mob.getId() & 1) == 0;
            List<BlockPos> candidates =
                    HiveDeferredPathfinder.generateFlankCandidates(targetPos, mob.blockPosition(), preferRight, 5);
            BlockPos pylonPos = HiveBrainBridge.getNearestPylonPos(mob);
            BlockPos best = HiveDeferredPathfinder.selectBestGeometricCandidate(
                    mob.getX(),
                    mob.getY(),
                    mob.getZ(),
                    candidates,
                    5.0D,
                    3.0D,
                    pos -> HiveDeferredPathfinder.isWalkableColumn(level, pos),
                    pylonPos,
                    8.0D);
            writeWalkTarget(mob, best != null ? best : targetPos, 1.15F, 1);
        }
    }

    private static final class ConvergeStrikeBehaviour extends WalkPrimitiveBehaviour {
        ConvergeStrikeBehaviour() {
            requireChannels(HiveResourceChannel.MOVE, HiveResourceChannel.COMBAT);
            channelPriority(45);
        }

        @Override
        protected void start(ServerLevel level, MycelialMob mob, long gameTime) {
            chaseTargetOrObjective(level, mob, gameTime, 1.20F, 0, true);
        }
    }

    private static final class BreakLosBehaviour extends WalkPrimitiveBehaviour {
        @Override
        protected boolean allowsWhileDesynced() {
            return true;
        }

        @Override
        protected void start(ServerLevel level, MycelialMob mob, long gameTime) {
            BlockPos hazard = resolveObjectivePos(level, mob, gameTime);
            if (hazard == null) {
                hazard = HiveBrainBridge.getNearestPylonPos(mob);
            }
            if (hazard == null) {
                return;
            }
            List<BlockPos> cover = HiveDeferredPathfinder.generateCoverCandidates(mob.blockPosition(), hazard, 6);
            BlockPos best = HiveDeferredPathfinder.selectBestGeometricCandidate(
                    mob.getX(),
                    mob.getY(),
                    mob.getZ(),
                    cover,
                    6.0D,
                    3.0D,
                    pos -> HiveDeferredPathfinder.isWalkableColumn(level, pos),
                    hazard,
                    8.0D);
            if (best != null) {
                writeWalkTarget(mob, best, 1.22F, 1);
            }
        }
    }

    private static final class RegroupNodeBehaviour extends WalkPrimitiveBehaviour {
        @Override
        protected boolean allowsWhileDesynced() {
            return true;
        }

        @Override
        protected void start(ServerLevel level, MycelialMob mob, long gameTime) {
            BlockPos node = HiveBrainBridge.getNearestNodePos(mob);
            if (node != null) {
                writeWalkTarget(mob, node, 1.15F, 2);
            }
        }
    }

    private static final class ProbeDefenseBehaviour extends WalkPrimitiveBehaviour {
        @Override
        protected void start(ServerLevel level, MycelialMob mob, long gameTime) {
            BlockPos pylon = HiveBrainBridge.getNearestPylonPos(mob);
            BlockPos targetPos = pylon != null ? pylon : resolveObjectivePos(level, mob, gameTime);
            if (targetPos != null) {
                List<BlockPos> ring =
                        HiveDeferredPathfinder.generateFlankCandidates(targetPos, mob.blockPosition(), true, 9);
                BlockPos best = HiveDeferredPathfinder.selectBestGeometricCandidate(
                        mob.getX(),
                        mob.getY(),
                        mob.getZ(),
                        ring,
                        8.0D,
                        3.0D,
                        pos -> HiveDeferredPathfinder.isWalkableColumn(level, pos),
                        null,
                        0.0D);
                writeWalkTarget(mob, best != null ? best : targetPos, 1.05F, 2);
            }
        }
    }

    private static final class JamOrBreachBehaviour extends WalkPrimitiveBehaviour {
        JamOrBreachBehaviour() {
            requireChannels(HiveResourceChannel.MOVE, HiveResourceChannel.ABILITY);
            channelPriority(50);
        }

        @Override
        protected void start(ServerLevel level, MycelialMob mob, long gameTime) {
            BlockPos pylon = HiveBrainBridge.getNearestPylonPos(mob);
            if (pylon != null) {
                writeWalkTarget(mob, pylon, 1.18F, 2);
            }
        }
    }

    private static final class InvestigateContactBehaviour extends WalkPrimitiveBehaviour {
        @Override
        protected void start(ServerLevel level, MycelialMob mob, long gameTime) {
            BlockPos obj = resolveObjectivePos(level, mob, gameTime);
            if (obj != null) {
                writeWalkTarget(mob, obj, 1.02F, 2);
            }
        }
    }

    private static final class SignalDistractionBehaviour extends WalkPrimitiveBehaviour {
        SignalDistractionBehaviour() {
            runFor(mob -> 25);
        }

        @Override
        protected void start(ServerLevel level, MycelialMob mob, long gameTime) {
            HiveSquadBlackboard.arriveAtBarrier(level, mob.getUUID(), "HOLD_AMBUSH_COVER", gameTime);
        }
    }

    private static final class CounterPressureBehaviour extends WalkPrimitiveBehaviour {
        CounterPressureBehaviour() {
            requireChannels(HiveResourceChannel.MOVE, HiveResourceChannel.COMBAT);
            channelPriority(40);
        }

        @Override
        protected void start(ServerLevel level, MycelialMob mob, long gameTime) {
            chaseTargetOrObjective(level, mob, gameTime, 1.15F, 1, false);
        }
    }

    private static final class KeepRangeBehaviour extends WalkPrimitiveBehaviour {
        @Override
        protected void start(ServerLevel level, MycelialMob mob, long gameTime) {
            BlockPos targetPos = resolveObjectivePos(level, mob, gameTime);
            if (targetPos == null) {
                return;
            }
            List<BlockPos> candidates =
                    HiveDeferredPathfinder.generateCoverCandidates(mob.blockPosition(), targetPos, 8);
            BlockPos best = HiveDeferredPathfinder.selectBestGeometricCandidate(
                    mob.getX(),
                    mob.getY(),
                    mob.getZ(),
                    candidates,
                    8.0D,
                    3.0D,
                    pos -> HiveDeferredPathfinder.isWalkableColumn(level, pos),
                    targetPos,
                    9.0D);
            if (best != null) {
                writeWalkTarget(mob, best, 1.12F, 1);
            }
        }
    }

    private static final class SupportAllyBehaviour extends WalkPrimitiveBehaviour {
        @Override
        protected void start(ServerLevel level, MycelialMob mob, long gameTime) {
            BlockPos supportPos = mob.getBrain()
                    .getMemory(ModMemoryTypes.WEAVER_SUPPORT_POS.get())
                    .orElse(null);
            if (supportPos != null) {
                writeWalkTarget(mob, supportPos, 1.08F, 3);
            }
        }
    }

    private static final class SurfaceBehindTargetBehaviour extends WalkPrimitiveBehaviour {
        @Override
        protected void start(ServerLevel level, MycelialMob mob, long gameTime) {
            BlockPos targetPos = resolveObjectivePos(level, mob, gameTime);
            if (targetPos == null) {
                return;
            }
            List<BlockPos> behind =
                    HiveDeferredPathfinder.generateFlankCandidates(targetPos, mob.blockPosition(), false, 4);
            BlockPos best = HiveDeferredPathfinder.selectBestGeometricCandidate(
                    mob.getX(),
                    mob.getY(),
                    mob.getZ(),
                    behind,
                    4.0D,
                    3.0D,
                    pos -> HiveDeferredPathfinder.isWalkableColumn(level, pos),
                    null,
                    0.0D);
            writeWalkTarget(mob, best != null ? best : targetPos, 1.18F, 1);
        }
    }

    private static final class OrbitElevatedBehaviour extends WalkPrimitiveBehaviour {
        @Override
        protected void start(ServerLevel level, MycelialMob mob, long gameTime) {
            BlockPos obj = resolveObjectivePos(level, mob, gameTime);
            if (obj == null) {
                return;
            }
            if (mob instanceof SporeRaptorEntity raptor) {
                raptor.requestHtnOrbit(obj);
            }
            writeWalkTarget(mob, obj.above(8), 1.15F, 2);
        }
    }

    private static final class DiveBallastStrikeBehaviour extends WalkPrimitiveBehaviour {
        DiveBallastStrikeBehaviour() {
            requireChannels(HiveResourceChannel.MOVE, HiveResourceChannel.COMBAT);
            channelPriority(55);
        }

        @Override
        protected void start(ServerLevel level, MycelialMob mob, long gameTime) {
            BlockPos obj = resolveObjectivePos(level, mob, gameTime);
            if (obj == null) {
                return;
            }
            if (mob instanceof SporeRaptorEntity raptor) {
                raptor.requestHtnDive(obj);
            }
            writeWalkTarget(mob, obj, 1.35F, 1);
        }
    }
}
