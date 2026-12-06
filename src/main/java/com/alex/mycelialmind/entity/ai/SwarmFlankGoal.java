package com.alex.mycelialmind.entity.ai;

import com.alex.mycelialmind.entity.BurrowerEntity;
import com.alex.mycelialmind.entity.MycelialMob;
import com.alex.mycelialmind.entity.MycelialStalkerEntity;
import com.alex.mycelialmind.entity.ai.brain.core.HiveDeferredPathfinder;
import com.alex.mycelialmind.entity.ai.brain.core.HiveHtnGate;
import com.alex.mycelialmind.entity.ai.brain.core.HiveSquadBlackboard;
import com.alex.mycelialmind.hive.HiveSwarmCoordinator;
import com.alex.mycelialmind.hive.SwarmRole;
import com.alex.mycelialmind.hive.SynapticCommandSystem;
import com.alex.mycelialmind.registry.ModMemoryTypes;
import com.alex.mycelialmind.registry.ModSounds;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/**
 * Coordinates pincer flanking, dorsal ambush cueing, retreat cutoff,
 * Phalanx escort positioning, and desync scatter for MycelialMobs.
 */
public class SwarmFlankGoal extends Goal {
    private final MycelialMob mob;
    private final double speedModifier;
    private long lastAmbushCueTick = -100L;

    public SwarmFlankGoal(MycelialMob mob, double speedModifier) {
        this.mob = mob;
        this.speedModifier = speedModifier;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = mob.getTarget();
        if (target == null || !target.isAlive() || !mob.canAttack(target)) {
            return false;
        }
        double distSq = mob.distanceToSqr(target);
        if (mob.isDesynced()) {
            return distSq <= 256.0D;
        }
        if (mob.level() instanceof ServerLevel serverLevel) {
            if (HiveHtnGate.hasActivePrimitive(mob, "BREAK_LOS", serverLevel.getGameTime())) {
                return false;
            }
            if (HiveHtnGate.hasActivePrimitive(mob, "FLANK_RING", serverLevel.getGameTime())
                    && distSq > 9.0D
                    && distSq <= 256.0D) {
                return true;
            }
            HiveSquadBlackboard.SquadTacticalRole squadRole =
                    HiveSquadBlackboard.getAssignedRole(serverLevel, mob.getUUID());
            if (squadRole != null) {
                if (squadRole == HiveSquadBlackboard.SquadTacticalRole.VANGUARD) {
                    return mob.isPhalanxActive() && distSq > 9.0D && distSq <= 256.0D;
                }
                if (squadRole == HiveSquadBlackboard.SquadTacticalRole.FLANKER
                        || squadRole == HiveSquadBlackboard.SquadTacticalRole.BREACHER) {
                    return distSq > 16.0D && distSq <= 256.0D;
                }
                return false;
            }
        }
        SwarmRole role = HiveSwarmCoordinator.assignRole(mob);
        if (role == SwarmRole.FRONT_ANCHOR) {
            return mob.isPhalanxActive() && distSq > 9.0D && distSq <= 256.0D;
        }
        if (role != SwarmRole.FLANK_LEFT && role != SwarmRole.FLANK_RIGHT) {
            return false;
        }
        return distSq > 16.0D && distSq <= 256.0D;
    }

    @Override
    public void tick() {
        LivingEntity target = mob.getTarget();
        if (target == null) {
            return;
        }
        long now = mob.level().getGameTime();
        if (!mob.isDesynced()
                && mob.getCommandRole() != SynapticCommandSystem.CommandRole.NONE
                && (mob instanceof MycelialStalkerEntity || mob instanceof BurrowerEntity)
                && SynapticCommandSystem.isOutsideTargetFov(
                        target.position(), target.getLookAngle(), mob.position(), 0.15D)) {
            if (now - lastAmbushCueTick >= 60L) {
                lastAmbushCueTick = now;
                mob.level()
                        .playSound(
                                null,
                                mob.blockPosition(),
                                ModSounds.SWARM_FLANK_CALL.get(),
                                SoundSource.HOSTILE,
                                0.75F,
                                1.35F);
            }
        }
        if (mob instanceof MycelialStalkerEntity) {
            BlockPos stalkerPos = mob.getBrain()
                    .getMemory(ModMemoryTypes.STALKER_FLANK_POS.get())
                    .orElse(null);
            if (stalkerPos != null) {
                HiveDeferredPathfinder.tryNavigateDeferred(
                        mob, stalkerPos, speedModifier, HiveDeferredPathfinder.DEFAULT_PATH_COOLDOWN_TICKS, now);
                return;
            }
        }
        if (mob.level() instanceof ServerLevel serverLevel) {
            boolean preferRight = (mob.getId() & 1) == 0;
            List<BlockPos> candidates = HiveDeferredPathfinder.generateFlankCandidates(
                    target.blockPosition(), mob.blockPosition(), preferRight, 5);
            BlockPos pylonPos = mob.getBrain()
                    .getMemory(ModMemoryTypes.NEAREST_PYLON_POS.get())
                    .orElse(null);
            BlockPos best = HiveDeferredPathfinder.selectBestGeometricCandidate(
                    mob.getX(),
                    mob.getY(),
                    mob.getZ(),
                    candidates,
                    5.5D,
                    3.0D,
                    pos -> HiveDeferredPathfinder.isWalkableColumn(serverLevel, pos),
                    pylonPos,
                    8.0D);
            if (best == null) {
                Vec3 fallback = HiveSwarmCoordinator.computeSwarmApproachPos(mob, target);
                best = BlockPos.containing(fallback.x, target.getY(), fallback.z);
            }
            HiveDeferredPathfinder.tryNavigateDeferred(
                    mob, best, speedModifier, HiveDeferredPathfinder.DEFAULT_PATH_COOLDOWN_TICKS, now);
            return;
        }
        Vec3 flankPos = HiveSwarmCoordinator.computeSwarmApproachPos(mob, target);
        mob.getNavigation().moveTo(flankPos.x, target.getY(), flankPos.z, speedModifier);
    }
}
