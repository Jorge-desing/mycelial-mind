package com.alex.mycelialmind.test;

import static com.alex.mycelialmind.test.MycelialGameTestSupport.*;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.block.CreepingMyceliumBlock;
import com.alex.mycelialmind.block.entity.MonumentFocusBlockEntity;
import com.alex.mycelialmind.block.entity.PurificationTurretBlockEntity;
import com.alex.mycelialmind.block.entity.SynapticBenchBlockEntity;
import com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity;
import com.alex.mycelialmind.config.MycelialConfig;
import com.alex.mycelialmind.entity.BurrowerEntity;
import com.alex.mycelialmind.entity.ChitinBruteEntity;
import com.alex.mycelialmind.entity.ColonyWardenEntity;
import com.alex.mycelialmind.entity.LeechParasiteEntity;
import com.alex.mycelialmind.entity.MycelialMob;
import com.alex.mycelialmind.entity.SporelingEntity;
import com.alex.mycelialmind.entity.ai.brain.hive.HiveBrainBridge;
import com.alex.mycelialmind.entity.projectile.AcidSpitProjectile;
import com.alex.mycelialmind.entity.projectile.NeutralizingSporeProjectile;
import com.alex.mycelialmind.entity.projectile.PurifierGrenadeProjectile;
import com.alex.mycelialmind.hive.AdaptationTrait;
import com.alex.mycelialmind.hive.DamageTelemetryTracker;
import com.alex.mycelialmind.hive.HiveMindSavedData;
import com.alex.mycelialmind.hive.HiveProgressionTier;
import com.alex.mycelialmind.hive.ProgressionGoalEngine;
import com.alex.mycelialmind.hive.StimulusType;
import com.alex.mycelialmind.registry.ModAttachments;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModDataComponents;
import com.alex.mycelialmind.registry.ModEffects;
import com.alex.mycelialmind.registry.ModEntities;
import com.alex.mycelialmind.registry.ModItems;
import com.alex.mycelialmind.registry.ModSounds;
import com.alex.mycelialmind.world.PurificationZoneTracker;
import com.alex.mycelialmind.world.SynapticNodeType;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Automated NeoForge GameTests for Sovereign Colony, Dialects, Endgame Integration, and Runtime UX.
 */
@PrefixGameTestTemplate(false)
public final class ColonyAndDialectsGameTests {
    private ColonyAndDialectsGameTests() {}

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "sovereign_nexus_upgrade")
    public static void sovereignNexusUpgradeAndOutpostLinkingTest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel overworld = level.getServer().overworld();
        HiveMindSavedData owHive = HiveMindSavedData.get(overworld);
        var saved = com.alex.mycelialmind.colony.SovereignColonySavedData.get(level);
        CompoundTag owHiveSnapshot = owHive.save(new CompoundTag(), overworld.registryAccess());
        CompoundTag savedSnapshot = saved.save(new CompoundTag(), level.registryAccess());
        BlockPos nexusPos = helper.absolutePos(new BlockPos(4, 2, 4));
        BlockPos outpostPos = helper.absolutePos(new BlockPos(7, 2, 4));
        try {
            owHive.resetAll();
            saved.resetAll();
            helper.assertFalse(
                    com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity.isSovereignUnlocked(level),
                    "Sovereign Nexus must stay locked before Apex Matriarch defeat.");

            owHive.recordMatriarchDefeat(overworld.getGameTime());
            helper.assertTrue(
                    com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity.isSovereignUnlocked(level),
                    "Defeating Apex Matriarch must unlock Sovereign Nexus.");

            level.setBlockAndUpdate(
                    nexusPos,
                    com.alex.mycelialmind.registry.ModBlocks.SOVEREIGN_NEXUS
                            .get()
                            .defaultBlockState());
            level.setBlockAndUpdate(
                    outpostPos,
                    com.alex.mycelialmind.registry.ModBlocks.SYMBIOTIC_NODE
                            .get()
                            .defaultBlockState());
            PurificationZoneTracker.get(level).addNode(outpostPos, SynapticNodeType.SYMBIOTIC);

            var be = level.getBlockEntity(nexusPos);
            helper.assertTrue(
                    be instanceof com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity,
                    "Sovereign Nexus BlockEntity must exist at placed block.");
            var nexusBe = (com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity) be;
            var colony = nexusBe.getOrCreateColony(level);
            colony.setColonyMorale(0.0D);
            saved.setDirty(false);
            com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity.serverTick(
                    level, nexusPos, level.getBlockState(nexusPos), nexusBe);

            helper.assertTrue(
                    colony.getColonyMorale() > 0.0D && saved.isDirty(),
                    "A tick that recalculates morale must mark colony data for saving.");
            helper.assertTrue(
                    colony.getLinkedOutposts().size() == 1,
                    "Sovereign Nexus serverTick must link nearby Symbiotic Node outpost.");
            colony.replaceLinkedOutposts(java.util.List.of());
            colony.setBiomassStored(0);
            colony.setColonyMorale(62.0D);
            saved.setDirty(false);
            for (int tick = 0; tick < 40; tick++) {
                com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity.serverTick(
                        level, nexusPos, level.getBlockState(nexusPos), nexusBe);
            }
            helper.assertTrue(
                    colony.getColonyMorale() == 62.0D
                            && saved.isDirty()
                            && colony.getLinkedOutposts().contains(outpostPos),
                    "A changed outpost link must be saved even if morale stays unchanged.");
            saved.setDirty(false);
            for (int tick = 0; tick < 40; tick++) {
                com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity.serverTick(
                        level, nexusPos, level.getBlockState(nexusPos), nexusBe);
            }
            helper.assertFalse(saved.isDirty(), "An unchanged colony tick must not mark persistent data dirty.");
            helper.assertTrue(
                    colony.getEffectiveRadius() == 32,
                    "Tier 1 colony with 1 linked outpost must have radius 32 (got " + colony.getEffectiveRadius()
                            + ").");

            colony.addBiomass(32);
            colony.addDomainXp(150);
            helper.assertTrue(
                    nexusBe.upgradeTier(level, null, false),
                    "Colony upgrade Tier 1 -> Tier 2 must succeed with sufficient biomass and Domain XP.");
            helper.assertTrue(
                    colony.getTier() == 2 && colony.getPopulationCap() == 8 && colony.getEffectiveRadius() == 44,
                    "Tier 2 colony with 1 outpost must reach popCap 8 and radius 44 (got " + colony.getEffectiveRadius()
                            + ").");

            helper.succeed();
        } finally {
            PurificationZoneTracker.get(level).removeNode(outpostPos);
            level.removeBlock(outpostPos, false);
            level.removeBlock(nexusPos, false);
            owHive.restoreFromSnapshot(owHiveSnapshot, overworld.registryAccess());
            saved.restoreFromSnapshot(savedSnapshot, level.registryAccess());
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "colony_symbiont_incubation")
    public static void colonySymbiontIncubationCasteSwitchAndStandbyTest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel overworld = level.getServer().overworld();
        HiveMindSavedData owHive = HiveMindSavedData.get(overworld);
        var saved = com.alex.mycelialmind.colony.SovereignColonySavedData.get(level);
        CompoundTag owHiveSnapshot = owHive.save(new CompoundTag(), overworld.registryAccess());
        CompoundTag savedSnapshot = saved.save(new CompoundTag(), level.registryAccess());
        BlockPos nexusPos = helper.absolutePos(new BlockPos(4, 2, 4));
        com.alex.mycelialmind.entity.ColonySymbiontEntity worker = null;
        try {
            owHive.resetAll();
            saved.resetAll();
            owHive.recordMatriarchDefeat(overworld.getGameTime());
            level.setBlockAndUpdate(
                    nexusPos,
                    com.alex.mycelialmind.registry.ModBlocks.SOVEREIGN_NEXUS
                            .get()
                            .defaultBlockState());
            var nexusBe = (com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity) level.getBlockEntity(nexusPos);
            var colony = nexusBe.getOrCreateColony(level);
            colony.addBiomass(24);

            worker = nexusBe.incubateSymbiont(level, null, com.alex.mycelialmind.colony.SymbiontCaste.HARVESTER, false);
            helper.assertTrue(worker != null && worker.isAlive(), "Colony Symbiont incubation must spawn live entity.");
            helper.assertTrue(
                    worker.getCaste() == com.alex.mycelialmind.colony.SymbiontCaste.HARVESTER,
                    "Incubated worker must have requested HARVESTER caste.");
            helper.assertTrue(colony.getRoster().size() == 1, "Worker must be registered in colony roster.");
            worker.syncRosterToColony();
            saved.setDirty(false);
            worker.syncRosterToColony();
            helper.assertFalse(saved.isDirty(), "Unchanged worker synchronization must not require a save.");
            worker.setNutrition(42.0F);
            worker.syncRosterToColony();
            helper.assertTrue(
                    saved.isDirty() && colony.getWorker(worker.getUUID()).nutrition() == 42.0D,
                    "Changed worker nutrition must update the roster and require a save.");

            helper.assertTrue(
                    nexusBe.setWorkerCaste(
                            level, worker.getUUID(), com.alex.mycelialmind.colony.SymbiontCaste.SENTINEL),
                    "Caste switch to SENTINEL must succeed.");
            helper.assertTrue(
                    worker.getCaste() == com.alex.mycelialmind.colony.SymbiontCaste.SENTINEL
                            && worker.getMaxHealth() >= 38.0F,
                    "SENTINEL caste must apply sentinel health scaling.");

            helper.assertTrue(
                    nexusBe.toggleWorkerStandby(level, worker.getUUID()) && worker.isStandby(),
                    "Toggling worker standby must place worker in standby state.");
            helper.assertTrue(
                    nexusBe.recallAllWorkers(level) == 1, "Recalling all workers must return 1 recalled symbiont.");

            var missingId = java.util.UUID.randomUUID();
            var existing = colony.getRoster().get(worker.getUUID());
            colony.upsertWorker(new com.alex.mycelialmind.colony.SovereignColonyData.WorkerRosterEntry(
                    missingId,
                    existing.caste(),
                    existing.rank(),
                    existing.temperament(),
                    existing.nutrition(),
                    existing.fatigue(),
                    existing.morale(),
                    existing.standby(),
                    existing.xp()));
            nexusBe.syncLiveWorkers(level, colony);
            helper.assertTrue(
                    colony.getRoster().containsKey(missingId),
                    "An unindexed worker may be unloaded and must not be removed from the roster.");
            var removedId = worker.getUUID();
            int lossesBeforeDiscard = colony.getRecentWorkerLosses();
            worker.discard();
            helper.assertFalse(
                    colony.getRoster().containsKey(removedId),
                    "A definitively discarded worker must release its roster entry.");
            helper.assertTrue(
                    colony.getRecentWorkerLosses() == lossesBeforeDiscard,
                    "Discarding a worker must not count as a combat death.");
            helper.assertTrue(
                    colony.getRoster().containsKey(missingId),
                    "Removing a worker must not remove another unindexed entry.");
            colony.addBiomass(24);
            var unloadingWorker =
                    nexusBe.incubateSymbiont(level, null, com.alex.mycelialmind.colony.SymbiontCaste.HARVESTER, false);
            helper.assertTrue(unloadingWorker != null, "A second worker must incubate for unload coverage.");
            var unloadingId = unloadingWorker.getUUID();
            unloadingWorker.remove(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
            helper.assertTrue(
                    colony.getRoster().containsKey(unloadingId),
                    "A worker removed for chunk unload must keep its roster entry.");
            colony.addBiomass(24);
            var dyingWorker =
                    nexusBe.incubateSymbiont(level, null, com.alex.mycelialmind.colony.SymbiontCaste.HARVESTER, false);
            helper.assertTrue(dyingWorker != null, "A worker must incubate for death coverage.");
            var dyingId = dyingWorker.getUUID();
            int lossesBeforeDeath = colony.getRecentWorkerLosses();
            helper.assertTrue(
                    dyingWorker.hurt(level.damageSources().generic(), 10000.0F),
                    "Lethal damage must be accepted by the worker.");
            helper.assertTrue(
                    !colony.getRoster().containsKey(dyingId) && colony.getRecentWorkerLosses() == lossesBeforeDeath + 1,
                    "A worker death must remove its roster entry and record exactly one loss.");

            helper.succeed();
        } finally {
            if (worker != null) {
                worker.discard();
            }
            level.removeBlock(nexusPos, false);
            owHive.restoreFromSnapshot(owHiveSnapshot, overworld.registryAccess());
            saved.restoreFromSnapshot(savedSnapshot, level.registryAccess());
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "sovereign_nexus_hopper")
    public static void sovereignNexusHopperBiomassInsertionTest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel overworld = level.getServer().overworld();
        HiveMindSavedData hive = HiveMindSavedData.get(overworld);
        CompoundTag hiveSnapshot = hive.save(new CompoundTag(), overworld.registryAccess());
        var saved = com.alex.mycelialmind.colony.SovereignColonySavedData.get(level);
        CompoundTag savedSnapshot = saved.save(new CompoundTag(), level.registryAccess());
        BlockPos nexusPos = helper.absolutePos(new BlockPos(4, 2, 4));
        try {
            saved.resetAll();
            hive.resetAll();
            level.setBlockAndUpdate(
                    nexusPos,
                    com.alex.mycelialmind.registry.ModBlocks.SOVEREIGN_NEXUS
                            .get()
                            .defaultBlockState());
            var nexusBe = (com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity) level.getBlockEntity(nexusPos);
            var blocked =
                    nexusBe.insertBiomassFromAutomation(new ItemStack(ModItems.MYCELIAL_BIOMASS.get(), 10), false);
            helper.assertTrue(
                    blocked.getCount() == 10 && saved.getByNexus(nexusPos) == null,
                    "Locked Nexus must reject hopper biomass without creating colony data.");
            helper.assertTrue(
                    nexusBe.incubateSymbiont(level, null, com.alex.mycelialmind.colony.SymbiontCaste.HARVESTER, false)
                                    == null
                            && !nexusBe.upgradeTier(level, null, false),
                    "Locked Nexus must reject ordinary incubation and upgrades.");
            com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity.serverTick(
                    level, nexusPos, level.getBlockState(nexusPos), nexusBe);
            helper.assertTrue(saved.getByNexus(nexusPos) == null, "Locked Nexus tick must not create a colony.");
            hive.recordMatriarchDefeat(overworld.getGameTime());
            var colony = nexusBe.getOrCreateColony(level);
            int initialBiomass = colony.getBiomassStored();

            var handler =
                    level.getCapability(Capabilities.ItemHandler.BLOCK, nexusPos, net.minecraft.core.Direction.UP);
            helper.assertTrue(handler != null, "Sovereign Nexus must expose Capabilities.ItemHandler.BLOCK.");

            ItemStack nonBiomass = handler.insertItem(0, new ItemStack(net.minecraft.world.item.Items.DIRT, 3), false);
            helper.assertTrue(nonBiomass.getCount() == 3, "Sovereign Nexus handler must reject non-biomass items.");

            ItemStack simRem = handler.insertItem(
                    0, new ItemStack(com.alex.mycelialmind.registry.ModItems.MYCELIAL_BIOMASS.get(), 10), true);
            helper.assertTrue(
                    simRem.isEmpty() && colony.getBiomassStored() == initialBiomass,
                    "Simulated biomass insertion must not mutate stored biomass.");

            ItemStack rem = handler.insertItem(
                    0, new ItemStack(com.alex.mycelialmind.registry.ModItems.MYCELIAL_BIOMASS.get(), 10), false);
            helper.assertTrue(
                    rem.isEmpty() && colony.getBiomassStored() == initialBiomass + 10,
                    "Real hopper insertion must add 10 biomass into colony reserve.");

            helper.succeed();
        } finally {
            level.removeBlock(nexusPos, false);
            saved.restoreFromSnapshot(savedSnapshot, level.registryAccess());
            hive.restoreFromSnapshot(hiveSnapshot, overworld.registryAccess());
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "colony_progression_gate")
    public static void colonyStaffAndNetworkRespectMatriarchGate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel overworld = level.getServer().overworld();
        HiveMindSavedData hive = HiveMindSavedData.get(overworld);
        var saved = com.alex.mycelialmind.colony.SovereignColonySavedData.get(level);
        CompoundTag hiveSnapshot = hive.save(new CompoundTag(), overworld.registryAccess());
        CompoundTag savedSnapshot = saved.save(new CompoundTag(), level.registryAccess());
        BlockPos nexusPos = helper.absolutePos(new BlockPos(4, 2, 4));
        BlockPos markPos = nexusPos.east(2);
        var player = FakePlayerFactory.getMinecraft(level);
        var priorPos = player.position();
        ItemStack previous = player.getMainHandItem().copy();
        try {
            hive.resetAll();
            saved.resetAll();
            level.setBlockAndUpdate(nexusPos, ModBlocks.SOVEREIGN_NEXUS.get().defaultBlockState());
            level.setBlockAndUpdate(markPos, Blocks.STONE.defaultBlockState());
            var nexus = (com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity) level.getBlockEntity(nexusPos);
            nexus.setOwner(player);
            // Simulate a colony retained from a save where progression was subsequently reset.
            var colony = nexus.getOrCreateColony(level);
            colony.addBiomass(100);
            colony.addDomainXp(500);
            player.moveTo(nexusPos.getX() + 0.5D, nexusPos.getY(), nexusPos.getZ() + 0.5D);
            ItemStack staff = new ItemStack(ModItems.SOVEREIGN_COMMAND_STAFF.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, staff);
            com.alex.mycelialmind.item.SovereignCommandStaffItem.setMode(
                    staff, com.alex.mycelialmind.item.SovereignCommandStaffItem.StaffMode.MARK_HARVEST_ZONE);
            var use = new net.minecraft.world.item.context.UseOnContext(
                    player,
                    InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(markPos), Direction.UP, markPos, false));
            var action = new com.alex.mycelialmind.network.SovereignColonyActionPayload(
                    com.alex.mycelialmind.network.SovereignColonyActionPayload.ACTION_UPGRADE_TIER,
                    nexusPos,
                    0,
                    player.getUUID(),
                    BlockPos.ZERO,
                    BlockPos.ZERO);
            var staffItem = (com.alex.mycelialmind.item.SovereignCommandStaffItem) staff.getItem();
            helper.assertTrue(
                    staffItem.useOn(use) == net.minecraft.world.InteractionResult.FAIL
                            && colony.getTotalWorkZoneCount() == 0,
                    "Locked staff must not mark a work zone in retained colony data.");
            com.alex.mycelialmind.network.SovereignColonyActionPayload.applyOnServer(action, player);
            helper.assertTrue(
                    colony.getTier() == 1
                            && !com.alex.mycelialmind.network.SovereignColonySyncPayload.forNexus(
                                            level, nexusPos, false)
                                    .hasColony(),
                    "Locked network action and snapshot must not expose or modify retained colony data.");
            hive.recordMatriarchDefeat(overworld.getGameTime());
            helper.assertTrue(
                    staffItem.useOn(use).consumesAction() && colony.getTotalWorkZoneCount() == 1,
                    "Unlocked staff must mark a work zone.");
            com.alex.mycelialmind.network.SovereignColonyActionPayload.applyOnServer(action, player);
            helper.assertTrue(
                    colony.getTier() == 2
                            && com.alex.mycelialmind.network.SovereignColonySyncPayload.forNexus(level, nexusPos, false)
                                    .hasColony(),
                    "Unlocked network action must upgrade and expose the colony.");
            helper.succeed();
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, previous);
            player.setPos(priorPos);
            level.removeBlock(markPos, false);
            level.removeBlock(nexusPos, false);
            saved.restoreFromSnapshot(savedSnapshot, level.registryAccess());
            hive.restoreFromSnapshot(hiveSnapshot, overworld.registryAccess());
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "colony_creative_override")
    public static void colonyCreativeAndCommandOverrideRemainLocalAndPersist(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel overworld = level.getServer().overworld();
        HiveMindSavedData hive = HiveMindSavedData.get(overworld);
        var saved = com.alex.mycelialmind.colony.SovereignColonySavedData.get(level);
        CompoundTag hiveSnapshot = hive.save(new CompoundTag(), overworld.registryAccess());
        CompoundTag savedSnapshot = saved.save(new CompoundTag(), level.registryAccess());
        BlockPos nexusPos = helper.absolutePos(new BlockPos(4, 2, 4));
        BlockPos otherPos = nexusPos.east(10);
        var creative = helper.makeMockPlayer(GameType.CREATIVE);
        com.alex.mycelialmind.entity.ColonySymbiontEntity worker = null;
        try {
            hive.resetAll();
            saved.resetAll();
            level.setBlockAndUpdate(nexusPos, ModBlocks.SOVEREIGN_NEXUS.get().defaultBlockState());
            level.setBlockAndUpdate(otherPos, ModBlocks.SOVEREIGN_NEXUS.get().defaultBlockState());
            var nexus = (com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity) level.getBlockEntity(nexusPos);
            var other = (com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity) level.getBlockEntity(otherPos);
            nexus.setOwner(creative);
            var colony = nexus.getOrCreateColony(level);
            var otherColony = other.getOrCreateColony(level);
            helper.assertTrue(
                    colony.hasAdministrativeOverride()
                            && !otherColony.hasAdministrativeOverride()
                            && !com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity.isSovereignUnlocked(level),
                    "Creative override must belong only to its colony and leave world progression locked.");
            helper.assertTrue(
                    com.alex.mycelialmind.colony.SovereignColonyData.load(colony.save())
                            .hasAdministrativeOverride(),
                    "Administrative override must survive save/load.");
            worker = nexus.incubateSymbiont(
                    level, creative, com.alex.mycelialmind.colony.SymbiontCaste.HARVESTER, false);
            helper.assertTrue(
                    worker != null && !worker.isStandby() && worker.getColonyData(level) == colony,
                    "Creative workers must remain active before the Matriarch defeat.");
            helper.assertTrue(
                    nexus.insertBiomassFromAutomation(new ItemStack(ModItems.MYCELIAL_BIOMASS.get(), 2), false)
                            .isEmpty(),
                    "Creative colony automation must remain active.");
            var commandSource = level.getServer()
                    .createCommandSourceStack()
                    .withLevel(level)
                    .withPosition(Vec3.atCenterOf(otherPos))
                    .withPermission(4)
                    .withSuppressedOutput();
            level.getServer().getCommands().performPrefixedCommand(commandSource, "mycelial colony upgrade");
            helper.assertTrue(
                    otherColony.getTier() == 2 && otherColony.hasAdministrativeOverride(),
                    "Administrative command must upgrade and activate its target colony before defeat.");
            helper.succeed();
        } finally {
            if (worker != null) worker.discard();
            level.removeBlock(nexusPos, false);
            level.removeBlock(otherPos, false);
            saved.restoreFromSnapshot(savedSnapshot, level.registryAccess());
            hive.restoreFromSnapshot(hiveSnapshot, overworld.registryAccess());
        }
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "colony_dialect_journey",
            timeoutTicks = 800)
    public static void dialectLessonThreeSitesAndRestCall(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel overworld = level.getServer().overworld();
        HiveMindSavedData hive = HiveMindSavedData.get(overworld);
        var saved = com.alex.mycelialmind.colony.SovereignColonySavedData.get(level);
        CompoundTag hiveSnapshot = hive.save(new CompoundTag(), overworld.registryAccess());
        CompoundTag savedSnapshot = saved.save(new CompoundTag(), level.registryAccess());
        BlockPos nexusPos = helper.absolutePos(new BlockPos(4, 4, 4));
        BlockPos a = nexusPos.east(4), b = nexusPos.east(8), c = nexusPos.east(12);
        var player = FakePlayerFactory.getMinecraft(level);
        var oldPos = player.position();
        var teacher = ModEntities.COLONY_SYMBIONT.get().create(level);
        var pupil = ModEntities.COLONY_SYMBIONT.get().create(level);
        var pupilC = ModEntities.COLONY_SYMBIONT.get().create(level);
        try {
            hive.resetAll();
            saved.resetAll();
            hive.recordMatriarchDefeat(overworld.getGameTime());
            level.setBlockAndUpdate(nexusPos, ModBlocks.SOVEREIGN_NEXUS.get().defaultBlockState());
            for (BlockPos pos : List.of(a, b, c))
                level.setBlockAndUpdate(pos, ModBlocks.SYMBIOTIC_NODE.get().defaultBlockState());
            var nexus = (com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity) level.getBlockEntity(nexusPos);
            nexus.setOwner(player);
            var colony = nexus.getOrCreateColony(level);
            colony.replaceLinkedOutposts(List.of(a, b, c));
            for (var worker : List.of(teacher, pupil, pupilC)) {
                worker.setNexusPos(nexusPos);
                worker.setOwnerUuid(colony.getOwnerId());
                worker.setPos(a.getX() + 0.5D, a.getY(), a.getZ() + 0.5D);
                level.addFreshEntity(worker);
                worker.syncRosterToColony();
            }
            var habit = com.alex.mycelialmind.colony.ColonySiteHabit.REST_BEFORE_RETURN;
            colony.recordDialectEpisode(level, a, habit, teacher);
            helper.assertTrue(
                    colony.startDialectLesson(a, b, habit, 2, pupil.getUUID(), teacher.getUUID(), true),
                    "A and B must start coinage.");
            var lessonGoal = new com.alex.mycelialmind.entity.ai.colony.SymbiontDialectLessonGoal(pupil);
            lessonGoal.tick();
            helper.assertTrue(
                    colony.getDialectLesson().stage()
                            == com.alex.mycelialmind.colony.ColonyDialectLesson.Stage.OBSERVING,
                    "Pupil must reach observation.");
            colony.recordDialectEpisode(level, a, habit, teacher);
            helper.assertTrue(
                    colony.getDialectLesson().stage()
                            == com.alex.mycelialmind.colony.ColonyDialectLesson.Stage.RETURNING,
                    "Teacher event must be observed.");
            pupil.setPos(b.getX() + 0.5D, b.getY(), b.getZ() + 0.5D);
            lessonGoal.tick();
            helper.assertTrue(
                    colony.getDialectLesson() == null
                            && colony.getDialect(a).call(habit) == 2
                            && colony.getDialect(b).call(habit) == 2,
                    "A and B must share call after return.");
            player.setPos(a.getX() + 0.5D, a.getY(), a.getZ() + 0.5D);
            helper.assertFalse(
                    com.alex.mycelialmind.colony.ColonyDialectCallDirector.emit(level, colony, a, c, habit, player),
                    "C must not understand before teaching.");
            teacher.setPos(b.getX() + 0.5D, b.getY(), b.getZ() + 0.5D);
            pupilC.setPos(b.getX() + 0.5D, b.getY(), b.getZ() + 0.5D);
            colony.recordDialectEpisode(level, b, habit, teacher);
            helper.assertTrue(
                    colony.startDialectLesson(b, c, habit, 2, pupilC.getUUID(), teacher.getUUID(), false),
                    "B and C must start teaching.");
            var goalC = new com.alex.mycelialmind.entity.ai.colony.SymbiontDialectLessonGoal(pupilC);
            goalC.tick();
            colony.recordDialectEpisode(level, b, habit, teacher);
            pupilC.setPos(c.getX() + 0.5D, c.getY(), c.getZ() + 0.5D);
            goalC.tick();
            helper.assertTrue(colony.getDialect(c).call(habit) == 2, "C must learn after returning.");
            pupilC.setFatigue(90.0F);
            helper.assertTrue(
                    com.alex.mycelialmind.colony.ColonyDialectCallDirector.emit(level, colony, a, c, habit, player),
                    "C must accept learned call.");
            helper.assertTrue(pupilC.hasDialectRestRequest(), "Most fatigued worker must receive a rest request.");
            var escort = com.alex.mycelialmind.colony.ColonySiteHabit.ESCORTED_COURIER;
            colony.getDialect(b).teach(escort, 4);
            colony.getDialect(c).teach(escort, 4);
            teacher.setCaste(com.alex.mycelialmind.colony.SymbiontCaste.COURIER);
            teacher.setPos(c.getX() + 1.5D, c.getY(), c.getZ() + 0.5D);
            teacher.insertIntoPouch(new ItemStack(Items.STONE));
            pupil.setCaste(com.alex.mycelialmind.colony.SymbiontCaste.SENTINEL);
            pupil.setPos(c.getX() + 2.5D, c.getY(), c.getZ() + 0.5D);
            helper.assertTrue(
                    com.alex.mycelialmind.colony.ColonyDialectCallDirector.emit(level, colony, b, c, escort, player),
                    "A shared escort call must create a request for an active courier.");
            level.getEntitiesOfClass(
                            net.minecraft.world.entity.monster.Monster.class, new AABB(nexusPos).inflate(48.0D))
                    .forEach(Entity::discard);
            var sentinelGoal = new com.alex.mycelialmind.entity.ai.colony.SymbiontSentinelGoal(pupil);
            sentinelGoal.tick();
            helper.assertTrue(
                    "courier_escort".equals(pupil.getTaskState()),
                    "The sentinel must respond to the escort request, got: " + pupil.getTaskState());
            var pickup = com.alex.mycelialmind.colony.ColonySiteHabit.STAGGERED_PICKUP;
            colony.getDialect(c).teach(pickup, 5);
            colony.getDialect(b).teach(pickup, 5);
            var pickupMemory = colony.getSiteMemory(b);
            UUID holder = UUID.randomUUID(), first = UUID.randomUUID(), second = UUID.randomUUID();
            long now = level.getGameTime();
            pickupMemory.tryAcquirePickupTurn(holder, now, 20);
            pickupMemory.tryAcquirePickupTurn(first, now + 1, 20);
            pickupMemory.tryAcquirePickupTurn(second, now + 2, 20);
            pickupMemory.releasePickupTurn(holder);
            helper.assertTrue(
                    com.alex.mycelialmind.colony.ColonyDialectCallDirector.emit(level, colony, c, b, pickup, player),
                    "A shared pickup call must assign the oldest waiting courier.");
            helper.assertTrue(
                    pickupMemory.tryAcquirePickupTurn(first, now + 3, 20)
                            && !pickupMemory.tryAcquirePickupTurn(second, now + 3, 20),
                    "The oldest waiting courier must own the pickup lease.");
            helper.assertTrue(
                    colony.startDialectLesson(a, b, habit, 2, pupil.getUUID(), teacher.getUUID(), false),
                    "A second lesson can begin after completing the first.");
            level.removeBlock(b, false);
            helper.assertTrue(
                    colony.getDialectLesson() == null, "Destroying either outpost must cancel its lesson immediately.");
            helper.succeed();
        } finally {
            for (var worker : List.of(teacher, pupil, pupilC)) if (worker != null) worker.discard();
            player.setPos(oldPos);
            for (BlockPos pos : List.of(a, b, c, nexusPos)) level.removeBlock(pos, false);
            saved.restoreFromSnapshot(savedSnapshot, level.registryAccess());
            hive.restoreFromSnapshot(hiveSnapshot, overworld.registryAccess());
        }
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "dialect_live_navigation",
            timeoutTicks = 800)
    public static void dialectApprenticeNavigatesBothWaysAfterReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel overworld = level.getServer().overworld();
        HiveMindSavedData hive = HiveMindSavedData.get(overworld);
        var saved = com.alex.mycelialmind.colony.SovereignColonySavedData.get(level);
        CompoundTag oldHive = hive.save(new CompoundTag(), overworld.registryAccess());
        CompoundTag oldColonies = saved.save(new CompoundTag(), level.registryAccess());
        List<ChunkPos> forced = forceArenaChunks(helper, -3, 22, -4, 8);
        BlockPos floor = helper.absolutePos(new BlockPos(0, 120, 0));
        BlockPos nexusPos = floor.offset(2, 1, 2), source = floor.offset(6, 1, 2), target = floor.offset(17, 1, 2);
        for (int x = -2; x <= 21; x++)
            for (int z = -3; z <= 7; z++) {
                level.setBlock(floor.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 18);
                for (int y = 1; y <= 4; y++) level.setBlock(floor.offset(x, y, z), Blocks.AIR.defaultBlockState(), 18);
            }
        hive.resetAll();
        saved.resetAll();
        hive.recordMatriarchDefeat(overworld.getGameTime());
        level.setBlockAndUpdate(nexusPos, ModBlocks.SOVEREIGN_NEXUS.get().defaultBlockState());
        level.setBlockAndUpdate(source, ModBlocks.SYMBIOTIC_NODE.get().defaultBlockState());
        level.setBlockAndUpdate(target, ModBlocks.SYMBIOTIC_NODE.get().defaultBlockState());
        var nexus = (com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity) level.getBlockEntity(nexusPos);
        var colony = nexus.getOrCreateColony(level);
        colony.replaceLinkedOutposts(List.of(source, target));
        PurificationZoneTracker.get(level).addNode(source, SynapticNodeType.SYMBIOTIC);
        PurificationZoneTracker.get(level).addNode(target, SynapticNodeType.SYMBIOTIC);
        var teacher = ModEntities.COLONY_SYMBIONT.get().create(level);
        var pupil = ModEntities.COLONY_SYMBIONT.get().create(level);
        teacher.setNexusPos(nexusPos);
        pupil.setNexusPos(nexusPos);
        teacher.setPos(source.getX() + 1.5D, source.getY(), source.getZ() + 0.5D);
        pupil.setPos(target.getX() + 1.5D, target.getY(), target.getZ() + 0.5D);
        level.addFreshEntity(teacher);
        level.addFreshEntity(pupil);
        teacher.setStandby(true);
        teacher.syncRosterToColony();
        pupil.syncRosterToColony();
        var habit = com.alex.mycelialmind.colony.ColonySiteHabit.REST_BEFORE_RETURN;
        colony.recordDialectEpisode(level, source, habit, teacher);
        helper.assertTrue(
                colony.startDialectLesson(source, target, habit, 3, pupil.getUUID(), teacher.getUUID(), true),
                "Lesson must start.");
        saved.restoreFromSnapshot(saved.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
        helper.startSequence()
                .thenWaitUntil(() -> {
                    var current = saved.getByNexus(nexusPos);
                    helper.assertTrue(
                            current.getDialectLesson() != null
                                    && current.getDialectLesson().stage()
                                            == com.alex.mycelialmind.colony.ColonyDialectLesson.Stage.OBSERVING,
                            "Apprentice must navigate from destination to source after reload.");
                })
                .thenExecute(() -> {
                    var current = saved.getByNexus(nexusPos);
                    helper.assertTrue(
                            current.getSiteMemory(source).receiveTransferredHabit(habit),
                            "Rest habit trial must be available.");
                    BlockPos cap = source.offset(2, 0, 0);
                    level.setBlockAndUpdate(
                            cap,
                            ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP
                                    .get()
                                    .defaultBlockState()
                                    .setValue(com.alex.mycelialmind.block.BioluminescentMycelialCapBlock.MATURE, true));
                    current.getOrderBoard()
                            .postOrRefreshOrder(
                                    com.alex.mycelialmind.colony.ColonyOrder.OrderType.HARVEST,
                                    cap,
                                    100,
                                    level.getGameTime());
                    teacher.setFatigue(70.0F);
                    teacher.setStandby(false);
                })
                .thenWaitUntil(() -> helper.assertTrue(teacher.isResting(), "Teacher must begin rest autonomously."))
                .thenExecute(() -> {
                    CompoundTag workerTag = new CompoundTag();
                    teacher.addAdditionalSaveData(workerTag);
                    helper.assertTrue(
                            workerTag.contains("PendingEarlyRestSite"), "Rest observation must persist in worker NBT.");
                    teacher.readAdditionalSaveData(workerTag);
                })
                .thenWaitUntil(() -> {
                    var current = saved.getByNexus(nexusPos);
                    helper.assertTrue(
                            current.getDialectLesson() != null
                                    && current.getDialectLesson().stage()
                                            == com.alex.mycelialmind.colony.ColonyDialectLesson.Stage.RETURNING,
                            "The teacher must rest and complete a real harvest observed by the apprentice.");
                })
                .thenExecute(() -> {
                    saved.restoreFromSnapshot(
                            saved.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
                })
                .thenWaitUntil(() -> {
                    var current = saved.getByNexus(nexusPos);
                    helper.assertTrue(
                            current.getDialectLesson() == null
                                    && current.getDialect(target).call(habit) == 3,
                            "Apprentice must navigate home and complete lesson after reload.");
                })
                .thenExecute(() -> {
                    teacher.discard();
                    pupil.discard();
                    PurificationZoneTracker.get(level).removeNode(source);
                    PurificationZoneTracker.get(level).removeNode(target);
                    level.removeBlock(source.offset(2, 0, 0), false);
                    for (BlockPos pos : List.of(source, target, nexusPos)) level.removeBlock(pos, false);
                    saved.restoreFromSnapshot(oldColonies, level.registryAccess());
                    hive.restoreFromSnapshot(oldHive, overworld.registryAccess());
                    releaseArenaChunks(level, forced);
                })
                .thenSucceed();
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "sovereign_rival_raid",
            timeoutTicks = 800)
    public static void sovereignRivalRaidDefenseAwardsXpAndMoraleTest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel overworld = level.getServer().overworld();
        HiveMindSavedData owHive = HiveMindSavedData.get(overworld);
        var saved = com.alex.mycelialmind.colony.SovereignColonySavedData.get(level);
        CompoundTag owHiveSnapshot = owHive.save(new CompoundTag(), overworld.registryAccess());
        CompoundTag savedSnapshot = saved.save(new CompoundTag(), level.registryAccess());
        BlockPos nexusPos = helper.absolutePos(new BlockPos(4, 2, 4));
        List<ChunkPos> raidArenaChunks = forceArenaChunks(helper, -24, 32, -24, 32);

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, nexusPos, 24),
                        "Rival raid spawn chunks must be entity-ticking before spawning"))
                .thenExecute(() -> {
                    com.alex.mycelialmind.entity.ColonySymbiontEntity w1 = null;
                    com.alex.mycelialmind.entity.ColonySymbiontEntity w2 = null;
                    try {
                        owHive.resetAll();
                        saved.resetAll();
                        owHive.recordMatriarchDefeat(overworld.getGameTime());
                        level.setBlockAndUpdate(
                                nexusPos,
                                com.alex.mycelialmind.registry.ModBlocks.SOVEREIGN_NEXUS
                                        .get()
                                        .defaultBlockState());
                        var nexusBe = (com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity)
                                level.getBlockEntity(nexusPos);
                        var colony = nexusBe.getOrCreateColony(level);
                        w1 = nexusBe.incubateSymbiont(
                                level, null, com.alex.mycelialmind.colony.SymbiontCaste.HARVESTER, true);
                        w2 = nexusBe.incubateSymbiont(
                                level, null, com.alex.mycelialmind.colony.SymbiontCaste.SENTINEL, true);
                        helper.assertTrue(w1 != null && w2 != null, "Workers must spawn for raid test.");

                        int xpBefore = colony.getDomainXp();
                        int spawned =
                                com.alex.mycelialmind.colony.SovereignColonyDirector.triggerRivalRaid(level, colony, 0);
                        helper.assertTrue(
                                spawned >= 3 && colony.getActiveRaidRemaining() == spawned,
                                "Rival Hive probe raid must spawn >= 3 raiders and track remaining count.");

                        List<MycelialMob> raiders = level.getEntitiesOfClass(
                                MycelialMob.class, new AABB(nexusPos).inflate(48.0D), m -> m.getPersistentData()
                                        .hasUUID("MycelialRivalColonyTarget"));
                        helper.assertTrue(
                                raiders.size() == spawned,
                                "Must locate all spawned rival raiders (found " + raiders.size() + " of " + spawned
                                        + ").");
                        for (MycelialMob raider : raiders) {
                            raider.kill();
                        }

                        helper.assertTrue(
                                colony.getActiveRaidRemaining() == 0,
                                "Killing all raiders must clear activeRaidRemaining.");
                        helper.assertTrue(
                                colony.getRecentRaidVictories() == 1 && colony.getDomainXp() > xpBefore,
                                "Clearing rival probe raid must record raid victory and award Domain XP.");
                    } finally {
                        if (w1 != null) {
                            w1.discard();
                        }
                        if (w2 != null) {
                            w2.discard();
                        }
                        level.getEntitiesOfClass(
                                        MycelialMob.class, new AABB(nexusPos).inflate(48.0D), m -> m.getPersistentData()
                                                .hasUUID("MycelialRivalColonyTarget"))
                                .forEach(net.minecraft.world.entity.Entity::discard);
                        level.getEntitiesOfClass(
                                        net.minecraft.world.entity.item.ItemEntity.class,
                                        new AABB(nexusPos).inflate(48.0D))
                                .forEach(net.minecraft.world.entity.Entity::discard);
                        level.removeBlock(nexusPos, false);
                        owHive.restoreFromSnapshot(owHiveSnapshot, overworld.registryAccess());
                        saved.restoreFromSnapshot(savedSnapshot, level.registryAccess());
                        releaseArenaChunks(level, raidArenaChunks);
                    }
                })
                .thenSucceed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "sovereign_colony_sync")
    public static void sovereignColonySyncPayloadCodecRoundTripTest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel overworld = level.getServer().overworld();
        HiveMindSavedData owHive = HiveMindSavedData.get(overworld);
        var saved = com.alex.mycelialmind.colony.SovereignColonySavedData.get(level);
        CompoundTag owHiveSnapshot = owHive.save(new CompoundTag(), overworld.registryAccess());
        CompoundTag savedSnapshot = saved.save(new CompoundTag(), level.registryAccess());
        BlockPos nexusPos = helper.absolutePos(new BlockPos(4, 2, 4));
        com.alex.mycelialmind.entity.ColonySymbiontEntity worker = null;
        try {
            owHive.resetAll();
            saved.resetAll();
            owHive.recordMatriarchDefeat(overworld.getGameTime());
            level.setBlockAndUpdate(
                    nexusPos,
                    com.alex.mycelialmind.registry.ModBlocks.SOVEREIGN_NEXUS
                            .get()
                            .defaultBlockState());
            var nexusBe = (com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity) level.getBlockEntity(nexusPos);
            var colony = nexusBe.getOrCreateColony(level);
            colony.addDomainXp(200);
            colony.toggleInputChest(nexusPos.east());
            BlockPos memoryOutpost = nexusPos.offset(3, 0, 0);
            colony.replaceLinkedOutposts(List.of(memoryOutpost));
            var memory = colony.getSiteMemory(nexusPos);
            helper.assertTrue(
                    memory != null
                            && !memory.recordIncident(
                                    com.alex.mycelialmind.colony.ColonySiteHabit.ESCORTED_COURIER,
                                    1,
                                    level.getGameTime())
                            && memory.recordIncident(
                                    com.alex.mycelialmind.colony.ColonySiteHabit.ESCORTED_COURIER,
                                    1,
                                    level.getGameTime() + 1L)
                            && !memory.recordTrialSuccess(
                                    com.alex.mycelialmind.colony.ColonySiteHabit.ESCORTED_COURIER, 1)
                            && memory.recordTrialSuccess(
                                    com.alex.mycelialmind.colony.ColonySiteHabit.ESCORTED_COURIER, 1),
                    "A local site must learn an escorted courier routine after repeated evidence and two successful trials.");
            helper.assertTrue(
                    colony.startMemoryTransfer(nexusPos, memoryOutpost, level.getGameTime()),
                    "A learned site memory must be teachable to another linked outpost.");
            worker = nexusBe.incubateSymbiont(level, null, com.alex.mycelialmind.colony.SymbiontCaste.COURIER, true);
            helper.assertTrue(worker != null, "Worker must spawn for payload test.");

            var payload = com.alex.mycelialmind.network.SovereignColonySyncPayload.forNexus(level, nexusPos, true);
            helper.assertTrue(
                    payload.hasColony()
                            && payload.unlocked()
                            && payload.openScreen()
                            && payload.inputChests() == 1
                            && payload.workers().size() == 1
                            && payload.workers().get(0).workerId().equals(worker.getUUID())
                            && payload.workers().get(0).caste() == com.alex.mycelialmind.colony.SymbiontCaste.COURIER
                            && payload.siteMemories().size() == 2
                            && payload.siteMemories().get(0).learnedHabit()
                                    == com.alex.mycelialmind.colony.ColonySiteHabit.ESCORTED_COURIER.ordinal()
                            && payload.memoryTransferActive()
                            && payload.memoryTransferSource().equals(nexusPos)
                            && payload.memoryTransferTarget().equals(memoryOutpost),
                    "forNexus must include the incubated courier, local memories, and active teaching route.");

            helper.succeed();
        } finally {
            if (worker != null) {
                worker.discard();
            }
            level.removeBlock(nexusPos, false);
            owHive.restoreFromSnapshot(owHiveSnapshot, overworld.registryAccess());
            saved.restoreFromSnapshot(savedSnapshot, level.registryAccess());
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "colony_integration")
    public static void sovereignColonySiteMemoryTransferPersistenceTest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var saved = com.alex.mycelialmind.colony.SovereignColonySavedData.get(level);
        CompoundTag savedSnapshot = saved.save(new CompoundTag(), level.registryAccess());
        BlockPos nexusPos = helper.absolutePos(new BlockPos(4, 2, 4));
        BlockPos outpostPos = helper.absolutePos(new BlockPos(9, 2, 4));
        try {
            saved.resetAll();
            level.setBlockAndUpdate(
                    nexusPos,
                    com.alex.mycelialmind.registry.ModBlocks.SOVEREIGN_NEXUS
                            .get()
                            .defaultBlockState());
            level.setBlockAndUpdate(
                    outpostPos,
                    com.alex.mycelialmind.registry.ModBlocks.SYMBIOTIC_NODE
                            .get()
                            .defaultBlockState());
            var colony = saved.getOrCreateColony(nexusPos, UUID.randomUUID(), "Memory Tester");
            colony.replaceLinkedOutposts(List.of(outpostPos));

            var source = colony.getSiteMemory(nexusPos);
            helper.assertTrue(
                    source != null
                            && !source.recordIncident(
                                    com.alex.mycelialmind.colony.ColonySiteHabit.REST_BEFORE_RETURN,
                                    2,
                                    level.getGameTime())
                            && source.recordIncident(
                                    com.alex.mycelialmind.colony.ColonySiteHabit.REST_BEFORE_RETURN,
                                    2,
                                    level.getGameTime() + 1L)
                            && !source.recordTrialSuccess(
                                    com.alex.mycelialmind.colony.ColonySiteHabit.REST_BEFORE_RETURN, 2)
                            && source.recordTrialSuccess(
                                    com.alex.mycelialmind.colony.ColonySiteHabit.REST_BEFORE_RETURN, 2),
                    "Nexus local history must mature only after two incidents and two successful trials.");
            helper.assertTrue(
                    colony.startMemoryTransfer(nexusPos, outpostPos, level.getGameTime()),
                    "Owner-selected site-to-site teaching must create a pending courier transfer.");

            var restored = com.alex.mycelialmind.colony.SovereignColonySavedData.load(
                    saved.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
            var restoredColony = restored.getByNexus(nexusPos);
            helper.assertTrue(
                    restoredColony != null
                            && restoredColony.getSiteMemory(nexusPos).learnedHabit()
                                    == com.alex.mycelialmind.colony.ColonySiteHabit.REST_BEFORE_RETURN
                            && restoredColony.getMemoryTransferSnapshot() != null,
                    "Learned site memories and pending teaching routes must persist through SavedData reload.");

            UUID courier = UUID.randomUUID();
            helper.assertTrue(
                    restoredColony.claimMemoryTransfer(courier, level.getGameTime() + 2L),
                    "A courier must be able to claim a persisted teaching trip.");
            restoredColony.markMemoryTransferCollected(courier, level.getGameTime() + 3L);
            helper.assertTrue(
                    restoredColony.deliverMemoryTransfer(courier, level.getGameTime() + 4L),
                    "The destination must receive a local trial when the courier delivers the memory.");
            var destination = restoredColony.getSiteMemory(outpostPos);
            helper.assertTrue(
                    destination != null
                            && destination.trialHabit()
                                    == com.alex.mycelialmind.colony.ColonySiteHabit.REST_BEFORE_RETURN
                            && destination.successfulTrials() == 0,
                    "A taught site must test the behavior locally before learning it.");

            helper.succeed();
        } finally {
            level.removeBlock(outpostPos, false);
            level.removeBlock(nexusPos, false);
            saved.restoreFromSnapshot(savedSnapshot, level.registryAccess());
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "full_endgame_integration")
    public static void fullEndgameBloomNexusRedstoneAndScannerTest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel overworld = level.getServer().overworld();
        HiveMindSavedData owHive = HiveMindSavedData.get(overworld);
        CompoundTag owHiveSnapshot = owHive.save(new CompoundTag(), overworld.registryAccess());
        var saved = com.alex.mycelialmind.colony.SovereignColonySavedData.get(level);
        CompoundTag savedSnapshot = saved.save(new CompoundTag(), level.registryAccess());

        BlockPos bloomFloor = helper.absolutePos(new BlockPos(3, 1, 3));
        BlockPos bloomPos = helper.absolutePos(new BlockPos(3, 2, 3));
        BlockPos nexusPos = helper.absolutePos(new BlockPos(5, 2, 5));
        com.alex.mycelialmind.entity.ColonySymbiontEntity worker = null;

        try {
            saved.resetAll();
            owHive.recordMatriarchDefeat(overworld.getGameTime());

            level.setBlockAndUpdate(bloomFloor, Blocks.MOSS_BLOCK.defaultBlockState());
            BlockState fireBloom = ModBlocks.RECLAIMED_BLOOM
                    .get()
                    .defaultBlockState()
                    .setValue(com.alex.mycelialmind.block.ReclaimedBloomBlock.PALETTE, 3)
                    .setValue(com.alex.mycelialmind.block.ReclaimedBloomBlock.MATURE, true);
            level.setBlockAndUpdate(bloomPos, fireBloom);

            helper.assertTrue(
                    com.alex.mycelialmind.entity.ai.colony.SymbiontHarvesterGoal.isHarvestable(
                            level.getBlockState(bloomPos)),
                    "Mature ReclaimedBloomBlock must be recognized by SymbiontHarvesterGoal.");
            helper.assertTrue(
                    level.getBlockState(bloomPos).getAnalogOutputSignal(level, bloomPos) == 15,
                    "Mature ReclaimedBloomBlock must emit comparator signal 15.");
            helper.assertTrue(
                    com.alex.mycelialmind.block.ReclaimedBloomBlock.itemForPalette(3)
                            .is(ModItems.RECLAIMED_BLOOM_FIRE.get()),
                    "Palette 3 must map to reclaimed_bloom_fire.");
            helper.assertTrue(
                    !BurrowerEntity.canBurrowerBreak(level, bloomPos, 50),
                    "Burrowers must not break ReclaimedBloomBlock.");

            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            ItemStack scanner = new ItemStack(ModItems.BIO_SCANNER.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, scanner);

            var scanBloomResult = scanner.useOn(new net.minecraft.world.item.context.UseOnContext(
                    player,
                    InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(bloomPos), Direction.UP, bloomPos, false)));
            helper.assertTrue(scanBloomResult.consumesAction(), "BioScanner must inspect ReclaimedBloomBlock.");

            level.setBlockAndUpdate(nexusPos, ModBlocks.SOVEREIGN_NEXUS.get().defaultBlockState());
            helper.assertTrue(
                    !BurrowerEntity.canBurrowerBreak(level, nexusPos, 50),
                    "Burrowers must not break SovereignNexusBlock.");
            helper.assertTrue(
                    level.getBlockState(nexusPos).getAnalogOutputSignal(level, nexusPos) == 0,
                    "Uninitialized SovereignNexus must emit comparator signal 0.");

            var nexusBe = (com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity) level.getBlockEntity(nexusPos);
            helper.assertTrue(nexusBe != null, "SovereignNexusBlockEntity must exist.");
            var colony = nexusBe.getOrCreateColony(level);
            colony.addBiomass(128);
            worker =
                    nexusBe.incubateSymbiont(level, player, com.alex.mycelialmind.colony.SymbiontCaste.HARVESTER, true);
            helper.assertTrue(worker != null, "Harvester ColonySymbiontEntity must incubate cleanly.");

            int nexusSignal = level.getBlockState(nexusPos).getAnalogOutputSignal(level, nexusPos);
            helper.assertTrue(
                    nexusSignal > 0 && nexusSignal <= 15,
                    "Initialized SovereignNexus with biomass/worker must emit comparator signal 1..15.");

            var scanNexusResult = scanner.useOn(new net.minecraft.world.item.context.UseOnContext(
                    player,
                    InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(nexusPos), Direction.UP, nexusPos, false)));
            helper.assertTrue(scanNexusResult.consumesAction(), "BioScanner must inspect SovereignNexusBlock.");

            var scanSymbiontResult =
                    ModItems.BIO_SCANNER.get().interactLivingEntity(scanner, player, worker, InteractionHand.MAIN_HAND);
            helper.assertTrue(scanSymbiontResult.consumesAction(), "BioScanner must inspect ColonySymbiontEntity.");

            worker.teleportTo(bloomPos.getX() + 0.5D, bloomPos.getY(), bloomPos.getZ() + 0.5D);
            colony.getOrderBoard()
                    .postOrRefreshOrder(
                            com.alex.mycelialmind.colony.ColonyOrder.OrderType.HARVEST,
                            bloomPos,
                            90,
                            level.getGameTime());
            var harvestGoal = new com.alex.mycelialmind.entity.ai.colony.SymbiontHarvesterGoal(worker);
            for (int t = 0; t < 35; t++) {
                harvestGoal.tick();
            }

            BlockState afterHarvest = level.getBlockState(bloomPos);
            helper.assertTrue(
                    afterHarvest.is(ModBlocks.RECLAIMED_BLOOM.get())
                            && !afterHarvest.getValue(com.alex.mycelialmind.block.ReclaimedBloomBlock.MATURE),
                    "Harvester Symbiont must harvest ReclaimedBloomBlock instead of destroying it.");
            helper.assertTrue(
                    afterHarvest.getAnalogOutputSignal(level, bloomPos) == 5,
                    "Regrowing ReclaimedBloomBlock must emit comparator signal 5.");
            boolean pouchHasFireBloom = false;
            for (int s = 0; s < worker.getPouch().getSlots(); s++) {
                if (worker.getPouch().getStackInSlot(s).is(ModItems.RECLAIMED_BLOOM_FIRE.get())) {
                    pouchHasFireBloom = true;
                    break;
                }
            }
            helper.assertTrue(pouchHasFireBloom, "Harvester pouch must receive matching ReclaimedBloom Fire item.");

            helper.succeed();
        } finally {
            if (worker != null) {
                worker.discard();
            }
            level.removeBlock(nexusPos, false);
            level.removeBlock(bloomPos, false);
            level.removeBlock(bloomFloor, false);
            owHive.restoreFromSnapshot(owHiveSnapshot, overworld.registryAccess());
            saved.restoreFromSnapshot(savedSnapshot, level.registryAccess());
        }
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "full_endgame_integration",
            timeoutTicks = 1200)
    public static void fullEndgameSymbiontImmunityGrenadeAndHiveBrainTest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forced = forceArenaChunks(helper, -2, 10, -2, 10);
        BlockPos floorPos = helper.absolutePos(new BlockPos(4, 1, 4));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, floorPos, 5), "Grenade arena chunks must be entity-ticking"))
                .thenExecute(() -> {
                    HiveMindSavedData hive = HiveMindSavedData.get(level);
                    CompoundTag hiveSnapshot = hive.save(new CompoundTag(), level.registryAccess());
                    com.alex.mycelialmind.entity.ColonySymbiontEntity symbiont = null;
                    SporelingEntity hostileMob = null;
                    PurifierGrenadeProjectile grenade = null;

                    try {
                        level.setBlockAndUpdate(floorPos, Blocks.STONE.defaultBlockState());
                        symbiont = ModEntities.COLONY_SYMBIONT.get().create(level);
                        helper.assertTrue(symbiont != null, "ColonySymbiontEntity must construct.");
                        symbiont.moveTo(
                                floorPos.getX() + 0.5D, floorPos.getY() + 1.0D, floorPos.getZ() + 0.5D, 0.0F, 0.0F);
                        level.addFreshEntity(symbiont);
                        helper.assertTrue(
                                level.getEntity(symbiont.getUUID()) == symbiont,
                                "Symbiont must be indexed before the grenade pulse");

                        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
                        float initialHp = symbiont.getHealth();
                        boolean playerHurt = symbiont.hurt(level.damageSources().playerAttack(player), 6.0F);
                        helper.assertTrue(
                                !playerHurt && symbiont.getHealth() == initialHp,
                                "Player friendly fire against ColonySymbiontEntity must be canceled.");

                        NeutralizingSporeProjectile spore = new NeutralizingSporeProjectile(level, player);
                        boolean sporeHurt = symbiont.hurt(level.damageSources().thrown(spore, player), 6.0F);
                        helper.assertTrue(
                                !sporeHurt && symbiont.getHealth() == initialHp,
                                "NeutralizingSporeProjectile friendly fire against ColonySymbiontEntity must be canceled.");

                        boolean sporeRotApplied =
                                symbiont.addEffect(new MobEffectInstance(ModEffects.SPORE_ROT, 100, 0));
                        helper.assertTrue(
                                !sporeRotApplied && !symbiont.hasEffect(ModEffects.SPORE_ROT),
                                "ColonySymbiontEntity must resist SPORE_ROT.");

                        symbiont.setHealth(4.0F);
                        hive.addThreatPenalty(80.0D);
                        symbiont.addEffect(new MobEffectInstance(ModEffects.MYCELIAL_INFECTION, 200, 0));
                        boolean converted = DamageTelemetryTracker.tryConvertInfectedMob(level, symbiont, true);
                        helper.assertTrue(
                                !converted && symbiont.isAlive(),
                                "ColonySymbiontEntity must never undergo infection conversion.");

                        grenade = new PurifierGrenadeProjectile(level, player);
                        grenade.setPos(floorPos.getX() + 0.5D, floorPos.getY() + 1.15D, floorPos.getZ() + 0.5D);
                        grenade.setDeltaMovement(0.0D, -0.5D, 0.0D);
                        level.addFreshEntity(grenade);
                        for (int t = 0; t < 5 && !grenade.isRemoved(); t++) {
                            grenade.tick();
                        }
                        helper.assertTrue(
                                symbiont.getHealth() > 4.0F && !symbiont.hasEffect(ModEffects.MYCELIAL_INFECTION),
                                "PurifierGrenadeProjectile pulse must heal ColonySymbiontEntity and cure MYCELIAL_INFECTION.");

                        hostileMob = ModEntities.SPORELING.get().create(level);
                        helper.assertTrue(hostileMob != null, "SporelingEntity must construct.");
                        hostileMob.moveTo(
                                floorPos.getX() + 2.5D, floorPos.getY() + 1.0D, floorPos.getZ() + 0.5D, 0.0F, 0.0F);
                        level.addFreshEntity(hostileMob);

                        hostileMob.hurt(level.damageSources().inFire(), 2.0F);
                        helper.assertTrue(
                                HiveBrainBridge.getCombatXp(hostileMob) > 0,
                                "DamageTelemetryTracker must populate HiveBrain MOB_COMBAT_XP.");
                        helper.assertTrue(
                                HiveBrainBridge.getLastAttackStimulus(hostileMob) == StimulusType.FIRE,
                                "DamageTelemetryTracker must populate HiveBrain LAST_ATTACK_STIMULUS.");
                        helper.assertTrue(
                                com.alex.mycelialmind.entity.ai.HiveUtilityEvaluator.evaluateRegroupUtility(hostileMob)
                                        > 0.0F,
                                "HiveUtilityEvaluator must consume HiveBrain combat XP and fire stimulus.");

                    } finally {
                        if (grenade != null && !grenade.isRemoved()) {
                            grenade.discard();
                        }
                        if (hostileMob != null) {
                            hostileMob.discard();
                        }
                        if (symbiont != null) {
                            symbiont.discard();
                        }
                        level.removeBlock(floorPos, false);
                        hive.restoreFromSnapshot(hiveSnapshot, level.registryAccess());
                        releaseArenaChunks(level, forced);
                    }
                })
                .thenSucceed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "colony_dialect_integration")
    public static void colonyDialectConflictClearanceAndScannerIntegrationTest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel overworld = level.getServer().overworld();
        HiveMindSavedData owHive = HiveMindSavedData.get(overworld);
        var saved = com.alex.mycelialmind.colony.SovereignColonySavedData.get(level);
        CompoundTag owHiveSnapshot = owHive.save(new CompoundTag(), overworld.registryAccess());
        CompoundTag colonySnapshot = saved.save(new CompoundTag(), level.registryAccess());
        BlockPos nexusPos = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos source = helper.absolutePos(new BlockPos(5, 2, 2));
        BlockPos target = helper.absolutePos(new BlockPos(8, 2, 2));
        com.alex.mycelialmind.entity.ColonySymbiontEntity teacher = null;
        com.alex.mycelialmind.entity.ColonySymbiontEntity apprentice = null;
        try {
            owHive.resetAll();
            saved.resetAll();
            owHive.recordMatriarchDefeat(overworld.getGameTime());
            for (BlockPos pos : List.of(nexusPos, source, target)) {
                level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
            }
            level.setBlockAndUpdate(nexusPos, ModBlocks.SOVEREIGN_NEXUS.get().defaultBlockState());
            level.setBlockAndUpdate(source, ModBlocks.SYMBIOTIC_NODE.get().defaultBlockState());
            level.setBlockAndUpdate(target, ModBlocks.SYMBIOTIC_NODE.get().defaultBlockState());
            PurificationZoneTracker.get(level).addNode(source, SynapticNodeType.SYMBIOTIC);
            PurificationZoneTracker.get(level).addNode(target, SynapticNodeType.SYMBIOTIC);

            var nexusBe = (com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity) level.getBlockEntity(nexusPos);
            helper.assertTrue(nexusBe != null, "SovereignNexusBlockEntity must exist.");
            nexusBe.enableAdministrativeOverride(level);
            var colony = nexusBe.getOrCreateColony(level);
            colony.replaceLinkedOutposts(List.of(source, target));

            teacher = ModEntities.COLONY_SYMBIONT.get().create(level);
            apprentice = ModEntities.COLONY_SYMBIONT.get().create(level);
            helper.assertTrue(teacher != null && apprentice != null, "ColonySymbiont entities must spawn.");
            teacher.setNexusPos(nexusPos);
            apprentice.setNexusPos(nexusPos);
            teacher.setPos(source.getX() + 0.5D, source.getY() + 1.0D, source.getZ() + 0.5D);
            apprentice.setPos(target.getX() + 0.5D, target.getY() + 1.0D, target.getZ() + 0.5D);
            level.addFreshEntity(teacher);
            level.addFreshEntity(apprentice);
            teacher.syncRosterToColony();
            apprentice.syncRosterToColony();

            UUID testerId = UUID.randomUUID();
            colony.setOwnerId(testerId);
            java.util.List<net.minecraft.network.chat.Component> scannerMessages = new java.util.ArrayList<>();
            var tester =
                    new net.neoforged.neoforge.common.util.FakePlayer(
                            level, new com.mojang.authlib.GameProfile(testerId, "DialectTester")) {
                        @Override
                        public void sendSystemMessage(net.minecraft.network.chat.Component message) {
                            scannerMessages.add(message);
                        }

                        @Override
                        public void displayClientMessage(
                                net.minecraft.network.chat.Component message, boolean actionBar) {
                            scannerMessages.add(message);
                        }
                    };
            tester.setPos(nexusPos.getX() + 0.5D, nexusPos.getY() + 1.0D, nexusPos.getZ() + 0.5D);

            colony.recordDialectEpisode(
                    level, source, com.alex.mycelialmind.colony.ColonySiteHabit.ESCORTED_COURIER, apprentice);
            helper.assertTrue(
                    colony.getDialect(target).teach(com.alex.mycelialmind.colony.ColonySiteHabit.REST_BEFORE_RETURN, 4),
                    "Target outpost must learn call 4 for REST_BEFORE_RETURN.");
            helper.assertTrue(
                    !colony.startDialectLesson(
                            source,
                            target,
                            com.alex.mycelialmind.colony.ColonySiteHabit.ESCORTED_COURIER,
                            4,
                            apprentice.getUUID(),
                            teacher.getUUID(),
                            true),
                    "Colliding call 4 at target must block lesson start before clearance.");

            var clearPayload = new com.alex.mycelialmind.network.SovereignColonyActionPayload(
                    com.alex.mycelialmind.network.SovereignColonyActionPayload.ACTION_CLEAR_DIALECT_CALL,
                    nexusPos,
                    4,
                    new UUID(0L, 0L),
                    target,
                    BlockPos.ZERO);
            com.alex.mycelialmind.network.SovereignColonyActionPayload.applyOnServer(clearPayload, tester);
            helper.assertTrue(
                    colony.getDialect(target).call(com.alex.mycelialmind.colony.ColonySiteHabit.REST_BEFORE_RETURN)
                            == -1,
                    "ACTION_CLEAR_DIALECT_CALL must clear call 4 on target outpost.");

            helper.assertTrue(
                    colony.startDialectLesson(
                            source,
                            target,
                            com.alex.mycelialmind.colony.ColonySiteHabit.ESCORTED_COURIER,
                            4,
                            apprentice.getUUID(),
                            teacher.getUUID(),
                            true),
                    "Lesson with selectable alternative teacher must start once conflict is cleared.");

            ItemStack scanner = new ItemStack(ModItems.BIO_SCANNER.get());
            tester.setItemInHand(InteractionHand.MAIN_HAND, scanner);
            scanner.useOn(new net.minecraft.world.item.context.UseOnContext(
                    tester,
                    InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(source), Direction.UP, source, false)));
            scanner.getItem().interactLivingEntity(scanner, tester, teacher, InteractionHand.MAIN_HAND);
            scanner.getItem().interactLivingEntity(scanner, tester, apprentice, InteractionHand.MAIN_HAND);

            boolean sawOutpostDialect = scannerMessages.stream()
                    .anyMatch(msg ->
                            msg.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tc
                                    && tc.getKey().equals("message.mycelialmind.scanner_outpost_dialect"));
            long roleMessages = scannerMessages.stream()
                    .filter(msg ->
                            msg.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tc
                                    && tc.getKey().equals("message.mycelialmind.scanner_symbiont_dialect_role"))
                    .count();
            helper.assertTrue(
                    sawOutpostDialect && roleMessages == 2L,
                    "BioScannerItem must report outpost dialect and teacher/apprentice lesson roles.");

            var cancelPayload = new com.alex.mycelialmind.network.SovereignColonyActionPayload(
                    com.alex.mycelialmind.network.SovereignColonyActionPayload.ACTION_CANCEL_DIALECT_LESSON,
                    nexusPos,
                    0,
                    new UUID(0L, 0L),
                    BlockPos.ZERO,
                    BlockPos.ZERO);
            com.alex.mycelialmind.network.SovereignColonyActionPayload.applyOnServer(cancelPayload, tester);
            helper.assertTrue(
                    colony.getDialectLesson() == null,
                    "ACTION_CANCEL_DIALECT_LESSON must clear active lesson cleanly.");

            com.alex.mycelialmind.colony.ColonyDialectCallDirector.playSequence(level, target, 4);
            helper.assertTrue(
                    ModSounds.COLONY_DIALECT_TONE_1.get() != null
                            && ModSounds.COLONY_DIALECT_TONE_2.get() != null
                            && ModSounds.COLONY_DIALECT_TONE_3.get() != null,
                    "Dedicated Colony Dialect tone sounds must be registered.");
            helper.succeed();
        } finally {
            if (teacher != null) {
                teacher.discard();
            }
            if (apprentice != null) {
                apprentice.discard();
            }
            PurificationZoneTracker.get(level).removeNode(source);
            PurificationZoneTracker.get(level).removeNode(target);
            for (BlockPos pos : List.of(nexusPos, source, target)) {
                level.removeBlock(pos, false);
                level.removeBlock(pos.below(), false);
            }
            saved.restoreFromSnapshot(colonySnapshot, level.registryAccess());
            owHive.restoreFromSnapshot(owHiveSnapshot, overworld.registryAccess());
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "ecosystem_purpose")
    public static void ecosystemPurposeLayersAllWorkInRuntime(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel overworld = level.getServer().overworld();
        HiveMindSavedData owHive = HiveMindSavedData.get(overworld);
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        var saved = com.alex.mycelialmind.colony.SovereignColonySavedData.get(level);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        CompoundTag owSnapshot = owHive.save(new CompoundTag(), overworld.registryAccess());
        CompoundTag hiveSnapshot = hive.save(new CompoundTag(), level.registryAccess());
        CompoundTag colonySnapshot = saved.save(new CompoundTag(), level.registryAccess());

        BlockPos origin = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos latticePos = origin.offset(1, 0, 0);
        BlockPos pillarPos = origin.offset(3, 0, 0);
        BlockPos amberPos = origin.offset(6, 0, 0);
        BlockPos benchPos = amberPos.east();
        BlockPos pylonPos = origin.offset(6, 0, 4);
        BlockPos stonePos = origin.offset(1, 0, 4);
        BlockPos bloomPos = stonePos.above();
        BlockPos symNodePos = origin.offset(3, 0, 4);
        BlockPos nexusPos = origin.offset(8, 0, 4);
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, 0, 12, 0, 8);
        List<BlockPos> placedBlocks = new java.util.ArrayList<>();
        List<net.minecraft.world.entity.Entity> spawnedEntities = new java.util.ArrayList<>();

        try {
            owHive.resetAll();
            hive.resetAll();
            saved.resetAll();
            tracker.clearAll();
            owHive.recordMatriarchDefeat(overworld.getGameTime());

            // 1. Layer 1: Living Architecture
            level.setBlockAndUpdate(
                    latticePos, ModBlocks.BIO_CHITIN_LATTICE.get().defaultBlockState());
            placedBlocks.add(latticePos);
            NeutralizingSporeProjectile spore =
                    new NeutralizingSporeProjectile(ModEntities.NEUTRALIZING_SPORE.get(), level);
            AcidSpitProjectile acid = new AcidSpitProjectile(ModEntities.ACID_SPIT.get(), level);
            ChitinBruteEntity brute = ModEntities.CHITIN_BRUTE.get().create(level);
            helper.assertTrue(brute != null, "ChitinBrute must instantiate.");
            spawnedEntities.add(spore);
            spawnedEntities.add(acid);
            spawnedEntities.add(brute);
            BlockState latticeState = level.getBlockState(latticePos);
            helper.assertTrue(
                    latticeState
                            .getCollisionShape(
                                    level, latticePos, net.minecraft.world.phys.shapes.CollisionContext.of(spore))
                            .isEmpty(),
                    "BIO_CHITIN_LATTICE must allow purifying projectiles to pass.");
            helper.assertFalse(
                    latticeState
                            .getCollisionShape(
                                    level, latticePos, net.minecraft.world.phys.shapes.CollisionContext.of(acid))
                            .isEmpty(),
                    "BIO_CHITIN_LATTICE must block hostile Acid Spit.");
            helper.assertFalse(
                    latticeState
                            .getCollisionShape(
                                    level, latticePos, net.minecraft.world.phys.shapes.CollisionContext.of(brute))
                            .isEmpty(),
                    "BIO_CHITIN_LATTICE must block hostile mobs.");

            helper.assertFalse(
                    CreepingMyceliumBlock.canInfect(
                            ModBlocks.MYCELIAL_ARCH_BRICK.get().defaultBlockState()),
                    "MYCELIAL_ARCH_BRICK must resist Creeping Mycelium spread.");
            helper.assertFalse(
                    CreepingMyceliumBlock.canInfect(
                            ModBlocks.REINFORCED_BIO_BARRIER.get().defaultBlockState()),
                    "REINFORCED_BIO_BARRIER must resist Creeping Mycelium spread.");
            helper.assertFalse(
                    com.alex.mycelialmind.world.DimensionalHomeostasisEngine.isForeignBlockId(
                            "mycelialmind", "reinforced_bio_barrier", false, false, false),
                    "REINFORCED_BIO_BARRIER must not be flagged as foreign tissue in deep_mycelium.");

            level.setBlockAndUpdate(pillarPos, ModBlocks.CHITIN_PILLAR.get().defaultBlockState());
            placedBlocks.add(pillarPos);

            UUID testerId = UUID.randomUUID();
            var tester = new net.neoforged.neoforge.common.util.FakePlayer(
                    level, new com.mojang.authlib.GameProfile(testerId, "EcosystemTester")) {};
            tester.setPos(pillarPos.getX() + 0.5D, pillarPos.getY() + 1.0D, pillarPos.getZ() + 0.5D);
            helper.assertTrue(
                    com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.isPlayerSilenced(level, tester),
                    "CHITIN_PILLAR must silence nearby player mycorrhizal vibrations.");

            level.setBlockAndUpdate(
                    amberPos, ModBlocks.LUMINESCENT_AMBER_VEIN.get().defaultBlockState());
            placedBlocks.add(amberPos);
            int isolatedSignal = level.getBlockState(amberPos).getAnalogOutputSignal(level, amberPos);
            level.setBlockAndUpdate(
                    benchPos, ModBlocks.SYNAPTIC_RESEARCH_BENCH.get().defaultBlockState());
            placedBlocks.add(benchPos);
            SynapticBenchBlockEntity benchBe = (SynapticBenchBlockEntity) level.getBlockEntity(benchPos);
            helper.assertTrue(
                    benchBe != null && benchBe.getEffectiveLabTier() == 2,
                    "Adjacent LUMINESCENT_AMBER_VEIN must grant +1 effective lab tier to SynapticBench.");
            int boostedSignal = level.getBlockState(amberPos).getAnalogOutputSignal(level, amberPos);
            helper.assertTrue(
                    isolatedSignal == 7 && boostedSignal == 15,
                    "LUMINESCENT_AMBER_VEIN comparator must step from 7 to 15 next to anchored stations.");

            level.setBlockAndUpdate(pylonPos, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
            BlockPos pylonAmber = pylonPos.east();
            BlockPos pylonBarrierA = pylonPos.west();
            BlockPos pylonBarrierB = pylonPos.north();
            level.setBlockAndUpdate(
                    pylonAmber, ModBlocks.LUMINESCENT_AMBER_VEIN.get().defaultBlockState());
            level.setBlockAndUpdate(
                    pylonBarrierA, ModBlocks.REINFORCED_BIO_BARRIER.get().defaultBlockState());
            level.setBlockAndUpdate(
                    pylonBarrierB, ModBlocks.REINFORCED_BIO_BARRIER.get().defaultBlockState());
            placedBlocks.addAll(List.of(pylonPos, pylonAmber, pylonBarrierA, pylonBarrierB));
            com.alex.mycelialmind.block.PurificationPylonBlock.syncAdjacentArchitectureBonus(level, pylonPos, tracker);
            int expectedPylonRadius = MycelialConfig.PYLON_PURIFICATION_RADIUS.get()
                    + com.alex.mycelialmind.hive.EcosystemPurposeEngine.AMBER_PYLON_BONUS_RADIUS
                    + com.alex.mycelialmind.hive.EcosystemPurposeEngine.BARRIER_PYLON_BONUS_RADIUS;
            helper.assertTrue(
                    tracker.getPylonRadius(pylonPos) == expectedPylonRadius,
                    "Pylon adjacent to Amber Vein + 2 Barriers must gain +7m bonus radius.");

            level.setBlockAndUpdate(stonePos, ModBlocks.MYCELIAL_STONE.get().defaultBlockState());
            level.setBlockAndUpdate(
                    bloomPos,
                    ModBlocks.RECLAIMED_BLOOM
                            .get()
                            .defaultBlockState()
                            .setValue(com.alex.mycelialmind.block.ReclaimedBloomBlock.PALETTE, 1)
                            .setValue(com.alex.mycelialmind.block.ReclaimedBloomBlock.MATURE, false));
            placedBlocks.addAll(List.of(stonePos, bloomPos));
            ((com.alex.mycelialmind.block.MycelialStoneBlock) ModBlocks.MYCELIAL_STONE.get())
                    .randomTick(level.getBlockState(stonePos), level, stonePos, level.random);
            helper.assertTrue(
                    level.getBlockState(bloomPos).getValue(com.alex.mycelialmind.block.ReclaimedBloomBlock.MATURE),
                    "MYCELIAL_STONE randomTick must mature immature Reclaimed Bloom above it.");

            // 2. Layer 2: Reclaimed Bloom Sanctuary Auras
            com.alex.mycelialmind.entity.ColonySymbiontEntity worker =
                    ModEntities.COLONY_SYMBIONT.get().create(level);
            helper.assertTrue(worker != null, "ColonySymbiont must instantiate.");
            spawnedEntities.add(worker);
            worker.setPos(bloomPos.getX() + 1.0D, bloomPos.getY(), bloomPos.getZ() + 0.5D);
            worker.setFatigue(45.0F);
            worker.setMorale(55.0F);
            level.addFreshEntity(worker);
            com.alex.mycelialmind.block.ReclaimedBloomBlock.emitSanctuaryAura(level, bloomPos, 1);
            helper.assertTrue(
                    worker.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST),
                    "Melee Reclaimed Bloom aura must grant Strength I to nearby ColonySymbiont.");
            helper.assertTrue(
                    worker.getFatigue() < 45.0F && worker.getMorale() > 55.0F,
                    "Reclaimed Bloom aura must relieve fatigue and lift morale.");

            com.alex.mycelialmind.block.ReclaimedBloomBlock.emitSanctuaryAura(level, bloomPos, 0);
            helper.assertTrue(
                    worker.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION),
                    "Base Reclaimed Bloom aura must grant Regeneration I.");
            com.alex.mycelialmind.block.ReclaimedBloomBlock.emitSanctuaryAura(level, bloomPos, 5);
            helper.assertTrue(
                    worker.hasEffect(ModEffects.SYNAPTIC_INSIGHT),
                    "Magic Reclaimed Bloom aura must grant Synaptic Insight.");

            // 3. Layer 3: Surplus Items Diegetic Uses
            hive.recordStimulus(StimulusType.MELEE, 100.0D, level.getGameTime());
            double threatBeforeEngram = hive.getThreatLevel();
            ItemStack engramStack = com.alex.mycelialmind.item.FieldEngramItem.createStack(
                    com.alex.mycelialmind.hive.FieldEngramId.OUTBREAK_SIGNAL);
            tester.setItemInHand(InteractionHand.MAIN_HAND, engramStack.copyWithCount(2));
            tester.getItemInHand(InteractionHand.MAIN_HAND).use(level, tester, InteractionHand.MAIN_HAND);
            tester.getItemInHand(InteractionHand.MAIN_HAND).use(level, tester, InteractionHand.MAIN_HAND);
            helper.assertTrue(
                    tester.totalExperience >= com.alex.mycelialmind.hive.EcosystemPurposeEngine.DUPLICATE_ENGRAM_XP,
                    "Duplicate FieldEngram must distill XP.");
            helper.assertTrue(
                    tester.hasEffect(ModEffects.SYNAPTIC_INSIGHT),
                    "Duplicate FieldEngram must grant Synaptic Insight.");
            helper.assertTrue(
                    hive.getThreatLevel() < threatBeforeEngram, "Duplicate FieldEngram must lower Hive threat.");

            level.setBlockAndUpdate(symNodePos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(symNodePos, ModBlocks.SYMBIOTIC_NODE.get().defaultBlockState());
            placedBlocks.addAll(List.of(symNodePos.below(), symNodePos));
            tracker.addNode(symNodePos, SynapticNodeType.SYMBIOTIC);
            SynapticNodeBlockEntity symBe = (SynapticNodeBlockEntity) level.getBlockEntity(symNodePos);
            helper.assertTrue(symBe != null, "SynapticNodeBlockEntity must exist.");
            symBe.setSymbioticStability(35);
            com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.setTravelCooldown(
                    level, tester.getUUID(), level.getServer().overworld().getGameTime() + 400L);
            ItemStack echoStack = new ItemStack(ModItems.NEURAL_ECHO_CORE.get(), 2);
            tester.setItemInHand(InteractionHand.MAIN_HAND, echoStack);
            level.getBlockState(symNodePos)
                    .useItemOn(
                            echoStack,
                            level,
                            tester,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(symNodePos), Direction.UP, symNodePos, false));
            helper.assertTrue(
                    symBe.getSymbioticStability() == 100
                            && com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.getTravelCooldownRemaining(
                                            level,
                                            tester.getUUID(),
                                            level.getServer().overworld().getGameTime())
                                    == 0L,
                    "NEURAL_ECHO_CORE must restore Symbiotic Node stability to 100% and clear travel cooldown.");

            BlockPos cystSouth = pylonPos.south();
            level.setBlockAndUpdate(cystSouth, ModBlocks.ANTIBODY_CYST.get().defaultBlockState());
            placedBlocks.add(cystSouth);
            com.alex.mycelialmind.block.PurificationPylonBlock.triggerHiveHeartOverload(
                    level, pylonPos, tester, new ItemStack(ModItems.HIVE_HEART.get()));
            helper.assertFalse(
                    level.getBlockState(cystSouth).is(ModBlocks.ANTIBODY_CYST.get()),
                    "HIVE_HEART overload pulse on Pylon must purge nearby Antibody Cysts.");

            level.setBlockAndUpdate(nexusPos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(nexusPos, ModBlocks.SOVEREIGN_NEXUS.get().defaultBlockState());
            placedBlocks.addAll(List.of(nexusPos.below(), nexusPos));
            var nexusBe = (com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity) level.getBlockEntity(nexusPos);
            helper.assertTrue(nexusBe != null, "Nexus BE must exist.");
            nexusBe.enableAdministrativeOverride(level);
            var colony = nexusBe.getOrCreateColony(level);
            worker.setPos(nexusPos.getX() + 1.5D, nexusPos.getY(), nexusPos.getZ() + 0.5D);
            worker.setFatigue(50.0F);
            int xpBefore = worker.getWorkerXp();
            ItemStack essStack = new ItemStack(ModItems.OVERMIND_ESSENCE.get(), 2);
            tester.setItemInHand(InteractionHand.MAIN_HAND, essStack);
            level.getBlockState(nexusPos)
                    .useItemOn(
                            essStack,
                            level,
                            tester,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(nexusPos), Direction.UP, nexusPos, false));
            helper.assertTrue(
                    worker.getWorkerXp()
                                    >= xpBefore
                                            + com.alex.mycelialmind.hive.EcosystemPurposeEngine
                                                    .OVERMIND_ESSENCE_SYMBIONT_XP
                            && worker.getFatigue() == 0.0F
                            && colony.getDomainXp() >= 15,
                    "OVERMIND_ESSENCE on Sovereign Nexus must grant Sovereign Grace XP and full worker recovery.");

            // 4. Layer 4: Mob Counterplay
            brute.setPos(pillarPos.getX() - 0.9D, pillarPos.getY(), pillarPos.getZ() + 0.5D);
            brute.setYRot(-90.0F);
            brute.setDeltaMovement(0.6D, 0.0D, 0.0D);
            level.addFreshEntity(brute);
            boolean stunned =
                    com.alex.mycelialmind.entity.ai.BruteChargeGoal.checkAndApplyBarrierCollision(level, brute);
            helper.assertTrue(
                    stunned
                            && brute.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN)
                            && brute.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS),
                    "ChitinBrute charging into CHITIN_PILLAR must suffer collision stun.");

            com.alex.mycelialmind.entity.PyroShroomEntity pyro =
                    ModEntities.PYRO_SHROOM.get().create(level);
            helper.assertTrue(pyro != null, "PyroShroom must instantiate.");
            spawnedEntities.add(pyro);
            pyro.setPos(origin.getX() + 4.5D, origin.getY(), origin.getZ() + 1.5D);
            level.addFreshEntity(pyro);
            pyro.igniteFuse(30);
            helper.assertTrue(
                    pyro.tryDefuseFuse(level)
                            && !pyro.isPrimed()
                            && pyro.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS),
                    "PyroShroom tryDefuseFuse must extinguish fuse and apply Weakness.");
            boolean droppedAmber = !level.getEntitiesOfClass(
                            net.minecraft.world.entity.item.ItemEntity.class,
                            pyro.getBoundingBox().inflate(3.0D),
                            ie -> ie.getItem()
                                    .is(ModBlocks.LUMINESCENT_AMBER_VEIN.get().asItem()))
                    .isEmpty();
            helper.assertTrue(droppedAmber, "Defusing PyroShroom must drop a luminescent_amber_vein.");

            BlockPos pyroCystPos = pyro.blockPosition().east();
            level.setBlockAndUpdate(pyroCystPos, ModBlocks.ANTIBODY_CYST.get().defaultBlockState());
            placedBlocks.add(pyroCystPos);
            helper.assertTrue(
                    pyro.cauterizeNearbyTissue(level) >= 1
                            && !level.getBlockState(pyroCystPos).is(ModBlocks.ANTIBODY_CYST.get()),
                    "PyroShroom detonation must cauterize adjacent Antibody Cysts.");

            level.setBlockAndUpdate(pylonPos, Blocks.AIR.defaultBlockState());
            tracker.removePylon(pylonPos);

            ColonyWardenEntity warden = ModEntities.COLONY_WARDEN.get().create(level);
            SporelingEntity wingman = ModEntities.SPORELING.get().create(level);
            helper.assertTrue(warden != null && wingman != null, "Warden and Sporeling must instantiate.");
            spawnedEntities.add(warden);
            spawnedEntities.add(wingman);
            warden.setHiveStrain(com.alex.mycelialmind.hive.HiveStrain.ORTHODOX);
            wingman.setHiveStrain(com.alex.mycelialmind.hive.HiveStrain.ORTHODOX);
            warden.setPos(origin.getX() + 1.5D, origin.getY() + 3.0D, origin.getZ() + 1.5D);
            wingman.setPos(origin.getX() + 3.0D, origin.getY() + 3.0D, origin.getZ() + 1.5D);
            level.addFreshEntity(warden);
            level.addFreshEntity(wingman);
            warden.tickCount = com.alex.mycelialmind.hive.EcosystemPurposeEngine.WARDEN_AURA_INTERVAL_TICKS;
            warden.aiStep();
            helper.assertTrue(
                    wingman.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE),
                    "Non-desynced ColonyWarden must project Resistance I aura to nearby allies.");
            wingman.removeEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE);
            warden.triggerDesync(80);
            warden.tickCount = com.alex.mycelialmind.hive.EcosystemPurposeEngine.WARDEN_AURA_INTERVAL_TICKS * 2;
            warden.aiStep();
            helper.assertFalse(
                    wingman.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE),
                    "Desynced ColonyWarden must NOT project Resistance I aura.");

            LeechParasiteEntity leech1 = ModEntities.LEECH_PARASITE.get().create(level);
            LeechParasiteEntity leech2 = ModEntities.LEECH_PARASITE.get().create(level);
            helper.assertTrue(leech1 != null && leech2 != null, "LeechParasites must instantiate.");
            spawnedEntities.add(leech1);
            spawnedEntities.add(leech2);
            tester.addEffect(new net.minecraft.world.effect.MobEffectInstance(ModEffects.MYCELIAL_INFECTION, 300, 1));
            leech1.die(level.damageSources().playerAttack(tester));
            var afterOne = tester.getEffect(ModEffects.MYCELIAL_INFECTION);
            helper.assertTrue(
                    afterOne != null && afterOne.getAmplifier() == 0,
                    "Killing first LeechParasite must downgrade MYCELIAL_INFECTION from amp 1 to 0.");
            leech2.die(level.damageSources().playerAttack(tester));
            helper.assertFalse(
                    tester.hasEffect(ModEffects.MYCELIAL_INFECTION),
                    "Killing second LeechParasite must remove remaining MYCELIAL_INFECTION.");

            helper.succeed();
        } finally {
            for (net.minecraft.world.entity.Entity e : spawnedEntities) {
                if (e != null && !e.isRemoved()) {
                    e.discard();
                }
            }
            for (var ie : level.getEntitiesOfClass(
                    net.minecraft.world.entity.item.ItemEntity.class, new AABB(origin).inflate(16.0D))) {
                ie.discard();
            }
            tracker.clearAll();
            for (BlockPos p : placedBlocks) {
                level.removeBlock(p, false);
            }
            saved.restoreFromSnapshot(colonySnapshot, level.registryAccess());
            hive.restoreFromSnapshot(hiveSnapshot, level.registryAccess());
            owHive.restoreFromSnapshot(owSnapshot, overworld.registryAccess());
            releaseArenaChunks(level, forcedChunks);
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "acquisition_difficulty")
    public static void acquisitionDifficultyAndMaintenanceWorkInRuntime(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var campaign = com.alex.mycelialmind.hive.HiveCampaignProgressData.get(level);
        var campaignSnapshot = campaign.save(new CompoundTag(), level.registryAccess());
        campaign.restore(new CompoundTag());
        ServerLevel overworld = level.getServer().overworld();
        HiveMindSavedData owHive = HiveMindSavedData.get(overworld);
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        var saved = com.alex.mycelialmind.colony.SovereignColonySavedData.get(level);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        CompoundTag owSnapshot = owHive.save(new CompoundTag(), overworld.registryAccess());
        CompoundTag hiveSnapshot = hive.save(new CompoundTag(), level.registryAccess());
        CompoundTag colonySnapshot = saved.save(new CompoundTag(), level.registryAccess());

        BlockPos origin = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos pylonPos = origin.offset(1, 0, 1);
        BlockPos turretPos = origin.offset(4, 0, 1);
        BlockPos benchPos = origin.offset(7, 0, 1);
        BlockPos mycPos = origin.offset(1, 0, 4);
        BlockPos barrierPos = origin.offset(4, 0, 4);
        BlockPos riftPos = barrierPos.above();
        BlockPos bloomBasePos = origin.offset(7, 0, 4);
        BlockPos bloomPos = bloomBasePos.above();
        BlockPos bloomAmberPos = bloomPos.east();
        BlockPos bulbPos = origin.offset(10, 0, 4);

        List<ChunkPos> forcedChunks = forceArenaChunks(helper, 0, 14, 0, 8);
        List<BlockPos> placedBlocks = new java.util.ArrayList<>();
        List<net.minecraft.world.entity.Entity> spawnedEntities = new java.util.ArrayList<>();
        var survival = new net.neoforged.neoforge.common.util.FakePlayer(
                level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "AcqSurvivalTester")) {};
        Player creative = helper.makeMockPlayer(GameType.CREATIVE);

        try {
            owHive.resetAll();
            hive.resetAll();
            saved.resetAll();
            tracker.clearAll();
            survival.getInventory().clearContent();
            survival.getData(ModAttachments.DISCOVERY).deserializeNBT(level.registryAccess(), new CompoundTag());

            // 1. Progressive Act / Hive Core Gates + Creative Bypass
            level.setBlockAndUpdate(pylonPos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(pylonPos, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
            placedBlocks.addAll(List.of(pylonPos.below(), pylonPos));
            var focus = (MonumentFocusBlockEntity) level.getBlockEntity(pylonPos);
            helper.assertTrue(focus != null, "MonumentFocusBlockEntity must exist.");

            helper.assertFalse(
                    focus.tryUpgrade(new ItemStack(ModItems.SYNAPTIC_CORE.get()), survival),
                    "Survival cannot upgrade Pylon to T2 during Act I (DORMANT).");
            helper.assertTrue(
                    focus.tryUpgrade(new ItemStack(ModItems.SYNAPTIC_CORE.get()), creative),
                    "Creative must bypass Pylon Act II gate.");

            // Fresh T1 pylon for Act II / HiveCore gate verification
            level.removeBlock(pylonPos, false);
            level.setBlockAndUpdate(pylonPos, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
            focus = (MonumentFocusBlockEntity) level.getBlockEntity(pylonPos);
            helper.assertTrue(focus != null && focus.getTier() == 1, "Reset pylon starts at Tier 1.");

            hive.promoteHighestTier(HiveProgressionTier.AWAKENED);
            helper.assertTrue(
                    focus.tryUpgrade(new ItemStack(ModItems.SYNAPTIC_CORE.get()), survival),
                    "Act II (AWAKENED) must unlock Pylon Tier 2.");
            helper.assertFalse(
                    focus.tryUpgrade(new ItemStack(ModItems.OVERMIND_ESSENCE.get()), survival),
                    "Act II alone must still block Pylon Tier 3 until Act III or Hive Core defeat.");

            survival.getData(ModAttachments.DISCOVERY)
                    .recordMilestone(ProgressionGoalEngine.MILESTONE_HIVE_CORE_DEFEATED);
            helper.assertTrue(
                    focus.tryUpgrade(new ItemStack(ModItems.OVERMIND_ESSENCE.get()), survival),
                    "Defeating Hive Core must unlock Pylon Tier 3 early.");
            survival.getData(ModAttachments.DISCOVERY).deserializeNBT(level.registryAccess(), new CompoundTag());
            hive.resetAll();

            // 2. Synaptic Bench Gates (Mutagen/Serum in Act I, Chimera Ovum, Bloom Duplication)
            level.setBlockAndUpdate(
                    benchPos, ModBlocks.SYNAPTIC_RESEARCH_BENCH.get().defaultBlockState());
            placedBlocks.add(benchPos);
            var bench = (SynapticBenchBlockEntity) level.getBlockEntity(benchPos);
            helper.assertTrue(bench != null, "SynapticBenchBlockEntity must exist.");
            ItemStack sample = new ItemStack(ModItems.GENETIC_SAMPLE.get());
            sample.set(ModDataComponents.TRAIT_ID.get(), AdaptationTrait.MELEE_THORNS.id());
            bench.getInventory().setStackInSlot(SynapticBenchBlockEntity.SLOT_SAMPLE, sample.copy());
            bench.getInventory()
                    .setStackInSlot(
                            SynapticBenchBlockEntity.SLOT_BIOMASS, new ItemStack(ModItems.MYCELIAL_BIOMASS.get()));
            bench.getInventory()
                    .setStackInSlot(
                            SynapticBenchBlockEntity.SLOT_CATALYST, new ItemStack(ModItems.SYNAPTIC_CORE.get()));
            helper.assertTrue(
                    bench.computeSynthesisDetails().output().isEmpty(),
                    "Bench T1 in Act I must block Symbiotic Mutagen synthesis.");

            bench.getInventory()
                    .setStackInSlot(
                            SynapticBenchBlockEntity.SLOT_SAMPLE, new ItemStack(ModItems.RECLAIMED_BLOOM_MELEE.get()));
            bench.getInventory().setStackInSlot(SynapticBenchBlockEntity.SLOT_CATALYST, ItemStack.EMPTY);
            helper.assertTrue(
                    bench.computeSynthesisDetails().output().isEmpty(),
                    "Bench T1 in Act I must block Reclaimed Bloom duplication.");

            hive.promoteHighestTier(HiveProgressionTier.AWAKENED);
            bench.getInventory().setStackInSlot(SynapticBenchBlockEntity.SLOT_SAMPLE, sample.copy());
            bench.getInventory()
                    .setStackInSlot(
                            SynapticBenchBlockEntity.SLOT_CATALYST, new ItemStack(ModItems.SYNAPTIC_CORE.get()));
            helper.assertTrue(
                    bench.computeSynthesisDetails().output().is(ModItems.SYMBIOTIC_MUTAGEN.get()),
                    "Act II (AWAKENED) must unlock Symbiotic Mutagen synthesis.");

            // 3. Amber Crystallization & Rift Catalyst Gating
            hive.resetAll();
            tracker.addPylon(pylonPos);
            focus.setPurificationCharge(com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.PYLON_MAX_CHARGE);
            level.setBlockAndUpdate(mycPos, ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState());
            placedBlocks.add(mycPos);
            survival.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.AMETHYST_SHARD, 2));
            var amberAct1 = level.getBlockState(mycPos)
                    .useItemOn(
                            survival.getMainHandItem(),
                            level,
                            survival,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(mycPos), Direction.UP, mycPos, false));
            helper.assertFalse(
                    amberAct1.consumesAction(), "Amber crystallization must be blocked in Act I for survival.");

            hive.promoteHighestTier(HiveProgressionTier.AWAKENED);
            var amberNoSpore = level.getBlockState(mycPos)
                    .useItemOn(
                            survival.getMainHandItem(),
                            level,
                            survival,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(mycPos), Direction.UP, mycPos, false));
            helper.assertFalse(
                    amberNoSpore.consumesAction(),
                    "Amber crystallization must fail without a Latent Spore in inventory.");

            survival.getInventory().add(new ItemStack(ModItems.LATENT_SPORE.get(), 1));
            var amberSuccess = level.getBlockState(mycPos)
                    .useItemOn(
                            survival.getMainHandItem(),
                            level,
                            survival,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(mycPos), Direction.UP, mycPos, false));
            helper.assertTrue(
                    amberSuccess.consumesAction()
                            && level.getBlockState(mycPos).is(ModBlocks.LUMINESCENT_AMBER_VEIN.get())
                            && survival.getInventory().countItem(ModItems.LATENT_SPORE.get()) == 0,
                    "Amber crystallization must convert mycelium and consume 1 Latent Spore in Act II.");

            hive.resetAll();
            level.setBlockAndUpdate(
                    barrierPos, ModBlocks.REINFORCED_BIO_BARRIER.get().defaultBlockState());
            placedBlocks.addAll(List.of(barrierPos, riftPos));
            ItemStack catalyst = new ItemStack(ModItems.RIFT_CATALYST.get());
            survival.setItemInHand(InteractionHand.MAIN_HAND, catalyst);
            var riftAct1 = catalyst.getItem()
                    .useOn(new net.minecraft.world.item.context.UseOnContext(
                            survival,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(barrierPos), Direction.UP, barrierPos, false)));
            helper.assertFalse(
                    riftAct1.consumesAction() || level.getBlockState(riftPos).is(ModBlocks.MYCELIAL_RIFT.get()),
                    "Rift Catalyst must stay locked in Act I before Act III / Hive Core defeat.");

            hive.promoteHighestTier(HiveProgressionTier.ADAPTIVE);
            var riftWithoutEvidence = catalyst.getItem()
                    .useOn(new net.minecraft.world.item.context.UseOnContext(
                            survival,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(barrierPos), Direction.UP, barrierPos, false)));
            helper.assertFalse(
                    riftWithoutEvidence.consumesAction(), "Act III alone cannot bypass campaign requirements");
            int originalDamage = catalyst.getDamageValue();
            campaign.record(com.alex.mycelialmind.hive.HiveCampaignProgressData.Evidence.SIGNAL_INTERRUPTED);
            var riftWithoutBoss = catalyst.getItem()
                    .useOn(new net.minecraft.world.item.context.UseOnContext(
                            survival,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(barrierPos), Direction.UP, barrierPos, false)));
            helper.assertFalse(
                    riftWithoutBoss.consumesAction(), "Cutting a signal alone does not replace the Core victory");
            helper.assertTrue(
                    catalyst.getDamageValue() == originalDamage && level.isEmptyBlock(riftPos),
                    "Rejected attempts must preserve the catalyst and leave the rift unplaced");
            campaign.restore(new CompoundTag());
            campaign.record(com.alex.mycelialmind.hive.HiveCampaignProgressData.Evidence.HIVE_CORE_DEFEATED);
            var riftWithoutSignal = catalyst.getItem()
                    .useOn(new net.minecraft.world.item.context.UseOnContext(
                            survival,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(barrierPos), Direction.UP, barrierPos, false)));
            helper.assertFalse(
                    riftWithoutSignal.consumesAction(), "Core victory alone does not replace signal interruption");
            helper.assertTrue(
                    catalyst.getDamageValue() == originalDamage && level.isEmptyBlock(riftPos),
                    "The catalyst and rift position remain unchanged when signal evidence is missing");
            campaign.record(com.alex.mycelialmind.hive.HiveCampaignProgressData.Evidence.SIGNAL_INTERRUPTED);
            var riftAct3 = catalyst.getItem()
                    .useOn(new net.minecraft.world.item.context.UseOnContext(
                            survival,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(barrierPos), Direction.UP, barrierPos, false)));
            helper.assertTrue(
                    riftAct3.consumesAction() && level.getBlockState(riftPos).is(ModBlocks.MYCELIAL_RIFT.get()),
                    "Rift Catalyst must open MYCELIAL_RIFT once Act III is reached.");

            level.removeBlock(riftPos, false);
            hive.resetAll();
            campaign.restore(new CompoundTag());
            hive.markDeepMyceliumBreached();
            var restoredRift = catalyst.getItem()
                    .useOn(new net.minecraft.world.item.context.UseOnContext(
                            survival,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(barrierPos), Direction.UP, barrierPos, false)));
            helper.assertTrue(
                    restoredRift.consumesAction()
                            && level.getBlockState(riftPos).is(ModBlocks.MYCELIAL_RIFT.get()),
                    "A historically opened rift remains usable after threat and player evidence are absent");

            // 4. Pylon Charge Drain, Amber Reduction, Depletion Protection Loss, and Hopper Recharge
            hive.resetAll();
            focus.setTier(1);
            focus.setPurificationCharge(0);
            ((com.alex.mycelialmind.block.PurificationPylonBlock) ModBlocks.PURIFICATION_PYLON.get())
                    .tick(level.getBlockState(pylonPos), level, pylonPos, level.random);
            helper.assertTrue(
                    tracker.isPylonDepleted(pylonPos) && !tracker.isProtected(pylonPos),
                    "Depleted Pylon (0 charge) must lose protection radius.");

            var pylonCap = level.getCapability(Capabilities.ItemHandler.BLOCK, pylonPos, Direction.UP);
            helper.assertTrue(pylonCap != null, "Pylon must expose ItemHandler capability.");
            ItemStack rem = pylonCap.insertItem(0, new ItemStack(Items.AMETHYST_SHARD, 2), false);
            helper.assertTrue(
                    rem.getCount() == 1
                            && focus.getPurificationCharge() == 25
                            && !tracker.isPylonDepleted(pylonPos)
                            && tracker.isProtected(pylonPos),
                    "Inserting Amethyst Shard via hopper must recharge Pylon (+25) and restore protection.");

            level.getEntitiesOfClass(MycelialMob.class, new AABB(pylonPos).inflate(36.0D))
                    .forEach(net.minecraft.world.entity.Entity::discard);
            SporelingEntity pylonTarget = ModEntities.SPORELING.get().create(level);
            helper.assertTrue(pylonTarget != null, "Sporeling must instantiate.");
            spawnedEntities.add(pylonTarget);
            pylonTarget.setPos(pylonPos.getX() + 2.0D, pylonPos.getY(), pylonPos.getZ() + 0.5D);
            level.addFreshEntity(pylonTarget);
            int beforeCombatDrain = focus.getPurificationCharge();
            ((com.alex.mycelialmind.block.PurificationPylonBlock) ModBlocks.PURIFICATION_PYLON.get())
                    .tick(level.getBlockState(pylonPos), level, pylonPos, level.random);
            helper.assertTrue(
                    focus.getPurificationCharge() == beforeCombatDrain - 2,
                    "Purifying a mob must drain 2 Pylon charge without Amber conduit.");

            BlockPos pylonAmberPos = pylonPos.east();
            level.setBlockAndUpdate(
                    pylonAmberPos, ModBlocks.LUMINESCENT_AMBER_VEIN.get().defaultBlockState());
            placedBlocks.add(pylonAmberPos);
            int beforeAmberCombat = focus.getPurificationCharge();
            ((com.alex.mycelialmind.block.PurificationPylonBlock) ModBlocks.PURIFICATION_PYLON.get())
                    .tick(level.getBlockState(pylonPos), level, pylonPos, level.random);
            helper.assertTrue(
                    focus.getPurificationCharge() == beforeAmberCombat - 1,
                    "Adjacent Amber conduit must halve Pylon combat drain to 1.");
            pylonTarget.discard();
            level.getEntitiesOfClass(MycelialMob.class, new AABB(pylonPos).inflate(36.0D))
                    .forEach(net.minecraft.world.entity.Entity::discard);

            int beforeAmberIdle = focus.getPurificationCharge();
            int leftoverMobs = level.getEntitiesOfClass(MycelialMob.class, new AABB(pylonPos).inflate(30.0D))
                    .size();
            ((com.alex.mycelialmind.block.PurificationPylonBlock) ModBlocks.PURIFICATION_PYLON.get())
                    .tick(level.getBlockState(pylonPos), level, pylonPos, level.random);
            helper.assertTrue(
                    focus.getPurificationCharge() == beforeAmberIdle,
                    "Adjacent Amber conduit must reduce Pylon idle drain to 0 (charge " + beforeAmberIdle + " -> "
                            + focus.getPurificationCharge() + ", nearbyMobs=" + leftoverMobs + ").");

            // 5. Purification Turret Ammo Consumption, Dry Halt, and Hopper Reload
            level.setBlockAndUpdate(turretPos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(
                    turretPos, ModBlocks.PURIFICATION_TURRET.get().defaultBlockState());
            placedBlocks.addAll(List.of(turretPos.below(), turretPos));
            var turret = (PurificationTurretBlockEntity) level.getBlockEntity(turretPos);
            helper.assertTrue(
                    turret != null
                            && turret.getAmmo()
                                    == com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.TURRET_INITIAL_AMMO,
                    "New Turret must start with 32 ammo.");
            SporelingEntity turretTarget = ModEntities.SPORELING.get().create(level);
            helper.assertTrue(turretTarget != null, "Turret target Sporeling must instantiate.");
            spawnedEntities.add(turretTarget);
            turretTarget.setPos(turretPos.getX() + 3.0D, turretPos.getY(), turretPos.getZ() + 0.5D);
            level.addFreshEntity(turretTarget);
            for (int t = 0; t < 40; t++) {
                PurificationTurretBlockEntity.serverTick(level, turretPos, level.getBlockState(turretPos), turret);
            }
            helper.assertTrue(
                    turret.getAmmo() < com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.TURRET_INITIAL_AMMO,
                    "Firing Turret must consume ammunition.");

            turret.setAmmo(0);
            int projBeforeDry = level.getEntitiesOfClass(
                            NeutralizingSporeProjectile.class, new AABB(turretPos).inflate(8.0D))
                    .size();
            for (int t = 0; t < 40; t++) {
                PurificationTurretBlockEntity.serverTick(level, turretPos, level.getBlockState(turretPos), turret);
            }
            int projAfterDry = level.getEntitiesOfClass(
                            NeutralizingSporeProjectile.class, new AABB(turretPos).inflate(8.0D))
                    .size();
            helper.assertTrue(
                    projAfterDry <= projBeforeDry && turret.getAmmo() == 0, "Turret at 0 ammo must halt firing.");

            var turretCap = level.getCapability(Capabilities.ItemHandler.BLOCK, turretPos, Direction.NORTH);
            helper.assertTrue(turretCap != null, "Turret must expose ItemHandler capability.");
            turretCap.insertItem(0, new ItemStack(ModItems.LATENT_SPORE.get()), false);
            helper.assertTrue(
                    turret.getAmmo() == 16, "Inserting Latent Spore via hopper must reload Turret (+16 ammo).");
            turretTarget.discard();

            // BioScanner telemetry inspects Turret & Pylon safely
            survival.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.BIO_SCANNER.get()));
            helper.assertTrue(
                    survival.getMainHandItem()
                                    .useOn(new net.minecraft.world.item.context.UseOnContext(
                                            survival,
                                            InteractionHand.MAIN_HAND,
                                            new BlockHitResult(
                                                    Vec3.atCenterOf(turretPos), Direction.UP, turretPos, false)))
                                    .consumesAction()
                            && survival.getMainHandItem()
                                    .useOn(new net.minecraft.world.item.context.UseOnContext(
                                            survival,
                                            InteractionHand.MAIN_HAND,
                                            new BlockHitResult(
                                                    Vec3.atCenterOf(pylonPos), Direction.UP, pylonPos, false)))
                                    .consumesAction(),
                    "BioScanner must inspect Turret ammo and Pylon charge.");

            // 6. Reclaimed Bloom Environment & 6-Pulse Exhaustion vs Amber Sustainment
            tracker.clearAll();
            level.setBlockAndUpdate(bloomBasePos, Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(
                    bloomPos,
                    ModBlocks.RECLAIMED_BLOOM
                            .get()
                            .defaultBlockState()
                            .setValue(com.alex.mycelialmind.block.ReclaimedBloomBlock.PALETTE, 1)
                            .setValue(com.alex.mycelialmind.block.ReclaimedBloomBlock.MATURE, true));
            placedBlocks.addAll(List.of(bloomBasePos, bloomPos, bloomAmberPos));

            var ally = ModEntities.COLONY_SYMBIONT.get().create(level);
            helper.assertTrue(ally != null, "ColonySymbiont must instantiate.");
            spawnedEntities.add(ally);
            ally.setPos(bloomPos.getX() + 1.0D, bloomPos.getY(), bloomPos.getZ() + 0.5D);
            level.addFreshEntity(ally);
            com.alex.mycelialmind.block.ReclaimedBloomBlock.emitSanctuaryAura(level, bloomPos, 1);
            helper.assertFalse(
                    ally.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST),
                    "Reclaimed Bloom on bare Stone outside Pylon/Nexus must not radiate sanctuary buffs.");

            level.setBlockAndUpdate(bloomBasePos, ModBlocks.MYCELIAL_STONE.get().defaultBlockState());
            for (int p = 0; p < 5; p++) {
                com.alex.mycelialmind.block.ReclaimedBloomBlock.emitSanctuaryAura(level, bloomPos, 1);
            }
            helper.assertTrue(
                    ally.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST)
                            && level.getBlockState(bloomPos)
                                    .getValue(com.alex.mycelialmind.block.ReclaimedBloomBlock.MATURE),
                    "Bloom on Mycelial Stone must buff allies for up to 5 pulses while staying mature.");
            com.alex.mycelialmind.block.ReclaimedBloomBlock.emitSanctuaryAura(level, bloomPos, 1);
            helper.assertFalse(
                    level.getBlockState(bloomPos).getValue(com.alex.mycelialmind.block.ReclaimedBloomBlock.MATURE),
                    "6th unanchored Bloom pulse must exhaust MATURE state.");

            level.setBlockAndUpdate(
                    bloomAmberPos, ModBlocks.LUMINESCENT_AMBER_VEIN.get().defaultBlockState());
            level.setBlockAndUpdate(
                    bloomPos,
                    level.getBlockState(bloomPos)
                            .setValue(com.alex.mycelialmind.block.ReclaimedBloomBlock.MATURE, true));
            for (int p = 0; p < 7; p++) {
                com.alex.mycelialmind.block.ReclaimedBloomBlock.emitSanctuaryAura(level, bloomPos, 1);
            }
            helper.assertTrue(
                    level.getBlockState(bloomPos).getValue(com.alex.mycelialmind.block.ReclaimedBloomBlock.MATURE),
                    "Adjacent Luminescent Amber Vein must sustain Bloom indefinitely past 6 pulses.");
            ally.discard();

            // 7. Field Risk-Reward Friction (BioExtractor Alert + 50% threshold, Relics Hunger/Weakness, SporeBulb
            // Harvest)
            hive.resetAll();
            SporelingEntity extractTarget = ModEntities.SPORELING.get().create(level);
            SporelingEntity backupWitness = ModEntities.SPORELING.get().create(level);
            helper.assertTrue(extractTarget != null && backupWitness != null, "Sporelings must instantiate.");
            spawnedEntities.add(extractTarget);
            spawnedEntities.add(backupWitness);
            extractTarget.setPos(origin.getX() + 1.5D, origin.getY(), origin.getZ() + 7.0D);
            backupWitness.setPos(origin.getX() + 6.5D, origin.getY(), origin.getZ() + 7.0D);
            survival.setPos(origin.getX() + 2.0D, origin.getY(), origin.getZ() + 7.0D);
            level.addFreshEntity(extractTarget);
            level.addFreshEntity(backupWitness);
            extractTarget.applyHiveTraits(java.util.EnumSet.of(AdaptationTrait.MELEE_THORNS));

            ItemStack ext = new ItemStack(ModItems.BIO_EXTRACTOR.get());
            survival.setItemInHand(InteractionHand.MAIN_HAND, ext);
            extractTarget.setHealth(extractTarget.getMaxHealth() * 0.55F);
            helper.assertFalse(
                    ext.getItem()
                            .interactLivingEntity(ext, survival, extractTarget, InteractionHand.MAIN_HAND)
                            .consumesAction(),
                    "BioExtractor must reject non-primordial target at 55% HP.");
            survival.getCooldowns().removeCooldown(ModItems.BIO_EXTRACTOR.get());
            extractTarget.setHealth(extractTarget.getMaxHealth() * 0.45F);
            double threatBeforeExt = hive.getThreatLevel();
            var extractRes =
                    ext.getItem().interactLivingEntity(ext, survival, extractTarget, InteractionHand.MAIN_HAND);
            helper.assertTrue(
                    extractRes.consumesAction()
                            && hive.getThreatLevel() > threatBeforeExt
                            && backupWitness.getTarget() == survival,
                    "BioExtractor extraction must spike Hive threat and alert nearby MycelialMobs (res=" + extractRes
                            + ", threat=" + threatBeforeExt + "->" + hive.getThreatLevel()
                            + ", target=" + backupWitness.getTarget() + ").");

            survival.getFoodData().setFoodLevel(20);
            survival.removeAllEffects();
            survival.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SYNAPTIC_SUPPRESSOR.get()));
            survival.getCooldowns().removeCooldown(ModItems.SYNAPTIC_SUPPRESSOR.get());
            ModItems.SYNAPTIC_SUPPRESSOR.get().use(level, survival, InteractionHand.MAIN_HAND);
            helper.assertTrue(
                    survival.hasEffect(net.minecraft.world.effect.MobEffects.HUNGER)
                            && survival.getFoodData().getFoodLevel() == 16,
                    "Synaptic Suppressor must apply Hunger and food backlash.");

            survival.getFoodData().setFoodLevel(20);
            survival.removeAllEffects();
            survival.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.OVERMIND_CROWN.get()));
            survival.getCooldowns().removeCooldown(ModItems.OVERMIND_CROWN.get());
            ModItems.OVERMIND_CROWN.get().use(level, survival, InteractionHand.MAIN_HAND);
            helper.assertTrue(
                    survival.hasEffect(net.minecraft.world.effect.MobEffects.HUNGER)
                            && survival.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS)
                            && survival.getFoodData().getFoodLevel() == 16,
                    "Overmind Crown global purge must apply Hunger, Weakness, and food backlash.");

            tracker.clearAll();
            survival.removeAllEffects();
            survival.getInventory().clearContent();
            level.setBlockAndUpdate(bulbPos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(bulbPos, ModBlocks.SPORE_BULB.get().defaultBlockState());
            placedBlocks.addAll(List.of(bulbPos.below(), bulbPos));
            survival.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
            level.getBlockState(bulbPos)
                    .useItemOn(
                            survival.getMainHandItem(),
                            level,
                            survival,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(bulbPos), Direction.UP, bulbPos, false));
            helper.assertTrue(
                    survival.hasEffect(ModEffects.MYCELIAL_INFECTION),
                    "Shearing unprotected SporeBulb without Chitin armor must inflict short MYCELIAL_INFECTION.");

            helper.succeed();
        } finally {
            campaign.restore(campaignSnapshot);
            for (net.minecraft.world.entity.Entity e : spawnedEntities) {
                if (e != null && !e.isRemoved()) {
                    e.discard();
                }
            }
            for (var ie : level.getEntitiesOfClass(
                    net.minecraft.world.entity.item.ItemEntity.class, new AABB(origin).inflate(20.0D))) {
                ie.discard();
            }
            for (var proj :
                    level.getEntitiesOfClass(NeutralizingSporeProjectile.class, new AABB(origin).inflate(20.0D))) {
                proj.discard();
            }
            survival.removeAllEffects();
            survival.getInventory().clearContent();
            survival.getData(ModAttachments.DISCOVERY).deserializeNBT(level.registryAccess(), new CompoundTag());
            survival.getCooldowns().removeCooldown(ModItems.BIO_EXTRACTOR.get());
            survival.getCooldowns().removeCooldown(ModItems.SYNAPTIC_SUPPRESSOR.get());
            survival.getCooldowns().removeCooldown(ModItems.OVERMIND_CROWN.get());
            survival.getCooldowns().removeCooldown(ModItems.BIO_SCANNER.get());
            tracker.clearAll();
            for (BlockPos p : placedBlocks) {
                level.removeBlock(p, false);
            }
            saved.restoreFromSnapshot(colonySnapshot, level.registryAccess());
            hive.restoreFromSnapshot(hiveSnapshot, level.registryAccess());
            owHive.restoreFromSnapshot(owSnapshot, overworld.registryAccess());
            releaseArenaChunks(level, forcedChunks);
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void uxJuiceStationSyncAndTelemetryWorkInRuntime(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos pylonPos = origin;
        BlockPos turretPos = origin.east(2);
        List<BlockPos> placed = List.of(pylonPos.below(), pylonPos, turretPos.below(), turretPos);
        try {
            level.setBlockAndUpdate(pylonPos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(pylonPos, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
            level.setBlockAndUpdate(turretPos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(
                    turretPos, ModBlocks.PURIFICATION_TURRET.get().defaultBlockState());

            var focus = (MonumentFocusBlockEntity) level.getBlockEntity(pylonPos);
            var turret = (PurificationTurretBlockEntity) level.getBlockEntity(turretPos);
            helper.assertTrue(focus != null && turret != null, "Pylon and Turret block entities must exist.");

            focus.setPurificationCharge(15);
            CompoundTag lowPylonTag = focus.getUpdateTag(level.registryAccess());
            helper.assertTrue(
                    lowPylonTag.getInt("PurificationCharge") == 15,
                    "MonumentFocusBlockEntity update tag must sync low charge to client.");
            focus.setPurificationCharge(com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.PYLON_MAX_CHARGE);
            CompoundTag fullPylonTag = focus.getUpdateTag(level.registryAccess());
            helper.assertTrue(
                    fullPylonTag.getInt("PurificationCharge")
                            == com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.PYLON_MAX_CHARGE,
                    "MonumentFocusBlockEntity update tag must still include default/full charge after recharge.");

            turret.setAmmo(5);
            CompoundTag lowTurretTag = turret.getUpdateTag(level.registryAccess());
            helper.assertTrue(
                    lowTurretTag.getInt("TurretAmmo") == 5,
                    "PurificationTurretBlockEntity update tag must sync low ammo to client.");
            turret.setAmmo(com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.TURRET_INITIAL_AMMO);
            CompoundTag restockTurretTag = turret.getUpdateTag(level.registryAccess());
            helper.assertTrue(
                    restockTurretTag.getInt("TurretAmmo")
                            == com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.TURRET_INITIAL_AMMO,
                    "PurificationTurretBlockEntity update tag must still sync default ammo count.");

            var lowVisual = com.alex.mycelialmind.hive.UxJuiceEngine.computePylonVisualState(15, 100);
            var emptyVisual = com.alex.mycelialmind.hive.UxJuiceEngine.computeTurretVisualState(0, 64, false, 2);
            var benchVisual = com.alex.mycelialmind.hive.UxJuiceEngine.computeBenchVisualState(2, true, false);
            helper.assertTrue(
                    lowVisual.speedMultiplier() > 0.0F
                            && (emptyVisual.tintArgb() & 0x00FFFFFF) == 0x00E63946
                            && benchVisual.speedMultiplier() > 2.0F,
                    "UxJuiceEngine station visual states must stay calibrated.");

            helper.assertFalse(
                    com.alex.mycelialmind.util.ClientTooltipHelper.isShiftDown(),
                    "ClientTooltipHelper must safely return false on dedicated server.");
            helper.assertTrue(
                    com.alex.mycelialmind.config.MycelialClientConfig.screenShakeScale() >= 0.0D
                            && com.alex.mycelialmind.config.MycelialClientConfig.statusVignetteEnabled()
                            && com.alex.mycelialmind.config.MycelialClientConfig.uiAudioFeedbackEnabled()
                            && com.alex.mycelialmind.config.MycelialClientConfig.smoothHudBarsEnabled()
                            && Math.abs(com.alex.mycelialmind.config.MycelialClientConfig.fovPulseScale() - 0.55D)
                                    < 1e-6D
                            && com.alex.mycelialmind.config.MycelialClientConfig.reticleCuesEnabled(),
                    "MycelialClientConfig [juice] defaults must be safe and accessible.");

            var withSource = com.alex.mycelialmind.network.JuiceCuePayload.of(
                    com.alex.mycelialmind.hive.UxJuiceEngine.JuiceCueType.BOSS_TELEGRAPH,
                    0.95F,
                    new net.minecraft.world.phys.Vec3(12.5D, 64.0D, -8.25D));
            var withoutSource = com.alex.mycelialmind.network.JuiceCuePayload.of(
                    com.alex.mycelialmind.hive.UxJuiceEngine.JuiceCueType.CARAPACE_BREAK, 1.20F, null);
            io.netty.buffer.ByteBuf buf1 = io.netty.buffer.Unpooled.buffer();
            com.alex.mycelialmind.network.JuiceCuePayload.STREAM_CODEC.encode(buf1, withSource);
            var decoded1 = com.alex.mycelialmind.network.JuiceCuePayload.STREAM_CODEC.decode(buf1);
            buf1.release();
            helper.assertTrue(
                    decoded1.hasSource()
                            && decoded1.resolveType()
                                    == com.alex.mycelialmind.hive.UxJuiceEngine.JuiceCueType.BOSS_TELEGRAPH
                            && Math.abs(decoded1.sourceX() - 12.5D) < 1e-6D
                            && Math.abs(decoded1.sourceZ() + 8.25D) < 1e-6D,
                    "JuiceCuePayload STREAM_CODEC must round-trip positional cues.");

            io.netty.buffer.ByteBuf buf2 = io.netty.buffer.Unpooled.buffer();
            com.alex.mycelialmind.network.JuiceCuePayload.STREAM_CODEC.encode(buf2, withoutSource);
            var decoded2 = com.alex.mycelialmind.network.JuiceCuePayload.STREAM_CODEC.decode(buf2);
            buf2.release();
            helper.assertTrue(
                    !decoded2.hasSource()
                            && decoded2.resolveType()
                                    == com.alex.mycelialmind.hive.UxJuiceEngine.JuiceCueType.CARAPACE_BREAK,
                    "JuiceCuePayload STREAM_CODEC must round-trip non-positional cues.");

            var fakePlayer = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
            com.alex.mycelialmind.network.JuiceCuePayload.sendToPlayer(
                    fakePlayer,
                    com.alex.mycelialmind.hive.UxJuiceEngine.JuiceCueType.PROJECTILE_DEFLECT,
                    0.85F,
                    net.minecraft.world.phys.Vec3.atCenterOf(origin));
            com.alex.mycelialmind.network.JuiceCuePayload.sendToNearbyPlayers(
                    level,
                    net.minecraft.world.phys.Vec3.atCenterOf(origin),
                    24.0D,
                    com.alex.mycelialmind.hive.UxJuiceEngine.JuiceCueType.AMBUSH_ALERT,
                    0.90F,
                    net.minecraft.world.phys.Vec3.atCenterOf(origin));

            helper.succeed();
        } finally {
            PurificationZoneTracker.get(level).removePylon(pylonPos);
            for (BlockPos p : placed) {
                level.removeBlock(p, false);
            }
        }
    }
}
