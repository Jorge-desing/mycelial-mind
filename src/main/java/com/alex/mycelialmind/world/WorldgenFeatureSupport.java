package com.alex.mycelialmind.world;

import com.alex.mycelialmind.hive.HiveProgressionTier;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.world.structure.StructureProgressionPolicy;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Shared worldgen block placement and terrain-probing helpers for mycelial features.
 */
public final class WorldgenFeatureSupport {
    private WorldgenFeatureSupport() {}

    public record SharedMycelialBlocks(
            BlockState mycelium,
            BlockState stone,
            BlockState archBrick,
            BlockState chitinPillar,
            BlockState amberVein) {
        public static SharedMycelialBlocks create(@Nullable BlockPos sourceNode) {
            return new SharedMycelialBlocks(
                    sourceNode == null
                            ? ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState()
                            : Blocks.STONE.defaultBlockState(),
                    ModBlocks.MYCELIAL_STONE.get().defaultBlockState(),
                    ModBlocks.MYCELIAL_ARCH_BRICK.get().defaultBlockState(),
                    ModBlocks.CHITIN_PILLAR.get().defaultBlockState(),
                    ModBlocks.LUMINESCENT_AMBER_VEIN.get().defaultBlockState());
        }
    }

    @Nullable
    public static BlockPos findVerticalCandidate(
            int x, int baseY, int z, int maxDeltaY, Predicate<BlockPos> condition) {
        for (int step = 0; step <= maxDeltaY; step++) {
            int[] offsets = step == 0 ? new int[] {0} : new int[] {step, -step};
            for (int dy : offsets) {
                BlockPos cand = new BlockPos(x, baseY + dy, z);
                if (condition.test(cand)) {
                    return cand;
                }
            }
        }
        return null;
    }

    @Nullable
    public static BlockPos findSurfaceFloor(WorldGenLevel level, int x, int baseY, int z, int maxDeltaY) {
        return findVerticalCandidate(
                x,
                baseY,
                z,
                maxDeltaY,
                p -> !level.isOutsideBuildHeight(p)
                        && !level.isOutsideBuildHeight(p.above())
                        && isSafeToOverwrite(level, p)
                        && level.getFluidState(p).isEmpty()
                        && level.getBlockState(p).isFaceSturdy(level, p, Direction.UP)
                        && isOpenAirOrReplaceable(level, p.above()));
    }

    @FunctionalInterface
    public interface FeatureGenerator {
        boolean generate(WorldGenLevel level, BlockPos origin, RandomSource random);
    }

    public static boolean placeSurfaceFeature(
            FeaturePlaceContext<NoneFeatureConfiguration> context,
            ToIntFunction<HiveProgressionTier> minSpawnDistanceFn,
            FeatureGenerator generator) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        HiveProgressionTier tier = StructureProgressionPolicy.resolveTier(level);
        return canPassSurfacePlacementGates(level, origin, minSpawnDistanceFn.applyAsInt(tier))
                && generator.generate(level, origin, context.random());
    }

    public static boolean canPassSurfacePlacementGates(WorldGenLevel level, BlockPos origin, int minSpawnDist) {
        if (TerrainPlacementPolicy.isExcludedSurfaceBiome(level, origin)
                || TerrainPlacementPolicy.isNearVanillaSurfaceStructure(level, origin, 1)) {
            return false;
        }
        if (minSpawnDist > 0 && level.getLevel() instanceof ServerLevel serverLevel) {
            BlockPos spawn = serverLevel.getSharedSpawnPos();
            return !TerrainPlacementPolicy.isWithinSpawnSafeZone(
                    origin.getX(), origin.getZ(), spawn.getX(), spawn.getZ(), minSpawnDist);
        }
        return true;
    }

    public static boolean isDrySturdySurfaceOrigin(WorldGenLevel level, BlockPos origin) {
        BlockPos ground = origin.below();
        if (level.isOutsideBuildHeight(ground)) {
            return false;
        }
        BlockState groundState = level.getBlockState(ground);
        return !groundState.liquid()
                && level.getFluidState(origin).isEmpty()
                && level.getFluidState(ground).isEmpty()
                && groundState.isFaceSturdy(level, ground, Direction.UP);
    }

    public static boolean isDryReplaceablePosition(LevelAccessor level, BlockPos pos) {
        if (level.getBlockEntity(pos) != null) {
            return false;
        }
        BlockState existing = level.getBlockState(pos);
        return (existing.isAir() || existing.canBeReplaced())
                && existing.getFluidState().isEmpty();
    }

    public static void anchorBaseDown(WorldGenLevel level, BlockPos startPos, int maxDepth, BlockState fill) {
        TerrainPlacementPolicy.anchorOrganicFoundation(
                level, startPos, maxDepth, fill, null, pos -> isSafeToOverwrite(level, pos));
    }

    public static boolean safeSetBlock(WorldGenLevel level, BlockPos pos, BlockState state) {
        return isSafeToOverwrite(level, pos) && level.setBlock(pos, state, 2);
    }

    public static boolean isSafeToOverwrite(WorldGenLevel level, BlockPos pos) {
        if (level.isOutsideBuildHeight(pos) || level.getBlockEntity(pos) != null) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (state.getDestroySpeed(level, pos) < 0.0F) {
            return false;
        }
        return !state.is(ModBlocks.PURIFICATION_PYLON.get())
                && !state.is(ModBlocks.HIVE_ALTAR.get())
                && !state.is(ModBlocks.MATRIARCH_ALTAR.get())
                && !state.is(ModBlocks.MYCELIAL_RIFT.get())
                && !state.is(ModBlocks.SOVEREIGN_NEXUS.get())
                && !state.is(ModBlocks.RECLAIMED_BLOOM.get());
    }

    public static boolean isOpenAirOrReplaceable(WorldGenLevel level, BlockPos pos) {
        if (level.isOutsideBuildHeight(pos) || level.getBlockEntity(pos) != null) {
            return false;
        }
        if (!level.getFluidState(pos).isEmpty()) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return state.isAir() || state.canBeReplaced();
    }
}
