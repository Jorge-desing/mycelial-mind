package com.alex.mycelialmind.test;

import static com.alex.mycelialmind.test.MycelialGameTestSupport.*;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.entity.ApexMatriarchEntity;
import com.alex.mycelialmind.entity.MycelialMob;
import com.alex.mycelialmind.entity.PurifierDroneEntity;
import com.alex.mycelialmind.entity.projectile.NeutralizingSporeProjectile;
import com.alex.mycelialmind.entity.projectile.PurifierGrenadeProjectile;
import com.alex.mycelialmind.hive.AdaptationTrait;
import com.alex.mycelialmind.hive.HiveMindSavedData;
import com.alex.mycelialmind.hive.HiveProgressionTier;
import com.alex.mycelialmind.hive.ProgressionGoalEngine;
import com.alex.mycelialmind.hive.StimulusType;
import com.alex.mycelialmind.item.OvermindCrownItem;
import com.alex.mycelialmind.network.HiveSyncPayload;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModEffects;
import com.alex.mycelialmind.registry.ModEntities;
import com.alex.mycelialmind.registry.ModItems;
import com.alex.mycelialmind.world.DimensionalHomeostasisDirector;
import com.alex.mycelialmind.world.DimensionalHomeostasisEngine;
import com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage;
import com.alex.mycelialmind.world.DimensionalHomeostasisSavedData;
import com.alex.mycelialmind.world.PurificationZoneTracker;
import com.alex.mycelialmind.world.SynapticNodeType;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Automated NeoForge GameTests for Dimensional Homeostasis and Hyphal Route/Verlet Systems.
 */
@PrefixGameTestTemplate(false)
public final class HomeostasisAndHyphalGameTests {
    private HomeostasisAndHyphalGameTests() {}

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "homeostasis")
    public static void homeostasisEscalatesOnPylonExcessAndExplosionAndDecaysWithSymbioticNode(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DimensionalHomeostasisSavedData data = DimensionalHomeostasisSavedData.get(level);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);

        if (DimensionalHomeostasisDirector.isHomeostasisDimension(level)) {
            helper.fail("Overworld GameTest level should not satisfy isHomeostasisDimension.");
            return;
        }

        BlockPos base = homeostasisTestPos(helper, 1, new BlockPos(3, 1, 3));
        int stepX = (base.getX() & 15) <= 7 ? 1 : -1;
        BlockPos pylon1 = base;
        BlockPos pylon2 = base.offset(stepX, 0, 0);
        BlockPos symPos = base.offset(stepX * 2, 0, 0);
        ChunkPos chunk = new ChunkPos(base);
        resetHomeostasisChunks(data, chunk, 0);

        try {
            level.setBlockAndUpdate(pylon1, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
            DimensionalHomeostasisDirector.handleForeignPlacement(level, pylon1, level.getBlockState(pylon1), true);
            double afterOne = data.getStress(chunk);

            level.setBlockAndUpdate(pylon2, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
            DimensionalHomeostasisDirector.handleForeignPlacement(level, pylon2, level.getBlockState(pylon2), true);
            DimensionalHomeostasisDirector.recordExplosionImpact(level, base, 18, 4.0F);
            double escalated = data.getStress(chunk);
            HomeostasisStage stage = data.getStage(chunk);

            level.removeBlock(pylon1, false);
            level.removeBlock(pylon2, false);
            tracker.removePylon(pylon1);
            tracker.removePylon(pylon2);

            level.setBlockAndUpdate(symPos, ModBlocks.SYMBIOTIC_NODE.get().defaultBlockState());
            tracker.addNode(symPos, SynapticNodeType.SYMBIOTIC);
            DimensionalHomeostasisDirector.handleForeignPlacement(level, symPos, level.getBlockState(symPos), true);
            double afterSymPlace = data.getStress(chunk);

            for (int i = 0; i < 12; i++) {
                DimensionalHomeostasisDirector.stepChunkHomeostasis(level, chunk);
            }
            double afterDecay = data.getStress(chunk);

            if (afterOne <= 0.0
                    || escalated < DimensionalHomeostasisEngine.IMMUNE_THRESHOLD
                    || stage != HomeostasisStage.IMMUNE_RESPONSE
                    || afterSymPlace >= escalated
                    || afterDecay >= DimensionalHomeostasisEngine.IMMUNE_THRESHOLD) {
                helper.fail(String.format(
                        "Homeostasis escalation/decay failed: afterOne=%.1f escalated=%.1f stage=%s afterSymPlace=%.1f afterDecay=%.1f",
                        afterOne, escalated, stage, afterSymPlace, afterDecay));
                return;
            }
            helper.succeed();
        } finally {
            level.removeBlock(symPos, false);
            level.removeBlock(pylon2, false);
            level.removeBlock(pylon1, false);
            tracker.removeNode(symPos);
            tracker.removePylon(pylon1);
            tracker.removePylon(pylon2);
            resetHomeostasisChunks(data, chunk, 0);
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "homeostasis")
    public static void homeostasisAcidRainDamagesExposedAndRespectsRoofAndChitinArmor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos exposedPos = homeostasisTestPos(helper, 2, new BlockPos(2, 1, 2));
        BlockPos shelterPos = homeostasisTestPos(helper, 2, new BlockPos(5, 1, 2));
        BlockPos exposedCeiling = exposedPos.above(6);
        BlockPos shelterCeiling = shelterPos.above(6);
        BlockPos roofPos = shelterPos.above(3);

        try {
            for (int dy = 1; dy <= 5; dy++) {
                BlockPos p1 = exposedPos.above(dy);
                if (!level.getBlockState(p1).isAir()) {
                    level.setBlock(p1, Blocks.AIR.defaultBlockState(), 18);
                }
                BlockPos p2 = shelterPos.above(dy);
                if (!level.getBlockState(p2).isAir()) {
                    level.setBlock(p2, Blocks.AIR.defaultBlockState(), 18);
                }
            }
            level.setBlockAndUpdate(
                    exposedCeiling, ModBlocks.MYCELIAL_STONE.get().defaultBlockState());
            level.setBlockAndUpdate(
                    shelterCeiling, ModBlocks.MYCELIAL_STONE.get().defaultBlockState());

            Player ironPlayer = helper.makeMockPlayer(GameType.SURVIVAL);
            ironPlayer.moveTo(exposedPos.getX() + 0.5, exposedPos.getY(), exposedPos.getZ() + 0.5);
            ItemStack ironChest = new ItemStack(Items.IRON_CHESTPLATE);
            ironPlayer.setItemSlot(EquipmentSlot.CHEST, ironChest);
            float hpBeforeIron = ironPlayer.getHealth();
            boolean hitExposed = DimensionalHomeostasisDirector.applyAcidRainPulseToEntity(level, ironPlayer, 85.0);
            float ironDmgTaken = hpBeforeIron - ironPlayer.getHealth();
            int ironWear = ironPlayer.getItemBySlot(EquipmentSlot.CHEST).getDamageValue();
            boolean gotEffects =
                    ironPlayer.hasEffect(ModEffects.MYCELIAL_INFECTION) && ironPlayer.hasEffect(ModEffects.SPORE_ROT);

            Player chitinPlayer = helper.makeMockPlayer(GameType.SURVIVAL);
            chitinPlayer.moveTo(exposedPos.getX() + 0.5, exposedPos.getY(), exposedPos.getZ() + 0.5);
            chitinPlayer.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.CHITIN_HELMET.get()));
            chitinPlayer.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.CHITIN_CHESTPLATE.get()));
            chitinPlayer.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.CHITIN_LEGGINGS.get()));
            chitinPlayer.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.CHITIN_BOOTS.get()));
            float hpBeforeChitin = chitinPlayer.getHealth();
            boolean hitChitin = DimensionalHomeostasisDirector.applyAcidRainPulseToEntity(level, chitinPlayer, 85.0);
            float chitinDmgTaken = hpBeforeChitin - chitinPlayer.getHealth();
            int chitinWear = chitinPlayer.getItemBySlot(EquipmentSlot.CHEST).getDamageValue();
            boolean noSporeRot = !chitinPlayer.hasEffect(ModEffects.SPORE_ROT);

            level.setBlockAndUpdate(
                    roofPos, ModBlocks.REINFORCED_BIO_BARRIER.get().defaultBlockState());
            chitinPlayer.moveTo(shelterPos.getX() + 0.5, shelterPos.getY(), shelterPos.getZ() + 0.5);
            boolean hitUnderShelter =
                    DimensionalHomeostasisDirector.applyAcidRainPulseToEntity(level, chitinPlayer, 85.0);

            if (!hitExposed
                    || ironDmgTaken < 1.5F
                    || ironWear < 1
                    || !gotEffects
                    || !hitChitin
                    || chitinDmgTaken >= ironDmgTaken
                    || chitinWear != 0
                    || !noSporeRot
                    || hitUnderShelter) {
                helper.fail(String.format(
                        "Acid rain check failed: hitExp=%s ironDmg=%.2f wear=%d fx=%s | hitChitin=%s chitinDmg=%.2f cWear=%d noRot=%s | hitRoof=%s",
                        hitExposed,
                        ironDmgTaken,
                        ironWear,
                        gotEffects,
                        hitChitin,
                        chitinDmgTaken,
                        chitinWear,
                        noSporeRot,
                        hitUnderShelter));
                return;
            }
            helper.succeed();
        } finally {
            level.removeBlock(roofPos, false);
            level.removeBlock(exposedCeiling, false);
            level.removeBlock(shelterCeiling, false);
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "homeostasis")
    public static void homeostasisAntibodyCystsEncapsulateForeignAndSmotherPylonSafely(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DimensionalHomeostasisSavedData data = DimensionalHomeostasisSavedData.get(level);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);

        BlockPos base = homeostasisTestPos(helper, 3, new BlockPos(1, 14, 1));
        BlockPos pylonPos = base;
        BlockPos chestPos = base.east(4);
        BlockPos riftPos = base.south(5);
        BlockPos riftNeighborForeign = riftPos.east();
        resetHomeostasisChunks(data, new ChunkPos(base), 1);

        try {
            for (BlockPos p : BlockPos.betweenClosed(base.offset(-2, -2, -2), base.offset(6, 2, 7))) {
                if (!level.getBlockState(p).isAir()) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 18);
                }
            }

            level.setBlockAndUpdate(pylonPos, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
            DimensionalHomeostasisDirector.handleForeignPlacement(level, pylonPos, level.getBlockState(pylonPos), true);

            level.setBlockAndUpdate(chestPos, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
            DimensionalHomeostasisDirector.handleForeignPlacement(level, chestPos, level.getBlockState(chestPos), true);
            if (level.getBlockEntity(chestPos)
                    instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
                chest.setItem(0, new ItemStack(ModItems.SYNAPTIC_CORE.get()));
            }

            level.setBlockAndUpdate(riftPos, ModBlocks.MYCELIAL_RIFT.get().defaultBlockState());
            level.setBlockAndUpdate(
                    riftNeighborForeign, net.minecraft.world.level.block.Blocks.COBBLESTONE.defaultBlockState());
            DimensionalHomeostasisDirector.handleForeignPlacement(
                    level, riftNeighborForeign, level.getBlockState(riftNeighborForeign), true);

            data.setStress(new ChunkPos(pylonPos), 85.0, level.getGameTime());
            data.setStress(new ChunkPos(chestPos), 85.0, level.getGameTime());

            int pylonCysts = DimensionalHomeostasisDirector.tryEncapsulateChunk(level, new ChunkPos(pylonPos), 6, true);
            int chestCysts = DimensionalHomeostasisDirector.tryEncapsulateChunk(level, new ChunkPos(chestPos), 4, true);

            boolean pylonStillIntact = level.getBlockState(pylonPos).is(ModBlocks.PURIFICATION_PYLON.get());
            boolean smothered = tracker.isPylonSmothered(pylonPos) && !tracker.isProtected(pylonPos.north());
            boolean chestIntact = level.getBlockState(chestPos).is(net.minecraft.world.level.block.Blocks.CHEST)
                    && level.getBlockEntity(chestPos)
                            instanceof net.minecraft.world.level.block.entity.ChestBlockEntity cb
                    && cb.getItem(0).is(ModItems.SYNAPTIC_CORE.get());
            boolean riftClear = com.alex.mycelialmind.block.AntibodyCystBlock.countAdjacentCysts(level, riftPos) == 0;

            int removed = 0;
            for (Direction d : Direction.values()) {
                BlockPos adj = pylonPos.relative(d);
                if (level.getBlockState(adj).is(ModBlocks.ANTIBODY_CYST.get())) {
                    level.removeBlock(adj, false);
                    removed++;
                    if (removed >= 3) {
                        break;
                    }
                }
            }
            boolean freed = !tracker.isPylonSmothered(pylonPos) && tracker.isProtected(pylonPos.north());

            if (pylonCysts < 4
                    || chestCysts < 1
                    || !pylonStillIntact
                    || !smothered
                    || !chestIntact
                    || !riftClear
                    || !freed) {
                helper.fail(String.format(
                        "Antibody encapsulation check failed: pylonCysts=%d chestCysts=%d intact=%s smothered=%s chestOk=%s riftClear=%s freed=%s",
                        pylonCysts, chestCysts, pylonStillIntact, smothered, chestIntact, riftClear, freed));
                return;
            }
            helper.succeed();
        } finally {
            for (BlockPos p : BlockPos.betweenClosed(base.offset(-2, -2, -2), base.offset(6, 2, 7))) {
                BlockState st = level.getBlockState(p);
                if (st.is(ModBlocks.ANTIBODY_CYST.get())
                        || st.is(ModBlocks.PURIFICATION_PYLON.get())
                        || st.is(net.minecraft.world.level.block.Blocks.CHEST)
                        || st.is(ModBlocks.MYCELIAL_RIFT.get())
                        || st.is(net.minecraft.world.level.block.Blocks.COBBLESTONE)) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 18);
                }
            }
            tracker.removePylon(pylonPos);
            resetHomeostasisChunks(data, new ChunkPos(base), 1);
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "homeostasis")
    public static void homeostasisBioScannerThermalPulseAndSedationToolsWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DimensionalHomeostasisSavedData data = DimensionalHomeostasisSavedData.get(level);

        BlockPos anchor = homeostasisTestPos(helper, 4, new BlockPos(3, 1, 3));
        ChunkPos chunk = new ChunkPos(anchor);
        resetHomeostasisChunks(data, chunk, 1);

        try {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            player.moveTo(anchor.getX() + 0.5, anchor.getY(), anchor.getZ() + 0.5);
            player.setShiftKeyDown(true);
            ItemStack scanner = new ItemStack(ModItems.BIO_SCANNER.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, scanner);
            scanner.use(level, player, InteractionHand.MAIN_HAND);

            boolean visionActive = player.hasEffect(ModEffects.SYNAPTIC_VISION);
            boolean onCooldown = player.getCooldowns().isOnCooldown(ModItems.BIO_SCANNER.get());

            data.setStress(chunk, 85.0, level.getGameTime());
            DimensionalHomeostasisDirector.sedateArea(
                    level, anchor, 1, DimensionalHomeostasisEngine.SUPPRESSOR_SEDATION, null);
            double afterSuppressor = data.getStress(chunk);
            DimensionalHomeostasisDirector.sedateArea(
                    level, anchor, 1, DimensionalHomeostasisEngine.TRUCE_PHEROMONE_SEDATION, null);
            double afterPheromone = data.getStress(chunk);

            HiveSyncPayload payload = HiveSyncPayload.builder()
                    .threatLevel(33.0)
                    .playerAnchorPos(anchor)
                    .homeostasisStress(82.5)
                    .homeostasisStage(2)
                    .acidRainExposed(true)
                    .smotheredPylonCount(1)
                    .build();
            var buf = new net.minecraft.network.FriendlyByteBuf(Unpooled.buffer());
            HiveSyncPayload.STREAM_CODEC.encode(buf, payload);
            HiveSyncPayload decoded = HiveSyncPayload.STREAM_CODEC.decode(buf);
            buf.release();

            boolean payloadOk = Math.abs(decoded.homeostasisStress() - 82.5) < 0.01
                    && decoded.homeostasisStage() == 2
                    && decoded.acidRainExposed()
                    && decoded.smotheredPylonCount() == 1;

            if (!visionActive || !onCooldown || afterSuppressor > 41.0 || afterPheromone > 15.0 || !payloadOk) {
                helper.fail(String.format(
                        "Thermal pulse / sedation / payload check failed: vision=%s cd=%s afterSup=%.1f afterPher=%.1f payloadOk=%s",
                        visionActive, onCooldown, afterSuppressor, afterPheromone, payloadOk));
                return;
            }
            helper.succeed();
        } finally {
            resetHomeostasisChunks(data, chunk, 1);
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "homeostasis")
    public static void homeostasisV2TraumaSensitizationDiffusionTurretCorrosionAndV12SyncWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DimensionalHomeostasisSavedData data = DimensionalHomeostasisSavedData.get(level);

        BlockPos base = homeostasisTestPos(helper, 5, new BlockPos(2, 14, 2));
        BlockPos stonePos = base;
        BlockPos expTurretPos = base.east(2);
        BlockPos expCeilingPos = expTurretPos.above(4);
        BlockPos shTurretPos = base.east(4);
        BlockPos shRoofPos = shTurretPos.above(2);
        BlockPos shCeilingPos = shTurretPos.above(5);
        BlockPos cystPos = base.south(2);
        ChunkPos mainChunk = new ChunkPos(base);
        ChunkPos neighborChunk = new ChunkPos(mainChunk.x + 1, mainChunk.z);
        BlockPos patrolTargetPos = mainChunk.getMiddleBlockPosition(base.getY() + 8);
        List<MycelialMob> spawnedPatrol = List.of();
        resetHomeostasisChunks(data, mainChunk, 1);

        try {
            Player breaker = helper.makeMockPlayer(GameType.SURVIVAL);
            level.setBlockAndUpdate(stonePos, ModBlocks.MYCELIAL_NODE.get().defaultBlockState());
            DimensionalHomeostasisDirector.handleBlockBreak(level, stonePos, level.getBlockState(stonePos), breaker);
            double traumaStress = data.getStress(mainChunk);

            data.setStress(mainChunk, 88.0, level.getGameTime());
            data.adjustSensitization(mainChunk, 1);
            int sensBefore = data.getSensitization(mainChunk);
            DimensionalHomeostasisDirector.diffuseInflammationToNeighbors(level, data, mainChunk, 88.0);
            double neighborAfter = data.getStress(neighborChunk);

            level.setBlockAndUpdate(
                    expCeilingPos, ModBlocks.MYCELIAL_STONE.get().defaultBlockState());
            level.setBlockAndUpdate(
                    expTurretPos, ModBlocks.PURIFICATION_TURRET.get().defaultBlockState());
            boolean expJammed = DimensionalHomeostasisDirector.applyAcidRainCorrosionToTurret(level, expTurretPos);

            level.setBlockAndUpdate(shCeilingPos, ModBlocks.MYCELIAL_STONE.get().defaultBlockState());
            level.setBlockAndUpdate(
                    shRoofPos, ModBlocks.REINFORCED_BIO_BARRIER.get().defaultBlockState());
            level.setBlockAndUpdate(
                    shTurretPos, ModBlocks.PURIFICATION_TURRET.get().defaultBlockState());
            boolean shJammed = DimensionalHomeostasisDirector.applyAcidRainCorrosionToTurret(level, shTurretPos);

            level.setBlockAndUpdate(cystPos, ModBlocks.ANTIBODY_CYST.get().defaultBlockState());
            BlockState activeState = level.getBlockState(cystPos);
            activeState.getBlock().stepOn(level, cystPos, activeState, breaker);
            boolean slowed = breaker.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
            int activeSignal = activeState.getAnalogOutputSignal(level, cystPos);

            level.setBlockAndUpdate(
                    cystPos, activeState.setValue(com.alex.mycelialmind.block.AntibodyCystBlock.ACTIVE, false));
            int witheredSignal = level.getBlockState(cystPos).getAnalogOutputSignal(level, cystPos);

            level.setBlockAndUpdate(patrolTargetPos, Blocks.DIRT.defaultBlockState());
            data.recordForeignBlock(patrolTargetPos);
            fillPlatform(
                    level,
                    base,
                    -4,
                    4,
                    -4,
                    4,
                    -1,
                    ModBlocks.MYCELIAL_STONE.get().defaultBlockState());
            int patrolCount = DimensionalHomeostasisDirector.trySpawnLeukocytePatrol(level, data, mainChunk, base);
            int cooldownCount = DimensionalHomeostasisDirector.trySpawnLeukocytePatrol(level, data, mainChunk, base);
            spawnedPatrol = level.getEntitiesOfClass(MycelialMob.class, new AABB(base).inflate(16.0D));

            DimensionalHomeostasisDirector.sedateArea(
                    level,
                    base,
                    0,
                    DimensionalHomeostasisEngine.SUPPRESSOR_SEDATION,
                    DimensionalHomeostasisEngine.SUPPRESSOR_SENSITIZATION_REDUCTION,
                    null);
            int sensAfter = data.getSensitization(mainChunk);

            HiveSyncPayload payload = HiveSyncPayload.builder()
                    .threatLevel(40.0)
                    .totalPylons(1)
                    .playerAnchorPos(base)
                    .nearbyPylons(List.of(expTurretPos))
                    .homeostasisStress(88.0)
                    .homeostasisStage(2)
                    .acidRainExposed(true)
                    .smotheredPylonCount(1)
                    .homeostasisSensitization(2)
                    .smotheredPylons(List.of(expTurretPos))
                    .inflamedChunks(
                            List.of(new HiveSyncPayload.InflamedChunkMarker(mainChunk.x, mainChunk.z, 88, 2, 2)))
                    .build();
            var buf = new net.minecraft.network.FriendlyByteBuf(Unpooled.buffer());
            HiveSyncPayload.STREAM_CODEC.encode(buf, payload);
            HiveSyncPayload decoded = HiveSyncPayload.STREAM_CODEC.decode(buf);
            buf.release();

            boolean syncOk = decoded.homeostasisSensitization() == 2
                    && decoded.smotheredPylons().size() == 1
                    && decoded.inflamedChunks().size() == 1
                    && decoded.inflamedChunks().get(0).stressPercent() == 88;

            if (traumaStress < 3.0
                    || sensBefore < 1
                    || sensAfter >= sensBefore
                    || neighborAfter <= 0.0
                    || neighborAfter > 45.01
                    || !expJammed
                    || shJammed
                    || !slowed
                    || activeSignal <= 0
                    || witheredSignal != 0
                    || patrolCount < 1
                    || cooldownCount != 0
                    || !syncOk) {
                helper.fail(String.format(
                        "Homeostasis v2 failed: trauma=%.1f sens=%d->%d nbr=%.1f expJam=%s shJam=%s slow=%s sig=%d/%d patrol=%d/%d sync=%s",
                        traumaStress,
                        sensBefore,
                        sensAfter,
                        neighborAfter,
                        expJammed,
                        shJammed,
                        slowed,
                        activeSignal,
                        witheredSignal,
                        patrolCount,
                        cooldownCount,
                        syncOk));
                return;
            }
            helper.succeed();
        } finally {
            for (MycelialMob mob : spawnedPatrol) {
                if (!mob.isRemoved()) {
                    mob.discard();
                }
            }
            fillPlatform(level, base, -4, 4, -4, 4, -1, Blocks.AIR.defaultBlockState());
            for (BlockPos p :
                    new BlockPos[] {stonePos, expTurretPos, expCeilingPos, shTurretPos, shRoofPos, shCeilingPos, cystPos
                    }) {
                level.removeBlock(p, false);
            }
            level.removeBlock(patrolTargetPos, false);
            resetHomeostasisChunks(data, mainChunk, 1);
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "homeostasis")
    public static void deepMyceliumProgressionSyncMatriarchRemissionAndV13PayloadWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel deep = level.getServer().getLevel(com.alex.mycelialmind.world.ModDimensions.DEEP_MYCELIUM_LEVEL);
        HiveMindSavedData owHive = new HiveMindSavedData();
        HiveMindSavedData deepHive = HiveMindSavedData.get(deep != null ? deep : level);
        DimensionalHomeostasisSavedData deepHomeo = DimensionalHomeostasisSavedData.get(deep != null ? deep : level);
        deepHive.resetAll();

        BlockPos anchor = homeostasisTestPos(helper, 6, new BlockPos(2, 1, 2));
        resetHomeostasisChunks(deepHomeo, new ChunkPos(anchor), 1);
        try {
            long now = level.getGameTime();
            owHive.recordStimulus(StimulusType.FIRE, 110.0, now);
            owHive.addThreatPenalty(65.0);
            owHive.markDeepMyceliumBreached();
            deepHive.syncProgressionFrom(owHive);
            boolean deepSynced = deepHive.isDeepMyceliumBreached()
                    && deepHive.getThreatLevel() >= 55.0
                    && deepHive.getActiveTraits().contains(AdaptationTrait.FIRE_RESISTANT)
                    && deepHive.getHighestProgressionTier().level()
                            >= com.alex.mycelialmind.hive.HiveProgressionTier.ADAPTIVE.level();

            ServerLevel targetLevel = deep != null ? deep : level;
            double scaledBefore = DimensionalHomeostasisDirector.applyProgressionStressScaling(targetLevel, 10.0);
            deepHomeo.setStress(new ChunkPos(anchor), 85.0, targetLevel.getGameTime());
            com.alex.mycelialmind.entity.ApexMatriarchEntity.onMatriarchDefeated(targetLevel, anchor);
            double scaledAfter = DimensionalHomeostasisDirector.applyProgressionStressScaling(targetLevel, 10.0);
            double calmedStress = deepHomeo.getStress(new ChunkPos(anchor));

            HiveSyncPayload payload = HiveSyncPayload.builder()
                    .threatLevel(42.0)
                    .traitMask(1)
                    .playerAnchorPos(anchor)
                    .homeostasisStress(25.0)
                    .homeostasisSensitization(1)
                    .deepMyceliumBreached(true)
                    .matriarchDefeated(true)
                    .matriarchRemissionSecondsRemaining(1200)
                    .build();
            var buf = new net.minecraft.network.FriendlyByteBuf(Unpooled.buffer());
            HiveSyncPayload.STREAM_CODEC.encode(buf, payload);
            HiveSyncPayload decoded = HiveSyncPayload.STREAM_CODEC.decode(buf);
            buf.release();

            boolean payloadOk = decoded.deepMyceliumBreached()
                    && decoded.matriarchDefeated()
                    && decoded.matriarchRemissionSecondsRemaining() == 1200;

            if (!deepSynced
                    || scaledBefore <= 10.0
                    || !deepHive.isMatriarchDefeated()
                    || !deepHive.isMatriarchRemissionActive(targetLevel.getGameTime())
                    || (deep != null && calmedStress >= 85.0)
                    || scaledAfter >= scaledBefore
                    || !payloadOk) {
                helper.fail(String.format(
                        "Dimension progression sync failed: synced=%s scale=%.2f->%.2f calm=%.1f def=%s rem=%s payload=%s",
                        deepSynced,
                        scaledBefore,
                        scaledAfter,
                        calmedStress,
                        deepHive.isMatriarchDefeated(),
                        deepHive.isMatriarchRemissionActive(targetLevel.getGameTime()),
                        payloadOk));
                return;
            }
            helper.succeed();
        } finally {
            deepHive.resetAll();
            resetHomeostasisChunks(deepHomeo, new ChunkPos(anchor), 1);
        }
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "hyphal_route_ambush",
            timeoutTicks = 400)
    public static void hyphalRouteDensitySproutsVeinsTriggersTacticalAmbushAndToolSeveringWorks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, -12, 36, -12, 36);
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        hive.resetAll();
        tracker.clearAll();

        BlockPos pathStart = helper.absolutePos(new BlockPos(3, 10, 3));
        BlockPos pathMid = pathStart.offset(2, 0, 0);
        BlockPos pathBeforeStep = pathStart.offset(3, 0, 0);
        BlockPos pathStep = pathStart.offset(4, 1, 0);
        BlockPos pathEnd = pathStart.offset(5, 1, 0);
        BlockPos safePylonPos = helper.absolutePos(new BlockPos(30, 10, 30));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.BOW));

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, pathStart, 12),
                        "The route and ambush chunks must be entity-ticking before spawning."))
                .thenExecute(() -> {
                    try {
                        hive.resetAll();
                        tracker.clearAll();
                        for (int dx = -1; dx <= 7; dx++) {
                            for (int dy = 3; dy >= 0; dy--) {
                                for (int dz = -2; dz <= 2; dz++) {
                                    BlockPos cleanPos = pathStart.offset(dx, dy, dz);
                                    if (!level.getBlockState(cleanPos).isAir()) {
                                        level.removeBlock(cleanPos, false);
                                    }
                                }
                            }
                        }
                        for (int dx = 0; dx <= 6; dx++) {
                            for (int dz = -1; dz <= 1; dz++) {
                                level.setBlock(pathStart.offset(dx, -1, dz), Blocks.DIRT.defaultBlockState(), 18);
                                if (dx >= 4) {
                                    level.setBlock(pathStart.offset(dx, 0, dz), Blocks.DIRT.defaultBlockState(), 18);
                                }
                            }
                        }
                        level.removeBlock(safePylonPos.above(), false);
                        level.setBlockAndUpdate(safePylonPos.below(), Blocks.STONE.defaultBlockState());
                        level.setBlockAndUpdate(
                                safePylonPos, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
                        tracker.addPylon(safePylonPos);

                        // Walking inside Pylon zone keeps route density at 0
                        player.moveTo(safePylonPos.getX() + 0.5, safePylonPos.getY() + 1.0, safePylonPos.getZ() + 0.5);
                        double protectedDensity =
                                com.alex.mycelialmind.hive.HyphalSiegeDirector.recordPlayerRouteFootstep(level, player);

                        // Repeatedly walking along flat pathStart -> raised 1-block step pathEnd accumulates density
                        // and sprouts HYPHAL_VEIN overlays
                        double maxDensity = 0.0;
                        for (int cycle = 0; cycle < 26; cycle++) {
                            for (BlockPos stop :
                                    new BlockPos[] {pathStart, pathMid, pathBeforeStep, pathStep, pathEnd}) {
                                player.moveTo(stop.getX() + 0.5, stop.getY(), stop.getZ() + 0.5);
                                maxDensity = Math.max(
                                        maxDensity,
                                        com.alex.mycelialmind.hive.HyphalSiegeDirector.recordPlayerRouteFootstep(
                                                level, player));
                            }
                        }
                        ChunkPos routeChunk = new ChunkPos(pathStart);
                        com.alex.mycelialmind.hive.HyphalSiegeDirector.growTrailVeinsNow(level, hive, routeChunk, 12);
                        int sproutedVeins = hive.getActiveVeins(routeChunk).size();
                        var routeStrands = level.getEntitiesOfClass(
                                com.alex.mycelialmind.entity.HyphalVeinEntity.class, new AABB(pathStart).inflate(8.0D));
                        boolean hasVeinOverlay = !routeStrands.isEmpty();
                        boolean underlyingDirtIntact = level.getBlockState(pathStart.below())
                                        .is(Blocks.DIRT)
                                && level.getBlockState(pathBeforeStep.below()).is(Blocks.DIRT)
                                && level.getBlockState(pathStep.below()).is(Blocks.DIRT);
                        boolean climbsStepUp = false;
                        for (var strand : routeStrands) {
                            boolean nearLow = strand.touchesBlockPos(pathBeforeStep, 1.5D)
                                    || strand.touchesBlockPos(pathStart, 1.5D);
                            boolean nearHigh =
                                    strand.touchesBlockPos(pathStep, 1.5D) || strand.touchesBlockPos(pathEnd, 1.5D);
                            if (nearLow && nearHigh) {
                                climbsStepUp = true;
                                break;
                            }
                        }
                        var shortRgba =
                                com.alex.mycelialmind.hive.HyphalVerletRope.computeColorAndAlphaForLength(2, 0.5D);
                        var longRgba =
                                com.alex.mycelialmind.hive.HyphalVerletRope.computeColorAndAlphaForLength(24, 12.0D);
                        boolean strengthAndColorScale = shortRgba.a() < longRgba.a()
                                && (shortRgba.r() != longRgba.r() || shortRgba.g() != longRgba.g());

                        // Outside the route network, Overworld remains nearly vanilla and raids defer
                        boolean outsideNetworkVanilla = !com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine
                                        .shouldAllowOverworldNaturalSpawn(0.0, false, false, false, 0.5)
                                && com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine
                                        .shouldDeferOverworldRaidOutsideNetwork(
                                                0.0, false, false, hive.hasDenseHyphalRoutes());

                        // Triggered ambush spawns SynapticMimic mirroring player's Bow (SPORE_MARKSMAN)
                        var mimics = level.getEntitiesOfClass(
                                com.alex.mycelialmind.entity.SynapticMimicEntity.class,
                                new AABB(pathStart).inflate(12.0D));
                        boolean mimicMirroredBow = !mimics.isEmpty()
                                && mimics.get(0).getMimicStance()
                                        == com.alex.mycelialmind.entity.SynapticMimicEntity.MimicStance.SPORE_MARKSMAN;

                        // Severing veins with SymbioticBlade clears overlay cleanly, preserves ground dirt, & lowers
                        // chunk density
                        double densityBeforeSever = hive.getHyphalDensity(routeChunk);
                        int severed = com.alex.mycelialmind.hive.HyphalSiegeDirector.trySeverHyphalVein(
                                level, pathStart, player, new ItemStack(ModItems.SYMBIOTIC_BLADE.get()));
                        double densityAfterSever = hive.getHyphalDensity(routeChunk);
                        boolean dirtIntactAfterSever =
                                level.getBlockState(pathStart.below()).is(Blocks.DIRT);

                        if (protectedDensity != 0.0
                                || maxDensity < 55.0
                                || sproutedVeins <= 0
                                || !hasVeinOverlay
                                || !underlyingDirtIntact
                                || !climbsStepUp
                                || !strengthAndColorScale
                                || !outsideNetworkVanilla
                                || !mimicMirroredBow
                                || severed <= 0
                                || !dirtIntactAfterSever
                                || densityAfterSever >= densityBeforeSever) {
                            helper.fail(String.format(
                                    "Hyphal route check failed: prot=%.1f maxDens=%.1f veins=%d overlay=%s dirt=%s climbUp=%s strength=%s outside=%s mimicBow=%s severed=%d dirtAfter=%s dens=%.1f->%.1f",
                                    protectedDensity,
                                    maxDensity,
                                    sproutedVeins,
                                    hasVeinOverlay,
                                    underlyingDirtIntact,
                                    climbsStepUp,
                                    strengthAndColorScale,
                                    outsideNetworkVanilla,
                                    mimicMirroredBow,
                                    severed,
                                    dirtIntactAfterSever,
                                    densityBeforeSever,
                                    densityAfterSever));
                            return;
                        }
                        helper.succeed();
                    } finally {
                        for (var vein : level.getEntitiesOfClass(
                                com.alex.mycelialmind.entity.HyphalVeinEntity.class,
                                AABB.encapsulatingFullBlocks(pathStart, pathEnd).inflate(3.0D))) {
                            vein.discard();
                        }
                        for (var mob : level.getEntitiesOfClass(
                                com.alex.mycelialmind.entity.MycelialMob.class, new AABB(pathStart).inflate(20.0D))) {
                            mob.discard();
                        }
                        for (var item : level.getEntitiesOfClass(
                                net.minecraft.world.entity.item.ItemEntity.class, new AABB(pathStart).inflate(12.0D))) {
                            item.discard();
                        }
                        for (int dx = -1; dx <= 7; dx++) {
                            for (int dy = 3; dy >= -1; dy--) {
                                for (int dz = -2; dz <= 2; dz++) {
                                    level.removeBlock(pathStart.offset(dx, dy, dz), false);
                                }
                            }
                        }
                        tracker.removePylon(safePylonPos);
                        level.removeBlock(safePylonPos, false);
                        level.removeBlock(safePylonPos.below(), false);
                        hive.resetAll();
                        releaseArenaChunks(level, forcedChunks);
                    }
                });
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "hyphal_route_veins",
            timeoutTicks = 400)
    public static void hyphalEcosystemPurificationAcousticsRemissionAndCodexWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, -4, 24, -10, 14);
        BlockPos base = helper.absolutePos(new BlockPos(2, 30, 2));
        BlockPos v0 = base;
        BlockPos v1 = base.east(6);
        BlockPos v2 = base.east(12);
        BlockPos v3 = base.east(18);
        BlockPos v4 = base.south(6);

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, base.east(9), 10),
                        "Hyphal ecosystem arena chunks must be entity-ticking: "
                                + describeUnreadyEntityChunks(level, base.east(9), 10)))
                .thenExecute(() -> {
                    HiveMindSavedData hive = resetHive(level);
                    PurificationZoneTracker.get(level).clearAll();
                    PurifierDroneEntity drone = null;
                    java.util.List<com.alex.mycelialmind.entity.HyphalVeinEntity> spawnedStrands =
                            new java.util.ArrayList<>();
                    try {
                        for (BlockPos vp : List.of(v0, v1, v2, v3, v4)) {
                            level.setBlockAndUpdate(vp.below(), Blocks.STONE.defaultBlockState());
                            var strand =
                                    new com.alex.mycelialmind.entity.HyphalVeinEntity(level, vp, vp, 4, true, 0.75F);
                            strand.setStrengthFloor(2);
                            level.addFreshEntity(strand);
                            spawnedStrands.add(strand);
                        }
                        var strand0 = spawnedStrands.get(0);
                        var strand1 = spawnedStrands.get(1);
                        var strand2 = spawnedStrands.get(2);
                        var strand3 = spawnedStrands.get(3);
                        ChunkPos c0 = new ChunkPos(v0);
                        hive.setHyphalDensity(c0, 55.0, level.getGameTime());

                        var grenade = new PurifierGrenadeProjectile(ModEntities.PURIFIER_GRENADE.get(), level);
                        grenade.setPos(v0.getX() + 0.5, v0.getY() + 1.25, v0.getZ() + 0.5);
                        grenade.shoot(0.0, -1.0, 0.0, 1.5F, 0.0F);
                        level.addFreshEntity(grenade);
                        for (int t = 0; t < 6 && !grenade.isRemoved(); t++) {
                            grenade.tick();
                        }
                        boolean grenadeOk = strand0.isRemoved() && hive.getHyphalDensity(c0) < 55.0;

                        var spore = new NeutralizingSporeProjectile(ModEntities.NEUTRALIZING_SPORE.get(), level);
                        spore.setPos(v1.getX() + 0.5, v1.getY() + 1.25, v1.getZ() + 0.5);
                        spore.shoot(0.0, -1.0, 0.0, 1.5F, 0.0F);
                        level.addFreshEntity(spore);
                        for (int t = 0; t < 6 && !spore.isRemoved(); t++) {
                            spore.tick();
                        }
                        boolean sporeOk = strand1.isRemoved();

                        int crownCleansed = OvermindCrownItem.cleanseMyceliumRadius(level, v2, 1);
                        boolean crownOk = crownCleansed >= 1 && strand2.isRemoved();

                        drone = ModEntities.PURIFIER_DRONE.get().create(level);
                        boolean droneOk = false;
                        if (drone != null) {
                            drone.moveTo(v3.getX() + 0.5, v3.getY() + 1.0, v3.getZ() + 0.5);
                            droneOk = drone.cleanseMyceliumBeneath(level) && strand3.isRemoved();
                        }

                        var weakVein =
                                new com.alex.mycelialmind.entity.HyphalVeinEntity(level, v4, v4, 3, false, 0.40F);
                        weakVein.setStrengthFloor(1);
                        weakVein.setNutrient(2);
                        var midVein =
                                new com.alex.mycelialmind.entity.HyphalVeinEntity(level, v4, v4, 15, false, 0.40F);
                        midVein.setNutrient(2);
                        var chargedVein =
                                new com.alex.mycelialmind.entity.HyphalVeinEntity(level, v4, v4, 3, true, 0.80F);
                        boolean acousticsOk =
                                !com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.isChargedHyphalVein(weakVein)
                                        && com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.isChargedHyphalVein(
                                                midVein)
                                        && com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.isChargedHyphalVein(
                                                chargedVein);

                        hive.promoteHighestTier(HiveProgressionTier.OVERMIND);
                        hive.addThreatPenalty(85.0);
                        hive.setHyphalDensity(new ChunkPos(v4), 70.0, level.getGameTime());
                        ApexMatriarchEntity.onMatriarchDefeated(level, v4, false);
                        Player runner = helper.makeMockPlayer(GameType.SURVIVAL);
                        runner.moveTo(v4.getX() + 0.5, v4.getY(), v4.getZ() + 0.5);
                        com.alex.mycelialmind.hive.HyphalSiegeDirector.recordPlayerRouteFootstep(level, runner);
                        boolean noAmbushInRemission = level.getEntitiesOfClass(
                                        com.alex.mycelialmind.entity.SynapticMimicEntity.class,
                                        new AABB(v4).inflate(12.0D))
                                .isEmpty();
                        HiveProgressionTier effAct = HiveProgressionTier.resolveEffectiveTier(
                                hive.getThreatLevel(), hive.getHighestTierReached());
                        boolean codexPreservedAct4 = hive.isMatriarchRemissionActive(level.getGameTime())
                                && ProgressionGoalEngine.isCodexGateUnlocked(
                                        "act_4", effAct.actNumber(), false, false, false);

                        if (!grenadeOk
                                || !sporeOk
                                || !crownOk
                                || !droneOk
                                || !acousticsOk
                                || !noAmbushInRemission
                                || !codexPreservedAct4) {
                            helper.fail(String.format(
                                    "Hyphal v2.1 integration failed: grenade=%s spore=%s crown=%s drone=%s acoustics=%s noAmbush=%s codexAct4=%s",
                                    grenadeOk,
                                    sporeOk,
                                    crownOk,
                                    droneOk,
                                    acousticsOk,
                                    noAmbushInRemission,
                                    codexPreservedAct4));
                            return;
                        }
                    } finally {
                        for (var strand : spawnedStrands) {
                            if (!strand.isRemoved()) strand.discard();
                        }
                        if (drone != null && !drone.isRemoved()) {
                            drone.discard();
                        }
                        for (BlockPos vp : List.of(v0, v1, v2, v3, v4)) {
                            level.removeBlock(vp, false);
                            level.removeBlock(vp.below(), false);
                        }
                        PurificationZoneTracker.get(level).clearAll();
                        hive.resetAll();
                        releaseArenaChunks(level, forcedChunks);
                    }
                })
                .thenSucceed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "hyphal_route_veins")
    public static void hyphalDiagonalTrailSproutsRootAndFollowsLiteralPathWithoutLShape(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, -4, 36, -4, 36);
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        hive.resetAll();
        tracker.clearAll();

        BlockPos origin = insetInChunk(helper.absolutePos(new BlockPos(6, 10, 6)), 4);
        BlockPos diagEnd = origin.offset(3, 0, 2);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);

        try {
            for (int dx = -1; dx <= 4; dx++) {
                for (int dz = -1; dz <= 3; dz++) {
                    level.setBlockAndUpdate(origin.offset(dx, -1, dz), Blocks.DIRT.defaultBlockState());
                    level.removeBlock(origin.offset(dx, 0, dz), false);
                }
            }

            // Walk diagonally origin -> diagEnd 10 times so supercover trail reaches root threshold,
            // then continue walking to nourish the newly sprouted strand up to MAX_NUTRIENT.
            for (int pass = 0; pass < 16; pass++) {
                player.moveTo(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
                com.alex.mycelialmind.hive.HyphalSiegeDirector.recordPlayerRouteFootstep(level, player);
                player.moveTo(diagEnd.getX() + 0.5, diagEnd.getY(), diagEnd.getZ() + 0.5);
                com.alex.mycelialmind.hive.HyphalSiegeDirector.recordPlayerRouteFootstep(level, player);
            }
            ChunkPos cp = new ChunkPos(origin);
            com.alex.mycelialmind.hive.HyphalSiegeDirector.sproutRouteVeinsInChunk(level, hive, cp);
            com.alex.mycelialmind.hive.HyphalSiegeDirector.growTrailVeinsNow(level, hive, cp, 12);

            BlockPos step1 = origin.offset(1, 0, 1);
            var diagStrands = level.getEntitiesOfClass(
                    com.alex.mycelialmind.entity.HyphalVeinEntity.class, new AABB(origin).inflate(8.0D));
            boolean rootOk = diagStrands.stream()
                    .anyMatch(s -> s.hasRoot()
                            && s.getNutrient() == com.alex.mycelialmind.hive.HyphalPhysics.MAX_NUTRIENT
                            && s.touchesBlockPos(origin, 1.25D));
            boolean midDiagOk = diagStrands.stream().anyMatch(s -> s.touchesBlockPos(step1, 1.25D));
            boolean endOk = diagStrands.stream().anyMatch(s -> s.touchesBlockPos(diagEnd, 1.25D));
            boolean noLCorner = diagStrands.stream()
                    .noneMatch(s -> s.touchesBlockPos(origin.offset(3, 0, 0), 0.75D)
                            || s.touchesBlockPos(origin.offset(0, 0, 2), 0.75D));

            if (!rootOk || !midDiagOk || !endOk || !noLCorner) {
                helper.fail(String.format(
                        "Diagonal trail check failed: strands=%d root=%s midDiag=%s end=%s noLCorner=%s",
                        diagStrands.size(), rootOk, midDiagOk, endOk, noLCorner));
                return;
            }
            var stretched =
                    new com.alex.mycelialmind.entity.HyphalVeinEntity(level, origin, origin.east(), 3, true, 0.5F);
            stretched.configureStrand(
                    new Vec3[] {
                        Vec3.atCenterOf(origin),
                        Vec3.atCenterOf(origin.offset(0, 5, 0)),
                        Vec3.atCenterOf(origin.east().offset(0, 5, 0))
                    },
                    origin,
                    origin.east(),
                    true,
                    true,
                    true,
                    15,
                    0.5F,
                    1.5D);
            helper.assertTrue(stretched.extendTipTo(origin.east(2)), "A strand may extend along its trail");
            helper.assertTrue(
                    stretched.getRestLength() < 3.0F,
                    "Temporary stretching must not inflate the permanent length when the strand grows");
            helper.assertFalse(
                    stretched.extendTipTo(origin.east()),
                    "A growing strand must not turn back into an already visited anchor");
            helper.assertFalse(
                    stretched.extendTipTo(origin.east(6)),
                    "A growing strand must not jump across multiple trail positions");
            var savedStrand = new net.minecraft.nbt.CompoundTag();
            stretched.saveWithoutId(savedStrand);
            var restoredStrand =
                    new com.alex.mycelialmind.entity.HyphalVeinEntity(level, origin, origin.east(), 3, true, 0.5F);
            restoredStrand.load(savedStrand);
            helper.assertFalse(
                    restoredStrand.extendTipTo(origin.east()),
                    "Visited anchors remain unavailable after the strand is reloaded");
            helper.assertTrue(
                    restoredStrand.extendTipTo(origin.east(3)),
                    "The restored strand can still grow to a new adjacent anchor");
            restoredStrand.severAt(Vec3.atCenterOf(origin.east()), null, ItemStack.EMPTY);
            var cutStrandTag = new net.minecraft.nbt.CompoundTag();
            restoredStrand.saveWithoutId(cutStrandTag);
            helper.assertTrue(
                    java.util.Arrays.stream(cutStrandTag.getLongArray("GrowthAnchors"))
                            .anyMatch(anchor -> anchor == origin.east(3).asLong()),
                    "The rooted half must retain visited anchors after it is cut");
            savedStrand.putInt("TrailIndex", 0);
            savedStrand.putFloat("RestLength", 90.0F);
            var repairedStrand =
                    new com.alex.mycelialmind.entity.HyphalVeinEntity(level, origin, origin.east(), 3, true, 0.5F);
            repairedStrand.load(savedStrand);
            helper.assertTrue(
                    repairedStrand.getRestLength() < 4.0F,
                    "A previously bloated route strand must recover a plausible rest length when loaded");
            savedStrand.putInt("TrailIndex", -1);
            var nonRoute =
                    new com.alex.mycelialmind.entity.HyphalVeinEntity(level, origin, origin.east(), 3, true, 0.5F);
            nonRoute.load(savedStrand);
            helper.assertTrue(
                    nonRoute.getRestLength() == 90.0F, "The legacy repair must not rewrite non-route strands");
            helper.succeed();
        } finally {
            for (var vein : level.getEntitiesOfClass(
                    com.alex.mycelialmind.entity.HyphalVeinEntity.class,
                    AABB.encapsulatingFullBlocks(origin, diagEnd).inflate(3.0D))) {
                vein.discard();
            }
            for (var mob : level.getEntitiesOfClass(
                    com.alex.mycelialmind.entity.MycelialMob.class, new AABB(origin).inflate(20.0D))) {
                mob.discard();
            }
            for (int dx = -1; dx <= 4; dx++) {
                for (int dz = -1; dz <= 3; dz++) {
                    level.removeBlock(origin.offset(dx, 0, dz), false);
                    level.removeBlock(origin.offset(dx, -1, dz), false);
                }
            }
            tracker.clearAll();
            hive.resetAll();
            releaseArenaChunks(level, forcedChunks);
        }
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "hyphal_route_veins",
            timeoutTicks = 260)
    public static void hyphalSeveredDownstreamBranchWithersProgressivelyWithin90Ticks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, 0, 16, 8, 18);
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        hive.resetAll();
        tracker.clearAll();

        BlockPos rootPos = insetInChunk(helper.absolutePos(new BlockPos(5, 10, 12)), 5);
        BlockPos tipPos = rootPos.east(5);
        BlockPos cutPos = rootPos.east(2);
        AABB searchBox = new AABB(rootPos).inflate(8.0D);

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, rootPos.east(2), 2),
                        "Expected entity-ticking chunk around hyphal sever test to be ready."))
                .thenExecute(() -> {
                    for (int dx = -1; dx <= 6; dx++) {
                        level.setBlockAndUpdate(rootPos.offset(dx, -1, 0), Blocks.DIRT.defaultBlockState());
                        level.removeBlock(rootPos.offset(dx, 0, 0), false);
                    }

                    var rootStrand =
                            new com.alex.mycelialmind.entity.HyphalVeinEntity(level, rootPos, tipPos, 10, true, 0.50F);
                    level.addFreshEntity(rootStrand);

                    // Verify precise raycast interaction: aiming away misses with PASS, aiming at cutPos splits with
                    // shears
                    Player cutter = helper.makeMockPlayer(GameType.SURVIVAL);
                    ItemStack shears = new ItemStack(net.minecraft.world.item.Items.SHEARS);
                    cutter.setItemInHand(InteractionHand.MAIN_HAND, shears);
                    cutter.moveTo(cutPos.getX() + 0.5D, cutPos.getY() + 1.5D, cutPos.getZ() + 0.5D, 0.0F, -90.0F);
                    var missResult = rootStrand.interact(cutter, InteractionHand.MAIN_HAND);
                    cutter.moveTo(cutPos.getX() + 0.5D, cutPos.getY() + 0.8D, cutPos.getZ() + 0.5D, 0.0F, 90.0F);
                    var hitResult = rootStrand.interact(cutter, InteractionHand.MAIN_HAND);
                    var severedHalves = level.getEntitiesOfClass(
                            com.alex.mycelialmind.entity.HyphalVeinEntity.class,
                            searchBox,
                            e -> e != rootStrand && !e.hasRoot());
                    if (missResult != net.minecraft.world.InteractionResult.PASS
                            || !hitResult.consumesAction()
                            || severedHalves.isEmpty()
                            || !rootStrand.isAlive()
                            || !rootStrand.hasRoot()) {
                        for (var v : level.getEntitiesOfClass(
                                com.alex.mycelialmind.entity.HyphalVeinEntity.class, searchBox)) {
                            v.discard();
                        }
                        for (int dx = -1; dx <= 6; dx++) {
                            level.removeBlock(rootPos.offset(dx, -1, 0), false);
                        }
                        tracker.clearAll();
                        hive.resetAll();
                        releaseArenaChunks(level, forcedChunks);
                        helper.fail(String.format(
                                "Expected raycast miss=PASS + shears hit split into root + severed half: miss=%s hit=%s halves=%d rootAlive=%s",
                                missResult, hitResult, severedHalves.size(), rootStrand.isAlive()));
                        return;
                    }
                    var severedHalf = severedHalves.get(0);

                    long startTick = helper.getTick();
                    long deadlineTick = startTick + 90L;
                    boolean[] finished = {false};
                    Runnable cleanup = () -> {
                        for (var v : level.getEntitiesOfClass(
                                com.alex.mycelialmind.entity.HyphalVeinEntity.class, searchBox)) {
                            v.discard();
                        }
                        for (var item :
                                level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, searchBox)) {
                            item.discard();
                        }
                        for (int dx = -1; dx <= 6; dx++) {
                            level.removeBlock(rootPos.offset(dx, -1, 0), false);
                        }
                        tracker.clearAll();
                        hive.resetAll();
                        releaseArenaChunks(level, forcedChunks);
                    };
                    helper.onEachTick(() -> {
                        if (finished[0]) {
                            return;
                        }
                        boolean rootAlive = rootStrand.isAlive() && !rootStrand.isRemoved() && rootStrand.hasRoot();
                        boolean downstreamWithered = severedHalf.isRemoved();
                        if (!rootAlive) {
                            finished[0] = true;
                            cleanup.run();
                            helper.fail(
                                    "Severed branch check failed: the rooted half disappeared before its severed half.");
                        } else if (downstreamWithered) {
                            finished[0] = true;
                            cleanup.run();
                            helper.succeed();
                        } else if (helper.getTick() >= deadlineTick) {
                            finished[0] = true;
                            String failure = String.format(
                                    "Severed half did not wither within 90 ticks: elapsed=%d wither=%.2f",
                                    helper.getTick() - startTick, severedHalf.getWitherProgress());
                            cleanup.run();
                            helper.fail(failure);
                        }
                    });
                });
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "hyphal_route_veins",
            timeoutTicks = 240)
    public static void hyphalWallVeinLosesSupportFallsAndDisintegratesOnLanding(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, -4, 16, -4, 16);
        HiveMindSavedData hive = resetHive(level);

        BlockPos veinPos = insetInChunk(helper.absolutePos(new BlockPos(0, 14, 0)), 6);
        BlockPos wallA = veinPos.west();
        BlockPos wallB = veinPos.east(2);
        BlockPos landingFloor = veinPos.below(5);
        AABB dropBounds = new AABB(landingFloor).inflate(4.0D, 8.0D, 4.0D);

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, veinPos, 2),
                        "Expected entity-ticking chunks around falling hyphal vein arena to be ready."))
                .thenExecute(() -> {
                    level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, dropBounds)
                            .forEach(net.minecraft.world.entity.Entity::discard);
                    for (int dx = -1; dx <= 3; dx++) {
                        for (int dy = 1; dy >= -5; dy--) {
                            level.removeBlock(veinPos.offset(dx, dy, 0), false);
                        }
                        level.setBlockAndUpdate(landingFloor.offset(dx, 0, 0), Blocks.STONE.defaultBlockState());
                    }
                    level.setBlockAndUpdate(wallA, Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(wallB, Blocks.STONE.defaultBlockState());

                    var strand = new com.alex.mycelialmind.entity.HyphalVeinEntity(level, wallA, wallB, 7, true, 0.60F);
                    level.addFreshEntity(strand);

                    long fallDeadline = helper.getTick() + 45L;
                    boolean[] sawFreeFall = {false};
                    boolean[] finished = {false};
                    Runnable cleanup = () -> {
                        if (!strand.isRemoved()) strand.discard();
                        level.removeBlock(wallA, false);
                        level.removeBlock(wallB, false);
                        for (int dx = -1; dx <= 3; dx++) {
                            level.removeBlock(landingFloor.offset(dx, 0, 0), false);
                        }
                        level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, dropBounds)
                                .forEach(net.minecraft.world.entity.Entity::discard);
                        hive.resetAll();
                        releaseArenaChunks(level, forcedChunks);
                    };
                    level.removeBlock(wallA, false);
                    level.removeBlock(wallB, false);
                    helper.onEachTick(() -> {
                        if (finished[0]) {
                            return;
                        }
                        if (!strand.isPinStart() && !strand.isPinEnd()) {
                            sawFreeFall[0] = true;
                        }
                        if (sawFreeFall[0] && strand.isRemoved()) {
                            var remainingDrops = level.getEntitiesOfClass(
                                    net.minecraft.world.entity.item.ItemEntity.class, dropBounds);
                            finished[0] = true;
                            cleanup.run();
                            if (!remainingDrops.isEmpty()) {
                                helper.fail(
                                        "Gravity check failed: free-falling hypha should disintegrate without item drops, got "
                                                + remainingDrops.size());
                            } else {
                                helper.succeed();
                            }
                        } else if (helper.getTick() >= fallDeadline) {
                            finished[0] = true;
                            String msg = String.format(
                                    "Unsupported hypha did not fall and disintegrate within 45 ticks: sawFreeFall=%s pinA=%s pinB=%s midY=%.2f",
                                    sawFreeFall[0], strand.isPinStart(), strand.isPinEnd(), strand.getMidpointNode().y);
                            cleanup.run();
                            helper.fail(msg);
                        }
                    });
                });
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "hyphal_route_veins")
    public static void hyphalEntityDragAndMycelialBoostWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, -4, 36, -4, 36);
        BlockPos base = helper.absolutePos(new BlockPos(6, 10, 6));
        BlockPos veinPos = base.above();
        var zombie = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
        var sporeling = ModEntities.SPORELING.get().create(level);
        com.alex.mycelialmind.entity.HyphalVeinEntity strand = null;

        try {
            level.setBlockAndUpdate(base, Blocks.STONE.defaultBlockState());
            strand = new com.alex.mycelialmind.entity.HyphalVeinEntity(level, veinPos, veinPos, 6, true, 0.80F);
            strand.setStrengthFloor(3);
            level.addFreshEntity(strand);

            if (zombie == null || sporeling == null) {
                helper.fail("Failed to create test entities for hyphal drag check.");
                return;
            }
            zombie.setPos(veinPos.getX() + 0.5D, veinPos.getY() + 0.05D, veinPos.getZ() + 0.5D);
            zombie.setDeltaMovement(0.40D, 0.0D, 0.0D);
            strand.interactWithEntity(zombie);
            double zombieSpeedX = zombie.getDeltaMovement().x;

            sporeling.setPos(veinPos.getX() + 0.5D, veinPos.getY() + 0.05D, veinPos.getZ() + 0.5D);
            sporeling.setDeltaMovement(0.20D, 0.0D, 0.0D);
            strand.interactWithEntity(sporeling);
            double sporelingSpeedX = sporeling.getDeltaMovement().x;

            Player bootedPlayer = helper.makeMockPlayer(GameType.SURVIVAL);
            bootedPlayer.setItemSlot(
                    net.minecraft.world.entity.EquipmentSlot.FEET, new ItemStack(ModItems.CHITIN_BOOTS.get()));
            bootedPlayer.setPos(veinPos.getX() + 0.5D, veinPos.getY() + 0.05D, veinPos.getZ() + 0.5D);
            bootedPlayer.setDeltaMovement(0.40D, 0.0D, 0.0D);
            strand.interactWithEntity(bootedPlayer);
            double bootedSpeedX = bootedPlayer.getDeltaMovement().x;

            if (zombieSpeedX >= 0.35D || sporelingSpeedX <= 0.205D || bootedSpeedX <= zombieSpeedX) {
                helper.fail(String.format(
                        "Entity drag check failed: zombieX=%.3f sporelingX=%.3f bootedX=%.3f",
                        zombieSpeedX, sporelingSpeedX, bootedSpeedX));
                return;
            }
            helper.succeed();
        } finally {
            if (strand != null && !strand.isRemoved()) strand.discard();
            if (zombie != null) zombie.discard();
            if (sporeling != null) sporeling.discard();
            level.removeBlock(base, false);
            releaseArenaChunks(level, forcedChunks);
        }
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "hyphal_route_veins",
            timeoutTicks = 240)
    public static void hyphalMechanicalWavePropagatesAndAlertsNode(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, 6, 18, 2, 10);
        BlockPos startFloor = helper.absolutePos(new BlockPos(10, 10, 6));
        BlockPos nodePos = startFloor.offset(4, 1, 0);

        final com.alex.mycelialmind.entity.HyphalVeinEntity[] waveStrandRef =
                new com.alex.mycelialmind.entity.HyphalVeinEntity[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, startFloor.offset(2, 1, 0), 4),
                        "Expected entity-ticking chunks around mechanical wave arena to be ready."))
                .thenExecute(() -> {
                    for (int dx = 0; dx <= 4; dx++) {
                        level.setBlockAndUpdate(startFloor.offset(dx, 0, 0), Blocks.STONE.defaultBlockState());
                        level.removeBlock(startFloor.offset(dx, 1, 0), false);
                    }
                    level.setBlockAndUpdate(
                            nodePos, ModBlocks.MYCELIAL_NODE.get().defaultBlockState());
                    var waveStrand = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                            level, startFloor.offset(0, 1, 0), startFloor.offset(3, 1, 0), 5, true, 0.70F);
                    waveStrand.setStrengthFloor(2);
                    level.addFreshEntity(waveStrand);
                    waveStrand.injectWave(0, 0.90F);
                    waveStrandRef[0] = waveStrand;
                })
                .thenWaitUntil(() -> {
                    boolean nodeAlerted = level.getBlockEntity(nodePos)
                                    instanceof com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity node
                            && node.isAlerted();
                    helper.assertTrue(
                            nodeAlerted,
                            "Mechanical wave failed to propagate along HyphalVeinEntity and alert adjacent SynapticNode.");
                })
                .thenExecute(() -> {
                    if (waveStrandRef[0] != null && !waveStrandRef[0].isRemoved()) {
                        waveStrandRef[0].discard();
                    }
                    for (int dx = 0; dx <= 4; dx++) {
                        level.removeBlock(startFloor.offset(dx, 1, 0), false);
                        level.removeBlock(startFloor.offset(dx, 0, 0), false);
                    }
                    releaseArenaChunks(level, forcedChunks);
                    helper.succeed();
                });
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "hyphal_route_veins")
    public static void hyphalPressurizedSeverSpraysSporesAndDebuffs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, -4, 36, -4, 36);
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        BlockPos floorPos = helper.absolutePos(new BlockPos(14, 10, 10));
        BlockPos veinPos = floorPos.above();
        var zombie = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
        com.alex.mycelialmind.entity.HyphalVeinEntity strand = null;

        try {
            level.setBlockAndUpdate(floorPos, Blocks.STONE.defaultBlockState());
            strand = new com.alex.mycelialmind.entity.HyphalVeinEntity(level, veinPos, veinPos, 3, true, 0.85F);
            strand.setStrengthFloor(2);
            level.addFreshEntity(strand);
            if (zombie == null) {
                helper.fail("Failed to spawn Zombie for pressurized spray check.");
                return;
            }
            zombie.setPos(veinPos.getX() + 1.5D, veinPos.getY(), veinPos.getZ() + 0.5D);
            level.addFreshEntity(zombie);

            int severed = com.alex.mycelialmind.hive.HyphalSiegeDirector.trySeverHyphalVein(
                    level, veinPos, null, new ItemStack(ModItems.SYMBIOTIC_BLADE.get()));
            boolean hasSlow = zombie.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
            boolean hasInfection = zombie.hasEffect(ModEffects.MYCELIAL_INFECTION);
            boolean pushed = zombie.getDeltaMovement().lengthSqr() > 0.01D;

            if (severed <= 0 || !hasSlow || !hasInfection || !pushed) {
                helper.fail(String.format(
                        "Pressurized spray failed: severed=%d slow=%s inf=%s pushed=%s",
                        severed, hasSlow, hasInfection, pushed));
                return;
            }
            helper.succeed();
        } finally {
            if (strand != null && !strand.isRemoved()) strand.discard();
            if (zombie != null) zombie.discard();
            level.removeBlock(floorPos, false);
            hive.resetAll();
            releaseArenaChunks(level, forcedChunks);
        }
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "hyphal_verlet_filament",
            timeoutTicks = 240)
    public static void hyphalFilamentEntitySimulatesVerletAndSnapsWhenAnchorBreaks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, -2, 6, -2, 4);
        BlockPos anchorA = helper.absolutePos(new BlockPos(0, 15, 1));
        BlockPos anchorB = anchorA.offset(4, 0, 0);
        final com.alex.mycelialmind.entity.HyphalVeinEntity[] strandRef =
                new com.alex.mycelialmind.entity.HyphalVeinEntity[1];

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, anchorA.offset(2, 0, 0), 2),
                        "Expected entity-ticking chunks around Verlet filament arena."))
                .thenExecute(() -> {
                    for (int dx = 0; dx <= 4; dx++) {
                        for (int dy = -6; dy <= 0; dy++) {
                            level.removeBlock(anchorA.offset(dx, dy, 0), false);
                        }
                        level.setBlockAndUpdate(anchorA.offset(dx, -6, 0), Blocks.STONE.defaultBlockState());
                    }
                    level.setBlockAndUpdate(anchorA, Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(anchorB, Blocks.STONE.defaultBlockState());

                    var strand =
                            new com.alex.mycelialmind.entity.HyphalVeinEntity(level, anchorA, anchorB, 9, true, 0.75F);
                    level.addFreshEntity(strand);
                    strandRef[0] = strand;
                })
                .thenWaitUntil(() -> helper.assertTrue(
                        strandRef[0] != null
                                && !strandRef[0].isRemoved()
                                && strandRef[0].getMidpointNode().y < Vec3.atCenterOf(anchorA).y - 0.15D,
                        "Expected HyphalVeinEntity midpoint to sag under gravity."))
                .thenExecute(() -> level.removeBlock(anchorB, false))
                .thenWaitUntil(() -> helper.assertTrue(
                        strandRef[0] != null
                                && !strandRef[0].isRemoved()
                                && strandRef[0].isPinStart()
                                && !strandRef[0].isPinEnd(),
                        "Expected HyphalVeinEntity to hang from anchorA after anchorB broke."))
                .thenExecute(() -> level.removeBlock(anchorA, false))
                .thenWaitUntil(() -> helper.assertTrue(
                        strandRef[0] != null && strandRef[0].isRemoved(),
                        "Expected HyphalVeinEntity to free-fall and disintegrate after both anchors broke."))
                .thenExecute(() -> {
                    if (strandRef[0] != null && !strandRef[0].isRemoved()) {
                        strandRef[0].discard();
                    }
                    level.removeBlock(anchorA, false);
                    level.removeBlock(anchorB, false);
                    for (int dx = 0; dx <= 4; dx++) {
                        level.removeBlock(anchorA.offset(dx, -6, 0), false);
                    }
                    releaseArenaChunks(level, forcedChunks);
                    helper.succeed();
                });
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "hyphal_verlet_filament",
            timeoutTicks = 240)
    public static void hyphalVoxelShapeSlabWaterCurrentAndLocalizedTensionSnapWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, 8, 22, -4, 12);
        BlockPos slabBase = helper.absolutePos(new BlockPos(12, 10, 2));
        BlockPos waterBase = slabBase.south(5);
        BlockPos snapBase = slabBase.east(5);
        AABB cleanupBox = AABB.encapsulatingFullBlocks(slabBase.offset(-2, -2, -2), slabBase.offset(11, 3, 7));

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, slabBase.east(2), 6),
                        "Expected entity-ticking chunks for VoxelShape/water/snap test."))
                .thenExecute(() -> {
                    for (int dx = -1; dx <= 5; dx++) {
                        level.setBlockAndUpdate(slabBase.offset(dx, 0, 0), Blocks.STONE_SLAB.defaultBlockState());
                        level.removeBlock(slabBase.offset(dx, 1, 0), false);
                    }
                    var slabStrand = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                            level, slabBase.above(), slabBase.offset(4, 1, 0), 7, true, 0.5F);
                    level.addFreshEntity(slabStrand);
                    for (int t = 0; t < 20; t++) {
                        slabStrand.tick();
                    }
                    double slabMidY = slabStrand.getMidpointNode().y;
                    helper.assertTrue(
                            slabMidY >= slabBase.getY() + 0.45D && slabMidY < slabBase.getY() + 0.90D,
                            "Expected strand over bottom slab to drape near y+0.5, got " + slabMidY);

                    for (int dx = 0; dx <= 4; dx++) {
                        level.setBlockAndUpdate(waterBase.offset(dx, -1, 0), Blocks.STONE.defaultBlockState());
                        level.setBlockAndUpdate(waterBase.offset(dx, 0, -1), Blocks.STONE.defaultBlockState());
                        level.setBlockAndUpdate(waterBase.offset(dx, 0, 1), Blocks.STONE.defaultBlockState());
                        level.removeBlock(waterBase.offset(dx, 0, 0), false);
                    }
                    level.setBlockAndUpdate(waterBase.offset(-1, 0, 0), Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(waterBase.offset(5, 0, 0), Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(waterBase.offset(0, 0, 0), Blocks.WATER.defaultBlockState());
                    for (int dx = 1; dx <= 4; dx++) {
                        level.setBlockAndUpdate(
                                waterBase.offset(dx, 0, 0),
                                Blocks.WATER
                                        .defaultBlockState()
                                        .setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, dx));
                    }
                    var waterStrand = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                            level, waterBase.offset(1, 0, 0), waterBase.offset(4, 0, 0), 6, true, 0.5F);
                    level.addFreshEntity(waterStrand);
                    double initialWaterMidX = waterStrand.getMidpointNode().x;
                    for (int t = 0; t < 20; t++) {
                        waterStrand.tick();
                    }
                    helper.assertTrue(
                            waterStrand.getMidpointNode().x > initialWaterMidX + 0.03D,
                            "Expected water current flowing +X to drift submerged strand midpoint");

                    // Overstretched rooted strand (>= 4 nodes) should split locally into rooted + unrooted halves
                    level.setBlockAndUpdate(snapBase, Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(snapBase.east(4), Blocks.STONE.defaultBlockState());
                    var snapStrand = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                            level, snapBase, snapBase.east(4), 6, true, 0.65F);
                    snapStrand.configureStrand(
                            com.alex.mycelialmind.hive.HyphalVerletRope.initLine(
                                    Vec3.atCenterOf(snapBase), Vec3.atCenterOf(snapBase.east(4)), 6),
                            snapBase,
                            snapBase.east(4),
                            true,
                            true,
                            true,
                            15,
                            0.65F,
                            1.8D);
                    level.addFreshEntity(snapStrand);
                    snapStrand.tick();
                    var severed = level.getEntitiesOfClass(
                            com.alex.mycelialmind.entity.HyphalVeinEntity.class,
                            cleanupBox,
                            e -> e != snapStrand && !e.hasRoot());
                    helper.assertTrue(
                            !snapStrand.isRemoved() && snapStrand.hasRoot() && !severed.isEmpty(),
                            "Expected overstretched rooted strand to split locally into rooted + unrooted halves");

                    for (var v :
                            level.getEntitiesOfClass(com.alex.mycelialmind.entity.HyphalVeinEntity.class, cleanupBox)) {
                        v.discard();
                    }
                    for (var item :
                            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, cleanupBox)) {
                        item.discard();
                    }
                    for (int dx = -1; dx <= 5; dx++) {
                        level.removeBlock(slabBase.offset(dx, 0, 0), false);
                        level.removeBlock(waterBase.offset(dx, -1, 0), false);
                        level.removeBlock(waterBase.offset(dx, 0, -1), false);
                        level.removeBlock(waterBase.offset(dx, 0, 1), false);
                        level.removeBlock(waterBase.offset(dx, 0, 0), false);
                    }
                    level.removeBlock(snapBase, false);
                    level.removeBlock(snapBase.east(4), false);
                    releaseArenaChunks(level, forcedChunks);
                    helper.succeed();
                });
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "hyphal_verlet_filament",
            timeoutTicks = 240)
    public static void hyphalRootedLooseTipThigmotropicReanchorsOutsideProtectedZone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, 24, 38, -4, 12);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        BlockPos freeBase = helper.absolutePos(new BlockPos(28, 10, 2));
        BlockPos protectedBase = freeBase.south(6);
        BlockPos pylonPos = protectedBase.east(4);

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, freeBase.east(2), 6),
                        "Expected entity-ticking chunks for thigmotropic re-anchoring test."))
                .thenExecute(() -> {
                    for (int dx = -1; dx <= 5; dx++) {
                        level.setBlockAndUpdate(freeBase.offset(dx, 0, 0), Blocks.STONE.defaultBlockState());
                        level.removeBlock(freeBase.offset(dx, 1, 0), false);
                        level.setBlockAndUpdate(protectedBase.offset(dx, 0, 0), Blocks.STONE.defaultBlockState());
                        level.removeBlock(protectedBase.offset(dx, 1, 0), false);
                    }
                    var freeStrand = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                            level, freeBase.above(), freeBase.offset(3, 1, 0), 6, true, 0.70F);
                    freeStrand.setPinEnd(false);
                    level.addFreshEntity(freeStrand);
                    for (int t = 0; t < 45; t++) {
                        freeStrand.tick();
                    }
                    boolean freeReanchored = freeStrand.isPinEnd();
                    freeStrand.discard();

                    level.setBlockAndUpdate(
                            pylonPos, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
                    tracker.addPylon(pylonPos);

                    var protStrand = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                            level, protectedBase.above(), protectedBase.offset(3, 1, 0), 6, true, 0.70F);
                    protStrand.setPinEnd(false);
                    level.addFreshEntity(protStrand);

                    for (int t = 0; t < 45; t++) {
                        protStrand.tick();
                    }

                    boolean protBlocked = !protStrand.isPinEnd();
                    protStrand.discard();
                    tracker.removePylon(pylonPos);
                    level.removeBlock(pylonPos, false);
                    for (int dx = -1; dx <= 5; dx++) {
                        level.removeBlock(freeBase.offset(dx, 0, 0), false);
                        level.removeBlock(protectedBase.offset(dx, 0, 0), false);
                    }
                    releaseArenaChunks(level, forcedChunks);

                    helper.assertTrue(freeReanchored, "Expected rooted loose tip on solid floor to re-anchor");
                    helper.assertTrue(
                            protBlocked, "Expected PurificationPylon zone to block thigmotropic re-anchoring");
                    helper.succeed();
                });
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "hyphal_verlet_filament",
            timeoutTicks = 240)
    public static void hyphalAnastomosisLoopSurvivesSingleCutWhileOrphanBranchWithers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, -4, 14, 8, 26);
        BlockPos base = helper.absolutePos(new BlockPos(2, 10, 14));
        BlockPos trunkAStart = base;
        BlockPos trunkAEnd = base.east(3);
        BlockPos orphanEnd = base.north(2);
        BlockPos loopNodePos = base.south(3).east(3);
        AABB cleanupBox = new AABB(base).inflate(10.0D, 6.0D, 10.0D);

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, base.east(1), 5),
                        "Expected entity-ticking chunks for anastomosis vascular test."))
                .thenExecute(() -> {
                    for (int dx = -1; dx <= 5; dx++) {
                        for (int dz = -3; dz <= 4; dz++) {
                            level.setBlockAndUpdate(base.offset(dx, -1, dz), Blocks.STONE.defaultBlockState());
                            level.removeBlock(base.offset(dx, 0, dz), false);
                        }
                    }
                    level.setBlockAndUpdate(trunkAStart, Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(trunkAEnd, Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(orphanEnd, Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(
                            loopNodePos, ModBlocks.MYCELIAL_NODE.get().defaultBlockState());

                    var trunkA = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                            level, trunkAStart, trunkAEnd, 5, true, 0.70F);
                    level.addFreshEntity(trunkA);

                    var orphanBranch = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                            level, trunkAStart, orphanEnd, 4, true, 0.65F);
                    orphanBranch.setSecondaryBranch(true);
                    level.addFreshEntity(orphanBranch);

                    var loopBranch = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                            level, trunkAEnd, loopNodePos, 5, true, 0.75F);
                    loopBranch.setSecondaryBranch(true);
                    level.addFreshEntity(loopBranch);
                    com.alex.mycelialmind.hive.HyphalVascularNetwork.tryAnastomoseTip(level, loopBranch);

                    // Sever trunkA completely (3-node/small sever disintegrates trunkA and reconciles BFS)
                    trunkA.disintegrateWithSpores();

                    boolean orphanDisconnected = !orphanBranch.hasRoot() && orphanBranch.getNutrient() == 0;
                    boolean loopSurvived = loopBranch.hasRoot()
                            && loopBranch.getNutrient() > 0
                            && loopBranch.isAnastomosed()
                            && loopBranch.getMorphology() == com.alex.mycelialmind.hive.HyphalMorphology.ARTERIAL;

                    for (var v :
                            level.getEntitiesOfClass(com.alex.mycelialmind.entity.HyphalVeinEntity.class, cleanupBox)) {
                        v.discard();
                    }
                    for (int dx = -1; dx <= 5; dx++) {
                        for (int dz = -3; dz <= 4; dz++) {
                            level.removeBlock(base.offset(dx, 0, dz), false);
                            level.removeBlock(base.offset(dx, -1, dz), false);
                        }
                    }
                    releaseArenaChunks(level, forcedChunks);

                    helper.assertTrue(
                            orphanDisconnected,
                            "Expected orphan secondary branch to lose root and wither when trunk is severed");
                    helper.assertTrue(
                            loopSurvived,
                            "Expected anastomosed branch connected to MycelialNode to survive as ARTERIAL");
                    helper.succeed();
                });
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "hyphal_verlet_filament",
            timeoutTicks = 240)
    public static void hyphalTendonResistsBareHandCauterizesWithLightOrFireAndAcceptsSymbioticGraft(
            GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, 10, 26, 10, 26);
        BlockPos base = helper.absolutePos(new BlockPos(14, 10, 16));
        BlockPos tendonEnd = base.east(5);
        BlockPos expBase = base.south(4);
        BlockPos graftBase = base.south(8);
        AABB cleanupBox = new AABB(base).inflate(14.0D, 6.0D, 14.0D);

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, base.east(2), 6),
                        "Expected entity-ticking chunks for tendon/cauterize/graft test."))
                .thenExecute(() -> {
                    for (int dx = -1; dx <= 6; dx++) {
                        for (int dz = -1; dz <= 9; dz++) {
                            level.setBlockAndUpdate(base.offset(dx, -1, dz), Blocks.STONE.defaultBlockState());
                            level.removeBlock(base.offset(dx, 0, dz), false);
                        }
                    }
                    level.setBlockAndUpdate(base, Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(tendonEnd, Blocks.STONE.defaultBlockState());

                    // 1. TENDON morphology resists bare-hand hit < 3.0F and vibrates with seismic wave
                    var tendon =
                            new com.alex.mycelialmind.entity.HyphalVeinEntity(level, base, tendonEnd, 8, true, 0.70F);
                    tendon.setStrengthFloor(3);
                    tendon.refreshMorphology(level);
                    level.addFreshEntity(tendon);

                    Player attacker = helper.makeMockPlayer(GameType.SURVIVAL);
                    attacker.moveTo(base.getX() + 2.5D, base.getY() + 1.0D, base.getZ() + 0.5D, 0.0F, 90.0F);
                    tendon.hurt(level.damageSources().playerAttack(attacker), 1.0F);
                    boolean tendonResisted = tendon.isAlive()
                            && !tendon.isRemoved()
                            && tendon.getMorphology() == com.alex.mycelialmind.hive.HyphalMorphology.TENDON
                            && tendon.getWaveAmp() >= 0.50F;

                    // 2. Exploratory strand cauterizes when bright light (>= 13) is placed next to tip
                    var expStrand = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                            level, expBase, expBase.east(2), 4, true, 0.60F);
                    level.addFreshEntity(expStrand);
                    level.setBlockAndUpdate(expBase.east(2).above(), Blocks.GLOWSTONE.defaultBlockState());
                    expStrand.checkThermalAndPhotophobicCauterization(level);
                    boolean cauterizedOk = expStrand.isCauterized()
                            && !com.alex.mycelialmind.hive.HyphalSiegeDirector.growStrandOneStep(level, expStrand);

                    // 3. Symbiotic graft via ROOT_SAP_VIAL dampens waves and boosts ColonySymbiontEntity
                    var graftStrand = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                            level, graftBase, graftBase.east(3), 5, true, 0.70F);
                    level.addFreshEntity(graftStrand);
                    Player grafter = helper.makeMockPlayer(GameType.SURVIVAL);
                    grafter.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.ROOT_SAP_VIAL.get()));
                    grafter.moveTo(
                            graftBase.getX() + 1.5D, graftBase.getY() + 1.0D, graftBase.getZ() + 0.5D, 0.0F, 90.0F);
                    var graftRes = graftStrand.interact(grafter, InteractionHand.MAIN_HAND);
                    graftStrand.injectWave(0, 0.80F);
                    boolean waveDampened = graftStrand.getWaveAmp() < 0.30F;

                    var symbiont = ModEntities.COLONY_SYMBIONT.get().create(level);
                    double symbiontSpeedX = 0.0D;
                    if (symbiont != null) {
                        symbiont.setPos(graftBase.getX() + 1.5D, graftBase.getY() + 0.1D, graftBase.getZ() + 0.5D);
                        symbiont.setDeltaMovement(0.20D, 0.0D, 0.0D);
                        graftStrand.interactWithEntity(symbiont);
                        symbiontSpeedX = symbiont.getDeltaMovement().x;
                        symbiont.discard();
                    }

                    for (var v :
                            level.getEntitiesOfClass(com.alex.mycelialmind.entity.HyphalVeinEntity.class, cleanupBox)) {
                        v.discard();
                    }
                    for (int dx = -1; dx <= 6; dx++) {
                        for (int dz = -1; dz <= 9; dz++) {
                            level.removeBlock(base.offset(dx, 1, dz), false);
                            level.removeBlock(base.offset(dx, 0, dz), false);
                            level.removeBlock(base.offset(dx, -1, dz), false);
                        }
                    }
                    releaseArenaChunks(level, forcedChunks);

                    helper.assertTrue(tendonResisted, "Expected TENDON to resist bare-hand hit < 3.0F and vibrate");
                    helper.assertTrue(cauterizedOk, "Expected bright light to cauterize EXPLORATORY strand");
                    helper.assertTrue(
                            graftRes.consumesAction()
                                    && graftStrand.isSymbioticGraft()
                                    && waveDampened
                                    && symbiontSpeedX > 0.205D,
                            "Expected ROOT_SAP_VIAL graft to dampen waves and boost ColonySymbiontEntity");
                    helper.succeed();
                });
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "hyphal_verlet_filament",
            timeoutTicks = 240)
    public static void hyphalCatenarySpawnSubstepStabilityAndSolverWorkspaceReuseWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, 24, 40, 12, 26);
        BlockPos anchorA = helper.absolutePos(new BlockPos(28, 16, 18));
        BlockPos anchorB = anchorA.east(5);
        AABB cleanupBox = new AABB(anchorA).inflate(10.0D, 8.0D, 10.0D);

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, anchorA.east(2), 5),
                        "Expected entity-ticking chunks for catenary/substep/spline test."))
                .thenExecute(() -> {
                    for (int dx = 0; dx <= 5; dx++) {
                        for (int dy = -6; dy <= 0; dy++) {
                            level.removeBlock(anchorA.offset(dx, dy, 0), false);
                        }
                    }
                    level.setBlockAndUpdate(anchorA, Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(anchorB, Blocks.STONE.defaultBlockState());

                    var strand =
                            new com.alex.mycelialmind.entity.HyphalVeinEntity(level, anchorA, anchorB, 9, true, 0.70F);
                    level.addFreshEntity(strand);

                    double initialMidY = strand.getMidpointNode().y;
                    boolean catenaryStartedSagged = initialMidY < Vec3.atCenterOf(anchorA).y - 0.12D;

                    // Inject high-amplitude wave to engage adaptive 2-substep solver and tick 16 times
                    strand.injectWave(4, 0.90F);
                    for (int t = 0; t < 16; t++) {
                        strand.tick();
                    }

                    Vec3[] phys = strand.getNodePositions();
                    Vec3[] spline1 = strand.resolveVisualSplineNodes(phys, 3);
                    Vec3[] spline2 = strand.resolveVisualSplineNodes(phys, 3);
                    boolean splineCachedAndValid = spline1.length == 25 && spline2.length == 25;
                    boolean remainsIntact =
                            strand.isAlive() && !strand.isRemoved() && Double.isFinite(strand.getTensionRatio());

                    for (var v :
                            level.getEntitiesOfClass(com.alex.mycelialmind.entity.HyphalVeinEntity.class, cleanupBox)) {
                        v.discard();
                    }
                    level.removeBlock(anchorA, false);
                    level.removeBlock(anchorB, false);
                    releaseArenaChunks(level, forcedChunks);

                    helper.assertTrue(catenaryStartedSagged, "Suspended strand must initialize in natural catenary");
                    helper.assertTrue(splineCachedAndValid, "Catmull-Rom tick cache must return 25 subdivided nodes");
                    helper.assertTrue(
                            remainsIntact, "Adaptive substepped Verlet must remain stable after wave impulse");
                    helper.succeed();
                });
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "hyphal_verlet_filament",
            timeoutTicks = 260)
    public static void hyphalDynamicMorphologyHysteresisSnareArterialHealAndCauterizedTendonWork(
            GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, -4, 16, 30, 52);
        BlockPos base = helper.absolutePos(new BlockPos(4, 10, 40));
        BlockPos tendonEnd = base.east(5);
        BlockPos artBase = base.south(4);
        BlockPos expBase = base.south(8);
        AABB cleanupBox = AABB.encapsulatingFullBlocks(base.offset(-2, -2, -2), base.offset(8, 4, 10));

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, base.east(2), 10),
                        "Expected entity-ticking chunks for dynamic morphology gameplay test."))
                .thenExecute(() -> {
                    for (int dx = -2; dx <= 7; dx++) {
                        for (int dz = -2; dz <= 10; dz++) {
                            level.setBlockAndUpdate(base.offset(dx, -1, dz), Blocks.STONE.defaultBlockState());
                            level.removeBlock(base.offset(dx, 0, dz), false);
                            level.removeBlock(base.offset(dx, 1, dz), false);
                        }
                    }
                    for (var drop :
                            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, cleanupBox)) {
                        drop.discard();
                    }

                    // 1. Hysteresis + TENDON sprint snare + cauterized softening
                    level.setBlockAndUpdate(base, Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(tendonEnd, Blocks.STONE.defaultBlockState());
                    var tendon =
                            new com.alex.mycelialmind.entity.HyphalVeinEntity(level, base, tendonEnd, 8, true, 0.70F);
                    tendon.setStrengthFloor(3);
                    level.addFreshEntity(tendon);

                    tendon.refreshMorphology(level, true);
                    boolean heldFirstStep =
                            tendon.getMorphology() == com.alex.mycelialmind.hive.HyphalMorphology.EXPLORATORY;
                    tendon.refreshMorphology(level, true);
                    boolean shiftedSecondStep =
                            tendon.getMorphology() == com.alex.mycelialmind.hive.HyphalMorphology.TENDON;

                    Player runner = helper.makeMockPlayer(GameType.SURVIVAL);
                    runner.setSprinting(true);
                    runner.moveTo(base.getX() + 2.5D, base.getY() + 0.1D, base.getZ() + 0.5D);
                    runner.setDeltaMovement(0.32D, 0.0D, 0.0D);
                    tendon.interactWithEntity(runner);
                    boolean tendonSnared = runner.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN)
                            && tendon.getWaveAmp() >= 0.70F;

                    int nodesBeforeCut = tendon.getNodeCount();
                    runner.setXRot(90.0F);
                    tendon.cauterizeStrand();
                    tendon.hurt(level.damageSources().playerAttack(runner), 1.0F);
                    boolean cauterizedTendonCut =
                            !tendon.isAlive() || tendon.isRemoved() || tendon.getNodeCount() < nodesBeforeCut;
                    for (var v :
                            level.getEntitiesOfClass(com.alex.mycelialmind.entity.HyphalVeinEntity.class, cleanupBox)) {
                        v.discard();
                    }

                    // 2. ARTERIAL peristaltic bolus delivery + live pressurized harvest
                    level.setBlockAndUpdate(
                            artBase, ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState());
                    level.setBlockAndUpdate(artBase.east(3), Blocks.STONE.defaultBlockState());
                    var arterial = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                            level, artBase, artBase.east(3), 6, true, 0.85F);
                    arterial.setStrengthFloor(2);
                    arterial.setAnastomosed(true);
                    arterial.refreshMorphology(level, false);
                    level.addFreshEntity(arterial);

                    var mob = ModEntities.SPORELING.get().create(level);
                    float hpBefore = 0.0F;
                    float hpAfter = 0.0F;
                    if (mob != null) {
                        mob.setNoAi(true);
                        mob.setPos(artBase.getX() + 2.0D, artBase.getY() + 0.1D, artBase.getZ() + 0.5D);
                        mob.setHealth(Math.max(1.0F, mob.getMaxHealth() - 4.0F));
                        hpBefore = mob.getHealth();
                        level.addFreshEntity(mob);
                        for (int t = 1; t <= 45; t++) {
                            arterial.tickCount = t;
                            arterial.tick();
                        }
                        hpAfter = mob.getHealth();
                        mob.discard();
                    }

                    Player harvester = helper.makeMockPlayer(GameType.SURVIVAL);
                    harvester.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
                    arterial.severAt(arterial.getMidpointNode(), harvester, harvester.getMainHandItem());
                    boolean droppedBiomass = !level.getEntitiesOfClass(
                                    net.minecraft.world.entity.item.ItemEntity.class, cleanupBox, e -> e.getItem()
                                            .is(ModItems.MYCELIAL_BIOMASS.get()))
                            .isEmpty();

                    // 3. EXPLORATORY sensory antenna with Chitin Boots counterplay
                    level.setBlockAndUpdate(
                            expBase, ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState());
                    var exploratory = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                            level, expBase, expBase.east(2), 4, true, 0.60F);
                    level.addFreshEntity(exploratory);

                    var stand = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(level);
                    boolean ignoredBoots = false;
                    boolean detectedUnbooted = false;
                    if (stand != null) {
                        stand.setPos(expBase.getX() + 2.5D, expBase.getY() + 0.1D, expBase.getZ() + 0.5D);
                        stand.setItemSlot(
                                net.minecraft.world.entity.EquipmentSlot.FEET,
                                new ItemStack(ModItems.CHITIN_BOOTS.get()));
                        level.addFreshEntity(stand);
                        for (int t = 1; t <= 10; t++) {
                            exploratory.tickCount = t;
                            exploratory.tick();
                        }
                        ignoredBoots = exploratory.getWaveAmp() < 0.1F;

                        stand.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, ItemStack.EMPTY);
                        for (int t = 11; t <= 20; t++) {
                            exploratory.tickCount = t;
                            exploratory.tick();
                            if (exploratory.getWaveAmp() >= 0.45F) {
                                detectedUnbooted = true;
                                break;
                            }
                        }
                        stand.discard();
                    }

                    for (var v :
                            level.getEntitiesOfClass(com.alex.mycelialmind.entity.HyphalVeinEntity.class, cleanupBox)) {
                        v.discard();
                    }
                    for (var drop :
                            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, cleanupBox)) {
                        drop.discard();
                    }
                    for (int dx = -2; dx <= 7; dx++) {
                        for (int dz = -2; dz <= 10; dz++) {
                            level.removeBlock(base.offset(dx, 1, dz), false);
                            level.removeBlock(base.offset(dx, 0, dz), false);
                            level.removeBlock(base.offset(dx, -1, dz), false);
                        }
                    }
                    releaseArenaChunks(level, forcedChunks);

                    helper.assertTrue(heldFirstStep && shiftedSecondStep, "Morphology hysteresis must wait 2 checks");
                    helper.assertTrue(tendonSnared, "TENDON must snare sprinting intruder and trigger alarm wave");
                    helper.assertTrue(cauterizedTendonCut, "Cauterized TENDON must be softened for bare-hand sever");
                    helper.assertTrue(hpAfter > hpBefore, "ARTERIAL bolus cycle must heal nearby MycelialMob");
                    helper.assertTrue(droppedBiomass, "Live pressurized ARTERIAL sever with shears must drop biomass");
                    helper.assertTrue(
                            ignoredBoots && detectedUnbooted,
                            "EXPLORATORY must ignore Chitin Boots and sense unshielded intruder");
                    helper.succeed();
                });
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "hyphal_verlet_filament",
            timeoutTicks = 260)
    public static void hyphalMorphologyNetworkSynergiesPrimedTendonArterialRelayAndDualPurgeWork(
            GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, -4, 16, 48, 70);
        BlockPos base = helper.absolutePos(new BlockPos(4, 10, 58));
        BlockPos artBase = base.south(4);
        BlockPos purgeBase = base.south(8);
        AABB cleanupBox = AABB.encapsulatingFullBlocks(base.offset(-2, -2, -2), base.offset(8, 4, 11));

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, base.east(2), 10),
                        "Expected entity-ticking chunks for morphology network synergy test."))
                .thenExecute(() -> {
                    for (int dx = -2; dx <= 7; dx++) {
                        for (int dz = -2; dz <= 10; dz++) {
                            level.setBlockAndUpdate(base.offset(dx, -1, dz), Blocks.STONE.defaultBlockState());
                            level.removeBlock(base.offset(dx, 0, dz), false);
                            level.removeBlock(base.offset(dx, 1, dz), false);
                        }
                    }

                    // 1. EXPLORATORY detection primes nearby TENDON, which snares with Slowness III and consumes prime
                    level.setBlockAndUpdate(
                            base, ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState());
                    level.setBlockAndUpdate(base.east(4), Blocks.STONE.defaultBlockState());
                    var tendon = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                            level, base, base.east(4), 7, true, 0.70F);
                    tendon.setStrengthFloor(3);
                    tendon.refreshMorphology(level, false);
                    level.addFreshEntity(tendon);

                    var antenna = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                            level, base, base.east(2), 4, true, 0.60F);
                    level.addFreshEntity(antenna);

                    var intruder = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(level);
                    boolean tendonWasPrimed = false;
                    boolean primedSnareApplied = false;
                    boolean primeConsumed = false;
                    if (intruder != null) {
                        intruder.setPos(base.getX() + 2.5D, base.getY() + 0.1D, base.getZ() + 0.5D);
                        level.addFreshEntity(intruder);
                        for (int t = 1; t <= 10; t++) {
                            antenna.tickCount = t;
                            antenna.tick();
                        }
                        tendonWasPrimed = tendon.isTendonPrimed();

                        intruder.setDeltaMovement(0.05D, 0.0D, 0.0D);
                        tendon.interactWithEntity(intruder);
                        var slowness = intruder.getEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
                        primedSnareApplied =
                                slowness != null && slowness.getAmplifier() >= 2 && tendon.getWaveAmp() >= 0.85F;
                        primeConsumed = !tendon.isTendonPrimed();
                        intruder.discard();
                    }

                    // 2. ARTERIAL bolus cycle rehydrates connected EXPLORATORY and grants growth boost
                    level.setBlockAndUpdate(
                            artBase, ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState());
                    level.setBlockAndUpdate(artBase.east(3), Blocks.STONE.defaultBlockState());
                    var artery = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                            level, artBase, artBase.east(3), 6, true, 0.85F);
                    artery.setStrengthFloor(2);
                    artery.setAnastomosed(true);
                    artery.refreshMorphology(level, false);
                    level.addFreshEntity(artery);

                    var sprout = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                            level, artBase.east(3), artBase.east(5), 4, true, 0.35F);
                    sprout.setNutrient(6);
                    level.addFreshEntity(sprout);
                    float turgorBefore = sprout.getTurgor();
                    for (int t = 1; t <= 45; t++) {
                        artery.tickCount = t;
                        artery.tick();
                    }
                    boolean arterialRelayed = sprout.getTurgor() > turgorBefore + 0.05F
                            && sprout.isArterialGrowthBoosted(level.getGameTime());

                    // 3. Dual converging healthy ARTERIAL strands purge cauterization on a non-scarred strand
                    level.setBlockAndUpdate(
                            purgeBase, ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState());
                    level.setBlockAndUpdate(purgeBase.east(3), Blocks.STONE.defaultBlockState());
                    var cauterizedTarget = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                            level, purgeBase, purgeBase.east(3), 5, true, 0.40F);
                    cauterizedTarget.setCauterized(true);
                    level.addFreshEntity(cauterizedTarget);

                    var feederA = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                            level, purgeBase, purgeBase.east(2), 5, true, 0.85F);
                    feederA.setAnastomosed(true);
                    feederA.refreshMorphology(level, false);
                    level.addFreshEntity(feederA);

                    var feederB = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                            level, purgeBase.east(1), purgeBase.east(3), 5, true, 0.85F);
                    feederB.setAnastomosed(true);
                    feederB.refreshMorphology(level, false);
                    level.addFreshEntity(feederB);

                    for (int t = 1; t <= 125; t++) {
                        feederA.tickCount = t;
                        feederA.tick();
                    }
                    boolean dualPurged = !cauterizedTarget.isCauterized();

                    for (var v :
                            level.getEntitiesOfClass(com.alex.mycelialmind.entity.HyphalVeinEntity.class, cleanupBox)) {
                        v.discard();
                    }
                    for (int dx = -2; dx <= 7; dx++) {
                        for (int dz = -2; dz <= 10; dz++) {
                            level.removeBlock(base.offset(dx, 1, dz), false);
                            level.removeBlock(base.offset(dx, 0, dz), false);
                            level.removeBlock(base.offset(dx, -1, dz), false);
                        }
                    }
                    releaseArenaChunks(level, forcedChunks);

                    helper.assertTrue(
                            tendonWasPrimed && primedSnareApplied && primeConsumed,
                            "EXPLORATORY must prime neighbor TENDON, which snares with Slowness III and consumes prime");
                    helper.assertTrue(arterialRelayed, "ARTERIAL bolus must rehydrate and boost connected EXPLORATORY");
                    helper.assertTrue(dualPurged, "Dual converging healthy ARTERIAL strands must purge cauterization");
                    helper.succeed();
                });
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "hyphal_verlet_filament",
            timeoutTicks = 260)
    public static void hyphalSporangialHarvestBurstTendonWhiplashAndNbtPersistenceWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, -4, 16, 66, 88);
        BlockPos base = helper.absolutePos(new BlockPos(4, 10, 76));
        BlockPos whipBase = base.south(4);
        BlockPos nbtBase = base.south(8);
        AABB cleanupBox = AABB.encapsulatingFullBlocks(base.offset(-2, -2, -2), base.offset(8, 4, 11));

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, base.east(2), 10),
                        "Expected entity-ticking chunks for sporangial/whiplash/NBT test."))
                .thenExecute(() -> {
                    for (int dx = -2; dx <= 7; dx++) {
                        for (int dz = -2; dz <= 10; dz++) {
                            level.setBlockAndUpdate(base.offset(dx, -1, dz), Blocks.STONE.defaultBlockState());
                            level.removeBlock(base.offset(dx, 0, dz), false);
                            level.removeBlock(base.offset(dx, 1, dz), false);
                        }
                    }
                    for (var drop :
                            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, cleanupBox)) {
                        drop.discard();
                    }

                    // 1. SPORANGIAL emergence near SPORE_VENT, shear harvest at >=70%, and chemical burst at 100%
                    level.setBlockAndUpdate(base, ModBlocks.SPORE_VENT.get().defaultBlockState());
                    level.setBlockAndUpdate(base.east(3), Blocks.STONE.defaultBlockState());
                    var sporangial = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                            level, base, base.east(3), 6, true, 0.85F);
                    sporangial.setNutrient(15);
                    sporangial.refreshMorphology(level, false);
                    level.addFreshEntity(sporangial);
                    boolean becameSporangial =
                            sporangial.getMorphology() == com.alex.mycelialmind.hive.HyphalMorphology.SPORANGIAL;

                    sporangial.setSporangialCharge(0.75F);
                    Player harvester = helper.makeMockPlayer(GameType.SURVIVAL);
                    harvester.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
                    harvester.moveTo(base.getX() + 1.5D, base.getY() + 1.0D, base.getZ() + 0.5D, 0.0F, 90.0F);
                    var harvestRes = sporangial.interact(harvester, InteractionHand.MAIN_HAND);
                    boolean harvestedSpore = harvestRes.consumesAction()
                            && sporangial.isAlive()
                            && sporangial.getSporangialCharge() < 0.1F
                            && !level.getEntitiesOfClass(
                                            net.minecraft.world.entity.item.ItemEntity.class,
                                            cleanupBox,
                                            e -> e.getItem().is(ModItems.LATENT_SPORE.get()))
                                    .isEmpty();

                    sporangial.setSporangialCharge(1.0F);
                    var victim = net.minecraft.world.entity.EntityType.COW.create(level);
                    boolean burstedDebuffs = false;
                    if (victim != null) {
                        victim.setNoAi(true);
                        victim.setPos(base.getX() + 1.5D, base.getY() + 0.1D, base.getZ() + 0.5D);
                        level.addFreshEntity(victim);
                        for (int t = 1; t <= 10; t++) {
                            sporangial.tickCount = t;
                            sporangial.tick();
                        }
                        burstedDebuffs = victim.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING)
                                && victim.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS)
                                && sporangial.getSporangialCharge() < 0.1F;
                        victim.discard();
                    }

                    // 2. TENDON over-tension snap whiplash damages nearby non-mycelial mob
                    level.setBlockAndUpdate(
                            whipBase, ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState());
                    level.setBlockAndUpdate(whipBase.east(4), Blocks.STONE.defaultBlockState());
                    var whipTendon = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                            level, whipBase, whipBase.east(4), 6, true, 0.70F);
                    whipTendon.configureStrand(
                            com.alex.mycelialmind.hive.HyphalVerletRope.initLine(
                                    Vec3.atCenterOf(whipBase), Vec3.atCenterOf(whipBase.east(4)), 6),
                            whipBase,
                            whipBase.east(4),
                            true,
                            true,
                            true,
                            15,
                            0.70F,
                            1.5D);
                    whipTendon.setStrengthFloor(3);
                    whipTendon.refreshMorphology(level, false);
                    level.addFreshEntity(whipTendon);

                    var whipTarget = net.minecraft.world.entity.EntityType.COW.create(level);
                    boolean whiplashHit = false;
                    if (whipTarget != null) {
                        whipTarget.setNoAi(true);
                        whipTarget.setPos(whipBase.getX() + 2.0D, whipBase.getY() + 0.1D, whipBase.getZ() + 0.5D);
                        float hp0 = whipTarget.getHealth();
                        level.addFreshEntity(whipTarget);
                        whipTendon.tickCount = 1;
                        whipTendon.tick();
                        whiplashHit = whipTarget.getHealth() < hp0;
                        whipTarget.discard();
                    }

                    // 3. NBT round-trip persistence of PrimedTicks, ArterialBoostUntil, and SporangialCharge
                    level.setBlockAndUpdate(nbtBase, ModBlocks.SPORE_VENT.get().defaultBlockState());
                    level.setBlockAndUpdate(nbtBase.east(3), Blocks.STONE.defaultBlockState());
                    var savedVein = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                            level, nbtBase, nbtBase.east(3), 5, true, 0.85F);
                    savedVein.setStrengthFloor(3);
                    savedVein.setMorphology(com.alex.mycelialmind.hive.HyphalMorphology.TENDON);
                    savedVein.primeTendon(55);
                    savedVein.grantArterialGrowthBoost(12345L);
                    savedVein.setSporangialCharge(0.82F);
                    net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                    savedVein.saveWithoutId(tag);

                    var reloaded = ModEntities.HYPHAL_VEIN.get().create(level);
                    boolean nbtRestored = false;
                    if (reloaded != null) {
                        reloaded.load(tag);
                        nbtRestored = reloaded.getPrimedTicks() == 55
                                && reloaded.isArterialGrowthBoosted(12345L)
                                && Math.abs(reloaded.getSporangialCharge() - 0.82F) < 1.0E-4F;
                        reloaded.discard();
                    }

                    for (var v :
                            level.getEntitiesOfClass(com.alex.mycelialmind.entity.HyphalVeinEntity.class, cleanupBox)) {
                        v.discard();
                    }
                    for (var drop :
                            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, cleanupBox)) {
                        drop.discard();
                    }
                    for (int dx = -2; dx <= 7; dx++) {
                        for (int dz = -2; dz <= 10; dz++) {
                            level.removeBlock(base.offset(dx, 1, dz), false);
                            level.removeBlock(base.offset(dx, 0, dz), false);
                            level.removeBlock(base.offset(dx, -1, dz), false);
                        }
                    }
                    releaseArenaChunks(level, forcedChunks);

                    helper.assertTrue(
                            becameSporangial, "Strand near SPORE_VENT with high turgor must become SPORANGIAL");
                    helper.assertTrue(harvestedSpore, "Shearing mature SPORANGIAL sac must yield LATENT_SPORE");
                    helper.assertTrue(burstedDebuffs, "Full SPORANGIAL sac must burst Glowing+Blindness on intruder");
                    helper.assertTrue(whiplashHit, "Over-stretched TENDON snap must inflict whiplash damage");
                    helper.assertTrue(nbtRestored, "NBT round-trip must preserve primed, boost, and sporangial charge");
                    helper.succeed();
                });
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "hyphal_verlet_filament",
            timeoutTicks = 120)
    public static void hyphalVerletV5MorphologyPhysicsAndStrainLimitWorkInWorld(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, -4, 16, 84, 106);
        BlockPos base = helper.absolutePos(new BlockPos(4, 10, 94));
        BlockPos sporangialBase = base.south(4);
        BlockPos whipBase = base.south(8);
        AABB cleanupBox = AABB.encapsulatingFullBlocks(base.offset(-2, -3, -2), base.offset(8, 3, 10));

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, base.east(2), 10),
                        "Expected entity-ticking chunks for Verlet v5 test."))
                .thenExecute(() -> {
                    for (int dx = -2; dx <= 7; dx++) {
                        for (int dz = -2; dz <= 9; dz++) {
                            level.removeBlock(base.offset(dx, 0, dz), false);
                            level.removeBlock(base.offset(dx, -1, dz), false);
                            level.removeBlock(base.offset(dx, -2, dz), false);
                        }
                    }

                    // 1. TENDON vs mature SPORANGIAL suspended catenary sag comparison
                    level.setBlockAndUpdate(
                            base, ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState());
                    level.setBlockAndUpdate(base.east(4), Blocks.STONE.defaultBlockState());
                    var tendon = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                            level, base, base.east(4), 9, true, 0.75F);
                    tendon.configureStrand(
                            com.alex.mycelialmind.hive.HyphalVerletRope.initCatenary(
                                    Vec3.atCenterOf(base), Vec3.atCenterOf(base.east(4)), 9, 4.6D),
                            base,
                            base.east(4),
                            true,
                            true,
                            false,
                            15,
                            0.75F,
                            4.6D);
                    tendon.setMorphology(com.alex.mycelialmind.hive.HyphalMorphology.TENDON);
                    level.addFreshEntity(tendon);

                    level.setBlockAndUpdate(
                            sporangialBase, ModBlocks.SPORE_VENT.get().defaultBlockState());
                    level.setBlockAndUpdate(sporangialBase.east(4), Blocks.STONE.defaultBlockState());
                    var sporangial = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                            level, sporangialBase, sporangialBase.east(4), 9, true, 0.75F);
                    sporangial.configureStrand(
                            com.alex.mycelialmind.hive.HyphalVerletRope.initCatenary(
                                    Vec3.atCenterOf(sporangialBase), Vec3.atCenterOf(sporangialBase.east(4)), 9, 4.6D),
                            sporangialBase,
                            sporangialBase.east(4),
                            true,
                            true,
                            false,
                            15,
                            0.75F,
                            4.6D);
                    sporangial.setMorphology(com.alex.mycelialmind.hive.HyphalMorphology.SPORANGIAL);
                    sporangial.setSporangialCharge(1.0F);
                    level.addFreshEntity(sporangial);

                    // 2. Unpinned EXPLORATORY tip under downward impulse remains strain-bounded
                    level.setBlockAndUpdate(
                            whipBase, ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState());
                    var freeTip = new com.alex.mycelialmind.entity.HyphalVeinEntity(
                            level, whipBase, whipBase.east(3), 7, true, 0.70F);
                    freeTip.configureStrand(
                            com.alex.mycelialmind.hive.HyphalVerletRope.initLine(
                                    Vec3.atCenterOf(whipBase), Vec3.atCenterOf(whipBase.east(3)), 7),
                            whipBase,
                            whipBase.east(3),
                            true,
                            false,
                            false,
                            12,
                            0.70F,
                            3.0D);
                    freeTip.setMorphology(com.alex.mycelialmind.hive.HyphalMorphology.EXPLORATORY);
                    level.addFreshEntity(freeTip);

                    for (int t = 1; t <= 25; t++) {
                        tendon.tickCount = t;
                        tendon.tick();
                        sporangial.tickCount = t;
                        sporangial.tick();
                        freeTip.tickCount = t;
                        freeTip.tick();
                    }

                    double tendonMidY = tendon.getMidpointNode().y;
                    double sporangialMidY = sporangial.getMidpointNode().y;
                    double freeTipSegRest = freeTip.getRestLength() / 6.0D;
                    double freeTipLen =
                            com.alex.mycelialmind.hive.HyphalVerletRope.computeTotalLength(freeTip.getNodePositions());
                    boolean strainBounded = freeTip.isAlive() && freeTipLen <= freeTipSegRest * 6.0D * 1.50D;

                    for (var v :
                            level.getEntitiesOfClass(com.alex.mycelialmind.entity.HyphalVeinEntity.class, cleanupBox)) {
                        v.discard();
                    }
                    for (int dx = -2; dx <= 7; dx++) {
                        for (int dz = -2; dz <= 9; dz++) {
                            level.removeBlock(base.offset(dx, 0, dz), false);
                            level.removeBlock(base.offset(dx, -1, dz), false);
                            level.removeBlock(base.offset(dx, -2, dz), false);
                        }
                    }
                    releaseArenaChunks(level, forcedChunks);

                    helper.assertTrue(
                            sporangialMidY < tendonMidY - 0.02D,
                            String.format(
                                    "Mature SPORANGIAL must sag deeper than TENDON: sporangial=%.3f tendon=%.3f",
                                    sporangialMidY, tendonMidY));
                    helper.assertTrue(
                            strainBounded,
                            String.format(
                                    "Free-tip EXPLORATORY must stay alive and strain-bounded: len=%.3f rest=%.3f",
                                    freeTipLen, freeTip.getRestLength()));
                    helper.succeed();
                });
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "lifecycle_cache_isolation")
    public static void dimensionUnloadPreservesOverworldPlayerThrottleCachesTest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floorPos = helper.absolutePos(new BlockPos(1, 1, 1));
        level.setBlockAndUpdate(floorPos, Blocks.STONE.defaultBlockState());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(floorPos.getX() + 0.5D, floorPos.getY() + 1.0D, floorPos.getZ() + 0.5D);
        try {
            com.alex.mycelialmind.hive.HyphalSiegeDirector.recordPlayerRouteFootstep(level, player);
            helper.assertTrue(
                    com.alex.mycelialmind.hive.HyphalSiegeDirector.hasTrackedPlayer(player.getUUID()),
                    "Player footstep must populate HyphalSiegeDirector route cache.");

            ServerLevel nether = level.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
            if (nether != null) {
                com.alex.mycelialmind.hive.HyphalSiegeDirector.onLevelUnload(
                        new net.neoforged.neoforge.event.level.LevelEvent.Unload(nether));
                com.alex.mycelialmind.hive.HabitTelemetryTracker.onLevelUnload(
                        new net.neoforged.neoforge.event.level.LevelEvent.Unload(nether));
                helper.assertTrue(
                        com.alex.mycelialmind.hive.HyphalSiegeDirector.hasTrackedPlayer(player.getUUID()),
                        "Unloading Nether must not wipe Overworld player route caches.");
            }

            com.alex.mycelialmind.hive.HyphalSiegeDirector.clearPlayer(player.getUUID());
            com.alex.mycelialmind.hive.HabitTelemetryTracker.clearPlayer(player.getUUID());
            helper.assertTrue(
                    !com.alex.mycelialmind.hive.HyphalSiegeDirector.hasTrackedPlayer(player.getUUID()),
                    "clearPlayer must evict player from HyphalSiegeDirector.");
            helper.succeed();
        } finally {
            com.alex.mycelialmind.hive.HyphalSiegeDirector.clearPlayer(player.getUUID());
            com.alex.mycelialmind.hive.HabitTelemetryTracker.clearPlayer(player.getUUID());
            level.removeBlock(floorPos, false);
        }
    }
}
