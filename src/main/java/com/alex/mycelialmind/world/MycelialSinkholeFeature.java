package com.alex.mycelialmind.world;

import static com.alex.mycelialmind.world.WorldgenFeatureSupport.anchorBaseDown;
import static com.alex.mycelialmind.world.WorldgenFeatureSupport.findSurfaceFloor;
import static com.alex.mycelialmind.world.WorldgenFeatureSupport.isOpenAirOrReplaceable;
import static com.alex.mycelialmind.world.WorldgenFeatureSupport.isSafeToOverwrite;

import com.alex.mycelialmind.block.RootCapShelfBlock;
import com.alex.mycelialmind.block.RootSapMossBlock;
import com.alex.mycelialmind.entity.RootKeeperEntity;
import com.alex.mycelialmind.entity.SporeGliderEntity;
import com.alex.mycelialmind.hive.HiveBlackboard;
import com.alex.mycelialmind.hive.HiveDoctrine;
import com.alex.mycelialmind.hive.HiveProgressionTier;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModEntities;
import com.alex.mycelialmind.world.structure.StructureProgressionPolicy;
import com.alex.mycelialmind.world.structure.VoxelStructureOps;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Generates a 3-stratum vertical Mycelial Sinkhole connecting the Overworld surface
 * to a living subterranean Root Cavern:
 *   1) Surface Crown (crater rim, creeping mycelium, hyphal veins, perimeter spore vents)
 *   2) Twilight Throat (21-block spiral vertical shaft, cushioned Root Cap Shelves, amber veins, tendrils)
 *   3) Root Cavern (vaulted chamber with Root Sap Moss, central Spore Updraft Vent, Root Node,
 *      vault chest, Root Keeper guardian, and Spore Glider pollinators)
 */
public class MycelialSinkholeFeature extends Feature<NoneFeatureConfiguration> {
    public MycelialSinkholeFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        return WorldgenFeatureSupport.placeSurfaceFeature(
                context,
                StructureProgressionPolicy::sinkholeMinSpawnDistance,
                MycelialSinkholeFeature::generateSinkholeAt);
    }

    public static boolean generateSinkholeAt(WorldGenLevel level, BlockPos origin, RandomSource random) {
        return generateSinkholeAt(level, origin, random, null);
    }

    public static boolean generateSinkholeFromOutbreak(
            WorldGenLevel level, BlockPos origin, BlockPos source, RandomSource random) {
        HiveProgressionTier tier = StructureProgressionPolicy.resolveTier(level);
        if (source == null
                || source.getY() > origin.getY() - 40
                || !WorldgenFeatureSupport.canPassSurfacePlacementGates(
                        level, origin, StructureProgressionPolicy.sinkholeMinSpawnDistance(tier))) {
            return false;
        }
        return generateSinkholeAt(level, origin, random, source);
    }

    public static String selectThroatAccentBlockId(
            TerrainPlacementPolicy.CaveBiomeDegradeStyle style, HiveDoctrine doctrine) {
        return SinkholeEcosystemEngine.selectThroatAccentBlockId(style, doctrine);
    }

    public static String selectCavernFloraBlockId(HiveDoctrine doctrine) {
        return SinkholeEcosystemEngine.selectCavernFloraBlockId(doctrine);
    }

    public static BlockState selectThroatAccentState(
            TerrainPlacementPolicy.CaveBiomeDegradeStyle style, HiveDoctrine doctrine) {
        return switch (selectThroatAccentBlockId(style, doctrine)) {
            case "minecraft:moss_block" -> Blocks.MOSS_BLOCK.defaultBlockState();
            case "minecraft:dripstone_block" -> Blocks.DRIPSTONE_BLOCK.defaultBlockState();
            case "minecraft:sculk" -> Blocks.SCULK.defaultBlockState();
            case "mycelialmind:mycelial_arch_brick" -> ModBlocks.MYCELIAL_ARCH_BRICK
                    .get()
                    .defaultBlockState();
            case "mycelialmind:chitin_pillar" -> ModBlocks.CHITIN_PILLAR.get().defaultBlockState();
            case "mycelialmind:root_sap_moss" -> ModBlocks.ROOT_SAP_MOSS.get().defaultBlockState();
            case "mycelialmind:creeping_mycelium" -> ModBlocks.CREEPING_MYCELIUM
                    .get()
                    .defaultBlockState();
            default -> ModBlocks.MYCELIAL_STONE.get().defaultBlockState();
        };
    }

    public static BlockState selectCavernFloraState(HiveDoctrine doctrine) {
        return switch (selectCavernFloraBlockId(doctrine)) {
            case "mycelialmind:spore_vent" -> ModBlocks.SPORE_VENT.get().defaultBlockState();
            case "mycelialmind:root_sap_moss" -> ModBlocks.ROOT_SAP_MOSS.get().defaultBlockState();
            case "mycelialmind:spore_bulb" -> ModBlocks.SPORE_BULB.get().defaultBlockState();
            default -> ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.get().defaultBlockState();
        };
    }

    private record SinkholePalette(
            BlockState air,
            BlockState mycelium,
            BlockState stone,
            BlockState archBrick,
            BlockState pillar,
            BlockState amberVein,
            BlockState tendrils,
            BlockState cap,
            BlockState sporeBulb,
            BlockState sporeVent,
            BlockState sapMoss,
            BlockState updraftVent,
            BlockState water,
            BlockState throatAccent,
            BlockState doctrineFlora) {
        static SinkholePalette create(WorldGenLevel level, BlockPos origin, BlockPos sourceNode) {
            WorldgenFeatureSupport.SharedMycelialBlocks base =
                    WorldgenFeatureSupport.SharedMycelialBlocks.create(sourceNode);
            BlockPos biomeProbe = new BlockPos(
                    origin.getX(), Math.max(level.getMinBuildHeight() + 1, origin.getY() - 24), origin.getZ());
            TerrainPlacementPolicy.CaveBiomeDegradeStyle style =
                    TerrainPlacementPolicy.classifyCaveBiomeStyle(level.getBiome(biomeProbe));
            HiveDoctrine doctrine =
                    level.getLevel() instanceof ServerLevel sl ? HiveBlackboard.getDoctrine(sl) : HiveDoctrine.DORMANT;
            return new SinkholePalette(
                    Blocks.AIR.defaultBlockState(),
                    base.mycelium(),
                    base.stone(),
                    base.archBrick(),
                    base.chitinPillar(),
                    base.amberVein(),
                    ModBlocks.MYCELIAL_TENDRILS.get().defaultBlockState(),
                    ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.get().defaultBlockState(),
                    ModBlocks.SPORE_BULB.get().defaultBlockState(),
                    ModBlocks.SPORE_VENT.get().defaultBlockState(),
                    ModBlocks.ROOT_SAP_MOSS.get().defaultBlockState().setValue(RootSapMossBlock.SAP_READY, true),
                    ModBlocks.SPORE_UPDRAFT_VENT.get().defaultBlockState(),
                    Blocks.WATER.defaultBlockState(),
                    selectThroatAccentState(style, doctrine),
                    selectCavernFloraState(doctrine));
        }
    }

    private static boolean generateSinkholeAt(
            WorldGenLevel level, BlockPos origin, RandomSource random, BlockPos sourceNode) {
        if (!canPlaceSinkholeAt(level, origin)) {
            return false;
        }
        HiveProgressionTier tier = StructureProgressionPolicy.resolveTier(level);
        if (!tryReserveSinkholeLocation(level, origin, sourceNode, tier)) {
            return false;
        }

        SinkholePalette p = SinkholePalette.create(level, origin, sourceNode);
        buildSurfaceCrownAndRim(level, origin, random, p);
        buildTwilightThroat(level, origin, random, p);
        buildRootCavernVault(level, origin, random, p);
        buildNorthSapChamber(level, origin, random, p);
        buildSouthRootTunnel(level, origin, random, p);
        scatterCavernFloraAndTendrils(level, origin, random, p);
        buildRootVaultAndFeatures(level, origin, random, tier, p);
        spawnSinkholeFauna(level, origin, random);
        return true;
    }

    private static boolean canPlaceSinkholeAt(WorldGenLevel level, BlockPos origin) {
        if (level.isOutsideBuildHeight(origin)
                || origin.getY() + 6 >= level.getMaxBuildHeight()
                || origin.getY() - 34 < level.getMinBuildHeight() + 4) {
            return false;
        }
        return WorldgenFeatureSupport.isDrySturdySurfaceOrigin(level, origin)
                && TerrainPlacementPolicy.hasSuitableTwoRingSurfaceTerrain(level, origin, 4, 8, 4, 4)
                && TerrainPlacementPolicy.hasSafeSubterraneanSinkholeColumn(level, origin);
    }

    private static boolean tryReserveSinkholeLocation(
            WorldGenLevel level, BlockPos origin, BlockPos sourceNode, HiveProgressionTier tier) {
        if (!(level.getLevel() instanceof ServerLevel serverLevel)) {
            return true;
        }
        PurificationZoneTracker tracker = PurificationZoneTracker.get(serverLevel);
        int minSpacing = StructureProgressionPolicy.sinkholeMinSpacing(tier);
        int minNodeClearance = StructureProgressionPolicy.sinkholeNodeClearance(tier);
        return !tracker.isProtected(origin)
                && tracker.tryReserveSinkhole(origin, minSpacing, minNodeClearance, sourceNode);
    }

    private static void buildSurfaceCrownAndRim(
            WorldGenLevel level, BlockPos origin, RandomSource random, SinkholePalette p) {
        int spawnedRimStrands = 0;
        long noiseSeed = origin.asLong() ^ 0x53494E4B484F4C45L;
        var biomePalette = TerrainPlacementPolicy.resolveSurfaceBiomePalette(level, origin);
        for (int dx = -10; dx <= 10; dx++) {
            for (int dz = -10; dz <= 10; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist > 10.0D) {
                    continue;
                }
                if (dist <= 3.6D) {
                    clearCraterColumn(level, origin, dx, dz, p.air());
                    continue;
                }
                spawnedRimStrands = placeRimColumn(
                        level, origin, random, p, biomePalette, noiseSeed, dx, dz, dist, spawnedRimStrands);
            }
        }
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos probe = origin.relative(dir, 6);
            BlockPos floor = findSurfaceFloor(level, probe.getX(), origin.getY() - 1, probe.getZ(), 3);
            if (floor != null && isOpenAirOrReplaceable(level, floor.above())) {
                WorldgenFeatureSupport.safeSetBlock(level, floor, p.stone());
                WorldgenFeatureSupport.safeSetBlock(level, floor.above(), p.sporeVent());
            }
        }
    }

    private static void clearCraterColumn(WorldGenLevel level, BlockPos origin, int dx, int dz, BlockState air) {
        for (int dy = 0; dy <= 5; dy++) {
            WorldgenFeatureSupport.safeSetBlock(level, origin.offset(dx, dy, dz), air);
        }
    }

    private static int placeRimColumn(
            WorldGenLevel level,
            BlockPos origin,
            RandomSource random,
            SinkholePalette p,
            TerrainPlacementPolicy.BiomeBlendPalette biomePalette,
            long noiseSeed,
            int dx,
            int dz,
            double dist,
            int spawnedRimStrands) {
        var cell = MycelialFastNoise.domainWarpedCellular2D(
                (origin.getX() + dx) * 0.24D, (origin.getZ() + dz) * 0.24D, noiseSeed, 0.30D);
        if (dist > 7.2D && cell.edge() < 0.38D) {
            return spawnedRimStrands;
        }
        BlockPos floorPos = findSurfaceFloor(level, origin.getX() + dx, origin.getY() - 1, origin.getZ() + dz, 3);
        if (floorPos == null) {
            return spawnedRimStrands;
        }
        if (dist <= 5.8D) {
            placeInnerCraterRim(level, floorPos, dist, random, p);
            return spawnedRimStrands;
        }
        return placeOuterCraterRim(level, origin, floorPos, dist, random, p, biomePalette, spawnedRimStrands);
    }

    private static void placeInnerCraterRim(
            WorldGenLevel level, BlockPos floorPos, double dist, RandomSource random, SinkholePalette p) {
        BlockState rimMat = dist <= 4.7D && random.nextFloat() < 0.35F ? p.archBrick() : p.stone();
        WorldgenFeatureSupport.safeSetBlock(level, floorPos, rimMat);
        TerrainPlacementPolicy.anchorOrganicFoundation(
                level, floorPos.below(), 8, p.stone(), p.archBrick(), pos -> isSafeToOverwrite(level, pos));
        if (dist <= 5.2D && random.nextFloat() < 0.45F) {
            BlockPos crownLip = floorPos.above();
            if (isOpenAirOrReplaceable(level, crownLip)) {
                WorldgenFeatureSupport.safeSetBlock(
                        level, crownLip, random.nextFloat() < 0.25F ? p.archBrick() : p.mycelium());
            }
        }
    }

    private static int placeOuterCraterRim(
            WorldGenLevel level,
            BlockPos origin,
            BlockPos floorPos,
            double dist,
            RandomSource random,
            SinkholePalette p,
            TerrainPlacementPolicy.BiomeBlendPalette biomePalette,
            int spawnedRimStrands) {
        boolean outerBiomeBlend = dist > 7.2D;
        boolean slopedRim = Math.abs(floorPos.getY() - (origin.getY() - 1)) >= 1;
        WorldgenFeatureSupport.safeSetBlock(
                level,
                floorPos,
                random.nextFloat() < 0.72F ? p.mycelium() : (slopedRim ? biomePalette.trimStone() : p.stone()));
        TerrainPlacementPolicy.anchorOrganicFoundation(
                level,
                floorPos.below(),
                dist <= 8.0D ? 6 : 4,
                outerBiomeBlend || slopedRim ? biomePalette.outerSubFoundation() : p.stone(),
                outerBiomeBlend ? biomePalette.rimAccent() : null,
                pos -> isSafeToOverwrite(level, pos));
        BlockPos top = floorPos.above();
        if (!isOpenAirOrReplaceable(level, top)) {
            return spawnedRimStrands;
        }
        if (dist > 6.8D && spawnedRimStrands < 6 && random.nextFloat() < 0.14F) {
            BlockPos inward = top.offset(
                    Integer.compare(origin.getX(), top.getX()) * 2, 0, Integer.compare(origin.getZ(), top.getZ()) * 2);
            var strand =
                    new com.alex.mycelialmind.entity.HyphalVeinEntity(level.getLevel(), top, inward, 5, true, 0.72F);
            strand.setStrengthFloor(2);
            level.addFreshEntity(strand);
            return spawnedRimStrands + 1;
        }
        if (dist <= 7.0D && random.nextFloat() < 0.08F) {
            WorldgenFeatureSupport.safeSetBlock(level, top, p.sporeVent());
        }
        return spawnedRimStrands;
    }

    private static void buildTwilightThroat(
            WorldGenLevel level, BlockPos origin, RandomSource random, SinkholePalette p) {
        for (int dy = -1; dy >= -21; dy--) {
            double twistX = Math.sin(dy * 0.24D) * 1.1D;
            double twistZ = Math.cos(dy * 0.24D) * 1.1D;
            placeThroatSlice(level, origin, dy, twistX, twistZ, random, p);
            if ((Math.abs(dy) % 3) == 0 && dy <= -3 && dy >= -18) {
                placeThroatShelfPair(level, origin, dy, twistX, twistZ, p.stone());
            }
        }
    }

    private static void placeThroatSlice(
            WorldGenLevel level,
            BlockPos origin,
            int dy,
            double twistX,
            double twistZ,
            RandomSource random,
            SinkholePalette p) {
        boolean pillarBand = (Math.abs(dy) % 4) == 0;
        boolean amberBand = (Math.abs(dy) % 3) == 0;
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                double dist = Math.hypot(dx - twistX, dz - twistZ);
                BlockPos pos = origin.offset(dx, dy, dz);
                if (dist <= 3.35D) {
                    WorldgenFeatureSupport.safeSetBlock(level, pos, p.air());
                } else if (dist <= 5.25D) {
                    WorldgenFeatureSupport.safeSetBlock(
                            level, pos, selectThroatWallState(dx, dz, pillarBand, amberBand, random, p));
                }
            }
        }
    }

    private static BlockState selectThroatWallState(
            int dx, int dz, boolean pillarBand, boolean amberBand, RandomSource random, SinkholePalette p) {
        if (pillarBand && (Math.abs(dx) <= 1 || Math.abs(dz) <= 1)) {
            return p.pillar();
        }
        if (amberBand && random.nextFloat() < 0.16F) {
            return p.amberVein();
        }
        if (random.nextFloat() < 0.14F) {
            return p.archBrick();
        }
        return random.nextFloat() < 0.25F ? p.throatAccent() : p.stone();
    }

    private static void placeThroatShelfPair(
            WorldGenLevel level, BlockPos origin, int dy, double twistX, double twistZ, BlockState stone) {
        int stepIdx = Math.abs(dy) / 3;
        double angle = stepIdx * (Math.PI * 0.55D);
        int lx = (int) Math.round(twistX + Math.cos(angle) * 2.9D);
        int lz = (int) Math.round(twistZ + Math.sin(angle) * 2.9D);
        BlockPos ledgePos = origin.offset(lx, dy, lz);
        Direction towardCenter = horizontalFacingTowardCenter(lx, lz);
        BlockState shelf =
                ModBlocks.ROOT_CAP_SHELF.get().defaultBlockState().setValue(RootCapShelfBlock.FACING, towardCenter);
        WorldgenFeatureSupport.safeSetBlock(level, ledgePos.relative(towardCenter.getOpposite()), stone);
        WorldgenFeatureSupport.safeSetBlock(level, ledgePos, shelf);
        BlockPos sideLedge = ledgePos.relative(towardCenter.getClockWise());
        if (sideLedge.getX() != origin.getX() || sideLedge.getZ() != origin.getZ()) {
            WorldgenFeatureSupport.safeSetBlock(level, sideLedge.relative(towardCenter.getOpposite()), stone);
            WorldgenFeatureSupport.safeSetBlock(level, sideLedge, shelf);
        }
    }

    private static void buildRootCavernVault(
            WorldGenLevel level, BlockPos origin, RandomSource random, SinkholePalette p) {
        int cavernCenterY = -27;
        for (int dx = -10; dx <= 10; dx++) {
            for (int dz = -10; dz <= 10; dz++) {
                for (int dy = -22; dy >= -32; dy--) {
                    placeCavernVaultVoxel(level, origin, dx, dy, dz, cavernCenterY, random, p);
                }
            }
        }
    }

    private static void placeCavernVaultVoxel(
            WorldGenLevel level,
            BlockPos origin,
            int dx,
            int dy,
            int dz,
            int cavernCenterY,
            RandomSource random,
            SinkholePalette p) {
        double nx = dx / 9.0D;
        double nz = dz / 9.0D;
        double ny = (dy - cavernCenterY) / 5.0D;
        double ellip = nx * nx + ny * ny + nz * nz;
        BlockPos pos = origin.offset(dx, dy, dz);
        if (dy == -32) {
            if (nx * nx + nz * nz <= 1.05D) {
                WorldgenFeatureSupport.safeSetBlock(level, pos, p.stone());
            }
            return;
        }
        if (dy == -31) {
            double rHoriz = Math.sqrt(dx * dx + dz * dz);
            if (rHoriz <= 9.2D) {
                WorldgenFeatureSupport.safeSetBlock(
                        level,
                        pos,
                        rHoriz <= 6.2D ? p.sapMoss() : (random.nextFloat() < 0.65F ? p.mycelium() : p.stone()));
            }
            return;
        }
        if (ellip <= 0.78D) {
            WorldgenFeatureSupport.safeSetBlock(level, pos, p.air());
        } else if (ellip <= 1.16D) {
            boolean throatOpen = dy >= -23 && Math.hypot(dx, dz) <= 3.35D;
            BlockState shellMat = throatOpen
                    ? p.air()
                    : (random.nextFloat() < 0.14F
                            ? p.amberVein()
                            : (random.nextFloat() < 0.22F ? p.archBrick() : p.stone()));
            WorldgenFeatureSupport.safeSetBlock(level, pos, shellMat);
        }
    }

    private static void buildNorthSapChamber(
            WorldGenLevel level, BlockPos origin, RandomSource random, SinkholePalette p) {
        for (int dz = -7; dz >= -17; dz--) {
            boolean doorway = dz >= -8;
            int halfW = doorway ? 2 : 5;
            for (int dx = -halfW; dx <= halfW; dx++) {
                for (int dy = -25; dy >= -32; dy--) {
                    placeSapChamberVoxel(level, origin, dx, dy, dz, doorway, random, p);
                }
            }
        }
        scatterNorthChamberFlora(level, origin, random, p);
    }

    private static void placeSapChamberVoxel(
            WorldGenLevel level,
            BlockPos origin,
            int dx,
            int dy,
            int dz,
            boolean doorway,
            RandomSource random,
            SinkholePalette p) {
        BlockPos pos = origin.offset(dx, dy, dz);
        boolean outerShell = dy == -32
                || dy == -25
                || (!doorway && (Math.abs(dx) == 5 || dz == -17))
                || (!doorway && dy == -26 && Math.abs(dx) >= 3)
                || (doorway && Math.abs(dx) == 2 && dy == -26);
        if (outerShell) {
            BlockState shellMat = !doorway && dy >= -29 && dy <= -26 && random.nextFloat() < 0.16F
                    ? p.amberVein()
                    : (random.nextFloat() < 0.18F ? p.archBrick() : p.stone());
            WorldgenFeatureSupport.safeSetBlock(level, pos, shellMat);
            if (dy == -32) {
                anchorBaseDown(level, pos.below(), 3, p.stone());
            }
        } else if (dy == -31) {
            boolean inSpring = !doorway && Math.abs(dx) <= 2 && dz <= -12 && dz >= -14;
            WorldgenFeatureSupport.safeSetBlock(level, pos, inSpring ? p.water() : p.sapMoss());
        } else {
            WorldgenFeatureSupport.safeSetBlock(level, pos, p.air());
        }
    }

    private static void scatterNorthChamberFlora(
            WorldGenLevel level, BlockPos origin, RandomSource random, SinkholePalette p) {
        for (int dz = -9; dz >= -16; dz--) {
            for (int dx = -4; dx <= 4; dx++) {
                if (Math.abs(dx) <= 2 && dz <= -12 && dz >= -14) {
                    continue;
                }
                BlockPos floor = origin.offset(dx, -31, dz);
                if (level.getBlockState(floor).isSolid()
                        && isOpenAirOrReplaceable(level, floor.above())
                        && (Math.abs(dx) == 4 || dz == -16)
                        && random.nextFloat() < 0.35F) {
                    WorldgenFeatureSupport.safeSetBlock(
                            level, floor.above(), random.nextFloat() < 0.65F ? p.cap() : p.sporeBulb());
                }
                BlockPos ceilHang = origin.offset(dx, -26, dz);
                if (isOpenAirOrReplaceable(level, ceilHang)
                        && level.getBlockState(ceilHang.above()).isSolid()
                        && random.nextFloat() < 0.20F) {
                    WorldgenFeatureSupport.safeSetBlock(level, ceilHang, p.tendrils());
                }
            }
        }
    }

    private static void buildSouthRootTunnel(
            WorldGenLevel level, BlockPos origin, RandomSource random, SinkholePalette p) {
        int floorDelta = findSouthCaveTargetFloorDy(level, origin) - -31;
        for (int dz = 7; dz <= 21; dz++) {
            int cx = dz <= 9 ? 0 : (int) Math.round(Math.sin((dz - 9) * 0.45D) * 1.5D);
            int floorDy =
                    dz <= 10 ? -31 : (-31 + Integer.signum(floorDelta) * Math.min(Math.abs(floorDelta), (dz - 9) / 2));
            placeTunnelRing(level, origin, dz, cx, floorDy, random, p);
            decorateTunnelSlice(level, origin, dz, cx, floorDy, p);
        }
    }

    private static void placeTunnelRing(
            WorldGenLevel level, BlockPos origin, int dz, int cx, int floorDy, RandomSource random, SinkholePalette p) {
        boolean pillarRib = dz == 11 || dz == 15 || dz == 19;
        boolean southMouth = dz == 21;
        for (int ox = -2; ox <= 2; ox++) {
            int rx = cx + ox;
            for (int dy = floorDy + 5; dy >= floorDy - 1; dy--) {
                placeTunnelVoxel(level, origin.offset(rx, dy, dz), ox, dy, floorDy, pillarRib, southMouth, random, p);
            }
        }
    }

    private static void placeTunnelVoxel(
            WorldGenLevel level,
            BlockPos pos,
            int ox,
            int dy,
            int floorDy,
            boolean pillarRib,
            boolean southMouth,
            RandomSource random,
            SinkholePalette p) {
        boolean insidePassage =
                (Math.abs(ox) <= 1 && dy >= floorDy + 1 && dy <= floorDy + 3) || (ox == 0 && dy == floorDy + 4);
        if (insidePassage) {
            WorldgenFeatureSupport.safeSetBlock(level, pos, p.air());
            return;
        }
        if (southMouth) {
            if (dy == floorDy && Math.abs(ox) <= 1) {
                WorldgenFeatureSupport.safeSetBlock(level, pos, p.stone());
                anchorBaseDown(level, pos.below(), 3, p.stone());
            }
            return;
        }
        if (dy == floorDy - 1) {
            WorldgenFeatureSupport.safeSetBlock(level, pos, p.stone());
            anchorBaseDown(level, pos.below(), 3, p.stone());
            return;
        }
        WorldgenFeatureSupport.safeSetBlock(level, pos, selectTunnelShellState(ox, dy, floorDy, pillarRib, random, p));
    }

    private static BlockState selectTunnelShellState(
            int ox, int dy, int floorDy, boolean pillarRib, RandomSource random, SinkholePalette p) {
        if (dy == floorDy) {
            return Math.abs(ox) == 1 && random.nextFloat() < 0.25F ? p.mycelium() : p.stone();
        }
        if (pillarRib && Math.abs(ox) == 2 && dy >= floorDy + 1 && dy <= floorDy + 4) {
            return p.pillar();
        }
        if (pillarRib && dy == floorDy + 5 && Math.abs(ox) <= 1) {
            return p.archBrick();
        }
        if (Math.abs(ox) == 2 && dy == floorDy + 2 && random.nextFloat() < 0.30F) {
            return p.amberVein();
        }
        return random.nextFloat() < 0.15F ? p.archBrick() : p.stone();
    }

    private static void decorateTunnelSlice(
            WorldGenLevel level, BlockPos origin, int dz, int cx, int floorDy, SinkholePalette p) {
        if (dz != 21 && (dz == 12 || dz == 18)) {
            BlockPos veinPos = origin.offset(cx, floorDy + 1, dz);
            if (level.getBlockState(veinPos.below()).isSolid()) {
                var strand = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                        level.getLevel(), veinPos, veinPos.south(2), 5, true, 0.72F);
                strand.setStrengthFloor(2);
                level.addFreshEntity(strand);
            }
        }
        if (dz == 15) {
            BlockPos ventTunnelPos = origin.offset(cx + 1, floorDy + 1, dz);
            if (level.getBlockState(ventTunnelPos.below()).isSolid()) {
                WorldgenFeatureSupport.safeSetBlock(level, ventTunnelPos, p.sporeVent());
            }
        }
    }

    private static void scatterCavernFloraAndTendrils(
            WorldGenLevel level, BlockPos origin, RandomSource random, SinkholePalette p) {
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
                if (!(Math.abs(dx) <= 1 && Math.abs(dz) <= 1)) {
                    placeCeilingTendrilsAt(level, origin, dx, dz, random, p.tendrils());
                }
                double r = Math.sqrt(dx * dx + dz * dz);
                if (r >= 2.2D && r <= 7.5D && !(Math.abs(dx) >= 3 && Math.abs(dz) <= 1)) {
                    BlockPos floor = origin.offset(dx, -31, dz);
                    BlockPos floraPos = floor.above();
                    if (level.getBlockState(floor).isSolid()
                            && isOpenAirOrReplaceable(level, floraPos)
                            && random.nextFloat() < 0.14F) {
                        WorldgenFeatureSupport.safeSetBlock(
                                level, floraPos, random.nextFloat() < 0.55F ? p.doctrineFlora() : p.sporeBulb());
                    }
                }
            }
        }
    }

    private static void placeCeilingTendrilsAt(
            WorldGenLevel level, BlockPos origin, int dx, int dz, RandomSource random, BlockState tendrils) {
        for (int dy = -24; dy >= -26; dy--) {
            BlockPos pos = origin.offset(dx, dy, dz);
            if (isOpenAirOrReplaceable(level, pos)
                    && level.getBlockState(pos.above()).isSolid()
                    && random.nextFloat() < 0.16F) {
                WorldgenFeatureSupport.safeSetBlock(level, pos, tendrils);
            }
        }
    }

    private static void buildRootVaultAndFeatures(
            WorldGenLevel level, BlockPos origin, RandomSource random, HiveProgressionTier tier, SinkholePalette p) {
        WorldgenFeatureSupport.safeSetBlock(
                level, origin.offset(3, -31, -16), Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState());
        WorldgenFeatureSupport.safeSetBlock(
                level, origin.offset(3, -30, -16), Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState());
        WorldgenFeatureSupport.safeSetBlock(
                level, origin.offset(4, -31, -15), Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState());
        WorldgenFeatureSupport.safeSetBlock(
                level, origin.offset(4, -30, -15), Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState());
        WorldgenFeatureSupport.safeSetBlock(level, origin.offset(4, -32, -16), p.stone());
        BlockPos sapVaultPos = origin.offset(4, -31, -16);
        if (WorldgenFeatureSupport.safeSetBlock(level, sapVaultPos, Blocks.CHEST.defaultBlockState())
                && level.getBlockEntity(sapVaultPos) instanceof ChestBlockEntity sapChest) {
            MycelialLootSystem.populateStructureChest(
                    level,
                    sapVaultPos,
                    sapChest,
                    MycelialLootSystem.SINKHOLE_ROOT_VAULT,
                    random,
                    StructureProgressionPolicy.resolveTier(level),
                    false);
        }

        BlockPos ventPos = origin.below(30);
        WorldgenFeatureSupport.safeSetBlock(level, ventPos.below(), p.archBrick());
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            WorldgenFeatureSupport.safeSetBlock(level, ventPos.relative(dir).below(), p.archBrick());
        }
        WorldgenFeatureSupport.safeSetBlock(level, ventPos, p.updraftVent());
        for (int dy = -29; dy <= 2; dy++) {
            WorldgenFeatureSupport.safeSetBlock(level, origin.offset(0, dy, 0), p.air());
        }

        BlockPos nodePedestal = origin.offset(4, -30, 0);
        BlockPos nodePos = nodePedestal.above();
        WorldgenFeatureSupport.safeSetBlock(level, nodePedestal.below(), p.archBrick());
        WorldgenFeatureSupport.safeSetBlock(level, nodePedestal, p.archBrick());
        SynapticNodeType nodeType = StructureProgressionPolicy.pickOutbreakNodeType(tier, random.nextFloat());
        WorldgenFeatureSupport.safeSetBlock(level, nodePos, resolveNodeBlockState(nodeType));
        if (level.getLevel() instanceof ServerLevel serverLevel) {
            PurificationZoneTracker.get(serverLevel).addNode(nodePos, nodeType);
        }
        BoundingBox cavernBox = new BoundingBox(
                origin.getX() - 10,
                origin.getY() - 32,
                origin.getZ() - 10,
                origin.getX() + 10,
                origin.getY() - 20,
                origin.getZ() + 10);
        VoxelStructureOps.placeSynapticConduit(
                level, cavernBox, ventPos.below(), nodePedestal.below(), p.archBrick(), p.amberVein());

        BlockPos chestPlinth = origin.offset(-4, -31, 0);
        BlockPos chestPos = chestPlinth.above();
        WorldgenFeatureSupport.safeSetBlock(level, chestPlinth, p.archBrick());
        BlockState chestState = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST);
        if (WorldgenFeatureSupport.safeSetBlock(level, chestPos, chestState)
                && level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
            MycelialLootSystem.populateStructureChest(
                    level, chestPos, chest, MycelialLootSystem.SINKHOLE_ROOT_VAULT, random, tier, false);
        }
    }

    private static BlockState resolveNodeBlockState(SynapticNodeType nodeType) {
        return switch (nodeType) {
            case SENTINEL -> ModBlocks.SENTINEL_NODE.get().defaultBlockState();
            case INCUBATOR -> ModBlocks.INCUBATOR_NODE.get().defaultBlockState();
            case RELAY, SYMBIOTIC -> ModBlocks.MYCELIAL_NODE.get().defaultBlockState();
        };
    }

    private static void spawnSinkholeFauna(WorldGenLevel level, BlockPos origin, RandomSource random) {
        BlockPos nodePos = origin.offset(4, -29, 0);
        RootKeeperEntity keeper = ModEntities.ROOT_KEEPER.get().create(level.getLevel());
        if (keeper != null) {
            keeper.moveTo(
                    origin.getX() + 3.5D,
                    origin.getY() - 29.8D,
                    origin.getZ() + 3.5D,
                    random.nextFloat() * 360.0F,
                    0.0F);
            keeper.finalizeSpawn(level, level.getCurrentDifficultyAt(nodePos), MobSpawnType.STRUCTURE, null);
            keeper.setPersistenceRequired();
            level.addFreshEntity(keeper);
        }
        BlockPos gliderAnchor = origin.below(18);
        for (int i = 0; i < 2; i++) {
            SporeGliderEntity glider = ModEntities.SPORE_GLIDER.get().create(level.getLevel());
            if (glider != null) {
                glider.moveTo(
                        origin.getX() + (i == 0 ? 0.5D : 1.5D),
                        origin.getY() - (i == 0 ? 14.0D : 24.0D),
                        origin.getZ() + (i == 0 ? 0.5D : -1.0D),
                        random.nextFloat() * 360.0F,
                        0.0F);
                glider.setHomeAnchor(gliderAnchor);
                glider.finalizeSpawn(level, level.getCurrentDifficultyAt(gliderAnchor), MobSpawnType.STRUCTURE, null);
                glider.setPersistenceRequired();
                level.addFreshEntity(glider);
            }
        }
    }

    private static int findSouthCaveTargetFloorDy(WorldGenLevel level, BlockPos origin) {
        int bestDy = -31;
        int bestDist = Integer.MAX_VALUE;
        for (int dz = 16; dz <= 24; dz += 2) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dy = -27; dy >= -33; dy--) {
                    BlockPos floor = origin.offset(dx, dy, dz);
                    if (level.isOutsideBuildHeight(floor) || level.isOutsideBuildHeight(floor.above(3))) {
                        continue;
                    }
                    if (level.getFluidState(floor).isEmpty()
                            && level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)
                            && isOpenAirOrReplaceable(level, floor.above(1))
                            && isOpenAirOrReplaceable(level, floor.above(2))
                            && isOpenAirOrReplaceable(level, floor.above(3))) {
                        int dist = Math.abs(dy - -31);
                        if (dist < bestDist) {
                            bestDist = dist;
                            bestDy = dy;
                        }
                    }
                }
            }
        }
        return bestDy;
    }

    private static Direction horizontalFacingTowardCenter(int lx, int lz) {
        if (Math.abs(lx) >= Math.abs(lz)) {
            return lx >= 0 ? Direction.WEST : Direction.EAST;
        }
        return lz >= 0 ? Direction.NORTH : Direction.SOUTH;
    }
}
