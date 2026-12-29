package com.alex.mycelialmind.world;

import com.alex.mycelialmind.config.MycelialConfig;
import com.alex.mycelialmind.event.MycelialOutbreakEvent;
import com.alex.mycelialmind.hive.HiveBlackboard;
import com.alex.mycelialmind.hive.HiveDoctrine;
import com.alex.mycelialmind.hive.HiveProgressionTier;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.util.perf.MycelialDirections;
import com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor;
import com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode;
import com.alex.mycelialmind.world.structure.StructureProgressionPolicy;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;

/** A rare surface opening, only when it can be joined to an existing cave outbreak. */
public final class SurfaceOutbreakFissure {
    private static final int[][] RING = {
        {2, 0}, {2, 1}, {2, 2}, {1, 2}, {0, 2}, {-1, 2}, {-2, 2}, {-2, 1},
        {-2, 0}, {-2, -1}, {-2, -2}, {-1, -2}, {0, -2}, {1, -2}, {2, -2}, {2, -1}
    };

    private SurfaceOutbreakFissure() {}

    public static boolean isBlockedByEpigenetics(StratumMode stratumMode) {
        return stratumMode == StratumMode.CAUTERIZED_SCAR;
    }

    public static String selectSurfaceMarkerBlockId(StratumMode stratumMode, HiveDoctrine doctrine) {
        if (stratumMode == StratumMode.HYPER_SATURATED) {
            return "mycelialmind:luminescent_amber_vein";
        }
        if (doctrine != null) {
            switch (doctrine) {
                case SIEGE_ASSAULT -> {
                    return "mycelialmind:spore_vent";
                }
                case RECOVERY -> {
                    return "mycelialmind:root_sap_moss";
                }
                case ADAPTIVE_HUNT -> {
                    return "mycelialmind:spore_bulb";
                }
                default -> {}
            }
        }
        return "mycelialmind:luminescent_amber_vein";
    }

    public static BlockState selectSurfaceMarkerState(StratumMode stratumMode, HiveDoctrine doctrine) {
        return switch (selectSurfaceMarkerBlockId(stratumMode, doctrine)) {
            case "mycelialmind:spore_vent" -> ModBlocks.SPORE_VENT.get().defaultBlockState();
            case "mycelialmind:root_sap_moss" -> ModBlocks.ROOT_SAP_MOSS.get().defaultBlockState();
            case "mycelialmind:spore_bulb" -> ModBlocks.SPORE_BULB.get().defaultBlockState();
            default -> ModBlocks.LUMINESCENT_AMBER_VEIN.get().defaultBlockState();
        };
    }

    public static boolean generate(
            WorldGenLevel level, BlockPos surface, RandomSource random, HiveProgressionTier tier) {
        if (!canGenerateSurfaceFissure(level, surface, tier) || !(level.getLevel() instanceof ServerLevel server)) {
            return false;
        }
        PurificationZoneTracker tracker = PurificationZoneTracker.get(server);
        if (hasProtectedAreaNear(tracker, surface)) {
            return false;
        }
        if (NeoForge.EVENT_BUS
                .post(new MycelialOutbreakEvent.SurfaceEmergence(level, surface, surface, false))
                .isCanceled()) {
            return false;
        }
        int rotation = random.nextInt(RING.length);
        List<BlockPos> route = buildProtectedSpiralRoute(level, tracker, surface, rotation);
        return route != null && connectRouteToCaveOutbreak(level, tracker, surface, route, rotation, random);
    }

    private static boolean canGenerateSurfaceFissure(WorldGenLevel level, BlockPos surface, HiveProgressionTier tier) {
        if (TerrainPlacementPolicy.isExcludedSurfaceBiome(level, surface)
                || TerrainPlacementPolicy.isNearVanillaSurfaceStructure(level, surface, 1)
                || !TerrainPlacementPolicy.hasSuitableTwoRingSurfaceTerrain(level, surface.above(), 2, 4, 3, 3)) {
            return false;
        }
        if (!(level.getLevel() instanceof ServerLevel server)) {
            return false;
        }
        if (MycelialConfig.readBooleanSafe(MycelialConfig.CHUNK_EPIGENETICS_ENABLED) && server.hasChunkAt(surface)) {
            StratumMode stratumMode = EpigeneticStratumProcessor.resolveStratumMode(
                    ChunkEpigeneticsData.get(server, surface), server.getGameTime());
            if (isBlockedByEpigenetics(stratumMode)) {
                return false;
            }
        }
        return !TerrainPlacementPolicy.isWithinSpawnSafeZone(
                surface.getX(),
                surface.getZ(),
                server.getSharedSpawnPos().getX(),
                server.getSharedSpawnPos().getZ(),
                StructureProgressionPolicy.surfaceOutbreakMinSpawnDistance(tier));
    }

    private static boolean hasProtectedAreaNear(PurificationZoneTracker tracker, BlockPos surface) {
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                if (tracker.isProtected(surface.offset(dx, 0, dz))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static List<BlockPos> buildProtectedSpiralRoute(
            WorldGenLevel level, PurificationZoneTracker tracker, BlockPos surface, int rotation) {
        List<BlockPos> route = new ArrayList<>();
        for (int depth = 0; depth <= 40; depth++) {
            int[] offset = RING[(rotation + depth) % RING.length];
            BlockPos floor = surface.offset(offset[0], -depth, offset[1]);
            if (!safeRouteCell(level, tracker, floor)) {
                return null;
            }
            route.add(floor);
        }
        return route;
    }

    private static boolean connectRouteToCaveOutbreak(
            WorldGenLevel level,
            PurificationZoneTracker tracker,
            BlockPos surface,
            List<BlockPos> route,
            int rotation,
            RandomSource random) {
        for (int depth = 12; depth < route.size(); depth++) {
            BlockPos floor = route.get(depth);
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                BlockPos cave = floor.relative(direction).above();
                if (canAnchorCaveOutbreak(level, tracker, route, cave)
                        && MycelialOutbreakFeature.generateOutbreakAt(level, cave, random)) {
                    excavateFissureAndPassage(level, tracker, surface, route, cave, rotation, random);
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean canAnchorCaveOutbreak(
            WorldGenLevel level, PurificationZoneTracker tracker, List<BlockPos> route, BlockPos cave) {
        return !intersectsRoute(route, cave)
                && WorldgenFeatureSupport.isSafeToOverwrite(level, cave)
                && !level.getBlockState(cave).is(ModBlocks.HIVE_PROTECTED_BLOCKS)
                && growthSubstrate(level.getBlockState(cave))
                && level.getFluidState(cave).isEmpty()
                && growthSubstrate(level.getBlockState(cave.below()))
                && level.getBlockState(cave.below()).isSolid()
                && level.getBlockState(cave).isFaceSturdy(level, cave, Direction.UP)
                && level.getBlockState(cave.above()).isAir()
                && level.getBlockState(cave.above(2)).isAir()
                && TerrainPlacementPolicy.hasSafeSubterraneanOutbreakFooting(level, cave)
                && !tracker.isProtected(cave);
    }

    private static void excavateFissureAndPassage(
            WorldGenLevel level,
            PurificationZoneTracker tracker,
            BlockPos surface,
            List<BlockPos> route,
            BlockPos cave,
            int rotation,
            RandomSource random) {
        MycelialOutbreakFeature.buildFissure(level, surface, random, false);
        for (BlockPos step : route) {
            BlockState floorState = level.getBlockState(step);
            if (!(floorState.is(BlockTags.BASE_STONE_OVERWORLD)
                    || floorState.is(BlockTags.DIRT)
                    || floorState.is(ModBlocks.MYCELIAL_STONE.get()))) {
                level.setBlock(step, Blocks.STONE.defaultBlockState(), 2);
            }
            for (int height = 1; height <= 3; height++) {
                level.setBlock(step.above(height), Blocks.CAVE_AIR.defaultBlockState(), 2);
            }
        }
        for (int i = 0; i < route.size(); i++) {
            carveEllipsoidStep(level, tracker, route, cave, route.get(i), i);
        }
        BlockPos rim = surface.relative(Direction.from2DDataValue(rotation / 4), 4);
        if (WorldgenFeatureSupport.isSafeToOverwrite(level, rim)
                && !level.getBlockState(rim).is(ModBlocks.HIVE_PROTECTED_BLOCKS)
                && natural(level.getBlockState(rim))
                && level.getFluidState(rim).isEmpty()) {
            StratumMode stratumMode = StratumMode.BALANCED;
            HiveDoctrine doctrine = HiveDoctrine.DORMANT;
            if (level.getLevel() instanceof ServerLevel serverLevel) {
                doctrine = HiveBlackboard.getDoctrine(serverLevel);
                if (MycelialConfig.readBooleanSafe(MycelialConfig.CHUNK_EPIGENETICS_ENABLED)
                        && serverLevel.hasChunkAt(surface)) {
                    stratumMode = EpigeneticStratumProcessor.resolveStratumMode(
                            ChunkEpigeneticsData.get(serverLevel, surface), serverLevel.getGameTime());
                }
            }
            level.setBlock(rim, selectSurfaceMarkerState(stratumMode, doctrine), 2);
        }
    }

    private static void carveEllipsoidStep(
            WorldGenLevel level,
            PurificationZoneTracker tracker,
            List<BlockPos> route,
            BlockPos cave,
            BlockPos step,
            int stepIndex) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int h = 1; h <= 4; h++) {
                    double shape = (dx * dx + dz * dz) / 5.5D + (h - 1.8D) * (h - 1.8D) / 5.0D;
                    double irregularity = ((stepIndex * 17 + dx * 13 + dz * 7 + h * 11) & 7) * 0.035D;
                    BlockPos air = step.offset(dx, h, dz);
                    if (shape + irregularity < 1.0D
                            && !air.equals(cave)
                            && !air.equals(cave.below())
                            && !isRouteFloor(route, air)
                            && safeExcavation(level, tracker, air)
                            && !level.getBlockState(air).isAir()) {
                        level.setBlock(air, Blocks.CAVE_AIR.defaultBlockState(), 2);
                    }
                }
            }
        }
    }

    private static boolean intersectsRoute(List<BlockPos> route, BlockPos pos) {
        for (BlockPos floor : route) {
            if (pos.getX() == floor.getX()
                    && pos.getZ() == floor.getZ()
                    && pos.getY() >= floor.getY()
                    && pos.getY() <= floor.getY() + 3) return true;
        }
        return false;
    }

    private static boolean isRouteFloor(List<BlockPos> route, BlockPos pos) {
        return route.contains(pos);
    }

    private static boolean safeExcavation(WorldGenLevel level, PurificationZoneTracker tracker, BlockPos pos) {
        if (!WorldgenFeatureSupport.isSafeToOverwrite(level, pos)
                || tracker.isProtected(pos)
                || level.getBlockState(pos).is(ModBlocks.HIVE_PROTECTED_BLOCKS)
                || !level.getFluidState(pos).isEmpty()
                || !natural(level.getBlockState(pos))) return false;
        BlockPos.MutableBlockPos neighbor = new BlockPos.MutableBlockPos();
        for (Direction direction : MycelialDirections.ALL) {
            neighbor.setWithOffset(pos, direction);
            if (level.isOutsideBuildHeight(neighbor)
                    || !level.getFluidState(neighbor).isEmpty()) return false;
        }
        return true;
    }

    private static boolean safeRouteCell(WorldGenLevel level, PurificationZoneTracker tracker, BlockPos floor) {
        for (int height = 0; height <= 3; height++) {
            if (!safeExcavation(level, tracker, floor.above(height))) {
                return false;
            }
        }
        return true;
    }

    private static boolean growthSubstrate(BlockState state) {
        return state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(BlockTags.DIRT)
                || state.is(ModBlocks.MYCELIAL_STONE.get());
    }

    private static boolean natural(BlockState state) {
        return state.isAir()
                || state.canBeReplaced()
                || state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(Blocks.GRANITE)
                || state.is(Blocks.DIORITE)
                || state.is(Blocks.ANDESITE)
                || state.is(Blocks.TUFF)
                || state.is(Blocks.CALCITE)
                || state.is(Blocks.SMOOTH_BASALT)
                || state.is(BlockTags.DIRT)
                || state.is(BlockTags.SAND)
                || state.is(BlockTags.TERRACOTTA)
                || state.is(Blocks.GRAVEL)
                || state.is(Blocks.CLAY)
                || state.is(Blocks.MUD)
                || state.is(Blocks.SNOW_BLOCK);
    }
}
