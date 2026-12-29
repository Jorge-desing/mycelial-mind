package com.alex.mycelialmind.world;

import com.alex.mycelialmind.config.MycelialConfig;
import com.alex.mycelialmind.event.MycelialOutbreakEvent;
import com.alex.mycelialmind.hive.HiveBlackboard;
import com.alex.mycelialmind.hive.HiveDoctrine;
import com.alex.mycelialmind.hive.HiveProgressionTier;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModDataMaps;
import com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle;
import com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor;
import com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode;
import com.alex.mycelialmind.world.structure.StructureProgressionPolicy;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.neoforge.common.NeoForge;

/** Generates a low mycelial fissure around a synaptic node. */
public class MycelialOutbreakFeature extends Feature<NoneFeatureConfiguration> {
    public MycelialOutbreakFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    public static final int MIN_OUTBREAK_SPACING = 56;

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        return placeInternal(context.level(), context.origin(), context.random(), true);
    }

    public static boolean generateOutbreakAt(WorldGenLevel level, BlockPos origin, RandomSource random) {
        return placeInternal(level, origin, random, false);
    }

    private static boolean placeInternal(
            WorldGenLevel level, BlockPos origin, RandomSource random, boolean enforceWorldgenGates) {
        BlockPos center = findAnchor(level, origin);
        if (center == null) {
            return false;
        }
        boolean isOverworld =
                level.getLevel() instanceof ServerLevel sl && sl.dimension().equals(Level.OVERWORLD);
        int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, center.getX(), center.getZ());
        boolean isSubterranean = center.getY() < surfaceY - 6;

        HiveProgressionTier tier = StructureProgressionPolicy.resolveTier(level);
        if (enforceWorldgenGates && isOverworld && !isSubterranean) {
            return SurfaceOutbreakFissure.generate(level, center, random, tier);
        }
        if (isSubterranean
                && enforceWorldgenGates
                && !TerrainPlacementPolicy.hasSafeSubterraneanOutbreakFooting(level, center)) {
            return false;
        }
        if (isOverworld && !isSubterranean) {
            if (enforceWorldgenGates
                    && !WorldgenFeatureSupport.canPassSurfacePlacementGates(
                            level, center, StructureProgressionPolicy.surfaceOutbreakMinSpawnDistance(tier))) {
                return false;
            }
            if (!TerrainPlacementPolicy.hasSuitableTwoRingSurfaceTerrain(level, center, 2, 4, 3, 3)) {
                return false;
            }
        }

        if (level.isOutsideBuildHeight(center.below())
                || !level.getBlockState(center.below()).isSolid()
                || !level.getFluidState(center).isEmpty()) {
            return false;
        }

        SynapticNodeType nodeType = StructureProgressionPolicy.pickOutbreakNodeType(tier, random.nextFloat());
        if (NeoForge.EVENT_BUS
                .post(new MycelialOutbreakEvent.PreSpawn(level, center, nodeType, isSubterranean))
                .isCanceled()) {
            return false;
        }
        int minSpacing = StructureProgressionPolicy.outbreakMinSpacing(tier);
        if (level.getLevel() instanceof ServerLevel serverLevel) {
            PurificationZoneTracker tracker = PurificationZoneTracker.get(serverLevel);
            if (tracker.isProtected(center) || !tracker.tryReserveNodePosition(center, minSpacing, nodeType)) {
                return false;
            }
        }

        BlockState nodeState =
                switch (nodeType) {
                    case SENTINEL -> ModBlocks.SENTINEL_NODE.get().defaultBlockState();
                    case INCUBATOR -> ModBlocks.INCUBATOR_NODE.get().defaultBlockState();
                    case RELAY, SYMBIOTIC -> ModBlocks.MYCELIAL_NODE.get().defaultBlockState();
                };
        level.setBlock(center, nodeState, 2);
        buildFissure(level, center, random, isSubterranean);
        if (isOverworld
                && isSubterranean
                && level.getBlockEntity(center)
                        instanceof com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity node) {
            node.markOutbreakOrigin();
        }

        BlockPos vaultCenter = center.below(4);
        if (random.nextFloat() < StructureProgressionPolicy.sealedBioVaultChance(tier)
                && canPlaceSealedBioVault(level, vaultCenter)) {
            placeSealedBioVault(level, vaultCenter, random, tier);
        }

        return true;
    }

    public static BlockState selectOutbreakRimState(
            CaveBiomeDegradeStyle style, StratumMode stratumMode, HiveDoctrine doctrine) {
        return switch (TerrainPlacementPolicy.selectOutbreakRimBlockId(style, stratumMode, doctrine)) {
            case "mycelialmind:chitin_pillar" -> ModBlocks.CHITIN_PILLAR.get().defaultBlockState();
            case "mycelialmind:luminescent_amber_vein" -> ModBlocks.LUMINESCENT_AMBER_VEIN
                    .get()
                    .defaultBlockState();
            case "minecraft:moss_block" -> Blocks.MOSS_BLOCK.defaultBlockState();
            case "minecraft:dripstone_block" -> Blocks.DRIPSTONE_BLOCK.defaultBlockState();
            case "minecraft:sculk" -> Blocks.SCULK.defaultBlockState();
            case "mycelialmind:mycelial_arch_brick" -> ModBlocks.MYCELIAL_ARCH_BRICK
                    .get()
                    .defaultBlockState();
            case "mycelialmind:root_sap_moss" -> ModBlocks.ROOT_SAP_MOSS.get().defaultBlockState();
            case "mycelialmind:creeping_mycelium" -> ModBlocks.CREEPING_MYCELIUM
                    .get()
                    .defaultBlockState();
            default -> ModBlocks.MYCELIAL_STONE.get().defaultBlockState();
        };
    }

    public static BlockState selectOutbreakFloraState(StratumMode stratumMode, HiveDoctrine doctrine, int distance) {
        return switch (TerrainPlacementPolicy.selectOutbreakFloraBlockId(stratumMode, doctrine, distance)) {
            case "mycelialmind:mycelial_arch_brick" -> ModBlocks.MYCELIAL_ARCH_BRICK
                    .get()
                    .defaultBlockState();
            case "mycelialmind:spore_bulb" -> ModBlocks.SPORE_BULB.get().defaultBlockState();
            case "mycelialmind:spore_vent" -> ModBlocks.SPORE_VENT.get().defaultBlockState();
            case "mycelialmind:root_sap_moss" -> ModBlocks.ROOT_SAP_MOSS.get().defaultBlockState();
            default -> ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.get().defaultBlockState();
        };
    }

    static void buildFissure(WorldGenLevel level, BlockPos center, RandomSource random, boolean underground) {
        CaveBiomeDegradeStyle style = TerrainPlacementPolicy.classifyCaveBiomeStyle(level.getBiome(center));
        StratumMode stratumMode = StratumMode.BALANCED;
        HiveDoctrine doctrine = HiveDoctrine.DORMANT;
        if (level.getLevel() instanceof ServerLevel serverLevel) {
            doctrine = HiveBlackboard.getDoctrine(serverLevel);
            if (MycelialConfig.readBooleanSafe(MycelialConfig.CHUNK_EPIGENETICS_ENABLED)
                    && serverLevel.hasChunkAt(center)) {
                stratumMode = EpigeneticStratumProcessor.resolveStratumMode(
                        ChunkEpigeneticsData.get(serverLevel, center), serverLevel.getGameTime());
            }
        }
        BlockState rimState = selectOutbreakRimState(style, stratumMode, doctrine);
        Direction axis = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        Direction side = axis.getClockWise();
        int halfLength = 4 + random.nextInt(3);
        int bend = random.nextBoolean() ? 1 : -1;
        for (int sign : new int[] {-1, 1}) {
            buildFissureArm(
                    level,
                    center,
                    random,
                    underground,
                    axis,
                    side,
                    halfLength,
                    bend,
                    sign,
                    rimState,
                    stratumMode,
                    doctrine);
        }
    }

    private static void buildFissureArm(
            WorldGenLevel level,
            BlockPos center,
            RandomSource random,
            boolean underground,
            Direction axis,
            Direction side,
            int halfLength,
            int bend,
            int sign,
            BlockState rimState,
            StratumMode stratumMode,
            HiveDoctrine doctrine) {
        int previousY = center.getY();
        for (int distance = 1; distance <= halfLength; distance++) {
            int shift = distance >= 3 ? bend : 0;
            BlockPos column = center.relative(axis, sign * distance).relative(side, shift);
            BlockPos floor = findSlopeFloor(level, column.getX(), previousY, column.getZ(), 1);
            if (floor == null || Math.abs(floor.getY() - previousY) > 1 || !canExcavateFissure(level, floor)) {
                break;
            }
            previousY = floor.getY();
            carveFissureStep(level, floor, random, side, bend, sign, distance, rimState, stratumMode, doctrine);
            if (underground && distance <= 3) {
                placeFissureCeilingTendril(level, floor, random);
            }
        }
    }

    private static void carveFissureStep(
            WorldGenLevel level,
            BlockPos floor,
            RandomSource random,
            Direction side,
            int bend,
            int sign,
            int distance,
            BlockState rimState,
            StratumMode stratumMode,
            HiveDoctrine doctrine) {
        carveFissureCell(level, floor, distance == 1 || (distance == 2 && random.nextBoolean()));
        carveFissureConnectorAndBranch(level, floor, side, bend, sign, distance);
        placeFissureRimAndFlora(level, floor, side, sign, distance, rimState, stratumMode, doctrine);
    }

    private static void carveFissureConnectorAndBranch(
            WorldGenLevel level, BlockPos floor, Direction side, int bend, int sign, int distance) {
        if (distance == 3) {
            BlockPos connector = floor.relative(side, -bend);
            if (canExcavateFissure(level, connector)) {
                carveFissureCell(level, connector, false);
            }
        }
        if (distance <= 2 || (distance == 3 && sign == 1)) {
            BlockPos branch = floor.relative(side, sign == 1 ? 1 : -1);
            if (canExcavateFissure(level, branch)) {
                carveFissureCell(level, branch, distance == 1);
            }
        }
    }

    private static void placeFissureRimAndFlora(
            WorldGenLevel level,
            BlockPos floor,
            Direction side,
            int sign,
            int distance,
            BlockState rimState,
            StratumMode stratumMode,
            HiveDoctrine doctrine) {
        placeFissureRimStone(
                level,
                floor.relative(side, sign == 1 ? -1 : 1),
                ModBlocks.MYCELIAL_STONE.get().defaultBlockState());
        BlockPos rim = floor.relative(side, sign == 1 ? 2 : -2);
        BlockState outerRim =
                distance % 2 == 0 ? rimState : ModBlocks.MYCELIAL_STONE.get().defaultBlockState();
        if (placeFissureRimStone(level, rim, outerRim)
                && distance % 2 == 0
                && isOpenAirOrReplaceable(level, rim.above())) {
            level.setBlock(rim.above(), selectOutbreakFloraState(stratumMode, doctrine, distance), 2);
        }
    }

    private static boolean placeFissureRimStone(WorldGenLevel level, BlockPos pos, BlockState state) {
        if (!isSafeToOverwrite(level, pos)
                || !canReplaceGround(level.getBlockState(pos))
                || !level.getFluidState(pos).isEmpty()) {
            return false;
        }
        level.setBlock(pos, state, 2);
        return true;
    }

    private static void placeFissureCeilingTendril(WorldGenLevel level, BlockPos floor, RandomSource random) {
        for (int height = 3; height <= 8; height++) {
            BlockPos ceiling = floor.above(height);
            if (level.isOutsideBuildHeight(ceiling)) {
                break;
            }
            if (level.getBlockState(ceiling).isSolid()) {
                if (isOpenAirOrReplaceable(level, ceiling.below()) && random.nextBoolean()) {
                    level.setBlock(
                            ceiling.below(), ModBlocks.MYCELIAL_TENDRILS.get().defaultBlockState(), 2);
                }
                break;
            }
        }
    }

    private static boolean canExcavateFissure(WorldGenLevel level, BlockPos floor) {
        BlockPos bottom = floor.below();
        return !level.isOutsideBuildHeight(bottom)
                && isSafeToOverwrite(level, floor)
                && isSafeToOverwrite(level, bottom)
                && canReplaceGround(level.getBlockState(floor))
                && canReplaceGround(level.getBlockState(bottom))
                && level.getBlockState(bottom).isSolid()
                && level.getFluidState(floor).isEmpty()
                && level.getFluidState(bottom).isEmpty()
                && isOpenAirOrReplaceable(level, floor.above());
    }

    private static void carveFissureCell(WorldGenLevel level, BlockPos floor, boolean luminous) {
        level.setBlock(
                floor.below(),
                (luminous ? ModBlocks.LUMINESCENT_AMBER_VEIN.get() : ModBlocks.MYCELIAL_STONE.get())
                        .defaultBlockState(),
                2);
        level.setBlock(floor, Blocks.AIR.defaultBlockState(), 2);
    }

    public static void placeSealedBioVault(
            WorldGenLevel level, BlockPos vaultCenter, RandomSource random, HiveProgressionTier tier) {
        if (level.isOutsideBuildHeight(vaultCenter) || !isSafeToOverwrite(level, vaultCenter)) {
            return;
        }
        BlockState archBrick = ModBlocks.MYCELIAL_ARCH_BRICK.get().defaultBlockState();
        BlockState amberVein = ModBlocks.LUMINESCENT_AMBER_VEIN.get().defaultBlockState();
        for (BlockPos raw : BlockPos.betweenClosed(vaultCenter.offset(-1, -1, -1), vaultCenter.offset(1, 1, 1))) {
            BlockPos p = raw.immutable();
            if (p.equals(vaultCenter) || level.isOutsideBuildHeight(p) || !isSafeToOverwrite(level, p)) {
                continue;
            }
            boolean isCorner = Math.abs(p.getX() - vaultCenter.getX()) == 1
                    && Math.abs(p.getY() - vaultCenter.getY()) == 1
                    && Math.abs(p.getZ() - vaultCenter.getZ()) == 1;
            level.setBlock(p, isCorner ? amberVein : archBrick, 2);
        }
        if (!level.isOutsideBuildHeight(vaultCenter.above(2)) && isSafeToOverwrite(level, vaultCenter.above(2))) {
            level.setBlock(vaultCenter.above(2), amberVein, 2);
        }
        level.setBlock(vaultCenter, Blocks.CHEST.defaultBlockState(), 2);
        if (level.getBlockEntity(vaultCenter) instanceof ChestBlockEntity chest) {
            MycelialLootSystem.populateStructureChest(
                    level,
                    vaultCenter,
                    chest,
                    MycelialLootSystem.selectSealedBioVaultTable(tier, random),
                    random,
                    tier,
                    false);
        }
    }

    private static boolean canPlaceSealedBioVault(WorldGenLevel level, BlockPos vaultCenter) {
        if (level.isOutsideBuildHeight(vaultCenter.below())
                || level.isOutsideBuildHeight(vaultCenter.above(2))
                || !isSafeToOverwrite(level, vaultCenter.above(2))
                || !level.getFluidState(vaultCenter.above(2)).isEmpty()) {
            return false;
        }
        int solidShell = 0;
        for (BlockPos p : BlockPos.betweenClosed(vaultCenter.offset(-1, -1, -1), vaultCenter.offset(1, 1, 1))) {
            if (level.isOutsideBuildHeight(p)
                    || !isSafeToOverwrite(level, p)
                    || !level.getFluidState(p).isEmpty()) {
                return false;
            }
            boolean solid = level.getBlockState(p).isSolid();
            if (p.getY() == vaultCenter.getY() - 1 && !solid) {
                return false;
            }
            if (!p.equals(vaultCenter) && solid) {
                solidShell++;
            }
        }
        return solidShell >= 20;
    }

    private static BlockPos findAnchor(WorldGenLevel level, BlockPos origin) {
        return WorldgenFeatureSupport.findVerticalCandidate(
                origin.getX(),
                origin.getY(),
                origin.getZ(),
                16,
                candidate -> !level.isOutsideBuildHeight(candidate)
                        && !level.isOutsideBuildHeight(candidate.above())
                        && isSafeToOverwrite(level, candidate)
                        && canReplaceGround(level.getBlockState(candidate))
                        && isOpenAirOrReplaceable(level, candidate.above())
                        && level.getFluidState(candidate.above()).isEmpty());
    }

    private static BlockPos findSlopeFloor(WorldGenLevel level, int x, int baseY, int z, int maxDeltaY) {
        return WorldgenFeatureSupport.findVerticalCandidate(
                x,
                baseY,
                z,
                maxDeltaY,
                p -> !level.isOutsideBuildHeight(p)
                        && !level.isOutsideBuildHeight(p.above())
                        && isSafeToOverwrite(level, p)
                        && canReplaceGround(level.getBlockState(p))
                        && isOpenAirOrReplaceable(level, p.above()));
    }

    private static boolean isSafeToOverwrite(WorldGenLevel level, BlockPos pos) {
        return WorldgenFeatureSupport.isSafeToOverwrite(level, pos)
                && !level.getBlockState(pos).is(ModBlocks.HIVE_PROTECTED_BLOCKS);
    }

    private static boolean isOpenAirOrReplaceable(WorldGenLevel level, BlockPos pos) {
        return WorldgenFeatureSupport.isOpenAirOrReplaceable(level, pos);
    }

    private static boolean canReplaceGround(BlockState state) {
        boolean defaultReplaceable = state.is(BlockTags.DIRT)
                || state.is(Blocks.GRASS_BLOCK)
                || state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(BlockTags.SAND)
                || state.is(BlockTags.TERRACOTTA)
                || state.is(Blocks.GRAVEL)
                || state.is(Blocks.MUD)
                || state.is(Blocks.CLAY)
                || state.is(Blocks.SNOW_BLOCK)
                || state.is(ModBlocks.MYCELIAL_STONE.get())
                || state.is(ModBlocks.CREEPING_MYCELIUM.get());
        ModDataMaps.OutbreakSubstrateData data = state.getBlockHolder().getData(ModDataMaps.OUTBREAK_SUBSTRATE);
        return ModDataMaps.OutbreakSubstrateData.resolveReplaceable(data, defaultReplaceable);
    }
}
