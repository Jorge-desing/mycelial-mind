package com.alex.mycelialmind.test;

import static com.alex.mycelialmind.test.MycelialGameTestSupport.*;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.config.MycelialConfig;
import com.alex.mycelialmind.entity.ApexMatriarchEntity;
import com.alex.mycelialmind.entity.MycelialChimeraEntity;
import com.alex.mycelialmind.entity.MycelialMob;
import com.alex.mycelialmind.entity.SporelingEntity;
import com.alex.mycelialmind.entity.ai.brain.behaviour.AvoidEntity;
import com.alex.mycelialmind.entity.ai.brain.behaviour.FleeTarget;
import com.alex.mycelialmind.entity.ai.brain.behaviour.ReactToUnreachableTarget;
import com.alex.mycelialmind.entity.ai.brain.behaviour.StrafeTarget;
import com.alex.mycelialmind.entity.ai.brain.core.AllApplicableBehaviours;
import com.alex.mycelialmind.entity.ai.brain.core.BrainActivityGroup;
import com.alex.mycelialmind.entity.ai.brain.core.CustomBehaviour;
import com.alex.mycelialmind.entity.ai.brain.core.DelayedBehaviour;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrain;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainKey;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainProfile;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainSignal;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainSnapshot;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainTrace;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainUtils;
import com.alex.mycelialmind.entity.ai.brain.core.HiveDeferredPathfinder;
import com.alex.mycelialmind.entity.ai.brain.core.HiveHtnExecutorBehaviour;
import com.alex.mycelialmind.entity.ai.brain.core.HiveHtnPlanner;
import com.alex.mycelialmind.entity.ai.brain.core.HiveHtnTask;
import com.alex.mycelialmind.entity.ai.brain.core.HiveHtnWorldState;
import com.alex.mycelialmind.entity.ai.brain.core.HiveResourceChannel;
import com.alex.mycelialmind.entity.ai.brain.core.HiveSensoryCortex;
import com.alex.mycelialmind.entity.ai.brain.core.HiveSquadBlackboard;
import com.alex.mycelialmind.entity.ai.brain.core.HiveSynapticWeights;
import com.alex.mycelialmind.entity.ai.brain.core.HiveTacticalPlanner;
import com.alex.mycelialmind.entity.ai.brain.core.SequentialBehaviour;
import com.alex.mycelialmind.entity.ai.brain.core.UtilitySelectorBehaviour;
import com.alex.mycelialmind.entity.ai.brain.hive.HiveBrainBridge;
import com.alex.mycelialmind.entity.ai.brain.hive.HiveMindSensor;
import com.alex.mycelialmind.entity.ai.brain.sensor.IncomingProjectilesSensor;
import com.alex.mycelialmind.entity.ai.brain.sensor.NearbyPlayersSensor;
import com.alex.mycelialmind.entity.ai.brain.sensor.UnreachableTargetSensor;
import com.alex.mycelialmind.entity.projectile.PurifierGrenadeProjectile;
import com.alex.mycelialmind.hive.AdaptationTrait;
import com.alex.mycelialmind.hive.EvolutionRank;
import com.alex.mycelialmind.hive.HiveBlackboard;
import com.alex.mycelialmind.hive.HiveCampaignDirector;
import com.alex.mycelialmind.hive.HiveCognitiveBandwidth;
import com.alex.mycelialmind.hive.HiveDoctrine;
import com.alex.mycelialmind.hive.HiveMindSavedData;
import com.alex.mycelialmind.hive.HiveSquadComposer;
import com.alex.mycelialmind.hive.HiveStrain;
import com.alex.mycelialmind.hive.PlayerDiscoveryData;
import com.alex.mycelialmind.hive.ProgressionGoalEngine;
import com.alex.mycelialmind.hive.StimulusType;
import com.alex.mycelialmind.network.DiscoverySyncPayload;
import com.alex.mycelialmind.registry.ModAttachments;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModDataComponents;
import com.alex.mycelialmind.registry.ModEffects;
import com.alex.mycelialmind.registry.ModEntities;
import com.alex.mycelialmind.registry.ModItems;
import com.alex.mycelialmind.registry.ModMemoryTypes;
import com.alex.mycelialmind.world.PurificationZoneTracker;
import com.alex.mycelialmind.world.SynapticNodeType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Automated NeoForge GameTests for Entity AI, HiveBrain, Swarm Coordination, Chimera, and Combat.
 */
@PrefixGameTestTemplate(false)
public final class EntityAiAndCombatGameTests {
    private EntityAiAndCombatGameTests() {}

    private static void prepareWeaverArena(ServerLevel level, GameTestHelper helper, int arenaY, int maxX) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        fillPlatform(level, origin, -4, maxX, -4, 13, arenaY, Blocks.STONE.defaultBlockState());
        clearAirBox(level, origin.offset(-4, arenaY + 1, -4), origin.offset(maxX, arenaY + 4, 13));
    }

    private static void configureSchismWeaverGroup(MycelialMob weaver, MycelialMob enemy, MycelialMob... allies) {
        weaver.setHiveStrain(HiveStrain.AMBER);
        for (MycelialMob ally : allies) {
            ally.setHiveStrain(HiveStrain.AMBER);
        }
        enemy.setHiveStrain(HiveStrain.CRIMSON);
        weaver.setSchismTicks(1000);
        enemy.setSchismTicks(1000);
        weaver.setTarget(enemy);
    }

    private static void placeNodeAndPylon(ServerLevel level, BlockPos nodePos, BlockPos pylonPos) {
        level.setBlockAndUpdate(nodePos, ModBlocks.MYCELIAL_NODE.get().defaultBlockState());
        level.setBlockAndUpdate(pylonPos, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
    }

    private static void recordUnreachableTarget(GameTestHelper helper, ServerLevel level, MycelialMob mob, String msg) {
        HiveBrainUtils.setMemory(
                mob,
                net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET,
                new net.minecraft.world.entity.ai.memory.WalkTarget(
                        mob.blockPosition().offset(6, 0, 0), 1.0F, 0));
        mob.getNavigation().stop();
        new UnreachableTargetSensor<MycelialMob>().tick(level, mob);
        helper.assertTrue(
                HiveBrainUtils.hasMemory(
                        mob, net.minecraft.world.entity.ai.memory.MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE),
                msg);
    }

    private static com.alex.mycelialmind.entity.ai.brain.core.HiveBehaviour<MycelialMob> persistentNoopBehaviour() {
        return new com.alex.mycelialmind.entity.ai.brain.core.HiveBehaviour<>() {
            @Override
            protected List<
                            com.mojang.datafixers.util.Pair<
                                    net.minecraft.world.entity.ai.memory.MemoryModuleType<?>,
                                    net.minecraft.world.entity.ai.memory.MemoryStatus>>
                    getMemoryRequirements() {
                return List.of();
            }

            @Override
            protected boolean shouldKeepRunning(MycelialMob entity) {
                return true;
            }
        };
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            batch = "entity_ai_weaver",
            template = "empty",
            timeoutTicks = 300)
    public static void weaverSupportWindowTracksCoverage(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forced = forceArenaChunks(helper, -4, 22, -5, 16);
        int arenaY = 165;
        prepareWeaverArena(level, helper, arenaY, 21);
        final MycelialMob[] actors = new MycelialMob[3];
        int[] coveredTicks = {0};
        boolean[] closedGap = {false};
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, helper.absolutePos(new BlockPos(8, arenaY + 1, 6)), 9),
                        "Weaver window arena chunks must be entity-ticking"))
                .thenExecute(() -> {
                    var weaver = helper.spawn(ModEntities.SYNAPSE_WEAVER.get(), 2, arenaY + 1, 2);
                    var ally = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 15, arenaY + 1, 2);
                    var enemy = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 2, arenaY + 1, 12);
                    configureSchismWeaverGroup(weaver, enemy, ally);
                    actors[0] = weaver;
                    actors[1] = ally;
                    actors[2] = enemy;
                })
                .thenWaitUntil(() -> {
                    var weaver = actors[0];
                    var ally = actors[1];
                    helper.assertTrue(weaver != null && ally != null, "Weaver and ally must be spawned");
                    if (ally.hasEffect(MobEffects.REGENERATION)) {
                        coveredTicks[0]++;
                    }
                    if (weaver.distanceToSqr(ally) <= 144) {
                        closedGap[0] = true;
                    }
                    helper.assertTrue(coveredTicks[0] > 0, "Support must cover the ally during the window");
                    helper.assertTrue(closedGap[0], "Weaver must close the gap during the window");
                })
                .thenExecute(() -> {
                    for (MycelialMob actor : actors) {
                        if (actor != null) {
                            actor.discard();
                        }
                    }
                    releaseArenaChunks(level, forced);
                })
                .thenSucceed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, batch = "entity_ai_weaver", template = "empty", timeoutTicks = 90)
    public static void weaverWithoutSupportGoalLeavesSeparatedAllies(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forced = forceArenaChunks(helper, -4, 25, -5, 14);
        int arenaY = 180;
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        fillPlatform(level, origin, -4, 24, -4, 13, arenaY, Blocks.STONE.defaultBlockState());
        var weaver = new com.alex.mycelialmind.entity.SynapseWeaverEntity(ModEntities.SYNAPSE_WEAVER.get(), level) {
            @Override
            protected void registerGoals() {
                super.registerGoals();
                this.goalSelector
                        .getAvailableGoals()
                        .removeIf(
                                entry -> entry.getGoal() instanceof com.alex.mycelialmind.entity.ai.WeaverSupportGoal);
            }
        };
        weaver.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, arenaY + 1, 2))));
        level.addFreshEntity(weaver);
        var ally = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 20, arenaY + 1, 2);
        var enemy = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 2, arenaY + 1, 12);
        configureSchismWeaverGroup(weaver, enemy, ally);
        int[] coveredTicks = {0};
        int[] separatedTicks = {0};
        for (int tick = 1; tick <= 45; tick++) {
            helper.runAtTickTime(tick, () -> {
                if (ally.hasEffect(MobEffects.REGENERATION)) {
                    coveredTicks[0]++;
                }
                if (weaver.distanceToSqr(ally) > 144) {
                    separatedTicks[0]++;
                }
            });
        }
        helper.startSequence()
                .thenIdle(45)
                .thenExecute(() -> {
                    MycelialMind.LOGGER.info(
                            "[WeaverSupportComparison] control coveredTicks={} separatedTicks={}",
                            coveredTicks[0],
                            separatedTicks[0]);
                    helper.assertTrue(
                            weaver.distanceToSqr(ally) > 144,
                            "Control weaver should remain outside ally support range");
                    helper.assertTrue(
                            !ally.hasEffect(MobEffects.REGENERATION),
                            "Isolated ally must not receive a pulse from the distant control weaver");
                    helper.assertTrue(
                            coveredTicks[0] == 0, "Control ally must receive no support during the observed window");
                    helper.assertTrue(separatedTicks[0] > 0, "Control must record time outside support range");
                    weaver.discard();
                    ally.discard();
                    enemy.discard();
                    releaseArenaChunks(level, forced);
                })
                .thenSucceed();
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            batch = "entity_ai_weaver",
            template = "empty",
            timeoutTicks = 400)
    public static void weaverSupportCoversSeparatedSquad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forced = forceArenaChunks(helper, -4, 22, -5, 16);
        int arenaY = 195;
        prepareWeaverArena(level, helper, arenaY, 21);
        final MycelialMob[] allies = new MycelialMob[2];
        final List<MycelialMob> spawned = new ArrayList<>();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, helper.absolutePos(new BlockPos(9, arenaY + 1, 5)), 9),
                        "Weaver support arena chunks must be entity-ticking"))
                .thenExecute(() -> {
                    var weaver = helper.spawn(ModEntities.SYNAPSE_WEAVER.get(), 2, arenaY + 1, 2);
                    var first = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 12, arenaY + 1, 2);
                    var second = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 12, arenaY + 1, 5);
                    var enemy = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 2, arenaY + 1, 12);
                    spawned.addAll(List.of(weaver, first, second, enemy));
                    weaver.setHiveStrain(HiveStrain.AMBER);
                    first.setHiveStrain(HiveStrain.AMBER);
                    second.setHiveStrain(HiveStrain.AMBER);
                    enemy.setHiveStrain(HiveStrain.CRIMSON);
                    weaver.setSchismTicks(1000);
                    enemy.setSchismTicks(1000);
                    weaver.setTarget(enemy);
                    allies[0] = first;
                    allies[1] = second;
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(
                            allies[0] != null && allies[0].hasEffect(MobEffects.REGENERATION),
                            "First ally must receive the support pulse");
                    helper.assertTrue(
                            allies[1] != null && allies[1].hasEffect(MobEffects.REGENERATION),
                            "Second ally must receive the support pulse");
                })
                .thenExecute(() -> {
                    spawned.forEach(MycelialMob::discard);
                    releaseArenaChunks(level, forced);
                })
                .thenSucceed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, batch = "defaultBatch", template = "empty")
    public static void weaverSupportYieldsForNearbyThreat(GameTestHelper helper) {
        var weaver = helper.spawnWithNoFreeWill(ModEntities.SYNAPSE_WEAVER.get(), 2, 1, 2);
        var rival = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 5, 1, 2);
        weaver.setHiveStrain(HiveStrain.AMBER);
        rival.setHiveStrain(HiveStrain.CRIMSON);
        weaver.setSchismTicks(1000);
        rival.setSchismTicks(1000);
        var ally = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 14, 1, 2);
        ally.setHiveStrain(HiveStrain.AMBER);
        ally.setSchismTicks(1000);
        weaver.getBrain()
                .setMemory(ModMemoryTypes.WEAVER_SUPPORT_POS.get(), helper.absolutePos(new BlockPos(14, 1, 2)));
        var goal = new com.alex.mycelialmind.entity.ai.WeaverSupportGoal(weaver);
        helper.assertTrue(goal.canUse(), "Weaver should rejoin a distant ally");
        ally.setHiveStrain(HiveStrain.CRIMSON);
        helper.assertTrue(!goal.canUse(), "Weaver must reject an ally that became a rival");
        ally.setHiveStrain(HiveStrain.AMBER);
        weaver.setTarget(rival);
        helper.assertTrue(!goal.canUse(), "Weaver must yield support navigation to a nearby threat");
        weaver.setTarget(null);
        weaver.triggerDesync(80);
        helper.assertTrue(!goal.canUse(), "Desync must prevent support navigation");
        helper.succeed();
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            batch = "entity_ai_weaver",
            template = "empty",
            timeoutTicks = 220)
    public static void weaverRejoinsAlliesAndResumesAfterDesync(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int arenaY = 210;
        List<ChunkPos> forced = forceArenaChunks(helper, -4, 20, -5, 9);
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        fillPlatform(level, origin, -4, 19, -4, 8, arenaY, Blocks.STONE.defaultBlockState());
        clearAirBox(level, origin.offset(-3, arenaY + 1, -3), origin.offset(18, arenaY + 4, 7));
        fillBlocks(
                level,
                origin.offset(-4, arenaY + 1, -4),
                origin.offset(19, arenaY + 2, -4),
                Blocks.STONE.defaultBlockState());
        fillBlocks(
                level,
                origin.offset(-4, arenaY + 1, 8),
                origin.offset(19, arenaY + 2, 8),
                Blocks.STONE.defaultBlockState());
        fillBlocks(
                level,
                origin.offset(-4, arenaY + 1, -4),
                origin.offset(-4, arenaY + 2, 8),
                Blocks.STONE.defaultBlockState());
        fillBlocks(
                level,
                origin.offset(19, arenaY + 1, -4),
                origin.offset(19, arenaY + 2, 8),
                Blocks.STONE.defaultBlockState());
        var weaver = helper.spawn(ModEntities.SYNAPSE_WEAVER.get(), 2, arenaY + 1, 2);
        var ally = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 14, arenaY + 1, 2);
        weaver.getBrain().setMemory(ModMemoryTypes.WEAVER_SUPPORT_POS.get(), ally.blockPosition());
        double initial = weaver.distanceToSqr(ally);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        level.isPositionEntityTicking(helper.absolutePos(new BlockPos(2, arenaY + 1, 2)))
                                && forced.stream().allMatch(chunk -> level.areEntitiesLoaded(chunk.toLong())),
                        "Weaver arena chunks must be ready before movement"))
                .thenWaitUntil(() -> helper.assertTrue(
                        weaver.distanceToSqr(ally) < initial - 20, "Weaver must move toward a separated ally"))
                .thenWaitUntil(() -> helper.assertTrue(
                        ally.hasEffect(MobEffects.REGENERATION), "Weaver must apply its support pulse in range"))
                .thenExecute(() -> {
                    weaver.triggerDesync(25);
                    ally.removeEffect(MobEffects.REGENERATION);
                    ally.removeEffect(MobEffects.DAMAGE_RESISTANCE);
                    ally.removeEffect(MobEffects.ABSORPTION);
                })
                .thenWaitUntil(() -> helper.assertTrue(
                        !weaver.getBrain().hasMemoryValue(ModMemoryTypes.WEAVER_SUPPORT_POS.get()),
                        "Desync must clear support position"))
                .thenIdle(20)
                .thenExecute(() -> helper.assertTrue(
                        !ally.hasEffect(MobEffects.REGENERATION), "Desynced weaver must not apply support"))
                .thenWaitUntil(() -> helper.assertTrue(
                        ally.hasEffect(MobEffects.REGENERATION), "Weaver must resume support after desync"))
                .thenExecute(() -> {
                    weaver.discard();
                    ally.discard();
                    releaseArenaChunks(level, forced);
                })
                .thenSucceed();
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            batch = "spitter_regroup_utility",
            template = "empty",
            timeoutTicks = 180)
    public static void injuredSpitterRegroupsAndReevaluatesDestroyedNode(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData hive = resetHive(level);
        HiveBlackboard.clear(level);
        com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.clearDecoys(level);
        List<ChunkPos> forced = forceArenaChunks(helper, -4, 18, -4, 8);
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        BlockPos node = helper.absolutePos(new BlockPos(13, 1, 2));
        final com.alex.mycelialmind.entity.AcidSpitterEntity[] spitterRef =
                new com.alex.mycelialmind.entity.AcidSpitterEntity[1];
        final double[] initialDistRef = new double[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        level.isPositionEntityTicking(origin.offset(3, 1, 2)) && level.isPositionEntityTicking(node),
                        "Spitter regroup arena chunks must be entity-ticking"))
                .thenExecute(() -> {
                    fillPlatform(level, origin, -3, 17, -3, 7, 0, Blocks.STONE.defaultBlockState());
                    clearAirBox(level, origin.offset(-3, 1, -3), origin.offset(17, 4, 7));
                    PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
                    for (BlockPos pylon : tracker.getPylonsWithin(node, 64, 64)) {
                        tracker.removePylon(pylon);
                    }
                    for (var entry : tracker.getNodesWithin(node, 64, 64)) {
                        tracker.removeNode(entry.getKey());
                    }
                    level.setBlockAndUpdate(node, ModBlocks.MYCELIAL_NODE.get().defaultBlockState());
                    var spitter = helper.spawn(ModEntities.ACID_SPITTER.get(), 3, 1, 2);
                    new com.alex.mycelialmind.entity.ai.brain.hive.HiveMindSensor().tick(level, spitter);
                    BlockPos sensedNode =
                            com.alex.mycelialmind.entity.ai.brain.hive.HiveBrainBridge.getNearestNodePos(spitter);
                    helper.assertTrue(
                            node.equals(sensedNode),
                            "Expected spitter nearest node " + node + " but got " + sensedNode);
                    helper.assertTrue(
                            com.alex.mycelialmind.entity.ai.HiveUtilityEvaluator.evaluateRegroupUtility(spitter)
                                    < 0.65F,
                            "Healthy spitter must remain below the regroup threshold");
                    spitter.setHealth(spitter.getMaxHealth() * 0.1F);
                    helper.assertTrue(
                            com.alex.mycelialmind.entity.ai.HiveUtilityEvaluator.evaluateRegroupUtility(spitter)
                                    >= 0.65F,
                            "Injured spitter must cross the regroup threshold");
                    spitterRef[0] = spitter;
                    initialDistRef[0] = spitter.distanceToSqr(Vec3.atCenterOf(node));
                })
                .thenWaitUntil(() -> helper.assertTrue(
                        spitterRef[0].distanceToSqr(Vec3.atCenterOf(node)) < initialDistRef[0] - 4,
                        "Injured spitter must move toward the node"))
                .thenExecute(() -> {
                    level.removeBlock(node, false);
                    PurificationZoneTracker.get(level).removeNode(node);
                })
                .thenWaitUntil(() -> helper.assertTrue(
                        spitterRef[0].getNavigation().isDone()
                                || !node.equals(spitterRef[0].getNavigation().getTargetPos()),
                        "Destroyed node must stop being the navigation target"))
                .thenExecute(() -> {
                    HiveBlackboard.clear(level);
                    hive.resetAll();
                    releaseArenaChunks(level, forced);
                })
                .thenSucceed();
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            batch = "rally_squad_movement",
            template = "empty",
            timeoutTicks = 220)
    public static void rallySquadMovesAndStopsForDestroyedNode(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forced = forceArenaChunks(helper, -3, 18, -4, 9);
        var hive = HiveMindSavedData.get(level);
        hive.resetAll();
        HiveBlackboard.clear(level);
        hive.recordStimulus(StimulusType.MELEE, 260.0, level.getGameTime());
        buildArena(helper, -2, 17, -3, 8, 2, 4, Blocks.STONE.defaultBlockState(), Blocks.STONE.defaultBlockState());
        BlockPos node = helper.absolutePos(new BlockPos(13, 1, 2));
        level.setBlockAndUpdate(node, ModBlocks.MYCELIAL_NODE.get().defaultBlockState());
        HiveBlackboard.reportNodeLoss(level, node.east());
        var brute = helper.spawn(ModEntities.CHITIN_BRUTE.get(), 3, 1, 2);
        var sporeling = helper.spawn(ModEntities.SPORELING.get(), 3, 1, 4);
        var sensor = new com.alex.mycelialmind.entity.ai.brain.hive.HiveMindSensor();
        sensor.tick(level, brute);
        sensor.tick(level, sporeling);
        double bruteInitial = brute.distanceToSqr(Vec3.atCenterOf(node));
        double sporelingInitial = sporeling.distanceToSqr(Vec3.atCenterOf(node));
        helper.startSequence()
                .thenWaitUntil(() -> {
                    helper.assertTrue(
                            brute.distanceToSqr(Vec3.atCenterOf(node)) < bruteInitial - 4,
                            "Brute must move toward the rally node");
                    helper.assertTrue(
                            sporeling.distanceToSqr(Vec3.atCenterOf(node)) < sporelingInitial - 4,
                            "Sporeling must move toward the rally node");
                })
                .thenExecute(() -> {
                    level.removeBlock(node, false);
                    PurificationZoneTracker.get(level).removeNode(node);
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(
                            brute.getNavigation().isDone()
                                    || !node.equals(brute.getNavigation().getTargetPos()),
                            "Brute must abandon the destroyed node");
                    helper.assertTrue(
                            sporeling.getNavigation().isDone()
                                    || !node.equals(sporeling.getNavigation().getTargetPos()),
                            "Sporeling must abandon the destroyed node");
                })
                .thenExecute(() -> {
                    HiveBlackboard.clear(level);
                    hive.resetAll();
                    releaseArenaChunks(level, forced);
                })
                .thenSucceed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, batch = "defaultBatch", template = "empty")
    public static void flankStopsWhenDiplomacyProtectsTarget(GameTestHelper helper) {
        var stalker = helper.spawnWithNoFreeWill(ModEntities.MYCELIAL_STALKER.get(), 2, 1, 2);
        stalker.setHiveStrain(HiveStrain.AMBER);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(stalker.getX() + 8, stalker.getY(), stalker.getZ());
        var diplomacy = player.getData(com.alex.mycelialmind.registry.ModAttachments.DIPLOMACY);
        diplomacy.setReputation(HiveStrain.AMBER, 0);
        stalker.setTarget(player);
        var goal = new com.alex.mycelialmind.entity.ai.SwarmFlankGoal(stalker, 1.0);
        helper.assertTrue(goal.canUse(), "Hostile player should be a valid flank target");
        diplomacy.setReputation(HiveStrain.AMBER, 60);
        helper.assertTrue(!goal.canUse(), "Diplomacy must invalidate the flank target");
        helper.succeed();
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            batch = "entity_ai_stalker_combat",
            template = "empty",
            timeoutTicks = 200)
    public static void stalkerLeapsDuringCombat(GameTestHelper helper) {
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, -4, 12, -4, 8);
        buildArena(helper, -4, 12, -4, 8, 3, 4, Blocks.STONE.defaultBlockState(), Blocks.STONE.defaultBlockState());
        var stalker = helper.spawn(ModEntities.MYCELIAL_STALKER.get(), 2, 1, 2);
        var target = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 6, 1, 2);
        stalker.setHiveStrain(HiveStrain.AMBER);
        target.setHiveStrain(HiveStrain.CRIMSON);
        stalker.setSchismTicks(1000);
        target.setSchismTicks(1000);
        target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH)
                .setBaseValue(1000);
        target.setHealth(1000);
        stalker.setTarget(target);
        helper.startSequence()
                .thenWaitUntil(
                        () -> helper.assertTrue(stalker.getDeltaMovement().y > 0.3, "Stalker must leap during combat"))
                .thenExecute(() -> {
                    stalker.discard();
                    target.discard();
                    releaseArenaChunks(helper.getLevel(), forcedChunks);
                })
                .thenSucceed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, batch = "entity_ai_local", template = "empty", timeoutTicks = 100)
    public static void stalkerLeapPropelsTowardTarget(GameTestHelper helper) {
        buildArena(helper, 0, 8, 0, 4, 0, 4, Blocks.STONE.defaultBlockState(), Blocks.STONE.defaultBlockState());
        var stalker = helper.spawnWithNoFreeWill(ModEntities.MYCELIAL_STALKER.get(), 2, 1, 2);
        var target = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 6, 1, 2);
        stalker.setTarget(target);
        var leap = new net.minecraft.world.entity.ai.goal.LeapAtTargetGoal(stalker, 0.45F);
        helper.startSequence()
                .thenWaitUntil(() -> {
                    stalker.setOnGround(true);
                    helper.assertTrue(leap.canUse(), "Leap goal must activate at its intended distance");
                })
                .thenExecute(() -> {
                    leap.start();
                    Vec3 velocity = stalker.getDeltaMovement();
                    helper.assertTrue(
                            velocity.y > 0.4 && velocity.x > 0,
                            "Leap must propel the stalker upward and toward the target");
                    stalker.discard();
                    target.discard();
                })
                .thenSucceed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, batch = "defaultBatch", template = "empty")
    public static void stalkersChooseOppositeFlanks(GameTestHelper helper) {
        var first = helper.spawnWithNoFreeWill(ModEntities.MYCELIAL_STALKER.get(), 2, 1, 2);
        var second = helper.spawnWithNoFreeWill(ModEntities.MYCELIAL_STALKER.get(), 2, 1, 2);
        var target = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 10, 1, 2);
        try {
            Vec3 firstDestination =
                    com.alex.mycelialmind.hive.HiveSwarmCoordinator.computeSwarmApproachPos(first, target);
            Vec3 secondDestination =
                    com.alex.mycelialmind.hive.HiveSwarmCoordinator.computeSwarmApproachPos(second, target);
            double firstSide = firstDestination.z - target.getZ();
            double secondSide = secondDestination.z - target.getZ();
            helper.assertTrue(
                    firstSide * secondSide < 0,
                    "Stalkers with opposite swarm roles must approach opposite sides of the target");
            helper.succeed();
        } finally {
            first.discard();
            second.discard();
            target.discard();
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, batch = "stalker_flank", template = "empty", timeoutTicks = 150)
    public static void stalkersShareFlankOrderAndClearInvalidDestinations(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, -4, 18, -5, 11);
        java.util.function.Function<MycelialMob, String> diag = m -> " (alive=" + m.isAlive()
                + ", ticking=" + level.isPositionEntityTicking(m.blockPosition())
                + ", desync=" + m.isDesynced()
                + ", order=" + HiveBrainBridge.getHiveOrder(m)
                + ", bbOrder=" + HiveBlackboard.getOrder(level)
                + ", target=" + m.getTarget()
                + ", pos=" + m.position() + ")";
        HiveMindSavedData hive = resetHive(level);
        HiveBlackboard.clear(level);
        hive.recordStimulus(StimulusType.MELEE, 260.0, level.getGameTime());
        HiveBlackboard.updateStrategicState(level, hive);
        buildArena(helper, -4, 18, -5, 11, 3, 4, Blocks.STONE.defaultBlockState(), Blocks.STONE.defaultBlockState());
        var first = helper.spawn(ModEntities.MYCELIAL_STALKER.get(), 2, 1, 2);
        var second = helper.spawn(ModEntities.MYCELIAL_STALKER.get(), 2, 1, 4);
        var target = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 12, 1, 3);
        first.setHiveStrain(HiveStrain.AMBER);
        second.setHiveStrain(HiveStrain.AMBER);
        target.setHiveStrain(HiveStrain.CRIMSON);
        first.setSchismTicks(1000);
        second.setSchismTicks(1000);
        target.setSchismTicks(1000);
        target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH)
                .setBaseValue(1000);
        target.setHealth(1000);
        first.setTarget(target);
        second.setTarget(target);
        helper.startSequence()
                .thenWaitUntil(() -> {
                    helper.assertTrue(
                            first.getBrain().hasMemoryValue(ModMemoryTypes.STALKER_FLANK_POS.get()),
                            "First stalker must publish a flank position" + diag.apply(first));
                    helper.assertTrue(
                            second.getBrain().hasMemoryValue(ModMemoryTypes.STALKER_FLANK_POS.get()),
                            "Second stalker must publish a flank position" + diag.apply(second));
                })
                .thenExecute(() -> {
                    hive.resetAll();
                    HiveBlackboard.updateStrategicState(level, hive);
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(
                            !first.getBrain().hasMemoryValue(ModMemoryTypes.STALKER_FLANK_POS.get()),
                            "First stalker must discard the destination when the order changes" + diag.apply(first));
                    helper.assertTrue(
                            !second.getBrain().hasMemoryValue(ModMemoryTypes.STALKER_FLANK_POS.get()),
                            "Second stalker must discard the destination when the order changes" + diag.apply(second));
                })
                .thenExecute(() -> {
                    hive.recordStimulus(StimulusType.MELEE, 260.0, level.getGameTime());
                    HiveBlackboard.updateStrategicState(level, hive);
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(
                            first.getBrain().hasMemoryValue(ModMemoryTypes.STALKER_FLANK_POS.get()),
                            "First stalker must resume flanking after the order returns" + diag.apply(first));
                    helper.assertTrue(
                            second.getBrain().hasMemoryValue(ModMemoryTypes.STALKER_FLANK_POS.get()),
                            "Second stalker must resume flanking after the order returns" + diag.apply(second));
                })
                .thenExecute(() -> {
                    first.triggerDesync(80);
                    target.discard();
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(
                            !first.getBrain().hasMemoryValue(ModMemoryTypes.STALKER_FLANK_POS.get()),
                            "Desynchronization must clear flank position" + diag.apply(first));
                    helper.assertTrue(
                            !second.getBrain().hasMemoryValue(ModMemoryTypes.STALKER_FLANK_POS.get()),
                            "Removing the target must clear flank position" + diag.apply(second));
                })
                .thenExecute(() -> {
                    first.discard();
                    second.discard();
                    target.discard();
                    HiveBlackboard.clear(level);
                    hive.resetAll();
                    releaseArenaChunks(level, forcedChunks);
                })
                .thenSucceed();
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            batch = "entity_ai_spitter_brain",
            template = "empty",
            timeoutTicks = 180)
    public static void acidSpitterBrainShootsRetreatsAndInvalidatesTarget(GameTestHelper helper) {
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, -6, 13, -5, 9);
        buildArena(helper, -6, 13, -5, 9, 3, 4, Blocks.STONE.defaultBlockState(), Blocks.STONE.defaultBlockState());
        var spitter = helper.spawn(ModEntities.ACID_SPITTER.get(), 2, 1, 2);
        var target = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 10, 1, 2);
        spitter.setHiveStrain(HiveStrain.AMBER);
        target.setHiveStrain(HiveStrain.CRIMSON);

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        hasAcidShot(helper, spitter),
                        "The Brain must acquire and shoot a visible rival (age=" + spitter.tickCount
                                + ", target=" + spitter.getTarget() + ", valid=" + spitter.canAttack(target)
                                + ", visible=" + spitter.hasLineOfSight(target)
                                + ", positions=" + spitter.position() + " / " + target.position() + ")"))
                .thenExecute(() -> {
                    clearAcidShots(helper, spitter);
                    target.setPos(spitter.getX() + 2, spitter.getY(), spitter.getZ());
                })
                .thenWaitUntil(() -> {
                    double distanceSquared = spitter.distanceToSqr(target);
                    if (distanceSquared < 25) {
                        helper.assertTrue(!hasAcidShot(helper, spitter), "Retreat must take priority over shooting");
                    }
                    helper.assertTrue(
                            distanceSquared >= 25,
                            "The Brain must reach its minimum firing distance"
                                    + " (distance=" + Math.sqrt(distanceSquared) + ", mob=" + spitter.position()
                                    + ", target=" + target.position() + ", navigation="
                                    + spitter.getNavigation().isDone() + ")");
                })
                .thenWaitUntil(() ->
                        helper.assertTrue(hasAcidShot(helper, spitter), "The Brain must resume shooting after retreat"))
                .thenExecute(() -> target.discard())
                .thenWaitUntil(
                        () -> helper.assertTrue(spitter.getTarget() == null, "The Brain must release a removed target"))
                .thenExecute(() -> {
                    clearAcidShots(helper, spitter);
                    spitter.discard();
                    releaseArenaChunks(helper.getLevel(), forcedChunks);
                })
                .thenSucceed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void hiveMindSensorPopulatesBlackboardMemories(GameTestHelper helper) {
        var level = helper.getLevel();
        var hive = HiveMindSavedData.get(level);
        hive.resetAll();
        hive.recordStimulus(com.alex.mycelialmind.hive.StimulusType.EXPLOSION, 80.0);

        BlockPos nodePos = helper.absolutePos(new BlockPos(28, 1, 2));
        BlockPos pylonPos = helper.absolutePos(new BlockPos(1, 1, 2));
        placeNodeAndPylon(level, nodePos, pylonPos);

        var brute = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 4, 1, 2);
        new com.alex.mycelialmind.entity.ai.brain.hive.HiveMindSensor().tick(level, brute);

        float alert = com.alex.mycelialmind.entity.ai.brain.hive.HiveBrainBridge.getHiveAlertLevel(brute);
        BlockPos memNode = com.alex.mycelialmind.entity.ai.brain.hive.HiveBrainBridge.getNearestNodePos(brute);
        BlockPos memPylon = com.alex.mycelialmind.entity.ai.brain.hive.HiveBrainBridge.getNearestPylonPos(brute);
        var tracker = PurificationZoneTracker.get(level);
        tracker.removeNode(nodePos);
        tracker.removePylon(pylonPos);
        level.removeBlock(nodePos, false);
        level.removeBlock(pylonPos, false);
        hive.resetAll();
        if (alert <= 0.0F || memNode == null || memPylon == null) {
            helper.fail("Expected HiveMindSensor to populate alert, nearest node, and nearest pylon in Brain. alert="
                    + alert + " memNode=" + memNode + " memPylon=" + memPylon);
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void hiveUtilityEvaluatorAndTacticalRetreatWork(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos nodePos = helper.absolutePos(new BlockPos(16, 1, 2));
        BlockPos pylonPos = helper.absolutePos(new BlockPos(1, 1, 2));
        placeNodeAndPylon(level, nodePos, pylonPos);

        var spitter = helper.spawnWithNoFreeWill(ModEntities.ACID_SPITTER.get(), 5, 1, 2);
        spitter.setHealth(spitter.getMaxHealth() * 0.25F);
        new com.alex.mycelialmind.entity.ai.brain.hive.HiveMindSensor().tick(level, spitter);

        float regroup = com.alex.mycelialmind.entity.ai.HiveUtilityEvaluator.evaluateRegroupUtility(spitter);
        var target = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        target.moveTo(spitter.getX() + 1.0, spitter.getY(), spitter.getZ());
        var dir = new com.alex.mycelialmind.entity.ai.KitingRetreatGoal(spitter, 1.15D)
                .computeTacticalRetreatDirection(target);

        var tracker = PurificationZoneTracker.get(level);
        tracker.removeNode(nodePos);
        tracker.removePylon(pylonPos);
        level.removeBlock(nodePos, false);
        level.removeBlock(pylonPos, false);

        if (regroup < 0.65F) {
            helper.fail("Expected low-health mob near pylon and away from node to have regroup utility >= 0.65, got "
                    + regroup);
            return;
        }
        if (dir.lengthSqr() < 0.9D) {
            helper.fail("Expected normalized tactical retreat direction.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void hiveBlackboardClearsUnloadedLevelWithoutAffectingOtherLevels(GameTestHelper helper) {
        var level = helper.getLevel();
        var other = level.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        if (other == null) {
            helper.fail("Expected the GameTest server to have a Nether level.");
            return;
        }
        com.alex.mycelialmind.hive.HiveBlackboard.clear(level);
        com.alex.mycelialmind.hive.HiveBlackboard.clear(other);
        BlockPos target = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockPos otherTarget = new BlockPos(20, 64, 20);
        com.alex.mycelialmind.hive.HiveBlackboard.reportTarget(level, target);
        com.alex.mycelialmind.hive.HiveBlackboard.reportTarget(other, otherTarget);
        com.alex.mycelialmind.hive.HiveBlackboard.reportNodeLoss(level, target);

        // Model the level-unload callback without unloading the active GameTest world.
        com.alex.mycelialmind.hive.HiveBlackboard.onLevelUnload(
                new net.neoforged.neoforge.event.level.LevelEvent.Unload(level));
        boolean cleared = com.alex.mycelialmind.hive.HiveBlackboard.getRecentTarget(level) == null
                && com.alex.mycelialmind.hive.HiveBlackboard.getDoctrine(level)
                        == com.alex.mycelialmind.hive.HiveDoctrine.DORMANT;
        boolean otherPreserved = otherTarget.equals(com.alex.mycelialmind.hive.HiveBlackboard.getRecentTarget(other));
        com.alex.mycelialmind.hive.HiveBlackboard.clear(other);
        if (!cleared || !otherPreserved) {
            helper.fail("Unloading a level must clear only that level's transient hive state.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void hiveDoctrineAndSquadComposerCounterAdaptDominantStimulus(GameTestHelper helper) {
        var level = helper.getLevel();
        var hive = HiveMindSavedData.get(level);
        hive.resetAll();
        com.alex.mycelialmind.hive.HiveBlackboard.clear(level);

        if (com.alex.mycelialmind.hive.HiveDoctrine.evaluate(hive, level.getGameTime(), false)
                != com.alex.mycelialmind.hive.HiveDoctrine.DORMANT) {
            helper.fail("Expected DORMANT doctrine at 0 threat.");
            return;
        }

        hive.recordStimulus(com.alex.mycelialmind.hive.StimulusType.PROJECTILE, 260.0);
        var huntDoctrine = com.alex.mycelialmind.hive.HiveDoctrine.evaluate(hive, level.getGameTime(), false);
        if (huntDoctrine != com.alex.mycelialmind.hive.HiveDoctrine.FORAGING
                && huntDoctrine != com.alex.mycelialmind.hive.HiveDoctrine.ADAPTIVE_HUNT
                && huntDoctrine != com.alex.mycelialmind.hive.HiveDoctrine.SIEGE_ASSAULT) {
            helper.fail("Expected escalated doctrine after high projectile stimulus, got " + huntDoctrine);
            return;
        }

        var squad = com.alex.mycelialmind.hive.HiveSquadComposer.composeWaveSquad(
                hive, huntDoctrine, 50, level.getRandom());
        if (squad.isEmpty()
                || (!squad.contains(ModEntities.CHITIN_BRUTE.get()) && !squad.contains(ModEntities.BURROWER.get()))) {
            helper.fail("Expected counter-projectile squad to include ChitinBrute or Burrower.");
            return;
        }

        com.alex.mycelialmind.hive.HiveBlackboard.reportNodeLoss(level, helper.absolutePos(new BlockPos(2, 1, 2)));
        if (com.alex.mycelialmind.hive.HiveBlackboard.getDoctrine(level)
                != com.alex.mycelialmind.hive.HiveDoctrine.RECOVERY) {
            helper.fail("Expected RECOVERY doctrine after node loss.");
            return;
        }

        com.alex.mycelialmind.hive.HiveBlackboard.clear(level);
        hive.resetAll();
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void hiveOrderPropagatesToSblBrainAndModulatesUtility(GameTestHelper helper) {
        var level = helper.getLevel();
        var hive = HiveMindSavedData.get(level);
        hive.resetAll();
        com.alex.mycelialmind.hive.HiveBlackboard.clear(level);

        hive.recordStimulus(com.alex.mycelialmind.hive.StimulusType.MELEE, 260.0);
        BlockPos nodePos = helper.absolutePos(new BlockPos(28, 1, 2));
        level.setBlockAndUpdate(nodePos, ModBlocks.MYCELIAL_NODE.get().defaultBlockState());
        com.alex.mycelialmind.hive.HiveBlackboard.reportNodeLoss(level, nodePos.east());

        var brute = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 4, 1, 2);
        var ally = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 6, 1, 2);
        new com.alex.mycelialmind.entity.ai.brain.hive.HiveMindSensor().tick(level, brute);
        new com.alex.mycelialmind.entity.ai.brain.hive.HiveMindSensor().tick(level, ally);

        var order = com.alex.mycelialmind.entity.ai.brain.hive.HiveBrainBridge.getHiveOrder(brute);
        var rallyNode = HiveBrainBridge.getNearestNodePos(brute);
        float regroup = com.alex.mycelialmind.entity.ai.HiveUtilityEvaluator.evaluateRegroupUtility(brute);
        var regroupGoal = new com.alex.mycelialmind.entity.ai.HiveRegroupGoal(brute, 1.0);
        boolean acceptedRally = regroupGoal.canUse();
        var allyGoal = new com.alex.mycelialmind.entity.ai.HiveRegroupGoal(ally, 1.0);
        boolean allyAcceptedRally = allyGoal.canUse();

        PurificationZoneTracker.get(level).removeNode(nodePos);
        level.removeBlock(nodePos, false);
        boolean acceptedDestroyedNode = regroupGoal.canUse();
        boolean allyAcceptedDestroyedNode = allyGoal.canUse();
        com.alex.mycelialmind.hive.HiveBlackboard.clear(level);
        hive.resetAll();

        if (order != com.alex.mycelialmind.hive.HiveOrder.RALLY_NODE
                || !nodePos.equals(rallyNode)
                || regroup < 0.35F
                || !acceptedRally
                || !allyAcceptedRally
                || acceptedDestroyedNode
                || allyAcceptedDestroyedNode) {
            helper.fail("Expected RALLY_NODE to use the surviving node, got order=" + order + ", node=" + rallyNode
                    + ", regroup=" + regroup);
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void hiveSpatialMemoryBoundsCasualtyLearningAndScouting(GameTestHelper helper) {
        var level = helper.getLevel();
        var hive = HiveMindSavedData.get(level);
        hive.resetAll();

        for (int i = 0; i < 30; i++) {
            hive.recordCombatHotspot(
                    new BlockPos(i * 32, 64, 0),
                    10.0 + i,
                    level.getGameTime(),
                    com.alex.mycelialmind.hive.StimulusType.FIRE);
        }
        if (hive.getHotspots().size() != HiveMindSavedData.MAX_HOTSPOTS) {
            helper.fail("Expected hotspots to be capped at " + HiveMindSavedData.MAX_HOTSPOTS + ", got "
                    + hive.getHotspots().size());
            return;
        }
        if (hive.getHottestSpot() == null
                || hive.getHottestSpot().intensity() < 35.0
                || hive.getHottestSpot().dominantThreat() != com.alex.mycelialmind.hive.StimulusType.FIRE) {
            helper.fail("Expected hottest spot to retain highest intensity and FIRE threat.");
            return;
        }

        hive.recordStimulus(com.alex.mycelialmind.hive.StimulusType.MELEE, 30.0);
        hive.recordMobCasualty(com.alex.mycelialmind.hive.StimulusType.PROJECTILE);
        hive.recordMobCasualty(com.alex.mycelialmind.hive.StimulusType.PROJECTILE);
        if (hive.getCasualties(com.alex.mycelialmind.hive.StimulusType.PROJECTILE) != 2
                || hive.getMostLethalStimulus() != com.alex.mycelialmind.hive.StimulusType.PROJECTILE
                || com.alex.mycelialmind.hive.HiveSquadComposer.findDominantStimulus(hive)
                        != com.alex.mycelialmind.hive.StimulusType.PROJECTILE
                || hive.getEffectivenessPressure() <= 0.0) {
            helper.fail(
                    "Expected casualties to pivot dominant stimulus to PROJECTILE and raise effectiveness pressure.");
            return;
        }

        hive.resetAll();
        com.alex.mycelialmind.hive.HiveBlackboard.clear(level);
        com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.clearDecoys(level);
        BlockPos nearSpot = helper.absolutePos(new BlockPos(8, 1, 8));
        hive.recordCombatHotspot(
                nearSpot, 22.0, level.getGameTime(), com.alex.mycelialmind.hive.StimulusType.EXPLOSION);
        var scout = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 2, 1, 2);
        new com.alex.mycelialmind.entity.ai.brain.hive.HiveMindSensor().tick(level, scout);
        BlockPos investigated = com.alex.mycelialmind.entity.ai.brain.hive.HiveBrainBridge.getSharedTargetPos(scout);
        hive.resetAll();
        com.alex.mycelialmind.hive.HiveBlackboard.clear(level);
        if (investigated == null || !investigated.equals(nearSpot)) {
            helper.fail("Expected HiveMindSensor to direct idle mob toward hottest spatial memory spot: expected="
                    + nearSpot + ", actual=" + investigated
                    + ", protected=" + PurificationZoneTracker.get(level).isProtected(nearSpot)
                    + ", decoy="
                    + com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.getNearestActiveDecoy(
                            level, scout.blockPosition(), 20));
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "swarm_coordinator_isolated")
    public static void hiveSwarmCoordinatorAssignsRolesFlanksAndBroadcastsAlertCall(GameTestHelper helper) {
        var level = helper.getLevel();
        com.alex.mycelialmind.hive.HiveBlackboard.clear(level);
        var brute = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 2, 1, 2);
        var weaver = helper.spawnWithNoFreeWill(ModEntities.SYNAPSE_WEAVER.get(), 3, 1, 2);
        var stalker = helper.spawnWithNoFreeWill(ModEntities.MYCELIAL_STALKER.get(), 4, 1, 2);
        var ally = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 6, 1, 2);

        if (com.alex.mycelialmind.hive.HiveSwarmCoordinator.assignRole(brute)
                        != com.alex.mycelialmind.hive.SwarmRole.FRONT_ANCHOR
                || com.alex.mycelialmind.hive.HiveSwarmCoordinator.assignRole(weaver)
                        != com.alex.mycelialmind.hive.SwarmRole.SUPPORT_REAR) {
            helper.fail("Expected ChitinBrute=FRONT_ANCHOR and SynapseWeaver=SUPPORT_REAR.");
            return;
        }
        var stalkerRole = com.alex.mycelialmind.hive.HiveSwarmCoordinator.assignRole(stalker);
        if (stalkerRole != com.alex.mycelialmind.hive.SwarmRole.FLANK_LEFT
                && stalkerRole != com.alex.mycelialmind.hive.SwarmRole.FLANK_RIGHT) {
            helper.fail("Expected MycelialStalker to receive a flank role.");
            return;
        }

        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        BlockPos pPos = helper.absolutePos(new BlockPos(10, 1, 10));
        player.moveTo(pPos.getX() + 0.5, pPos.getY(), pPos.getZ() + 0.5);

        var flankPos = com.alex.mycelialmind.hive.HiveSwarmCoordinator.computeSwarmApproachPos(stalker, player);
        // A 4.5-block flank radius plus up to 1.1 steering and 1.15*sqrt(2) flow
        // means 2.0 blocks is not a guaranteed lower bound even on a clean map.
        if (flankPos.distanceToSqr(player.position()) < 1.7D * 1.7D) {
            helper.fail("Expected flank approach position to retain an offset around target.");
            return;
        }

        int alerted = com.alex.mycelialmind.hive.HiveSwarmCoordinator.broadcastAlertCall(level, stalker, player);
        if (alerted < 1 || ally.getTarget() != player) {
            helper.fail("Expected AlertCall within 20 blocks to assign target to nearby ally.");
            return;
        }

        com.alex.mycelialmind.hive.HiveBlackboard.clear(level);
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void hiveLearningMomentumPivotAndMasteryBleedWork(GameTestHelper helper) {
        var level = helper.getLevel();
        var hive = HiveMindSavedData.get(level);
        hive.resetAll();

        long t0 = level.getGameTime();
        double threshold = MycelialConfig.TRAIT_ACTIVATION_THRESHOLD.get();
        double hit = stimulusForScore(threshold / 3.0);
        hive.recordStimulus(StimulusType.MELEE, hit, t0);
        hive.recordStimulus(StimulusType.MELEE, hit, t0 + 20L);
        hive.recordStimulus(StimulusType.MELEE, hit, t0 + 40L);
        if (hive.getLastStimulusStreak() < 2 || hive.getStimulusScore(StimulusType.MELEE) <= threshold) {
            helper.fail("Expected momentum streak to raise repeated MELEE stimulus above the trait threshold.");
            return;
        }

        // Pivot to PROJECTILE after MELEE_THORNS activated -> 1.35x pivot bonus
        hive.recordStimulus(StimulusType.PROJECTILE, stimulusForScore(10.0), t0 + 50L);
        if (Math.abs(hive.getStimulusScore(StimulusType.PROJECTILE) - 13.5) > 0.001) {
            helper.fail("Expected 1.35x pivot bonus when switching stimulus after trait activation.");
            return;
        }

        hive.reinforceTraitMastery(com.alex.mycelialmind.hive.AdaptationTrait.MELEE_THORNS, 0.50);
        if (hive.getTraitMastery(com.alex.mycelialmind.hive.AdaptationTrait.MELEE_THORNS) < 0.49) {
            helper.fail("Expected repeated MELEE learning to reinforce traitMastery.");
            return;
        }

        hive.bleedStimulusRatio(com.alex.mycelialmind.hive.StimulusType.MELEE, 0.5, t0 + 60L);
        if (hive.getTraitMastery(com.alex.mycelialmind.hive.AdaptationTrait.MELEE_THORNS) >= 0.49) {
            helper.fail("Expected CounterSerum bleedStimulusRatio to reduce traitMastery.");
            return;
        }

        hive.resetAll();
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void traitMasteryReinforcesAndScalesDamageMitigation(GameTestHelper helper) {
        var level = helper.getLevel();
        var hive = HiveMindSavedData.get(level);
        hive.resetAll();

        var brute = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 2, 1, 2);
        brute.applyHiveTraits(java.util.EnumSet.of(com.alex.mycelialmind.hive.AdaptationTrait.BLAST_SHIELDED));
        brute.hurt(level.damageSources().explosion(null, null), 6.0F);

        double mastery = hive.getTraitMastery(com.alex.mycelialmind.hive.AdaptationTrait.BLAST_SHIELDED);
        hive.resetAll();
        if (mastery <= 0.0) {
            helper.fail("Expected BLAST_SHIELDED damage mitigation to reinforce traitMastery > 0.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void bruteChargeHandlesSharedTargetClearedBeforeStart(GameTestHelper helper) {
        var brute = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 2, 1, 2);
        brute.setOnGround(true);
        var goal = new com.alex.mycelialmind.entity.ai.BruteChargeGoal(brute);
        var memory = com.alex.mycelialmind.registry.ModMemoryTypes.SHARED_TARGET_POS.get();
        BlockPos destination = brute.blockPosition().offset(8, 0, 0);
        brute.getBrain().setMemory(memory, destination);
        for (int i = 0; i < 60; i++) {
            goal.canUse();
        }
        if (!goal.canUse()) {
            helper.fail("Expected a shared target in range to permit a charge.");
            return;
        }

        // The target can expire or disappear between the goal selector's canUse and start.
        brute.getBrain().eraseMemory(memory);
        goal.start();
        if (goal.canContinueToUse() || brute.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE)) {
            helper.fail("A charge without a target must not start or grant resistance.");
            return;
        }

        brute.getBrain().setMemory(memory, destination);
        goal.start();
        if (!goal.canContinueToUse() || brute.getDeltaMovement().x <= 0.0D) {
            helper.fail("A valid shared target must still start the charge in its direction.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void mobBrainCombatXpSelfPromotesAndFeedsBackToHive(GameTestHelper helper) {
        var level = helper.getLevel();
        var hive = HiveMindSavedData.get(level);
        hive.resetAll();

        var brute = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 2, 1, 2);
        com.alex.mycelialmind.entity.ai.brain.hive.HiveBrainBridge.addCombatXp(
                level, brute, com.alex.mycelialmind.hive.StimulusType.PROJECTILE, 100);
        if (brute.getEvolutionRank() != EvolutionRank.MUTATED
                || hive.getStimulusScore(com.alex.mycelialmind.hive.StimulusType.PROJECTILE) < 1.9) {
            helper.fail("Expected 100 Brain XP to self-promote ChitinBrute to MUTATED and feed +2.0 stimulus to Hive.");
            return;
        }

        var behemoth = helper.spawnWithNoFreeWill(ModEntities.SPORE_BEHEMOTH.get(), 4, 1, 2);
        com.alex.mycelialmind.entity.ai.brain.hive.HiveBrainBridge.addCombatXp(
                level, behemoth, com.alex.mycelialmind.hive.StimulusType.MELEE, 250);
        if (behemoth.getEvolutionRank() != EvolutionRank.ELITE) {
            helper.fail("Expected mini-boss SporeBehemoth to self-promote to ELITE at 250 Brain XP.");
            return;
        }

        var boss = helper.spawnWithNoFreeWill(ModEntities.HIVE_CORE.get(), 6, 1, 2);
        com.alex.mycelialmind.entity.ai.brain.hive.HiveBrainBridge.addCombatXp(
                level, boss, com.alex.mycelialmind.hive.StimulusType.MAGIC, 300);
        if (boss.getEvolutionRank() != EvolutionRank.BASE) {
            helper.fail("Expected main boss HiveCoreBoss to be excluded from Brain XP self-promotion.");
            return;
        }

        hive.resetAll();
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void sblBehavioursRegenAtNodePatrolHotspotAndScoreAllyCohesion(GameTestHelper helper) {
        var level = helper.getLevel();
        var hive = HiveMindSavedData.get(level);
        hive.resetAll();
        com.alex.mycelialmind.hive.HiveBlackboard.clear(level);

        BlockPos nodePos = helper.absolutePos(new BlockPos(4, 1, 2));
        level.setBlockAndUpdate(nodePos, ModBlocks.MYCELIAL_NODE.get().defaultBlockState());
        BlockPos hotspot = helper.absolutePos(new BlockPos(20, 1, 20));
        hive.recordCombatHotspot(hotspot, 30.0, level.getGameTime(), com.alex.mycelialmind.hive.StimulusType.MELEE);

        var mob = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 3, 1, 2);
        var ally1 = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 4, 1, 3);
        var ally2 = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 5, 1, 2);
        mob.setHealth(mob.getMaxHealth() * 0.5F);
        float hpBefore = mob.getHealth();

        new com.alex.mycelialmind.entity.ai.brain.hive.HiveMindSensor().tick(level, mob);
        if (com.alex.mycelialmind.entity.ai.brain.hive.HiveBrainBridge.getNearbyAllyCount(mob) < 2) {
            helper.fail("Expected HiveMindSensor to count >= 2 nearby allies.");
            return;
        }
        var dummyTarget = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        float squadCharge =
                com.alex.mycelialmind.entity.ai.HiveUtilityEvaluator.evaluateChargeUtility(mob, dummyTarget);
        if (squadCharge < 0.25F) {
            helper.fail("Expected >= 2 allies cohesion to boost charge utility >= 0.25, got " + squadCharge);
            return;
        }

        new com.alex.mycelialmind.entity.ai.brain.hive.HiveNodeRegenBehaviour()
                .tryStart(level, mob, level.getGameTime());
        new com.alex.mycelialmind.entity.ai.brain.hive.HiveHotspotPatrolBehaviour()
                .tryStart(level, mob, level.getGameTime());

        boolean healed = mob.getHealth() > hpBefore;
        boolean hasWalkTarget = mob.getBrain()
                .getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET)
                .isPresent();

        PurificationZoneTracker.get(level).removeNode(nodePos);
        level.removeBlock(nodePos, false);
        com.alex.mycelialmind.hive.HiveBlackboard.clear(level);
        hive.resetAll();
        ally1.discard();
        ally2.discard();

        if (!healed || !hasWalkTarget) {
            helper.fail("Expected HiveNodeRegenBehaviour to heal (" + healed
                    + ") and HiveHotspotPatrolBehaviour to set WALK_TARGET (" + hasWalkTarget + ").");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void aiGoalsHandleRemovedTargetAndEmptyWorldGracefully(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var brute = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 2, 1, 2);
        var spitter = helper.spawnWithNoFreeWill(ModEntities.ACID_SPITTER.get(), 4, 1, 2);
        var dummyTarget = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 3, 1, 4);
        brute.setTarget(dummyTarget);
        spitter.setTarget(dummyTarget);
        dummyTarget.discard();

        var chargeGoal = new com.alex.mycelialmind.entity.ai.BruteChargeGoal(brute);
        var kiteGoal = new com.alex.mycelialmind.entity.ai.KitingRetreatGoal(spitter, 1.15D);
        var regroupGoal = new com.alex.mycelialmind.entity.ai.HiveRegroupGoal(spitter, 1.15D);
        new com.alex.mycelialmind.entity.ai.brain.hive.HiveMindSensor().tick(level, brute);

        if (chargeGoal.canUse() || kiteGoal.canUse()) {
            helper.fail("Goals should not activate for discarded target.");
            return;
        }
        regroupGoal.canUse();
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "algorithm_integration")
    public static void influenceMapPropagationDecayAndBlackboardClear(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        com.alex.mycelialmind.hive.HiveBlackboard.clear(level);
        var map = com.alex.mycelialmind.hive.HiveBlackboard.getInfluenceMap(level);
        BlockPos origin = helper.absolutePos(new BlockPos(4, 1, 4));
        BlockPos eastChunkPos = origin.offset(16, 0, 0);

        map.addInfluence(origin, 0.6F, 0.8F, 1.0F);
        var center = map.sample(origin);
        var east = map.sample(eastChunkPos);
        var grad = map.samplePheromoneGradient(origin.offset(-16, 0, 0));

        if (center.pheromone() < 0.99F || east.pheromone() <= 0.0F || grad.x <= 0.1D) {
            helper.fail(String.format(
                    "InfluenceMap propagation/gradient invalid: center=%.2f east=%.2f gradX=%.2f",
                    center.pheromone(), east.pheromone(), grad.x));
            return;
        }

        for (int i = 0; i < 60; i++) {
            map.stepDecay(0.85F);
        }
        if (map.cellCount() != 0) {
            helper.fail("InfluenceMap failed to prune decayed cells: remaining=" + map.cellCount());
            return;
        }
        com.alex.mycelialmind.hive.HiveBlackboard.clear(level);
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "entity_ai_local")
    public static void swarmSteeringSeparatesNearbyAllies(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int arenaY = 180;
        for (int x = 0; x <= 2; x++) {
            for (int z = 0; z <= 2; z++) {
                helper.setBlock(new BlockPos(x, arenaY, z), Blocks.STONE);
            }
        }
        var m1 = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 1, arenaY + 1, 1);
        var m2 = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 1, arenaY + 1, 2);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        level.getEntitiesOfClass(
                                        MycelialMob.class,
                                        m1.getBoundingBox().inflate(5.5D),
                                        mob -> mob == m2 && mob.isAlive())
                                .contains(m2),
                        "Steering test must find its nearby ally after entity registration"))
                .thenExecute(() -> {
                    try {
                        var steering = com.alex.mycelialmind.hive.HiveSwarmCoordinator.computeSteeringOffset(m1, level);
                        helper.assertTrue(
                                steering.z < 0.0D && steering.length() <= 2.21D,
                                "Steering separation failed: z=" + steering.z + " len=" + steering.length());
                    } finally {
                        m1.discard();
                        m2.discard();
                    }
                })
                .thenSucceed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "algorithm_integration")
    public static void hiveAiExcludesSymbioticNodesAndReactsToDronesAndInfluence(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var tracker = PurificationZoneTracker.get(level);
        com.alex.mycelialmind.hive.HiveBlackboard.clear(level);
        var hive = HiveMindSavedData.get(level);
        hive.resetAll();

        BlockPos symbioticPos = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockPos relayPos = helper.absolutePos(new BlockPos(8, 1, 8));
        tracker.addNode(symbioticPos, com.alex.mycelialmind.world.SynapticNodeType.SYMBIOTIC);
        tracker.addNode(relayPos, com.alex.mycelialmind.world.SynapticNodeType.RELAY);

        try {
            BlockPos nearestEnemy = tracker.findNearestEnemyNode(symbioticPos);
            if (!relayPos.equals(nearestEnemy)) {
                helper.fail("findNearestEnemyNode should skip SYMBIOTIC node and return RELAY, got: " + nearestEnemy);
                return;
            }

            var drone = helper.spawnWithNoFreeWill(ModEntities.PURIFIER_DRONE.get(), 4, 1, 4);
            var spitter = helper.spawnWithNoFreeWill(ModEntities.ACID_SPITTER.get(), 4, 1, 5);
            var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            player.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(6.0D, 1.0D, 6.0D)));

            float baseKite = com.alex.mycelialmind.entity.ai.HiveUtilityEvaluator.evaluateKiteUtility(spitter, player);
            float baseRegroup = com.alex.mycelialmind.entity.ai.HiveUtilityEvaluator.evaluateRegroupUtility(spitter);

            com.alex.mycelialmind.hive.HiveBlackboard.getInfluenceMap(level)
                    .addInfluence(spitter.blockPosition(), -0.60F, 0.90F, 0.0F);
            float threatenedKite =
                    com.alex.mycelialmind.entity.ai.HiveUtilityEvaluator.evaluateKiteUtility(spitter, player);
            float threatenedRegroup =
                    com.alex.mycelialmind.entity.ai.HiveUtilityEvaluator.evaluateRegroupUtility(spitter);

            if (threatenedKite <= baseKite || threatenedRegroup <= baseRegroup) {
                helper.fail(String.format(
                        "Influence threat did not raise kite/regroup utility: kite %.3f->%.3f, regroup %.3f->%.3f",
                        baseKite, threatenedKite, baseRegroup, threatenedRegroup));
                return;
            }

            var relaxationSquad = com.alex.mycelialmind.hive.HiveSquadComposer.composeWaveSquad(
                    hive,
                    com.alex.mycelialmind.hive.HiveDoctrine.ADAPTIVE_HUNT,
                    25,
                    level.getRandom(),
                    com.alex.mycelialmind.hive.HiveBlackboard.PacingPhase.RELAXATION,
                    0,
                    false);
            var tideSquad = com.alex.mycelialmind.hive.HiveSquadComposer.composeWaveSquad(
                    hive,
                    com.alex.mycelialmind.hive.HiveDoctrine.SIEGE_ASSAULT,
                    75,
                    level.getRandom(),
                    com.alex.mycelialmind.hive.HiveBlackboard.PacingPhase.PEAK,
                    1,
                    true);
            if (relaxationSquad.size() != 2
                    || tideSquad.size() != 7
                    || tideSquad.get(0) != ModEntities.SPORE_ARCHITECT.get()) {
                helper.fail("Squad composer pacing/tide/symbiotic modulation mismatch: relax=" + relaxationSquad.size()
                        + " tide=" + tideSquad.size());
                return;
            }

            drone.discard();
            spitter.discard();
            helper.succeed();
        } finally {
            tracker.removeNode(symbioticPos);
            tracker.removeNode(relayPos);
            com.alex.mycelialmind.hive.HiveBlackboard.clear(level);
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "algorithm_integration")
    public static void gdxAiTacticalTreeArriveSteeringAndFastNoiseFlow(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var brute = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 2, 1, 2);
        var ally = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 2, 1, 3);
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(8.0D, 1.0D, 2.0D)));

        var arriveVec = com.alex.mycelialmind.hive.HiveSwarmCoordinator.computeTacticalArriveSteering(
                brute, player.position(), level);
        if (arriveVec.x <= 0.0D || arriveVec.length() > 2.21D) {
            helper.fail("Native Arrive+BlendedSteering invalid: vec=" + arriveVec);
            return;
        }

        var flow = com.alex.mycelialmind.world.MycelialFastNoise.organicFlow2D(
                brute.getX(), brute.getZ(), level.getSeed() + brute.getId(), 1.0D);
        if (Math.abs(flow.x) > 1.0D || Math.abs(flow.z) > 1.0D) {
            helper.fail("FastNoiseLite organicFlow2D out of bounds: " + flow);
            return;
        }

        var bb = brute.getAiBlackboard();
        var tree = com.alex.mycelialmind.entity.ai.HiveTacticalTree.create(bb);
        bb.populateFromMob(brute, player);
        tree.step();
        if (brute.getTacticalIntent() == com.alex.mycelialmind.entity.ai.HiveAiBlackboard.TacticalIntent.NONE) {
            helper.fail("HiveTacticalTree failed to select active combat intent with live target");
            return;
        }

        brute.discard();
        ally.discard();
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "algorithm_integration")
    public static void hiveMindSensorFiltersSymbioticNodesDetectsDronesAndReadsDecoys(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var tracker = PurificationZoneTracker.get(level);
        com.alex.mycelialmind.hive.HiveBlackboard.clear(level);
        var hive = HiveMindSavedData.get(level);
        hive.resetAll();

        BlockPos symPos = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockPos relayPos = helper.absolutePos(new BlockPos(10, 1, 10));
        BlockPos decoyPos = helper.absolutePos(new BlockPos(6, 1, 6));
        tracker.addNode(symPos, com.alex.mycelialmind.world.SynapticNodeType.SYMBIOTIC);
        tracker.addNode(relayPos, com.alex.mycelialmind.world.SynapticNodeType.RELAY);

        var mob = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 3, 1, 3);
        var drone = helper.spawnWithNoFreeWill(ModEntities.PURIFIER_DRONE.get(), 4, 1, 4);
        try {
            com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.registerDecoy(level, decoyPos, 200);
            // Clear recent target set by registerDecoy so we test HiveMindSensor's decoy fallback
            com.alex.mycelialmind.hive.HiveBlackboard.clear(level);

            var sensor = new com.alex.mycelialmind.entity.ai.brain.hive.HiveMindSensor();
            sensor.doTick(level, mob);

            BlockPos sensedNode = com.alex.mycelialmind.entity.ai.brain.hive.HiveBrainBridge.getNearestNodePos(mob);
            BlockPos sensedShared = com.alex.mycelialmind.entity.ai.brain.hive.HiveBrainBridge.getSharedTargetPos(mob);
            float droneThreat = com.alex.mycelialmind.hive.HiveBlackboard.getInfluenceMap(level)
                    .sample(drone.blockPosition())
                    .threat();

            if (!relayPos.equals(sensedNode)) {
                helper.fail("HiveMindSensor picked wrong nearest node (expected RELAY, got " + sensedNode + ")");
                return;
            }
            if (!decoyPos.equals(sensedShared)) {
                helper.fail("HiveMindSensor did not sense active NeuralEchoDecoy into SHARED_TARGET_POS, got "
                        + sensedShared);
                return;
            }
            if (droneThreat <= 0.0F) {
                helper.fail("HiveMindSensor did not record PurifierDrone threat into HiveInfluenceMap");
                return;
            }

            helper.succeed();
        } finally {
            mob.discard();
            drone.discard();
            tracker.removeNode(symPos);
            tracker.removeNode(relayPos);
            com.alex.mycelialmind.hive.HiveBlackboard.clear(level);
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "algorithm_integration")
    public static void mycelialMobStaggeredTacticalTreeAndSwarmOrganicApproach(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var spitter = helper.spawnWithNoFreeWill(ModEntities.ACID_SPITTER.get(), 2, 1, 2);
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(8.0D, 1.0D, 8.0D)));
        spitter.setTarget(player);

        net.minecraft.world.phys.Vec3 approach =
                com.alex.mycelialmind.hive.HiveSwarmCoordinator.computeSwarmApproachPos(spitter, player);
        if (!Double.isFinite(approach.x) || !Double.isFinite(approach.z)) {
            helper.fail("computeSwarmApproachPos returned non-finite coords: " + approach);
            return;
        }

        // Observe the staggered BehaviorTree as soon as it publishes an active intent, up to six ticks.
        long intentDeadline = helper.getTick() + 6L;
        boolean[] finished = {false};
        helper.onEachTick(() -> {
            if (finished[0]) {
                return;
            }
            var intent = spitter.getTacticalIntent();
            if (intent != com.alex.mycelialmind.entity.ai.HiveAiBlackboard.TacticalIntent.NONE) {
                finished[0] = true;
                spitter.discard();
                helper.succeed();
            } else if (helper.getTick() >= intentDeadline) {
                finished[0] = true;
                spitter.discard();
                helper.fail("MycelialMob staggered BehaviorTree did not produce active TacticalIntent within 6 ticks");
            }
        });
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "algorithm_integration")
    public static void hiveWaveDirectorPacingTideAndSymbioticCounterSquad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        com.alex.mycelialmind.hive.HiveBlackboard.clear(level);
        var hive = HiveMindSavedData.get(level);
        hive.resetAll();

        // Stress pacing transitions: BUILD_UP -> PEAK -> RELAXATION
        if (com.alex.mycelialmind.hive.HiveBlackboard.getPacingPhase(level)
                != com.alex.mycelialmind.hive.HiveBlackboard.PacingPhase.BUILD_UP) {
            helper.fail("Expected initial BUILD_UP pacing phase");
            return;
        }
        com.alex.mycelialmind.hive.HiveBlackboard.recordCombatStress(level, 0.70F);
        if (com.alex.mycelialmind.hive.HiveBlackboard.getPacingPhase(level)
                != com.alex.mycelialmind.hive.HiveBlackboard.PacingPhase.PEAK) {
            helper.fail("Expected PEAK pacing phase at 0.70 stress");
            return;
        }
        com.alex.mycelialmind.hive.HiveBlackboard.recordCombatStress(level, 0.25F);
        if (com.alex.mycelialmind.hive.HiveBlackboard.getPacingPhase(level)
                != com.alex.mycelialmind.hive.HiveBlackboard.PacingPhase.RELAXATION) {
            helper.fail("Expected RELAXATION pacing phase after >= 0.90 stress spike");
            return;
        }

        var normalSquad = com.alex.mycelialmind.hive.HiveSquadComposer.composeWaveSquad(
                hive,
                com.alex.mycelialmind.hive.HiveDoctrine.FORAGING,
                25,
                level.getRandom(),
                com.alex.mycelialmind.hive.HiveBlackboard.PacingPhase.BUILD_UP,
                0,
                false);
        var relaxSquad = com.alex.mycelialmind.hive.HiveSquadComposer.composeWaveSquad(
                hive,
                com.alex.mycelialmind.hive.HiveDoctrine.FORAGING,
                25,
                level.getRandom(),
                com.alex.mycelialmind.hive.HiveBlackboard.PacingPhase.RELAXATION,
                0,
                false);
        if (normalSquad.size() != 3 || relaxSquad.size() != 2) {
            helper.fail("Pacing squad size mismatch: normal=" + normalSquad.size() + " relax=" + relaxSquad.size());
            return;
        }
        com.alex.mycelialmind.hive.HiveBlackboard.clear(level);
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void synapticBenchSynthesizesChimeraOvum(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos benchPos = helper.absolutePos(new BlockPos(2, 1, 2));
        level.setBlockAndUpdate(
                benchPos, ModBlocks.SYNAPTIC_RESEARCH_BENCH.get().defaultBlockState());
        if (!(level.getBlockEntity(benchPos)
                instanceof com.alex.mycelialmind.block.entity.SynapticBenchBlockEntity bench)) {
            helper.fail("Missing SynapticBenchBlockEntity.");
            return;
        }
        bench.setLabTier(3);
        bench.getInventory().setStackInSlot(1, new ItemStack(ModItems.MYCELIAL_BIOMASS.get()));
        bench.getInventory().setStackInSlot(2, new ItemStack(ModItems.NEURAL_ECHO_CORE.get()));
        // Blank untyped sample must NOT synthesize Chimera Ovum
        bench.getInventory().setStackInSlot(0, new ItemStack(ModItems.GENETIC_SAMPLE.get()));
        ItemStack untypedOut = bench.getInventory().getStackInSlot(3);
        ItemStack typedSample = new ItemStack(ModItems.GENETIC_SAMPLE.get());
        typedSample.set(ModDataComponents.TRAIT_ID.get(), AdaptationTrait.MELEE_THORNS.id());
        bench.getInventory().setStackInSlot(0, typedSample);
        ItemStack out = bench.getInventory().getStackInSlot(3);
        level.removeBlock(benchPos, false);

        if (!untypedOut.isEmpty() || !out.is(ModItems.CHIMERA_OVUM.get())) {
            helper.fail(
                    "Expected Chimera Ovum output only for typed sample, got untyped=" + untypedOut + " typed=" + out);
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void chimeraHatchRandomizesGenesConsumesStabilityAndEnforcesLimit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos nodePos = helper.absolutePos(new BlockPos(2, 1, 2));
        level.setBlockAndUpdate(nodePos, ModBlocks.SYMBIOTIC_NODE.get().defaultBlockState());
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        tracker.addNode(nodePos, com.alex.mycelialmind.world.SynapticNodeType.SYMBIOTIC);

        if (!(level.getBlockEntity(nodePos) instanceof com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity be)) {
            helper.fail("Missing SynapticNodeBlockEntity.");
            return;
        }
        be.setSymbioticStability(100);
        // The empty template uses a barrier shell one block from center; clear enough room
        // for the Chimera's full bounding box and the two-block spawn height.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 1; dy <= 2; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    level.setBlockAndUpdate(nodePos.offset(dx, dy, dz), Blocks.AIR.defaultBlockState());
                }
            }
        }

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(nodePos.getX() + 0.5, nodePos.getY() + 1.0, nodePos.getZ() - 2.5);
        ItemStack ovum = new ItemStack(ModItems.CHIMERA_OVUM.get(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, ovum);

        var ctx = new net.minecraft.world.item.context.UseOnContext(
                player,
                InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(nodePos), Direction.UP, nodePos, false));
        var firstRes = ovum.getItem().useOn(ctx);
        int stabilityAfterFirst = be.getSymbioticStability();
        var secondRes = ovum.getItem().useOn(ctx);

        var chimeras = level.getEntitiesOfClass(
                com.alex.mycelialmind.entity.MycelialChimeraEntity.class, new AABB(nodePos).inflate(8.0D));
        boolean distinctGenes = !chimeras.isEmpty()
                && chimeras.get(0).getChassisGene() != chimeras.get(0).getMutationGene();
        chimeras.forEach(com.alex.mycelialmind.entity.MycelialChimeraEntity::discard);
        level.removeBlock(nodePos, false);
        tracker.removeNode(nodePos);

        if (!firstRes.consumesAction()
                || stabilityAfterFirst != 65
                || secondRes != net.minecraft.world.InteractionResult.FAIL
                || chimeras.size() != 1
                || !distinctGenes) {
            helper.fail(String.format(
                    "Chimera hatch/limit failed: first=%s stab=%d second=%s count=%d distinct=%s",
                    firstRes, stabilityAfterFirst, secondRes, chimeras.size(), distinctGenes));
            return;
        }
        helper.succeed();
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "chimera_evolution",
            timeoutTicks = 200)
    public static void chimeraGeneRerollRankEvolutionAndAutonomousMutation(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(3, 1, 3));
        List<ChunkPos> forced = forceArenaChunks(helper, -4, 10, -4, 10);
        MycelialChimeraEntity[] chimera = new MycelialChimeraEntity[1];
        SporelingEntity[] hostile = new SporelingEntity[1];
        double[] health = new double[3];
        boolean[] distinct = new boolean[1];

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, center, 4), "Chimera arena chunks must be entity-ticking"))
                .thenExecute(() -> {
                    chimera[0] = helper.spawnWithNoFreeWill(ModEntities.MYCELIAL_CHIMERA.get(), 3, 1, 3);
                    chimera[0].setNoGravity(true);
                    chimera[0].setGenes(AdaptationTrait.BLAST_SHIELDED, AdaptationTrait.PROJECTILE_DEFLECT);
                    health[0] = chimera[0].getMaxHealth();
                    chimera[0].promoteRank(EvolutionRank.MUTATED);
                    health[1] = chimera[0].getMaxHealth();
                    chimera[0].promoteRank(EvolutionRank.ELITE);
                    health[2] = chimera[0].getMaxHealth();
                    chimera[0].randomizeGenes(level.getRandom());
                    distinct[0] = chimera[0].getChassisGene() != chimera[0].getMutationGene();
                    hostile[0] = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 6, 1, 3);
                    hostile[0].setNoGravity(true);
                    hostile[0].setInvulnerable(true);
                    chimera[0].setGenes(AdaptationTrait.MELEE_THORNS, AdaptationTrait.BLAST_SHIELDED);
                })
                .thenWaitUntil(() -> helper.assertTrue(
                        level.getEntitiesOfClass(
                                        net.minecraft.world.entity.monster.Monster.class,
                                        hostile[0].getBoundingBox().inflate(1.0D))
                                .contains(hostile[0]),
                        "Chimera target must be indexed before testing its ability"))
                .thenExecute(() -> {
                    try {
                        boolean firedAbility = chimera[0].tickAutonomousMutationAbility(level);
                        helper.assertTrue(
                                health[1] > health[0] && health[2] > health[1] && distinct[0] && firedAbility,
                                String.format(
                                        "Chimera evolution/ability failed: hp0=%.1f hpM=%.1f hpE=%.1f distinct=%s fired=%s",
                                        health[0], health[1], health[2], distinct[0], firedAbility));
                    } finally {
                        hostile[0].discard();
                        chimera[0].discard();
                        releaseArenaChunks(level, forced);
                    }
                })
                .thenSucceed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "general_polish")
    public static void synapticMimicDeceptionSabotageUnmaskShockAndSymbioticMirrorWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        BlockPos origin = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockPos turretPos = helper.absolutePos(new BlockPos(4, 1, 2));
        BlockPos symPos = helper.absolutePos(new BlockPos(2, 1, 5));
        BlockPos decoyPos = helper.absolutePos(new BlockPos(5, 1, 5));
        var mimic = helper.spawnWithNoFreeWill(ModEntities.SYNAPTIC_MIMIC.get(), 2, 1, 2);
        Player mock = helper.makeMockPlayer(GameType.SURVIVAL);
        mock.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
        try {
            hive.resetAll();
            tracker.clearAll();
            com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.clearDecoys(level);

            mimic.setMimicPersona(
                    com.alex.mycelialmind.hive.SynapticMimicArchitectureEngine.MimicPersona.INFILTRATION_SPOOF);
            mimic.setUnmasked(false);
            helper.assertTrue(
                    MycelialMob.isFriendlyToPlayer(mimic, mock),
                    "Covert INFILTRATION_SPOOF Mimic must spoof friendliness to player and turret filters.");
            mock.addEffect(new MobEffectInstance(ModEffects.SYNAPTIC_VISION, 200, 0));
            helper.assertFalse(
                    MycelialMob.isFriendlyToPlayer(mimic, mock),
                    "SYNAPTIC_VISION must pierce Mimic diplomatic spoofing.");
            mock.removeEffect(ModEffects.SYNAPTIC_VISION);

            hive.recordHabit(
                    com.alex.mycelialmind.hive.PlayerHabit.HIGH_MOBILITY,
                    HiveMindSavedData.HABIT_ACTIVATION_THRESHOLD + 5.0);
            mock.getData(ModAttachments.SYMBIOSIS)
                    .equipMutagen(com.alex.mycelialmind.symbiosis.SymbioticMutagen.KINETIC_STRAFE);
            var stance = mimic.evaluateTargetStance(mock);
            helper.assertTrue(
                    stance == com.alex.mycelialmind.entity.SynapticMimicEntity.MimicStance.SPORE_MARKSMAN,
                    "Mimic must counter HIGH_MOBILITY habit with SPORE_MARKSMAN stance.");

            level.setBlockAndUpdate(
                    turretPos, ModBlocks.PURIFICATION_TURRET.get().defaultBlockState());
            level.setBlockAndUpdate(symPos, ModBlocks.SYMBIOTIC_NODE.get().defaultBlockState());
            tracker.addNode(symPos, com.alex.mycelialmind.world.SynapticNodeType.SYMBIOTIC);
            com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.registerDecoy(level, decoyPos, 200);
            helper.assertTrue(
                    com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.hasActiveDecoyNear(level, decoyPos, 2),
                    "Decoy must be active before Mimic sabotage.");

            boolean sabotaged = mimic.tryExecuteNetworkSabotage(level, mock);
            helper.assertTrue(sabotaged, "Mimic network sabotage must trigger against nearby defenses/nodes/decoys.");
            var turretBe = level.getBlockEntity(turretPos)
                            instanceof com.alex.mycelialmind.block.entity.PurificationTurretBlockEntity t
                    ? t
                    : null;
            var symBe =
                    level.getBlockEntity(symPos) instanceof com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity s
                            ? s
                            : null;
            helper.assertTrue(turretBe != null && turretBe.isJammed(), "Sabotage must jam nearby PurificationTurret.");
            helper.assertTrue(
                    symBe != null && symBe.getSymbioticStability() < 100,
                    "Sabotage must drain SymbioticNode stability.");
            helper.assertFalse(
                    com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.hasActiveDecoyNear(level, decoyPos, 2),
                    "Sabotage must consume/invert nearby NeuralEchoDecoy.");

            hive.startDeception(StimulusType.FIRE, level.getGameTime());
            ItemStack scanner = new ItemStack(ModItems.BIO_SCANNER.get());
            scanner.interactLivingEntity(mock, mimic, net.minecraft.world.InteractionHand.MAIN_HAND);

            helper.assertTrue(
                    mimic.isUnmasked() && mimic.isDesynced() && mimic.getShockTicks() > 0,
                    "BioScanner interaction must unmask Mimic and inflict Desync + Synaptic Shock.");
            helper.assertTrue(mimic.wasUnmaskedByCounterplay(), "Counterplay unmask flag must be recorded for loot.");
            helper.assertFalse(
                    hive.isDeceptionActive(level.getGameTime()),
                    "Synaptic Shock must clear active Pavlovian deception.");
            helper.assertFalse(turretBe.isJammed(), "Synaptic Shock must clear jam on nearby PurificationTurret.");
            helper.assertTrue(
                    mimic.getParasitizedMutagen() == null, "Synaptic Shock/Desync must strip parasitized mutagen.");

            helper.succeed();
        } finally {
            com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.clearDecoys(level);
            tracker.clearAll();
            hive.resetAll();
            mock.getData(ModAttachments.SYMBIOSIS).clearMutagens();
            level.setBlockAndUpdate(turretPos, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(symPos, Blocks.AIR.defaultBlockState());
            mimic.discard();
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void bossCombatArchitectureStateMachineCarapaceBreakAndPhasesWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var behemoth = helper.spawnWithNoFreeWill(ModEntities.SPORE_BEHEMOTH.get(), 2, 1, 2);
        Player mock = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos origin = helper.absolutePos(new BlockPos(2, 1, 2));
        mock.setPos(origin.getX() + 6.5, origin.getY(), origin.getZ() + 0.5);
        try {
            behemoth.setTarget(mock);
            behemoth.startAttackWindup(
                    level,
                    com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossAttackId.BEHEMOTH_SEISMIC_SLAM,
                    mock,
                    1,
                    false);
            helper.assertTrue(
                    behemoth.getCombatState()
                            == com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossCombatState.WINDUP,
                    "Boss must enter WINDUP when an attack starts.");
            boolean sawTelegraphLock = false;
            boolean sawActive = false;
            boolean sawRecovery = false;
            for (int t = 0; t < 70; t++) {
                behemoth.customServerAiStep();
                if (behemoth.isTelegraphLocked()) {
                    sawTelegraphLock = true;
                }
                var st = behemoth.getCombatState();
                if (st == com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossCombatState.ACTIVE) {
                    sawActive = true;
                } else if (st == com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossCombatState.RECOVERY) {
                    sawRecovery = true;
                }
            }
            helper.assertTrue(
                    sawTelegraphLock && sawActive && sawRecovery,
                    "Boss state machine must progress through WINDUP (with lock-in) -> ACTIVE -> RECOVERY.");

            behemoth.setHealth(behemoth.getMaxHealth());
            behemoth.invulnerableTime = 0;
            behemoth.hurt(level.damageSources().magic(), 500.0F);
            helper.assertTrue(
                    behemoth.isAlive() && behemoth.getHealth() >= behemoth.getMaxHealth() * 0.45F,
                    "Phase-skip damage clamp must stop a single massive hit just past the Phase 2 threshold.");
            behemoth.setHealth(behemoth.getMaxHealth());

            behemoth.aiStep();
            var parts = behemoth.getParts();
            com.alex.mycelialmind.entity.MycelialBossPart weakPart =
                    (com.alex.mycelialmind.entity.MycelialBossPart) parts[0];
            com.alex.mycelialmind.entity.MycelialBossPart carapacePart =
                    (com.alex.mycelialmind.entity.MycelialBossPart) parts[1];
            double weakYBefore = weakPart.getY();

            for (int hit = 0; hit < 10 && !behemoth.isCarapaceBroken(); hit++) {
                behemoth.invulnerableTime = 0;
                carapacePart.hurt(level.damageSources().magic(), 12.0F);
            }
            helper.assertTrue(
                    behemoth.isCarapaceBroken(), "Sustained hits to ARMORED_CARAPACE must shatter the carapace.");
            helper.assertTrue(behemoth.isBossStaggered(), "Carapace break must trigger STAGGERED state.");
            behemoth.aiStep();
            helper.assertTrue(
                    weakPart.getY() < weakYBefore - 0.5D,
                    "Shattering carapace must physically lower WEAK_POINT hitbox for melee punishment.");

            behemoth.setHealth(behemoth.getMaxHealth() * 0.45F);
            behemoth.customServerAiStep();
            helper.assertTrue(
                    behemoth.getBehemothPhase() == 2, "SporeBehemoth must transition to Phase 2 below 50% HP.");
            helper.assertFalse(behemoth.isCarapaceBroken(), "Phase transition must restore carapace integrity.");

            helper.succeed();
        } finally {
            behemoth.discard();
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "algorithm_integration")
    public static void cleanRoomAiThreatTableEpisodicMemoryHazardEvadeAndShelterWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveBlackboard.clear(level);
        var brute = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 4, 1, 4);
        var restoredBrute = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 5, 1, 4);
        var architect = helper.spawnWithNoFreeWill(ModEntities.SPORE_ARCHITECT.get(), 6, 1, 4);
        var targetA = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.IRON_GOLEM, 2, 1, 4);
        var targetB = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.IRON_GOLEM, 8, 1, 4);
        var grenade = new PurifierGrenadeProjectile(level, targetA);
        try {
            brute.invulnerableTime = 0;
            brute.hurt(level.damageSources().mobAttack(targetA), 2.0F);
            brute.invulnerableTime = 0;
            brute.hurt(level.damageSources().mobAttack(targetB), 14.0F);
            brute.resolveThreatTableTarget(level);
            helper.assertTrue(
                    brute.getTarget() == targetB,
                    "MobThreatTable must prioritize higher-threat attacker B over light attacker A.");
            String grudgeKey = com.alex.mycelialmind.hive.MobEpisodicMemory.grudgeKey(targetB.getUUID());
            helper.assertTrue(
                    brute.getEpisodicMemory().hasMemory(grudgeKey),
                    "Heavy hit must record personal grudge in MobEpisodicMemory.");

            brute.getEpisodicMemory()
                    .remember(com.alex.mycelialmind.hive.MobEpisodicMemory.KEY_TRAUMA_GRENADE, level.getGameTime());
            net.minecraft.nbt.CompoundTag saved = new net.minecraft.nbt.CompoundTag();
            brute.addAdditionalSaveData(saved);
            restoredBrute.readAdditionalSaveData(saved);
            helper.assertTrue(
                    restoredBrute
                            .getEpisodicMemory()
                            .hasMemory(com.alex.mycelialmind.hive.MobEpisodicMemory.KEY_TRAUMA_GRENADE),
                    "Episodic grenade trauma must persist across NBT save/load.");
            helper.assertTrue(
                    restoredBrute.getEpisodicMemory().hasMemory(grudgeKey),
                    "Episodic grudge must persist across NBT save/load.");

            BlockPos brutePos = brute.blockPosition();
            grenade.setPos(brutePos.getX() + 2.0D, brutePos.getY() + 0.5D, brutePos.getZ() + 0.5D);
            level.addFreshEntity(grenade);
            var evadeGoal = new com.alex.mycelialmind.entity.ai.ImminentHazardEvadeGoal(brute);
            helper.assertTrue(
                    evadeGoal.canUse(), "ImminentHazardEvadeGoal must activate for nearby PurifierGrenadeProjectile.");

            HiveBlackboard.broadcastTacticalAlarm(
                    level, architect.blockPosition().offset(2, 0, 0), 20.0D, 100);
            var shelterGoal = new com.alex.mycelialmind.entity.ai.TacticalShelterGoal(architect);
            helper.assertTrue(
                    shelterGoal.canUse(),
                    "TacticalShelterGoal must activate on SporeArchitectEntity when TacticalAlarm is broadcast.");

            helper.succeed();
        } finally {
            HiveBlackboard.clear(level);
            grenade.discard();
            targetA.discard();
            targetB.discard();
            architect.discard();
            restoredBrute.discard();
            brute.discard();
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "algorithm_integration")
    public static void fieldEngramAbsorptionPersistsAndSyncs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var fakePlayer = FakePlayerFactory.getMinecraft(level);
        PlayerDiscoveryData discovery = fakePlayer.getData(ModAttachments.DISCOVERY);
        CompoundTag originalTag = discovery.serializeNBT(level.registryAccess());
        discovery.deserializeNBT(level.registryAccess(), new CompoundTag());
        try {
            ItemStack engramStack = com.alex.mycelialmind.item.FieldEngramItem.createStack(
                    com.alex.mycelialmind.hive.FieldEngramId.OUTBREAK_SIGNAL);
            helper.assertTrue(
                    com.alex.mycelialmind.item.FieldEngramItem.getEngramId(engramStack)
                            == com.alex.mycelialmind.hive.FieldEngramId.OUTBREAK_SIGNAL,
                    "FieldEngramItem stack must retain OUTBREAK_SIGNAL engram_id component.");

            fakePlayer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, engramStack);
            engramStack.use(level, fakePlayer, net.minecraft.world.InteractionHand.MAIN_HAND);
            helper.assertTrue(
                    discovery.hasEngram(com.alex.mycelialmind.hive.FieldEngramId.OUTBREAK_SIGNAL),
                    "Using FieldEngramItem must archive the engram in PlayerDiscoveryData.");
            helper.assertTrue(discovery.countDiscoveredEngrams() == 1, "Discovered engram count must increment to 1.");
            helper.assertTrue(
                    engramStack.isEmpty(), "Absorbing FieldEngramItem in survival must consume the stack cleanly.");

            // Re-using an already archived engram does not duplicate count
            ItemStack duplicateStack = com.alex.mycelialmind.item.FieldEngramItem.createStack(
                    com.alex.mycelialmind.hive.FieldEngramId.OUTBREAK_SIGNAL);
            fakePlayer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, duplicateStack);
            duplicateStack.use(level, fakePlayer, net.minecraft.world.InteractionHand.MAIN_HAND);
            helper.assertTrue(
                    discovery.countDiscoveredEngrams() == 1,
                    "Duplicate engram absorption must not inflate discovered count.");

            // NBT persistence and network StreamCodec round-trip
            CompoundTag saved = discovery.serializeNBT(level.registryAccess());
            PlayerDiscoveryData restored = new PlayerDiscoveryData();
            restored.deserializeNBT(level.registryAccess(), saved);
            helper.assertTrue(
                    restored.hasEngram(com.alex.mycelialmind.hive.FieldEngramId.OUTBREAK_SIGNAL),
                    "Engram unlock mask must survive NBT serialization round-trip.");

            DiscoverySyncPayload payload = DiscoverySyncPayload.forPlayer(fakePlayer);
            var buf = io.netty.buffer.Unpooled.buffer();
            DiscoverySyncPayload.STREAM_CODEC.encode(buf, payload);
            DiscoverySyncPayload decoded = DiscoverySyncPayload.STREAM_CODEC.decode(buf);
            helper.assertTrue(
                    decoded.equals(payload) && decoded.discoveredEngramsMask() == discovery.getDiscoveredEngramsMask(),
                    "DiscoverySyncPayload STREAM_CODEC must round-trip discoveredEngramsMask intact.");

            helper.assertTrue(
                    ProgressionGoalEngine.isCodexGateUnlocked(
                            "engram:outbreak_signal",
                            1,
                            false,
                            false,
                            false,
                            restored.getDiscoveredEngramsMask(),
                            false),
                    "Codex gate for absorbed engram must unlock.");
            helper.assertFalse(
                    ProgressionGoalEngine.isCodexGateUnlocked(
                            "engram:overmind_cycle", 4, true, true, false, restored.getDiscoveredEngramsMask(), true),
                    "Codex gate for uncollected engram must remain locked.");

            helper.succeed();
        } finally {
            fakePlayer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            discovery.deserializeNBT(level.registryAccess(), originalTag);
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "algorithm_integration")
    public static void hiveCycleMutatorsScaleBossAndCompleteWithRecord(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel overworld = level.getServer().overworld();
        com.alex.mycelialmind.hive.HiveMindSavedData owHive =
                com.alex.mycelialmind.hive.HiveMindSavedData.get(overworld);
        com.alex.mycelialmind.hive.HiveCycleSavedData cycles =
                com.alex.mycelialmind.hive.HiveCycleSavedData.get(overworld);
        CompoundTag owHiveSnapshot = owHive.save(new CompoundTag(), overworld.registryAccess());
        CompoundTag cyclesSnapshot = cycles.save(new CompoundTag(), overworld.registryAccess());
        var campaign = com.alex.mycelialmind.hive.HiveCampaignProgressData.get(overworld);
        CompoundTag campaignSnapshot = campaign.save(new CompoundTag(), overworld.registryAccess());
        BlockPos dropPos = helper.absolutePos(new BlockPos(4, 2, 4));
        ApexMatriarchEntity matriarch = null;
        try {
            owHive.resetAll();
            cycles.resetAll();
            campaign.restore(new CompoundTag());
            helper.assertFalse(
                    com.alex.mycelialmind.hive.HiveCycleDirector.isCycleUnlocked(overworld),
                    "Hive Cycles must stay locked before Apex Matriarch is defeated.");
            int mask = com.alex.mycelialmind.hive.HiveCycleMutator.PRIMORDIAL_APEX.bitMask()
                    | com.alex.mycelialmind.hive.HiveCycleMutator.SYNAPTIC_SWARM.bitMask()
                    | com.alex.mycelialmind.hive.HiveCycleMutator.HYPER_ADAPTATION.bitMask();
            helper.assertFalse(
                    com.alex.mycelialmind.hive.HiveCycleDirector.startCycle(null, overworld, mask),
                    "startCycle must fail while Matriarch defeat is not recorded.");

            owHive.recordMatriarchDefeat(overworld.getGameTime());
            helper.assertTrue(
                    com.alex.mycelialmind.hive.HiveCycleDirector.isCycleUnlocked(overworld),
                    "Defeating Apex Matriarch must unlock Hive Cycles.");

            var player = new net.neoforged.neoforge.common.util.FakePlayer(
                    level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "CampaignCycleTester"));
            helper.assertFalse(
                    com.alex.mycelialmind.hive.HiveCycleDirector.startCycle(player, overworld, mask),
                    "A survival player must complete an expedition before starting the first cycle");
            helper.assertFalse(cycles.isCycleActive(), "A blocked cycle does not start");
            helper.assertTrue(
                    owHive.isMatriarchRemissionActive(overworld.getGameTime()), "A blocked cycle preserves remission");

            int invalidMask = com.alex.mycelialmind.hive.HiveCycleMutator.ALL_MASK;
            helper.assertFalse(
                    com.alex.mycelialmind.hive.HiveCycleDirector.startCycle(null, overworld, invalidMask),
                    "startCycle must reject selecting more than 3 mutators.");

            campaign.record(com.alex.mycelialmind.hive.HiveCampaignProgressData.Evidence.EXPEDITION_COMPLETED);
            helper.assertTrue(
                    com.alex.mycelialmind.hive.HiveCycleDirector.startCycle(player, overworld, mask),
                    "startCycle must accept 1..3 mutators once Matriarch is defeated.");
            helper.assertTrue(
                    cycles.isCycleActive() && cycles.getActiveMutatorMask() == mask,
                    "HiveCycleSavedData must activate with selected mutators.");
            helper.assertTrue(
                    owHive.getMatriarchRemissionRemainingSeconds(overworld.getGameTime()) == 0,
                    "Starting a Hive Cycle must clear Matriarch remission.");

            var syncPayload = com.alex.mycelialmind.network.CycleProtocolSyncPayload.forLevel(overworld, true);
            var syncBuf = io.netty.buffer.Unpooled.buffer();
            com.alex.mycelialmind.network.CycleProtocolSyncPayload.STREAM_CODEC.encode(syncBuf, syncPayload);
            var decodedSync = com.alex.mycelialmind.network.CycleProtocolSyncPayload.STREAM_CODEC.decode(syncBuf);
            helper.assertTrue(
                    decodedSync.equals(syncPayload) && decodedSync.cycleActive() && decodedSync.openScreen(),
                    "CycleProtocolSyncPayload must round-trip active cycle state intact.");

            matriarch = ModEntities.APEX_MATRIARCH.get().create(level);
            helper.assertTrue(matriarch != null, "ApexMatriarchEntity creation must succeed.");
            com.alex.mycelialmind.hive.HiveCycleDirector.applyBossCycleScaling(matriarch, level);
            helper.assertTrue(
                    matriarch.getMaxHealth() > 700.0F,
                    "PRIMORDIAL_APEX must scale ApexMatriarch max health above 700 HP (got " + matriarch.getMaxHealth()
                            + ").");

            com.alex.mycelialmind.hive.HiveCycleDirector.onMatriarchDefeated(level, dropPos);
            helper.assertFalse(cycles.isCycleActive(), "Defeating ApexMatriarch must close active Hive Cycle.");
            helper.assertTrue(
                    cycles.getCompletedCycles() == 1
                            && cycles.getBestScore() >= 1000
                            && !cycles.getLastCompletedGrade().isEmpty(),
                    "Completed Hive Cycle must record count, score >= 1000, and rank grade.");

            var droppedEngrams = level.getEntitiesOfClass(
                    net.minecraft.world.entity.item.ItemEntity.class,
                    new AABB(dropPos).inflate(4.0D),
                    e -> e.getItem().is(com.alex.mycelialmind.registry.ModItems.FIELD_ENGRAM.get())
                            && com.alex.mycelialmind.item.FieldEngramItem.getEngramId(e.getItem())
                                    == com.alex.mycelialmind.hive.FieldEngramId.OVERMIND_CYCLE);
            helper.assertTrue(
                    !droppedEngrams.isEmpty(), "Completing a Hive Cycle must drop the OVERMIND_CYCLE Field Engram.");

            helper.succeed();
        } finally {
            if (matriarch != null) {
                matriarch.discard();
            }
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(dropPos).inflate(4.0D))
                    .forEach(net.minecraft.world.entity.Entity::discard);
            owHive.restoreFromSnapshot(owHiveSnapshot, overworld.registryAccess());
            cycles.restoreFromSnapshot(cyclesSnapshot, overworld.registryAccess());
            campaign.restore(campaignSnapshot);
            com.alex.mycelialmind.hive.HiveCycleDirector.syncHiveModifiersAcrossDimensions(overworld);
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "hive_brain_clean_room_core")
    public static void hiveBrainCleanRoomEngineDrivesSensorsActivitiesAndComposites(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData.get(level).resetAll();
        HiveBlackboard.clear(level);
        var brute = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 2, 1, 2);
        var spitter = helper.spawnWithNoFreeWill(ModEntities.ACID_SPITTER.get(), 4, 1, 2);
        try {
            helper.assertFalse(
                    net.neoforged.fml.ModList.get().isLoaded("smartbrainlib"),
                    "SmartBrainLib must not be loaded in runtime.");
            helper.assertTrue(
                    brute.getHiveBrainRuntime() != null && spitter.getHiveBrainRuntime() != null,
                    "HiveBrainRuntime must initialize on spawn.");

            // Activity transition: IDLE when safe, FIGHT when ATTACK_TARGET is present
            brute.tickBrain(brute);
            helper.assertTrue(
                    brute.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.IDLE),
                    "Brain should default to IDLE when no ATTACK_TARGET exists.");

            var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            player.moveTo(brute.getX() + 3.0D, brute.getY(), brute.getZ());
            HiveBrainUtils.setTargetOfEntity(brute, player);
            brute.tickBrain(brute);
            helper.assertTrue(
                    brute.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.FIGHT),
                    "Brain should transition to FIGHT when ATTACK_TARGET is set.");

            HiveBrainUtils.clearMemory(brute, net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET);
            brute.tickBrain(brute);
            helper.assertTrue(
                    brute.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.IDLE),
                    "Brain should return to IDLE once ATTACK_TARGET is cleared.");

            // Composite & timing primitives: AllApplicable + Sequential + Delayed + Custom
            int[] counter = {0};
            var allGroup = new AllApplicableBehaviours<>(
                    new CustomBehaviour<MycelialMob>(m -> counter[0] += 1),
                    new CustomBehaviour<MycelialMob>(m -> counter[0] += 10));
            helper.assertTrue(
                    allGroup.tryStart(level, brute, level.getGameTime()),
                    "AllApplicableBehaviours must start eligible children.");
            allGroup.tickOrStop(level, brute, level.getGameTime() + 1L);
            helper.assertTrue(
                    counter[0] == 11, "AllApplicableBehaviours must execute every eligible child, got " + counter[0]);

            int[] seqOrder = {0};
            var seq = new SequentialBehaviour<>(
                    new CustomBehaviour<MycelialMob>(m -> seqOrder[0] = seqOrder[0] * 10 + 1),
                    new DelayedBehaviour<MycelialMob>(1) {
                        @Override
                        protected java.util.List<
                                        com.mojang.datafixers.util.Pair<
                                                net.minecraft.world.entity.ai.memory.MemoryModuleType<?>,
                                                net.minecraft.world.entity.ai.memory.MemoryStatus>>
                                getMemoryRequirements() {
                            return java.util.List.of();
                        }

                        @Override
                        protected void doDelayedAction(MycelialMob entity) {
                            seqOrder[0] = seqOrder[0] * 10 + 2;
                        }
                    });
            long t0 = level.getGameTime();
            helper.assertTrue(seq.tryStart(level, brute, t0), "SequentialBehaviour must start first step.");
            seq.tickOrStop(level, brute, t0 + 1L);
            seq.tickOrStop(level, brute, t0 + 2L);
            helper.assertTrue(
                    seqOrder[0] == 12,
                    "SequentialBehaviour + DelayedBehaviour must execute steps in strict order (expected 12, got "
                            + seqOrder[0] + ").");

            // Future-ready sensors: NearbyLivingEntitySensor + NearbyPlayersSensor + UnreachableTargetSensor
            var livingSensor = new com.alex.mycelialmind.entity.ai.brain.sensor.NearbyLivingEntitySensor<MycelialMob>()
                    .setRadius(12.0D);
            livingSensor.tick(level, spitter);
            helper.assertTrue(
                    HiveBrainUtils.hasMemory(
                            spitter, net.minecraft.world.entity.ai.memory.MemoryModuleType.NEAREST_LIVING_ENTITIES),
                    "NearbyLivingEntitySensor must populate NEAREST_LIVING_ENTITIES with nearby mobs.");

            var playerSensor = new NearbyPlayersSensor<MycelialMob>().setRadius(12.0D);
            playerSensor.tick(level, spitter);
            helper.assertTrue(
                    spitter.getBrain()
                            .checkMemory(
                                    net.minecraft.world.entity.ai.memory.MemoryModuleType.NEAREST_PLAYERS,
                                    net.minecraft.world.entity.ai.memory.MemoryStatus.REGISTERED),
                    "NearbyPlayersSensor must register NEAREST_PLAYERS on Brain.");

            recordUnreachableTarget(
                    helper,
                    level,
                    spitter,
                    "UnreachableTargetSensor must record CANT_REACH_WALK_TARGET_SINCE when navigation is idle far from WALK_TARGET.");

            helper.succeed();
        } finally {
            brute.discard();
            spitter.discard();
        }
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "hive_brain_clean_room",
            timeoutTicks = 100)
    public static void hiveBrainNewSensorsAndReactionsWorkEndToEnd(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        buildArena(helper, 0, 10, 0, 10, 0, 3, Blocks.STONE.defaultBlockState(), Blocks.STONE.defaultBlockState());
        var spitter = helper.spawnWithNoFreeWill(ModEntities.ACID_SPITTER.get(), 4, 1, 2);
        var weaver = helper.spawnWithNoFreeWill(ModEntities.SYNAPSE_WEAVER.get(), 2, 1, 5);
        var mimic = helper.spawnWithNoFreeWill(ModEntities.SYNAPTIC_MIMIC.get(), 6, 1, 5);
        var stalker = helper.spawnWithNoFreeWill(ModEntities.MYCELIAL_STALKER.get(), 2, 1, 2);
        var arrow = net.minecraft.world.entity.EntityType.ARROW.create(level);
        if (arrow == null) {
            helper.fail("Arrow entity must instantiate cleanly.");
            return;
        }
        arrow.setPos(spitter.getX() - 4.0D, spitter.getY() + 0.6D, spitter.getZ());
        arrow.setDeltaMovement(0.9D, 0.0D, 0.0D);
        arrow.setOnGround(false);
        level.addFreshEntity(arrow);

        spitter.tickBrain(spitter);
        helper.assertTrue(
                HiveBrainUtils.hasMemory(spitter, ModMemoryTypes.INCOMING_PROJECTILE_POS.get()),
                "IncomingProjectilesSensor must record INCOMING_PROJECTILE_POS for an approaching arrow.");

        arrow.setDeltaMovement(-0.9D, 0.0D, 0.0D);
        new IncomingProjectilesSensor<MycelialMob>().tick(level, spitter);
        helper.assertFalse(
                HiveBrainUtils.hasMemory(spitter, ModMemoryTypes.INCOMING_PROJECTILE_POS.get()),
                "IncomingProjectilesSensor must erase INCOMING_PROJECTILE_POS when the projectile moves away.");

        // Record an unreachable walk target at current gameTime, then advance 6 ticks for ReactToUnreachableTarget
        boolean[] reacted = {false};
        var react =
                new ReactToUnreachableTarget<MycelialMob>().afterTicks(5L).reaction((srv, mob) -> reacted[0] = true);
        recordUnreachableTarget(
                helper,
                level,
                spitter,
                "UnreachableTargetSensor must record CANT_REACH_WALK_TARGET_SINCE before reaction.");

        helper.startSequence()
                .thenIdle(6)
                .thenExecute(() -> {
                    try {
                        long now = level.getGameTime();
                        helper.assertTrue(
                                react.tryStart(level, spitter, now),
                                "ReactToUnreachableTarget must start once unreachable duration exceeds threshold.");
                        react.doStop(level, spitter, now + 1L);
                        helper.assertTrue(reacted[0], "ReactToUnreachableTarget must invoke reaction callback.");
                        helper.assertFalse(
                                HiveBrainUtils.hasMemory(
                                        spitter,
                                        net.minecraft.world.entity.ai.memory.MemoryModuleType
                                                .CANT_REACH_WALK_TARGET_SINCE),
                                "ReactToUnreachableTarget must clear CANT_REACH_WALK_TARGET_SINCE.");
                        helper.assertFalse(
                                HiveBrainUtils.hasMemory(
                                        spitter, net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET),
                                "ReactToUnreachableTarget must clear stale WALK_TARGET.");

                        // StrafeTarget starts against visible ATTACK_TARGET and stops cleanly
                        HiveBrainUtils.setTargetOfEntity(mimic, weaver);
                        var strafe = new StrafeTarget<MycelialMob>()
                                .strafeDistance(6.0F)
                                .speedMod(0.9F);
                        helper.assertTrue(
                                strafe.tryStart(level, mimic, now),
                                "StrafeTarget must start when ATTACK_TARGET is visible.");
                        strafe.tickOrStop(level, mimic, now + 1L);
                        strafe.doStop(level, mimic, now + 2L);

                        // AvoidEntity & FleeTarget check nearby threat / HURT_BY_ENTITY cleanly on valid terrain
                        HiveBrainUtils.clearMemory(
                                weaver, net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET);
                        var avoid = new AvoidEntity<MycelialMob>()
                                .avoiding(e -> e == stalker)
                                .noCloserThan(8.0F);
                        new com.alex.mycelialmind.entity.ai.brain.sensor.NearbyLivingEntitySensor<MycelialMob>()
                                .setRadius(12.0D)
                                .tick(level, weaver);
                        helper.assertTrue(
                                HiveBrainUtils.hasMemory(
                                        weaver,
                                        net.minecraft.world.entity.ai.memory.MemoryModuleType
                                                .NEAREST_VISIBLE_LIVING_ENTITIES),
                                "Weaver must sense nearby visible entities for AvoidEntity.");
                        helper.assertTrue(
                                avoid.tryStart(level, weaver, now),
                                "AvoidEntity must start when avoided threat is within range.");
                        avoid.doStop(level, weaver, now + 1L);

                        HiveBrainUtils.setMemory(
                                stalker, net.minecraft.world.entity.ai.memory.MemoryModuleType.HURT_BY_ENTITY, spitter);
                        var flee = new FleeTarget<MycelialMob>().fleeDistance(12.0F);
                        helper.assertTrue(
                                flee.tryStart(level, stalker, now),
                                "FleeTarget must activate when HURT_BY_ENTITY lies within fleeDistance.");
                        flee.doStop(level, stalker, now + 1L);
                    } finally {
                        arrow.discard();
                        spitter.discard();
                        weaver.discard();
                        mimic.discard();
                        stalker.discard();
                    }
                })
                .thenSucceed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "hive_brain_clean_room")
    public static void hiveBrainAllIntegratedEntitiesInitializeAndTickCleanly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var brute = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 1, 1, 1);
        var burrower = helper.spawnWithNoFreeWill(ModEntities.BURROWER.get(), 2, 1, 1);
        var pyro = helper.spawnWithNoFreeWill(ModEntities.PYRO_SHROOM.get(), 3, 1, 1);
        var warden = helper.spawnWithNoFreeWill(ModEntities.COLONY_WARDEN.get(), 4, 1, 1);
        var mimic = helper.spawnWithNoFreeWill(ModEntities.SYNAPTIC_MIMIC.get(), 5, 1, 1);
        var spitter = helper.spawnWithNoFreeWill(ModEntities.ACID_SPITTER.get(), 1, 1, 3);
        var stalker = helper.spawnWithNoFreeWill(ModEntities.MYCELIAL_STALKER.get(), 2, 1, 3);
        var weaver = helper.spawnWithNoFreeWill(ModEntities.SYNAPSE_WEAVER.get(), 3, 1, 3);
        var behemoth = helper.spawnWithNoFreeWill(ModEntities.SPORE_BEHEMOTH.get(), 4, 1, 5);
        var hiveCore = helper.spawnWithNoFreeWill(ModEntities.HIVE_CORE.get(), 6, 1, 5);
        var matriarch = helper.spawnWithNoFreeWill(ModEntities.APEX_MATRIARCH.get(), 2, 1, 6);
        var chimera = helper.spawnWithNoFreeWill(ModEntities.MYCELIAL_CHIMERA.get(), 5, 1, 3);
        var symbiont = helper.spawnWithNoFreeWill(ModEntities.COLONY_SYMBIONT.get(), 6, 1, 3);
        var sporeling = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 1, 1, 5);
        var carrier = helper.spawnWithNoFreeWill(ModEntities.GOLIATH_CARRIER.get(), 3, 1, 5);
        var leech = helper.spawnWithNoFreeWill(ModEntities.LEECH_PARASITE.get(), 5, 1, 5);
        var architect = helper.spawnWithNoFreeWill(ModEntities.SPORE_ARCHITECT.get(), 1, 1, 6);
        var drone = helper.spawnWithNoFreeWill(ModEntities.PURIFIER_DRONE.get(), 3, 2, 6);
        var rootKeeper = helper.spawnWithNoFreeWill(ModEntities.ROOT_KEEPER.get(), 5, 1, 6);
        var glider = helper.spawnWithNoFreeWill(ModEntities.SPORE_GLIDER.get(), 6, 2, 6);
        try {
            List<MycelialMob> mobs = List.of(
                    brute,
                    burrower,
                    pyro,
                    warden,
                    mimic,
                    spitter,
                    stalker,
                    weaver,
                    behemoth,
                    hiveCore,
                    matriarch,
                    sporeling,
                    carrier,
                    leech,
                    architect,
                    rootKeeper);
            for (MycelialMob mob : mobs) {
                helper.assertTrue(
                        mob.getHiveBrainRuntime() != null,
                        mob.getClass().getSimpleName() + " must initialize HiveBrainRuntime.");
                mob.tickBrain(mob);
            }
            helper.assertTrue(
                    chimera.getHiveBrainRuntime() != null, "MycelialChimera must initialize HiveBrainRuntime.");
            helper.assertTrue(
                    symbiont.getHiveBrainRuntime() != null, "ColonySymbiont must initialize HiveBrainRuntime.");
            helper.assertTrue(drone.getHiveBrainRuntime() != null, "PurifierDrone must initialize HiveBrainRuntime.");
            drone.tickBrain(drone);
            helper.assertTrue(glider.getHiveBrainRuntime() != null, "SporeGlider must initialize HiveBrainRuntime.");
            glider.tickBrain(glider);

            // ChitinBrute enters INVESTIGATE on SHARED_TARGET_POS without ATTACK_TARGET
            HiveBrainUtils.setMemory(
                    brute,
                    ModMemoryTypes.SHARED_TARGET_POS.get(),
                    brute.blockPosition().offset(6, 0, 0));
            HiveBrainUtils.setMemory(brute, ModMemoryTypes.HIVE_ALERT_LEVEL.get(), 0.7F);
            brute.tickBrain(brute);
            helper.assertTrue(
                    brute.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.INVESTIGATE),
                    "ChitinBrute must transition to INVESTIGATE when SHARED_TARGET_POS is set without ATTACK_TARGET.");
            HiveBrainUtils.clearMemory(brute, ModMemoryTypes.SHARED_TARGET_POS.get());
            brute.tickBrain(brute);
            helper.assertTrue(
                    brute.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.IDLE),
                    "ChitinBrute must return to IDLE when SHARED_TARGET_POS is cleared.");

            // ColonyWarden enters INVESTIGATE near node when idle
            HiveBrainUtils.setMemory(
                    warden,
                    ModMemoryTypes.NEAREST_NODE_POS.get(),
                    warden.blockPosition().offset(2, 0, 0));
            warden.tickBrain(warden);
            helper.assertTrue(
                    warden.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.INVESTIGATE),
                    "ColonyWarden must transition to INVESTIGATE when NEAREST_NODE_POS is present.");

            // SporeBehemoth enters INVESTIGATE on hotspot without hijacking boss combat state
            HiveBrainUtils.setMemory(
                    behemoth,
                    ModMemoryTypes.SHARED_TARGET_POS.get(),
                    behemoth.blockPosition().offset(5, 0, 0));
            behemoth.tickBrain(behemoth);
            helper.assertTrue(
                    behemoth.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.INVESTIGATE),
                    "SporeBehemoth must transition to INVESTIGATE on SHARED_TARGET_POS.");

            // MycelialChimera switches cleanly to REST on CommandMode.WAIT and back on FOLLOW
            chimera.setCommandMode(MycelialChimeraEntity.CommandMode.WAIT);
            chimera.syncCommandBrainState(level);
            chimera.tickBrain(chimera);
            helper.assertTrue(
                    chimera.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.REST),
                    "MycelialChimera must activate REST in CommandMode.WAIT.");
            chimera.setCommandMode(MycelialChimeraEntity.CommandMode.FOLLOW);
            chimera.syncCommandBrainState(level);
            chimera.tickBrain(chimera);
            helper.assertTrue(
                    chimera.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.IDLE),
                    "MycelialChimera must return to IDLE in CommandMode.FOLLOW.");

            // ColonySymbiont switches to PANIC when HURT_BY_ENTITY is set and back to IDLE when cleared
            HiveBrainUtils.setMemory(
                    symbiont, net.minecraft.world.entity.ai.memory.MemoryModuleType.HURT_BY_ENTITY, spitter);
            symbiont.tickBrain(symbiont);
            helper.assertTrue(
                    symbiont.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.PANIC),
                    "ColonySymbiont must activate PANIC when HURT_BY_ENTITY is set.");
            HiveBrainUtils.clearMemory(symbiont, net.minecraft.world.entity.ai.memory.MemoryModuleType.HURT_BY_ENTITY);
            symbiont.tickBrain(symbiont);
            helper.assertTrue(
                    symbiont.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.IDLE),
                    "ColonySymbiont must return to IDLE when HURT_BY_ENTITY is cleared.");

            // Sporeling enters INVESTIGATE on SHARED_TARGET_POS without ATTACK_TARGET
            HiveBrainUtils.setMemory(
                    sporeling,
                    ModMemoryTypes.SHARED_TARGET_POS.get(),
                    sporeling.blockPosition().offset(6, 0, 0));
            sporeling.tickBrain(sporeling);
            helper.assertTrue(
                    sporeling.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.INVESTIGATE),
                    "Sporeling must transition to INVESTIGATE on SHARED_TARGET_POS.");

            // SporeArchitect enters INVESTIGATE near node without ATTACK_TARGET
            HiveBrainUtils.setMemory(
                    architect,
                    ModMemoryTypes.NEAREST_NODE_POS.get(),
                    architect.blockPosition().offset(3, 0, 0));
            architect.tickBrain(architect);
            helper.assertTrue(
                    architect.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.INVESTIGATE),
                    "SporeArchitect must transition to INVESTIGATE on NEAREST_NODE_POS.");

            // PurifierDrone switches to REST when jammed and returns to IDLE when cleared
            drone.setJammedTicks(40);
            drone.syncDroneBrainState(level);
            drone.tickBrain(drone);
            helper.assertTrue(
                    drone.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.REST),
                    "PurifierDrone must activate REST while jammed.");
            drone.clearJam();
            drone.syncDroneBrainState(level);
            drone.tickBrain(drone);
            helper.assertTrue(
                    drone.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.IDLE),
                    "PurifierDrone must return to IDLE after jam clears.");

            // RootKeeper enters INVESTIGATE near node without ATTACK_TARGET
            HiveBrainUtils.setMemory(
                    rootKeeper,
                    ModMemoryTypes.NEAREST_NODE_POS.get(),
                    rootKeeper.blockPosition().offset(2, 0, 0));
            rootKeeper.tickBrain(rootKeeper);
            helper.assertTrue(
                    rootKeeper.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.INVESTIGATE),
                    "RootKeeper must activate INVESTIGATE when NEAREST_NODE_POS is present.");

            // SporeGlider switches to PANIC when HURT_BY_ENTITY is set and back to IDLE when cleared
            HiveBrainUtils.setMemory(
                    glider, net.minecraft.world.entity.ai.memory.MemoryModuleType.HURT_BY_ENTITY, spitter);
            glider.tickBrain(glider);
            helper.assertTrue(
                    glider.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.PANIC),
                    "SporeGlider must activate PANIC when HURT_BY_ENTITY is set.");
            HiveBrainUtils.clearMemory(glider, net.minecraft.world.entity.ai.memory.MemoryModuleType.HURT_BY_ENTITY);
            glider.tickBrain(glider);
            helper.assertTrue(
                    glider.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.IDLE),
                    "SporeGlider must return to IDLE when HURT_BY_ENTITY is cleared.");

            helper.succeed();
        } finally {
            brute.discard();
            burrower.discard();
            pyro.discard();
            warden.discard();
            mimic.discard();
            spitter.discard();
            stalker.discard();
            weaver.discard();
            behemoth.discard();
            hiveCore.discard();
            matriarch.discard();
            chimera.discard();
            symbiont.discard();
            sporeling.discard();
            carrier.discard();
            leech.discard();
            architect.discard();
            drone.discard();
            rootKeeper.discard();
            glider.discard();
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "hive_brain_clean_room")
    public static void hiveBrainEngineLifecycleMemoriesAndSchedulesWorkInRuntime(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var brute = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 2, 1, 2);
        var weaver = helper.spawnWithNoFreeWill(ModEntities.SYNAPSE_WEAVER.get(), 4, 1, 4);
        try {
            var brain = brute.getHiveBrain();
            helper.assertTrue(
                    brain != null && brain == brute.getHiveBrainRuntime(),
                    "getHiveBrain() and getHiveBrainRuntime() must return the unified HiveBrain instance.");

            // Manual immediate sensor scan before setting manual test memories
            brain.triggerSensorsNow(level, brute);

            // Typed memory API directly on HiveBrain
            BlockPos hotspot = brute.blockPosition().offset(5, 0, 0);
            brain.setMemory(ModMemoryTypes.SHARED_TARGET_POS.get(), hotspot);
            brain.setMemory(ModMemoryTypes.HIVE_ALERT_LEVEL.get(), 0.75F);
            helper.assertTrue(
                    brain.hasMemory(ModMemoryTypes.SHARED_TARGET_POS.get()),
                    "HiveBrain.hasMemory must reflect stored memory.");
            helper.assertTrue(
                    hotspot.equals(brain.getMemory(ModMemoryTypes.SHARED_TARGET_POS.get())),
                    "HiveBrain.getMemory must return stored value.");

            // Schedule activity switch and day-tick callback
            int currentDayTick =
                    com.alex.mycelialmind.entity.ai.brain.core.HiveBrainScheduler.normalizeDayTick(level.getDayTime());
            boolean[] callbackFired = {false};
            boolean[] predicateActive = {true};
            var schedule = new com.alex.mycelialmind.entity.ai.brain.core.HiveBrainSchedule()
                    .activityWhen(
                            (srv, entity) -> predicateActive[0],
                            net.minecraft.world.entity.schedule.Activity.INVESTIGATE)
                    .callbackAt(currentDayTick, (srv, entity) -> callbackFired[0] = true);
            brain.setSchedule(schedule);

            brute.tickBrain(brute);
            helper.assertTrue(callbackFired[0], "HiveBrainSchedule callbackAt must fire for matching dayTick.");
            helper.assertTrue(
                    brain.getActiveActivity() == net.minecraft.world.entity.schedule.Activity.INVESTIGATE,
                    "HiveBrain must track activeActivity transition to INVESTIGATE.");
            helper.assertTrue(
                    brain.getPreviousActivity() == net.minecraft.world.entity.schedule.Activity.IDLE,
                    "HiveBrain must record previousActivity as IDLE.");
            helper.assertTrue(brain.getBrainTickCount() >= 1L, "HiveBrain tickCount must increment.");
            helper.assertTrue(brain.getRunningBehaviourCount() >= 0, "HiveBrain running count must be queryable.");

            // Combat FIGHT still preempts scheduled INVESTIGATE when ATTACK_TARGET is present
            brain.setAttackTarget(weaver);
            brute.tickBrain(brute);
            helper.assertTrue(
                    brain.getActiveActivity() == net.minecraft.world.entity.schedule.Activity.FIGHT,
                    "FIGHT must take priority over scheduled non-combat activity when ATTACK_TARGET is set.");
            helper.assertTrue(
                    brain.getPreviousActivity() == net.minecraft.world.entity.schedule.Activity.INVESTIGATE,
                    "previousActivity must update to INVESTIGATE on FIGHT transition.");

            // Clearing target & predicate returns cleanly to IDLE
            brain.setAttackTarget(null);
            predicateActive[0] = false;
            brain.clearMemory(ModMemoryTypes.SHARED_TARGET_POS.get());
            brain.setSchedule(null);
            brute.tickBrain(brute);
            helper.assertTrue(
                    brain.getActiveActivity() == net.minecraft.world.entity.schedule.Activity.IDLE,
                    "HiveBrain must return to IDLE when combat and schedule predicates clear.");
            helper.assertTrue(
                    brain.describeRunningBehaviours() != null,
                    "HiveBrain.describeRunningBehaviours must return non-null diagnostics.");

            helper.succeed();
        } finally {
            brute.discard();
            weaver.discard();
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "hive_brain_clean_room")
    public static void hiveBrainUtilitySelectorAndReactiveAllApplicableWorkInRuntime(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var weaver = helper.spawnWithNoFreeWill(ModEntities.SYNAPSE_WEAVER.get(), 2, 1, 2);
        try {
            float[] dynamicScores = {0.80F, 0.70F};
            int[] startCounts = {0, 0};
            int[] stopCounts = {0, 0};

            var branchA = persistentNoopBehaviour()
                    .whenStarting(mob -> startCounts[0]++)
                    .whenStopping(mob -> stopCounts[0]++)
                    .runFor(mob -> 40);
            var branchB = persistentNoopBehaviour()
                    .whenStarting(mob -> startCounts[1]++)
                    .whenStopping(mob -> stopCounts[1]++)
                    .runFor(mob -> 40);

            var utilitySelector = new com.alex.mycelialmind.entity.ai.brain.core.UtilitySelectorBehaviour<MycelialMob>()
                    .hysteresisBonus(0.15F)
                    .minScoreThreshold(0.10F)
                    .continuousPreemption(true)
                    .add(branchA, mob -> dynamicScores[0])
                    .add(branchB, mob -> dynamicScores[1]);

            long t = level.getGameTime();
            helper.assertTrue(
                    utilitySelector.tryStart(level, weaver, t),
                    "UtilitySelectorBehaviour must start initial winning branch.");
            helper.assertTrue(
                    startCounts[0] == 1 && startCounts[1] == 0, "Branch A (0.80) must win over Branch B (0.70).");

            // Raise B to 0.85: A effective = 0.80 + 0.15 = 0.95 -> A holds via hysteresis
            dynamicScores[1] = 0.85F;
            utilitySelector.tickOrStop(level, weaver, t + 1L);
            helper.assertTrue(
                    stopCounts[0] == 0 && startCounts[1] == 0,
                    "Hysteresis must prevent switching when B (0.85) < A + hysteresis (0.95).");

            // Raise B to 1.05: exceeds 0.95 -> B preempts A
            dynamicScores[1] = 1.05F;
            utilitySelector.tickOrStop(level, weaver, t + 2L);
            helper.assertTrue(
                    stopCounts[0] == 1 && startCounts[1] == 1,
                    "Branch B (1.05) must preempt Branch A once it exceeds score + hysteresis.");
            utilitySelector.doStop(level, weaver, t + 3L);

            // AllApplicableBehaviours with reEvaluateStoppedChildren(true) restarts stopped sibling
            int[] transientStarts = {0};
            var persistentChild = persistentNoopBehaviour().noTimeout();
            var transientChild = new com.alex.mycelialmind.entity.ai.brain.core.CustomBehaviour<MycelialMob>(mob -> {})
                    .whenStarting(mob -> transientStarts[0]++)
                    .runFor(mob -> 1);
            var reactiveAll = new com.alex.mycelialmind.entity.ai.brain.core.AllApplicableBehaviours<>(
                            persistentChild, transientChild)
                    .reEvaluateStoppedChildren(true);

            helper.assertTrue(
                    reactiveAll.tryStart(level, weaver, t + 10L),
                    "Reactive AllApplicableBehaviours must start eligible children.");
            helper.assertTrue(transientStarts[0] == 1, "Transient child must start on first tick.");
            // Tick at t+12: transientChild times out (endTimestamp = t+11, timedOut when gameTime > t+11) and stops
            reactiveAll.tickOrStop(level, weaver, t + 12L);
            // Next tick: persistentChild is still running, and reEvaluateStoppedChildren restarts transientChild
            reactiveAll.tickOrStop(level, weaver, t + 13L);
            helper.assertTrue(
                    transientStarts[0] == 2,
                    "Reactive AllApplicableBehaviours must restart stopped child while persistent sibling runs.");
            reactiveAll.doStop(level, weaver, t + 14L);

            helper.succeed();
        } finally {
            weaver.discard();
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "hive_brain_clean_room")
    public static void hiveNativeBTreeSteeringLodAndAiCommandWorkEndToEnd(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        boolean gdxPresent;
        try {
            Class.forName("com.badlogic.gdx.ai.btree.BehaviorTree", false, MycelialGameTests.class.getClassLoader());
            gdxPresent = true;
        } catch (ClassNotFoundException ignored) {
            gdxPresent = false;
        }
        helper.assertFalse(gdxPresent, "gdxAI BehaviorTree must be completely absent from runtime classpath.");

        var bruteA = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 2, 1, 2);
        var bruteB = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 2, 1, 3);
        var target = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        target.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(8.0D, 1.0D, 2.5D)));
        try {
            bruteA.setTarget(target);
            bruteB.setTarget(target);
            Vec3 slotA = com.alex.mycelialmind.hive.HiveSwarmCoordinator.computeSwarmApproachPos(bruteA, target);
            Vec3 slotB = com.alex.mycelialmind.hive.HiveSwarmCoordinator.computeSwarmApproachPos(bruteB, target);
            helper.assertTrue(
                    slotA.distanceToSqr(slotB) > 0.25D,
                    "Angular attack slots must separate concurrent FRONT_ANCHOR attackers: A=" + slotA + " B=" + slotB);

            Vec3 arrive = com.alex.mycelialmind.hive.HiveSwarmCoordinator.computeTacticalArriveSteering(
                    bruteA, target.position(), level);
            helper.assertTrue(
                    arrive.x > 0.0D && arrive.length() <= 2.21D,
                    "Native steering arrive vector must point toward target within bounds: " + arrive);

            // Execute /mycelial ai command against live entities
            var server = level.getServer();
            var src = server.createCommandSourceStack()
                    .withLevel(level)
                    .withPosition(bruteA.position())
                    .withPermission(2);
            int cmdResult = server.getCommands().getDispatcher().execute("mycelial ai 24", src);
            helper.assertTrue(cmdResult > 0, "/mycelial ai 24 must execute cleanly and report nearby mobs.");

            helper.succeed();
        } catch (Exception ex) {
            helper.fail("hiveNativeBTreeSteeringLodAndAiCommandWorkEndToEnd threw: " + ex.getMessage());
        } finally {
            bruteA.discard();
            bruteB.discard();
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "hive_brain_clean_room")
    public static void hiveBrainV2SignalsBlackboardPersistenceProfilesAndSnapshotWorkEndToEnd(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var brute = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 2, 1, 2);
        var bruteReloaded = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 4, 1, 2);
        var glider = helper.spawnWithNoFreeWill(ModEntities.SPORE_GLIDER.get(), 3, 2, 3);
        try {
            HiveBrain<MycelialMob> bruteBrain = brute.getHiveBrain();
            var gliderBrain = glider.getHiveBrain();
            helper.assertTrue(
                    bruteBrain != null && bruteBrain == brute.getHiveBrainRuntime(),
                    "MycelialMob must expose unified HiveBrain == HiveBrainRuntime bridge.");
            helper.assertTrue(
                    gliderBrain != null && gliderBrain == glider.getHiveBrainRuntime(),
                    "SporeGlider must expose unified HiveBrain == HiveBrainRuntime bridge.");

            long now = level.getGameTime();
            brute.tickBrain(brute);
            BlockPos alertPos = helper.absolutePos(new BlockPos(7, 1, 2));
            brute.dispatchBrainSignal(level, brute, HiveBrainSignal.allyAlert(alertPos, null, now));
            helper.assertTrue(bruteBrain.getSignalCount() == 1L, "Immediate signal must increment signalCount.");
            helper.assertTrue(bruteBrain.isLodAwake(now), "Immediate signal must wake LOD window.");
            helper.assertTrue(
                    HiveBrainUtils.hasMemory(brute, ModMemoryTypes.SHARED_TARGET_POS.get()),
                    "ALLY_ALERT signal must populate SHARED_TARGET_POS.");

            // Queued signal drains on next tickBrain
            HiveBrainUtils.clearMemory(brute, ModMemoryTypes.SHARED_TARGET_POS.get());
            BlockPos acousticPos = helper.absolutePos(new BlockPos(6, 1, 4));
            brute.enqueueBrainSignal(HiveBrainSignal.acousticPulse(acousticPos, null, 0.9F, now));
            helper.assertTrue(bruteBrain.getPendingSignalCount() == 1, "Queued signal must await tick.");
            brute.tickBrain(brute);
            helper.assertTrue(
                    bruteBrain.getPendingSignalCount() == 0 && bruteBrain.getSignalCount() == 2L,
                    "tickBrain must drain queued signals into deliverSignal.");
            BlockPos sharedTarget = HiveBrainUtils.getMemory(brute, ModMemoryTypes.SHARED_TARGET_POS.get());
            helper.assertTrue(
                    acousticPos.equals(sharedTarget),
                    "ACOUSTIC_PULSE signal must record origin in SHARED_TARGET_POS: got " + sharedTarget);

            // Pause & per-sensor toggle controls
            long ticksBeforePause = bruteBrain.getBrainTickCount();
            bruteBrain.setPaused(true);
            brute.tickBrain(brute);
            helper.assertTrue(
                    bruteBrain.getBrainTickCount() == ticksBeforePause,
                    "Paused HiveBrain must skip ticks without advancing brainTickCount.");
            bruteBrain.setPaused(false);
            helper.assertTrue(
                    bruteBrain.setSensorEnabled(HiveMindSensor.class, false) > 0
                            && !bruteBrain.isSensorEnabled(HiveMindSensor.class),
                    "setSensorEnabled must toggle matching HiveSensor instances.");
            bruteBrain.setSensorEnabled(HiveMindSensor.class, true);

            // NBT persistence across save -> load
            HiveBrainKey<String> squadKey = HiveBrainKey.persistentString("gametest_v2_squad");
            HiveBrainKey<Integer> chargesKey = HiveBrainKey.persistentInt("gametest_v2_charges");
            bruteBrain.setActiveProfile("siege_vanguard");
            bruteBrain.setPaused(true);
            bruteBrain.getBlackboard().set(squadKey, "amber_wing");
            bruteBrain.getBlackboard().set(chargesKey, 5);
            bruteBrain.setCooldown("test_slam", now, 50);

            CompoundTag saved = new CompoundTag();
            brute.addAdditionalSaveData(saved);
            bruteReloaded.readAdditionalSaveData(saved);
            HiveBrain<MycelialMob> reloadedBrain = bruteReloaded.getHiveBrain();
            helper.assertTrue(reloadedBrain != null, "Reloaded mob must keep HiveBrain.");
            helper.assertTrue(
                    "siege_vanguard".equals(reloadedBrain.getActiveProfile()),
                    "Saved profile must survive NBT round-trip.");
            helper.assertTrue(reloadedBrain.isPaused(), "Saved paused state must survive NBT round-trip.");
            helper.assertTrue(
                    "amber_wing".equals(reloadedBrain.getBlackboard().get(squadKey, now))
                            && Integer.valueOf(5)
                                    .equals(reloadedBrain.getBlackboard().get(chargesKey, now)),
                    "Persistent HiveBrainKey values must survive NBT round-trip.");
            helper.assertTrue(
                    reloadedBrain.isOnCooldown("test_slam", now), "Named cooldowns must survive NBT round-trip.");
            bruteReloaded.getHiveBrain().setPaused(false);
            brute.getHiveBrain().setPaused(false);

            // Snapshot & /mycelial ai over heterogeneous HiveBrainOwner entities
            glider.tickBrain(glider);
            HiveBrainSnapshot gliderSnap = glider.captureBrainSnapshot(now);
            helper.assertTrue(
                    gliderSnap != null && gliderSnap.formatCompact().contains("act="),
                    "SporeGlider HiveBrainSnapshot must format cleanly.");
            var server = level.getServer();
            var src = server.createCommandSourceStack()
                    .withLevel(level)
                    .withPosition(glider.position())
                    .withPermission(2);
            int cmdResult = server.getCommands().getDispatcher().execute("mycelial ai 24", src);
            helper.assertTrue(cmdResult > 0, "/mycelial ai 24 must report across all HiveBrainOwner entities.");

            helper.succeed();
        } catch (Exception ex) {
            helper.fail(
                    "hiveBrainV2SignalsBlackboardPersistenceProfilesAndSnapshotWorkEndToEnd threw: " + ex.getMessage());
        } finally {
            brute.discard();
            bruteReloaded.discard();
            glider.discard();
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "hive_brain_clean_room")
    public static void hiveBrainV3ProfilesTaskSwapModulesChannelArbitrationTraceAndCommandsWorkEndToEnd(
            GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var brute = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 2, 1, 2);
        var behemoth = helper.spawnWithNoFreeWill(ModEntities.SPORE_BEHEMOTH.get(), 6, 1, 5);
        try {
            MycelialGameTestSupport.resetHive(level);
            long now = level.getGameTime();
            HiveBrain<MycelialMob> bruteBrain = brute.getHiveBrain();
            helper.assertTrue(bruteBrain != null, "ChitinBrute must have HiveBrain.");
            helper.assertTrue(
                    bruteBrain.getModule("tactical_btree") != null,
                    "MycelialMob must register tactical_btree HiveBrainModule.");
            helper.assertTrue(
                    bruteBrain.getRegisteredProfileNames().containsAll(List.of("frenzy", "desync")),
                    "MycelialMob must register frenzy and desync executable profiles.");

            // Memory preservation across vanilla Brain task-group rebuild during profile swap
            HiveBrainUtils.setMemory(brute, ModMemoryTypes.HIVE_ALERT_LEVEL.get(), 0.77F);
            helper.assertTrue(
                    brute.applyBrainProfile(level, brute, "desync"), "applyBrainProfile(desync) must succeed.");
            helper.assertTrue("desync".equals(bruteBrain.getActiveProfile()), "Active profile must switch to desync.");
            helper.assertTrue(
                    bruteBrain.getVanillaBrain() == brute.getBrain(),
                    "Rebuilt Brain must be installed on LivingEntity via replaceVanillaBrain.");
            helper.assertFalse(
                    bruteBrain.isSensorEnabled(HiveMindSensor.class), "desync profile must disable HiveMindSensor.");
            Float preservedAlert = HiveBrainUtils.getMemory(brute, ModMemoryTypes.HIVE_ALERT_LEVEL.get());
            helper.assertTrue(
                    preservedAlert != null && Math.abs(preservedAlert - 0.77F) < 0.01F,
                    "Vanilla Brain rebuild on profile swap must preserve existing memories.");

            helper.assertTrue(
                    brute.applyBrainProfile(level, brute, "frenzy"), "applyBrainProfile(frenzy) must succeed.");
            helper.assertTrue(
                    bruteBrain.isSensorEnabled(HiveMindSensor.class), "frenzy profile must re-enable HiveMindSensor.");
            helper.assertTrue(
                    bruteBrain.getLodIntervalMultiplier() == 0,
                    "frenzy profile must set full 1-tick cadence (lodIntervalMultiplier=0).");
            helper.assertTrue(
                    brute.applyBrainProfile(level, brute, "default"), "Restoring default profile must succeed.");

            // Channel arbitration & signal interruption on running HiveBehaviour
            int[] interruptCount = {0};
            int[] listenerCount = {0};
            var lowMoveTask = persistentNoopBehaviour();
            lowMoveTask
                    .requireChannels(HiveResourceChannel.MOVE)
                    .channelPriority(1)
                    .interruptOnSignal(HiveBrainSignal.SignalType.DESYNC_TRIGGERED)
                    .onSignalInterrupt(entity -> interruptCount[0]++);

            var highMoveTask = persistentNoopBehaviour();
            highMoveTask.requireChannels(HiveResourceChannel.MOVE).channelPriority(5);

            bruteBrain.registerProfile(HiveBrainProfile.<MycelialMob>builder("channel_test")
                    .taskGroups(BrainActivityGroup.idleTasks(lowMoveTask))
                    .build());
            helper.assertTrue(
                    brute.applyBrainProfile(level, brute, "channel_test"), "channel_test profile must apply.");
            helper.assertTrue(lowMoveTask.tryStart(level, brute, now), "lowMoveTask must acquire MOVE channel.");
            helper.assertTrue(
                    bruteBrain.getResourceArbiter().getOwner(HiveResourceChannel.MOVE) == lowMoveTask,
                    "Resource arbiter must track MOVE owner.");

            bruteBrain.onSignal(HiveBrainSignal.SignalType.DESYNC_TRIGGERED, (lvl, ent, br, sig) -> listenerCount[0]++);
            brute.dispatchBrainSignal(level, brute, HiveBrainSignal.desyncTriggered(30, now));
            helper.assertTrue(
                    lowMoveTask.getStatus() == net.minecraft.world.entity.ai.behavior.Behavior.Status.STOPPED,
                    "DESYNC_TRIGGERED signal must stop interrupted HiveBehaviour.");
            helper.assertTrue(
                    interruptCount[0] == 1 && listenerCount[0] == 1,
                    "Both onSignalInterrupt and brain.onSignal listener must fire once.");
            helper.assertTrue(
                    bruteBrain.getResourceArbiter().getOwner(HiveResourceChannel.MOVE) == null,
                    "Stopping interrupted behaviour must release MOVE channel.");

            // Channel preemption check
            helper.assertTrue(
                    lowMoveTask.tryStart(level, brute, now + 1),
                    "lowMoveTask must re-acquire MOVE after interrupt release.");
            helper.assertTrue(
                    highMoveTask.tryStart(level, brute, now + 1),
                    "Higher priority highMoveTask must preempt lowMoveTask.");
            helper.assertTrue(
                    lowMoveTask.getStatus() == net.minecraft.world.entity.ai.behavior.Behavior.Status.STOPPED
                            && bruteBrain.getResourceArbiter().getOwner(HiveResourceChannel.MOVE) == highMoveTask,
                    "Preempted lowMoveTask must stop and yield MOVE to highMoveTask.");
            highMoveTask.doStop(level, brute, now + 2);
            brute.applyBrainProfile(level, brute, "default");

            // Boss phase/stagger profile + PHASE_SHIFT signal
            behemoth.enterStaggeredState(level, 40);
            HiveBrain<MycelialMob> behemothBrain = behemoth.getHiveBrain();
            helper.assertTrue(
                    behemothBrain != null
                            && "staggered".equals(behemothBrain.getActiveProfile())
                            && behemothBrain.getLastSignal() != null
                            && behemothBrain.getLastSignal().type() == HiveBrainSignal.SignalType.PHASE_SHIFT,
                    "Boss enterStaggeredState must emit PHASE_SHIFT and switch to staggered profile.");

            // Traces + Brigadier subcommands: trace, profile, pause, signal
            boolean hasProfileTrace = bruteBrain.getTrace().recentEntries().stream()
                    .anyMatch(e -> e.kind() == HiveBrainTrace.EventKind.PROFILE);
            boolean hasInterruptTrace = bruteBrain.getTrace().recentEntries().stream()
                    .anyMatch(e -> e.kind() == HiveBrainTrace.EventKind.INTERRUPT);
            helper.assertTrue(
                    hasProfileTrace && hasInterruptTrace, "HiveBrainTrace must record PROFILE and INTERRUPT events.");

            var server = level.getServer();
            var src = server.createCommandSourceStack()
                    .withLevel(level)
                    .withPosition(brute.position())
                    .withPermission(2);
            helper.assertTrue(
                    server.getCommands().getDispatcher().execute("mycelial ai trace 24", src) > 0,
                    "/mycelial ai trace 24 must succeed.");
            helper.assertTrue(
                    server.getCommands().getDispatcher().execute("mycelial ai profile frenzy 24", src) > 0,
                    "/mycelial ai profile frenzy 24 must succeed.");
            helper.assertTrue(
                    server.getCommands().getDispatcher().execute("mycelial ai pause true 24", src) > 0
                            && bruteBrain.isPaused(),
                    "/mycelial ai pause true 24 must pause nearest HiveBrain.");
            helper.assertTrue(
                    server.getCommands().getDispatcher().execute("mycelial ai pause false 24", src) > 0
                            && !bruteBrain.isPaused(),
                    "/mycelial ai pause false 24 must resume nearest HiveBrain.");
            helper.assertTrue(
                    server.getCommands().getDispatcher().execute("mycelial ai signal ally_alert 24", src) > 0,
                    "/mycelial ai signal ally_alert 24 must dispatch signal cleanly.");

            helper.succeed();
        } catch (Exception ex) {
            helper.fail("hiveBrainV3ProfilesTaskSwapModulesChannelArbitrationTraceAndCommandsWorkEndToEnd threw: "
                    + ex.getMessage());
        } finally {
            brute.discard();
            behemoth.discard();
        }
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "hive_brain_clean_room",
            timeoutTicks = 200)
    public static void hiveBrainV4CortexPlannerSynapticInheritanceCounterplayAndCommandsWorkEndToEnd(
            GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        resetHive(level);
        // Keep the inheritance radius away from creatures in concurrently running test arenas.
        var origin = helper.absolutePos(new net.minecraft.core.BlockPos(6, 66, 6));
        var donor =
                com.alex.mycelialmind.registry.ModEntities.CHITIN_BRUTE.get().create(level);
        var ally = com.alex.mycelialmind.registry.ModEntities.CHITIN_BRUTE.get().create(level);
        var blockedDonor =
                com.alex.mycelialmind.registry.ModEntities.CHITIN_BRUTE.get().create(level);
        var untouchedAlly =
                com.alex.mycelialmind.registry.ModEntities.CHITIN_BRUTE.get().create(level);
        var drone =
                com.alex.mycelialmind.registry.ModEntities.PURIFIER_DRONE.get().create(level);
        var glider =
                com.alex.mycelialmind.registry.ModEntities.SPORE_GLIDER.get().create(level);
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
        if (donor == null
                || ally == null
                || blockedDonor == null
                || untouchedAlly == null
                || drone == null
                || glider == null) {
            helper.fail("Failed to create HiveBrain 4.0 test entities.");
            return;
        }
        try {
            MycelialGameTestSupport.resetHive(level);
            long now = level.getGameTime();
            donor.setPos(origin.getX() + 0.5D, origin.getY(), origin.getZ() + 0.5D);
            ally.setPos(origin.getX() + 4.5D, origin.getY(), origin.getZ() + 0.5D);
            drone.setPos(origin.getX() + 2.5D, origin.getY() + 2.0D, origin.getZ() + 2.5D);
            glider.setPos(origin.getX() + 3.5D, origin.getY() + 2.5D, origin.getZ() + 2.5D);
            blockedDonor.setPos(origin.getX() + 28.0D, origin.getY(), origin.getZ() + 0.5D);
            untouchedAlly.setPos(origin.getX() + 31.0D, origin.getY(), origin.getZ() + 0.5D);
            level.addFreshEntity(donor);
            level.addFreshEntity(ally);
            level.addFreshEntity(drone);
            level.addFreshEntity(glider);
            level.addFreshEntity(blockedDonor);
            level.addFreshEntity(untouchedAlly);

            HiveBrain<MycelialMob> donorBrain = donor.getHiveBrain();
            HiveBrain<MycelialMob> allyBrain = ally.getHiveBrain();
            HiveBrain<MycelialMob> blockedBrain = blockedDonor.getHiveBrain();
            HiveBrain<MycelialMob> untouchedBrain = untouchedAlly.getHiveBrain();
            helper.assertTrue(
                    donorBrain != null && allyBrain != null && blockedBrain != null && untouchedBrain != null,
                    "All MycelialMob entities must expose HiveBrain.");

            donorBrain
                    .getSensoryCortex()
                    .recordContact(
                            player.getUUID(),
                            origin.getX() + 2.0D,
                            origin.getY(),
                            origin.getZ() + 2.0D,
                            0.1D,
                            0.0D,
                            0.0D,
                            0.85F,
                            HiveSensoryCortex.Modality.VISUAL,
                            now,
                            false);
            donorBrain.getSynapticWeights().reinforce(HiveSynapticWeights.TacticalAxis.FLANK, 3.0F);
            donor.setHealth(donor.getMaxHealth());
            for (int t = 0; t < 15; t++) {
                donor.tick();
                drone.tick();
                glider.tick();
            }
            HiveBrainSnapshot donorSnap = donor.captureBrainSnapshot(level.getGameTime());
            helper.assertTrue(
                    donorSnap != null
                            && donorSnap.sensoryConfidence() > 0.0F
                            && donorBrain.getTacticalPlanner().getActivePlanId() != HiveTacticalPlanner.PlanId.NONE,
                    "HiveBrain 4.0 must populate sensory confidence and select an HTN plan.");
            helper.assertTrue(
                    donorBrain.getTrace().recentEntries().stream()
                            .anyMatch(e -> e.kind() == HiveBrainTrace.EventKind.PLAN),
                    "HiveBrainTrace must record PLAN transitions.");

            net.minecraft.nbt.CompoundTag nbt = new net.minecraft.nbt.CompoundTag();
            donor.saveBrainState(nbt, level.getGameTime());
            var clone = com.alex.mycelialmind.registry.ModEntities.CHITIN_BRUTE
                    .get()
                    .create(level);
            helper.assertTrue(clone != null && clone.getHiveBrain() != null, "Clone brain must exist.");
            clone.loadBrainState(nbt);
            helper.assertTrue(
                    clone.getHiveBrain().getSynapticWeights().getWeight(HiveSynapticWeights.TacticalAxis.FLANK) > 1.25F,
                    "HiveSynapticWeights must survive HiveBrainState NBT round-trip.");
            clone.discard();

            float allyBefore = allyBrain.getSynapticWeights().getWeight(HiveSynapticWeights.TacticalAxis.FLANK);
            var eligibleBeforeHit = level.getEntitiesOfClass(
                    MycelialMob.class,
                    donor.getBoundingBox().inflate(14.0D),
                    m -> m != donor && m.isAlive() && !m.isBossMob() && !donor.isRivalStrainTarget(m));
            boolean donorAliveBeforeHit = donor.isAlive();
            float donorHealthBeforeHit = donor.getHealth();
            boolean allyIndexed = level.getEntitiesOfClass(
                            MycelialMob.class, donor.getBoundingBox().inflate(14.0D))
                    .contains(ally);
            boolean protectedAtDeath = PurificationZoneTracker.get(level).isProtected(donor.blockPosition());
            boolean deceptionAtDeath = HiveMindSavedData.get(level).isDeceptionActive(level.getGameTime());
            donor.hurt(level.damageSources().genericKill(), 10_000.0F);
            float allyAfter = allyBrain.getSynapticWeights().getWeight(HiveSynapticWeights.TacticalAxis.FLANK);
            helper.assertTrue(
                    allyAfter > allyBefore && allyBrain.getSynapticWeights().generation() >= 1,
                    "Living nearby ally must inherit synaptic weights and increment generation on donor death: before="
                            + allyBefore + " after=" + allyAfter + " generation="
                            + allyBrain.getSynapticWeights().generation()
                            + " donorAliveBeforeHit=" + donorAliveBeforeHit + " donorHealthBeforeHit="
                            + donorHealthBeforeHit + " donorAlive=" + donor.isAlive() + " allyAlive=" + ally.isAlive()
                            + " distance=" + donor.distanceTo(ally) + " donorDesynced=" + donor.isDesynced()
                            + " rival=" + donor.isRivalStrainTarget(ally) + " eligible="
                            + eligibleBeforeHit.stream()
                                    .map(m -> m.getName().getString() + "#" + m.getId())
                                    .toList()
                            + " brainSame=" + (ally.getHiveBrain() == allyBrain) + " indexed=" + allyIndexed
                            + " protected=" + protectedAtDeath + " deception=" + deceptionAtDeath + " trace="
                            + donorBrain.getTrace().recentEntries());
            helper.assertTrue(
                    allyBrain.getTrace().recentEntries().stream()
                            .anyMatch(e -> e.kind() == HiveBrainTrace.EventKind.SYNAPSE),
                    "Inheriting ally must record SYNAPSE trace entry.");

            blockedBrain.getSynapticWeights().reinforce(HiveSynapticWeights.TacticalAxis.PRESSURE, 3.5F);
            blockedDonor.triggerDesync(100);
            float untouchedBefore =
                    untouchedBrain.getSynapticWeights().getWeight(HiveSynapticWeights.TacticalAxis.PRESSURE);
            blockedDonor.hurt(level.damageSources().genericKill(), 10_000.0F);
            float untouchedAfter =
                    untouchedBrain.getSynapticWeights().getWeight(HiveSynapticWeights.TacticalAxis.PRESSURE);
            helper.assertTrue(
                    Math.abs(untouchedAfter - untouchedBefore) < 1.0E-4F
                            && untouchedBrain.getSynapticWeights().generation() == 0,
                    "DESYNCED donor death must block synaptic inheritance onto nearby allies.");
            helper.assertTrue(
                    blockedBrain.getTrace().recentEntries().stream()
                            .anyMatch(e -> e.kind() == HiveBrainTrace.EventKind.SYNAPSE
                                    && e.detail().contains("inheritance_blocked:desync")),
                    "Blocked inheritance must record inheritance_blocked:desync in trace.");

            var server = level.getServer();
            var src = server.createCommandSourceStack()
                    .withLevel(level)
                    .withPosition(ally.position())
                    .withPermission(2);
            helper.assertTrue(
                    server.getCommands().getDispatcher().execute("mycelial ai cortex 24", src) > 0,
                    "/mycelial ai cortex 24 must succeed.");
            helper.assertTrue(
                    server.getCommands().getDispatcher().execute("mycelial ai plan 24", src) > 0,
                    "/mycelial ai plan 24 must succeed.");
            helper.assertTrue(
                    server.getCommands().getDispatcher().execute("mycelial ai perf", src) > 0,
                    "/mycelial ai perf must succeed.");

            helper.succeed();
        } catch (Exception ex) {
            helper.fail("hiveBrainV4CortexPlannerSynapticInheritanceCounterplayAndCommandsWorkEndToEnd threw: "
                    + ex.getMessage());
        } finally {
            donor.discard();
            ally.discard();
            blockedDonor.discard();
            untouchedAlly.discard();
            drone.discard();
            glider.discard();
        }
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            batch = "hive_brain_clean_room",
            template = "empty",
            timeoutTicks = 80)
    public static void hiveBrainV45UtilityHtnSquadQuorumFracturePoisoningAndDeferredPathingWorkEndToEnd(
            GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveSquadBlackboard.clearLevel(level);
        BlockPos origin = helper.absolutePos(new BlockPos(2, 2, 2));
        fillPlatform(level, origin, -4, 14, -4, 14, -1, Blocks.STONE.defaultBlockState());
        clearAirBox(level, origin.offset(-4, 0, -4), origin.offset(14, 4, 14));

        var brute = ModEntities.CHITIN_BRUTE.get().create(level);
        var stalker = ModEntities.MYCELIAL_STALKER.get().create(level);
        var spitter = ModEntities.ACID_SPITTER.get().create(level);
        var player = FakePlayerFactory.getMinecraft(level);
        var campaign = com.alex.mycelialmind.hive.HiveCampaignProgressData.get(level);
        CompoundTag campaignSnapshot = campaign.save(new CompoundTag(), level.registryAccess());
        campaign.restore(new CompoundTag());
        if (brute == null || stalker == null || spitter == null) {
            helper.fail("Failed to create HiveBrain 4.5 test entities.");
            return;
        }
        try {
            MycelialGameTestSupport.resetHive(level);
            long now = level.getGameTime();
            brute.setPos(origin.getX() + 0.5D, origin.getY(), origin.getZ() + 0.5D);
            stalker.setPos(origin.getX() + 3.5D, origin.getY(), origin.getZ() + 0.5D);
            spitter.setPos(origin.getX() + 6.5D, origin.getY(), origin.getZ() + 0.5D);
            level.addFreshEntity(brute);
            level.addFreshEntity(stalker);
            level.addFreshEntity(spitter);

            int[] executedPrimitives = {0};
            var primaryBeh = new CustomBehaviour<MycelialMob>(e -> {});
            var htnExec = new HiveHtnExecutorBehaviour<MycelialMob>()
                    .registerHandler("PROBE_DEFENSE", new CustomBehaviour<>(e -> executedPrimitives[0]++))
                    .registerHandler("JAM_OR_BREACH", new CustomBehaviour<>(e -> executedPrimitives[0]++))
                    .registerHandler("CONVERGE_STRIKE", new CustomBehaviour<>(e -> executedPrimitives[0]++));
            UtilitySelectorBehaviour<MycelialMob> selector = new UtilitySelectorBehaviour<MycelialMob>()
                    .add(primaryBeh, (lvl, e) -> 0.60F)
                    .add(htnExec)
                    .amortized();
            helper.assertTrue(
                    Math.abs(selector.getHysteresisBonus() - 0.15F) < 1.0E-5F,
                    "Default UtilitySelectorBehaviour hysteresisBonus must be 0.15F.");
            helper.assertTrue(
                    selector.getEvalIntervalTicks() == 10, ".amortized() must configure 10-tick time slicing.");

            HiveSquadBlackboard.registerOrUpdateMember(
                    level,
                    brute.getUUID(),
                    brute.blockPosition(),
                    brute.getHiveStrain().ordinal(),
                    100,
                    false,
                    true,
                    now);
            HiveSquadBlackboard.registerOrUpdateMember(
                    level,
                    stalker.getUUID(),
                    stalker.blockPosition(),
                    stalker.getHiveStrain().ordinal(),
                    40,
                    false,
                    false,
                    now);
            HiveSquadBlackboard.registerOrUpdateMember(
                    level,
                    spitter.getUUID(),
                    spitter.blockPosition(),
                    spitter.getHiveStrain().ordinal(),
                    30,
                    true,
                    false,
                    now);

            helper.assertTrue(
                    net.minecraft.network.chat.Component.translatable("message.mycelialmind.scanner_quorum_anchor")
                            .equals(com.alex.mycelialmind.item.BioScannerItem.formatQuorumStatus(level, brute)),
                    "Scanner must identify the actual squad anchor.");
            helper.assertTrue(
                    net.minecraft.network.chat.Component.translatable("message.mycelialmind.scanner_quorum_member")
                            .equals(com.alex.mycelialmind.item.BioScannerItem.formatQuorumStatus(level, stalker)),
                    "Scanner must distinguish a squadmate from its anchor.");

            helper.assertTrue(
                    HiveSquadBlackboard.getAssignedRole(level, brute.getUUID())
                            == HiveSquadBlackboard.SquadTacticalRole.VANGUARD,
                    "High-priority anchor brute must receive VANGUARD role.");
            helper.assertTrue(
                    HiveSquadBlackboard.getAssignedRole(level, stalker.getUUID())
                            == HiveSquadBlackboard.SquadTacticalRole.FLANKER,
                    "Mobile stalker must receive FLANKER role.");
            helper.assertTrue(
                    HiveSquadBlackboard.getAssignedRole(level, spitter.getUUID())
                            == HiveSquadBlackboard.SquadTacticalRole.RANGED_SUPPORT,
                    "Acid spitter must receive RANGED_SUPPORT role.");

            BlockPos realTargetPos = origin.offset(5, 0, 5);
            HiveSquadBlackboard.publishTarget(
                    level, brute.getUUID(), player.getUUID(), realTargetPos, 0.0D, 0.0D, 0.0D, now);
            var inherited = HiveSquadBlackboard.readSharedTarget(level, stalker.getUUID(), now);
            helper.assertTrue(
                    inherited != null && realTargetPos.equals(inherited.targetPos()) && !inherited.poisonedByDecoy(),
                    "Squadmates must inherit shared target coordinates without raytracing.");

            var stalkerBrain = stalker.getHiveBrain();
            helper.assertTrue(stalkerBrain != null, "Stalker must expose HiveBrain.");
            HiveHtnWorldState state = new HiveHtnWorldState()
                    .set(HiveHtnWorldState.KEY_HAS_TARGET, true)
                    .set(HiveHtnWorldState.KEY_NEAR_PYLON, true)
                    .set(HiveHtnWorldState.KEY_HP_RATIO, 0.90F)
                    .set(HiveHtnWorldState.KEY_NEARBY_ALLIES, 2)
                    .set(HiveHtnWorldState.KEY_SQUAD_ROLE, "BREACHER");
            var plan = HiveHtnPlanner.planBest(HiveHtnTask.createDefaultHiveDomain(), state);
            helper.assertTrue(!plan.isEmpty(), "HTN planner must decompose ASSAULT_REFUGE into primitives.");
            stalkerBrain.getBlackboard().set(HiveHtnPlanner.HTN_QUEUE_KEY, plan);
            helper.assertTrue(
                    htnExec.getUtility(level, stalker) > 0.60F,
                    "HiveHtnExecutorBehaviour must expose high utility when HTN queue is populated.");
            helper.assertTrue(
                    selector.tryStart(level, stalker, now),
                    "UtilitySelectorBehaviour must start the highest-utility branch.");
            selector.tickOrStop(level, stalker, now + 1L);
            helper.assertTrue(
                    executedPrimitives[0] >= 1,
                    "HiveHtnExecutorBehaviour selected via UtilitySelectorBehaviour must execute queued primitives.");

            BlockPos decoyPos = origin.offset(9, 0, 9);
            int poisonedCount = HiveSquadBlackboard.poisonSquadWithDecoy(level, origin, 24.0D, decoyPos, now + 2L);
            helper.assertTrue(poisonedCount >= 1, "Decoy must poison at least one active squad.");
            var poisonedTarget = HiveSquadBlackboard.readSharedTarget(level, stalker.getUUID(), now + 2L);
            helper.assertTrue(
                    poisonedTarget != null
                            && poisonedTarget.poisonedByDecoy()
                            && decoyPos.equals(poisonedTarget.targetPos()),
                    "Poisoned squad shared target must point to decoy coordinate.");

            var server = level.getServer();
            var src = server.createCommandSourceStack()
                    .withLevel(level)
                    .withPosition(origin.getCenter())
                    .withPermission(2);
            helper.assertTrue(
                    server.getCommands().getDispatcher().execute("mycelial ai squad 48", src) > 0,
                    "/mycelial ai squad 48 must succeed while squad is registered.");

            var spore = new com.alex.mycelialmind.entity.projectile.NeutralizingSporeProjectile(level, player) {
                void hit(net.minecraft.world.entity.Entity target) {
                    onHitEntity(new net.minecraft.world.phys.EntityHitResult(target));
                }
            };
            spore.hit(brute);
            helper.assertTrue(
                    net.minecraft.network.chat.Component.translatable("message.mycelialmind.scanner_quorum_fractured")
                            .equals(com.alex.mycelialmind.item.BioScannerItem.formatQuorumStatus(level, stalker)),
                    "Scanner must report the actual fracture after the anchor is hit.");
            helper.assertTrue(
                    HiveSquadBlackboard.isMemberFractured(level, stalker.getUUID(), now + 3L),
                    "Anchor DESYNC must trigger Quorum Fracture across squadmates.");
            helper.assertTrue(
                    campaign.has(com.alex.mycelialmind.hive.HiveCampaignProgressData.Evidence.COGNITIVE_COUNTERPLAY),
                    "Player spore fracture must record shared campaign counterplay");
            helper.assertTrue(
                    HiveSquadBlackboard.readSharedTarget(level, stalker.getUUID(), now + 3L) == null,
                    "Fractured squad must lose shared sensory vision.");

            List<BlockPos> flankCandidates =
                    HiveDeferredPathfinder.generateFlankCandidates(realTargetPos, stalker.blockPosition(), true, 4);
            BlockPos bestFlank = HiveDeferredPathfinder.selectBestGeometricCandidate(
                    stalker.getX(),
                    stalker.getY(),
                    stalker.getZ(),
                    flankCandidates,
                    4.0D,
                    2.0D,
                    pos -> HiveDeferredPathfinder.isWalkableColumn(level, pos),
                    null,
                    0.0D);
            helper.assertTrue(
                    bestFlank != null,
                    "HiveDeferredPathfinder must find a walkable flank candidate on solid test platform.");
            HiveDeferredPathfinder.tryNavigateDeferred(stalker, bestFlank, 1.1D, 10, now + 5L);
            helper.assertTrue(
                    !HiveDeferredPathfinder.tryNavigateDeferred(stalker, bestFlank, 1.1D, 10, now + 6L),
                    "HiveDeferredPathfinder must suppress redundant path requests during cooldown window.");

            helper.succeed();
        } catch (Exception ex) {
            helper.fail("hiveBrainV45UtilityHtnSquadQuorumFracturePoisoningAndDeferredPathingWorkEndToEnd threw: "
                    + ex.getMessage());
        } finally {
            brute.discard();
            stalker.discard();
            spitter.discard();
            HiveSquadBlackboard.clearLevel(level);
            campaign.restore(campaignSnapshot);
        }
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            batch = "hive_mind_cognitive",
            template = "empty",
            timeoutTicks = 80)
    public static void hiveMindV5PredictiveMarkovCognitiveShockBandwidthAndCampaignWorkEndToEnd(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var campaign = com.alex.mycelialmind.hive.HiveCampaignProgressData.get(level);
        CompoundTag campaignSnapshot = campaign.save(new CompoundTag(), level.registryAccess());
        BlockPos origin = helper.absolutePos(new BlockPos(2, 2, 2));
        fillPlatform(level, origin, -2, 16, -2, 6, -1, Blocks.STONE.defaultBlockState());
        clearAirBox(level, origin.offset(-2, 0, -2), origin.offset(16, 4, 6));

        HiveMindSavedData hive = HiveMindSavedData.get(level);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        BlockPos nodeA = origin.offset(0, 0, 0);
        BlockPos nodeB = origin.offset(6, 0, 0);
        BlockPos nodeC = origin.offset(12, 0, 0);
        var bruteHit = ModEntities.CHITIN_BRUTE.get().create(level);
        var bruteShock = ModEntities.CHITIN_BRUTE.get().create(level);
        var player = FakePlayerFactory.getMinecraft(level);
        var arrow = new Arrow(EntityType.ARROW, level);
        if (bruteHit == null || bruteShock == null) {
            helper.fail("Failed to create ChitinBrute test entities for HiveMind 5.0.");
            return;
        }
        try {
            hive.resetAll();
            campaign.restore(new CompoundTag());
            long now = level.getGameTime();

            tracker.addNode(nodeA, SynapticNodeType.RELAY);
            tracker.addNode(nodeB, SynapticNodeType.RELAY);
            tracker.addNode(nodeC, SynapticNodeType.INCUBATOR);
            HiveBlackboard.updateStrategicState(level, hive);
            var bw = HiveBlackboard.getCognitiveBandwidth(level);
            helper.assertTrue(
                    bw.tier() == HiveCognitiveBandwidth.CognitiveTier.PREDICTIVE
                            && bw.bandwidth() >= HiveCognitiveBandwidth.PREDICTIVE_BASE_BANDWIDTH
                            && bw.enemyNodes() >= 3,
                    "Three linked enemy Synaptic Nodes must unlock PREDICTIVE cognitive bandwidth.");

            for (int i = 0; i < 4; i++) {
                hive.recordStimulus(StimulusType.FIRE, 4.0D, now + i * 10L);
                hive.recordStimulus(StimulusType.MELEE, 4.0D, now + i * 10L + 5L);
            }
            hive.recordStimulus(StimulusType.FIRE, 4.0D, now + 45L);
            var pred = hive.getPredictiveCortex().predictNext(bw.bandwidth(), null, now + 46L);
            helper.assertTrue(
                    pred.active() && pred.predictedNext() == StimulusType.MELEE,
                    "HivePredictiveCortex must lock onto predicted MELEE after FIRE pattern.");

            bruteHit.setPos(origin.getX() + 2.5D, origin.getY(), origin.getZ() + 2.5D);
            bruteShock.setPos(origin.getX() + 8.5D, origin.getY(), origin.getZ() + 2.5D);
            level.addFreshEntity(bruteHit);
            level.addFreshEntity(bruteShock);
            float maxHp = bruteHit.getMaxHealth();

            bruteHit.hurt(level.damageSources().playerAttack(player), 10.0F);
            float damagePredicted = maxHp - bruteHit.getHealth();
            helper.assertTrue(
                    hive.getPredictiveCortex().getAnticipationHits() >= 1,
                    "Matching predicted MELEE strike must increment anticipationHits.");

            bruteShock.hurt(level.damageSources().arrow(arrow, player), 10.0F);
            float damageShock = maxHp - bruteShock.getHealth();
            helper.assertTrue(
                    hive.getPredictiveCortex().getShockCount() >= 1,
                    "Breaking predicted pattern with PROJECTILE must trigger Cognitive Shock.");
            helper.assertTrue(
                    campaign.has(com.alex.mycelialmind.hive.HiveCampaignProgressData.Evidence.COGNITIVE_COUNTERPLAY),
                    "The actual shock damage event must record shared campaign counterplay");
            helper.assertTrue(
                    damageShock > damagePredicted,
                    "Cognitive Shock strike must deal strictly more damage than anticipated strike (" + damageShock
                            + " vs " + damagePredicted + ").");

            hive.startDeception(StimulusType.MAGIC, now + 47L);
            var poisoned = hive.getPredictiveCortex().predictNext(bw.bandwidth(), hive.getFalseStimulus(), now + 48L);
            helper.assertTrue(
                    poisoned.active()
                            && poisoned.poisonedByDeception()
                            && poisoned.predictedNext() == StimulusType.MAGIC,
                    "Active FalseEngram must poison predictive cortex hypothesis to MAGIC.");

            var wave = HiveSquadComposer.composeWaveSquad(
                    hive,
                    HiveDoctrine.ADAPTIVE_HUNT,
                    50,
                    level.getRandom(),
                    HiveBlackboard.PacingPhase.PEAK,
                    0,
                    false,
                    HiveCampaignDirector.HiveCampaignOperation.PINCER_ASSAULT,
                    StimulusType.PROJECTILE);
            helper.assertTrue(!wave.isEmpty(), "Campaign-guided predictive wave composition must be non-empty.");

            int beforeNodes = HiveCognitiveBandwidth.evaluate(tracker.getNetworkTopologySummary())
                    .enemyNodes();
            tracker.removeNode(nodeA);
            tracker.removeNode(nodeB);
            tracker.removeNode(nodeC);
            int afterNodes = HiveCognitiveBandwidth.evaluate(tracker.getNetworkTopologySummary())
                    .enemyNodes();
            helper.assertTrue(
                    afterNodes <= Math.max(0, beforeNodes - 3),
                    "Removing enemy Synaptic Nodes must reduce tracked topology node count.");

            var server = level.getServer();
            var src = server.createCommandSourceStack()
                    .withLevel(level)
                    .withPosition(origin.getCenter())
                    .withPermission(2);
            helper.assertTrue(
                    server.getCommands().getDispatcher().execute("mycelial mind", src) > 0,
                    "/mycelial mind must succeed.");
            helper.assertTrue(
                    server.getCommands().getDispatcher().execute("mycelial mind predict", src) > 0,
                    "/mycelial mind predict must succeed.");
            helper.assertTrue(
                    server.getCommands().getDispatcher().execute("mycelial mind campaign", src) > 0,
                    "/mycelial mind campaign must succeed.");

            helper.succeed();
        } catch (Exception ex) {
            helper.fail("hiveMindV5PredictiveMarkovCognitiveShockBandwidthAndCampaignWorkEndToEnd threw: "
                    + ex.getMessage());
        } finally {
            campaign.restore(campaignSnapshot);
            tracker.removeNode(nodeA);
            tracker.removeNode(nodeB);
            tracker.removeNode(nodeC);
            arrow.discard();
            bruteHit.discard();
            bruteShock.discard();
            hive.resetAll();
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "hive_htn_v2", timeoutTicks = 120)
    public static void hiveHtnV2StalkerPlanExecutesFlankHoldStrikeAndRepairsOnBarrierBreak(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos playerPos = helper.absolutePos(new BlockPos(10, 2, 2));
        player.setPos(playerPos.getX() + 0.5D, playerPos.getY(), playerPos.getZ() + 0.5D);
        var s1 = helper.spawn(ModEntities.MYCELIAL_STALKER.get(), 2, 2, 2);
        var s2 = helper.spawn(ModEntities.MYCELIAL_STALKER.get(), 3, 2, 4);
        try {
            MycelialGameTestSupport.resetHive(level);
            long now = level.getGameTime();
            s1.setTarget(player);
            s2.setTarget(player);
            s2.setHiveStrain(s1.getHiveStrain());
            s2.setCommandRole(com.alex.mycelialmind.hive.SynapticCommandSystem.CommandRole.LEADER);
            s1.setCommandRole(com.alex.mycelialmind.hive.SynapticCommandSystem.CommandRole.LINKED);
            var reg2 = HiveSquadBlackboard.registerOrUpdateMember(
                    level, s2.getUUID(), s2.blockPosition(), s1.getHiveStrain().ordinal(), 100, false, false, now);
            var reg1 = HiveSquadBlackboard.registerOrUpdateMember(
                    level, s1.getUUID(), s1.blockPosition(), s1.getHiveStrain().ordinal(), 10, false, false, now);
            helper.assertTrue(
                    reg2.squadId() == reg1.squadId() && reg2.anchor(),
                    "Test Stalkers must share one squad anchored on s2.");
            HiveBrainUtils.setMemory(s1, ModMemoryTypes.SHARED_TARGET_POS.get(), playerPos);
            HiveBrainUtils.setMemory(s2, ModMemoryTypes.SHARED_TARGET_POS.get(), playerPos);

            // Force initial tick at % 10 boundary or immediate plan
            com.alex.mycelialmind.entity.ai.brain.core.HiveHtnPlanModule.invalidate(s1.getHiveBrain());
            s1.getHiveBrain().tick(level, s1);
            var s1PlanState = s1.getHiveBrain().getHtnPlanState();
            helper.assertTrue(
                    HiveHtnTask.TASK_PREPARE_AMBUSH.equals(s1PlanState.getRootId())
                            && !s1PlanState.getPrimitiveIds().isEmpty(),
                    "Stalker FLANKER must build PREPARE_AMBUSH HTN plan, got: " + s1PlanState.formatCompact(now));

            // Arrive at squad barrier then shatter via Quorum Fracture -> verify barrier break & repair/replan
            HiveSquadBlackboard.arriveAtBarrier(level, s1.getUUID(), "HOLD_AMBUSH_COVER", now + 2L);
            HiveSquadBlackboard.triggerQuorumFracture(
                    level, s2.getUUID(), HiveSquadBlackboard.DEFAULT_FRACTURE_TICKS, now + 3L);
            helper.assertTrue(
                    HiveSquadBlackboard.isBarrierBroken(level, s1.getUUID(), "HOLD_AMBUSH_COVER", now + 3L),
                    "Quorum fracture must shatter HOLD_AMBUSH_COVER squad barrier.");

            com.alex.mycelialmind.entity.ai.brain.core.HiveHtnPlanModule.invalidate(s1.getHiveBrain());
            s1.getHiveBrain().tick(level, s1);
            helper.assertTrue(
                    s1PlanState.getPrimitiveIds().stream().anyMatch(id -> "SOLO_FLANK_STRIKE".equals(id)),
                    "Post-fracture Stalker HTN replan must select solo_dorsal_pounce fallback (SOLO_FLANK_STRIKE): "
                            + s1PlanState.formatCompact(now));

            var server = level.getServer();
            var src = server.createCommandSourceStack()
                    .withLevel(level)
                    .withPosition(playerPos.getCenter())
                    .withPermission(2);
            helper.assertTrue(
                    server.getCommands().getDispatcher().execute("mycelial ai htn 32", src) > 0,
                    "/mycelial ai htn 32 must succeed.");
            helper.assertTrue(
                    server.getCommands().getDispatcher().execute("mycelial ai perf", src) > 0,
                    "/mycelial ai perf must succeed.");

            helper.succeed();
        } catch (Exception ex) {
            helper.fail(
                    "hiveHtnV2StalkerPlanExecutesFlankHoldStrikeAndRepairsOnBarrierBreak threw: " + ex.getMessage());
        } finally {
            HiveSquadBlackboard.clearLevel(level);
            MycelialGameTestSupport.resetHive(level);
            com.alex.mycelialmind.entity.ai.brain.core.HiveHtnBudget.clearLevel(level);
            s1.discard();
            s2.discard();
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "hive_htn_v2", timeoutTicks = 120)
    public static void hiveHtnV2ColonyWorkerGateRespondsToRaidAndFallsBackWhenPlanStale(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var harness = beginColonyHarness(level, false);
        var owHive = harness.owHive();
        var saved = harness.colonies();
        BlockPos nexusPos = helper.absolutePos(new BlockPos(4, 2, 4));
        com.alex.mycelialmind.entity.ColonySymbiontEntity harvester = null;
        com.alex.mycelialmind.entity.ColonySymbiontEntity sentinel = null;
        try {
            MycelialGameTestSupport.resetHive(level);
            long now = level.getGameTime();
            var nexusBe = harness.placeNexus(nexusPos);
            var colony = nexusBe.getOrCreateColony(level);
            harvester =
                    nexusBe.incubateSymbiont(level, null, com.alex.mycelialmind.colony.SymbiontCaste.HARVESTER, true);
            sentinel = nexusBe.incubateSymbiont(level, null, com.alex.mycelialmind.colony.SymbiontCaste.SENTINEL, true);
            helper.assertTrue(harvester != null && sentinel != null, "Colony symbionts must spawn.");

            // Normal work order plan allows Harvester WORK_ORDER
            com.alex.mycelialmind.entity.ai.brain.core.HiveHtnPlanModule.invalidate(harvester.getHiveBrain());
            harvester.getHiveBrain().tick(level, harvester);
            helper.assertTrue(
                    com.alex.mycelialmind.entity.ai.brain.core.HiveHtnGate.allows(
                            harvester, "WORK_ORDER", level.getGameTime()),
                    "Harvester without active raid must be allowed WORK_ORDER.");

            // Active raid switches Harvester and Sentinel to RESPOND_RAID, blocking WORK_ORDER.
            colony.setActiveRaidRemaining(2);
            colony.setActiveRaidUntilTick(now + 400L);
            com.alex.mycelialmind.entity.ai.brain.core.HiveHtnPlanModule.invalidate(harvester.getHiveBrain());
            com.alex.mycelialmind.entity.ai.brain.core.HiveHtnPlanModule.invalidate(sentinel.getHiveBrain());
            harvester.getHiveBrain().tick(level, harvester);
            sentinel.getHiveBrain().tick(level, sentinel);

            helper.assertFalse(
                    com.alex.mycelialmind.entity.ai.brain.core.HiveHtnGate.allows(
                            harvester, "WORK_ORDER", level.getGameTime()),
                    "Active raid RESPOND_RAID plan must gate non-sentinel Harvester off WORK_ORDER.");
            helper.assertTrue(
                    com.alex.mycelialmind.entity.ai.brain.core.HiveHtnGate.allows(
                            sentinel, "RESPOND_RAID", level.getGameTime()),
                    "Active raid must allow Sentinel RESPOND_RAID.");

            // Stale plan (> DEFAULT_STALE_TICKS) gracefully falls back to legacy execution
            long staleTick = harvester.getHiveBrain().getHtnPlanState().getPlannedAtTick()
                    + com.alex.mycelialmind.entity.ai.brain.core.HiveHtnGate.DEFAULT_STALE_TICKS
                    + 1L;
            helper.assertTrue(
                    com.alex.mycelialmind.entity.ai.brain.core.HiveHtnGate.allows(harvester, "WORK_ORDER", staleTick),
                    "Stale HTN plan (>100t) must fall back to allowing legacy caste goals.");

            helper.succeed();
        } catch (Exception ex) {
            helper.fail("hiveHtnV2ColonyWorkerGateRespondsToRaidAndFallsBackWhenPlanStale threw: " + ex.getMessage());
        } finally {
            if (harvester != null) {
                harvester.discard();
            }
            if (sentinel != null) {
                sentinel.discard();
            }
            level.removeBlock(nexusPos, false);
            harness.restore();
            com.alex.mycelialmind.entity.ai.brain.core.HiveHtnBudget.clearLevel(level);
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "hive_htn_v2", timeoutTicks = 100)
    public static void hiveHtnV2ChimeraWaitDisablesPlanAndModeChangeInvalidates(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var chimera = helper.spawnWithNoFreeWill(ModEntities.MYCELIAL_CHIMERA.get(), 4, 2, 4);
        try {
            chimera.setCommandMode(MycelialChimeraEntity.CommandMode.FOLLOW);
            chimera.getHiveBrain().tick(level, chimera);
            String followRoot = chimera.getHiveBrain().getBlackboard().get(HiveHtnPlanner.HTN_ROOT_TASK_KEY);
            helper.assertTrue(
                    com.alex.mycelialmind.entity.ai.brain.core.HiveHtnDomains.TASK_CHIMERA_ESCORT_OWNER.equals(
                            followRoot),
                    "FOLLOW Chimera must plan ESCORT_OWNER, got: " + followRoot);

            chimera.setCommandMode(MycelialChimeraEntity.CommandMode.PATROL);
            helper.assertTrue(
                    chimera.getHiveBrain().getBlackboard().get(HiveHtnPlanner.HTN_QUEUE_KEY) == null,
                    "setCommandMode(PATROL) must immediately invalidate previous HTN queue.");
            chimera.getHiveBrain().tick(level, chimera);
            String patrolRoot = chimera.getHiveBrain().getBlackboard().get(HiveHtnPlanner.HTN_ROOT_TASK_KEY);
            helper.assertTrue(
                    com.alex.mycelialmind.entity.ai.brain.core.HiveHtnDomains.TASK_CHIMERA_PATROL_HOME.equals(
                            patrolRoot),
                    "PATROL Chimera must immediately replan PATROL_HOME, got: " + patrolRoot);

            chimera.setCommandMode(MycelialChimeraEntity.CommandMode.WAIT);
            chimera.getHiveBrain().tick(level, chimera);
            helper.assertTrue(
                    chimera.getHiveBrain().getBlackboard().get(HiveHtnPlanner.HTN_QUEUE_KEY) == null
                            && chimera.getHiveBrain()
                                    .getHtnPlanState()
                                    .getPrimitiveIds()
                                    .isEmpty(),
                    "WAIT Chimera must keep HTN plan cleared and disabled.");

            helper.succeed();
        } catch (Exception ex) {
            helper.fail("hiveHtnV2ChimeraWaitDisablesPlanAndModeChangeInvalidates threw: " + ex.getMessage());
        } finally {
            com.alex.mycelialmind.entity.ai.brain.core.HiveHtnBudget.clearLevel(level);
            chimera.discard();
        }
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "hive_mind_order2_loop",
            timeoutTicks = 120)
    public static void hiveMindOrder2CascadeShockNewHabitsAndHtnCampaignFeedbackWorkEndToEnd(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, -2, 14, -2, 14);
        HiveMindSavedData hive = resetHive(level);
        var tracker = PurificationZoneTracker.get(level);
        BlockPos origin = helper.absolutePos(new BlockPos(4, 2, 4));
        BlockPos nodeA = origin.offset(2, 0, 2);
        BlockPos nodeB = origin.offset(6, 0, 2);
        BlockPos nodeC = origin.offset(4, 0, 6);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, origin, 6),
                        "Order-2 Cognitive Shock arena chunks must be entity-ticking"))
                .thenExecute(() -> {
                    var player = helper.makeMockPlayer(GameType.SURVIVAL);
                    var brute = ModEntities.CHITIN_BRUTE.get().create(level);
                    var stalker = ModEntities.MYCELIAL_STALKER.get().create(level);
                    var arrow = new Arrow(level, player, new ItemStack(net.minecraft.world.item.Items.ARROW), null);
                    if (brute == null || stalker == null) {
                        releaseArenaChunks(level, forcedChunks);
                        helper.fail("Failed to create HiveMind 5.5 test entities.");
                        return;
                    }
                    try {
                        MycelialGameTestSupport.resetHive(level);
                        long now = level.getGameTime();
                        tracker.addNode(nodeA, SynapticNodeType.RELAY);
                        tracker.addNode(nodeB, SynapticNodeType.RELAY);
                        tracker.addNode(nodeC, SynapticNodeType.INCUBATOR);
                        HiveBlackboard.updateStrategicState(level, hive);

                        // Train order-2 combo FIRE -> MELEE -> PROJECTILE, leaving FIRE -> MELEE active
                        for (int i = 0; i < 4; i++) {
                            hive.recordStimulus(StimulusType.FIRE, 3.0D, now + i * 30L);
                            hive.recordStimulus(StimulusType.MELEE, 3.0D, now + i * 30L + 5L);
                            hive.recordStimulus(StimulusType.PROJECTILE, 3.0D, now + i * 30L + 10L);
                        }
                        hive.recordStimulus(StimulusType.FIRE, 3.0D, now + 130L);
                        hive.recordStimulus(StimulusType.MELEE, 3.0D, now + 135L);

                        brute.setPos(origin.getX() + 2.5D, origin.getY(), origin.getZ() + 2.5D);
                        stalker.setPos(origin.getX() + 5.5D, origin.getY(), origin.getZ() + 2.5D);
                        level.addFreshEntity(brute);
                        level.addFreshEntity(stalker);

                        stalker.setTarget(player);
                        HiveBrainUtils.setMemory(stalker, ModMemoryTypes.SHARED_TARGET_POS.get(), origin);
                        stalker.getHiveBrain().tick(level, stalker);
                        helper.assertTrue(
                                stalker.getHiveBrain().getBlackboard().get(HiveHtnPlanner.HTN_QUEUE_KEY) != null,
                                "Stalker must hold an active HTN plan before order-2 shock.");

                        // Break FIRE->MELEE=>PROJECTILE with player MAGIC -> triggers order-2 Cognitive Shock + HTN
                        // cascade
                        float beforeHp = brute.getHealth();
                        brute.hurt(level.damageSources().indirectMagic(player, player), 10.0F);
                        float dealt = beforeHp - brute.getHealth();
                        helper.assertTrue(
                                dealt > 10.0F && hive.getPredictiveCortex().getOrder2Shocks() >= 1,
                                "Breaking order-2 combo must deal amplified shock damage and record order2Shock.");
                        helper.assertTrue(
                                stalker.getHiveBrain().getBlackboard().get(HiveHtnPlanner.HTN_QUEUE_KEY) == null,
                                "Order-2 Cognitive Shock cascade must invalidate nearby mob HTN queue.");
                        helper.assertTrue(
                                stalker.getHiveBrain().getTrace().recentEntries().stream()
                                        .anyMatch(e -> e.detail().contains("cognitive_shock_cascade")),
                                "Cascade must record cognitive_shock_cascade in nearby mob HiveBrainTrace.");

                        // Verify 3 new PlayerHabits, Campaign feedback, and /mycelial habits + /mycelial mind predict
                        hive.recordHabit(com.alex.mycelialmind.hive.PlayerHabit.SHIELD_TURTLE, 65.0D);
                        hive.recordHabit(com.alex.mycelialmind.hive.PlayerHabit.AERIAL_KITER, 25.0D);
                        hive.recordHabit(com.alex.mycelialmind.hive.PlayerHabit.TRAP_ENGINEER, 30.0D);
                        helper.assertTrue(
                                hive.hasHabitAdaptation(com.alex.mycelialmind.hive.PlayerHabit.SHIELD_TURTLE),
                                "SHIELD_TURTLE must unlock above threshold.");
                        HiveBlackboard.updateStrategicState(level, hive);
                        helper.assertTrue(
                                HiveBlackboard.getPredictiveSnapshot(level).dominantHabit()
                                        == com.alex.mycelialmind.hive.PlayerHabit.SHIELD_TURTLE,
                                "HiveBlackboard PredictiveSnapshot must expose SHIELD_TURTLE dominant habit.");
                        helper.assertTrue(
                                hive.getCampaignDirector()
                                        .recordHtnFieldFeedback(
                                                HiveBlackboard.getActiveCampaignOperation(level), true, now + 150L),
                                "CampaignDirector must accept HTN field feedback outside cooldown.");

                        var server = level.getServer();
                        var src = server.createCommandSourceStack()
                                .withLevel(level)
                                .withPosition(origin.getCenter())
                                .withPermission(2);
                        helper.assertTrue(
                                server.getCommands().getDispatcher().execute("mycelial habits", src) > 0,
                                "/mycelial habits must succeed with 7 habits.");
                        helper.assertTrue(
                                server.getCommands().getDispatcher().execute("mycelial mind predict", src) > 0,
                                "/mycelial mind predict must succeed with order-2 telemetry.");
                    } catch (Exception ex) {
                        helper.fail("hiveMindOrder2CascadeShockNewHabitsAndHtnCampaignFeedbackWorkEndToEnd threw: "
                                + ex.getMessage());
                    } finally {
                        tracker.removeNode(nodeA);
                        tracker.removeNode(nodeB);
                        tracker.removeNode(nodeC);
                        arrow.discard();
                        brute.discard();
                        stalker.discard();
                        hive.resetAll();
                        releaseArenaChunks(level, forcedChunks);
                    }
                })
                .thenSucceed();
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "hive_mind_order2_loop",
            timeoutTicks = 120)
    public static void hiveMindCausalHygieneSynapticLobotomyAndDeploymentPrimingWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData hive = resetHive(level);
        HiveBlackboard.clear(level);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        BlockPos origin = helper.absolutePos(new BlockPos(6, 2, 6));
        BlockPos nodeA = origin.offset(-18, 0, 0);
        BlockPos nodeB = origin;
        BlockPos nodeC = origin.offset(18, 0, 0);
        for (BlockPos pylon : tracker.getPylonsWithin(origin, 64, 64)) {
            tracker.removePylon(pylon);
        }
        for (var entry : tracker.getNodesWithin(origin, 64, 64)) {
            tracker.removeNode(entry.getKey());
        }
        var stalker = ModEntities.MYCELIAL_STALKER.get().create(level);
        if (stalker == null) {
            helper.fail("Failed to spawn stalker for synaptic lobotomy test.");
            return;
        }
        try {
            MycelialGameTestSupport.resetHive(level);
            long now = level.getGameTime();
            level.setBlockAndUpdate(nodeA, ModBlocks.MYCELIAL_NODE.get().defaultBlockState());
            level.setBlockAndUpdate(nodeB, ModBlocks.MYCELIAL_NODE.get().defaultBlockState());
            level.setBlockAndUpdate(nodeC, ModBlocks.MYCELIAL_NODE.get().defaultBlockState());
            tracker.addNode(nodeA, SynapticNodeType.RELAY);
            tracker.addNode(nodeB, SynapticNodeType.RELAY);
            tracker.addNode(nodeC, SynapticNodeType.RELAY);

            // 1. Train FIRE -> MELEE -> PROJECTILE in cortex
            for (int i = 0; i < 4; i++) {
                hive.recordCombatStimulus(StimulusType.FIRE, 6.0D, now + i * 30L, false);
                hive.recordCombatStimulus(StimulusType.MELEE, 8.0D, now + i * 30L + 10L, false);
                hive.recordCombatStimulus(StimulusType.PROJECTILE, 8.0D, now + i * 30L + 20L, false);
            }
            hive.recordCombatStimulus(StimulusType.FIRE, 6.0D, now + 130L, false);
            hive.recordCombatStimulus(StimulusType.MELEE, 8.0D, now + 135L, false);

            // 2. Volatile consolidation must NOT alter predictiveCortex.getLastObserved()
            if (level.getBlockEntity(nodeB) instanceof com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity be) {
                be.addVolatileStimulus(StimulusType.EXPLOSION, 15.0D);
                helper.assertTrue(be.consolidateVolatileBuffer(level), "Volatile buffer must consolidate.");
            }
            helper.assertTrue(
                    hive.getPredictiveCortex().getLastObserved() == StimulusType.MELEE,
                    "Volatile consolidation must not overwrite Markov lastObserved.");

            // 3. Deployment priming biases connected mob weights
            stalker.setPos(origin.getX() + 2.5D, origin.getY(), origin.getZ() + 2.5D);
            level.addFreshEntity(stalker);
            helper.assertTrue(
                    com.alex.mycelialmind.hive.HiveSquadComposer.applyDeploymentSynapticPriming(
                            stalker,
                            true,
                            com.alex.mycelialmind.hive.HiveCampaignDirector.HiveCampaignOperation.PINCER_ASSAULT,
                            StimulusType.PROJECTILE,
                            2,
                            com.alex.mycelialmind.hive.PlayerHabit.SHIELD_TURTLE,
                            false),
                    "Deployment priming must succeed on connected mob.");
            helper.assertTrue(
                    stalker.getHiveBrain()
                                    .getSynapticWeights()
                                    .getWeight(
                                            com.alex.mycelialmind.entity.ai.brain.core.HiveSynapticWeights.TacticalAxis
                                                    .FLANK)
                            > 1.2F,
                    "Primed stalker must inherit FLANK bias.");

            // 4. Severing critical articulation nodeB triggers Synaptic Lobotomy & desyncs nearby stalker
            helper.assertTrue(
                    tracker.isCriticalArticulationNode(nodeB),
                    "Middle bridge nodeB must be a critical articulation point.");
            com.alex.mycelialmind.hive.DamageTelemetryTracker.applySynapticLobotomyCounterplay(level, nodeB, null);
            helper.assertTrue(
                    hive.getPredictiveCortex().getLobotomyCount() >= 1L
                            && hive.getPredictiveCortex().isInCognitiveShock(now + 10L),
                    "Synaptic Lobotomy must increment counter and trigger Cognitive Shock.");
            helper.assertTrue(stalker.isDesynced(), "Synaptic Lobotomy must desync nearby hostile mobs.");

            helper.succeed();
        } catch (Exception ex) {
            helper.fail("hiveMindCausalHygieneSynapticLobotomyAndDeploymentPrimingWork threw: " + ex.getMessage());
        } finally {
            tracker.removeNode(nodeA);
            tracker.removeNode(nodeB);
            tracker.removeNode(nodeC);
            stalker.discard();
            hive.resetAll();
        }
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "hive_mind_order2_loop",
            timeoutTicks = 120)
    public static void sporeRaptorBallastShieldParryPylonRepulsionAndHtnWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData hive = resetHive(level);
        HiveBlackboard.clear(level);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        BlockPos origin = helper.absolutePos(new BlockPos(6, 2, 6));
        for (BlockPos pylon : tracker.getPylonsWithin(origin, 64, 64)) {
            tracker.removePylon(pylon);
        }

        com.alex.mycelialmind.entity.SporeRaptorEntity raptor =
                com.alex.mycelialmind.registry.ModEntities.SPORE_RAPTOR.get().create(level);
        helper.assertTrue(raptor != null, "SporeRaptorEntity must instantiate cleanly.");
        raptor.moveTo(origin.getX() + 0.5D, origin.getY() + 4.0D, origin.getZ() + 0.5D, 0.0F, 0.0F);
        level.addFreshEntity(raptor);

        Player player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.moveTo(origin.getX() + 4.5D, origin.getY(), origin.getZ() + 0.5D, 0.0F, 0.0F);

        try {
            helper.assertTrue(
                    com.alex.mycelialmind.entity.ai.brain.hive.HiveHtnBehaviours.resolveArchetypeId(raptor)
                            .equals(com.alex.mycelialmind.entity.ai.brain.core.HiveHtnDomains.ID_RAPTOR),
                    "SporeRaptorEntity must resolve to ID_RAPTOR HTN domain.");

            // Unblocked dive hit applies Mycelial Ballast: removes Slow Falling & applies Slowness
            player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.SLOW_FALLING, 120, 0));
            com.alex.mycelialmind.entity.SporeRaptorEntity.applyMycelialBallast(player);
            helper.assertTrue(
                    !player.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING)
                            && player.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN),
                    "Mycelial Ballast must strip Slow Falling and apply Slowness.");

            // Shield parry counterplay grounds and stuns SporeRaptor for 40 ticks
            raptor.onShieldParried(level, origin);
            helper.assertTrue(
                    raptor.getDivePhase() == com.alex.mycelialmind.entity.SporeRaptorEntity.DivePhase.GROUNDED_STUN,
                    "Shield parry must transition SporeRaptor into GROUNDED_STUN.");
            helper.assertTrue(
                    raptor.getGroundedStunTicks() > 0, "Shield parry must set positive grounded stun duration.");

            // Desync disruption marks raptor desynced
            raptor.setDesyncTicks(40);
            helper.assertTrue(raptor.isDesynced(), "Desync ticks must mark SporeRaptor desynced.");

            // Pylon protection zone covers origin
            tracker.addPylon(origin);
            helper.assertTrue(
                    tracker.isProtected(raptor.blockPosition()),
                    "Purification Pylon must register protection zone over SporeRaptor position.");

            // SquadComposer injects SporeRaptor only when AERIAL_KITER is adapted, plus secondary habit in waves >= 4
            hive.recordHabit(com.alex.mycelialmind.hive.PlayerHabit.AERIAL_KITER, 25.0D);
            var unadaptedSquad = com.alex.mycelialmind.hive.HiveSquadComposer.composeWaveSquad(
                    hive,
                    com.alex.mycelialmind.hive.HiveDoctrine.ADAPTIVE_HUNT,
                    50,
                    level.random,
                    com.alex.mycelialmind.hive.HiveBlackboard.PacingPhase.PEAK,
                    0,
                    false);
            helper.assertTrue(
                    !unadaptedSquad.contains(com.alex.mycelialmind.registry.ModEntities.SPORE_RAPTOR.get()),
                    "Unadapted AERIAL_KITER must not inject SporeRaptor.");

            hive.recordHabit(com.alex.mycelialmind.hive.PlayerHabit.AERIAL_KITER, 160.0D);
            hive.recordHabit(com.alex.mycelialmind.hive.PlayerHabit.SHIELD_TURTLE, 110.0D);
            var adaptedSquad = com.alex.mycelialmind.hive.HiveSquadComposer.composeWaveSquad(
                    hive,
                    com.alex.mycelialmind.hive.HiveDoctrine.ADAPTIVE_HUNT,
                    50,
                    level.random,
                    com.alex.mycelialmind.hive.HiveBlackboard.PacingPhase.PEAK,
                    0,
                    false);
            helper.assertTrue(
                    adaptedSquad.contains(com.alex.mycelialmind.registry.ModEntities.SPORE_RAPTOR.get()),
                    "Adapted AERIAL_KITER must inject SporeRaptor.");
            helper.assertTrue(
                    adaptedSquad.contains(com.alex.mycelialmind.registry.ModEntities.CHITIN_BRUTE.get()),
                    "Waves >= 4 must also inject secondary adapted habit counter (Chitin Brute for SHIELD_TURTLE).");

            helper.succeed();
        } catch (Exception ex) {
            helper.fail("sporeRaptorBallastShieldParryPylonRepulsionAndHtnWork threw: " + ex.getMessage());
        } finally {
            tracker.removePylon(origin);
            raptor.discard();
            hive.resetAll();
        }
    }
}
