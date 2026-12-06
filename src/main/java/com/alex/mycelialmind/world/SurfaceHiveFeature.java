package com.alex.mycelialmind.world;

import com.alex.mycelialmind.hive.HiveProgressionTier;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.world.structure.StructureProgressionPolicy;
import com.alex.mycelialmind.world.structure.VoxelStructureOps;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Generates an Organic-Alien Mega-Fungus Capsule (radius 8, height 16) following
 * 70/20/10 form hierarchy, deterministic stratification, 6-connected coiling tentacles,
 * synaptic floor conduits, clean crypt/gallery circulation, and WorldgenAuditEngine invariants.
 */
public class SurfaceHiveFeature extends Feature<NoneFeatureConfiguration> {
    public SurfaceHiveFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        if (TerrainPlacementPolicy.isExcludedSurfaceBiome(level, origin)
                || TerrainPlacementPolicy.isNearVanillaSurfaceStructure(level, origin, 1)) {
            return false;
        }
        HiveProgressionTier tier = StructureProgressionPolicy.resolveTier(level);
        int minSpawnDist = StructureProgressionPolicy.surfaceHiveMinSpawnDistance(tier);
        if (minSpawnDist > 0 && level.getLevel() instanceof ServerLevel serverLevel) {
            BlockPos spawn = serverLevel.getSharedSpawnPos();
            if (TerrainPlacementPolicy.isWithinSpawnSafeZone(
                    origin.getX(), origin.getZ(), spawn.getX(), spawn.getZ(), minSpawnDist)) {
                return false;
            }
        }
        return generateHiveAt(level, origin, context.random());
    }

    public static final int MIN_HIVE_SPACING = 192;
    public static final int MIN_NODE_CLEARANCE = 64;

    public static boolean generateHiveAt(WorldGenLevel level, BlockPos origin, RandomSource random) {
        return generateHiveAt(level, origin, random, null);
    }

    public static boolean generateHiveFromOutbreak(
            WorldGenLevel level, BlockPos origin, BlockPos source, RandomSource random) {
        if (source == null
                || source.getY() >= origin.getY() - 8
                || TerrainPlacementPolicy.isExcludedSurfaceBiome(level, origin)
                || TerrainPlacementPolicy.isNearVanillaSurfaceStructure(level, origin, 1)) {
            return false;
        }
        HiveProgressionTier tier = StructureProgressionPolicy.resolveTier(level);
        if (level.getLevel() instanceof ServerLevel serverLevel) {
            BlockPos spawn = serverLevel.getSharedSpawnPos();
            if (TerrainPlacementPolicy.isWithinSpawnSafeZone(
                    origin.getX(),
                    origin.getZ(),
                    spawn.getX(),
                    spawn.getZ(),
                    StructureProgressionPolicy.surfaceHiveMinSpawnDistance(tier))) {
                return false;
            }
        }
        return generateHiveAt(level, origin, random, source);
    }

    private record HivePalette(
            BlockState mycelium,
            BlockState mycelialStone,
            BlockState archBrick,
            BlockState chitinPillar,
            BlockState lattice,
            BlockState amberVein,
            BlockState deepslateTiles,
            BlockState deepslateBricks,
            BlockState polishedBasalt,
            BlockState amethyst,
            BlockState purpleGlass,
            BlockState cryingObsidian,
            BlockState wall,
            BlockState stairBase) {
        static HivePalette create(BlockPos sourceNode) {
            return new HivePalette(
                    sourceNode == null
                            ? ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState()
                            : Blocks.STONE.defaultBlockState(),
                    ModBlocks.MYCELIAL_STONE.get().defaultBlockState(),
                    ModBlocks.MYCELIAL_ARCH_BRICK.get().defaultBlockState(),
                    ModBlocks.CHITIN_PILLAR.get().defaultBlockState(),
                    ModBlocks.BIO_CHITIN_LATTICE.get().defaultBlockState(),
                    ModBlocks.LUMINESCENT_AMBER_VEIN.get().defaultBlockState(),
                    Blocks.DEEPSLATE_TILES.defaultBlockState(),
                    Blocks.DEEPSLATE_BRICKS.defaultBlockState(),
                    Blocks.POLISHED_BASALT.defaultBlockState(),
                    Blocks.AMETHYST_BLOCK.defaultBlockState(),
                    Blocks.PURPLE_STAINED_GLASS.defaultBlockState(),
                    Blocks.CRYING_OBSIDIAN.defaultBlockState(),
                    Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState(),
                    Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState());
        }
    }

    private static boolean generateHiveAt(
            WorldGenLevel level, BlockPos origin, RandomSource random, BlockPos sourceNode) {
        if (!canPlaceSurfaceHiveAt(level, origin)) {
            return false;
        }
        HiveProgressionTier tier = StructureProgressionPolicy.resolveTier(level);
        if (!tryReserveSurfaceHiveLocation(level, origin, sourceNode, tier)) {
            return false;
        }

        BoundingBox fullBox = new BoundingBox(
                origin.getX() - 10,
                origin.getY() - 6,
                origin.getZ() - 10,
                origin.getX() + 10,
                origin.getY() + 16,
                origin.getZ() + 10);
        HivePalette p = HivePalette.create(sourceNode);

        buildMycelialCarpet(level, origin, origin.below(), random, p);
        buildRootCrypt(level, origin, random, tier, p);
        buildStemChamber(level, origin, p);
        buildFungalCap(level, origin, p);
        buildCoilingTentaclesAndPortal(level, fullBox, origin, p);
        buildMezzanineAndChandeliers(level, fullBox, origin, p);
        placeCentralSpireAndNodes(level, fullBox, origin, p);
        populateHiveChests(level, origin, random, tier, p);
        return true;
    }

    private static boolean canPlaceSurfaceHiveAt(WorldGenLevel level, BlockPos origin) {
        if (level.isOutsideBuildHeight(origin) || origin.getY() + 16 >= level.getMaxBuildHeight()) {
            return false;
        }
        BlockPos ground = origin.below();
        if (level.isOutsideBuildHeight(ground)) {
            return false;
        }
        BlockState groundState = level.getBlockState(ground);
        return !groundState.liquid()
                && level.getFluidState(origin).isEmpty()
                && level.getFluidState(ground).isEmpty()
                && groundState.isFaceSturdy(level, ground, Direction.UP)
                && TerrainPlacementPolicy.hasSuitableTwoRingSurfaceTerrain(level, origin, 4, 8, 3, 4);
    }

    private static boolean tryReserveSurfaceHiveLocation(
            WorldGenLevel level, BlockPos origin, BlockPos sourceNode, HiveProgressionTier tier) {
        if (!(level.getLevel() instanceof ServerLevel serverLevel)) {
            return true;
        }
        PurificationZoneTracker tracker = PurificationZoneTracker.get(serverLevel);
        int minHiveSpacing = StructureProgressionPolicy.surfaceHiveMinSpacing(tier);
        int minNodeClearance = StructureProgressionPolicy.surfaceHiveNodeClearance(tier);
        return !tracker.isProtected(origin)
                && tracker.tryReserveSurfaceHive(origin, minHiveSpacing, minNodeClearance, sourceNode);
    }

    private static void buildMycelialCarpet(
            WorldGenLevel level, BlockPos origin, BlockPos ground, RandomSource random, HivePalette p) {
        var biomePalette = TerrainPlacementPolicy.resolveSurfaceBiomePalette(level, origin);
        long noiseSeed = origin.asLong() ^ 0x5355524641434548L;
        for (int dx = -11; dx <= 11; dx++) {
            for (int dz = -11; dz <= 11; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist <= 10.5) {
                    placeCarpetColumn(level, origin, ground, dx, dz, dist, noiseSeed, biomePalette, random, p);
                }
            }
        }
    }

    private static void placeCarpetColumn(
            WorldGenLevel level,
            BlockPos origin,
            BlockPos ground,
            int dx,
            int dz,
            double dist,
            long noiseSeed,
            TerrainPlacementPolicy.BiomeBlendPalette biomePalette,
            RandomSource random,
            HivePalette p) {
        var cell = MycelialFastNoise.domainWarpedCellular2D(
                (origin.getX() + dx) * 0.22D, (origin.getZ() + dz) * 0.22D, noiseSeed, 0.32D);
        boolean outerTransition = dist > 8.5;
        boolean inFootprint = dist <= 6.8
                || (!outerTransition && dist <= 10.0 && cell.edge() >= 0.40D)
                || (outerTransition && cell.edge() >= 0.48D && random.nextFloat() < 0.38F);
        if (!inFootprint) {
            return;
        }
        BlockPos floorPos = dist <= 6.8
                ? ground.offset(dx, 0, dz)
                : findCarpetFloor(
                        level, origin.getX() + dx, ground.getY(), origin.getZ() + dz, outerTransition ? 3 : 2);
        if (floorPos == null) {
            return;
        }
        if (isSafeToOverwrite(level, floorPos) && level.getFluidState(floorPos).isEmpty()) {
            anchorCarpetSubFoundation(level, ground, floorPos, dist, outerTransition, biomePalette, p);
            safeSetBlock(level, floorPos, p.mycelium());
        }
        if (dist > 7.5 && isOpenAirOrReplaceable(level, floorPos.above()) && random.nextFloat() < 0.28F) {
            BlockState flora = random.nextBoolean()
                    ? ModBlocks.SPORE_BULB.get().defaultBlockState()
                    : ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.get().defaultBlockState();
            safeSetBlock(level, floorPos.above(), flora);
        }
    }

    private static void anchorCarpetSubFoundation(
            WorldGenLevel level,
            BlockPos ground,
            BlockPos floorPos,
            double dist,
            boolean outerTransition,
            TerrainPlacementPolicy.BiomeBlendPalette biomePalette,
            HivePalette p) {
        BlockPos subPos = floorPos.below();
        boolean alreadySupported = !level.isOutsideBuildHeight(subPos)
                && level.getFluidState(subPos).isEmpty()
                && level.getBlockState(subPos).isFaceSturdy(level, subPos, Direction.UP);
        if (!alreadySupported) {
            TerrainPlacementPolicy.anchorOrganicFoundation(
                    level,
                    subPos,
                    outerTransition ? 4 : 8,
                    outerTransition ? biomePalette.outerSubFoundation() : p.mycelialStone(),
                    outerTransition ? biomePalette.rimAccent() : p.deepslateBricks(),
                    pos -> isSafeToOverwrite(level, pos));
        }
        if (dist >= 5.2 && dist <= 7.8) {
            safeSetBlock(level, subPos, p.deepslateBricks());
        } else if (outerTransition || Math.abs(floorPos.getY() - ground.getY()) >= 1) {
            safeSetBlock(level, subPos, biomePalette.trimStone());
        }
    }

    private static void buildRootCrypt(
            WorldGenLevel level, BlockPos origin, RandomSource random, HiveProgressionTier tier, HivePalette p) {
        for (int dy = -5; dy <= -2; dy++) {
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    placeCryptShellVoxel(level, origin, dx, dy, dz, p);
                }
            }
        }
        decorateCryptAndAlcove(level, origin, p);
        buildCryptStairwell(level, origin, p);
        BlockPos cryptChestPos = origin.offset(0, -4, -3);
        if (safeSetBlock(level, cryptChestPos, Blocks.CHEST.defaultBlockState())
                && level.getBlockEntity(cryptChestPos) instanceof ChestBlockEntity cryptChest) {
            MycelialLootSystem.populateStructureChest(
                    level, cryptChestPos, cryptChest, MycelialLootSystem.SURFACE_HIVE_CRYPT, random, tier, false);
        }
    }

    private static void placeCryptShellVoxel(
            WorldGenLevel level, BlockPos origin, int dx, int dy, int dz, HivePalette p) {
        double rSq = dx * dx + dz * dz;
        if (rSq > 18.0) {
            return;
        }
        BlockPos cp = origin.offset(dx, dy, dz);
        if (dy == -5) {
            safeSetBlock(level, cp, ((Math.abs(dx) + Math.abs(dz)) % 3 == 0) ? p.mycelium() : p.deepslateBricks());
        } else if (rSq >= 12.5) {
            boolean isCorner = Math.abs(dx) == 3 && Math.abs(dz) == 3;
            safeSetBlock(level, cp, isCorner ? p.chitinPillar() : p.archBrick());
        } else {
            safeSetBlock(level, cp, Blocks.AIR.defaultBlockState());
        }
    }

    private static void decorateCryptAndAlcove(WorldGenLevel level, BlockPos origin, HivePalette p) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            safeSetBlock(
                    level,
                    origin.relative(dir, 3).offset(0, -2, 0),
                    p.stairBase().setValue(StairBlock.FACING, dir).setValue(StairBlock.HALF, Half.TOP));
        }
        safeSetBlock(level, origin.offset(0, -2, 0), p.amberVein());
        safeSetBlock(level, origin.offset(-2, -4, 0), ModBlocks.SPORE_VENT.get().defaultBlockState());
        safeSetBlock(level, origin.offset(2, -4, 1), ModBlocks.SPORE_VENT.get().defaultBlockState());
        safeSetBlock(level, origin.offset(-1, -5, 1), p.amberVein());
        safeSetBlock(level, origin.offset(1, -5, -1), p.amberVein());
        safeSetBlock(level, origin.offset(0, -1, 2), p.deepslateBricks());
        safeSetBlock(
                level,
                origin.offset(0, -2, 2),
                ModBlocks.MYCELIAL_TENDRILS.get().defaultBlockState());
        safeSetBlock(level, origin.offset(-2, -1, -1), p.deepslateBricks());
        safeSetBlock(
                level,
                origin.offset(-2, -2, -1),
                ModBlocks.MYCELIAL_TENDRILS.get().defaultBlockState());
        for (int sy = -4; sy <= -3; sy++) {
            safeSetBlock(level, origin.offset(-5, sy, 0), p.archBrick());
            safeSetBlock(level, origin.offset(-4, sy, -1), p.archBrick());
            safeSetBlock(level, origin.offset(-4, sy, 1), p.archBrick());
            safeSetBlock(level, origin.offset(-3, sy, 0), Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState());
        }
        safeSetBlock(level, origin.offset(-4, -5, 0), p.deepslateBricks());
        safeSetBlock(level, origin.offset(-4, -2, 0), p.archBrick());
        safeSetBlock(level, origin.offset(-4, -4, 0), p.amethyst());
        safeSetBlock(level, origin.offset(-4, -3, 0), p.amberVein());
    }

    private static void buildCryptStairwell(WorldGenLevel level, BlockPos origin, HivePalette p) {
        for (int w = 2; w <= 3; w++) {
            safeSetBlock(level, origin.offset(w, -5, -3), p.deepslateBricks());
            for (int sy = -4; sy <= -2; sy++) {
                safeSetBlock(level, origin.offset(w, sy, -4), p.archBrick());
            }
        }
        for (int sy = -3; sy <= -2; sy++) {
            safeSetBlock(level, origin.offset(4, sy, -2), p.archBrick());
            safeSetBlock(level, origin.offset(4, sy, -3), p.archBrick());
        }
        safeSetBlock(level, origin.offset(4, -4, -3), p.archBrick());
        for (int step = 0; step < 4; step++) {
            for (int w = 2; w <= 3; w++) {
                BlockPos stairPos = origin.offset(w, -1 - step, -step);
                if (step < 3) {
                    safeSetBlock(level, stairPos.below(), p.deepslateBricks());
                }
                safeSetBlock(level, stairPos, p.stairBase().setValue(StairBlock.FACING, Direction.NORTH));
                for (int h = 1; h <= 3; h++) {
                    safeSetBlock(level, stairPos.above(h), Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    private static void buildStemChamber(WorldGenLevel level, BlockPos origin, HivePalette p) {
        for (int dy = 0; dy <= 8; dy++) {
            double stemR = 6.6 - Math.sin((dy / 8.0) * Math.PI) * 0.7;
            for (int dx = -7; dx <= 7; dx++) {
                for (int dz = -7; dz <= 7; dz++) {
                    placeStemVoxel(level, origin, dx, dy, dz, stemR, p);
                }
            }
        }
    }

    private static void placeStemVoxel(
            WorldGenLevel level, BlockPos origin, int dx, int dy, int dz, double stemR, HivePalette p) {
        BlockPos pos = origin.offset(dx, dy, dz);
        if (dz >= 4 && Math.abs(dx) <= 1 && dy <= 4) {
            if (dy == 4 && Math.abs(dx) == 1) {
                safeSetBlock(
                        level,
                        pos,
                        p.stairBase()
                                .setValue(StairBlock.FACING, dx < 0 ? Direction.WEST : Direction.EAST)
                                .setValue(StairBlock.HALF, Half.TOP));
            } else {
                safeSetBlock(level, pos, (dy == 4 && dx == 0) ? p.amberVein() : Blocks.AIR.defaultBlockState());
            }
            return;
        }
        double r = Math.sqrt(dx * dx + dz * dz);
        if (r < stemR - 1.15) {
            safeSetBlock(level, pos, Blocks.AIR.defaultBlockState());
        } else if (r <= stemR + 0.65) {
            safeSetBlock(level, pos, selectHiveStemWallBlock(dx, dy, dz, p));
        }
    }

    private static BlockState selectHiveStemWallBlock(int dx, int dy, int dz, HivePalette p) {
        if ((dx == 0 || dz == 0) && dy >= 3 && dy <= 6) {
            return (dy % 2 == 0) ? p.purpleGlass() : p.lattice();
        }
        if (Math.abs(Math.abs(dx) - Math.abs(dz)) <= 1) {
            return (dy % 2 == 0) ? p.chitinPillar() : p.archBrick();
        }
        if (dy <= 1) {
            return p.polishedBasalt();
        }
        return (dy % 2 == 0) ? p.deepslateTiles() : p.mycelialStone();
    }

    private static void buildFungalCap(WorldGenLevel level, BlockPos origin, HivePalette p) {
        for (int dy = 9; dy <= 16; dy++) {
            double capR = 8.6 * Math.cos(((dy - 9) / 7.0) * Math.PI * 0.44);
            for (int dx = -9; dx <= 9; dx++) {
                for (int dz = -9; dz <= 9; dz++) {
                    placeHiveCapVoxel(level, origin, dx, dy, dz, capR, p);
                }
            }
        }
    }

    private static void placeHiveCapVoxel(
            WorldGenLevel level, BlockPos origin, int dx, int dy, int dz, double capR, HivePalette p) {
        double scallop = 0.65 * Math.sin(Math.atan2(dz, dx) * 6.0);
        double r = Math.sqrt(dx * dx + dz * dz);
        double effectiveR = capR + (dy <= 11 ? scallop : 0.0);
        BlockPos pos = origin.offset(dx, dy, dz);
        if (r <= effectiveR && r >= Math.max(0.0, effectiveR - 2.4)) {
            safeSetBlock(level, pos, selectHiveCapBlock(dx, dy, dz, r, p));
            if (dy == 9
                    && r >= 6.8
                    && isOpenAirOrReplaceable(level, pos.below())
                    && (Math.abs(dx) + Math.abs(dz)) % 3 == 0) {
                safeSetBlock(
                        level, pos.below(), ModBlocks.MYCELIAL_TENDRILS.get().defaultBlockState());
            }
        } else if (r < Math.max(0.0, effectiveR - 1.6) && dy <= 14) {
            safeSetBlock(level, pos, Blocks.AIR.defaultBlockState());
        }
    }

    private static BlockState selectHiveCapBlock(int dx, int dy, int dz, double r, HivePalette p) {
        if (dy >= 15) {
            return (r <= 1.2) ? p.amberVein() : p.amethyst();
        }
        if (dy == 9) {
            return ((Math.abs(dx) + Math.abs(dz)) % 3 == 0) ? p.amethyst() : p.archBrick();
        }
        if ((Math.abs(dx) + Math.abs(dz)) % 5 == 0) {
            return p.cryingObsidian();
        }
        return ((dy + dx + dz) % 2 == 0) ? p.deepslateTiles() : p.mycelialStone();
    }

    private static void buildCoilingTentaclesAndPortal(
            WorldGenLevel level, BoundingBox fullBox, BlockPos origin, HivePalette p) {
        for (int arm = 0; arm < 3; arm++) {
            List<BlockPos> waypoints = buildHiveTentacleWaypoints(origin, arm);
            if (!waypoints.isEmpty()) {
                anchorBaseDown(level, waypoints.get(0).below(), 8, p.archBrick());
                VoxelStructureOps.placeFaceConnectedPath(
                        level,
                        fullBox,
                        waypoints,
                        idx -> (idx % 6 == 0) ? p.amberVein() : ((idx % 2 == 0) ? p.chitinPillar() : p.archBrick()));
            }
        }
        for (int dy = 0; dy <= 4; dy++) {
            safeSetBlock(level, origin.offset(-2, dy, 6), p.chitinPillar());
            safeSetBlock(level, origin.offset(2, dy, 6), p.chitinPillar());
        }
        safeSetBlock(level, origin.offset(0, 5, 6), p.amberVein());
        safeSetBlock(level, origin.offset(-1, 5, 6), p.wall());
        safeSetBlock(level, origin.offset(1, 5, 6), p.wall());
        BlockState southStair = p.stairBase().setValue(StairBlock.FACING, Direction.NORTH);
        for (int dx = -1; dx <= 1; dx++) {
            safeSetBlock(level, origin.offset(dx, -2, 7), p.deepslateBricks());
            safeSetBlock(level, origin.offset(dx, -1, 7), p.mycelium());
            safeSetBlock(level, origin.offset(dx, 0, 7), southStair);
        }
        safeSetBlock(level, origin.offset(-2, 0, 7), p.chitinPillar());
        safeSetBlock(level, origin.offset(2, 0, 7), p.chitinPillar());
    }

    private static List<BlockPos> buildHiveTentacleWaypoints(BlockPos origin, int arm) {
        double baseAngle = (Math.PI * 2.0 / 3.0) * arm + 0.4;
        List<BlockPos> waypoints = new ArrayList<>();
        for (int step = 0; step <= 8; step++) {
            double frac = step / 8.0;
            double ang = baseAngle + frac * 1.35;
            double rad = 8.6 - frac * 2.8;
            int tx = (int) Math.round(Math.cos(ang) * rad);
            int tz = (int) Math.round(Math.sin(ang) * rad);
            int ty = (int) Math.round(frac * 12.0);
            if (!(tz >= 4 && Math.abs(tx) <= 2 && ty <= 4)) {
                waypoints.add(origin.offset(tx, ty, tz));
            }
        }
        return waypoints;
    }

    private static void buildMezzanineAndChandeliers(
            WorldGenLevel level, BoundingBox fullBox, BlockPos origin, HivePalette p) {
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double rSq = dx * dx + dz * dz;
                if (rSq >= 10.5 && rSq <= 26.0 && !(dz >= 3 && Math.abs(dx) <= 2)) {
                    BlockPos galleryPos = origin.offset(dx, 4, dz);
                    BlockState galleryBlock = ((Math.abs(dx) + Math.abs(dz)) % 3 == 0)
                            ? p.lattice()
                            : Blocks.DEEPSLATE_BRICK_SLAB.defaultBlockState();
                    safeSetBlock(level, galleryPos, galleryBlock);
                    if (rSq <= 13.5 && (Math.abs(dx) + Math.abs(dz)) % 2 == 0) {
                        safeSetBlock(level, galleryPos.above(), p.wall());
                    }
                }
            }
        }
        BlockState eastStair = p.stairBase().setValue(StairBlock.FACING, Direction.SOUTH);
        for (int step = 0; step < 4; step++) {
            for (int fy = 0; fy < step; fy++) {
                safeSetBlock(level, origin.offset(-4, fy, 1 - step), p.deepslateBricks());
            }
            BlockPos stairPos = origin.offset(-4, step, 1 - step);
            safeSetBlock(level, stairPos, eastStair);
            safeSetBlock(level, stairPos.above(), Blocks.AIR.defaultBlockState());
            safeSetBlock(level, stairPos.above(2), Blocks.AIR.defaultBlockState());
            safeSetBlock(level, stairPos.above(3), Blocks.AIR.defaultBlockState());
        }
        for (int cx : new int[] {-3, 3}) {
            safeSetBlock(level, origin.offset(cx, 15, 0), p.archBrick());
            VoxelStructureOps.placeAnchoredChain(
                    level, fullBox, origin.offset(cx, 14, 0), 2, p.archBrick(), p.amberVein());
        }
    }

    private static void placeCentralSpireAndNodes(
            WorldGenLevel level, BoundingBox fullBox, BlockPos origin, HivePalette p) {
        VoxelStructureOps.placeSynapticConduit(
                level, fullBox, origin.offset(0, -1, 0), origin.offset(-6, -1, 0), p.archBrick(), p.amberVein());
        VoxelStructureOps.placeSynapticConduit(
                level, fullBox, origin.offset(0, -1, 0), origin.offset(0, -1, -6), p.archBrick(), p.amberVein());
        level.setBlock(origin, ModBlocks.INCUBATOR_NODE.get().defaultBlockState(), 2);
        level.setBlock(origin.above(1), p.lattice(), 2);
        level.setBlock(origin.above(2), p.amberVein(), 2);
        level.setBlock(origin.above(3), ModBlocks.SENTINEL_NODE.get().defaultBlockState(), 2);
        safeSetBlock(
                level,
                origin.offset(-2, 0, 1),
                ModBlocks.REINFORCED_BIO_BARRIER.get().defaultBlockState());
        safeSetBlock(
                level,
                origin.offset(2, 0, 1),
                ModBlocks.REINFORCED_BIO_BARRIER.get().defaultBlockState());
        safeSetBlock(level, origin.offset(-3, 0, -2), ModBlocks.SPORE_VENT.get().defaultBlockState());
        safeSetBlock(level, origin.offset(-2, 0, -3), ModBlocks.SPORE_VENT.get().defaultBlockState());
    }

    private static void populateHiveChests(
            WorldGenLevel level, BlockPos origin, RandomSource random, HiveProgressionTier tier, HivePalette p) {
        BlockPos chestPos = origin.east();
        if (safeSetBlock(level, chestPos, Blocks.CHEST.defaultBlockState())
                && level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
            MycelialLootSystem.populateStructureChest(
                    level, chestPos, chest, MycelialLootSystem.SURFACE_HIVE_CACHE, random, tier, true);
        }
        BlockPos upperChestPos = origin.offset(0, 5, -3);
        safeSetBlock(level, upperChestPos.below(), p.archBrick());
        safeSetBlock(level, origin.offset(1, 4, -3), p.archBrick());
        if (safeSetBlock(level, upperChestPos, Blocks.CHEST.defaultBlockState())
                && level.getBlockEntity(upperChestPos) instanceof ChestBlockEntity upperChest) {
            MycelialLootSystem.populateStructureChest(
                    level, upperChestPos, upperChest, MycelialLootSystem.SURFACE_HIVE_GALLERY, random, tier, false);
        }
    }

    private static BlockPos findCarpetFloor(WorldGenLevel level, int x, int baseY, int z, int maxDeltaY) {
        return WorldgenFeatureSupport.findSurfaceFloor(level, x, baseY, z, maxDeltaY);
    }

    private static void anchorBaseDown(WorldGenLevel level, BlockPos startPos, int maxDepth, BlockState fill) {
        WorldgenFeatureSupport.anchorBaseDown(level, startPos, maxDepth, fill);
    }

    private static boolean safeSetBlock(WorldGenLevel level, BlockPos pos, BlockState state) {
        return WorldgenFeatureSupport.safeSetBlock(level, pos, state);
    }

    private static boolean isSafeToOverwrite(WorldGenLevel level, BlockPos pos) {
        return WorldgenFeatureSupport.isSafeToOverwrite(level, pos);
    }

    private static boolean isOpenAirOrReplaceable(WorldGenLevel level, BlockPos pos) {
        return WorldgenFeatureSupport.isOpenAirOrReplaceable(level, pos);
    }
}
