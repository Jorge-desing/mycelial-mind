package com.alex.mycelialmind.world.structure;

import static com.alex.mycelialmind.world.structure.StructurePieceSupport.registerNodeIfInside;
import static com.alex.mycelialmind.world.structure.StructurePieceSupport.setIfInside;

import com.alex.mycelialmind.config.MycelialConfig;
import com.alex.mycelialmind.entity.ColonyWardenEntity;
import com.alex.mycelialmind.entity.SporeBehemothEntity;
import com.alex.mycelialmind.hive.EvolutionRank;
import com.alex.mycelialmind.hive.HiveBlackboard;
import com.alex.mycelialmind.hive.HiveDoctrine;
import com.alex.mycelialmind.hive.HiveProgressionTier;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModEntities;
import com.alex.mycelialmind.registry.ModStructures;
import com.alex.mycelialmind.world.ChunkEpigeneticsData;
import com.alex.mycelialmind.world.MycelialLootSystem;
import com.alex.mycelialmind.world.SynapticNodeType;
import com.alex.mycelialmind.world.WfcCavernLayout;
import com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * Procedural 53x50x53 Organic-Alien Imperial Fungal Citadel for the Apex Matriarch:
 * - Abyssal Hanging Roots & stalactites (dy = -11..-1)
 * - Subterranean Throne Crypt (dy = -5..-1) with Throne Relic Chest
 * - Double Imperial Fungal Cap (dy = 14..38) with purple glass, amethyst & obsidian-amethyst lattice gills
 * - 6 Giant Coiling Tentacles wrapping the exterior hull
 * - South Processional Bridge, 4 Anatomical Effigies, Amber/Crimson Strain Chapels & Royal Apse
 * - Persistent Spore Behemoth + 2 Colony Wardens + Matriarch Altar throne
 */
public class MatriarchCitadelPiece extends StructurePiece {
    private static final int RADIUS = 26;
    private final BlockPos center;
    private boolean spawnedGuardians;

    public MatriarchCitadelPiece(BlockPos center) {
        super(
                ModStructures.MATRIARCH_CITADEL_PIECE.get(),
                0,
                new BoundingBox(
                        center.getX() - RADIUS,
                        center.getY() - 32,
                        center.getZ() - RADIUS,
                        center.getX() + RADIUS,
                        center.getY() + 48,
                        center.getZ() + RADIUS));
        this.center = center;
        this.spawnedGuardians = false;
    }

    public MatriarchCitadelPiece(CompoundTag tag) {
        super(ModStructures.MATRIARCH_CITADEL_PIECE.get(), tag);
        this.center = StructurePieceSupport.loadCenter(tag);
        this.spawnedGuardians = StructurePieceSupport.loadGuardians(tag);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        StructurePieceSupport.saveCenterAndGuardians(tag, center, spawnedGuardians);
    }

    private record CitadelPalette(
            BlockState archBrick,
            BlockState chitinPillar,
            BlockState lattice,
            BlockState amberVein,
            BlockState mycelium,
            BlockState stone,
            BlockState deepslate,
            BlockState deepslateTiles,
            BlockState basalt,
            BlockState bone,
            BlockState cryingObsidian,
            BlockState amethyst,
            BlockState purpleGlass,
            BlockState slab,
            BlockState wall,
            BlockState stairBase,
            BlockState chandelierLight) {
        static CitadelPalette resolve(
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalAccentSnapshot accent,
                ArchitecturalStructureAdapter.ResolvedPalette palette,
                StratumMode stratumMode,
                HiveDoctrine doctrine) {
            boolean custom = accent.hasCustomAccent();
            BlockState baseMycelium = ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState();
            if (stratumMode == StratumMode.CAUTERIZED_SCAR) {
                baseMycelium = ModBlocks.MYCELIAL_STONE.get().defaultBlockState();
            } else if (doctrine == HiveDoctrine.RECOVERY) {
                baseMycelium = ModBlocks.ROOT_SAP_MOSS.get().defaultBlockState();
            }
            BlockState baseStone = stratumMode == StratumMode.HYPER_SATURATED
                    ? ModBlocks.LUMINESCENT_AMBER_VEIN.get().defaultBlockState()
                    : ModBlocks.MYCELIAL_STONE.get().defaultBlockState();
            BlockState baseDeepslate = custom
                    ? palette.primaryWall()
                    : (doctrine == HiveDoctrine.SIEGE_ASSAULT
                            ? ModBlocks.MYCELIAL_ARCH_BRICK.get().defaultBlockState()
                            : Blocks.DEEPSLATE_BRICKS.defaultBlockState());
            BlockState baseDeepslateTiles = stratumMode == StratumMode.CAUTERIZED_SCAR
                    ? ModBlocks.CHITIN_PILLAR.get().defaultBlockState()
                    : (custom ? palette.primaryWall() : Blocks.DEEPSLATE_TILES.defaultBlockState());
            BlockState baseChandelierLight = stratumMode == StratumMode.HYPER_SATURATED
                    ? ModBlocks.SPORE_BULB.get().defaultBlockState()
                    : (custom ? palette.glowBlock() : Blocks.SHROOMLIGHT.defaultBlockState());
            return new CitadelPalette(
                    ModBlocks.MYCELIAL_ARCH_BRICK.get().defaultBlockState(),
                    ModBlocks.CHITIN_PILLAR.get().defaultBlockState(),
                    ModBlocks.BIO_CHITIN_LATTICE.get().defaultBlockState(),
                    ModBlocks.LUMINESCENT_AMBER_VEIN.get().defaultBlockState(),
                    baseMycelium,
                    baseStone,
                    baseDeepslate,
                    baseDeepslateTiles,
                    custom ? palette.structuralPillar() : Blocks.POLISHED_BASALT.defaultBlockState(),
                    Blocks.BONE_BLOCK.defaultBlockState(),
                    Blocks.CRYING_OBSIDIAN.defaultBlockState(),
                    Blocks.AMETHYST_BLOCK.defaultBlockState(),
                    Blocks.PURPLE_STAINED_GLASS.defaultBlockState(),
                    custom ? palette.slab() : Blocks.DEEPSLATE_BRICK_SLAB.defaultBlockState(),
                    custom ? palette.wallOrFence() : Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState(),
                    custom ? palette.stairBase() : Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState(),
                    baseChandelierLight);
        }
    }

    private static StratumMode resolveStratumModeForLevel(WorldGenLevel level, BlockPos pos) {
        if (level.getLevel() instanceof ServerLevel serverLevel
                && MycelialConfig.readBooleanSafe(MycelialConfig.CHUNK_EPIGENETICS_ENABLED)
                && serverLevel.hasChunkAt(pos)) {
            return EpigeneticStratumProcessor.resolveStratumMode(
                    ChunkEpigeneticsData.get(serverLevel, pos), serverLevel.getGameTime());
        }
        return StratumMode.BALANCED;
    }

    private static HiveDoctrine resolveDoctrineForLevel(WorldGenLevel level) {
        if (level.getLevel() instanceof ServerLevel serverLevel) {
            return HiveBlackboard.getDoctrine(serverLevel);
        }
        return HiveDoctrine.DORMANT;
    }

    public static BlockState selectWfcFloorState(
            WfcCavernLayout.Tile tile,
            StratumMode stratumMode,
            HiveDoctrine doctrine,
            BlockState deepslate,
            BlockState stone,
            BlockState mycelium,
            BlockState amberVein,
            BlockState sporeVent) {
        return switch (tile) {
            case STONE -> deepslate;
            case MYCELIUM_CORE -> mycelium;
            case VENT_PATCH -> {
                if (doctrine == HiveDoctrine.SIEGE_ASSAULT) {
                    yield sporeVent;
                }
                if (stratumMode == StratumMode.HYPER_SATURATED || doctrine == HiveDoctrine.RECOVERY) {
                    yield amberVein;
                }
                yield stone;
            }
            case MYCELIUM_EDGE,
                    MYCELIUM_EDGE_NE,
                    MYCELIUM_EDGE_SE,
                    MYCELIUM_EDGE_SW,
                    MYCELIUM_BORDER_N,
                    MYCELIUM_BORDER_E,
                    MYCELIUM_BORDER_S,
                    MYCELIUM_BORDER_W -> stone;
        };
    }

    @Override
    public void postProcess(
            WorldGenLevel level,
            StructureManager structureManager,
            ChunkGenerator generator,
            RandomSource random,
            BoundingBox box,
            ChunkPos chunkPos,
            BlockPos pivot) {
        var accent = ArchitecturalStructureAdapter.resolveAccentForLevel(level);
        var accentPalette = ArchitecturalStructureAdapter.resolvePalette(accent);
        StratumMode stratumMode = resolveStratumModeForLevel(level, center);
        HiveDoctrine doctrine = resolveDoctrineForLevel(level);
        CitadelPalette p = CitadelPalette.resolve(accent, accentPalette, stratumMode, doctrine);
        HiveProgressionTier tier = StructureProgressionPolicy.resolveTier(level);

        buildArenaFloorAndClearance(level, box, p, stratumMode, doctrine);
        buildGroundRoots(level, box, p);
        buildMidArenaButtresses(level, box, p);
        buildThroneCrypt(level, box, random, tier, p);
        buildStemWall(level, box, p);
        buildMainFungalCap(level, box, p);
        buildUpperCrownCap(level, box, p);
        buildCeilingAnchorTendons(level, box, p);
        buildOuterFloorCollar(level, box, p);
        buildCoilingTentacles(level, box, p);
        buildSouthProcessionalBridge(level, box, p);
        buildGuardianEffigies(level, box, p);
        buildTriforiumCatwalkAndStairs(level, box, p);
        buildChandeliersAndThroneDais(level, box, p);
        placeNodesAndChapels(level, box, random, tier, accent, p);
        spawnCitadelGuardiansIfNeeded(level, box, tier);
    }

    private void buildArenaFloorAndClearance(
            WorldGenLevel level, BoundingBox box, CitadelPalette p, StratumMode stratumMode, HiveDoctrine doctrine) {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState sporeVent = ModBlocks.SPORE_VENT.get().defaultBlockState();
        WfcCavernLayout.Tile[][] wfcFloor = WfcCavernLayout.generate(41, 41, center.asLong());
        for (int dx = -23; dx <= 23; dx++) {
            for (int dz = -23; dz <= 23; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist > 23.5) {
                    continue;
                }
                if (isCorbelRadial(dx, dz)) {
                    placeCorbelSteps(level, box, dx, dz, dist, p);
                }
                BlockState floorState;
                if (dist > 8.0 && dist < 20.5) {
                    WfcCavernLayout.Tile tile = wfcFloor[dz + 20][dx + 20];
                    floorState = selectWfcFloorState(
                            tile,
                            stratumMode,
                            doctrine,
                            p.deepslate(),
                            p.stone(),
                            p.mycelium(),
                            p.amberVein(),
                            sporeVent);
                } else {
                    floorState = selectArenaFloorBlock(dx, dz, dist, p);
                }
                setIfInside(level, box, center.offset(dx, 0, dz), floorState);
                if (dist < 21.5) {
                    clearColumnAboveFloor(level, box, dx, dz, air);
                }
            }
        }
    }

    private static boolean isCorbelRadial(int dx, int dz) {
        return Math.abs(dx) <= 2 || Math.abs(dz) <= 2 || Math.abs(Math.abs(dx) - Math.abs(dz)) <= 2;
    }

    private void placeCorbelSteps(WorldGenLevel level, BoundingBox box, int dx, int dz, double dist, CitadelPalette p) {
        for (int dy = -1; dy >= -4; dy--) {
            double innerR = 18.5 + (dy + 1) * 0.5;
            double outerR = 22.5 + (dy + 1) * 0.75;
            if (dist >= innerR && dist <= outerR) {
                setIfInside(level, box, center.offset(dx, dy, dz), dy <= -3 ? p.archBrick() : p.basalt());
            }
        }
    }

    private static BlockState selectArenaFloorBlock(int dx, int dz, double dist, CitadelPalette p) {
        if (dist >= 20.5) {
            return p.archBrick();
        }
        if (((Math.abs(dx) + Math.abs(dz)) % 5 == 0) && dist <= 18.0) {
            return p.mycelium();
        }
        if (dist <= 8.0 && (Math.abs(dx) <= 1 || Math.abs(dz) <= 1)) {
            return p.basalt();
        }
        return p.deepslate();
    }

    private void clearColumnAboveFloor(WorldGenLevel level, BoundingBox box, int dx, int dz, BlockState air) {
        for (int dy = 1; dy <= 34; dy++) {
            setIfInside(level, box, center.offset(dx, dy, dz), air);
        }
    }

    private void buildGroundRoots(WorldGenLevel level, BoundingBox box, CitadelPalette p) {
        for (int i = 0; i < 8; i++) {
            List<BlockPos> rootWaypoints = traceGroundRootWaypoints(level, box, i, p.mycelium());
            VoxelStructureOps.placeFaceConnectedPath(level, box, rootWaypoints, step -> selectRootMaterial(step, p));
        }
    }

    private List<BlockPos> traceGroundRootWaypoints(
            WorldGenLevel level, BoundingBox box, int armIndex, BlockState mycelium) {
        double ang = (Math.PI / 4.0) * armIndex + 0.15;
        List<BlockPos> waypoints = new ArrayList<>();
        waypoints.add(center.offset((int) Math.round(Math.cos(ang) * 18.0), 0, (int) Math.round(Math.sin(ang) * 18.0)));
        for (int dy = -1; dy >= -30; dy--) {
            double rad = 16.0 + Math.min(4.5, (-dy) * 0.22);
            int rx = (int) Math.round(Math.cos(ang) * rad + Math.sin(dy * 0.32 + armIndex) * 0.8);
            int rz = (int) Math.round(Math.sin(ang) * rad + Math.cos(dy * 0.32 + armIndex) * 0.8);
            BlockPos rp = center.offset(rx, dy, rz);
            if (rp.getY() <= level.getMinBuildHeight() + 1) {
                break;
            }
            waypoints.add(rp);
            if (dy <= -2 && box.isInside(rp) && anchorRootIntoTerrain(level, box, rp, mycelium)) {
                break;
            }
        }
        return waypoints;
    }

    private static boolean anchorRootIntoTerrain(
            WorldGenLevel level, BoundingBox box, BlockPos rp, BlockState mycelium) {
        BlockState existing = level.getBlockState(rp);
        if (existing.isAir() || !existing.isSolid() || existing.is(ModBlocks.MYCELIAL_ARCH_BRICK.get())) {
            return false;
        }
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos spread = rp.relative(d);
            if (box.isInside(spread) && level.getBlockState(spread).isSolid()) {
                level.setBlock(spread, mycelium, 2);
            }
        }
        return true;
    }

    private static BlockState selectRootMaterial(int step, CitadelPalette p) {
        if (step % 5 == 0) {
            return p.amberVein();
        }
        if (step % 3 == 0) {
            return p.cryingObsidian();
        }
        return step % 2 == 0 ? p.chitinPillar() : p.archBrick();
    }

    private void buildMidArenaButtresses(WorldGenLevel level, BoundingBox box, CitadelPalette p) {
        for (int i = 0; i < 8; i++) {
            double ang = (Math.PI / 4.0) * i;
            int bx = (int) Math.round(Math.cos(ang) * 14.0);
            int bz = (int) Math.round(Math.sin(ang) * 14.0);
            BlockPos topFloor = center.offset(bx, 0, bz);
            if (box.isInside(topFloor) && !level.getBlockState(topFloor).isAir()) {
                placeVerticalSupportPier(level, box, bx, bz, p);
            }
        }
    }

    private void placeVerticalSupportPier(WorldGenLevel level, BoundingBox box, int x, int z, CitadelPalette p) {
        for (int dy = -1; dy >= -12; dy--) {
            BlockPos colPos = center.offset(x, dy, z);
            if (!box.isInside(colPos) || colPos.getY() <= level.getMinBuildHeight() + 1) {
                break;
            }
            if (isSolidNonCitadelSupport(level.getBlockState(colPos), p)) {
                break;
            }
            setIfInside(level, box, colPos, dy % 3 == 0 ? p.chitinPillar() : p.archBrick());
        }
    }

    private static boolean isSolidNonCitadelSupport(BlockState existing, CitadelPalette p) {
        return !existing.isAir()
                && existing.isSolid()
                && existing.getFluidState().isEmpty()
                && !existing.is(p.archBrick().getBlock())
                && !existing.is(p.chitinPillar().getBlock());
    }

    private void buildThroneCrypt(
            WorldGenLevel level, BoundingBox box, RandomSource random, HiveProgressionTier tier, CitadelPalette p) {
        for (int dy = -5; dy <= -1; dy++) {
            for (int dx = -8; dx <= 8; dx++) {
                for (int dz = -8; dz <= 8; dz++) {
                    double r = Math.sqrt(dx * dx + dz * dz);
                    if (r <= 8.2) {
                        placeCryptBlock(level, box, dx, dy, dz, r, p);
                    }
                }
            }
        }
        placeCryptPillarsAndStairs(level, box, p);
        placeCryptAlcovesAndChest(level, box, random, tier, p);
    }

    private void placeCryptBlock(
            WorldGenLevel level, BoundingBox box, int dx, int dy, int dz, double r, CitadelPalette p) {
        BlockPos pos = center.offset(dx, dy, dz);
        if (dy == -5) {
            setIfInside(level, box, pos, (Math.abs(dx) + Math.abs(dz)) % 3 == 0 ? p.cryingObsidian() : p.archBrick());
            return;
        }
        if (dy == -1) {
            if (!(Math.abs(dx) == 6 && dz >= -1 && dz <= 2)) {
                setIfInside(level, box, pos, p.archBrick());
            }
            return;
        }
        if (r >= 6.4) {
            setIfInside(level, box, pos, Math.abs(dx) == 5 && Math.abs(dz) == 5 ? p.chitinPillar() : p.archBrick());
            return;
        }
        setIfInside(level, box, pos, Blocks.AIR.defaultBlockState());
    }

    private void placeCryptPillarsAndStairs(WorldGenLevel level, BoundingBox box, CitadelPalette p) {
        for (int sx : new int[] {-4, 4}) {
            for (int sz : new int[] {-4, 4}) {
                for (int dy = -4; dy <= -2; dy++) {
                    setIfInside(level, box, center.offset(sx, dy, sz), p.chitinPillar());
                }
            }
        }
        for (int side : new int[] {-6, 6}) {
            for (int step = 0; step < 4; step++) {
                setIfInside(
                        level,
                        box,
                        center.offset(side, -step, step - 1),
                        p.stairBase().setValue(StairBlock.FACING, Direction.SOUTH));
                for (int clearY = 1; clearY <= 3; clearY++) {
                    setIfInside(
                            level, box, center.offset(side, -step + clearY, step - 1), Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    private void placeCryptAlcovesAndChest(
            WorldGenLevel level, BoundingBox box, RandomSource random, HiveProgressionTier tier, CitadelPalette p) {
        for (int z = -3; z <= 3; z++) {
            if (z != 0) {
                setIfInside(level, box, center.offset(0, -5, z), p.amberVein());
            }
        }
        setIfInside(
                level, box, center.offset(-2, -4, 0), ModBlocks.SPORE_VENT.get().defaultBlockState());
        setIfInside(
                level, box, center.offset(2, -4, 0), ModBlocks.SPORE_VENT.get().defaultBlockState());
        for (int zSign : new int[] {-1, 1}) {
            setIfInside(level, box, center.offset(-1, -4, zSign * 7), p.archBrick());
            setIfInside(level, box, center.offset(-1, -3, zSign * 7), p.archBrick());
            setIfInside(level, box, center.offset(1, -4, zSign * 7), p.archBrick());
            setIfInside(level, box, center.offset(1, -3, zSign * 7), p.archBrick());
            setIfInside(level, box, center.offset(0, -4, zSign * 8), p.archBrick());
            setIfInside(level, box, center.offset(0, -3, zSign * 8), p.archBrick());
            setIfInside(level, box, center.offset(0, -4, zSign * 7), p.amberVein());
            setIfInside(level, box, center.offset(0, -3, zSign * 7), p.amethyst());
            setIfInside(
                    level, box, center.offset(0, -4, zSign * 6), Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState());
            setIfInside(
                    level, box, center.offset(0, -3, zSign * 6), Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState());
        }
        BlockPos cryptChestPos = center.offset(0, -4, 0);
        if (box.isInside(cryptChestPos)) {
            level.setBlock(cryptChestPos, Blocks.CHEST.defaultBlockState(), 2);
            if (level.getBlockEntity(cryptChestPos) instanceof ChestBlockEntity cryptChest) {
                MycelialLootSystem.populateStructureChest(
                        level, cryptChestPos, cryptChest, MycelialLootSystem.CITADEL_ROYAL_CRYPT, random, tier, false);
            }
        }
    }

    private void buildStemWall(WorldGenLevel level, BoundingBox box, CitadelPalette p) {
        for (int dy = 1; dy <= 13; dy++) {
            double stemR = 21.5 - Math.sin((dy / 13.0) * Math.PI) * 1.4;
            for (int dx = -23; dx <= 23; dx++) {
                for (int dz = -23; dz <= 23; dz++) {
                    if (isStemWallBlock(dx, dy, dz, stemR)) {
                        setIfInside(level, box, center.offset(dx, dy, dz), selectStemBlock(dx, dy, dz, p));
                    }
                }
            }
        }
    }

    private static boolean isStemWallBlock(int dx, int dy, int dz, double stemR) {
        double dist = Math.sqrt(dx * dx + dz * dz);
        return Math.abs(dist - stemR) <= 1.15 && !(dz > 16 && Math.abs(dx) <= 3 && dy <= 7);
    }

    private static BlockState selectStemBlock(int dx, int dy, int dz, CitadelPalette p) {
        double ribFactor = Math.abs(Math.sin(Math.atan2(dz, dx) * 4.0));
        if (ribFactor < 0.22) {
            return dy % 3 == 0 ? p.chitinPillar() : p.archBrick();
        }
        if (dy >= 5 && dy <= 10 && ribFactor > 0.72) {
            return dy % 2 == 0 ? p.purpleGlass() : p.lattice();
        }
        if (dy <= 2) {
            return p.basalt();
        }
        return dy % 2 == 0 ? p.deepslateTiles() : p.stone();
    }

    private void buildMainFungalCap(WorldGenLevel level, BoundingBox box, CitadelPalette p) {
        for (int dy = 14; dy <= 26; dy++) {
            double capR = 24.8 * Math.cos(((dy - 14) / 12.0) * Math.PI * 0.42);
            for (int dx = -25; dx <= 25; dx++) {
                for (int dz = -25; dz <= 25; dz++) {
                    double angle = Math.atan2(dz, dx);
                    double effR = capR + (dy <= 17 ? 1.1 * Math.sin(angle * 8.0) : 0.0);
                    double r = Math.sqrt(dx * dx + dz * dz);
                    if (r <= effR && r >= Math.max(0.0, effR - 3.2)) {
                        setIfInside(level, box, center.offset(dx, dy, dz), selectMainCapBlock(dy, r, angle, p));
                    }
                }
            }
        }
    }

    private static BlockState selectMainCapBlock(int dy, double r, double angle, CitadelPalette p) {
        if (dy == 14 && r >= 20.0) {
            return Math.abs(Math.sin(angle * 4.0)) < 0.25 ? p.amethyst() : p.purpleGlass();
        }
        if (Math.abs(Math.sin(angle * 4.0)) < 0.18) {
            return dy % 4 == 0 ? p.amberVein() : p.archBrick();
        }
        return dy == 18 || dy == 23 ? p.deepslateTiles() : p.stone();
    }

    private void buildUpperCrownCap(WorldGenLevel level, BoundingBox box, CitadelPalette p) {
        for (int dy = 27; dy <= 37; dy++) {
            double crownR = 11.5 * Math.cos(((dy - 27) / 10.0) * Math.PI * 0.46);
            double minR = dy == 27 ? 4.0 : Math.max(0.0, crownR - 2.8);
            for (int dx = -12; dx <= 12; dx++) {
                for (int dz = -12; dz <= 12; dz++) {
                    double r = Math.sqrt(dx * dx + dz * dz);
                    if (r <= crownR && r >= minR) {
                        setIfInside(
                                level, box, center.offset(dx, dy, dz), selectCrownBlock(dy, r, Math.atan2(dz, dx), p));
                    }
                }
            }
        }
    }

    private static BlockState selectCrownBlock(int dy, double r, double angle, CitadelPalette p) {
        if (dy >= 35) {
            return r <= 1.5 ? p.amberVein() : p.amethyst();
        }
        if (dy == 27) {
            return p.purpleGlass();
        }
        return Math.abs(Math.sin(angle * 4.0)) < 0.18 ? p.archBrick() : p.deepslateTiles();
    }

    private void buildCeilingAnchorTendons(WorldGenLevel level, BoundingBox box, CitadelPalette p) {
        for (int[] tPos : new int[][] {{-7, 0}, {7, 0}, {0, -7}, {0, 7}}) {
            if (hasSolidRoofAbove(level, tPos[0], tPos[1])) {
                placeCeilingTendonColumn(level, box, tPos[0], tPos[1], p);
            }
        }
    }

    private boolean hasSolidRoofAbove(WorldGenLevel level, int offsetX, int offsetZ) {
        for (int dy = 38; dy <= 56; dy++) {
            BlockPos probe = center.offset(offsetX, dy, offsetZ);
            if (!level.isOutsideBuildHeight(probe)) {
                BlockState st = level.getBlockState(probe);
                if (!st.isAir() && st.isSolid() && st.getFluidState().isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    private void placeCeilingTendonColumn(
            WorldGenLevel level, BoundingBox box, int offsetX, int offsetZ, CitadelPalette p) {
        for (int dy = 32; dy <= 46; dy++) {
            BlockPos tp = center.offset(offsetX, dy, offsetZ);
            if (!box.isInside(tp) || level.isOutsideBuildHeight(tp)) {
                break;
            }
            if (dy >= 38) {
                BlockState existing = level.getBlockState(tp);
                if (!existing.isAir()
                        && existing.isSolid()
                        && existing.getFluidState().isEmpty()) {
                    break;
                }
            }
            setIfInside(level, box, tp, dy % 4 == 0 ? p.amberVein() : p.chitinPillar());
        }
    }

    private void buildOuterFloorCollar(WorldGenLevel level, BoundingBox box, CitadelPalette p) {
        for (int dx = -25; dx <= 25; dx++) {
            for (int dz = -25; dz <= 25; dz++) {
                double dist = Math.hypot(dx, dz);
                if (dist <= 23.5 || dist > 25.0 || ((Math.abs(dx) + Math.abs(dz)) & 1) != 0) {
                    continue;
                }
                BlockPos collar = center.offset(dx, 0, dz);
                if (box.isInside(collar) && !level.isOutsideBuildHeight(collar.below())) {
                    BlockState below = level.getBlockState(collar.below());
                    if (!below.isAir()
                            && below.isSolid()
                            && below.getFluidState().isEmpty()) {
                        setIfInside(level, box, collar, p.stone());
                    }
                }
            }
        }
    }

    private void buildCoilingTentacles(WorldGenLevel level, BoundingBox box, CitadelPalette p) {
        for (int arm = 0; arm < 6; arm++) {
            List<BlockPos> waypoints = buildTentacleWaypoints(arm);
            VoxelStructureOps.placeFaceConnectedPath(
                    level,
                    box,
                    waypoints,
                    step -> step % 6 == 0 ? p.amberVein() : (step % 3 == 0 ? p.amethyst() : p.chitinPillar()));
        }
    }

    private List<BlockPos> buildTentacleWaypoints(int arm) {
        double baseAngle = (Math.PI / 3.0) * arm + 0.25;
        List<BlockPos> waypoints = new ArrayList<>();
        for (int step = 0; step <= 32; step++) {
            double frac = step / 32.0;
            double ang = baseAngle + frac * 1.45;
            double rad = 22.0 - Math.sin(frac * Math.PI) * 2.5 - frac * 1.5;
            int tx = (int) Math.round(Math.cos(ang) * rad);
            int tz = (int) Math.round(Math.sin(ang) * rad);
            int ty = (int) Math.round(frac * 27.0);
            if (tz > 15 && Math.abs(tx) <= 4 && ty <= 8) {
                continue;
            }
            if (waypoints.isEmpty() && ty > 0) {
                double anchorRad = 20.5;
                waypoints.add(center.offset(
                        (int) Math.round(Math.cos(ang) * anchorRad), ty, (int) Math.round(Math.sin(ang) * anchorRad)));
            }
            waypoints.add(center.offset(tx, ty, tz));
        }
        return waypoints;
    }

    private void buildSouthProcessionalBridge(WorldGenLevel level, BoundingBox box, CitadelPalette p) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (dir != Direction.SOUTH) {
                BlockPos plinth = center.relative(dir, 23).above();
                setIfInside(level, box, plinth, p.stairBase().setValue(StairBlock.FACING, dir.getOpposite()));
            }
        }
        for (int dz = 16; dz <= 24; dz++) {
            for (int dx = -3; dx <= 3; dx++) {
                setIfInside(level, box, center.offset(dx, 0, dz), Math.abs(dx) <= 1 ? p.basalt() : p.deepslate());
            }
            setIfInside(level, box, center.offset(-4, 1, dz), p.wall());
            setIfInside(level, box, center.offset(4, 1, dz), p.wall());
        }
        for (int px : new int[] {-3, 3}) {
            placeVerticalSupportPier(level, box, px, 24, p);
        }
        buildSouthApproachRamp(level, box, p);
        buildSouthPorticoArch(level, box, p);
    }

    private void buildSouthApproachRamp(WorldGenLevel level, BoundingBox box, CitadelPalette p) {
        for (int dx = -2; dx <= 2; dx++) {
            setIfInside(level, box, center.offset(dx, -1, 24), p.archBrick());
            for (int step = 0; step < 2; step++) {
                int dz = 25 + step;
                int topY = -1 - step;
                setIfInside(level, box, center.offset(dx, topY, dz), Math.abs(dx) <= 1 ? p.basalt() : p.archBrick());
                fillApproachRampBacking(level, box, dx, topY, dz, p.archBrick());
            }
        }
    }

    private void fillApproachRampBacking(
            WorldGenLevel level, BoundingBox box, int dx, int topY, int dz, BlockState archBrick) {
        for (int dy = 1; dy <= 6; dy++) {
            BlockPos backPos = center.offset(dx, topY - dy, dz);
            if (!box.isInside(backPos) || backPos.getY() <= level.getMinBuildHeight() + 1) {
                break;
            }
            BlockState existing = level.getBlockState(backPos);
            if (!existing.isAir()
                    && existing.isSolid()
                    && existing.getFluidState().isEmpty()
                    && !existing.is(archBrick.getBlock())) {
                break;
            }
            setIfInside(level, box, backPos, archBrick);
        }
    }

    private void buildSouthPorticoArch(WorldGenLevel level, BoundingBox box, CitadelPalette p) {
        for (int ox : new int[] {-4, 4}) {
            for (int dy = 1; dy <= 6; dy++) {
                setIfInside(level, box, center.offset(ox, dy, 22), p.chitinPillar());
            }
            setIfInside(level, box, center.offset(ox, 7, 22), p.amberVein());
        }
        for (int dx = -3; dx <= 3; dx++) {
            setIfInside(level, box, center.offset(dx, 7, 19), p.archBrick());
        }
        setIfInside(
                level,
                box,
                center.offset(-2, 6, 19),
                p.stairBase().setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.HALF, Half.TOP));
        setIfInside(
                level,
                box,
                center.offset(2, 6, 19),
                p.stairBase().setValue(StairBlock.FACING, Direction.EAST).setValue(StairBlock.HALF, Half.TOP));
    }

    private void buildGuardianEffigies(WorldGenLevel level, BoundingBox box, CitadelPalette p) {
        for (int ex : new int[] {-9, 9}) {
            for (int ez : new int[] {-9, 9}) {
                setIfInside(level, box, center.offset(ex, 1, ez), p.basalt());
                setIfInside(level, box, center.offset(ex, 2, ez), p.chitinPillar());
                setIfInside(level, box, center.offset(ex, 3, ez), p.bone());
                setIfInside(level, box, center.offset(ex, 4, ez), p.bone());
                setIfInside(level, box, center.offset(ex, 5, ez), p.chitinPillar());
                setIfInside(level, box, center.offset(ex, 6, ez), p.archBrick());
                setIfInside(level, box, center.offset(ex, 7, ez), p.amberVein());
                setIfInside(level, box, center.offset(ex, 8, ez), p.wall());
                int armDir = ex < 0 ? 1 : -1;
                setIfInside(level, box, center.offset(ex + armDir, 5, ez), p.wall());
                setIfInside(
                        level,
                        box,
                        center.offset(ex + armDir, 4, ez),
                        p.stairBase()
                                .setValue(StairBlock.FACING, ex < 0 ? Direction.WEST : Direction.EAST)
                                .setValue(StairBlock.HALF, Half.TOP));
            }
        }
    }

    private void buildTriforiumCatwalkAndStairs(WorldGenLevel level, BoundingBox box, CitadelPalette p) {
        for (int dx = -18; dx <= 18; dx++) {
            for (int dz = -18; dz <= 18; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist >= 14.5 && dist <= 17.5) {
                    BlockState catwalk = (Math.abs(dx) + Math.abs(dz)) % 3 == 0 ? p.lattice() : p.slab();
                    setIfInside(level, box, center.offset(dx, 10, dz), catwalk);
                    if (dist <= 15.3 && (Math.abs(dx) + Math.abs(dz)) % 2 == 0) {
                        setIfInside(level, box, center.offset(dx, 11, dz), p.wall());
                    }
                }
            }
        }
        for (int step = 0; step < 10; step++) {
            int sy = step + 1;
            int sz = -5 + step;
            for (int wx : new int[] {-15, -14, 14, 15}) {
                for (int fillY = 1; fillY < sy; fillY++) {
                    setIfInside(level, box, center.offset(wx, fillY, sz), p.deepslate());
                }
                setIfInside(
                        level,
                        box,
                        center.offset(wx, sy, sz),
                        p.stairBase().setValue(StairBlock.FACING, Direction.SOUTH));
                for (int clearY = 1; clearY <= 4; clearY++) {
                    setIfInside(level, box, center.offset(wx, sy + clearY, sz), Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    private void buildChandeliersAndThroneDais(WorldGenLevel level, BoundingBox box, CitadelPalette p) {
        VoxelStructureOps.placeAnchoredChain(
                level, box, center.offset(0, 36, 0), 8, p.archBrick(), p.chandelierLight());
        for (int[] c : new int[][] {{-8, 0}, {8, 0}, {0, -8}, {0, 8}}) {
            VoxelStructureOps.placeAnchoredChain(
                    level, box, center.offset(c[0], 25, c[1]), 5, p.archBrick(), p.chandelierLight());
        }
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                placeDaisColumn(level, box, dx, dz, p);
            }
        }
        setIfInside(level, box, center.above(4), ModBlocks.MATRIARCH_ALTAR.get().defaultBlockState());
    }

    private void placeDaisColumn(WorldGenLevel level, BoundingBox box, int dx, int dz, CitadelPalette p) {
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d <= 5.2) {
            setIfInside(level, box, center.offset(dx, 1, dz), p.archBrick());
        }
        if (d <= 3.2) {
            setIfInside(level, box, center.offset(dx, 2, dz), p.bone());
        }
        if (d <= 1.5) {
            setIfInside(level, box, center.offset(dx, 3, dz), dx == 0 && dz == 0 ? p.amberVein() : p.archBrick());
        }
    }

    private void placeNodesAndChapels(
            WorldGenLevel level,
            BoundingBox box,
            RandomSource random,
            HiveProgressionTier tier,
            com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalAccentSnapshot accent,
            CitadelPalette p) {
        BlockPos[] sentinels = {
            center.offset(0, 11, -16), center.offset(0, 11, 16), center.offset(-16, 11, 0), center.offset(16, 11, 0)
        };
        BlockPos[] incubators = {center.offset(-11, 11, -11), center.offset(11, 11, -11)};
        for (BlockPos sp : sentinels) {
            setIfInside(level, box, sp.below(), p.archBrick());
            setIfInside(level, box, sp, ModBlocks.SENTINEL_NODE.get().defaultBlockState());
            registerNodeIfInside(level, box, sp, SynapticNodeType.SENTINEL);
        }
        for (BlockPos ip : incubators) {
            setIfInside(level, box, ip.below(), p.archBrick());
            setIfInside(level, box, ip, ModBlocks.INCUBATOR_NODE.get().defaultBlockState());
            registerNodeIfInside(level, box, ip, SynapticNodeType.INCUBATOR);
        }
        placeStrainChapel(level, box, center.offset(-19, 1, 0), true, random, tier);
        placeStrainChapel(level, box, center.offset(19, 1, 0), false, random, tier);
        placeRoyalApse(level, box, center.offset(0, 1, -19), random, tier);
        VoxelStructureOps.placeSynapticConduit(level, box, center, center.offset(-19, 0, 0), p.basalt(), p.amberVein());
        VoxelStructureOps.placeSynapticConduit(level, box, center, center.offset(19, 0, 0), p.basalt(), p.amberVein());
        VoxelStructureOps.placeSynapticConduit(level, box, center, center.offset(0, 0, -19), p.basalt(), p.amberVein());
        VoxelStructureOps.placeSynapticConduit(
                level, box, center, center.offset(-14, 0, -5), p.basalt(), p.amberVein());
        VoxelStructureOps.placeSynapticConduit(level, box, center, center.offset(14, 0, -5), p.basalt(), p.amberVein());

        if (accent.hasCustomAccent()) {
            for (int[] spireOffset : new int[][] {{-11, -6}, {11, -6}, {-11, 6}, {11, 6}}) {
                ArchitecturalStructureAdapter.placeCitadelReflectionSpire(
                        level, box, center.offset(spireOffset[0], 1, spireOffset[1]), accent);
            }
        }
    }

    private void spawnCitadelGuardiansIfNeeded(WorldGenLevel level, BoundingBox box, HiveProgressionTier tier) {
        BlockPos spawnAnchor = center.above(2);
        if (spawnedGuardians || !box.isInside(spawnAnchor) || !(level.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        spawnedGuardians = true;
        SporeBehemothEntity behemoth = ModEntities.SPORE_BEHEMOTH.get().create(serverLevel);
        if (behemoth != null) {
            behemoth.moveTo(center.getX() + 0.5, center.getY() + 1.5, center.getZ() + 9.5, 180.0F, 0.0F);
            behemoth.finalizeSpawn(
                    serverLevel, serverLevel.getCurrentDifficultyAt(center), MobSpawnType.STRUCTURE, null);
            behemoth.setPersistenceRequired();
            serverLevel.addFreshEntity(behemoth);
        }
        EvolutionRank guardianRank = StructureProgressionPolicy.citadelGuardianRank(tier);
        for (int side : new int[] {-5, 5}) {
            ColonyWardenEntity warden = ModEntities.COLONY_WARDEN.get().create(serverLevel);
            if (warden != null) {
                warden.moveTo(center.getX() + side + 0.5, center.getY() + 1.5, center.getZ() + 7.5, 180.0F, 0.0F);
                warden.finalizeSpawn(
                        serverLevel, serverLevel.getCurrentDifficultyAt(center), MobSpawnType.STRUCTURE, null);
                if (guardianRank != EvolutionRank.BASE) {
                    warden.promoteRank(guardianRank);
                }
                warden.setPersistenceRequired();
                serverLevel.addFreshEntity(warden);
            }
        }
    }

    private void placeStrainChapel(
            WorldGenLevel level,
            BoundingBox box,
            BlockPos vaultPos,
            boolean amber,
            RandomSource random,
            HiveProgressionTier tier) {
        BlockState pillar =
                amber ? ModBlocks.CHITIN_PILLAR.get().defaultBlockState() : Blocks.CRIMSON_HYPHAE.defaultBlockState();
        BlockState glow = amber ? Blocks.OCHRE_FROGLIGHT.defaultBlockState() : Blocks.SHROOMLIGHT.defaultBlockState();
        BlockState accent = amber
                ? ModBlocks.LUMINESCENT_AMBER_VEIN.get().defaultBlockState()
                : Blocks.CRYING_OBSIDIAN.defaultBlockState();

        setIfInside(
                level,
                box,
                vaultPos.below(),
                ModBlocks.MYCELIAL_ARCH_BRICK.get().defaultBlockState());
        setIfInside(level, box, vaultPos.north(), pillar);
        setIfInside(level, box, vaultPos.south(), pillar);
        setIfInside(level, box, vaultPos.north().above(), accent);
        setIfInside(level, box, vaultPos.south().above(), accent);
        setIfInside(level, box, vaultPos.above(3), glow);
        if (box.isInside(vaultPos)) {
            level.setBlock(vaultPos, Blocks.CHEST.defaultBlockState(), 2);
            if (level.getBlockEntity(vaultPos) instanceof ChestBlockEntity chest) {
                MycelialLootSystem.populateStructureChest(
                        level,
                        vaultPos,
                        chest,
                        amber ? MycelialLootSystem.CITADEL_AMBER_CHAPEL : MycelialLootSystem.CITADEL_CRIMSON_CHAPEL,
                        random,
                        tier,
                        false);
            }
        }
    }

    private void placeRoyalApse(
            WorldGenLevel level, BoundingBox box, BlockPos vaultPos, RandomSource random, HiveProgressionTier tier) {
        setIfInside(
                level,
                box,
                vaultPos.below(),
                ModBlocks.MYCELIAL_ARCH_BRICK.get().defaultBlockState());
        setIfInside(
                level,
                box,
                vaultPos.west(),
                ModBlocks.REINFORCED_BIO_BARRIER.get().defaultBlockState());
        setIfInside(level, box, vaultPos.east(), ModBlocks.SPORE_VENT.get().defaultBlockState());
        if (box.isInside(vaultPos)) {
            level.setBlock(vaultPos, Blocks.CHEST.defaultBlockState(), 2);
            if (level.getBlockEntity(vaultPos) instanceof ChestBlockEntity chest) {
                MycelialLootSystem.populateStructureChest(
                        level, vaultPos, chest, MycelialLootSystem.CITADEL_ROYAL_CRYPT, random, tier, false);
            }
        }
    }
}
