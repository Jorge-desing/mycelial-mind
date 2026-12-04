package com.alex.mycelialmind.entity.ai.brain.core;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Deferred geometry-first pathfinding helper enforcing TPS preservation:
 * pre-filters candidate positions using cheap distance, vertical delta, hazard clearance,
 * and basic walkability checks BEFORE issuing a single throttled {@code PathNavigation#moveTo}
 * call per cooldown window.
 */
public final class HiveDeferredPathfinder {
    public static final String COOLDOWN_KEY = "deferred_path_cd";
    public static final int DEFAULT_PATH_COOLDOWN_TICKS = 10;

    public record Candidate(BlockPos pos, double score) {
    }

    private HiveDeferredPathfinder() {
    }

    public static List<BlockPos> generateFlankCandidates(
            BlockPos targetPos, BlockPos mobPos, boolean preferRight, int ringRadius) {
        List<BlockPos> candidates = new ArrayList<>(6);
        int radius = Math.max(2, ringRadius);
        double dx = mobPos.getX() - targetPos.getX();
        double dz = mobPos.getZ() - targetPos.getZ();
        double baseAngle = Math.atan2(dz, dx);
        double sign = preferRight ? 1.0D : -1.0D;
        double[] offsets = {
                sign * 1.15D,
                sign * 1.57D,
                sign * 2.05D,
                -sign * 1.57D,
                sign * 0.65D,
                Math.PI
        };
        for (double off : offsets) {
            double ang = baseAngle + off;
            int cx = targetPos.getX() + (int) Math.round(Math.cos(ang) * radius);
            int cz = targetPos.getZ() + (int) Math.round(Math.sin(ang) * radius);
            candidates.add(new BlockPos(cx, targetPos.getY(), cz));
        }
        return candidates;
    }

    public static List<BlockPos> generateCoverCandidates(
            BlockPos mobPos, BlockPos hazardPos, int radius) {
        List<BlockPos> candidates = new ArrayList<>(6);
        int r = Math.max(3, radius);
        double dx = mobPos.getX() - hazardPos.getX();
        double dz = mobPos.getZ() - hazardPos.getZ();
        double awayAngle = (dx * dx + dz * dz) > 0.01D ? Math.atan2(dz, dx) : 0.0D;
        double[] spread = {0.0D, 0.55D, -0.55D, 1.10D, -1.10D, Math.PI * 0.5D};
        for (double off : spread) {
            double ang = awayAngle + off;
            int cx = mobPos.getX() + (int) Math.round(Math.cos(ang) * r);
            int cz = mobPos.getZ() + (int) Math.round(Math.sin(ang) * r);
            candidates.add(new BlockPos(cx, mobPos.getY(), cz));
        }
        return candidates;
    }

    @Nullable
    public static BlockPos selectBestGeometricCandidate(
            double originX,
            double originY,
            double originZ,
            List<BlockPos> candidates,
            double idealDist,
            double maxDeltaY,
            Predicate<BlockPos> walkableCheck,
            @Nullable BlockPos hazardPos,
            double hazardAvoidRadius) {
        if (candidates == null || candidates.isEmpty()) {
            return null;
        }
        Predicate<BlockPos> safeWalkable = walkableCheck != null ? walkableCheck : pos -> true;
        double safeHazardRadiusSq = hazardAvoidRadius > 0.0D ? hazardAvoidRadius * hazardAvoidRadius : 0.0D;
        BlockPos best = null;
        double bestScore = -Double.MAX_VALUE;

        for (BlockPos candidate : candidates) {
            if (candidate == null) {
                continue;
            }
            if (Math.abs((candidate.getY() + 0.0D) - originY) > maxDeltaY) {
                continue;
            }
            if (!safeWalkable.test(candidate)) {
                continue;
            }
            double dist = Math.hypot((candidate.getX() + 0.5D) - originX, (candidate.getZ() + 0.5D) - originZ);
            double distPenalty = Math.abs(dist - idealDist);
            double hazardPenalty = 0.0D;
            if (hazardPos != null && safeHazardRadiusSq > 0.0D) {
                double hSq = candidate.distSqr(hazardPos);
                if (hSq < safeHazardRadiusSq) {
                    hazardPenalty = (Math.sqrt(safeHazardRadiusSq) - Math.sqrt(hSq)) * 2.5D;
                }
            }
            double score = 10.0D - distPenalty - hazardPenalty;
            if (score > bestScore) {
                bestScore = score;
                best = candidate;
            }
        }
        return best;
    }

    @SuppressWarnings("deprecation")
    public static boolean isWalkableColumn(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) {
            return false;
        }
        BlockState floor = level.getBlockState(pos.below());
        if (!floor.isSolid()) {
            return false;
        }
        BlockState feet = level.getBlockState(pos);
        BlockState head = level.getBlockState(pos.above());
        return !feet.isSolid() && !head.isSolid();
    }

    public static boolean tryNavigateDeferred(
            Mob mob, BlockPos target, double speed, int cooldownTicks, long gameTime) {
        if (mob == null || target == null) {
            return false;
        }
        if (mob instanceof HiveBrainOwner<?> owner && owner.getHiveBrain() != null) {
            HiveBrainBlackboard bb = owner.getHiveBrain().getBlackboard();
            if (bb.isOnCooldown(COOLDOWN_KEY, gameTime)) {
                return false;
            }
            bb.setCooldown(COOLDOWN_KEY, gameTime, Math.max(1, cooldownTicks));
        }
        return mob.getNavigation().moveTo(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D, speed);
    }
}
