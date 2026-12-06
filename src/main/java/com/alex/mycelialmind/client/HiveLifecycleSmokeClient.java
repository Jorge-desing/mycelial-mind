package com.alex.mycelialmind.client;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.hive.HiveBlackboard;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Opt-in integrated-world lifecycle regression, using an isolated run directory. */
public final class HiveLifecycleSmokeClient {
    private static volatile int stage;
    private static volatile ServerLevel previousLevel;
    private static volatile String failure;
    private static int ticks;
    private static int holdTicks;

    private HiveLifecycleSmokeClient() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (Boolean.getBoolean("mycelialmind.hiveLifecycleForceFailure")) {
            failure = "forced failure for exit-code verification";
        }
        if (++ticks > 6000 || failure != null) {
            throw new IllegalStateException(
                    "HiveLifecycleSmoke FAILED: " + (failure != null ? failure : "timeout at stage " + stage));
        }
        if ((stage == 0 || stage == 3)
                && (mc.screen instanceof TitleScreen || mc.screen instanceof AccessibilityOnboardingScreen)) {
            int world = stage == 0 ? 1 : 2;
            stage = world == 1 ? 1 : 4;
            LevelSettings settings = new LevelSettings(
                    "hive_lifecycle_" + world,
                    GameType.CREATIVE,
                    false,
                    Difficulty.NORMAL,
                    true,
                    new GameRules(),
                    WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows()
                    .createFreshLevel(
                            "hive_lifecycle_" + world + "_" + System.currentTimeMillis(),
                            settings,
                            new WorldOptions(481516L, true, false),
                            reg -> reg.lookupOrThrow(Registries.WORLD_PRESET)
                                    .getOrThrow(WorldPresets.FLAT)
                                    .value()
                                    .createWorldDimensions(),
                            mc.screen);
            return;
        }
        if (stage == 1 && mc.level != null && mc.player != null && mc.getSingleplayerServer() != null) {
            stage = 2;
            mc.getSingleplayerServer().execute(() -> {
                ServerLevel level = mc.getSingleplayerServer().overworld();
                BlockPos target = new BlockPos(12, 70, 15);
                Vec3 targetVec = Vec3.atCenterOf(target);
                var cooldownId = mc.player.getUUID();
                long globalTime = level.getGameTime();
                com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.setTravelCooldown(
                        level, cooldownId, globalTime + 400L);
                var nether = level.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
                if (nether == null) {
                    failure = "missing Nether for unload test";
                    return;
                }
                com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.onLevelUnload(
                        new net.neoforged.neoforge.event.level.LevelEvent.Unload(nether));
                if (com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.getTravelCooldownRemaining(
                                nether, cooldownId, globalTime)
                        != 400L) {
                    failure = "unloading a different dimension cleared travel cooldown";
                    return;
                }
                HiveBlackboard.reportTarget(level, target);
                HiveBlackboard.reportNodeLoss(level, target);
                HiveBlackboard.registerCarrion(level, targetVec, 200);
                HiveBlackboard.getInfluenceMap(level).addTrauma(target, 0.70F);
                if (!verifyTravel(
                        level, mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID()))) {
                    failure = "survival mycorrhizal travel failed";
                    return;
                }
                if (!verifySapInfusion(
                        level, mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID()))) {
                    failure = "world A sap infusion or same-world cooldown failed";
                    return;
                }
                if (!verifyDialectSiege(level)) {
                    failure = "dialect siege disruption or world isolation failed";
                    return;
                }
                if (!verifyNexusInfusions(
                        level, mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID()))) {
                    failure = "world A nexus infusion cooldowns failed";
                    return;
                }
                if (!target.equals(HiveBlackboard.getRecentTarget(level))
                        || !target.equals(HiveBlackboard.getRallyNodePos(level))
                        || HiveBlackboard.findNearestCarrion(level, targetVec, 8.0D) == null
                        || HiveBlackboard.getInfluenceMap(level).sample(target).trauma() < 0.50F) {
                    failure = "world A did not retain its reports, carrion, or trauma";
                } else {
                    previousLevel = level;
                    stage = 21;
                }
            });
        } else if (stage == 21) {
            stage = 22;
            mc.level.disconnect();
            mc.disconnect(new TitleScreen());
            BlockPos target = new BlockPos(12, 70, 15);
            Vec3 targetVec = Vec3.atCenterOf(target);
            if (HiveBlackboard.getRecentTarget(previousLevel) != null
                    || HiveBlackboard.getRallyNodePos(previousLevel) != null
                    || HiveBlackboard.findNearestCarrion(previousLevel, targetVec, 8.0D) != null
                    || HiveBlackboard.getInfluenceMap(previousLevel)
                                    .sample(target)
                                    .trauma()
                            != 0.0F) {
                failure = "world A reports, carrion, or trauma survived actual unload";
            } else {
                MycelialMind.LOGGER.info("HiveLifecycleSmoke: world A unloaded and reports/carrion/trauma cleared");
                stage = 3;
            }
        } else if (stage == 4 && mc.level != null && mc.player != null && mc.getSingleplayerServer() != null) {
            stage = 5;
            mc.getSingleplayerServer().execute(() -> {
                ServerLevel level = mc.getSingleplayerServer().overworld();
                BlockPos target = new BlockPos(12, 70, 15);
                Vec3 targetVec = Vec3.atCenterOf(target);
                if (com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.getTravelCooldownRemaining(
                                level, mc.player.getUUID(), level.getGameTime())
                        != 0L) {
                    failure = "world B inherited travel cooldown";
                    return;
                }
                if (!verifySapInfusion(
                        level, mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID()))) {
                    failure = "world B inherited world A's sap infusion cooldown";
                    return;
                }
                if (!verifyDialectSiege(level)) {
                    failure = "dialect siege disruption or world isolation failed";
                    return;
                }
                if (!verifyNexusInfusions(
                        level, mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID()))) {
                    failure = "world B inherited a nexus infusion cooldown";
                    return;
                }
                if (level == previousLevel
                        || !level.dimension().equals(previousLevel.dimension())
                        || HiveBlackboard.getRecentTarget(level) != null
                        || HiveBlackboard.getRallyNodePos(level) != null
                        || HiveBlackboard.findNearestCarrion(level, targetVec, 8.0D) != null
                        || HiveBlackboard.getInfluenceMap(level).sample(target).trauma() != 0.0F) {
                    failure =
                            "world B inherited reports/carrion/trauma or did not use a distinct level in the same dimension";
                } else {
                    stage = 6;
                }
            });
        } else if (stage == 6) {
            if (holdTicks++ < Integer.getInteger("mycelialmind.hiveLifecycleHoldTicks", 0)) return;
            MycelialMind.LOGGER.info(
                    "HiveLifecycleSmoke PASSED: two integrated worlds in one JVM; unload cleared world A and world B is isolated");
            mc.stop();
        }
    }

    private static boolean verifyTravel(ServerLevel level, net.minecraft.server.level.ServerPlayer player) {
        if (player == null) return false;
        BlockPos origin = new BlockPos(40, 70, 16);
        BlockPos destination = new BlockPos(48, 70, 16);
        level.setBlockAndUpdate(
                origin,
                com.alex.mycelialmind.registry.ModBlocks.SYMBIOTIC_NODE.get().defaultBlockState());
        level.setBlockAndUpdate(
                destination,
                com.alex.mycelialmind.registry.ModBlocks.SYMBIOTIC_NODE.get().defaultBlockState());
        var tracker = com.alex.mycelialmind.world.PurificationZoneTracker.get(level);
        tracker.addNode(origin, com.alex.mycelialmind.world.SynapticNodeType.SYMBIOTIC);
        tracker.addNode(destination, com.alex.mycelialmind.world.SynapticNodeType.SYMBIOTIC);
        level.removeBlock(destination.above(), false);
        level.removeBlock(destination.above(2), false);
        if (!(level.getBlockEntity(origin) instanceof com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity node))
            return false;
        node.setSymbioticStability(100);
        player.setGameMode(GameType.SURVIVAL);
        player.tickCount = Math.max(player.tickCount, 200);
        player.getFoodData().setFoodLevel(20);
        long now = level.getServer().overworld().getGameTime();
        com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.setTravelCooldown(level, player.getUUID(), 0L);
        var chimera = com.alex.mycelialmind.registry.ModEntities.MYCELIAL_CHIMERA
                .get()
                .create(level);
        var waiting = com.alex.mycelialmind.registry.ModEntities.MYCELIAL_CHIMERA
                .get()
                .create(level);
        var mounted = com.alex.mycelialmind.registry.ModEntities.MYCELIAL_CHIMERA
                .get()
                .create(level);
        var drone =
                com.alex.mycelialmind.registry.ModEntities.PURIFIER_DRONE.get().create(level);
        var patrol =
                com.alex.mycelialmind.registry.ModEntities.PURIFIER_DRONE.get().create(level);
        if (chimera == null || waiting == null || mounted == null || drone == null || patrol == null) return false;
        chimera.setOwnerUUID(player.getUUID());
        waiting.setOwnerUUID(player.getUUID());
        mounted.setOwnerUUID(player.getUUID());
        mounted.setCommandMode(com.alex.mycelialmind.entity.MycelialChimeraEntity.CommandMode.WAIT);
        waiting.setCommandMode(com.alex.mycelialmind.entity.MycelialChimeraEntity.CommandMode.WAIT);
        drone.setOwner(player.getUUID());
        patrol.setOwner(player.getUUID());
        patrol.setPatrolMode(true);
        for (var companion : java.util.List.of(chimera, waiting, mounted, drone, patrol)) {
            companion.setPos(origin.getX() + 1.5D, origin.getY() + 1.0D, origin.getZ() + 0.5D);
            if (!level.addFreshEntity(companion)) return false;
        }
        player.setShiftKeyDown(true);
        var hit = new net.minecraft.world.phys.BlockHitResult(
                Vec3.atCenterOf(origin), net.minecraft.core.Direction.UP, origin, false);
        player.teleportTo(level, origin.getX() + 0.5D, origin.getY() + 1.0D, origin.getZ() + 0.5D, 0.0F, 0.0F);
        level.setBlockAndUpdate(destination.above(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        level.getBlockState(origin).useWithoutItem(level, player, hit);
        boolean blockedArrival = player.blockPosition().equals(origin.above())
                && node.getSymbioticStability() == 100
                && player.getFoodData().getFoodLevel() == 20
                && com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.getTravelCooldownRemaining(
                                level, player.getUUID(), now)
                        == 0L;
        level.removeBlock(destination.above(), false);
        player.setShiftKeyDown(false);
        boolean mountedSuccessfully = player.startRiding(mounted);
        player.setShiftKeyDown(true);
        level.getBlockState(origin).useWithoutItem(level, player, hit);
        player.setShiftKeyDown(false);
        boolean travelled = player.blockPosition().equals(destination.above());
        boolean companionsCorrect = mountedSuccessfully
                && !player.isPassenger()
                && mounted.distanceToSqr(Vec3.atCenterOf(destination)) < 9.0D
                && chimera.distanceToSqr(Vec3.atCenterOf(destination)) < 9.0D
                && drone.distanceToSqr(Vec3.atCenterOf(destination)) < 9.0D
                && waiting.distanceToSqr(Vec3.atCenterOf(origin)) < 9.0D
                && patrol.distanceToSqr(Vec3.atCenterOf(origin)) < 9.0D;
        boolean correct = travelled
                && companionsCorrect
                && player.blockPosition().equals(destination.above())
                && node.getSymbioticStability() == 85
                && player.getFoodData().getFoodLevel() == 14
                && player.hasEffect(com.alex.mycelialmind.registry.ModEffects.MYCELIAL_INFECTION)
                && com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.getTravelCooldownRemaining(
                                level, player.getUUID(), now)
                        > 0L;
        boolean blocked =
                !com.alex.mycelialmind.block.SymbioticNodeBlock.tryMycorrhizalTravel(level, player, origin, destination)
                        && node.getSymbioticStability() == 85
                        && player.getFoodData().getFoodLevel() == 14;
        chimera.discard();
        waiting.discard();
        mounted.discard();
        drone.discard();
        patrol.discard();
        player.removeEffect(com.alex.mycelialmind.registry.ModEffects.MYCELIAL_INFECTION);
        player.setGameMode(GameType.CREATIVE);
        return blockedArrival && correct && blocked;
    }

    private static boolean verifyDialectSiege(ServerLevel level) {
        BlockPos pos = new BlockPos(32, 70, 16);
        level.setBlockAndUpdate(
                pos,
                com.alex.mycelialmind.registry.ModBlocks.SOVEREIGN_NEXUS.get().defaultBlockState());
        if (!(level.getBlockEntity(pos) instanceof com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity nexus))
            return false;
        var colony = nexus.getOrCreateColony(level);
        var data = com.alex.mycelialmind.hive.PostMatriarchExpeditionData.get(level);
        if (!data.start(pos, com.alex.mycelialmind.hive.PostMatriarchExpeditionData.Outcome.ROUTE, 0, 1L)) return false;
        data.recordPulse(2L);
        data.recordPulse(3L);
        data.recordPulse(4L);
        if (data.complete() == null) return false;
        var mob = com.alex.mycelialmind.registry.ModEntities.SPORELING.get().create(level);
        if (mob == null) return false;
        mob.moveTo(pos.getX() + 1.5D, pos.getY(), pos.getZ() + 0.5D, 0.0F, 0.0F);
        if (!level.addFreshEntity(mob) || !data.beginSiege(pos, java.util.List.of(mob.getUUID()), level.getGameTime()))
            return false;
        int first = com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector.disruptActiveSiegeByDialect(
                level, colony, pos);
        int second = com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector.disruptActiveSiegeByDialect(
                level, colony, pos);
        mob.discard();
        return first == 1 && second == 0;
    }

    private static boolean verifySapInfusion(ServerLevel level, net.minecraft.server.level.ServerPlayer player) {
        if (player == null || level.getGameTime() <= 0L) return false;
        BlockPos pos = new BlockPos(16, 70, 16);
        level.setBlockAndUpdate(
                pos,
                com.alex.mycelialmind.registry.ModBlocks.SYMBIOTIC_NODE.get().defaultBlockState());
        if (!(level.getBlockEntity(pos) instanceof com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity node))
            return false;
        node.setSymbioticStability(20);
        var stack = new net.minecraft.world.item.ItemStack(com.alex.mycelialmind.registry.ModItems.ROOT_SAP_VIAL.get());
        var hit = new net.minecraft.world.phys.BlockHitResult(
                Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false);
        level.getBlockState(pos).useItemOn(stack, level, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
        int afterFirst = node.getSymbioticStability();
        level.getBlockState(pos).useItemOn(stack, level, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
        return afterFirst > 20 && node.getSymbioticStability() == afterFirst;
    }

    private static boolean verifyNexusInfusions(ServerLevel level, net.minecraft.server.level.ServerPlayer player) {
        if (player == null || level.getGameTime() <= 0L) return false;
        BlockPos pos = new BlockPos(24, 70, 16);
        level.setBlockAndUpdate(
                pos,
                com.alex.mycelialmind.registry.ModBlocks.SOVEREIGN_NEXUS.get().defaultBlockState());
        if (!(level.getBlockEntity(pos) instanceof com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity nexus))
            return false;
        var colony = nexus.getOrCreateColony(level);
        int before = colony.getBiomassStored();
        var hit = new net.minecraft.world.phys.BlockHitResult(
                Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false);
        var sap = new net.minecraft.world.item.ItemStack(com.alex.mycelialmind.registry.ModItems.ROOT_SAP_VIAL.get());
        level.getBlockState(pos).useItemOn(sap, level, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
        int after = colony.getBiomassStored();
        level.getBlockState(pos).useItemOn(sap, level, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
        if (after <= before || colony.getBiomassStored() != after) return false;
        var hive = com.alex.mycelialmind.hive.HiveMindSavedData.get(level);
        hive.addThreatPenalty(50.0D);
        double threat = hive.getThreatLevel();
        var truce =
                new net.minecraft.world.item.ItemStack(com.alex.mycelialmind.registry.ModItems.TRUCE_PHEROMONE.get());
        level.getBlockState(pos).useItemOn(truce, level, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
        double afterTruce = hive.getThreatLevel();
        level.getBlockState(pos).useItemOn(truce, level, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
        return afterTruce < threat && hive.getThreatLevel() == afterTruce;
    }
}
