package com.alex.mycelialmind.test;

import static com.alex.mycelialmind.test.MycelialGameTestSupport.*;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.block.entity.SynapticBenchBlockEntity;
import com.alex.mycelialmind.config.MycelialConfig;
import com.alex.mycelialmind.entity.ApexMatriarchEntity;
import com.alex.mycelialmind.entity.ColonyWardenEntity;
import com.alex.mycelialmind.entity.SporelingEntity;
import com.alex.mycelialmind.hive.AdaptationTrait;
import com.alex.mycelialmind.hive.EvolutionRank;
import com.alex.mycelialmind.hive.HiveMindSavedData;
import com.alex.mycelialmind.hive.HiveWaveDirector;
import com.alex.mycelialmind.hive.PlayerDiscoveryData;
import com.alex.mycelialmind.hive.ProgressionGoalEngine;
import com.alex.mycelialmind.hive.StimulusType;
import com.alex.mycelialmind.item.GeneticSampleItem;
import com.alex.mycelialmind.registry.ModAttachments;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModDataComponents;
import com.alex.mycelialmind.registry.ModEffects;
import com.alex.mycelialmind.registry.ModEntities;
import com.alex.mycelialmind.registry.ModItems;
import com.alex.mycelialmind.world.ModDimensions;
import com.alex.mycelialmind.world.MycelialOutbreakFeature;
import com.alex.mycelialmind.world.PurificationZoneTracker;
import com.alex.mycelialmind.world.SynapticNodeType;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Automated NeoForge GameTests for Worldgen, Structures, Outbreak Growth, and Sinkhole Ecosystems.
 */
@PrefixGameTestTemplate(false)
public final class WorldgenAndOutbreakGameTests {
    private WorldgenAndOutbreakGameTests() {}

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "surface_hive_feature")
    public static void surfaceHiveFeaturePlacesNodesAndTrackerRegistersThem(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        fillPlatform(
                level,
                helper.absolutePos(new BlockPos(4, 0, 4)),
                -9,
                9,
                -9,
                9,
                0,
                Blocks.GRASS_BLOCK.defaultBlockState());
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        tracker.clearAll();
        BlockPos originAbs = helper.absolutePos(new BlockPos(4, 1, 4));
        boolean placed =
                com.alex.mycelialmind.world.SurfaceHiveFeature.generateHiveAt(level, originAbs, level.getRandom());
        boolean ok = placed
                && level.getBlockState(originAbs).is(ModBlocks.INCUBATOR_NODE.get())
                && level.getBlockState(originAbs.above(3)).is(ModBlocks.SENTINEL_NODE.get())
                && tracker.getNodeType(originAbs) == SynapticNodeType.INCUBATOR;
        tracker.removeNode(originAbs);
        tracker.removeNode(originAbs.above(3));
        if (!ok) {
            helper.fail("Expected SurfaceHiveFeature to generate Incubator+Sentinel dome and register nodes.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void worldgenOutbreakAndSurfaceHivePlacementIntegrity(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        BlockPos base = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockPos hiveOrigin = base.offset(16, 1, 0);
        for (var entry : tracker.getNodesWithin(hiveOrigin, 1_000_000_000, 128)) {
            tracker.removeNode(entry.getKey());
        }

        // Prepare flat dirt substrate for SurfaceHiveFeature (outer 2-ring radius 8)
        fillBoxByYOffset(
                level,
                hiveOrigin,
                -9,
                9,
                -9,
                9,
                -1,
                4,
                0,
                Blocks.DIRT.defaultBlockState(),
                Blocks.AIR.defaultBlockState());

        boolean generated =
                com.alex.mycelialmind.world.SurfaceHiveFeature.generateHiveAt(level, hiveOrigin, level.getRandom());
        if (!generated) {
            helper.fail("Expected SurfaceHiveFeature.generateHiveAt to succeed on solid dirt substrate.");
            return;
        }

        var hiveReport = com.alex.mycelialmind.world.WorldgenAuditEngine.inspectSurfaceHive(level, tracker, hiveOrigin);
        if (!hiveReport.valid()) {
            helper.fail("SurfaceHive integrity check failed: " + hiveReport.toJson());
            return;
        }

        // Cleanup placed hive nodes before placing outbreak nearby
        tracker.removeNode(hiveOrigin);
        tracker.removeNode(hiveOrigin.above(3));

        // Verify MycelialOutbreakFeature placement on dirt
        BlockPos outbreakOrigin = base.offset(-24, 1, 0);
        fillBoxByYOffset(
                level,
                outbreakOrigin,
                -5,
                5,
                -5,
                5,
                -2,
                0,
                0,
                Blocks.DIRT.defaultBlockState(),
                Blocks.AIR.defaultBlockState());
        boolean outbreakPlaced =
                MycelialOutbreakFeature.generateOutbreakAt(level, outbreakOrigin.below(), level.getRandom());
        if (!outbreakPlaced) {
            helper.fail("Expected MycelialOutbreakFeature.place to succeed on dirt substrate.");
            return;
        }

        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void worldgenSanctumJigsawPlacementAndBiomeModifiersRegistered(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var placedReg = level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE);
        for (String id : java.util.List.of(
                "mycelial_outbreak", "surface_spore_patch", "deep_mycelium_outbreak", "surface_hive")) {
            ResourceLocation rl = ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, id);
            if (!placedReg.containsKey(rl)) {
                helper.fail("Missing PlacedFeature in registry: " + rl);
                return;
            }
        }

        var gridStats = com.alex.mycelialmind.world.WorldgenAuditEngine.auditSanctumJigsawGrid(
                level, new net.minecraft.world.level.ChunkPos(0, 0), 128);
        if (!gridStats.structureSetRegistered()
                || gridStats.spacingChunks() != 64
                || gridStats.separationChunks() != 32
                || !gridStats.separationInvariantOk()
                || gridStats.candidateCount() < 2) {
            helper.fail("Sanctum Jigsaw grid audit failed: " + gridStats.toJson());
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void worldgenPlacementUsesHiveTierRarityAndProgressionPolicy(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var placedReg = level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE);
        for (String id : java.util.List.of(
                "mycelial_outbreak", "surface_spore_patch", "deep_mycelium_outbreak", "surface_hive")) {
            var holder = placedReg.get(ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, id));
            var rarityOpt = holder == null
                    ? java.util.Optional.<com.alex.mycelialmind.world.HiveTierRarityPlacement>empty()
                    : holder.placement().stream()
                            .filter(p -> p instanceof com.alex.mycelialmind.world.HiveTierRarityPlacement)
                            .map(p -> (com.alex.mycelialmind.world.HiveTierRarityPlacement) p)
                            .findFirst();
            if (rarityOpt.isEmpty()) {
                helper.fail("PlacedFeature " + id + " must use HiveTierRarityPlacement.");
                return;
            }
            var placement = rarityOpt.get();
            for (var tier : com.alex.mycelialmind.hive.HiveProgressionTier.values()) {
                int expected =
                        switch (id) {
                            case "mycelial_outbreak" -> com.alex.mycelialmind.world.structure.StructureProgressionPolicy
                                    .outbreakRarityChance(tier);
                            case "surface_spore_patch" -> com.alex.mycelialmind.world.structure
                                    .StructureProgressionPolicy.surfaceOutbreakRarityChance(tier);
                            case "deep_mycelium_outbreak" -> com.alex.mycelialmind.world.structure
                                    .StructureProgressionPolicy.deepMyceliumOutbreakRarityChance(tier);
                            default -> com.alex.mycelialmind.world.structure.StructureProgressionPolicy
                                    .surfaceHiveRarityChance(tier);
                        };
                if (placement.chanceForTier(tier) != expected) {
                    helper.fail("PlacedFeature " + id + " chance mismatch at tier " + tier + ": expected=" + expected
                            + " actual=" + placement.chanceForTier(tier));
                    return;
                }
            }
        }

        var setReg = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        var citadelSet = setReg.get(ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "matriarch_citadel"));
        if (citadelSet == null
                || !(citadelSet.placement()
                        instanceof
                        net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement
                        spread)
                || spread.spacing() != 72
                || spread.separation() != 36) {
            helper.fail("matriarch_citadel StructureSet must have spacing=72, separation=36.");
            return;
        }

        var hive = HiveMindSavedData.get(level);
        hive.resetAll();
        if (com.alex.mycelialmind.world.structure.StructureProgressionPolicy.resolveTier(level)
                != com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT) {
            helper.fail("Expected DORMANT tier after hive.resetAll().");
            return;
        }
        hive.recordStimulus(com.alex.mycelialmind.hive.StimulusType.FIRE, 400.0);
        if (com.alex.mycelialmind.world.structure.StructureProgressionPolicy.resolveTier(level)
                        .ordinal()
                < com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED.ordinal()) {
            helper.fail("Expected progression tier to advance on high stimulus.");
            return;
        }
        hive.resetAll();
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "structures")
    public static void architecturalBlocksAndMatriarchAltarSummonsApexMatriarch(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        if (ModBlocks.CHITIN_PILLAR.get() == null
                || ModBlocks.MYCELIAL_ARCH_BRICK.get() == null
                || ModBlocks.BIO_CHITIN_LATTICE.get() == null
                || ModBlocks.LUMINESCENT_AMBER_VEIN.get() == null
                || ModBlocks.MATRIARCH_ALTAR.get() == null) {
            helper.fail("One or more architectural blocks failed to register.");
            return;
        }
        BlockPos altarRel = new BlockPos(4, 2, 4);
        helper.setBlock(altarRel, ModBlocks.MATRIARCH_ALTAR.get());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.OVERMIND_ESSENCE.get()));
        BlockPos altarAbs = helper.absolutePos(altarRel);
        BlockState state = level.getBlockState(altarAbs);
        state.useItemOn(
                player.getMainHandItem(),
                level,
                player,
                InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(altarAbs), Direction.UP, altarAbs, false));
        var matriarchs = level.getEntitiesOfClass(ApexMatriarchEntity.class, new AABB(altarAbs).inflate(16.0D));
        if (matriarchs.isEmpty()) {
            helper.fail("MatriarchAltarBlock did not summon ApexMatriarchEntity when activated with Overmind Essence.");
            return;
        }
        matriarchs.forEach(ApexMatriarchEntity::discard);
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "structures_surface_hive")
    public static void monumentalSurfaceHiveGeneratesButtressesAndTwinChests(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        BlockPos origin = helper.absolutePos(new BlockPos(12, 160, 12));
        clearAirBox(level, origin.offset(-10, -6, -10), origin.offset(10, 16, 10));
        fillBlocks(level, origin.offset(-10, -2, -10), origin.offset(10, -1, 10), Blocks.STONE.defaultBlockState());
        try {
            boolean placed =
                    com.alex.mycelialmind.world.SurfaceHiveFeature.generateHiveAt(level, origin, level.getRandom());
            if (!placed) {
                helper.fail("SurfaceHiveFeature.generateHiveAt returned false on flat stone platform.");
                return;
            }
            var report = com.alex.mycelialmind.world.WorldgenAuditEngine.inspectSurfaceHive(level, tracker, origin);
            if (!report.valid()) {
                helper.fail("Monumental SurfaceHive failed WorldgenAuditEngine.inspectSurfaceHive: " + report.toJson());
                return;
            }
            if (!(level.getBlockEntity(origin.offset(0, 5, -3))
                    instanceof net.minecraft.world.level.block.entity.ChestBlockEntity)) {
                helper.fail("Expected secondary upper gallery chest at origin.offset(0, 5, -3).");
                return;
            }
            if (!(level.getBlockEntity(origin.offset(0, -4, -3))
                    instanceof net.minecraft.world.level.block.entity.ChestBlockEntity)) {
                helper.fail("Expected subterranean Root Crypt chest at origin.offset(0, -4, -3).");
                return;
            }
            boolean foundButtress = false;
            boolean foundGothicDetail = false;
            boolean foundFungalCap = false;
            for (int dx = -9; dx <= 9; dx++) {
                for (int dz = -9; dz <= 9; dz++) {
                    for (int dy = 0; dy <= 16; dy++) {
                        BlockState s = level.getBlockState(origin.offset(dx, dy, dz));
                        if (s.is(ModBlocks.CHITIN_PILLAR.get()) || s.is(ModBlocks.BIO_CHITIN_LATTICE.get())) {
                            foundButtress = true;
                        }
                        if (s.is(Blocks.CHAIN) || s.is(Blocks.DEEPSLATE_BRICK_WALL)) {
                            foundGothicDetail = true;
                        }
                        if (s.is(Blocks.AMETHYST_BLOCK) || s.is(Blocks.PURPLE_STAINED_GLASS)) {
                            foundFungalCap = true;
                        }
                    }
                }
            }
            if (!foundButtress || !foundGothicDetail || !foundFungalCap) {
                helper.fail(
                        "Monumental SurfaceHive missing buttresses, chain/wall details, or fungal cap amethyst/glass.");
                return;
            }
            var hiveBox = new net.minecraft.world.level.levelgen.structure.BoundingBox(
                    origin.getX() - 9,
                    origin.getY() - 1,
                    origin.getZ() - 9,
                    origin.getX() + 9,
                    origin.getY() + 16,
                    origin.getZ() + 9);
            var hiveFloating = com.alex.mycelialmind.world.structure.VoxelStructureOps.findDisconnectedPositions(
                    level,
                    hiveBox,
                    origin,
                    s -> !s.isAir()
                            && !s.is(Blocks.STONE)
                            && !s.is(Blocks.BEDROCK)
                            && !s.is(Blocks.BARRIER)
                            && !s.is(ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.get())
                            && !s.is(ModBlocks.SPORE_BULB.get()));
            hiveFloating.removeIf(
                    p -> p.getY() == origin.getY() - 1 && level.getBlockState(p).is(ModBlocks.CREEPING_MYCELIUM.get()));
            if (!hiveFloating.isEmpty()) {
                BlockPos sample = hiveFloating.get(0);
                helper.fail("SurfaceHiveFeature has " + hiveFloating.size()
                        + " disconnected above-ground blocks, origin=" + origin + ", positions=" + hiveFloating
                        + ", sample=" + sample + " state=" + level.getBlockState(sample));
                return;
            }
            var cryptBox = new net.minecraft.world.level.levelgen.structure.BoundingBox(
                    origin.getX() - 4,
                    origin.getY() - 5,
                    origin.getZ() - 4,
                    origin.getX() + 4,
                    origin.getY(),
                    origin.getZ() + 4);
            var cryptFloating = com.alex.mycelialmind.world.structure.VoxelStructureOps.findDisconnectedPositions(
                    level,
                    cryptBox,
                    origin,
                    s -> !s.isAir() && !s.is(Blocks.STONE) && !s.is(Blocks.BEDROCK) && !s.is(Blocks.BARRIER));
            if (!cryptFloating.isEmpty()) {
                BlockPos sample = cryptFloating.get(0);
                helper.fail("SurfaceHiveFeature crypt has " + cryptFloating.size() + " disconnected blocks, sample="
                        + sample + " state=" + level.getBlockState(sample));
                return;
            }
            helper.succeed();
        } finally {
            tracker.removeNode(origin);
            tracker.removeNode(origin.above(3));
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "structures")
    public static void hiveSanctumMultiRoomPoolsAndMatriarchCitadelRegistered(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var registries = level.registryAccess();
        var poolReg = registries.registryOrThrow(Registries.TEMPLATE_POOL);
        for (String nsPrefix : List.of("hive_sanctum/", "nether_breach/", "end_spore_spire/")) {
            List<String> expectedPools = nsPrefix.equals("hive_sanctum/")
                    ? List.of("start_pool", "corridors", "rooms", "caps")
                    : List.of("start_pool", "bridges", "wings", "caps");
            for (String pool : expectedPools) {
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, nsPrefix + pool);
                if (!poolReg.containsKey(id)) {
                    helper.fail("Missing template pool: " + id);
                    return;
                }
            }
        }
        var procReg = registries.registryOrThrow(Registries.PROCESSOR_LIST);
        for (String proc : List.of("architectural_reflection", "nether_breach_degrade", "end_spire_degrade")) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, proc);
            if (!procReg.containsKey(id)) {
                helper.fail("Missing processor list: " + id);
                return;
            }
        }
        var tm = level.getStructureManager();
        for (String piece : List.of(
                "hive_sanctum/sanctum_atrium",
                "hive_sanctum/corridor_straight",
                "hive_sanctum/corridor_turn",
                "hive_sanctum/corridor_cross",
                "hive_sanctum/vertical_shaft",
                "hive_sanctum/ribbed_nave",
                "hive_sanctum/forbidden_lab",
                "hive_sanctum/ossuary_crypt",
                "hive_sanctum/spore_vault",
                "hive_sanctum/incubation_wing",
                "hive_sanctum/quarantine_ward",
                "hive_sanctum/tactical_gallery",
                "hive_sanctum/secret_reliquary",
                "hive_sanctum/cap_end",
                "twisted_reflection/spire_tower",
                "twisted_reflection/gallery_hall",
                "twisted_reflection/vault_bunker",
                "twisted_reflection/sentinel_cloister",
                "nether_breach/breach_sanctum",
                "nether_breach/basalt_bridge",
                "nether_breach/pyro_barracks",
                "nether_breach/magma_conduit",
                "nether_breach/watchtower_keep",
                "nether_breach/breach_cap",
                "end_spore_spire/spire_keep",
                "end_spore_spire/void_bridge",
                "end_spore_spire/resonance_observatory",
                "end_spore_spire/void_crypt",
                "end_spore_spire/purpur_bastion",
                "end_spore_spire/spire_cap")) {
            ResourceLocation pid = ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, piece);
            if (tm.get(pid).isEmpty()) {
                helper.fail("Failed to load NBT template: " + pid);
                return;
            }
        }
        var structReg = registries.registryOrThrow(Registries.STRUCTURE);
        if (!structReg.containsKey(ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "hive_sanctum"))
                || !structReg.containsKey(
                        ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "matriarch_citadel"))
                || !structReg.containsKey(
                        ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "nether_mycelial_breach"))
                || !structReg.containsKey(
                        ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "end_spore_spire"))) {
            helper.fail(
                    "Missing hive_sanctum, matriarch_citadel, nether_mycelial_breach, or end_spore_spire in Structure registry.");
            return;
        }
        var setReg = registries.registryOrThrow(Registries.STRUCTURE_SET);
        if (!setReg.containsKey(ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "matriarch_citadel"))
                || !setReg.containsKey(
                        ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "nether_mycelial_breach"))
                || !setReg.containsKey(ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "end_spore_spire"))) {
            helper.fail(
                    "Missing matriarch_citadel, nether_mycelial_breach, or end_spore_spire in StructureSet registry.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "structures", timeoutTicks = 800)
    public static void matriarchCitadelPieceGeneratesCryptChapelsAndGuardians(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forced = forceArenaChunks(helper, 0, 52, 0, 52);
        BlockPos center = helper.absolutePos(new BlockPos(26, 10, 26));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        level.isPositionEntityTicking(center)
                                && forced.stream().allMatch(chunk -> level.areEntitiesLoaded(chunk.toLong())),
                        "Expected the forced citadel arena chunks to finish loading entities."))
                .thenExecute(() -> {
                    try {
                        var piece = new com.alex.mycelialmind.world.structure.MatriarchCitadelPiece(center);
                        var box = piece.getBoundingBox();
                        piece.postProcess(
                                level,
                                level.structureManager(),
                                level.getChunkSource().getGenerator(),
                                level.getRandom(),
                                box,
                                new net.minecraft.world.level.ChunkPos(center),
                                center);

                        helper.assertTrue(
                                level.getBlockState(center.above(4)).is(ModBlocks.MATRIARCH_ALTAR.get()),
                                "MatriarchCitadelPiece did not place MATRIARCH_ALTAR at center.above(4).");
                        helper.assertTrue(
                                level.getBlockEntity(center.offset(0, -4, 0))
                                        instanceof net.minecraft.world.level.block.entity.ChestBlockEntity,
                                "MatriarchCitadelPiece did not place Throne Relic Chest in crypt at center.offset(0, -4, 0).");
                        helper.assertTrue(
                                level.getBlockEntity(center.offset(-19, 1, 0))
                                                instanceof net.minecraft.world.level.block.entity.ChestBlockEntity
                                        && level.getBlockEntity(center.offset(19, 1, 0))
                                                instanceof net.minecraft.world.level.block.entity.ChestBlockEntity,
                                "MatriarchCitadelPiece did not place Amber/Crimson Strain Chapel chests.");
                        var guardians = level.getEntitiesOfClass(
                                com.alex.mycelialmind.entity.MycelialMob.class,
                                new AABB(center).inflate(24.0D),
                                m -> m instanceof com.alex.mycelialmind.entity.SporeBehemothEntity
                                        || m instanceof ColonyWardenEntity);
                        helper.assertTrue(
                                guardians.size() >= 3,
                                "Expected SporeBehemoth + 2 ColonyWarden guardians in MatriarchCitadel, found "
                                        + guardians.size());
                        guardians.forEach(net.minecraft.world.entity.Entity::discard);
                        var tracker = PurificationZoneTracker.get(level);
                        tracker.removeNode(center.offset(0, 11, -16));
                        tracker.removeNode(center.offset(0, 11, 16));
                        tracker.removeNode(center.offset(-16, 11, 0));
                        tracker.removeNode(center.offset(16, 11, 0));
                        tracker.removeNode(center.offset(-11, 11, -11));
                        tracker.removeNode(center.offset(11, 11, -11));
                    } finally {
                        releaseArenaChunks(level, forced);
                    }
                })
                .thenSucceed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "structures")
    public static void structuresHaveZeroFloatingBlocksAndValidCirculation(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        java.util.function.Predicate<BlockState> isModStructure =
                s -> !s.isAir() && !s.is(Blocks.STONE) && !s.is(Blocks.BEDROCK) && !s.is(Blocks.BARRIER);

        BlockPos outbreakPos = helper.absolutePos(new BlockPos(8, 120, 8));
        fillBlocks(
                level, outbreakPos.offset(-5, -2, -5), outbreakPos.offset(5, -1, 5), Blocks.STONE.defaultBlockState());
        boolean outbreakPlaced = MycelialOutbreakFeature.generateOutbreakAt(level, outbreakPos, level.getRandom());
        if (!outbreakPlaced) {
            helper.fail("MycelialOutbreakFeature.place returned false on flat stone platform.");
            return;
        }
        long fissureCells = BlockPos.betweenClosedStream(outbreakPos.offset(-5, -1, -5), outbreakPos.offset(5, -1, 5))
                .filter(pos -> level.getBlockState(pos).isAir()
                        && level.getBlockState(pos.below()).is(ModBlocks.LUMINESCENT_AMBER_VEIN.get()))
                .count();
        helper.assertTrue(fissureCells >= 2, "Outbreak fissure must expose supported amber near the node.");
        PurificationZoneTracker.get(level).removeNode(outbreakPos);

        BlockPos citadelCenter = helper.absolutePos(new BlockPos(26, 40, 56));
        var piece = new com.alex.mycelialmind.world.structure.MatriarchCitadelPiece(citadelCenter);
        var citadelBox = piece.getBoundingBox();
        clearAirBox(
                level,
                new BlockPos(citadelBox.minX(), citadelBox.minY(), citadelBox.minZ()),
                new BlockPos(citadelBox.maxX(), citadelBox.maxY(), citadelBox.maxZ()));
        piece.postProcess(
                level,
                level.structureManager(),
                level.getChunkSource().getGenerator(),
                level.getRandom(),
                citadelBox,
                new net.minecraft.world.level.ChunkPos(citadelCenter),
                citadelCenter);
        var citadelFloating = com.alex.mycelialmind.world.structure.VoxelStructureOps.findDisconnectedPositions(
                level, citadelBox, citadelCenter.above(4), isModStructure);
        var citadelGuardians = level.getEntitiesOfClass(
                com.alex.mycelialmind.entity.MycelialMob.class,
                new AABB(citadelCenter).inflate(24.0D),
                m -> m instanceof com.alex.mycelialmind.entity.SporeBehemothEntity || m instanceof ColonyWardenEntity);
        citadelGuardians.forEach(net.minecraft.world.entity.Entity::discard);
        if (!citadelFloating.isEmpty()) {
            helper.fail("MatriarchCitadelPiece has " + citadelFloating.size() + " disconnected blocks, sample="
                    + citadelFloating.get(0));
            return;
        }

        var atriumOpt = level.getStructureManager()
                .get(ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "hive_sanctum/sanctum_atrium"));
        if (atriumOpt.isEmpty()) {
            helper.fail("Missing sanctum_atrium template.");
            return;
        }
        BlockPos atriumOrigin = helper.absolutePos(new BlockPos(60, 10, 60));
        atriumOpt
                .get()
                .placeInWorld(
                        level,
                        atriumOrigin,
                        atriumOrigin,
                        new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings(),
                        level.getRandom(),
                        2);
        boolean hasTriforiumStair =
                level.getBlockState(atriumOrigin.offset(10, 1, 18)).is(Blocks.DEEPSLATE_BRICK_STAIRS)
                        && level.getBlockState(atriumOrigin.offset(12, 1, 18)).is(Blocks.DEEPSLATE_BRICK_STAIRS);
        boolean hasTriforiumWalkway =
                level.getBlockState(atriumOrigin.offset(5, 6, 18)).is(ModBlocks.MYCELIAL_ARCH_BRICK.get())
                        && level.getBlockState(atriumOrigin.offset(17, 6, 18)).is(ModBlocks.MYCELIAL_ARCH_BRICK.get());
        if (!hasTriforiumStair || !hasTriforiumWalkway) {
            helper.fail("sanctum_atrium.nbt missing triforium stairs or y=6 walkway.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "architectural_reflection")
    public static void architecturalAccentSubstitutesPaletteAndProportionsInTwistedReflection(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, -2, 60, -2, 60);
        HiveMindSavedData hive = resetHive(level);

        BlockPos towerBase = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos reflectionOrigin = helper.absolutePos(new BlockPos(18, 2, 18));
        BlockPos citadelCenter = helper.absolutePos(new BlockPos(32, 32, 32));
        BlockPos twistedCenter = helper.absolutePos(new BlockPos(24, 65, 24));
        var piece = new com.alex.mycelialmind.world.structure.MatriarchCitadelPiece(citadelCenter);
        var citadelBox = piece.getBoundingBox();
        var twistedPiece = new com.alex.mycelialmind.world.structure.TwistedCitadelPiece(twistedCenter);
        var twistedBox = twistedPiece.getBoundingBox();
        var reflBox = new net.minecraft.world.level.levelgen.structure.BoundingBox(
                reflectionOrigin.getX() - 6,
                reflectionOrigin.getY() - 1,
                reflectionOrigin.getZ() - 6,
                reflectionOrigin.getX() + 6,
                reflectionOrigin.getY() + 16,
                reflectionOrigin.getZ() + 6);

        try {
            // Simulate player building a Dark Oak Tower
            for (int dy = 0; dy < 7; dy++) {
                level.setBlockAndUpdate(towerBase.above(dy), Blocks.DARK_OAK_PLANKS.defaultBlockState());
                com.alex.mycelialmind.hive.HyphalSiegeDirector.recordPlayerArchitecturePlacement(
                        level, null, towerBase.above(dy), Blocks.DARK_OAK_PLANKS.defaultBlockState());
            }
            level.setBlockAndUpdate(towerBase.offset(1, 0, 0), Blocks.DARK_OAK_LOG.defaultBlockState());
            com.alex.mycelialmind.hive.HyphalSiegeDirector.recordPlayerArchitecturePlacement(
                    level, null, towerBase.offset(1, 0, 0), Blocks.DARK_OAK_LOG.defaultBlockState());

            var accent = hive.getArchitecturalAccent();
            boolean accentRecorded = accent.hasCustomAccent()
                    && "minecraft:dark_oak_planks".equals(accent.primaryBlockId())
                    && "minecraft:dark_oak_log".equals(accent.pillarBlockId())
                    && accent.proportion()
                            == com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion
                                    .TOWER_SPIRE;

            // Cross-dimension progression copies architectural accent cleanly
            HiveMindSavedData deepCopy = new HiveMindSavedData();
            deepCopy.syncProgressionFrom(hive, level.getGameTime(), level.getGameTime());
            boolean syncedAccent = deepCopy.getArchitecturalAccent().hasCustomAccent()
                    && "minecraft:dark_oak_planks"
                            .equals(deepCopy.getArchitecturalAccent().primaryBlockId());

            // Twisted Reflection standalone structure uses player palette + fungal growth
            com.alex.mycelialmind.world.structure.ArchitecturalStructureAdapter.placeTwistedReflectionStructure(
                    level, reflBox, reflectionOrigin, accent);
            boolean reflUsesDarkOak = false;
            boolean reflUsesFungus = false;
            for (BlockPos p : BlockPos.betweenClosed(
                    reflBox.minX(), reflBox.minY(), reflBox.minZ(), reflBox.maxX(), reflBox.maxY(), reflBox.maxZ())) {
                BlockState st = level.getBlockState(p);
                if (st.is(Blocks.DARK_OAK_PLANKS)) reflUsesDarkOak = true;
                if (st.is(ModBlocks.MYCELIAL_ARCH_BRICK.get()) || st.is(ModBlocks.CREEPING_MYCELIUM.get()))
                    reflUsesFungus = true;
            }

            // MatriarchCitadelPiece substitutes player palette + adds connected spires with zero floating blocks
            clearBoundingBox(level, citadelBox);
            piece.postProcess(
                    level,
                    level.structureManager(),
                    level.getChunkSource().getGenerator(),
                    level.getRandom(),
                    citadelBox,
                    new ChunkPos(citadelCenter),
                    citadelCenter);
            boolean citadelHasDarkOak = level.getBlockState(citadelCenter.offset(11, 1, 6))
                            .is(Blocks.DARK_OAK_LOG)
                    || level.getBlockState(citadelCenter.offset(11, 2, 6)).is(Blocks.DARK_OAK_PLANKS);
            var citadelFloating = findDisconnectedStructurePositions(level, citadelBox, citadelCenter.above(4));

            // TwistedCitadelPiece places NBT reflection template (spire_tower.nbt) via ArchitecturalAccentProcessor
            // with zero floating blocks
            clearBoundingBox(level, twistedBox);
            twistedPiece.postProcess(
                    level,
                    level.structureManager(),
                    level.getChunkSource().getGenerator(),
                    level.getRandom(),
                    twistedBox,
                    new ChunkPos(twistedCenter),
                    twistedCenter);
            boolean twistedHasOak = false;
            boolean twistedHasVein = !level.getEntitiesOfClass(
                            com.alex.mycelialmind.entity.HyphalVeinEntity.class, boxAabb(twistedBox, 1.5D))
                    .isEmpty();
            boolean twistedHasNode = false;
            boolean twistedHasChest = false;
            for (BlockPos p : BlockPos.betweenClosed(
                    twistedBox.minX(),
                    twistedBox.minY(),
                    twistedBox.minZ(),
                    twistedBox.maxX(),
                    twistedBox.maxY(),
                    twistedBox.maxZ())) {
                BlockState st = level.getBlockState(p);
                if (st.is(Blocks.DARK_OAK_PLANKS) || st.is(Blocks.DARK_OAK_LOG)) twistedHasOak = true;
                if (st.is(ModBlocks.SENTINEL_NODE.get())) twistedHasNode = true;
                if (st.is(Blocks.CHEST)) twistedHasChest = true;
            }
            var twistedFloating = findDisconnectedStructurePositions(level, twistedBox, twistedCenter);

            if (!accentRecorded
                    || !syncedAccent
                    || !reflUsesDarkOak
                    || !reflUsesFungus
                    || !citadelHasDarkOak
                    || !citadelFloating.isEmpty()
                    || !twistedHasOak
                    || !twistedHasVein
                    || !twistedHasNode
                    || !twistedHasChest
                    || !twistedFloating.isEmpty()) {
                helper.fail(String.format(
                        "Architectural reflection failed: rec=%s sync=%s reflOak=%s reflFung=%s citOak=%s citFloat=%d twOak=%s twVein=%s twNode=%s twChest=%s twFloat=%d",
                        accentRecorded,
                        syncedAccent,
                        reflUsesDarkOak,
                        reflUsesFungus,
                        citadelHasDarkOak,
                        citadelFloating.size(),
                        twistedHasOak,
                        twistedHasVein,
                        twistedHasNode,
                        twistedHasChest,
                        twistedFloating.size()));
                return;
            }
            helper.succeed();
        } finally {
            var citadelGuardians = level.getEntitiesOfClass(
                    com.alex.mycelialmind.entity.MycelialMob.class, new AABB(citadelCenter).inflate(26.0D));
            citadelGuardians.forEach(net.minecraft.world.entity.Entity::discard);
            var twistedVeins = level.getEntitiesOfClass(
                    com.alex.mycelialmind.entity.HyphalVeinEntity.class, boxAabb(twistedBox, 4.0D));
            twistedVeins.forEach(net.minecraft.world.entity.Entity::discard);
            for (int dy = 0; dy <= 7; dy++) {
                level.removeBlock(towerBase.above(dy), false);
            }
            level.removeBlock(towerBase.offset(1, 0, 0), false);
            clearBoundingBox(level, reflBox);
            clearBoundingBox(level, citadelBox);
            clearBoundingBox(level, twistedBox);
            PurificationZoneTracker.get(level).clearAll();
            hive.resetAll();
            releaseArenaChunks(level, forcedChunks);
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "blind_spot_outbreak")
    public static void blindSpotOutbreakGrowsBlockByBlockStallsInLightAndCoreOrCompletionWorks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, -6, 44, -6, 44);
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        hive.resetAll();
        tracker.clearAll();

        BlockPos core1 = helper.absolutePos(new BlockPos(4, 120, 4));
        BlockPos core2 = helper.absolutePos(new BlockPos(20, 120, 20));
        BlockPos core3 = insetInChunk(helper.absolutePos(new BlockPos(0, 120, 0)), 6);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, core3.east(2), 0),
                        "Expected entity-ticking chunks around the outbreak completion point to be ready."))
                .thenExecute(() -> {
                    try {
                        hive.resetAll();
                        tracker.clearAll();
                        hive.recordArchitecturalBlockPlacement("minecraft:dark_oak_planks", false, false);
                        hive.recordArchitecturalBlockPlacement("minecraft:dark_oak_log", true, false);
                        hive.recordArchitecturalGeometry(4.0, 1.80, 0.25);

                        for (BlockPos c : List.of(core1, core2, core3)) {
                            for (int dx = -4; dx <= 4; dx++) {
                                for (int dz = -4; dz <= 4; dz++) {
                                    level.setBlock(c.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), 18);
                                    for (int dy = 0; dy <= 10; dy++) {
                                        if (!level.getBlockState(c.offset(dx, dy, dz))
                                                .isAir()) {
                                            level.setBlock(c.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 18);
                                        }
                                    }
                                }
                            }
                        }

                        var site1 = com.alex.mycelialmind.hive.HyphalSiegeDirector.createBlindSpotSiteAt(
                                level, hive, core1);
                        int tendrilVeinsBefore = level.getEntitiesOfClass(
                                        com.alex.mycelialmind.entity.HyphalVeinEntity.class,
                                        new AABB(core1).inflate(3.0D))
                                .size();
                        boolean g1 = com.alex.mycelialmind.hive.HyphalSiegeDirector.advanceBlindSpotGrowthStep(
                                level, hive, site1, true);
                        boolean g2 = com.alex.mycelialmind.hive.HyphalSiegeDirector.advanceBlindSpotGrowthStep(
                                level, hive, site1, true);
                        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.BIO_SCANNER.get()));
                        var scanRes = player.getMainHandItem()
                                .useOn(new net.minecraft.world.item.context.UseOnContext(
                                        player,
                                        InteractionHand.MAIN_HAND,
                                        new BlockHitResult(Vec3.atCenterOf(core1), Direction.UP, core1, false)));
                        boolean scanOk = scanRes.consumesAction();

                        level.setBlockAndUpdate(core1.east(5), Blocks.GLOWSTONE.defaultBlockState());
                        boolean stalled = !com.alex.mycelialmind.hive.HyphalSiegeDirector.advanceBlindSpotGrowthStep(
                                        level, hive, site1, true)
                                && hive.getBlindSpotSite(core1) != null
                                && site1.getPhotophobicStrikes() == 1;
                        for (int w = 0;
                                w
                                        < com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine
                                                .PHOTOPHOBIC_WITHER_STRIKES;
                                w++) {
                            com.alex.mycelialmind.hive.HyphalSiegeDirector.advanceBlindSpotGrowthStep(
                                    level, hive, site1, true);
                        }
                        int tendrilVeinsAfter = level.getEntitiesOfClass(
                                        com.alex.mycelialmind.entity.HyphalVeinEntity.class,
                                        new AABB(core1).inflate(3.0D))
                                .size();
                        boolean witheredByLight = hive.getBlindSpotSite(core1) == null
                                && !level.getBlockState(core1).is(ModBlocks.SPORE_BULB.get())
                                && tendrilVeinsAfter == 0;
                        level.removeBlock(core1.east(5), false);

                        var site2 = com.alex.mycelialmind.hive.HyphalSiegeDirector.createBlindSpotSiteAt(
                                level, hive, core2);
                        for (int step = 0; step < 5; step++) {
                            com.alex.mycelialmind.hive.HyphalSiegeDirector.advanceBlindSpotGrowthStep(
                                    level, hive, site2, true);
                        }
                        com.alex.mycelialmind.hive.HyphalSiegeDirector.destroyBlindSpotVulnerableCore(
                                level, hive, site2, player);
                        boolean poppedReward = !level.getEntitiesOfClass(
                                        net.minecraft.world.entity.item.ItemEntity.class,
                                        new AABB(core2).inflate(3.0D),
                                        item -> item.getItem().is(ModItems.MYCELIAL_BIOMASS.get()))
                                .isEmpty();
                        boolean destroyedCleanly = hive.getBlindSpotSite(core2) == null && poppedReward;

                        // 2b. Neglected dark OAK_DOOR access prioritization during natural blind-spot nucleation
                        BlockPos doorAnchor = helper.absolutePos(new BlockPos(18, 120, 18));
                        BlockPos doorPos = doorAnchor.offset(7, 0, 0);
                        fillPlatform(level, doorAnchor, -12, 12, -12, 12, -1, Blocks.STONE.defaultBlockState());
                        level.setBlockAndUpdate(doorPos.north(), Blocks.DARK_OAK_PLANKS.defaultBlockState());
                        level.setBlockAndUpdate(doorPos.north().above(), Blocks.DARK_OAK_PLANKS.defaultBlockState());
                        level.setBlockAndUpdate(doorPos.south(), Blocks.DARK_OAK_PLANKS.defaultBlockState());
                        level.setBlockAndUpdate(doorPos.south().above(), Blocks.DARK_OAK_PLANKS.defaultBlockState());
                        level.setBlockAndUpdate(doorPos, Blocks.OAK_DOOR.defaultBlockState());
                        level.setBlockAndUpdate(
                                doorPos.above(),
                                Blocks.OAK_DOOR
                                        .defaultBlockState()
                                        .setValue(
                                                net.minecraft.world.level.block.DoorBlock.HALF,
                                                net.minecraft.world.level.block.state.properties.DoubleBlockHalf
                                                        .UPPER));
                        hive.setHyphalDensity(new ChunkPos(doorAnchor), 65.0, level.getGameTime());
                        hive.setHyphalDensity(new ChunkPos(doorPos), 65.0, level.getGameTime());
                        hive.recordBaseAnchor(doorPos);
                        var withoutMycelium = com.alex.mycelialmind.hive.HyphalSiegeDirector.tryNucleateBlindSpotNear(
                                level, hive, doorAnchor);
                        helper.assertTrue(
                                withoutMycelium == null,
                                "A blind-spot outbreak must not create an isolated mycelium patch.");
                        fillPlatform(
                                level,
                                doorPos,
                                -4,
                                4,
                                -4,
                                4,
                                -1,
                                ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState());
                        var doorSite = com.alex.mycelialmind.hive.HyphalSiegeDirector.tryNucleateBlindSpotNear(
                                level, hive, doorAnchor);
                        boolean neglectedDoorPrioritized =
                                doorSite != null && doorSite.getCorePos().distManhattan(doorPos) <= 4;
                        if (doorSite != null) {
                            com.alex.mycelialmind.hive.HyphalSiegeDirector.witherBlindSpotSite(
                                    level, hive, doorSite, false);
                        }
                        clearAirBox(level, doorAnchor.offset(-12, -1, -12), doorAnchor.offset(12, 5, 12));

                        fillBoxByYOffset(
                                level,
                                core3,
                                -4,
                                4,
                                -4,
                                4,
                                -1,
                                10,
                                0,
                                Blocks.STONE.defaultBlockState(),
                                Blocks.AIR.defaultBlockState());
                        var site3 = com.alex.mycelialmind.hive.HyphalSiegeDirector.createBlindSpotSiteAt(
                                level, hive, core3);
                        int guard = 0;
                        while (!site3.isCompleted() && guard++ < site3.getTotalSteps() + 10) {
                            com.alex.mycelialmind.hive.HyphalSiegeDirector.advanceBlindSpotGrowthStep(
                                    level, hive, site3, true);
                        }
                        boolean hasElite = !level.getEntitiesOfClass(
                                        com.alex.mycelialmind.entity.MycelialMob.class,
                                        new AABB(core3).inflate(8.0D),
                                        m -> m.getEvolutionRank() == EvolutionRank.ELITE)
                                .isEmpty();
                        boolean hasSporeCloud = !level.getEntitiesOfClass(
                                        net.minecraft.world.entity.AreaEffectCloud.class, new AABB(core3).inflate(6.0D))
                                .isEmpty();
                        boolean completedCleanly = site3.isCompleted()
                                && level.getBlockState(core3).is(ModBlocks.INCUBATOR_NODE.get())
                                && hasElite
                                && hasSporeCloud;

                        if (tendrilVeinsBefore < 2
                                || !g1
                                || !g2
                                || !scanOk
                                || !stalled
                                || !witheredByLight
                                || !destroyedCleanly
                                || !neglectedDoorPrioritized
                                || !completedCleanly) {
                            helper.fail(String.format(
                                    "Blind-spot outbreak failed: veinsBefore=%d veinsAfter=%d g=%s/%s scan=%s stall=%s wither=%s coreDel=%s door=%s comp=%s(elite=%s cloud=%s steps=%d/%d light=%d blk=%s)",
                                    tendrilVeinsBefore,
                                    tendrilVeinsAfter,
                                    g1,
                                    g2,
                                    scanOk,
                                    stalled,
                                    witheredByLight,
                                    destroyedCleanly,
                                    neglectedDoorPrioritized,
                                    completedCleanly,
                                    hasElite,
                                    hasSporeCloud,
                                    site3.getPlacedSteps(),
                                    site3.getTotalSteps(),
                                    com.alex.mycelialmind.hive.HyphalSiegeDirector.measureEffectiveBlockLight(
                                            level, core3),
                                    level.getBlockState(core3)
                                            .getBlock()
                                            .getName()
                                            .getString()));
                            return;
                        }
                        helper.succeed();
                    } finally {
                        for (var mob : level.getEntitiesOfClass(
                                com.alex.mycelialmind.entity.MycelialMob.class, new AABB(core3).inflate(12.0D))) {
                            mob.discard();
                        }
                        for (var cloud : level.getEntitiesOfClass(
                                net.minecraft.world.entity.AreaEffectCloud.class, new AABB(core3).inflate(10.0D))) {
                            cloud.discard();
                        }
                        for (var item : level.getEntitiesOfClass(
                                net.minecraft.world.entity.item.ItemEntity.class, new AABB(core2).inflate(6.0D))) {
                            item.discard();
                        }
                        level.removeBlock(core1.east(5), false);
                        for (BlockPos c : List.of(core1, core2, core3)) {
                            for (int dx = -4; dx <= 4; dx++) {
                                for (int dy = -1; dy <= 10; dy++) {
                                    for (int dz = -4; dz <= 4; dz++) {
                                        BlockPos p = c.offset(dx, dy, dz);
                                        if (!level.getBlockState(p).isAir()) {
                                            level.setBlock(p, Blocks.AIR.defaultBlockState(), 18);
                                        }
                                    }
                                }
                            }
                        }
                        tracker.clearAll();
                        hive.resetAll();
                        releaseArenaChunks(level, forcedChunks);
                    }
                });
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "first_outbreak_research",
            timeoutTicks = 120)
    public static void firstOutbreakProjectileHookAndOngoingResearchWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        hive.resetAll();
        tracker.clearAll();

        BlockPos anchor = homeostasisTestPos(helper, 9, new BlockPos(4, 12, 4));
        BlockPos nodePos = anchor.east(3);
        BlockPos benchPos = anchor.south(3);
        var playerA = FakePlayerFactory.get(
                level,
                new com.mojang.authlib.GameProfile(
                        java.util.UUID.fromString("11111111-1111-1111-1111-111111111111"), "ResearcherA"));
        var playerB = FakePlayerFactory.get(
                level,
                new com.mojang.authlib.GameProfile(
                        java.util.UUID.fromString("22222222-2222-2222-2222-222222222222"), "CoopPartnerB"));
        playerA.getData(ModAttachments.DISCOVERY).deserializeNBT(level.registryAccess(), new CompoundTag());
        playerB.getData(ModAttachments.DISCOVERY).deserializeNBT(level.registryAccess(), new CompoundTag());
        playerA.getInventory().clearContent();
        playerB.getInventory().clearContent();
        playerA.getCooldowns().removeCooldown(ModItems.BIO_EXTRACTOR.get());

        net.minecraft.resources.ResourceLocation scannerRecipeId =
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "bio_scanner");
        level.getRecipeManager().byKey(scannerRecipeId).ifPresent(holder -> {
            playerA.getRecipeBook().remove(holder);
            playerB.getRecipeBook().remove(holder);
        });

        SporelingEntity sporeling = ModEntities.SPORELING.get().create(level);
        try {
            helper.assertTrue(sporeling != null, "Sporeling must instantiate");
            level.setBlockAndUpdate(anchor.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(nodePos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(benchPos.below(), Blocks.STONE.defaultBlockState());
            sporeling.moveTo(anchor.getX() + 0.5, anchor.getY(), anchor.getZ() + 0.5);
            level.addFreshEntity(sporeling);
            playerA.setPos(anchor.getX() + 2.5, anchor.getY(), anchor.getZ() + 0.5);
            playerB.setPos(anchor.getX() + 3.5, anchor.getY(), anchor.getZ() + 0.5);

            helper.assertTrue(
                    !playerA.getRecipeBook().contains(scannerRecipeId),
                    "Bio-Scanner recipe should start locked for fresh player");
            PlayerDiscoveryData.onLatentSporeAcquired(playerA);
            PlayerDiscoveryData dataA = playerA.getData(ModAttachments.DISCOVERY);
            helper.assertTrue(
                    dataA.hasResearchBit(ProgressionGoalEngine.RESEARCH_BIT_SPORE_FOUND)
                            && playerA.getRecipeBook().contains(scannerRecipeId),
                    "Acquiring first Latent Spore must unlock bio_scanner recipe and mark RESEARCH_BIT_SPORE_FOUND");

            // Existing-world player already carrying Latent Spore unlocks on login sync
            playerB.getInventory().add(new ItemStack(ModItems.LATENT_SPORE.get()));
            HiveWaveDirector.onPlayerLoggedIn(
                    new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(playerB));
            PlayerDiscoveryData dataB = playerB.getData(ModAttachments.DISCOVERY);
            helper.assertTrue(
                    dataB.hasResearchBit(ProgressionGoalEngine.RESEARCH_BIT_SPORE_FOUND)
                            && playerB.getRecipeBook().contains(scannerRecipeId),
                    "Existing-world player holding Latent Spore must unlock bio_scanner recipe on sync");

            ItemStack scannerStack = new ItemStack(ModItems.BIO_SCANNER.get());
            playerA.setItemInHand(InteractionHand.MAIN_HAND, scannerStack);
            ModItems.BIO_SCANNER
                    .get()
                    .interactLivingEntity(scannerStack, playerA, sporeling, InteractionHand.MAIN_HAND);
            helper.assertTrue(
                    dataA.getLastObservation() == ProgressionGoalEngine.CreatureObservation.INSUFFICIENT_EVIDENCE
                            && "minecraft:overworld".equals(dataA.getLastObservationDimension()),
                    "Pre-combat scan must yield INSUFFICIENT_EVIDENCE with origin dimension");

            // Unadapted arrow hits (does not witness deflection)
            var hitArrow = new net.minecraft.world.entity.projectile.Arrow(
                    level, playerA.getX(), playerA.getEyeY(), playerA.getZ(), new ItemStack(Items.ARROW), null);
            float hpBeforeHit = sporeling.getHealth();
            sporeling.hurt(level.damageSources().arrow(hitArrow, playerA), 4.0F);
            hitArrow.discard();
            helper.assertTrue(
                    sporeling.getHealth() < hpBeforeHit
                            && !dataA.hasResearchBit(ProgressionGoalEngine.RESEARCH_BIT_DEFLECTION_WITNESSED),
                    "Arrow hit on unadapted mob must deal damage and not mark deflection");
            sporeling.heal(20.0F);

            double threshold = MycelialConfig.TRAIT_ACTIVATION_THRESHOLD.get();
            double midTarget = Math.max(
                    ProgressionGoalEngine.MIN_OBSERVABLE_STIMULUS_SCORE + 1.0D,
                    Math.min(threshold - 2.0D, threshold * 0.60D));
            double currentProj = hive.getStimulusScore(StimulusType.PROJECTILE);
            if (currentProj < midTarget) {
                hive.recordStimulus(
                        StimulusType.PROJECTILE,
                        stimulusForScore((midTarget - currentProj) / 1.075D),
                        level.getGameTime());
            }
            ModItems.BIO_SCANNER
                    .get()
                    .interactLivingEntity(scannerStack, playerA, sporeling, InteractionHand.MAIN_HAND);
            helper.assertTrue(
                    dataA.getLastObservation() == ProgressionGoalEngine.CreatureObservation.LEARNING_PROJECTILE,
                    "Mid-learning projectile stimulus must yield LEARNING_PROJECTILE (got " + dataA.getLastObservation()
                            + ")");

            hive.recordStimulus(StimulusType.PROJECTILE, stimulusForScore(threshold + 15.0D), level.getGameTime());
            sporeling.applyGlobalHiveState(level, hive);
            boolean sawCanceledDeflection = false;
            for (int attempt = 0;
                    attempt < 40 && !dataA.hasResearchBit(ProgressionGoalEngine.RESEARCH_BIT_DEFLECTION_WITNESSED);
                    attempt++) {
                sporeling.heal(20.0F);
                float pre = sporeling.getHealth();
                var arrow = new net.minecraft.world.entity.projectile.Arrow(
                        level, playerA.getX(), playerA.getEyeY(), playerA.getZ(), new ItemStack(Items.ARROW), null);
                sporeling.hurt(level.damageSources().arrow(arrow, playerA), 2.0F);
                arrow.discard();
                if (sporeling.getHealth() >= pre) {
                    sawCanceledDeflection = true;
                }
            }
            helper.assertTrue(
                    sawCanceledDeflection
                            && dataA.hasResearchBit(ProgressionGoalEngine.RESEARCH_BIT_DEFLECTION_WITNESSED),
                    "Adapted creature must visibly deflect an arrow and record RESEARCH_BIT_DEFLECTION_WITNESSED");

            ModItems.BIO_SCANNER
                    .get()
                    .interactLivingEntity(scannerStack, playerA, sporeling, InteractionHand.MAIN_HAND);
            helper.assertTrue(
                    dataA.getLastObservation()
                                    == ProgressionGoalEngine.CreatureObservation.CONFIRMED_PROJECTILE_ADAPTATION
                            && dataA.hasResearchBit(ProgressionGoalEngine.RESEARCH_BIT_ADAPTATION_IDENTIFIED),
                    "Post-adaptation scan must confirm CONFIRMED_PROJECTILE_ADAPTATION");

            com.alex.mycelialmind.network.PinExpeditionGoalPayload.applyGoalChange(
                    playerA, ProgressionGoalEngine.ExpeditionGoal.USE_TO_ADVANTAGE.id());
            helper.assertTrue(
                    ProgressionGoalEngine.resolveResearchNextStep(
                                    dataA.getPinnedExpeditionGoal(),
                                    dataA.getResearchStageMask(),
                                    false,
                                    true,
                                    false,
                                    false,
                                    true,
                                    false,
                                    false,
                                    hive.getThreatLevel())
                            == ProgressionGoalEngine.ResearchNextStep.MISSING_BIO_EXTRACTOR,
                    "Must warn if Bio-Extractor is missing");

            // Cooperative partner B shares Hive adaptation yet keeps independent goal choice
            helper.assertTrue(
                    dataB.getPinnedExpeditionGoal() == ProgressionGoalEngine.ExpeditionGoal.NONE,
                    "Co-op partner B must start with independent unpinned goal");
            com.alex.mycelialmind.network.PinExpeditionGoalPayload.applyGoalChange(
                    playerB, ProgressionGoalEngine.ExpeditionGoal.RECLAIM_CAVE.id());
            helper.assertTrue(
                    dataB.getPinnedExpeditionGoal() == ProgressionGoalEngine.ExpeditionGoal.RECLAIM_CAVE
                            && dataA.getPinnedExpeditionGoal() == ProgressionGoalEngine.ExpeditionGoal.USE_TO_ADVANTAGE,
                    "Co-op players must preserve independent expedition goals");

            ItemStack extractorStack = new ItemStack(ModItems.BIO_EXTRACTOR.get());
            playerA.setItemInHand(InteractionHand.MAIN_HAND, extractorStack);
            sporeling.setHealth(sporeling.getMaxHealth() * 0.40F);
            var extractRes = ModItems.BIO_EXTRACTOR
                    .get()
                    .interactLivingEntity(extractorStack, playerA, sporeling, InteractionHand.MAIN_HAND);
            helper.assertTrue(
                    extractRes.consumesAction()
                            && dataA.hasResearchBit(ProgressionGoalEngine.RESEARCH_BIT_SAMPLE_EXTRACTED),
                    "Bio-Extractor must extract projectile sample and set RESEARCH_BIT_SAMPLE_EXTRACTED");

            boolean hasProjSample = playerA.getInventory().items.stream()
                    .anyMatch(st -> st.is(ModItems.GENETIC_SAMPLE.get())
                            && GeneticSampleItem.getTrait(st) == AdaptationTrait.PROJECTILE_DEFLECT);
            helper.assertTrue(hasProjSample, "Player A must hold coded projectile_deflect GeneticSample");
            helper.assertTrue(
                    ProgressionGoalEngine.resolveResearchNextStep(
                                    dataA.getPinnedExpeditionGoal(),
                                    dataA.getResearchStageMask(),
                                    true,
                                    true,
                                    true,
                                    false,
                                    true,
                                    false,
                                    false,
                                    hive.getThreatLevel())
                            == ProgressionGoalEngine.ResearchNextStep.SAMPLE_READY_MISSING_BIOMASS,
                    "Must report missing biomass when sample is ready without biomass");

            // Synthesize Mutagen on Synaptic Research Bench -> RESEARCH_BIT_BIOTECH_SYNTHESIZED
            level.setBlockAndUpdate(
                    benchPos, ModBlocks.SYNAPTIC_RESEARCH_BENCH.get().defaultBlockState());
            if (level.getBlockEntity(benchPos) instanceof SynapticBenchBlockEntity bench) {
                bench.setLabTier(2);
                ItemStack sample = new ItemStack(ModItems.GENETIC_SAMPLE.get());
                sample.set(ModDataComponents.TRAIT_ID.get(), AdaptationTrait.PROJECTILE_DEFLECT.id());
                loadSynapticBenchInputs(
                        bench,
                        sample,
                        new ItemStack(ModItems.MYCELIAL_BIOMASS.get()),
                        new ItemStack(ModItems.SYNAPTIC_CORE.get()));
                var menu = new com.alex.mycelialmind.menu.SynapticBenchMenu(1, playerA.getInventory(), bench);
                var outSlot = menu.getSlot(SynapticBenchBlockEntity.SLOT_OUTPUT);
                ItemStack synthesized = outSlot.getItem().copy();
                outSlot.onTake(playerA, synthesized);
                helper.assertTrue(
                        dataA.hasResearchBit(ProgressionGoalEngine.RESEARCH_BIT_BIOTECH_SYNTHESIZED),
                        "Synthesizing projectile biotech must mark RESEARCH_BIT_BIOTECH_SYNTHESIZED");
            }

            com.alex.mycelialmind.network.PinExpeditionGoalPayload.applyGoalChange(
                    playerA, ProgressionGoalEngine.ExpeditionGoal.RECLAIM_CAVE.id());
            helper.assertTrue(
                    ProgressionGoalEngine.resolveResearchNextStep(
                                    dataA.getPinnedExpeditionGoal(),
                                    dataA.getResearchStageMask(),
                                    true,
                                    true,
                                    true,
                                    true,
                                    true,
                                    true,
                                    true,
                                    0.0D)
                            == ProgressionGoalEngine.ResearchNextStep.THREAT_ALREADY_ZERO,
                    "Reclaim Cave must warn when Hive Threat is already 0%");

            level.setBlockAndUpdate(nodePos, ModBlocks.MYCELIAL_NODE.get().defaultBlockState());
            playerA.setItemInHand(InteractionHand.MAIN_HAND, scannerStack);
            ModItems.BIO_SCANNER
                    .get()
                    .useOn(new net.minecraft.world.item.context.UseOnContext(
                            playerA,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(nodePos), Direction.UP, nodePos, false)));
            helper.assertTrue(
                    dataA.hasResearchBit(ProgressionGoalEngine.RESEARCH_BIT_NODE_THREAT_RECORDED)
                            && dataA.getRecordedThreat() > 0.0D,
                    "Scanning node must record threat baseline");

            double threatBeforeBreak = hive.getThreatLevel();
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
                    new net.neoforged.neoforge.event.level.BlockEvent.BreakEvent(
                            level, nodePos, level.getBlockState(nodePos), playerA));
            level.removeBlock(nodePos, false);
            double expectedDrop = Math.max(0.0D, threatBeforeBreak - hive.getThreatLevel());
            helper.assertTrue(
                    dataA.hasResearchBit(ProgressionGoalEngine.RESEARCH_BIT_NODE_DESTROYED)
                            && expectedDrop > 0.0D
                            && Math.abs(dataA.getLastThreatDrop() - expectedDrop) < 0.02D,
                    "Destroying node must record exact threat drop for player A");

            CompoundTag savedA = dataA.serializeNBT(level.registryAccess());
            PlayerDiscoveryData restoredA = new PlayerDiscoveryData();
            restoredA.deserializeNBT(level.registryAccess(), savedA);
            helper.assertTrue(
                    restoredA.getLastObservation() == dataA.getLastObservation()
                            && "minecraft:overworld".equals(restoredA.getLastObservationDimension())
                            && restoredA.getPinnedExpeditionGoal() == ProgressionGoalEngine.ExpeditionGoal.RECLAIM_CAVE
                            && restoredA.getResearchStageMask() == dataA.getResearchStageMask()
                            && restoredA.getLastThreatDropPermille() == dataA.getLastThreatDropPermille(),
                    "Ongoing research state must survive NBT save/load");

            HiveWaveDirector.onPlayerChangedDimension(
                    new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent(
                            playerA, level.dimension(), ModDimensions.DEEP_MYCELIUM_LEVEL));
            helper.assertTrue(
                    "minecraft:overworld".equals(dataA.getLastObservationDimension())
                            && dataA.getPinnedExpeditionGoal() == ProgressionGoalEngine.ExpeditionGoal.RECLAIM_CAVE,
                    "Dimension change must preserve origin observation dimension and pinned goal");

            helper.succeed();
        } finally {
            if (sporeling != null && !sporeling.isRemoved()) {
                sporeling.discard();
            }
            playerA.getInventory().clearContent();
            playerB.getInventory().clearContent();
            playerA.getData(ModAttachments.DISCOVERY).deserializeNBT(level.registryAccess(), new CompoundTag());
            playerB.getData(ModAttachments.DISCOVERY).deserializeNBT(level.registryAccess(), new CompoundTag());
            level.removeBlock(nodePos, false);
            level.removeBlock(nodePos.below(), false);
            level.removeBlock(benchPos, false);
            level.removeBlock(benchPos.below(), false);
            level.removeBlock(anchor.below(), false);
            tracker.clearAll();
            hive.resetAll();
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "outbreak_and_hive_fixes")
    public static void outbreakDeepMyceliumSubstrateFissureVaultAndCryptIntegrity(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        tracker.clearAll();
        BlockPos outbreakGround = helper.absolutePos(new BlockPos(8, 160, 8));
        BlockPos protectedGround = helper.absolutePos(new BlockPos(36, 160, 8));
        BlockPos pylonPos = protectedGround.offset(2, 1, 0);
        BlockPos waterHiveOrigin = helper.absolutePos(new BlockPos(8, 160, 40));
        BlockPos hiveOrigin = helper.absolutePos(new BlockPos(36, 160, 40));
        BlockPos protectedChest = outbreakGround.offset(2, 0, 1);
        BlockPos protectedBedrock = outbreakGround.offset(1, 0, 1);

        try {
            fillBoxByYOffset(
                    level,
                    outbreakGround,
                    -6,
                    6,
                    -6,
                    6,
                    -5,
                    9,
                    1,
                    ModBlocks.MYCELIAL_STONE.get().defaultBlockState(),
                    Blocks.AIR.defaultBlockState());
            level.setBlock(protectedChest, Blocks.CHEST.defaultBlockState(), 18);
            level.setBlock(protectedBedrock, Blocks.BEDROCK.defaultBlockState(), 18);

            boolean placedDeep = MycelialOutbreakFeature.generateOutbreakAt(level, outbreakGround, level.getRandom());
            helper.assertTrue(placedDeep, "MycelialOutbreakFeature must place on MYCELIAL_STONE substrate.");

            helper.assertTrue(
                    level.getBlockState(outbreakGround).is(ModBlocks.MYCELIAL_NODE.get())
                            || level.getBlockState(outbreakGround).is(ModBlocks.INCUBATOR_NODE.get())
                            || level.getBlockState(outbreakGround).is(ModBlocks.SENTINEL_NODE.get()),
                    "Outbreak must retain its central synaptic node.");
            helper.assertTrue(
                    level.getBlockEntity(protectedChest)
                            instanceof net.minecraft.world.level.block.entity.ChestBlockEntity,
                    "Outbreak carpet must never overwrite an existing BlockEntity.");
            helper.assertTrue(
                    level.getBlockState(protectedBedrock).is(Blocks.BEDROCK),
                    "Outbreak must never overwrite indestructible bedrock.");

            fillBoxByYOffset(
                    level,
                    protectedGround,
                    -5,
                    5,
                    -5,
                    5,
                    0,
                    1,
                    1,
                    Blocks.DIRT.defaultBlockState(),
                    Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(pylonPos, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
            boolean placedProtected =
                    MycelialOutbreakFeature.generateOutbreakAt(level, protectedGround, level.getRandom());
            helper.assertFalse(
                    placedProtected, "MycelialOutbreakFeature must not generate inside a Purification Pylon zone.");

            tracker.clearAll();
            fillPlatform(level, waterHiveOrigin, -4, 4, -4, 4, -1, Blocks.WATER.defaultBlockState());
            boolean placedWaterHive = com.alex.mycelialmind.world.SurfaceHiveFeature.generateHiveAt(
                    level, waterHiveOrigin, level.getRandom());
            helper.assertFalse(placedWaterHive, "SurfaceHiveFeature must reject liquid/water terrain.");

            clearAirBox(level, hiveOrigin.offset(-10, -6, -10), hiveOrigin.offset(10, 16, 10));
            fillBlocks(
                    level,
                    hiveOrigin.offset(-10, -2, -10),
                    hiveOrigin.offset(10, -1, 10),
                    Blocks.STONE.defaultBlockState());
            boolean placedCleanHive =
                    com.alex.mycelialmind.world.SurfaceHiveFeature.generateHiveAt(level, hiveOrigin, level.getRandom());
            helper.assertTrue(placedCleanHive, "SurfaceHiveFeature must succeed on flat stone terrain.");
            for (int step = 0; step < 4; step++) {
                for (int w = 2; w <= 3; w++) {
                    BlockPos stairPos = hiveOrigin.offset(w, -1 - step, -step);
                    helper.assertTrue(
                            level.getBlockState(stairPos).is(Blocks.DEEPSLATE_BRICK_STAIRS),
                            "SurfaceHive crypt stairwell missing stair at step=" + step + " w=" + w + " pos="
                                    + stairPos);
                    for (int h = 1; h <= 3; h++) {
                        helper.assertTrue(
                                level.getBlockState(stairPos.above(h)).isAir(),
                                "SurfaceHive crypt stairwell blocked headroom at " + stairPos.above(h));
                    }
                }
            }

            helper.succeed();
        } finally {
            tracker.clearAll();
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "outbreak_vertical_taproot")
    public static void subterraneanOutbreakFissureAndSurfaceTaprootConnectionWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        tracker.clearAll();
        BlockPos caveGround = helper.absolutePos(new BlockPos(8, 130, 8));
        BlockPos surfaceGround = helper.absolutePos(new BlockPos(8, 160, 40));
        BlockPos lowerCaveGround = surfaceGround.below(24);

        try {
            fillBlocks(
                    level, caveGround.offset(-4, -1, -4), caveGround.offset(4, 0, 4), Blocks.STONE.defaultBlockState());
            clearAirBox(level, caveGround.offset(-4, 1, -4), caveGround.offset(4, 5, 4));
            fillPlatform(level, caveGround, -4, 4, -4, 4, 6, Blocks.STONE.defaultBlockState());
            fillPlatform(level, caveGround, -4, 4, -4, 4, 14, Blocks.GRASS_BLOCK.defaultBlockState());
            boolean cavePlaced = com.alex.mycelialmind.registry.ModFeatures.MYCELIAL_OUTBREAK
                    .get()
                    .place(
                            net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration.INSTANCE,
                            level,
                            level.getChunkSource().getGenerator(),
                            level.getRandom(),
                            caveGround);
            helper.assertTrue(cavePlaced, "Subterranean outbreak must place in low-ceiling cave.");
            long caveAmber = BlockPos.betweenClosedStream(caveGround.offset(-4, -1, -4), caveGround.offset(4, -1, 4))
                    .filter(pos -> level.getBlockState(pos).is(ModBlocks.LUMINESCENT_AMBER_VEIN.get()))
                    .count();
            helper.assertTrue(caveAmber >= 2, "Cave fissure must expose amber in its floor.");

            tracker.clearAll();
            fillBlocks(
                    level,
                    lowerCaveGround.offset(-4, -1, -4),
                    surfaceGround.offset(4, -1, 4),
                    Blocks.STONE.defaultBlockState());
            clearAirBox(level, lowerCaveGround.offset(-4, 1, -4), lowerCaveGround.offset(4, 5, 4));
            fillPlatform(level, surfaceGround, -4, 4, -4, 4, 0, Blocks.GRASS_BLOCK.defaultBlockState());
            clearAirBox(level, surfaceGround.offset(-4, 1, -4), surfaceGround.offset(4, 10, 4));

            fillBlocks(
                    level,
                    lowerCaveGround.offset(-4, 1, -4),
                    lowerCaveGround.offset(4, 5, 4),
                    Blocks.STONE.defaultBlockState());
            boolean withoutCave = placeMycelialOutbreak(level, surfaceGround);
            helper.assertFalse(withoutCave, "A surface outbreak must not generate without a suitable cave.");
            clearAirBox(level, lowerCaveGround.offset(-4, 1, -4), lowerCaveGround.offset(4, 5, 4));

            assertOutbreakRingBlocksFeature(
                    helper,
                    level,
                    surfaceGround,
                    Blocks.WATER,
                    "A fissure must reject a route intersecting water.",
                    "Rejected route changed water.");
            assertOutbreakRingBlocksFeature(
                    helper,
                    level,
                    surfaceGround,
                    Blocks.BEDROCK,
                    "A fissure must reject protected blocks.",
                    "Rejected route changed bedrock.");

            // Ordinary cave rock variants are excavatable and become suitable growth floor.
            setOutbreakRing(level, surfaceGround, Blocks.GRANITE.defaultBlockState());

            boolean naturalSurface = placeMycelialOutbreak(level, surfaceGround);
            helper.assertTrue(naturalSurface, "A suitable cave must permit a connected surface opening.");
            List<BlockPos> originNodes = findOutbreakOriginNodes(level, lowerCaveGround);
            helper.assertTrue(originNodes.size() == 1, "The surface opening must have exactly one marked cave origin.");
            BlockPos caveNode = originNodes.get(0);
            helper.assertTrue(
                    level.getBlockState(caveNode.below()).is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)
                            || level.getBlockState(caveNode.below()).is(net.minecraft.tags.BlockTags.DIRT)
                            || level.getBlockState(caveNode.below()).is(ModBlocks.MYCELIAL_STONE.get()),
                    "Excavation must preserve the cave node's growth seed.");
            java.util.ArrayDeque<BlockPos> frontier = new java.util.ArrayDeque<>();
            java.util.Set<BlockPos> visited = new java.util.HashSet<>();
            frontier.add(caveNode.below());
            visited.add(caveNode.below());
            boolean reachedSurface = false;
            while (!frontier.isEmpty()) {
                BlockPos floor = frontier.removeFirst();
                if (floor.getY() >= surfaceGround.getY() - 1) {
                    reachedSurface = true;
                    break;
                }
                for (net.minecraft.core.Direction direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                    for (int dy : new int[] {-1, 0, 1}) {
                        BlockPos next = floor.relative(direction).offset(0, dy, 0);
                        if (Math.abs(next.getX() - surfaceGround.getX()) > 5
                                || Math.abs(next.getZ() - surfaceGround.getZ()) > 5
                                || next.getY() < lowerCaveGround.getY() - 2
                                || !visited.add(next)) continue;
                        if ((dy == 0 || level.getBlockState(floor.above(3)).isAir())
                                && (level.getBlockState(next).is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)
                                        || level.getBlockState(next).is(net.minecraft.tags.BlockTags.DIRT)
                                        || level.getBlockState(next).is(ModBlocks.MYCELIAL_STONE.get()))
                                && level.getBlockState(next).isFaceSturdy(level, next, net.minecraft.core.Direction.UP)
                                && level.getBlockState(next.above()).isAir()
                                && level.getBlockState(next.above(2)).isAir()) frontier.add(next);
                    }
                }
            }
            helper.assertTrue(reachedSurface, "A continuous walkable floor must connect cave origin to surface.");
            long freshMycelium = BlockPos.betweenClosedStream(
                            lowerCaveGround.offset(-4, -2, -4), surfaceGround.offset(4, 3, 4))
                    .filter(pos -> level.getBlockState(pos).is(ModBlocks.CREEPING_MYCELIUM.get()))
                    .count();
            helper.assertTrue(freshMycelium == 0, "Living mycelium must grow later from the cave origin.");

            helper.succeed();
        } finally {
            tracker.clearAll();
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "sinkhole_ecosystem")
    public static void mycelialSinkholeEcosystemBlocksEntitiesAndPurificationWorkEndToEnd(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        CompoundTag hiveSnapshot = hive.save(new CompoundTag(), level.registryAccess());
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        tracker.clearAll();

        BlockPos baseAbs = helper.absolutePos(new BlockPos(4, 0, 4));
        int originY = Math.max(baseAbs.getY() + 44, level.getMinBuildHeight() + 42);
        BlockPos originAbs = new BlockPos(baseAbs.getX(), originY, baseAbs.getZ());

        List<net.minecraft.world.entity.Entity> cleanupEntities = new java.util.ArrayList<>();
        BlockPos nodePos = originAbs.offset(4, -29, 0);
        BlockPos pylonPos = originAbs.offset(-2, -30, 2);

        try {
            // Prepare sturdy subterranean column + surface cap + air headroom (extended N/S for lateral galleries)
            fillBoxByYOffset(
                    level,
                    originAbs,
                    -11,
                    11,
                    -19,
                    23,
                    -34,
                    5,
                    -1,
                    Blocks.STONE.defaultBlockState(),
                    Blocks.AIR.defaultBlockState());
            fillPlatform(level, originAbs, -11, 11, -19, 23, -1, Blocks.GRASS_BLOCK.defaultBlockState());

            boolean generated = com.alex.mycelialmind.world.MycelialSinkholeFeature.generateSinkholeAt(
                    level, originAbs, level.getRandom());
            helper.assertTrue(generated, "MycelialSinkholeFeature.generateSinkholeAt must succeed on valid ground.");
            helper.assertTrue(
                    tracker.hasSinkholeWithin(originAbs, 2),
                    "PurificationZoneTracker must persist newly reserved sinkhole origin.");

            // Verify Stratum 3 blocks (Updraft Vent, Root Sap Moss, Chest Vault, Root Synaptic Node)
            BlockPos ventPos = originAbs.below(30);
            helper.assertTrue(
                    level.getBlockState(ventPos).is(ModBlocks.SPORE_UPDRAFT_VENT.get()),
                    "Central Spore Updraft Vent must be placed at origin.below(30).");
            BlockPos sapPos = originAbs.offset(0, -31, 3);
            helper.assertTrue(
                    level.getBlockState(sapPos).is(ModBlocks.ROOT_SAP_MOSS.get())
                            && level.getBlockState(sapPos)
                                    .getValue(com.alex.mycelialmind.block.RootSapMossBlock.SAP_READY),
                    "Cavern floor must contain ready Root Sap Moss.");
            BlockPos chestPos = originAbs.offset(-4, -30, 0);
            helper.assertTrue(
                    level.getBlockEntity(chestPos) instanceof ChestBlockEntity,
                    "Western Root Vault chest must be populated.");
            helper.assertTrue(
                    !level.getBlockState(nodePos).isAir() && tracker.findNearestEnemyNode(ventPos, 10) != null,
                    "Eastern Root Synaptic Node must be registered as hostile node.");

            // Verify Northern Sap Chamber & Southern Root Tunnel lateral galleries
            helper.assertTrue(
                    level.getBlockState(originAbs.offset(0, -31, -13)).is(Blocks.WATER),
                    "Northern Sap Chamber must contain recessed water spring at (0, -31, -13).");
            helper.assertTrue(
                    level.getBlockState(originAbs.offset(3, -31, -13)).is(ModBlocks.ROOT_SAP_MOSS.get())
                            && level.getBlockState(originAbs.offset(3, -31, -13))
                                    .getValue(com.alex.mycelialmind.block.RootSapMossBlock.SAP_READY),
                    "Northern Sap Chamber must surround spring with ready Root Sap Moss.");
            helper.assertTrue(
                    level.getBlockState(originAbs.offset(0, -29, 12)).isAir(),
                    "Southern Root Tunnel must carve clear subterranean passage at (0, -29, 12).");
            helper.assertTrue(
                    level.getBlockState(originAbs.offset(3, -29, 11)).is(ModBlocks.CHITIN_PILLAR.get()),
                    "Southern Root Tunnel must anchor Chitin Pillar arch ribs.");

            // Verify Stratum 2 spiral Root Cap Shelves
            int shelfCount = 0;
            for (int dx = -6; dx <= 6; dx++) {
                for (int dz = -6; dz <= 6; dz++) {
                    for (int dy = -19; dy <= -2; dy++) {
                        if (level.getBlockState(originAbs.offset(dx, dy, dz)).is(ModBlocks.ROOT_CAP_SHELF.get())) {
                            shelfCount++;
                        }
                    }
                }
            }
            helper.assertTrue(
                    shelfCount >= 2, "Twilight Throat must place spiral Root Cap Shelves, found " + shelfCount);

            // Verify native fauna spawned (RootKeeper + 2 SporeGliders)
            AABB searchBox = new AABB(
                    originAbs.getX() - 14.0D,
                    originAbs.getY() - 34.0D,
                    originAbs.getZ() - 14.0D,
                    originAbs.getX() + 15.0D,
                    originAbs.getY() + 7.0D,
                    originAbs.getZ() + 15.0D);
            var keepers = level.getEntitiesOfClass(com.alex.mycelialmind.entity.RootKeeperEntity.class, searchBox);
            var gliders = level.getEntitiesOfClass(com.alex.mycelialmind.entity.SporeGliderEntity.class, searchBox);
            cleanupEntities.addAll(keepers);
            cleanupEntities.addAll(gliders);
            helper.assertTrue(keepers.size() == 1, "Sinkhole must spawn 1 RootKeeperEntity, found " + keepers.size());
            helper.assertTrue(gliders.size() == 2, "Sinkhole must spawn 2 SporeGliderEntity, found " + gliders.size());

            // Interact with Root Sap Moss using a Glass Bottle -> Root Sap Vial
            var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            ItemStack bottle = new ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE);
            player.setItemInHand(InteractionHand.MAIN_HAND, bottle);
            level.getBlockState(sapPos)
                    .useItemOn(
                            bottle,
                            level,
                            player,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(sapPos), Direction.UP, sapPos, false));
            helper.assertFalse(
                    level.getBlockState(sapPos).getValue(com.alex.mycelialmind.block.RootSapMossBlock.SAP_READY),
                    "Bottling Root Sap Moss must deplete SAP_READY.");
            helper.assertTrue(
                    player.getInventory().contains(new ItemStack(ModItems.ROOT_SAP_VIAL.get())),
                    "Bottling Root Sap Moss must yield a Root Sap Vial.");

            // Test Spore Updraft Vent lift on stepOn
            var testMob = net.minecraft.world.entity.EntityType.COW.create(level);
            helper.assertTrue(testMob != null, "Test cow must instantiate.");
            cleanupEntities.add(testMob);
            testMob.setPos(ventPos.getX() + 0.5D, ventPos.getY() + 1.0D, ventPos.getZ() + 0.5D);
            level.addFreshEntity(testMob);
            ModBlocks.SPORE_UPDRAFT_VENT.get().stepOn(level, ventPos, level.getBlockState(ventPos), testMob);
            helper.assertTrue(
                    testMob.getDeltaMovement().y > 0.30D,
                    "Spore Updraft Vent must propel entities vertically on stepOn.");

            // Test Purification Pylon calming / sealing coupling
            helper.assertFalse(
                    com.alex.mycelialmind.world.SinkholeEcosystemEngine.isBreachSealed(
                            true, tracker.isProtected(ventPos)),
                    "Unpurified sinkhole with live Root Node must not be sealed.");
            level.setBlockAndUpdate(pylonPos, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
            helper.assertTrue(
                    com.alex.mycelialmind.world.SinkholeEcosystemEngine.isBreachSealed(
                            true, tracker.isProtected(ventPos)),
                    "Purification Pylon inside Root Cavern must seal the sinkhole breach.");

            var keeper = keepers.get(0);
            keeper.tickCount = 20;
            keeper.aiStep();
            helper.assertTrue(
                    keeper.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS),
                    "Purified RootKeeper must receive Weakness when inside Purification Pylon radius.");
            var followRange = keeper.getAttribute(Attributes.FOLLOW_RANGE);
            helper.assertTrue(
                    followRange != null
                            && Math.abs(followRange.getBaseValue()
                                            - com.alex.mycelialmind.world.SinkholeEcosystemEngine.PURIFIED_AGGRO_RANGE)
                                    < 0.05D,
                    "Purified RootKeeper follow range must drop to PURIFIED_AGGRO_RANGE.");

            // Verify Synaptic Research Bench synthesis & consumption of Resonant Sap Elixir + Bio-Scanner inspection
            BlockPos benchPos = originAbs.offset(0, 2, 0);
            level.setBlockAndUpdate(
                    benchPos, ModBlocks.SYNAPTIC_RESEARCH_BENCH.get().defaultBlockState());
            helper.assertTrue(
                    level.getBlockEntity(benchPos) instanceof SynapticBenchBlockEntity bench,
                    "Temporary Synaptic Bench must instantiate.");
            if (level.getBlockEntity(benchPos) instanceof SynapticBenchBlockEntity bench) {
                loadSynapticBenchInputs(
                        bench,
                        new ItemStack(ModItems.ROOT_SAP_VIAL.get()),
                        new ItemStack(ModItems.MYCELIAL_BIOMASS.get()),
                        new ItemStack(ModItems.ROOT_HEART_RESIN.get()));
                ItemStack elixirOut = bench.computeSynthesisResult();
                helper.assertTrue(
                        elixirOut.is(ModItems.RESONANT_SAP_ELIXIR.get()),
                        "Synaptic Bench must synthesize Resonant Sap Elixir from Root Sap Vial + Biomass + Root Heart Resin.");

                player.addEffect(
                        new net.minecraft.world.effect.MobEffectInstance(ModEffects.MYCELIAL_INFECTION, 200, 0));
                ItemStack consumed = elixirOut.copyWithCount(1).finishUsingItem(level, player);
                helper.assertTrue(
                        consumed.is(net.minecraft.world.item.Items.GLASS_BOTTLE),
                        "Drinking Resonant Sap Elixir in Survival must return a Glass Bottle.");
                helper.assertFalse(
                        player.hasEffect(ModEffects.MYCELIAL_INFECTION),
                        "Resonant Sap Elixir must cure Mycelial Infection.");
                helper.assertTrue(
                        player.hasEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION)
                                && player.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING)
                                && player.hasEffect(ModEffects.SYNAPTIC_INSIGHT),
                        "Resonant Sap Elixir must grant Night Vision, Slow Falling, and Synaptic Insight.");
            }

            ItemStack scannerStack = new ItemStack(ModItems.BIO_SCANNER.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, scannerStack);
            var scanVentRes = scannerStack.useOn(new net.minecraft.world.item.context.UseOnContext(
                    level,
                    player,
                    InteractionHand.MAIN_HAND,
                    scannerStack,
                    new BlockHitResult(Vec3.atCenterOf(ventPos), Direction.UP, ventPos, false)));
            var scanSapRes = scannerStack.useOn(new net.minecraft.world.item.context.UseOnContext(
                    level,
                    player,
                    InteractionHand.MAIN_HAND,
                    scannerStack,
                    new BlockHitResult(Vec3.atCenterOf(sapPos), Direction.UP, sapPos, false)));
            helper.assertTrue(
                    scanVentRes.consumesAction() && scanSapRes.consumesAction(),
                    "Bio-Scanner must inspect both SporeUpdraftVent and RootSapMoss cleanly.");

            helper.succeed();
        } finally {
            for (var e : cleanupEntities) {
                e.discard();
            }
            clearAirBox(level, originAbs.offset(-11, -34, -19), originAbs.offset(11, 6, 23));
            tracker.removeSinkhole(originAbs);
            tracker.clearAll();
            hive.restoreFromSnapshot(hiveSnapshot, level.registryAccess());
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "worldgen_terrain_balance")
    public static void terrainPlacementQualityRejectsCliffsFluidsSpawnAndAnchorsSlopesCleanly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        tracker.clearAll();

        BlockPos hiveOrigin = helper.absolutePos(new BlockPos(24, 160, 24));
        BlockPos sinkOrigin = helper.absolutePos(new BlockPos(72, 160, 24));
        BlockPos spawnPos = level.getSharedSpawnPos();
        BlockPos spawnOutbreakOrigin = new BlockPos(spawnPos.getX(), 200, spawnPos.getZ());

        try {
            clearAirBox(level, hiveOrigin.offset(-11, -6, -11), hiveOrigin.offset(11, 16, 11));
            fillBlocks(
                    level,
                    hiveOrigin.offset(-11, -6, -11),
                    hiveOrigin.offset(3, -1, 11),
                    Blocks.STONE.defaultBlockState());
            fillPlatform(level, hiveOrigin, 4, 11, -11, 11, -6, Blocks.STONE.defaultBlockState());
            boolean cliffHive =
                    com.alex.mycelialmind.world.SurfaceHiveFeature.generateHiveAt(level, hiveOrigin, level.getRandom());
            helper.assertFalse(cliffHive, "SurfaceHiveFeature must reject steep cliffs exceeding 3-block slope delta.");
            helper.assertTrue(
                    tracker.findNearestEnemyNode(hiveOrigin, 16) == null,
                    "Rejected cliff hive must not reserve nodes in PurificationZoneTracker.");

            level.setBlock(hiveOrigin, Blocks.WATER.defaultBlockState(), 18);
            boolean fluidHive =
                    com.alex.mycelialmind.world.SurfaceHiveFeature.generateHiveAt(level, hiveOrigin, level.getRandom());
            helper.assertFalse(fluidHive, "SurfaceHiveFeature must reject waterlogged surface origins.");

            clearAirBox(level, hiveOrigin.offset(-11, -8, -11), hiveOrigin.offset(11, 16, 11));
            fillBlocks(
                    level,
                    hiveOrigin.offset(-11, -8, -11),
                    hiveOrigin.offset(4, -2, 11),
                    Blocks.STONE.defaultBlockState());
            fillPlatform(level, hiveOrigin, -11, 4, -11, 11, -1, Blocks.GRASS_BLOCK.defaultBlockState());
            fillBlocks(
                    level,
                    hiveOrigin.offset(5, -8, -11),
                    hiveOrigin.offset(11, -4, 11),
                    Blocks.STONE.defaultBlockState());
            fillPlatform(level, hiveOrigin, 5, 11, -11, 11, -3, Blocks.GRASS_BLOCK.defaultBlockState());
            boolean slopeHive =
                    com.alex.mycelialmind.world.SurfaceHiveFeature.generateHiveAt(level, hiveOrigin, level.getRandom());
            helper.assertTrue(slopeHive, "SurfaceHiveFeature must succeed on a gentle 2-block slope.");
            helper.assertFalse(
                    level.getBlockState(hiveOrigin.offset(6, -2, 0)).isAir(),
                    "Gentle slope skirt at dx=6 must anchor organic foundation downward instead of floating.");

            var terrainStats = com.alex.mycelialmind.world.WorldgenAuditEngine.auditTerrainQuality(
                    level, java.util.List.of(hiveOrigin), java.util.List.of());
            helper.assertTrue(
                    terrainStats.floatingFoundationViolations() == 0 && terrainStats.fluidIntrusionViolations() == 0,
                    "Anchored slope SurfaceHive must report 0 floating/fluid violations, got float="
                            + terrainStats.floatingFoundationViolations()
                            + " fluid=" + terrainStats.fluidIntrusionViolations());
            tracker.clearAll();

            fillBoxByYOffset(
                    level,
                    sinkOrigin,
                    -11,
                    11,
                    -19,
                    23,
                    -34,
                    5,
                    -1,
                    Blocks.STONE.defaultBlockState(),
                    Blocks.AIR.defaultBlockState());
            fillPlatform(level, sinkOrigin, -11, 11, -19, 23, -1, Blocks.GRASS_BLOCK.defaultBlockState());
            level.setBlock(sinkOrigin.offset(0, -15, 0), Blocks.LAVA.defaultBlockState(), 18);
            boolean lavaSink = com.alex.mycelialmind.world.MycelialSinkholeFeature.generateSinkholeAt(
                    level, sinkOrigin, level.getRandom());
            helper.assertFalse(lavaSink, "MycelialSinkholeFeature must abort when lava occupies subterranean throat.");
            helper.assertFalse(
                    tracker.hasSinkholeWithin(sinkOrigin, 4),
                    "Rejected lava sinkhole must not reserve sinkhole coordinates.");

            level.setBlock(sinkOrigin.offset(0, -15, 0), Blocks.STONE.defaultBlockState(), 18);
            boolean drySink = com.alex.mycelialmind.world.MycelialSinkholeFeature.generateSinkholeAt(
                    level, sinkOrigin, level.getRandom());
            helper.assertTrue(drySink, "MycelialSinkholeFeature must succeed once subterranean column is dry.");

            fillBlocks(
                    level,
                    spawnOutbreakOrigin.offset(-5, -2, -5),
                    spawnOutbreakOrigin.offset(5, -1, 5),
                    Blocks.STONE.defaultBlockState());
            clearAirBox(level, spawnOutbreakOrigin.offset(-5, 0, -5), spawnOutbreakOrigin.offset(5, 0, 5));
            boolean placedAtSpawn = com.alex.mycelialmind.registry.ModFeatures.MYCELIAL_OUTBREAK
                    .get()
                    .place(
                            net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration.INSTANCE,
                            level,
                            level.getChunkSource().getGenerator(),
                            level.getRandom(),
                            spawnOutbreakOrigin);
            helper.assertFalse(
                    placedAtSpawn, "Worldgen MycelialOutbreakFeature.place must respect permanent spawn-safe radius.");

            helper.succeed();
        } finally {
            net.minecraft.world.phys.AABB sinkBox = new net.minecraft.world.phys.AABB(
                    sinkOrigin.getX() - 14.0D,
                    sinkOrigin.getY() - 35.0D,
                    sinkOrigin.getZ() - 20.0D,
                    sinkOrigin.getX() + 14.0D,
                    sinkOrigin.getY() + 8.0D,
                    sinkOrigin.getZ() + 24.0D);
            discardEntities(level, com.alex.mycelialmind.entity.RootKeeperEntity.class, sinkBox);
            discardEntities(level, com.alex.mycelialmind.entity.SporeGliderEntity.class, sinkBox);
            clearAirBox(level, hiveOrigin.offset(-11, -8, -11), hiveOrigin.offset(11, 16, 11));
            clearAirBox(level, sinkOrigin.offset(-11, -34, -19), sinkOrigin.offset(11, 6, 23));
            clearAirBox(level, spawnOutbreakOrigin.offset(-5, -2, -5), spawnOutbreakOrigin.offset(5, 0, 5));
            tracker.clearAll();
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "worldgen_terrain_balance")
    public static void deepMyceliumTopographyAndAllStructureTerrainAdaptationsWorkEndToEnd(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var registries = level.registryAccess();

        var dimType = registries
                .registryOrThrow(Registries.DIMENSION_TYPE)
                .get(com.alex.mycelialmind.world.ModWorldgenKeys.DEEP_MYCELIUM_TYPE);
        helper.assertTrue(
                dimType != null && dimType.minY() == 0 && dimType.height() == 192 && dimType.logicalHeight() == 192,
                "Expected deep_mycelium DimensionType height 0..192.");

        var noiseReg = registries.registryOrThrow(Registries.NOISE_SETTINGS);
        var deepNoiseHolder =
                noiseReg.getHolderOrThrow(com.alex.mycelialmind.world.ModWorldgenKeys.DEEP_MYCELIUM_NOISE);
        helper.assertTrue(
                deepNoiseHolder.value().noiseSettings().minY() == 0
                        && deepNoiseHolder.value().noiseSettings().height() == 192
                        && deepNoiseHolder.value().seaLevel() == 28,
                "Expected deep_mycelium NoiseSettings height 0..192 and seaLevel 28.");

        var biomeReg = registries.registryOrThrow(Registries.BIOME);
        var biomeSource = net.minecraft.world.level.biome.MultiNoiseBiomeSource.createFromList(
                new net.minecraft.world.level.biome.Climate.ParameterList<>(
                        java.util.List.of(com.mojang.datafixers.util.Pair.of(
                                net.minecraft.world.level.biome.Climate.parameters(
                                        0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F),
                                biomeReg.getHolderOrThrow(
                                        com.alex.mycelialmind.world.ModWorldgenKeys.DEEP_MYCELIUM_CAVERNS)))));
        var deepGen = new net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator(biomeSource, deepNoiseHolder);
        var deepRandomState = net.minecraft.world.level.levelgen.RandomState.create(
                deepNoiseHolder.value(), registries.lookupOrThrow(Registries.NOISE), 123456789L);
        var deepHeightAccessor = net.minecraft.world.level.LevelHeightAccessor.create(0, 192);

        var structReg = registries.registryOrThrow(Registries.STRUCTURE);
        var hiveSanctum = structReg.get(com.alex.mycelialmind.world.ModWorldgenKeys.HIVE_SANCTUM);
        var matriarchCitadel = structReg.get(com.alex.mycelialmind.world.ModWorldgenKeys.MATRIARCH_CITADEL);
        var twistedCitadel = structReg.get(com.alex.mycelialmind.world.ModWorldgenKeys.TWISTED_CITADEL);

        helper.assertTrue(
                hiveSanctum instanceof com.alex.mycelialmind.world.structure.HiveSanctumStructure
                        && hiveSanctum.terrainAdaptation()
                                == net.minecraft.world.level.levelgen.structure.TerrainAdjustment.ENCAPSULATE,
                "Expected hive_sanctum to use HiveSanctumStructure + TerrainAdjustment.ENCAPSULATE.");
        helper.assertTrue(
                matriarchCitadel != null
                        && matriarchCitadel.terrainAdaptation()
                                == net.minecraft.world.level.levelgen.structure.TerrainAdjustment.BEARD_THIN,
                "Expected matriarch_citadel to use TerrainAdjustment.BEARD_THIN.");
        helper.assertTrue(
                twistedCitadel != null
                        && twistedCitadel.terrainAdaptation()
                                == net.minecraft.world.level.levelgen.structure.TerrainAdjustment.BEARD_THIN,
                "Expected twisted_citadel to use TerrainAdjustment.BEARD_THIN.");

        // Probe real deep_mycelium 0..192 NoiseColumn generator across deterministic coordinates
        boolean foundTwistedAnchor = false;
        boolean foundMatriarchAnchor = false;
        boolean foundMultiTierColumn = false;
        for (int idx = 0; idx < 64; idx++) {
            int px = (idx * 73) - 1600;
            int pz = ((idx * 131) % 1024) - 512;
            if (!foundTwistedAnchor) {
                var optY = com.alex.mycelialmind.world.TerrainPlacementPolicy.findCavernPlacementY(
                        deepGen, deepHeightAccessor, deepRandomState, px, pz, 28, 144, 22, 64, 10, 12);
                if (optY.isPresent()) {
                    int y = optY.getAsInt();
                    helper.assertTrue(
                            y >= 28 && y <= 144,
                            "Expected probed TwistedCitadel cavern floor within 28..144, got " + y);
                    foundTwistedAnchor = true;
                }
            }
            if (!foundMatriarchAnchor) {
                var optMat = com.alex.mycelialmind.world.TerrainPlacementPolicy.findCavernPlacementY(
                        deepGen, deepHeightAccessor, deepRandomState, px, pz, 28, 128, 28, 48, 12, 16);
                if (optMat.isPresent()) {
                    int y = optMat.getAsInt();
                    helper.assertTrue(
                            y >= 28 && y <= 128,
                            "Expected probed MatriarchCitadel cavern floor within 28..128, got " + y);
                    foundMatriarchAnchor = true;
                }
            }
            if (!foundMultiTierColumn) {
                var col = deepGen.getBaseColumn(px, pz, deepHeightAccessor, deepRandomState);
                int bands = 0;
                int lastFloor = Integer.MIN_VALUE;
                boolean prevSolid = false;
                int airStreak = 0;
                int candY = 0;
                for (int y = 24; y <= 164; y++) {
                    BlockState st = col.getBlock(y);
                    boolean fluid = !st.getFluidState().isEmpty();
                    boolean solid = !fluid && !st.isAir() && !st.canBeReplaced();
                    boolean air = !fluid && (st.isAir() || st.canBeReplaced());
                    if (solid) {
                        prevSolid = true;
                        airStreak = 0;
                        candY = y;
                    } else if (air && prevSolid) {
                        airStreak++;
                        if (airStreak == 4 && (lastFloor == Integer.MIN_VALUE || candY - lastFloor >= 6)) {
                            bands++;
                            lastFloor = candY;
                        }
                    } else {
                        prevSolid = false;
                        airStreak = 0;
                    }
                }
                if (bands >= 2) {
                    foundMultiTierColumn = true;
                }
            }
            if (foundTwistedAnchor && foundMatriarchAnchor && foundMultiTierColumn) {
                break;
            }
        }
        helper.assertTrue(
                foundTwistedAnchor,
                "Expected TerrainPlacementPolicy.findCavernPlacementY (9-col variance) to locate TwistedCitadel floor in 0..192 deep_mycelium.");
        helper.assertTrue(
                foundMatriarchAnchor,
                "Expected TerrainPlacementPolicy.findCavernPlacementY (9-col variance) to locate MatriarchCitadel floor in 0..192 deep_mycelium.");
        helper.assertTrue(
                foundMultiTierColumn,
                "Expected upgraded Terralith-style deep_mycelium density to produce multi-tier cavern floors.");

        // Verify MatriarchCitadelPiece & TwistedCitadelPiece support buttresses maintain zero floating blocks
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        tracker.clearAll();
        BlockPos citadelCenter = helper.absolutePos(new BlockPos(26, 120, 26));
        var piece = new com.alex.mycelialmind.world.structure.MatriarchCitadelPiece(citadelCenter);
        var citadelBox = piece.getBoundingBox();
        BlockPos citadelMin = new BlockPos(citadelBox.minX(), citadelBox.minY(), citadelBox.minZ());
        BlockPos citadelMax = new BlockPos(citadelBox.maxX(), citadelBox.maxY(), citadelBox.maxZ());
        try {
            clearAirBox(level, citadelMin, citadelMax);
            piece.postProcess(
                    level,
                    level.structureManager(),
                    level.getChunkSource().getGenerator(),
                    level.getRandom(),
                    citadelBox,
                    new ChunkPos(citadelCenter),
                    citadelCenter);
            helper.assertFalse(
                    level.getBlockState(citadelCenter.offset(14, -6, 0)).isAir(),
                    "MatriarchCitadelPiece must generate vertical support buttresses under mid-arena ring.");
            helper.assertFalse(
                    level.getBlockState(citadelCenter.offset(0, -1, 25)).isAir(),
                    "MatriarchCitadelPiece must generate 6-connected South approach ramp.");

            java.util.function.Predicate<BlockState> isModStructure =
                    s -> !s.isAir() && !s.is(Blocks.STONE) && !s.is(Blocks.BEDROCK) && !s.is(Blocks.BARRIER);
            var citadelFloating = com.alex.mycelialmind.world.structure.VoxelStructureOps.findDisconnectedPositions(
                    level, citadelBox, citadelCenter.above(4), isModStructure);
            helper.assertTrue(
                    citadelFloating.isEmpty(),
                    "MatriarchCitadelPiece with buttresses & ramp must have zero floating blocks, found "
                            + citadelFloating.size());
        } finally {
            var citadelGuardians = level.getEntitiesOfClass(
                    com.alex.mycelialmind.entity.MycelialMob.class,
                    new AABB(citadelCenter).inflate(26.0D),
                    m -> m instanceof com.alex.mycelialmind.entity.SporeBehemothEntity
                            || m instanceof ColonyWardenEntity);
            citadelGuardians.forEach(net.minecraft.world.entity.Entity::discard);
            clearAirBox(level, citadelMin, citadelMax);
            tracker.clearAll();
        }

        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "worldgen_terrain_balance")
    public static void worldgenProcessorsAndDeepMyceliumBiomeFeaturesWorkEndToEnd(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var registries = level.registryAccess();

        var procList = registries
                .registryOrThrow(Registries.PROCESSOR_LIST)
                .get(com.alex.mycelialmind.world.ModWorldgenKeys.ARCHITECTURAL_REFLECTION);
        helper.assertTrue(
                procList != null && procList.list().size() >= 5,
                "Expected architectural_reflection processor list to include >= 5 processors.");
        boolean hasFluidClear = procList.list().stream()
                .anyMatch(p -> p instanceof com.alex.mycelialmind.world.structure.MycelialFluidClearProcessor);
        boolean hasPillar = procList.list().stream()
                .anyMatch(p -> p instanceof com.alex.mycelialmind.world.structure.MycelialFoundationPillarProcessor);
        helper.assertTrue(
                hasFluidClear && hasPillar,
                "Expected MycelialFluidClearProcessor and MycelialFoundationPillarProcessor in architectural_reflection.");

        var pfReg = registries.registryOrThrow(Registries.PLACED_FEATURE);
        helper.assertTrue(
                pfReg.containsKey(com.alex.mycelialmind.world.ModWorldgenKeys.DEEP_MYCELIUM_STALACTITES_PF)
                        && pfReg.containsKey(com.alex.mycelialmind.world.ModWorldgenKeys.LATENT_SPORE_CANOPY_PF)
                        && pfReg.containsKey(com.alex.mycelialmind.world.ModWorldgenKeys.SANCTUM_AMBER_MONOLITH_PF),
                "Expected all 3 Deep Mycelium biome terrain features registered.");

        BlockPos boxMin = helper.absolutePos(new BlockPos(1, 6, 1));
        BlockPos boxMax = helper.absolutePos(new BlockPos(19, 29, 19));
        try {
            BlockPos wallPos = helper.absolutePos(new BlockPos(5, 16, 5));
            BlockPos waterNeighbor = wallPos.north();
            level.setBlock(waterNeighbor, Blocks.WATER.defaultBlockState(), 18);

            var fluidProc = new com.alex.mycelialmind.world.structure.MycelialFluidClearProcessor();
            var settings = new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings();
            BlockState waterloggedStair = Blocks.DEEPSLATE_BRICK_STAIRS
                    .defaultBlockState()
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, true);
            var processed = fluidProc.processBlock(
                    level,
                    wallPos,
                    wallPos,
                    new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate
                            .StructureBlockInfo(BlockPos.ZERO, waterloggedStair, null),
                    new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate
                            .StructureBlockInfo(wallPos, waterloggedStair, null),
                    settings);
            helper.assertTrue(
                    processed != null
                            && !processed
                                    .state()
                                    .getValue(
                                            net.minecraft.world.level.block.state.properties.BlockStateProperties
                                                    .WATERLOGGED),
                    "MycelialFluidClearProcessor must strip WATERLOGGED from placed structural blocks.");
            helper.assertTrue(
                    level.getBlockState(waterNeighbor).is(ModBlocks.MYCELIAL_STONE.get()),
                    "MycelialFluidClearProcessor must seal adjacent fluid neighbor with mycelial_stone.");

            BlockPos overhangBase = helper.absolutePos(new BlockPos(8, 20, 8));
            BlockPos overhangPos =
                    ((overhangBase.getX() ^ overhangBase.getZ()) & 1) == 0 ? overhangBase : overhangBase.east();
            level.setBlock(overhangPos.below(5), Blocks.DEEPSLATE.defaultBlockState(), 18);
            var pillarProc = new com.alex.mycelialmind.world.structure.MycelialFoundationPillarProcessor();
            pillarProc.processBlock(
                    level,
                    overhangPos,
                    overhangPos,
                    new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate
                            .StructureBlockInfo(BlockPos.ZERO, Blocks.DEEPSLATE_BRICKS.defaultBlockState(), null),
                    new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate
                            .StructureBlockInfo(overhangPos, Blocks.DEEPSLATE_BRICKS.defaultBlockState(), null),
                    settings);
            helper.assertFalse(
                    level.getBlockState(overhangPos.below(2)).isAir(),
                    "MycelialFoundationPillarProcessor must extend foundation column downward to cavern floor.");

            BlockPos stalactiteCeil = helper.absolutePos(new BlockPos(14, 26, 6));
            level.setBlock(stalactiteCeil, ModBlocks.MYCELIAL_STONE.get().defaultBlockState(), 18);
            level.setBlock(
                    stalactiteCeil.below(10), ModBlocks.MYCELIAL_STONE.get().defaultBlockState(), 18);
            helper.assertTrue(
                    com.alex.mycelialmind.world.DeepMyceliumTerrainFeature.placeVariant(
                            level,
                            stalactiteCeil,
                            level.getRandom(),
                            com.alex.mycelialmind.world.DeepMyceliumTerrainFeature.Variant.CAVERN_STALACTITES),
                    "CAVERN_STALACTITES variant should generate beneath dry cavern ceiling.");

            BlockPos canopyFloor = helper.absolutePos(new BlockPos(14, 12, 14));
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    level.setBlock(
                            canopyFloor.offset(dx, 0, dz),
                            ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState(),
                            18);
                }
            }
            helper.assertTrue(
                    com.alex.mycelialmind.world.DeepMyceliumTerrainFeature.placeVariant(
                            level,
                            canopyFloor,
                            level.getRandom(),
                            com.alex.mycelialmind.world.DeepMyceliumTerrainFeature.Variant.SPORE_CANOPY_ARCH),
                    "SPORE_CANOPY_ARCH variant should generate on dry mycelium floor.");

            BlockPos monolithFloor = helper.absolutePos(new BlockPos(5, 12, 14));
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    level.setBlock(
                            monolithFloor.offset(dx, 0, dz),
                            ModBlocks.MYCELIAL_STONE.get().defaultBlockState(),
                            18);
                }
            }
            helper.assertTrue(
                    com.alex.mycelialmind.world.DeepMyceliumTerrainFeature.placeVariant(
                            level,
                            monolithFloor,
                            level.getRandom(),
                            com.alex.mycelialmind.world.DeepMyceliumTerrainFeature.Variant.SANCTUM_AMBER_MONOLITH),
                    "SANCTUM_AMBER_MONOLITH variant should generate on dry stone floor.");

            BlockPos poolCenter = helper.absolutePos(new BlockPos(10, 14, 10));
            fillPlatform(level, poolCenter, -4, 4, -4, 4, -2, Blocks.STONE.defaultBlockState());
            fillBlocks(
                    level,
                    poolCenter.offset(-4, -1, -4),
                    poolCenter.offset(4, 0, 4),
                    ModBlocks.MYCELIAL_STONE.get().defaultBlockState());
            helper.assertTrue(
                    com.alex.mycelialmind.world.DeepMyceliumTerrainFeature.placeVariant(
                            level,
                            poolCenter,
                            level.getRandom(),
                            com.alex.mycelialmind.world.DeepMyceliumTerrainFeature.Variant.GLOWING_SPORE_POOL),
                    "GLOWING_SPORE_POOL variant should carve glowing contained pool on solid basin.");
            helper.assertTrue(
                    level.getBlockState(poolCenter).is(Blocks.WATER), "GLOWING_SPORE_POOL center must contain water.");
        } finally {
            clearAirBox(level, boxMin, boxMax);
        }

        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "structures", timeoutTicks = 400)
    public static void netherEndDimensionalStructuresAndBiomeDegradeWorkEndToEnd(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forced = forceArenaChunks(helper, -12, 44, -12, 44);
        BlockPos netherCenter = helper.absolutePos(new BlockPos(12, 45, 12));
        BlockPos endCenter = helper.absolutePos(new BlockPos(32, 58, 12));
        try {
            fillPlatform(level, netherCenter, -8, 8, -8, 8, -1, Blocks.NETHERRACK.defaultBlockState());
            fillPlatform(level, endCenter, -8, 8, -8, 8, -1, Blocks.END_STONE.defaultBlockState());

            var netherPiece = new com.alex.mycelialmind.world.structure.NetherBreachPiece(netherCenter);
            netherPiece.postProcess(
                    level,
                    level.structureManager(),
                    level.getChunkSource().getGenerator(),
                    level.getRandom(),
                    netherPiece.getBoundingBox(),
                    new ChunkPos(netherCenter),
                    netherCenter);
            helper.assertTrue(
                    level.getBlockState(netherCenter.above(1)).is(ModBlocks.HIVE_ALTAR.get()),
                    "NetherBreachPiece must place Hive Altar at breach center.");
            helper.assertTrue(
                    level.getBlockState(netherCenter.offset(0, 1, -3)).is(ModBlocks.SENTINEL_NODE.get()),
                    "NetherBreachPiece must place Sentinel Node.");
            helper.assertTrue(
                    level.getBlockState(netherCenter.offset(-3, 1, 0)).is(Blocks.CHEST),
                    "NetherBreachPiece must place reliquary chest.");

            var endPiece = new com.alex.mycelialmind.world.structure.EndSpirePiece(endCenter);
            endPiece.postProcess(
                    level,
                    level.structureManager(),
                    level.getChunkSource().getGenerator(),
                    level.getRandom(),
                    endPiece.getBoundingBox(),
                    new ChunkPos(endCenter),
                    endCenter);
            helper.assertTrue(
                    level.getBlockState(endCenter.offset(0, 1, -2)).is(ModBlocks.INCUBATOR_NODE.get()),
                    "EndSpirePiece must place Incubator Node.");
            helper.assertTrue(
                    level.getBlockState(endCenter.offset(0, 13, -1)).is(ModBlocks.SENTINEL_NODE.get()),
                    "EndSpirePiece must place observatory Sentinel Node.");
            helper.assertTrue(
                    level.getBlockState(endCenter.offset(2, 1, 0)).is(Blocks.CHEST),
                    "EndSpirePiece must place treasure chest.");

            var netherDisconnected = com.alex.mycelialmind.world.structure.VoxelStructureOps.findDisconnectedPositions(
                    level,
                    netherPiece.getBoundingBox(),
                    netherCenter,
                    s -> !s.isAir()
                            && s.getFluidState().isEmpty()
                            && !s.is(Blocks.NETHERRACK)
                            && !s.is(Blocks.END_STONE));
            helper.assertTrue(
                    netherDisconnected.isEmpty(),
                    "Expected 0 disconnected blocks in NetherBreachPiece, found " + netherDisconnected.size());
            var endDisconnected = com.alex.mycelialmind.world.structure.VoxelStructureOps.findDisconnectedPositions(
                    level,
                    endPiece.getBoundingBox(),
                    endCenter,
                    s -> !s.isAir()
                            && s.getFluidState().isEmpty()
                            && !s.is(Blocks.NETHERRACK)
                            && !s.is(Blocks.END_STONE));
            helper.assertTrue(
                    endDisconnected.isEmpty(),
                    "Expected 0 disconnected blocks in EndSpirePiece, found " + endDisconnected.size());

            ServerLevel netherLevel = level.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
            ServerLevel endLevel = level.getServer().getLevel(net.minecraft.world.level.Level.END);
            helper.assertTrue(
                    netherLevel != null && endLevel != null,
                    "Expected both Level.NETHER and Level.END to exist on server.");
            var netherGrid = com.alex.mycelialmind.world.WorldgenAuditEngine.auditStructureSetGrid(
                    netherLevel,
                    com.alex.mycelialmind.world.ModWorldgenKeys.NETHER_MYCELIAL_BREACH_SET,
                    new ChunkPos(0, 0),
                    96);
            var endGrid = com.alex.mycelialmind.world.WorldgenAuditEngine.auditStructureSetGrid(
                    endLevel, com.alex.mycelialmind.world.ModWorldgenKeys.END_SPORE_SPIRE_SET, new ChunkPos(75, 0), 96);
            helper.assertTrue(
                    netherGrid.structureSetRegistered() && netherGrid.separationInvariantOk(),
                    "Expected Nether Breach StructureSet registered with valid separation.");
            helper.assertTrue(
                    endGrid.structureSetRegistered() && endGrid.separationInvariantOk(),
                    "Expected End Spire StructureSet registered with valid separation.");

            helper.assertTrue(
                    com.alex.mycelialmind.world.structure.MycelialBiomeDegradeProcessor.isDegradableShellBlock(
                            Blocks.DEEPSLATE_BRICKS.defaultBlockState()),
                    "Deepslate bricks should be degradable shell blocks.");
            helper.assertFalse(
                    com.alex.mycelialmind.world.structure.MycelialBiomeDegradeProcessor.isDegradableShellBlock(
                            Blocks.CHEST.defaultBlockState()),
                    "Chests must never be degraded by MycelialBiomeDegradeProcessor.");
            helper.assertTrue(
                    com.alex.mycelialmind.world.structure.MycelialBiomeDegradeProcessor.selectAdaptedBlock(
                                    com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.LUSH,
                                    Blocks.DEEPSLATE_BRICKS.defaultBlockState(),
                                    0,
                                    0)
                            .is(Blocks.MOSS_BLOCK),
                    "LUSH degrade should produce moss_block at floor hash 0.");

            var reloadables = level.getServer().reloadableRegistries();
            var chestParams = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                    .withParameter(
                            net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN,
                            Vec3.atCenterOf(netherCenter))
                    .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
            for (ResourceKey<LootTable> chestKey : List.of(
                    com.alex.mycelialmind.world.MycelialLootSystem.NETHER_BREACH_RELIQUARY,
                    com.alex.mycelialmind.world.MycelialLootSystem.END_SPIRE_VAULT,
                    com.alex.mycelialmind.world.MycelialLootSystem.SANCTUM_QUARANTINE_CACHE)) {
                LootTable table = reloadables.getLootTable(chestKey);
                helper.assertFalse(
                        table == LootTable.EMPTY,
                        "Expected registered dimensional chest loot table: " + chestKey.location());
                var rolled = table.getRandomItems(chestParams, 4242L);
                helper.assertFalse(rolled.isEmpty(), "Expected non-empty roll from " + chestKey.location());
                for (ItemStack s : rolled) {
                    helper.assertFalse(
                            s.is(ModItems.OVERMIND_ESSENCE.get()) || s.is(ModItems.HIVE_HEART.get()),
                            "Mid-tier dimensional/sanctum chest must not leak Overmind Essence or Hive Heart.");
                }
            }
            BlockPos pillarBase = helper.absolutePos(new BlockPos(20, 44, 20));
            BlockPos pillarProbe = ((pillarBase.getX() ^ pillarBase.getZ()) & 1) == 0 ? pillarBase : pillarBase.east();
            level.setBlock(pillarProbe.below(4), Blocks.NETHERRACK.defaultBlockState(), 18);
            var pillarProc = new com.alex.mycelialmind.world.structure.MycelialFoundationPillarProcessor();
            pillarProc.processBlock(
                    level,
                    pillarProbe,
                    pillarProbe,
                    new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate
                            .StructureBlockInfo(BlockPos.ZERO, Blocks.NETHER_BRICKS.defaultBlockState(), null),
                    new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate
                            .StructureBlockInfo(pillarProbe, Blocks.NETHER_BRICKS.defaultBlockState(), null),
                    new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings());
            helper.assertFalse(
                    level.getBlockState(pillarProbe.below(1)).isAir(),
                    "MycelialFoundationPillarProcessor must ground NETHER_BRICKS floors.");
        } finally {
            discardEntities(
                    level,
                    com.alex.mycelialmind.entity.MycelialMob.class,
                    new net.minecraft.world.phys.AABB(netherCenter).inflate(36.0D));
            BlockPos minClear = helper.absolutePos(new BlockPos(-1, 32, -1));
            BlockPos maxClear = helper.absolutePos(new BlockPos(43, 84, 24));
            clearAirBox(level, minClear, maxClear);
            PurificationZoneTracker.get(level).removeNode(netherCenter.offset(0, 1, -3));
            PurificationZoneTracker.get(level).removeNode(endCenter.offset(0, 1, -2));
            PurificationZoneTracker.get(level).removeNode(endCenter.offset(0, 13, -1));
            releaseArenaChunks(level, forced);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "outbreak_worldgen")
    public static void outbreakFissureRespectsSlopesAndProtectedBlocks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(8, 210, 8));
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        for (BlockPos pylon : tracker.getPylonsWithin(center, 128, 64)) {
            tracker.removePylon(pylon);
        }
        for (var entry : tracker.getNodesWithin(center, 128, 64)) {
            tracker.removeNode(entry.getKey());
        }
        clearAirBox(level, center.offset(-8, 1, -8), center.offset(8, 4, 8));
        fillBlocks(level, center.offset(-8, -2, -8), center.offset(1, 0, 8), Blocks.STONE.defaultBlockState());
        fillBlocks(level, center.offset(2, -2, -8), center.offset(8, 1, 8), Blocks.STONE.defaultBlockState());
        BlockPos chest = center.offset(2, 1, 1);
        BlockPos bedrock = center.offset(-2, 0, 1);
        level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 18);
        level.setBlock(bedrock, Blocks.BEDROCK.defaultBlockState(), 18);
        try {
            helper.assertTrue(
                    MycelialOutbreakFeature.generateOutbreakAt(
                            level, center, net.minecraft.util.RandomSource.create(481516L)),
                    "Fissure should generate on supported sloping terrain.");
            helper.assertTrue(
                    level.getBlockEntity(chest) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity,
                    "Fissure must preserve block entities.");
            helper.assertTrue(level.getBlockState(bedrock).is(Blocks.BEDROCK), "Fissure must preserve bedrock.");
            long exposedAmber = BlockPos.betweenClosedStream(center.offset(-6, -1, -6), center.offset(6, 0, 6))
                    .filter(pos -> level.getBlockState(pos).is(ModBlocks.LUMINESCENT_AMBER_VEIN.get())
                            && level.getBlockState(pos.above()).isAir())
                    .count();
            helper.assertTrue(exposedAmber >= 2, "Fissure should expose amber near its central node.");
        } finally {
            tracker.removeNode(center);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "outbreak_surface_source")
    public static void surfaceStructuresReserveOnlyTheirSourceOutbreak(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        BlockPos surface = helper.absolutePos(new BlockPos(8, 180, 8));
        BlockPos source = surface.below(50);
        tracker.clearAll();
        try {
            helper.assertFalse(
                    tracker.tryReserveSurfaceHive(surface, 256, 72, source),
                    "A missing source must not reserve a linked surface hive.");
            helper.assertFalse(
                    tracker.tryReserveSinkhole(surface, 320, 96, source),
                    "A missing source must not reserve a linked sinkhole.");
            tracker.addNode(source, com.alex.mycelialmind.world.SynapticNodeType.RELAY);
            helper.assertFalse(
                    tracker.tryReserveSurfaceHive(surface, 256, 72),
                    "The source must still block unrelated hive placement.");
            helper.assertTrue(
                    tracker.tryReserveSurfaceHive(surface, 256, 72, source),
                    "A hive linked to its source may pass that source's clearance.");
            tracker.removeNode(surface);
            tracker.removeNode(surface.above(3));
            BlockPos unrelated = surface.offset(2, -45, 0);
            tracker.addNode(unrelated, com.alex.mycelialmind.world.SynapticNodeType.RELAY);
            helper.assertFalse(
                    tracker.tryReserveSinkhole(surface, 320, 96, source),
                    "The source exemption must not ignore another nearby node.");
            tracker.removeNode(unrelated);
            helper.assertTrue(
                    tracker.tryReserveSinkhole(surface, 320, 96, source),
                    "A sinkhole linked to its source may pass that source's clearance.");
            helper.assertTrue(
                    tracker.getNodeType(source) == com.alex.mycelialmind.world.SynapticNodeType.RELAY,
                    "Reserving a surface structure must preserve the source node.");
        } finally {
            tracker.clearAll();
        }
        helper.succeed();
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "outbreak_surface_structures",
            timeoutTicks = 200)
    public static void linkedOutbreakSurfaceStructuresKeepTheirUndergroundSource(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        BlockPos hiveOrigin = helper.absolutePos(new BlockPos(8, 200, 8));
        BlockPos sinkOrigin = hiveOrigin.offset(0, 0, 200);
        tracker.clearAll();
        try {
            fillBoxByYOffset(
                    level,
                    hiveOrigin,
                    -12,
                    12,
                    -12,
                    12,
                    -34,
                    16,
                    0,
                    Blocks.STONE.defaultBlockState(),
                    Blocks.AIR.defaultBlockState());
            fillBoxByYOffset(
                    level,
                    sinkOrigin,
                    -12,
                    12,
                    -22,
                    22,
                    -34,
                    16,
                    0,
                    Blocks.STONE.defaultBlockState(),
                    Blocks.AIR.defaultBlockState());
            BlockPos hiveSource = hiveOrigin.below(46);
            BlockPos sinkSource = sinkOrigin.below(46);
            helper.assertFalse(
                    com.alex.mycelialmind.world.SurfaceHiveFeature.generateHiveFromOutbreak(
                            level, hiveOrigin, hiveSource, net.minecraft.util.RandomSource.create(9)),
                    "A surface hive must reject an unregistered source.");
            helper.assertFalse(
                    com.alex.mycelialmind.world.MycelialSinkholeFeature.generateSinkholeFromOutbreak(
                            level, sinkOrigin, sinkSource, net.minecraft.util.RandomSource.create(9)),
                    "A sinkhole must reject an unregistered source.");
            for (BlockPos source : java.util.List.of(hiveSource, sinkSource)) {
                level.setBlock(source, ModBlocks.MYCELIAL_NODE.get().defaultBlockState(), 18);
                tracker.addNode(source, com.alex.mycelialmind.world.SynapticNodeType.RELAY);
                fillBlocks(
                        level,
                        source.above(1),
                        source.above(44),
                        ModBlocks.MYCELIAL_ARCH_BRICK.get().defaultBlockState());
            }
            helper.assertTrue(
                    com.alex.mycelialmind.world.SurfaceHiveFeature.generateHiveFromOutbreak(
                            level, hiveOrigin, hiveSource, net.minecraft.util.RandomSource.create(19)),
                    "A supported surface hive should emerge from its registered cave source.");
            helper.assertTrue(
                    level.getBlockState(hiveSource).is(ModBlocks.MYCELIAL_NODE.get())
                            && level.getBlockState(hiveOrigin.below(6)).is(ModBlocks.MYCELIAL_ARCH_BRICK.get())
                            && level.getBlockState(hiveOrigin.below(5)).is(Blocks.STONE)
                            && level.getBlockState(hiveOrigin).is(ModBlocks.INCUBATOR_NODE.get()),
                    "The hive must retain the underground source and its upper root.");
            helper.assertTrue(
                    com.alex.mycelialmind.world.MycelialSinkholeFeature.generateSinkholeFromOutbreak(
                            level, sinkOrigin, sinkSource, net.minecraft.util.RandomSource.create(29)),
                    "A supported sinkhole should emerge from its registered cave source.");
            helper.assertTrue(
                    level.getBlockState(sinkSource).is(ModBlocks.MYCELIAL_NODE.get())
                            && level.getBlockState(sinkOrigin.below(33)).is(ModBlocks.MYCELIAL_ARCH_BRICK.get())
                            && (level.getBlockState(sinkOrigin.below(32)).is(ModBlocks.MYCELIAL_STONE.get())
                                    || level.getBlockState(sinkOrigin.below(32))
                                            .is(ModBlocks.MYCELIAL_ARCH_BRICK.get())),
                    "The sinkhole floor must meet the root while preserving the source: source="
                            + level.getBlockState(sinkSource) + ", root=" + level.getBlockState(sinkOrigin.below(33))
                            + ", floor=" + level.getBlockState(sinkOrigin.below(32)));
        } finally {
            tracker.clearAll();
            net.minecraft.world.phys.AABB sinkArea = new net.minecraft.world.phys.AABB(sinkOrigin).inflate(24, 40, 24);
            discardEntities(level, com.alex.mycelialmind.entity.RootKeeperEntity.class, sinkArea);
            discardEntities(level, com.alex.mycelialmind.entity.SporeGliderEntity.class, sinkArea);
        }
        helper.succeed();
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "outbreak_cave_seed",
            timeoutTicks = 400)
    public static void caveOutbreakSeedsMyceliumAfterGenerationAndSpreadsAcrossStone(GameTestHelper helper)
            throws Exception {
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(8, 190, 8));
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        tracker.clearAll();
        fillBlocks(level, center.offset(-5, -1, -5), center.offset(5, 0, 5), Blocks.STONE.defaultBlockState());
        clearAirBox(level, center.offset(-5, 1, -5), center.offset(5, 5, 5));
        fillPlatform(level, center, -5, 5, -5, 5, 6, Blocks.STONE.defaultBlockState());
        try {
            helper.assertTrue(
                    MycelialOutbreakFeature.generateOutbreakAt(
                            level, center, net.minecraft.util.RandomSource.create(52)),
                    "Expected a cave outbreak.");
            BlockPos seed = center.below();
            helper.assertFalse(
                    level.getBlockState(seed).is(ModBlocks.CREEPING_MYCELIUM.get()),
                    "The initial generation must not place mycelium at the seed.");
            var node = (com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity) level.getBlockEntity(center);
            helper.assertTrue(node != null, "Expected the outbreak node.");
            var persisted = node.saveWithoutMetadata(level.registryAccess());
            helper.assertTrue(persisted.getBoolean("OutbreakOrigin"), "Outbreak origin must be persisted.");
            var restored =
                    new com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity(center, level.getBlockState(center));
            restored.loadWithComponents(persisted, level.registryAccess());
            helper.assertTrue(
                    restored.saveWithoutMetadata(level.registryAccess()).getBoolean("OutbreakOrigin"),
                    "The outbreak origin must survive a save and reload.");
            if (node.getNodeType() == com.alex.mycelialmind.world.SynapticNodeType.RELAY) {
                com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity.matureRelayNode(level, center, tracker);
                node = (com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity) level.getBlockEntity(center);
                helper.assertTrue(
                        node != null
                                && node.saveWithoutMetadata(level.registryAccess())
                                        .getBoolean("OutbreakOrigin"),
                        "The outbreak origin must survive node maturation.");
            }
            for (int ticks = 0;
                    ticks < 10000 && !level.getBlockState(seed).is(ModBlocks.CREEPING_MYCELIUM.get());
                    ticks++) {
                com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity.serverTick(
                        level, center, level.getBlockState(center), node);
            }
            helper.assertTrue(
                    level.getBlockState(seed).is(ModBlocks.CREEPING_MYCELIUM.get()),
                    "The outbreak should seed mycelium during server ticks.");
            var randomTick = com.alex.mycelialmind.block.CreepingMyceliumBlock.class.getDeclaredMethod(
                    "randomTick",
                    BlockState.class,
                    ServerLevel.class,
                    BlockPos.class,
                    net.minecraft.util.RandomSource.class);
            randomTick.setAccessible(true);
            var random = net.minecraft.util.RandomSource.create(789);
            for (int attempt = 0; attempt < 1500; attempt++) {
                randomTick.invoke(ModBlocks.CREEPING_MYCELIUM.get(), level.getBlockState(seed), level, seed, random);
            }
            long grown = BlockPos.betweenClosedStream(center.offset(-1, -1, -1), center.offset(1, 0, 1))
                    .filter(pos -> !pos.equals(seed) && level.getBlockState(pos).is(ModBlocks.CREEPING_MYCELIUM.get()))
                    .count();
            helper.assertTrue(grown > 0, "Mycelium should spread from the outbreak into the cave floor.");
        } finally {
            tracker.clearAll();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "outbreak_worldgen")
    public static void caveOutbreakGrowthFollowsConnectedWalkableCave(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(8, 210, 8));
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        try {
            fillBlocks(level, center.offset(-2, -2, -3), center.offset(16, 5, 3), Blocks.STONE.defaultBlockState());
            clearAirBox(level, center.offset(0, 1, -1), center.offset(7, 3, 1));
            clearAirBox(level, center.offset(8, 2, -1), center.offset(15, 4, 1));
            level.setBlock(center, ModBlocks.MYCELIAL_NODE.get().defaultBlockState(), 18);
            BlockPos water = center.offset(7, 1, 1);
            level.setBlock(water, Blocks.WATER.defaultBlockState(), 18);
            var random = net.minecraft.util.RandomSource.create(1949L);
            for (int i = 0; i < 100; i++) {
                com.alex.mycelialmind.world.OutbreakNaturalGrowth.pulse(level, center, random);
            }
            long farGrowth = BlockPos.betweenClosedStream(center.offset(10, 1, -1), center.offset(15, 1, 1))
                    .filter(pos -> level.getBlockState(pos).is(ModBlocks.CREEPING_MYCELIUM.get()))
                    .count();
            helper.assertTrue(farGrowth > 0, "Natural growth should reach the far end of a connected cave passage.");
            helper.assertTrue(
                    level.getFluidState(water).is(net.minecraft.tags.FluidTags.WATER),
                    "Natural growth must preserve cave water.");
            helper.assertTrue(
                    level.getBlockState(center.offset(5, 1, 0)).isAir()
                            && level.getBlockState(center.offset(5, 2, 0)).isAir(),
                    "Natural growth must leave the passage walkable.");
        } finally {
            tracker.removeNode(center);
        }
        helper.succeed();
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "outbreak_grown_surface",
            timeoutTicks = 200)
    public static void surfaceEmergenceProtectsBuildingsAndDoesNotGenerateMycelium(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(8, 200, 8));
        BlockPos grown = origin.below();
        BlockPos source = origin.offset(3, -12, 0);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        tracker.clearAll();
        try {
            seedMycelialEmergenceArena(level, tracker, origin, source, grown, -12, 12, -10, 17);
            BlockPos chest = origin.offset(8, 0, 0);
            level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 18);
            long seed = 0;
            while (seed < 10000 && net.minecraft.util.RandomSource.create(seed).nextInt(100) != 0) {
                seed++;
            }
            helper.assertTrue(seed < 10000, "Expected a seed for a surface emergence attempt.");
            boolean blocked = com.alex.mycelialmind.world.OutbreakSurfaceEmergence.tryEmerge(
                    level, source, grown, net.minecraft.util.RandomSource.create(seed));
            helper.assertFalse(blocked, "Surface emergence must avoid existing block entities.");
            helper.assertTrue(
                    level.getBlockEntity(chest) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity,
                    "Surface emergence must preserve the chest.");
            level.setBlock(chest, Blocks.AIR.defaultBlockState(), 18);
            boolean emerged = com.alex.mycelialmind.world.OutbreakSurfaceEmergence.tryEmerge(
                    level, source, grown, net.minecraft.util.RandomSource.create(seed));
            helper.assertTrue(emerged, "A connected colony should be able to establish a surface hive.");
            helper.assertTrue(
                    level.getBlockState(source).is(ModBlocks.MYCELIAL_NODE.get()),
                    "The original underground node must survive surface emergence.");
            long mycelium = BlockPos.betweenClosedStream(origin.offset(-11, -6, -11), origin.offset(11, 16, 11))
                    .filter(pos -> level.getBlockState(pos).is(ModBlocks.CREEPING_MYCELIUM.get()))
                    .count();
            helper.assertTrue(mycelium <= 1, "The structure must not create a prefabricated mycelium carpet.");
        } finally {
            tracker.clearAll();
        }
        helper.succeed();
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "outbreak_growth_to_surface",
            timeoutTicks = 200)
    public static void connectedCaveGrowthCanReachSurfaceAndEstablishHive(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(8, 230, 8));
        BlockPos source = origin.offset(-12, -11, 0);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        tracker.clearAll();
        try {
            fillBoxByYOffset(
                    level,
                    origin,
                    -13,
                    25,
                    -12,
                    12,
                    -13,
                    17,
                    0,
                    Blocks.STONE.defaultBlockState(),
                    Blocks.AIR.defaultBlockState());
            for (int x = -12; x <= 0; x++) {
                int floor = -11 + (x + 12) * 10 / 12;
                clearAirBox(level, origin.offset(x, floor + 1, 0), origin.offset(x, floor + 3, 0));
            }
            level.setBlock(source, ModBlocks.MYCELIAL_NODE.get().defaultBlockState(), 18);
            tracker.addNode(source, com.alex.mycelialmind.world.SynapticNodeType.RELAY);
            var random = net.minecraft.util.RandomSource.create(619L);
            BlockPos surface = origin.offset(12, -1, 0);
            for (int attempt = 0;
                    attempt < 1500 && !level.getBlockState(surface).is(ModBlocks.CREEPING_MYCELIUM.get());
                    attempt++) {
                com.alex.mycelialmind.world.OutbreakNaturalGrowth.pulse(level, source, random);
            }
            helper.assertTrue(
                    level.getBlockState(surface).is(ModBlocks.CREEPING_MYCELIUM.get()),
                    "Growth should reach the surface along the connected sloping cave.");
            long seed = 0;
            while (seed < 10000 && net.minecraft.util.RandomSource.create(seed).nextInt(100) != 0) {
                seed++;
            }
            helper.assertTrue(
                    seed < 10000
                            && com.alex.mycelialmind.world.OutbreakSurfaceEmergence.tryEmerge(
                                    level, source, surface, net.minecraft.util.RandomSource.create(seed)),
                    "A colony that has grown to the surface should be able to form a hive.");
            helper.assertTrue(
                    level.getBlockState(source).is(ModBlocks.MYCELIAL_NODE.get()),
                    "Surface emergence must retain its originating node.");
        } finally {
            tracker.clearAll();
        }
        helper.succeed();
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "outbreak_grown_sinkhole",
            timeoutTicks = 200)
    public static void grownSurfaceCanEstablishSinkholeWithoutCreatingMycelium(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(8, 230, 8));
        BlockPos source = origin.offset(3, -46, 0);
        BlockPos grown = origin.below();
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        tracker.clearAll();
        try {
            seedMycelialEmergenceArena(level, tracker, origin, source, grown, -24, 24, -38, 6);
            long seed = 0;
            while (seed < 100000) {
                var probe = net.minecraft.util.RandomSource.create(seed);
                if (probe.nextInt(100) == 0 && probe.nextInt(3) == 0) {
                    break;
                }
                seed++;
            }
            helper.assertTrue(
                    seed < 100000
                            && com.alex.mycelialmind.world.OutbreakSurfaceEmergence.tryEmerge(
                                    level, source, grown, net.minecraft.util.RandomSource.create(seed)),
                    "A deep colony reaching the surface should be able to form a sinkhole.");
            helper.assertTrue(
                    level.getBlockState(source).is(ModBlocks.MYCELIAL_NODE.get())
                            && tracker.hasSinkholeWithin(origin, 2),
                    "The sinkhole must retain the source and register its position.");
            long mycelium = BlockPos.betweenClosedStream(origin.offset(-12, -34, -24), origin.offset(12, 6, 24))
                    .filter(pos -> level.getBlockState(pos).is(ModBlocks.CREEPING_MYCELIUM.get()))
                    .count();
            helper.assertTrue(mycelium <= 1, "The sinkhole must not create a prefabricated mycelium carpet.");
        } finally {
            tracker.clearAll();
            var box = new net.minecraft.world.phys.AABB(origin).inflate(24, 40, 28);
            discardEntities(level, com.alex.mycelialmind.entity.RootKeeperEntity.class, box);
            discardEntities(level, com.alex.mycelialmind.entity.SporeGliderEntity.class, box);
        }
        helper.succeed();
    }

    private static List<BlockPos> findDisconnectedStructurePositions(
            ServerLevel level, net.minecraft.world.level.levelgen.structure.BoundingBox box, BlockPos anchor) {
        java.util.function.Predicate<BlockState> isModStructure =
                s -> !s.isAir() && !s.is(Blocks.STONE) && !s.is(Blocks.BEDROCK) && !s.is(Blocks.BARRIER);
        return com.alex.mycelialmind.world.structure.VoxelStructureOps.findDisconnectedPositions(
                level, box, anchor, isModStructure);
    }

    private static boolean placeMycelialOutbreak(ServerLevel level, BlockPos surfaceGround) {
        return com.alex.mycelialmind.registry.ModFeatures.MYCELIAL_OUTBREAK
                .get()
                .place(
                        net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration.INSTANCE,
                        level,
                        level.getChunkSource().getGenerator(),
                        level.getRandom(),
                        surfaceGround);
    }

    private static void setOutbreakRing(ServerLevel level, BlockPos surfaceGround, BlockState state) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) == 2) {
                    level.setBlock(surfaceGround.offset(dx, -3, dz), state, 18);
                }
            }
        }
    }

    private static void assertOutbreakRingBlocksFeature(
            GameTestHelper helper,
            ServerLevel level,
            BlockPos surfaceGround,
            net.minecraft.world.level.block.Block ringBlock,
            String rejectMsg,
            String unchangedMsg) {
        setOutbreakRing(level, surfaceGround, ringBlock.defaultBlockState());
        helper.assertFalse(placeMycelialOutbreak(level, surfaceGround), rejectMsg);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) == 2) {
                    BlockPos p = surfaceGround.offset(dx, -3, dz);
                    helper.assertTrue(level.getBlockState(p).is(ringBlock), unchangedMsg);
                    level.setBlock(p, Blocks.STONE.defaultBlockState(), 18);
                }
            }
        }
    }

    private static List<BlockPos> findOutbreakOriginNodes(ServerLevel level, BlockPos lowerCaveGround) {
        return BlockPos.betweenClosedStream(lowerCaveGround.offset(-4, -2, -4), lowerCaveGround.offset(4, 4, 4))
                .filter(pos -> level.getBlockEntity(pos)
                                instanceof com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity node
                        && node.saveWithoutMetadata(level.registryAccess()).getBoolean("OutbreakOrigin"))
                .map(BlockPos::immutable)
                .toList();
    }

    private static void seedMycelialEmergenceArena(
            ServerLevel level,
            PurificationZoneTracker tracker,
            BlockPos origin,
            BlockPos source,
            BlockPos grown,
            int minZ,
            int maxZ,
            int minY,
            int maxY) {
        fillBoxByYOffset(
                level,
                origin,
                -12,
                12,
                minZ,
                maxZ,
                minY,
                maxY,
                0,
                Blocks.STONE.defaultBlockState(),
                Blocks.AIR.defaultBlockState());
        level.setBlock(source, ModBlocks.MYCELIAL_NODE.get().defaultBlockState(), 18);
        tracker.addNode(source, com.alex.mycelialmind.world.SynapticNodeType.RELAY);
        level.setBlock(grown, ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState(), 18);
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "worldgen_epigenetic_stratum")
    public static void epigeneticStratumProcessorTransformsBlocksByChunkHistory(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(
                com.alex.mycelialmind.registry.ModStructures.EPIGENETIC_STRATUM_PROCESSOR.get() != null,
                "EPIGENETIC_STRATUM_PROCESSOR must be registered.");
        BlockPos basePos = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos amberPos = BlockPos.ZERO;
        for (int dx = 0; dx < 8; dx++) {
            BlockPos candidate = basePos.offset(dx, 0, 0);
            if (com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.shouldOverExpressAmber(candidate)) {
                amberPos = candidate;
                break;
            }
        }
        helper.assertTrue(
                !amberPos.equals(BlockPos.ZERO), "Must find a BlockPos matching amber over-expression stride.");

        var settings = new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings();
        var scarProc = new com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor(
                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.CAUTERIZED_SCAR);
        var myceliumInfo =
                new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo(
                        basePos, ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState(), null);
        var ventInfo =
                new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo(
                        basePos, ModBlocks.SPORE_VENT.get().defaultBlockState(), null);
        var scarMycelium = scarProc.processBlock(level, basePos, basePos, myceliumInfo, myceliumInfo, settings);
        var scarVent = scarProc.processBlock(level, basePos, basePos, ventInfo, ventInfo, settings);
        helper.assertTrue(
                scarMycelium != null && scarMycelium.state().is(ModBlocks.MYCELIAL_STONE.get()),
                "CAUTERIZED_SCAR must vitrify creeping_mycelium into mycelial_stone.");
        helper.assertTrue(
                scarVent != null && scarVent.state().is(ModBlocks.CHITIN_PILLAR.get()),
                "CAUTERIZED_SCAR must vitrify spore_vent into chitin_pillar.");

        var hyperProc = new com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor(
                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.HYPER_SATURATED);
        var stoneInfo =
                new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo(
                        amberPos, ModBlocks.MYCELIAL_STONE.get().defaultBlockState(), null);
        var hyperStone = hyperProc.processBlock(level, amberPos, amberPos, stoneInfo, stoneInfo, settings);
        helper.assertTrue(
                hyperStone != null && hyperStone.state().is(ModBlocks.LUMINESCENT_AMBER_VEIN.get()),
                "HYPER_SATURATED must over-express mycelial_stone into luminescent_amber_vein.");

        var balancedProc = new com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor(
                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED);
        var balancedOut = balancedProc.processBlock(level, basePos, basePos, myceliumInfo, myceliumInfo, settings);
        helper.assertTrue(
                balancedOut != null && balancedOut.state().is(ModBlocks.CREEPING_MYCELIUM.get()),
                "BALANCED mode must preserve template blocks untouched.");
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "worldgen_audit_epigenetics_sinkhole")
    public static void worldgenAuditCapturesEpigeneticsAndSinkholeEcosystemTelemetry(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        BlockPos origin = helper.absolutePos(new BlockPos(4, 2, 4));
        BlockPos nodePos = origin.offset(2, 0, 0);
        BlockPos sapPos = origin.offset(1, 0, 1);
        BlockPos purifiedVentPos = origin.offset(0, 0, 2);
        BlockPos activeVentPos = origin.offset(32, 0, 0);
        BlockPos pylonPos = purifiedVentPos.offset(0, 1, 0);

        var chunk = level.getChunkAt(origin);
        var epi = chunk.getData(ModAttachments.CHUNK_EPIGENETICS);
        epi.reset();
        epi.recordPurificationTrauma(80.0F, level.getGameTime());

        level.setBlock(nodePos, ModBlocks.MYCELIAL_NODE.get().defaultBlockState(), 18);
        tracker.addNode(nodePos, SynapticNodeType.RELAY);
        level.setBlock(sapPos, ModBlocks.ROOT_SAP_MOSS.get().defaultBlockState(), 18);
        level.setBlock(purifiedVentPos, ModBlocks.SPORE_UPDRAFT_VENT.get().defaultBlockState(), 18);
        level.setBlock(activeVentPos, ModBlocks.SPORE_UPDRAFT_VENT.get().defaultBlockState(), 18);
        tracker.addPylon(pylonPos);

        try {
            var report = com.alex.mycelialmind.world.WorldgenAuditEngine.runAudit(level, origin, 2, 16);
            helper.assertTrue(
                    report.epigeneticStats().cauterizedScarChunks() >= 1,
                    "Expected at least 1 cauterized scar chunk in epigenetic telemetry.");
            helper.assertTrue(
                    report.sinkholeStats().updraftVentsTotal() >= 2,
                    "Expected at least 2 updraft vents in sinkhole telemetry.");
            helper.assertTrue(
                    report.sinkholeStats().purifiedUpdraftVents() >= 1,
                    "Expected at least 1 purified updraft vent protected by pylon.");
            helper.assertTrue(
                    report.sinkholeStats().activeUpdraftVents() >= 1,
                    "Expected at least 1 active unpurified updraft vent.");
            helper.assertTrue(
                    report.sinkholeStats().rootSapMossBlocks() >= 1,
                    "Expected at least 1 root_sap_moss block in sinkhole telemetry.");
            var json = report.toJson();
            helper.assertTrue(
                    json.has("epigenetics") && json.has("sinkhole_ecosystem"),
                    "WorldgenAuditReport JSON must expose epigenetics and sinkhole_ecosystem sections.");
            String line = report.toCompactAgentLine();
            helper.assertTrue(
                    line.contains("epi(") && line.contains("sinkhole("),
                    "WorldgenAuditReport compact line must expose epi() and sinkhole() summaries.");
        } finally {
            tracker.removePylon(pylonPos);
            tracker.removeNode(nodePos);
            level.setBlock(nodePos, Blocks.AIR.defaultBlockState(), 18);
            level.setBlock(sapPos, Blocks.AIR.defaultBlockState(), 18);
            level.setBlock(purifiedVentPos, Blocks.AIR.defaultBlockState(), 18);
            level.setBlock(activeVentPos, Blocks.AIR.defaultBlockState(), 18);
            epi.reset();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "worldgen_doctrine_fortification")
    public static void doctrineFortificationProcessorAndNewStructureTemplatesWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(
                com.alex.mycelialmind.registry.ModStructures.DOCTRINE_FORTIFICATION_PROCESSOR.get() != null,
                "DOCTRINE_FORTIFICATION_PROCESSOR must be registered.");

        var crucibleTemplate = level.getStructureManager()
                .get(ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "nether_breach/cauterized_crucible"));
        helper.assertTrue(
                crucibleTemplate.isPresent() && crucibleTemplate.get().getSize().getX() == 11,
                "nether_breach/cauterized_crucible.nbt must load with expected 11-wide footprint.");
        var bridgeTemplate = level.getStructureManager()
                .get(ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "end_spore_spire/resonance_bridge"));
        helper.assertTrue(
                bridgeTemplate.isPresent() && bridgeTemplate.get().getSize().getZ() == 11,
                "end_spore_spire/resonance_bridge.nbt must load with expected 11-long footprint.");

        BlockPos stride10 = BlockPos.ZERO;
        var settings = new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings();
        var siegeProc = new com.alex.mycelialmind.world.structure.DoctrineFortificationProcessor(
                com.alex.mycelialmind.hive.HiveDoctrine.SIEGE_ASSAULT);
        var blackstoneInfo =
                new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo(
                        stride10, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), null);
        var siegeOut = siegeProc.processBlock(level, stride10, stride10, blackstoneInfo, blackstoneInfo, settings);
        helper.assertTrue(
                siegeOut != null && siegeOut.state().is(ModBlocks.CHITIN_PILLAR.get()),
                "SIEGE_ASSAULT must fortify blackstone bricks into chitin_pillar at stride 10.");

        var huntProc = new com.alex.mycelialmind.world.structure.DoctrineFortificationProcessor(
                com.alex.mycelialmind.hive.HiveDoctrine.ADAPTIVE_HUNT);
        var purpurInfo =
                new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo(
                        stride10, Blocks.PURPUR_BLOCK.defaultBlockState(), null);
        var huntOut = huntProc.processBlock(level, stride10, stride10, purpurInfo, purpurInfo, settings);
        helper.assertTrue(
                huntOut != null && huntOut.state().is(ModBlocks.CREEPING_MYCELIUM.get()),
                "ADAPTIVE_HUNT must seed creeping_mycelium on purpur_block at stride 5.");

        var recoveryProc = new com.alex.mycelialmind.world.structure.DoctrineFortificationProcessor(
                com.alex.mycelialmind.hive.HiveDoctrine.RECOVERY);
        var basaltInfo =
                new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo(
                        stride10, Blocks.POLISHED_BASALT.defaultBlockState(), null);
        var recoveryOut = recoveryProc.processBlock(level, stride10, stride10, basaltInfo, basaltInfo, settings);
        helper.assertTrue(
                recoveryOut != null && recoveryOut.state().is(ModBlocks.LUMINESCENT_AMBER_VEIN.get()),
                "RECOVERY must embed luminescent_amber_vein into polished_basalt at stride 4.");

        var dormantProc = new com.alex.mycelialmind.world.structure.DoctrineFortificationProcessor(
                com.alex.mycelialmind.hive.HiveDoctrine.DORMANT);
        var dormantOut = dormantProc.processBlock(level, stride10, stride10, blackstoneInfo, blackstoneInfo, settings);
        helper.assertTrue(
                dormantOut != null && dormantOut.state().is(Blocks.POLISHED_BLACKSTONE_BRICKS),
                "DORMANT doctrine must preserve masonry untouched.");
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "worldgen_citadel_adaptation")
    public static void citadelsAdaptPaletteWfcFloorAndProcessorsToDoctrineAndEpigenetics(GameTestHelper helper) {
        var settings = com.alex.mycelialmind.world.structure.TwistedCitadelPiece.createPlacementSettings(
                new net.minecraft.world.level.levelgen.structure.BoundingBox(0, 0, 0, 16, 16, 16),
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalAccentSnapshot.EMPTY);
        var processors = settings.getProcessors();
        helper.assertTrue(
                processors.stream()
                                .anyMatch(p ->
                                        p instanceof com.alex.mycelialmind.world.structure.ArchitecturalAccentProcessor)
                        && processors.stream()
                                .anyMatch(p ->
                                        p instanceof com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor)
                        && processors.stream()
                                .anyMatch(p -> p
                                        instanceof
                                        com.alex.mycelialmind.world.structure.DoctrineFortificationProcessor),
                "TwistedCitadelPiece must wire ArchitecturalAccent, EpigeneticStratum, and DoctrineFortification processors.");

        var wfcGrid = com.alex.mycelialmind.world.WfcCavernLayout.generate(41, 41, 12345L);
        helper.assertTrue(
                com.alex.mycelialmind.world.WfcCavernLayout.verifyAdjacency(wfcGrid),
                "41x41 WfcCavernLayout arena grid must satisfy strict adjacency.");

        BlockState deepslate = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        BlockState stone = ModBlocks.MYCELIAL_STONE.get().defaultBlockState();
        BlockState mycelium = ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState();
        BlockState amber = ModBlocks.LUMINESCENT_AMBER_VEIN.get().defaultBlockState();
        BlockState vent = ModBlocks.SPORE_VENT.get().defaultBlockState();

        helper.assertTrue(
                com.alex.mycelialmind.world.structure.MatriarchCitadelPiece.selectWfcFloorState(
                                com.alex.mycelialmind.world.WfcCavernLayout.Tile.VENT_PATCH,
                                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                                com.alex.mycelialmind.hive.HiveDoctrine.SIEGE_ASSAULT,
                                deepslate,
                                stone,
                                mycelium,
                                amber,
                                vent)
                        .is(ModBlocks.SPORE_VENT.get()),
                "VENT_PATCH must place SPORE_VENT under SIEGE_ASSAULT.");
        helper.assertTrue(
                com.alex.mycelialmind.world.structure.MatriarchCitadelPiece.selectWfcFloorState(
                                com.alex.mycelialmind.world.WfcCavernLayout.Tile.VENT_PATCH,
                                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode
                                        .HYPER_SATURATED,
                                com.alex.mycelialmind.hive.HiveDoctrine.FORAGING,
                                deepslate,
                                stone,
                                mycelium,
                                amber,
                                vent)
                        .is(ModBlocks.LUMINESCENT_AMBER_VEIN.get()),
                "VENT_PATCH must place LUMINESCENT_AMBER_VEIN under HYPER_SATURATED.");
        helper.assertTrue(
                com.alex.mycelialmind.world.structure.MatriarchCitadelPiece.selectWfcFloorState(
                                com.alex.mycelialmind.world.WfcCavernLayout.Tile.VENT_PATCH,
                                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                                com.alex.mycelialmind.hive.HiveDoctrine.RECOVERY,
                                deepslate,
                                stone,
                                mycelium,
                                amber,
                                vent)
                        .is(ModBlocks.LUMINESCENT_AMBER_VEIN.get()),
                "VENT_PATCH must place LUMINESCENT_AMBER_VEIN under RECOVERY.");
        helper.assertTrue(
                com.alex.mycelialmind.world.structure.MatriarchCitadelPiece.selectWfcFloorState(
                                com.alex.mycelialmind.world.WfcCavernLayout.Tile.VENT_PATCH,
                                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                                com.alex.mycelialmind.hive.HiveDoctrine.DORMANT,
                                deepslate,
                                stone,
                                mycelium,
                                amber,
                                vent)
                        .is(ModBlocks.MYCELIAL_STONE.get()),
                "VENT_PATCH must place MYCELIAL_STONE under DORMANT.");
        helper.assertTrue(
                com.alex.mycelialmind.world.structure.MatriarchCitadelPiece.selectWfcFloorState(
                                com.alex.mycelialmind.world.WfcCavernLayout.Tile.STONE,
                                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                                com.alex.mycelialmind.hive.HiveDoctrine.DORMANT,
                                deepslate,
                                stone,
                                mycelium,
                                amber,
                                vent)
                        .is(Blocks.DEEPSLATE_BRICKS),
                "STONE tile must map to deepslate.");
        helper.assertTrue(
                com.alex.mycelialmind.world.structure.MatriarchCitadelPiece.selectWfcFloorState(
                                com.alex.mycelialmind.world.WfcCavernLayout.Tile.MYCELIUM_CORE,
                                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                                com.alex.mycelialmind.hive.HiveDoctrine.DORMANT,
                                deepslate,
                                stone,
                                mycelium,
                                amber,
                                vent)
                        .is(ModBlocks.CREEPING_MYCELIUM.get()),
                "MYCELIUM_CORE tile must map to mycelium.");
        helper.assertTrue(
                com.alex.mycelialmind.world.structure.MatriarchCitadelPiece.selectWfcFloorState(
                                com.alex.mycelialmind.world.WfcCavernLayout.Tile.MYCELIUM_BORDER_N,
                                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                                com.alex.mycelialmind.hive.HiveDoctrine.DORMANT,
                                deepslate,
                                stone,
                                mycelium,
                                amber,
                                vent)
                        .is(ModBlocks.MYCELIAL_STONE.get()),
                "Directional border tile must map to stone.");
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "worldgen_engram_templates")
    public static void engramTemplatesAndCrossDimensionalEpigeneticParityWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var sanctuaryTemplate = level.getStructureManager()
                .get(ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "hive_sanctum/engram_sanctuary"));
        helper.assertTrue(
                sanctuaryTemplate.isPresent()
                        && sanctuaryTemplate.get().getSize().getX() == 11
                        && sanctuaryTemplate.get().getSize().getZ() == 11,
                "hive_sanctum/engram_sanctuary.nbt must load with 11x11x11 footprint.");

        var vaultTemplate = level.getStructureManager()
                .get(ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "twisted_reflection/engram_vault"));
        helper.assertTrue(
                vaultTemplate.isPresent()
                        && vaultTemplate.get().getSize().getX() == 11
                        && vaultTemplate.get().getSize().getZ() == 11,
                "twisted_reflection/engram_vault.nbt must load with 11x11x11 footprint.");

        helper.assertTrue(
                com.alex.mycelialmind.world.structure.TwistedCitadelPiece.selectWestWingTemplate(
                                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion
                                        .BUNKER_VAULT,
                                com.alex.mycelialmind.hive.HiveDoctrine.DORMANT)
                        .equals(com.alex.mycelialmind.world.structure.TwistedCitadelPiece.ENGRAM_VAULT_TEMPLATE),
                "BUNKER_VAULT must select ENGRAM_VAULT_TEMPLATE for West wing.");
        helper.assertTrue(
                com.alex.mycelialmind.world.structure.TwistedCitadelPiece.selectWestWingTemplate(
                                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion
                                        .HALL_GALLERY,
                                com.alex.mycelialmind.hive.HiveDoctrine.FORAGING)
                        .equals(com.alex.mycelialmind.world.structure.TwistedCitadelPiece.ENGRAM_VAULT_TEMPLATE),
                "HALL_GALLERY must select ENGRAM_VAULT_TEMPLATE for West wing.");
        helper.assertTrue(
                com.alex.mycelialmind.world.structure.TwistedCitadelPiece.selectWestWingTemplate(
                                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion
                                        .TOWER_SPIRE,
                                com.alex.mycelialmind.hive.HiveDoctrine.SIEGE_ASSAULT)
                        .equals(com.alex.mycelialmind.world.structure.TwistedCitadelPiece.ENGRAM_VAULT_TEMPLATE),
                "SIEGE_ASSAULT must select ENGRAM_VAULT_TEMPLATE for West wing.");
        helper.assertTrue(
                com.alex.mycelialmind.world.structure.TwistedCitadelPiece.selectWestWingTemplate(
                                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion
                                        .TOWER_SPIRE,
                                com.alex.mycelialmind.hive.HiveDoctrine.RECOVERY)
                        .equals(com.alex.mycelialmind.world.structure.TwistedCitadelPiece.ENGRAM_VAULT_TEMPLATE),
                "RECOVERY must select ENGRAM_VAULT_TEMPLATE for West wing.");
        helper.assertTrue(
                com.alex.mycelialmind.world.structure.TwistedCitadelPiece.selectWestWingTemplate(
                                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion
                                        .TOWER_SPIRE,
                                com.alex.mycelialmind.hive.HiveDoctrine.DORMANT)
                        .equals(com.alex.mycelialmind.world.structure.TwistedCitadelPiece.SPIRE_TEMPLATE),
                "TOWER_SPIRE + DORMANT must keep SPIRE_TEMPLATE for West wing.");

        var processorRegistry = level.registryAccess().registryOrThrow(Registries.PROCESSOR_LIST);
        var netherList =
                processorRegistry.getOrThrow(com.alex.mycelialmind.world.ModWorldgenKeys.NETHER_BREACH_DEGRADE);
        var endList = processorRegistry.getOrThrow(com.alex.mycelialmind.world.ModWorldgenKeys.END_SPIRE_DEGRADE);
        helper.assertTrue(
                netherList.list().stream()
                                .anyMatch(p ->
                                        p instanceof com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor)
                        && netherList.list().stream()
                                .anyMatch(p -> p
                                        instanceof
                                        com.alex.mycelialmind.world.structure.DoctrineFortificationProcessor),
                "NETHER_BREACH_DEGRADE must include both EpigeneticStratum and DoctrineFortification.");
        helper.assertTrue(
                endList.list().stream()
                                .anyMatch(p ->
                                        p instanceof com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor)
                        && endList.list().stream()
                                .anyMatch(p -> p
                                        instanceof
                                        com.alex.mycelialmind.world.structure.DoctrineFortificationProcessor),
                "END_SPIRE_DEGRADE must include both EpigeneticStratum and DoctrineFortification.");
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "worldgen_nether_biome_and_pieces")
    public static void netherBiomeDegradeAndNewNetherEndPiecesWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var obsidianBridge = level.getStructureManager()
                .get(ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "nether_breach/obsidian_bridge"));
        helper.assertTrue(
                obsidianBridge.isPresent()
                        && obsidianBridge.get().getSize().getX() == 7
                        && obsidianBridge.get().getSize().getZ() == 11,
                "nether_breach/obsidian_bridge.nbt must load with 7x9x11 footprint.");

        var chorusIncubator = level.getStructureManager()
                .get(ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "end_spore_spire/chorus_incubator"));
        helper.assertTrue(
                chorusIncubator.isPresent()
                        && chorusIncubator.get().getSize().getX() == 11
                        && chorusIncubator.get().getSize().getZ() == 11,
                "end_spore_spire/chorus_incubator.nbt must load with 11x11x11 footprint.");

        var processorRegistry = level.registryAccess().registryOrThrow(Registries.PROCESSOR_LIST);
        var netherList =
                processorRegistry.getOrThrow(com.alex.mycelialmind.world.ModWorldgenKeys.NETHER_BREACH_DEGRADE);
        helper.assertTrue(
                netherList.list().stream()
                        .anyMatch(
                                p -> p instanceof com.alex.mycelialmind.world.structure.MycelialBiomeDegradeProcessor),
                "NETHER_BREACH_DEGRADE must include MycelialBiomeDegradeProcessor.");
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "worldgen_sinkhole_adaptation")
    public static void sinkholeFeatureSelectsBiomeAndDoctrineBlockStates(GameTestHelper helper) {
        helper.assertTrue(
                com.alex.mycelialmind.world.MycelialSinkholeFeature.selectThroatAccentState(
                                com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.LUSH,
                                com.alex.mycelialmind.hive.HiveDoctrine.DORMANT)
                        .is(Blocks.MOSS_BLOCK),
                "LUSH sinkhole throat must select MOSS_BLOCK.");
        helper.assertTrue(
                com.alex.mycelialmind.world.MycelialSinkholeFeature.selectThroatAccentState(
                                com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.DRIPSTONE,
                                com.alex.mycelialmind.hive.HiveDoctrine.DORMANT)
                        .is(Blocks.DRIPSTONE_BLOCK),
                "DRIPSTONE sinkhole throat must select DRIPSTONE_BLOCK.");
        helper.assertTrue(
                com.alex.mycelialmind.world.MycelialSinkholeFeature.selectThroatAccentState(
                                com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.DEEP_DARK,
                                com.alex.mycelialmind.hive.HiveDoctrine.DORMANT)
                        .is(Blocks.SCULK),
                "DEEP_DARK sinkhole throat must select SCULK.");
        helper.assertTrue(
                com.alex.mycelialmind.world.MycelialSinkholeFeature.selectThroatAccentState(
                                com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.TEMPERATE,
                                com.alex.mycelialmind.hive.HiveDoctrine.SIEGE_ASSAULT)
                        .is(ModBlocks.CHITIN_PILLAR.get()),
                "TEMPERATE + SIEGE_ASSAULT sinkhole throat must select CHITIN_PILLAR.");
        helper.assertTrue(
                com.alex.mycelialmind.world.MycelialSinkholeFeature.selectThroatAccentState(
                                com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.TEMPERATE,
                                com.alex.mycelialmind.hive.HiveDoctrine.RECOVERY)
                        .is(ModBlocks.ROOT_SAP_MOSS.get()),
                "TEMPERATE + RECOVERY sinkhole throat must select ROOT_SAP_MOSS.");

        helper.assertTrue(
                com.alex.mycelialmind.world.MycelialSinkholeFeature.selectCavernFloraState(
                                com.alex.mycelialmind.hive.HiveDoctrine.SIEGE_ASSAULT)
                        .is(ModBlocks.SPORE_VENT.get()),
                "SIEGE_ASSAULT sinkhole cavern flora must select SPORE_VENT.");
        helper.assertTrue(
                com.alex.mycelialmind.world.MycelialSinkholeFeature.selectCavernFloraState(
                                com.alex.mycelialmind.hive.HiveDoctrine.RECOVERY)
                        .is(ModBlocks.ROOT_SAP_MOSS.get()),
                "RECOVERY sinkhole cavern flora must select ROOT_SAP_MOSS.");
        helper.assertTrue(
                com.alex.mycelialmind.world.MycelialSinkholeFeature.selectCavernFloraState(
                                com.alex.mycelialmind.hive.HiveDoctrine.ADAPTIVE_HUNT)
                        .is(ModBlocks.SPORE_BULB.get()),
                "ADAPTIVE_HUNT sinkhole cavern flora must select SPORE_BULB.");
        helper.assertTrue(
                com.alex.mycelialmind.world.MycelialSinkholeFeature.selectCavernFloraState(
                                com.alex.mycelialmind.hive.HiveDoctrine.DORMANT)
                        .is(ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.get()),
                "DORMANT sinkhole cavern flora must select BIOLUMINESCENT_MYCELIAL_CAP.");
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "worldgen_outbreak_adaptation")
    public static void outbreakFeatureSelectsBiomeEpigeneticAndDoctrineBlockStates(GameTestHelper helper) {
        helper.assertTrue(
                MycelialOutbreakFeature.selectOutbreakRimState(
                                com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.LUSH,
                                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode
                                        .CAUTERIZED_SCAR,
                                com.alex.mycelialmind.hive.HiveDoctrine.DORMANT)
                        .is(ModBlocks.CHITIN_PILLAR.get()),
                "CAUTERIZED_SCAR outbreak rim must vitrify into CHITIN_PILLAR.");
        helper.assertTrue(
                MycelialOutbreakFeature.selectOutbreakRimState(
                                com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.TEMPERATE,
                                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode
                                        .HYPER_SATURATED,
                                com.alex.mycelialmind.hive.HiveDoctrine.DORMANT)
                        .is(ModBlocks.LUMINESCENT_AMBER_VEIN.get()),
                "HYPER_SATURATED outbreak rim must select LUMINESCENT_AMBER_VEIN.");
        helper.assertTrue(
                MycelialOutbreakFeature.selectOutbreakRimState(
                                com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.LUSH,
                                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                                com.alex.mycelialmind.hive.HiveDoctrine.DORMANT)
                        .is(Blocks.MOSS_BLOCK),
                "LUSH outbreak rim must select MOSS_BLOCK.");
        helper.assertTrue(
                MycelialOutbreakFeature.selectOutbreakRimState(
                                com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.DEEP_DARK,
                                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                                com.alex.mycelialmind.hive.HiveDoctrine.DORMANT)
                        .is(Blocks.SCULK),
                "DEEP_DARK outbreak rim must select SCULK.");

        helper.assertTrue(
                MycelialOutbreakFeature.selectOutbreakFloraState(
                                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode
                                        .CAUTERIZED_SCAR,
                                com.alex.mycelialmind.hive.HiveDoctrine.SIEGE_ASSAULT,
                                2)
                        .is(ModBlocks.MYCELIAL_ARCH_BRICK.get()),
                "CAUTERIZED_SCAR outbreak flora must vitrify into MYCELIAL_ARCH_BRICK.");
        helper.assertTrue(
                MycelialOutbreakFeature.selectOutbreakFloraState(
                                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode
                                        .HYPER_SATURATED,
                                com.alex.mycelialmind.hive.HiveDoctrine.DORMANT,
                                4)
                        .is(ModBlocks.SPORE_BULB.get()),
                "HYPER_SATURATED outbreak flora must select SPORE_BULB.");
        helper.assertTrue(
                MycelialOutbreakFeature.selectOutbreakFloraState(
                                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                                com.alex.mycelialmind.hive.HiveDoctrine.SIEGE_ASSAULT,
                                4)
                        .is(ModBlocks.SPORE_VENT.get()),
                "SIEGE_ASSAULT outbreak flora must select SPORE_VENT.");
        helper.assertTrue(
                MycelialOutbreakFeature.selectOutbreakFloraState(
                                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                                com.alex.mycelialmind.hive.HiveDoctrine.RECOVERY,
                                2)
                        .is(ModBlocks.ROOT_SAP_MOSS.get()),
                "RECOVERY outbreak flora must select ROOT_SAP_MOSS.");
        helper.succeed();
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "worldgen_outbreak_growth_epigenetics")
    public static void outbreakNaturalGrowthRecordsSporeActivityInChunkEpigenetics(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PurificationZoneTracker.get(level).clearAll();
        BlockPos seed = helper.absolutePos(new BlockPos(4, 2, 4));
        BlockPos source = seed.above();
        level.setBlock(seed, Blocks.STONE.defaultBlockState(), 18);
        level.setBlock(source, ModBlocks.MYCELIAL_NODE.get().defaultBlockState(), 18);
        level.setBlock(source.above(), Blocks.AIR.defaultBlockState(), 18);
        var epi = com.alex.mycelialmind.world.ChunkEpigeneticsData.get(level, seed);
        epi.reset();
        try {
            BlockPos grown = com.alex.mycelialmind.world.OutbreakNaturalGrowth.grow(level, source, level.getRandom());
            helper.assertTrue(grown != null, "Expected OutbreakNaturalGrowth.grow to place creeping_mycelium.");
            helper.assertTrue(
                    level.getBlockState(grown).is(ModBlocks.CREEPING_MYCELIUM.get()),
                    "Placed growth block must be creeping_mycelium.");
            helper.assertTrue(
                    com.alex.mycelialmind.world.ChunkEpigeneticsData.get(level, grown)
                                    .getSporeSaturation()
                            > 0.0F,
                    "OutbreakNaturalGrowth.grow must record spore saturation in ChunkEpigeneticsData.");
        } finally {
            level.setBlock(source, Blocks.AIR.defaultBlockState(), 18);
            level.setBlock(seed, Blocks.STONE.defaultBlockState(), 18);
            epi.reset();
        }
        helper.succeed();
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "worldgen_surface_emergence_epigenetics")
    public static void surfaceOutbreakFissureBlocksCauterizedScarAndSelectsDoctrineMarkers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(
                com.alex.mycelialmind.world.SurfaceOutbreakFissure.selectSurfaceMarkerState(
                                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                                com.alex.mycelialmind.hive.HiveDoctrine.SIEGE_ASSAULT)
                        .is(ModBlocks.SPORE_VENT.get()),
                "SIEGE_ASSAULT surface marker must select SPORE_VENT.");
        helper.assertTrue(
                com.alex.mycelialmind.world.SurfaceOutbreakFissure.selectSurfaceMarkerState(
                                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                                com.alex.mycelialmind.hive.HiveDoctrine.RECOVERY)
                        .is(ModBlocks.ROOT_SAP_MOSS.get()),
                "RECOVERY surface marker must select ROOT_SAP_MOSS.");
        helper.assertTrue(
                com.alex.mycelialmind.world.SurfaceOutbreakFissure.selectSurfaceMarkerState(
                                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                                com.alex.mycelialmind.hive.HiveDoctrine.ADAPTIVE_HUNT)
                        .is(ModBlocks.SPORE_BULB.get()),
                "ADAPTIVE_HUNT surface marker must select SPORE_BULB.");
        helper.assertTrue(
                com.alex.mycelialmind.world.SurfaceOutbreakFissure.selectSurfaceMarkerState(
                                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode
                                        .HYPER_SATURATED,
                                com.alex.mycelialmind.hive.HiveDoctrine.DORMANT)
                        .is(ModBlocks.LUMINESCENT_AMBER_VEIN.get()),
                "HYPER_SATURATED surface marker must select LUMINESCENT_AMBER_VEIN.");

        BlockPos surface = helper.absolutePos(new BlockPos(4, 2, 4));
        var epi = com.alex.mycelialmind.world.ChunkEpigeneticsData.get(level, surface);
        epi.reset();
        epi.recordPurificationTrauma(80.0F, level.getGameTime());
        try {
            boolean generated = com.alex.mycelialmind.world.SurfaceOutbreakFissure.generate(
                    level, surface, level.getRandom(), com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND);
            helper.assertTrue(!generated, "SurfaceOutbreakFissure.generate must be blocked in CAUTERIZED_SCAR chunks.");
        } finally {
            epi.reset();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "worldgen_outbreak_neoforge_api")
    public static void outbreakPreSpawnEventCanCancelGeneration(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(4, 2, 4));
        level.setBlock(origin.below(), Blocks.STONE.defaultBlockState(), 18);
        level.setBlock(origin, Blocks.STONE.defaultBlockState(), 18);
        level.setBlock(origin.above(), Blocks.AIR.defaultBlockState(), 18);
        java.util.concurrent.atomic.AtomicBoolean fired = new java.util.concurrent.atomic.AtomicBoolean(false);
        java.util.function.Consumer<com.alex.mycelialmind.event.MycelialOutbreakEvent.PreSpawn> listener = event -> {
            if (event.getPos().equals(origin)) {
                fired.set(true);
                event.setCanceled(true);
            }
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(listener);
        try {
            boolean placed = com.alex.mycelialmind.world.MycelialOutbreakFeature.generateOutbreakAt(
                    level, origin, level.getRandom());
            helper.assertTrue(fired.get(), "Expected MycelialOutbreakEvent.PreSpawn to fire.");
            helper.assertTrue(!placed, "Cancelling PreSpawn must prevent outbreak generation.");
            helper.assertTrue(
                    level.getBlockState(origin).is(Blocks.STONE),
                    "Cancelled outbreak must leave target block unchanged.");
        } finally {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(listener);
            level.setBlock(origin, Blocks.AIR.defaultBlockState(), 18);
            level.setBlock(origin.below(), Blocks.AIR.defaultBlockState(), 18);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "worldgen_outbreak_neoforge_api")
    public static void outbreakGrowthEventCanCancelNaturalSpread(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos source = helper.absolutePos(new BlockPos(5, 3, 5));
        BlockPos seed = source.below();
        level.setBlock(seed, Blocks.STONE.defaultBlockState(), 18);
        level.setBlock(source, ModBlocks.MYCELIAL_NODE.get().defaultBlockState(), 18);
        level.setBlock(source.above(), Blocks.AIR.defaultBlockState(), 18);
        java.util.concurrent.atomic.AtomicBoolean fired = new java.util.concurrent.atomic.AtomicBoolean(false);
        java.util.function.Consumer<com.alex.mycelialmind.event.MycelialOutbreakEvent.Growth> listener = event -> {
            if (event.getPos().equals(seed)) {
                fired.set(true);
                event.setCanceled(true);
            }
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(listener);
        try {
            BlockPos grown = com.alex.mycelialmind.world.OutbreakNaturalGrowth.grow(level, source, level.getRandom());
            helper.assertTrue(fired.get(), "Expected MycelialOutbreakEvent.Growth to fire.");
            helper.assertTrue(grown == null, "Cancelling Growth must return null.");
            helper.assertTrue(
                    level.getBlockState(seed).is(Blocks.STONE),
                    "Cancelled Growth must leave substrate block unchanged.");
        } finally {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(listener);
            level.setBlock(source, Blocks.AIR.defaultBlockState(), 18);
            level.setBlock(seed, Blocks.AIR.defaultBlockState(), 18);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "worldgen_outbreak_neoforge_api")
    public static void outbreakPostSpawnAndReplaceableSubstrateTagWork(GameTestHelper helper) {
        helper.assertTrue(
                Blocks.STONE.defaultBlockState().is(ModBlocks.OUTBREAK_REPLACEABLE_SUBSTRATES),
                "STONE must be in OUTBREAK_REPLACEABLE_SUBSTRATES.");
        helper.assertTrue(
                ModBlocks.MYCELIAL_STONE.get().defaultBlockState().is(ModBlocks.OUTBREAK_REPLACEABLE_SUBSTRATES),
                "MYCELIAL_STONE must be in OUTBREAK_REPLACEABLE_SUBSTRATES.");
        helper.assertTrue(
                !Blocks.OBSIDIAN.defaultBlockState().is(ModBlocks.OUTBREAK_REPLACEABLE_SUBSTRATES),
                "OBSIDIAN must not be in OUTBREAK_REPLACEABLE_SUBSTRATES.");

        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(6, 2, 6));
        level.setBlock(origin.below(), Blocks.STONE.defaultBlockState(), 18);
        level.setBlock(origin, Blocks.STONE.defaultBlockState(), 18);
        level.setBlock(origin.above(), Blocks.AIR.defaultBlockState(), 18);
        java.util.concurrent.atomic.AtomicBoolean postFired = new java.util.concurrent.atomic.AtomicBoolean(false);
        java.util.function.Consumer<com.alex.mycelialmind.event.MycelialOutbreakEvent.PostSpawn> listener = event -> {
            if (event.getPos().equals(origin) && event.getNodeType() != null) {
                postFired.set(true);
            }
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(listener);
        try {
            boolean placed = com.alex.mycelialmind.world.MycelialOutbreakFeature.generateOutbreakAt(
                    level, origin, level.getRandom());
            helper.assertTrue(placed, "Expected MycelialOutbreakFeature.generateOutbreakAt to succeed.");
            helper.assertTrue(postFired.get(), "Expected MycelialOutbreakEvent.PostSpawn to fire.");
        } finally {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(listener);
            level.setBlock(origin, Blocks.AIR.defaultBlockState(), 18);
            level.setBlock(origin.below(), Blocks.AIR.defaultBlockState(), 18);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "outbreak_edaphic_3d")
    public static void edaphicOutbreakPenetratesSolidSoilWallAndWeathersStone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        tracker.clearAll();
        BlockPos base = helper.absolutePos(new BlockPos(6, 20, 6));
        BlockPos source = base.above();
        fillBlocks(level, base.offset(-2, -1, -2), base.offset(4, 3, 2), Blocks.STONE.defaultBlockState());
        level.setBlock(source, ModBlocks.MYCELIAL_NODE.get().defaultBlockState(), 18);
        level.setBlock(source.above(), Blocks.AIR.defaultBlockState(), 18);
        // Solid buried mud seam connecting source to far pocket without overhead air.
        level.setBlock(base, Blocks.MUD.defaultBlockState(), 18);
        level.setBlock(base.east(1), Blocks.MUD.defaultBlockState(), 18);
        level.setBlock(base.east(2), Blocks.MUD.defaultBlockState(), 18);
        level.setBlock(base.east(3), Blocks.STONE.defaultBlockState(), 18);
        var epi = com.alex.mycelialmind.world.ChunkEpigeneticsData.get(level, base);
        epi.reset();
        var node = level.getBlockEntity(source) instanceof com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity be
                ? be
                : null;
        if (node != null) {
            node.markOutbreakOrigin();
        }
        try {
            var random = net.minecraft.util.RandomSource.create(9091L);
            for (int i = 0; i < 40; i++) {
                com.alex.mycelialmind.world.OutbreakNaturalGrowth.pulse(level, source, node, random);
            }
            helper.assertTrue(
                    level.getBlockState(base.east(2)).is(ModBlocks.CREEPING_MYCELIUM.get())
                            || level.getBlockState(base.east(2)).is(ModBlocks.ROOT_SAP_MOSS.get()),
                    "3D edaphic growth must penetrate a buried solid mud seam.");
            helper.assertTrue(
                    node != null && node.getBiomassCharge() > 0,
                    "Edaphic nutrients harvested from mud must recharge node biomassCharge.");
            helper.assertTrue(
                    node != null && node.getEdaphicFrontierSize() > 0,
                    "Outbreak node must maintain an active O(1) edaphic frontier.");
        } finally {
            tracker.clearAll();
            epi.reset();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "outbreak_edaphic_3d")
    public static void edaphicPropagationBlockedByThermalTrenchAndCauterizedScar(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        tracker.clearAll();
        BlockPos base = helper.absolutePos(new BlockPos(20, 20, 6));
        BlockPos source = base.above();
        fillBlocks(level, base.offset(-3, -1, -2), base.offset(3, 3, 2), Blocks.OBSIDIAN.defaultBlockState());
        level.setBlock(source, ModBlocks.MYCELIAL_NODE.get().defaultBlockState(), 18);
        level.setBlock(source.above(), Blocks.AIR.defaultBlockState(), 18);
        level.setBlock(base, Blocks.MUD.defaultBlockState(), 18);
        level.setBlock(base.west(1), Blocks.SAND.defaultBlockState(), 18);
        level.setBlock(base.west(2), Blocks.MAGMA_BLOCK.defaultBlockState(), 18);
        var epi = com.alex.mycelialmind.world.ChunkEpigeneticsData.get(level, base);
        epi.reset();
        try {
            var random = net.minecraft.util.RandomSource.create(9092L);
            for (int i = 0; i < 20; i++) {
                com.alex.mycelialmind.world.OutbreakNaturalGrowth.pulse(level, source, random);
            }
            helper.assertTrue(
                    level.getBlockState(base.west(1)).is(Blocks.SAND),
                    "Thermal desiccation trench (sand + magma) must stop buried edaphic spread.");
            helper.assertTrue(
                    level.getBlockState(base.north()).is(Blocks.OBSIDIAN),
                    "Impermeable obsidian barrier must block edaphic penetration.");
        } finally {
            tracker.clearAll();
            epi.reset();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "outbreak_edaphic_3d")
    public static void edaphicBreakthroughSproutsExploratoryHyphalVein(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        tracker.clearAll();
        BlockPos base = helper.absolutePos(new BlockPos(34, 20, 6));
        BlockPos source = base.above();
        BlockPos target = base.east(1);
        fillBlocks(level, base.offset(-2, -1, -2), base.offset(3, 4, 2), Blocks.AIR.defaultBlockState());
        fillBlocks(level, base.offset(-2, -1, -2), base.offset(3, -1, 2), Blocks.STONE.defaultBlockState());
        level.setBlock(base, Blocks.MUD.defaultBlockState(), 18);
        level.setBlock(target, Blocks.MUD.defaultBlockState(), 18);
        level.setBlock(target.south(), Blocks.WATER.defaultBlockState(), 18);
        level.setBlock(source, ModBlocks.MYCELIAL_NODE.get().defaultBlockState(), 18);
        var epi = com.alex.mycelialmind.world.ChunkEpigeneticsData.get(level, base);
        epi.reset();
        var node = level.getBlockEntity(source) instanceof com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity be
                ? be
                : null;
        if (node != null) {
            node.markOutbreakOrigin();
        }
        try {
            var random = net.minecraft.util.RandomSource.create(9093L);
            for (int i = 0; i < 16; i++) {
                com.alex.mycelialmind.world.OutbreakNaturalGrowth.pulse(level, source, node, random);
            }
            var strands =
                    com.alex.mycelialmind.hive.HyphalSiegeDirector.getChunkHyphalStrands(level, new ChunkPos(target));
            helper.assertTrue(
                    !strands.isEmpty(),
                    "Dark humid high-nutrient edaphic breakthrough must sprout an exploratory HyphalVeinEntity.");
            helper.assertTrue(strands.size() <= 8, "Exploratory edaphic veins must respect MAX_STRANDS_PER_CHUNK=8.");
        } finally {
            for (var strand :
                    com.alex.mycelialmind.hive.HyphalSiegeDirector.getChunkHyphalStrands(level, new ChunkPos(target))) {
                strand.discard();
            }
            tracker.clearAll();
            epi.reset();
        }
        helper.succeed();
    }
}
