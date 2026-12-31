package com.alex.mycelialmind.item;

import com.alex.mycelialmind.block.AntibodyCystBlock;
import com.alex.mycelialmind.block.ReclaimedBloomBlock;
import com.alex.mycelialmind.block.entity.MonumentFocusBlockEntity;
import com.alex.mycelialmind.block.entity.PurificationTurretBlockEntity;
import com.alex.mycelialmind.block.entity.SynapticBenchBlockEntity;
import com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity;
import com.alex.mycelialmind.client.screen.ClientCodexOpener;
import com.alex.mycelialmind.colony.ColonySiteHabit;
import com.alex.mycelialmind.colony.SovereignColonyData;
import com.alex.mycelialmind.colony.SovereignColonyEngine;
import com.alex.mycelialmind.colony.SovereignColonySavedData;
import com.alex.mycelialmind.config.MycelialConfig;
import com.alex.mycelialmind.entity.ColonySymbiontEntity;
import com.alex.mycelialmind.entity.MycelialChimeraEntity;
import com.alex.mycelialmind.entity.MycelialMob;
import com.alex.mycelialmind.entity.PurifierDroneEntity;
import com.alex.mycelialmind.entity.SporeGliderEntity;
import com.alex.mycelialmind.entity.SynapticMimicEntity;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrain;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainOwner;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainSnapshot;
import com.alex.mycelialmind.entity.ai.brain.core.HiveHtnPlanner;
import com.alex.mycelialmind.entity.ai.brain.core.HiveSquadBlackboard;
import com.alex.mycelialmind.hive.AdaptationTrait;
import com.alex.mycelialmind.hive.HiveMindSavedData;
import com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine;
import com.alex.mycelialmind.hive.HyphalSiegeDirector;
import com.alex.mycelialmind.hive.PlayerDiscoveryData;
import com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector;
import com.alex.mycelialmind.hive.ProgressionGoalEngine;
import com.alex.mycelialmind.hive.StimulusType;
import com.alex.mycelialmind.hive.SynapticCommandSystem;
import com.alex.mycelialmind.network.DiscoverySyncPayload;
import com.alex.mycelialmind.network.HiveSyncPayload;
import com.alex.mycelialmind.network.PostMatriarchExpeditionSyncPayload;
import com.alex.mycelialmind.registry.ModAttachments;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModEffects;
import com.alex.mycelialmind.registry.ModSounds;
import com.alex.mycelialmind.util.MycelialParticles;
import com.alex.mycelialmind.util.MycelialRedstoneTelemetry;
import com.alex.mycelialmind.util.MycelialText;
import com.alex.mycelialmind.util.perf.MycelialDirections;
import com.alex.mycelialmind.world.DimensionalHomeostasisDirector;
import com.alex.mycelialmind.world.DimensionalHomeostasisEngine;
import com.alex.mycelialmind.world.DimensionalHomeostasisSavedData;
import com.alex.mycelialmind.world.PurificationZoneTracker;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Diagnostic scanner that reports Hive Mind threat level, active mutations,
 * nearest Mycelial Node, or nearest Hive Heart Sanctum structure.
 */
public class BioScannerItem extends Item {
    private static final TagKey<Structure> SANCTUM_TAG = com.alex.mycelialmind.world.ModWorldgenKeys.SANCTUMS;

    public BioScannerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()
                && player instanceof ServerPlayer serverPlayer
                && handleServerScannerProgression(serverPlayer, (ServerLevel) level, pos, player.isShiftKeyDown())) {
            return InteractionResult.sidedSuccess(false);
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (tryInspectSpecialBlockEntity(level, pos, player, be)) {
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        BlockState clickedState = level.getBlockState(pos);
        if (clickedState.is(ModBlocks.SPORE_BULB.get())) {
            if (!(level instanceof ServerLevel serverLevel)) {
                return InteractionResult.sidedSuccess(true);
            }
            if (inspectSporeBulb(serverLevel, pos, player)) {
                return InteractionResult.sidedSuccess(false);
            }
        }
        if (tryInspectWorldBlock(level, pos, player, clickedState, be)) {
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        String blockInfoKey = resolveSimpleBlockInfoKey(clickedState);
        if (blockInfoKey != null) {
            if (level instanceof ServerLevel serverLevel) {
                player.sendSystemMessage(Component.translatable(
                                "message.mycelialmind.scanner_block_inspect",
                                clickedState.getBlock().getName(),
                                Component.translatable(blockInfoKey))
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
                serverLevel.playSound(null, pos, ModSounds.BIO_SCANNER_PING.get(), SoundSource.PLAYERS, 0.7F, 1.4F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        return InteractionResult.PASS;
    }

    private static boolean handleServerScannerProgression(
            ServerPlayer serverPlayer, ServerLevel level, BlockPos pos, boolean shiftKeyDown) {
        PlayerDiscoveryData.unlockMilestone(serverPlayer, ProgressionGoalEngine.MILESTONE_BIO_SCANNER);
        return PostMatriarchExpeditionDirector.handleScannerUseOn(serverPlayer, level, pos, shiftKeyDown);
    }

    private static boolean tryInspectSpecialBlockEntity(
            Level level, BlockPos pos, Player player, @org.jetbrains.annotations.Nullable BlockEntity be) {
        if (be instanceof PurificationTurretBlockEntity turret) {
            if (level instanceof ServerLevel serverLevel) {
                inspectTurret(serverLevel, pos, player, turret);
            }
            return true;
        }
        if (be instanceof SynapticNodeBlockEntity nodeBe) {
            if (level instanceof ServerLevel serverLevel) {
                inspectSynapticNode(serverLevel, pos, player, nodeBe);
            }
            return true;
        }
        if (be instanceof SynapticBenchBlockEntity bench) {
            if (level instanceof ServerLevel serverLevel) {
                inspectSynapticBench(serverLevel, pos, player, bench);
            }
            return true;
        }
        return false;
    }

    private static void inspectTurret(
            ServerLevel serverLevel, BlockPos pos, Player player, PurificationTurretBlockEntity turret) {
        PurificationZoneTracker tracker = PurificationZoneTracker.get(serverLevel);
        Component zone = Component.translatable(
                tracker.isProtected(pos) ? "status.mycelialmind.protected" : "status.mycelialmind.exposed");
        Component status = turret.isJammed()
                ? Component.translatable(
                        "status.mycelialmind.jammed", Math.max(1, (int) Math.ceil(turret.getJammedTicks() / 20.0)))
                : Component.translatable("status.mycelialmind.operational");
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_turret_inspect",
                        turret.getTier(),
                        (int) turret.getRangeRadius(),
                        turret.getFireInterval(serverLevel),
                        zone,
                        status)
                .withStyle(turret.isJammed() ? ChatFormatting.YELLOW : ChatFormatting.AQUA));
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_turret_ammo",
                        turret.getAmmo(),
                        com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.TURRET_MAX_AMMO)
                .withStyle(turret.hasAmmo() ? ChatFormatting.AQUA : ChatFormatting.RED));
        serverLevel.playSound(null, pos, ModSounds.BIO_SCANNER_PING.get(), SoundSource.PLAYERS, 0.7F, 1.6F);
    }

    private static void inspectSynapticNode(
            ServerLevel serverLevel, BlockPos pos, Player player, SynapticNodeBlockEntity nodeBe) {
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_node_inspect",
                        MycelialText.nodeType(nodeBe.getNodeType()),
                        MycelialText.strain(nodeBe.getSchismStrain()),
                        String.format("%.1f", nodeBe.getVolatileTotal()),
                        nodeBe.getSymbioticStability())
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        if (nodeBe.isOutbreakOrigin()) {
            player.sendSystemMessage(Component.translatable(
                            "message.mycelialmind.scanner_edaphic_node",
                            nodeBe.getEdaphicFrontierSize(),
                            String.format(java.util.Locale.ROOT, "%.1f", nodeBe.getEdaphicNutrientPool()))
                    .withStyle(ChatFormatting.DARK_AQUA));
        }
        if (serverLevel.getBlockState(pos).is(ModBlocks.SYMBIOTIC_NODE.get())) {
            inspectSymbioticColonyMemory(serverLevel, pos, player);
        }
        if (player instanceof ServerPlayer serverPlayer
                && !(serverLevel.getBlockState(pos).getBlock()
                        instanceof com.alex.mycelialmind.block.SymbioticNodeBlock)) {
            recordAndReportHostileNode(serverLevel, pos, serverPlayer);
        }
        serverLevel.playSound(null, pos, ModSounds.BIO_SCANNER_PING.get(), SoundSource.PLAYERS, 0.7F, 1.4F);
    }

    private static void inspectSymbioticColonyMemory(ServerLevel serverLevel, BlockPos pos, Player player) {
        SovereignColonyData colony = SovereignColonySavedData.get(serverLevel).findContainingColony(pos);
        BlockPos memorySite = colony != null ? colony.findNearestMemorySite(pos, 16.0D) : null;
        if (colony == null
                || memorySite == null
                || (!player.isCreative()
                        && !com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity.isColonyActive(
                                serverLevel, colony.getNexusPos()))) {
            return;
        }
        var memory = colony.getExistingSiteMemory(memorySite);
        ColonySiteHabit learned = memory != null ? memory.learnedHabit() : ColonySiteHabit.NONE;
        ColonySiteHabit trial = memory != null ? memory.trialHabit() : ColonySiteHabit.NONE;
        String statusKey = resolveMemoryStatusKey(trial, learned);
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_colony_memory",
                        Component.translatable(statusKey),
                        Component.translatable(learned.translationKey()),
                        Component.translatable(trial.translationKey()),
                        memory != null ? memory.successfulTrials() : 0,
                        memory != null ? memory.incidentCount() : 0)
                .withStyle(ChatFormatting.AQUA));
        if (colony.getLinkedOutposts().contains(memorySite)) {
            inspectOutpostDialect(colony, memorySite, player);
        }
    }

    private static String resolveMemoryStatusKey(ColonySiteHabit trial, ColonySiteHabit learned) {
        if (trial != ColonySiteHabit.NONE) {
            return "message.mycelialmind.scanner_colony_memory_trial";
        }
        if (learned != ColonySiteHabit.NONE) {
            return "message.mycelialmind.scanner_colony_memory_learned";
        }
        return "message.mycelialmind.scanner_colony_memory_observing";
    }

    private static void inspectOutpostDialect(SovereignColonyData colony, BlockPos memorySite, Player player) {
        var dialect = colony.getDialect(memorySite);
        int knownCalls = Integer.bitCount(dialect.callMask(ColonySiteHabit.ESCORTED_COURIER)
                | dialect.callMask(ColonySiteHabit.REST_BEFORE_RETURN)
                | dialect.callMask(ColonySiteHabit.STAGGERED_PICKUP));
        var lesson = colony.getDialectLesson();
        String stageKey = "gui.mycelialmind.colony.dialect.idle";
        if (lesson != null
                && (lesson.source().equals(memorySite) || lesson.target().equals(memorySite))) {
            stageKey = "gui.mycelialmind.colony.dialect."
                    + switch (lesson.stage()) {
                        case TRAVELLING -> "travelling";
                        case OBSERVING -> "observing";
                        case RETURNING -> "returning";
                    };
        }
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_outpost_dialect", knownCalls, Component.translatable(stageKey))
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    private static void recordAndReportHostileNode(ServerLevel serverLevel, BlockPos pos, ServerPlayer serverPlayer) {
        HiveMindSavedData hive = HiveMindSavedData.get(serverLevel);
        PlayerDiscoveryData discovery = serverPlayer.getData(ModAttachments.DISCOVERY);
        discovery.recordNodeThreatBaseline(
                hive.getThreatLevel(), serverLevel.dimension().location().toString());
        serverPlayer.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_node_threat_recorded",
                        String.format("%.1f", hive.getThreatLevel()))
                .withStyle(ChatFormatting.AQUA));
        long now = serverLevel.getGameTime();
        var bw = com.alex.mycelialmind.hive.HiveBlackboard.getCognitiveBandwidth(serverLevel);
        var combatBandwidth = com.alex.mycelialmind.hive.HiveCognitiveBandwidth.evaluate(
                PurificationZoneTracker.get(serverLevel).getNetworkTopologySummary());
        var falseStimulus = hive.isDeceptionActive(now) ? hive.getFalseStimulus() : null;
        var prediction = hive.getPredictiveCortex().predictNext(combatBandwidth.bandwidth(), falseStimulus, now);
        if (prediction.active() && prediction.predictedNext() != null) {
            serverPlayer.sendSystemMessage(Component.translatable(
                            "message.mycelialmind.scanner_prediction_active",
                            Component.translatable("stimulus.mycelialmind."
                                    + prediction.predictedNext().id()))
                    .withStyle(ChatFormatting.AQUA));
        } else {
            String key = combatBandwidth.bandwidth()
                            < com.alex.mycelialmind.hive.HivePredictiveCortex.PREDICTION_CONFIDENCE_THRESHOLD
                    ? "message.mycelialmind.scanner_prediction_network_weak"
                    : "message.mycelialmind.scanner_prediction_inactive";
            serverPlayer.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.GRAY));
        }
        var predStr = hive.getPredictiveCortex().formatCompact(bw.bandwidth(), falseStimulus, now);
        var op = com.alex.mycelialmind.hive.HiveBlackboard.getActiveCampaignOperation(serverLevel);
        serverPlayer.sendSystemMessage(
                Component.literal("[HiveMind] " + bw.formatCompact() + " | " + predStr + " | op=" + op.name())
                        .withStyle(ChatFormatting.DARK_AQUA));
        DiscoverySyncPayload.syncToPlayer(serverPlayer);
    }

    private static void inspectSynapticBench(
            ServerLevel serverLevel, BlockPos pos, Player player, SynapticBenchBlockEntity bench) {
        var details = bench.computeSynthesisDetails(
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.resolveTier(serverLevel));
        Component outputComp;
        if (!details.output().isEmpty()) {
            outputComp = details.output().getHoverName();
        } else if (details.blockedByAct() != null) {
            outputComp = Component.translatable(
                    "gui.mycelialmind.bench.requires_act",
                    details.blockedByAct().actNumber(),
                    MycelialText.progressionTier(details.blockedByAct()));
        } else {
            outputComp = Component.translatable("jade.mycelialmind.bench_ready");
        }
        player.sendSystemMessage(Component.translatable("message.mycelialmind.scanner_bench_inspect", outputComp)
                .withStyle(details.blockedByAct() != null ? ChatFormatting.GOLD : ChatFormatting.AQUA));
        player.sendSystemMessage(Component.translatable("message.mycelialmind.scanner_bench_tier", bench.getLabTier())
                .withStyle(ChatFormatting.AQUA));
        serverLevel.playSound(null, pos, ModSounds.BIO_SCANNER_PING.get(), SoundSource.PLAYERS, 0.7F, 1.45F);
    }

    private static boolean tryInspectWorldBlock(
            Level level,
            BlockPos pos,
            Player player,
            BlockState clickedState,
            @org.jetbrains.annotations.Nullable BlockEntity be) {
        if (clickedState.is(ModBlocks.PURIFICATION_PYLON.get())) {
            if (level instanceof ServerLevel serverLevel) {
                inspectPurificationPylon(serverLevel, pos, player, be);
            }
            return true;
        }
        if (clickedState.is(ModBlocks.ANTIBODY_CYST.get())) {
            if (level instanceof ServerLevel serverLevel) {
                inspectAntibodyCyst(serverLevel, pos, player, clickedState);
            }
            return true;
        }
        if (clickedState.is(ModBlocks.EPHEMERAL_CHITIN.get())) {
            if (level instanceof ServerLevel serverLevel) {
                inspectEphemeralChitin(serverLevel, pos, player);
            }
            return true;
        }
        return tryInspectVeinFloraOrFeatureBlock(level, pos, player, clickedState);
    }

    private static boolean tryInspectVeinFloraOrFeatureBlock(
            Level level, BlockPos pos, Player player, BlockState clickedState) {
        if (isHyphalVeinTarget(level, pos, clickedState)) {
            if (level instanceof ServerLevel serverLevel) {
                inspectHyphalVein(serverLevel, pos, player);
            }
            return true;
        }
        if (isRegenerativeFloraTarget(clickedState)) {
            if (level instanceof ServerLevel serverLevel) {
                inspectRegenerativeFlora(serverLevel, pos, player, clickedState);
            }
            return true;
        }
        return tryInspectSpecialFeatureBlock(level, pos, player, clickedState);
    }

    private static boolean tryInspectSpecialFeatureBlock(
            Level level, BlockPos pos, Player player, BlockState clickedState) {
        if (clickedState.is(ModBlocks.SOVEREIGN_NEXUS.get())) {
            if (level instanceof ServerLevel serverLevel) {
                inspectSovereignNexus(serverLevel, pos, player);
            }
            return true;
        }
        if (clickedState.is(ModBlocks.SPORE_UPDRAFT_VENT.get())) {
            if (level instanceof ServerLevel serverLevel) {
                inspectUpdraftVent(serverLevel, pos, player);
            }
            return true;
        }
        if (clickedState.is(ModBlocks.ROOT_SAP_MOSS.get())) {
            if (level instanceof ServerLevel serverLevel) {
                inspectRootSapMoss(serverLevel, pos, player, clickedState);
            }
            return true;
        }
        return false;
    }

    private static boolean isHyphalVeinTarget(Level level, BlockPos pos, BlockState clickedState) {
        return clickedState.is(ModBlocks.CREEPING_MYCELIUM.get())
                || !level.getEntitiesOfClass(
                                com.alex.mycelialmind.entity.HyphalVeinEntity.class,
                                new net.minecraft.world.phys.AABB(pos).inflate(1.25D))
                        .isEmpty();
    }

    private static boolean isRegenerativeFloraTarget(BlockState clickedState) {
        return clickedState.is(ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.get())
                || clickedState.is(ModBlocks.MYCELIAL_TENDRILS.get())
                || clickedState.is(ModBlocks.RECLAIMED_BLOOM.get());
    }

    private static void inspectPurificationPylon(
            ServerLevel serverLevel, BlockPos pos, Player player, @org.jetbrains.annotations.Nullable BlockEntity be) {
        PurificationZoneTracker tracker = PurificationZoneTracker.get(serverLevel);
        boolean smothered = tracker.isPylonSmothered(pos);
        int cystFaces = AntibodyCystBlock.countAdjacentCysts(serverLevel, pos);
        double stress = DimensionalHomeostasisDirector.isHomeostasisDimension(serverLevel)
                ? DimensionalHomeostasisSavedData.get(serverLevel).getEffectiveNeighborhoodStress(new ChunkPos(pos))
                : 0.0;
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_pylon_inspect",
                        Component.translatable(
                                smothered ? "jade.mycelialmind.pylon_smothered" : "jade.mycelialmind.pylon_active"),
                        cystFaces,
                        DimensionalHomeostasisEngine.SMOTHER_FACE_THRESHOLD,
                        String.format("%.0f", stress))
                .withStyle(smothered ? ChatFormatting.RED : ChatFormatting.AQUA));
        int pylonTier = be instanceof MonumentFocusBlockEntity focus ? focus.getTier() : 1;
        int pylonRadius = be instanceof MonumentFocusBlockEntity focus
                ? focus.getEffectiveRadius(MycelialConfig.PYLON_PURIFICATION_RADIUS.get())
                : MycelialConfig.PYLON_PURIFICATION_RADIUS.get();
        player.sendSystemMessage(
                Component.translatable("message.mycelialmind.scanner_pylon_tier", pylonTier, pylonRadius)
                        .withStyle(ChatFormatting.AQUA));
        int pylonCharge = be instanceof MonumentFocusBlockEntity focus
                ? focus.getPurificationCharge()
                : com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.PYLON_MAX_CHARGE;
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_pylon_charge",
                        pylonCharge,
                        com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.PYLON_MAX_CHARGE)
                .withStyle(resolvePylonChargeStyle(pylonCharge)));
        serverLevel.playSound(null, pos, ModSounds.BIO_SCANNER_PING.get(), SoundSource.PLAYERS, 0.7F, 1.5F);
    }

    private static ChatFormatting resolvePylonChargeStyle(int pylonCharge) {
        if (pylonCharge > 20) {
            return ChatFormatting.AQUA;
        }
        return pylonCharge > 0 ? ChatFormatting.YELLOW : ChatFormatting.RED;
    }

    private static void inspectAntibodyCyst(ServerLevel serverLevel, BlockPos pos, Player player, BlockState state) {
        boolean active = state.hasProperty(AntibodyCystBlock.ACTIVE) && state.getValue(AntibodyCystBlock.ACTIVE);
        var homeoData = DimensionalHomeostasisSavedData.get(serverLevel);
        ChunkPos cp = new ChunkPos(pos);
        double stress = homeoData.getStress(cp);
        int sens = homeoData.getSensitization(cp);
        int signal = com.alex.mycelialmind.util.MycelialRedstoneTelemetry.antibodyCystSignal(
                active, stress, AntibodyCystBlock.countAdjacentCysts(serverLevel, pos));
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_cyst_inspect",
                        Component.translatable(
                                active ? "jade.mycelialmind.cyst_active" : "jade.mycelialmind.cyst_withered"),
                        String.format("%.0f", stress),
                        sens,
                        signal)
                .withStyle(active ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GRAY));
        serverLevel.playSound(null, pos, ModSounds.BIO_SCANNER_PING.get(), SoundSource.PLAYERS, 0.7F, 1.3F);
    }

    private static void inspectEphemeralChitin(ServerLevel serverLevel, BlockPos pos, Player player) {
        boolean protectedZone = PurificationZoneTracker.get(serverLevel).isProtected(pos);
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_ephemeral_inspect",
                        Component.translatable(
                                protectedZone
                                        ? "jade.mycelialmind.pylon_active"
                                        : "jade.mycelialmind.ephemeral_chitin"))
                .withStyle(ChatFormatting.DARK_PURPLE));
        serverLevel.playSound(null, pos, ModSounds.BIO_SCANNER_PING.get(), SoundSource.PLAYERS, 0.7F, 1.35F);
    }

    private static boolean inspectSporeBulb(ServerLevel serverLevel, BlockPos pos, Player player) {
        HiveMindSavedData hive = HiveMindSavedData.get(serverLevel);
        var site = hive.getBlindSpotSite(pos);
        if (site == null) {
            site = hive.findBlindSpotSiteNear(pos, 1.5);
        }
        if (site == null) {
            return false;
        }
        int light = HyphalSiegeDirector.measureEffectiveBlockLight(serverLevel, site.getCorePos());
        boolean stalled = light >= HyphalAdaptiveArchitectureEngine.PHOTOPHOBIC_STALL_LIGHT;
        String statusKey =
                stalled ? "status.mycelialmind.blind_spot_stalled" : "status.mycelialmind.blind_spot_growing";
        String paletteId = site.getPrimaryBlockId().isBlank() ? "default" : site.getPrimaryBlockId();
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_blind_spot_inspect",
                        site.getPlacedSteps(),
                        site.getTotalSteps(),
                        paletteId,
                        light,
                        Component.translatable(statusKey))
                .withStyle(stalled ? ChatFormatting.GOLD : ChatFormatting.RED));
        serverLevel.playSound(null, pos, ModSounds.BIO_SCANNER_PING.get(), SoundSource.PLAYERS, 0.7F, 1.4F);
        return true;
    }

    private static void inspectHyphalVein(ServerLevel serverLevel, BlockPos pos, Player player) {
        HiveMindSavedData hive = HiveMindSavedData.get(serverLevel);
        ChunkPos cp = new ChunkPos(pos);
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_hyphal_vein_inspect",
                        String.format("%.1f", hive.getHyphalDensity(cp)),
                        hive.getHyphalTraversalCount(cp),
                        Component.translatable(
                                hive.isTrackedHyphalVein(pos) ? "message.mycelialmind.yes" : "message.mycelialmind.no"))
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        var state = serverLevel.getBlockState(pos);
        var profile = com.alex.mycelialmind.world.OutbreakNaturalGrowth.resolveProfile(state);
        var env = com.alex.mycelialmind.world.OutbreakNaturalGrowth.sampleEnvironment(
                serverLevel,
                pos,
                pos,
                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED);
        float moisture = com.alex.mycelialmind.world.EdaphicPropagationEngine.computeEffectiveMoisture(profile, env);
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_edaphic_soil",
                        Math.round(profile.porosity() * 100.0F),
                        Math.round(moisture * 100.0F),
                        String.format(java.util.Locale.ROOT, "%.1f", profile.nutrientYield()),
                        com.alex.mycelialmind.world.EdaphicPropagationEngine.computeLocalEdaphicPotentialPercent(
                                profile, env))
                .withStyle(ChatFormatting.DARK_AQUA));
        serverLevel.playSound(null, pos, ModSounds.BIO_SCANNER_PING.get(), SoundSource.PLAYERS, 0.7F, 1.45F);
    }

    private static void inspectRegenerativeFlora(
            ServerLevel serverLevel, BlockPos pos, Player player, BlockState clickedState) {
        boolean mature = isFloraMature(clickedState);
        int redstoneSignal = MycelialRedstoneTelemetry.regenerativeFloraSignal(mature);
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_flora_inspect",
                        clickedState.getBlock().getName(),
                        Component.translatable(
                                mature ? "jade.mycelialmind.flora_mature" : "jade.mycelialmind.flora_regrowing"),
                        redstoneSignal)
                .withStyle(mature ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
        serverLevel.playSound(null, pos, ModSounds.BIO_SCANNER_PING.get(), SoundSource.PLAYERS, 0.7F, 1.45F);
    }

    private static boolean isFloraMature(BlockState clickedState) {
        if (clickedState.is(ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.get())) {
            return clickedState.getValue(com.alex.mycelialmind.block.BioluminescentMycelialCapBlock.MATURE);
        }
        if (clickedState.is(ModBlocks.RECLAIMED_BLOOM.get())) {
            return clickedState.getValue(ReclaimedBloomBlock.MATURE);
        }
        return clickedState.getValue(com.alex.mycelialmind.block.MycelialTendrilsBlock.MATURE);
    }

    private static void inspectSovereignNexus(ServerLevel serverLevel, BlockPos pos, Player player) {
        SovereignColonyData colony = SovereignColonySavedData.get(serverLevel).getByNexus(pos);
        int tier = colony != null ? colony.getTier() : 1;
        int workers = colony != null ? colony.getRoster().size() : 0;
        int popCap = colony != null ? colony.getPopulationCap() : SovereignColonyEngine.getPopulationCap(1);
        int biomass = colony != null ? colony.getBiomassStored() : 0;
        int morale = colony != null ? (int) Math.round(colony.getColonyMorale()) : 0;
        int redstoneSignal =
                colony != null ? MycelialRedstoneTelemetry.sovereignNexusSignal(tier, workers, popCap, biomass) : 0;
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_nexus_inspect",
                        tier,
                        workers,
                        popCap,
                        biomass,
                        morale,
                        redstoneSignal)
                .withStyle(ChatFormatting.AQUA));
        serverLevel.playSound(null, pos, ModSounds.BIO_SCANNER_PING.get(), SoundSource.PLAYERS, 0.7F, 1.45F);
    }

    private static void inspectUpdraftVent(ServerLevel serverLevel, BlockPos pos, Player player) {
        PurificationZoneTracker tracker = PurificationZoneTracker.get(serverLevel);
        boolean purified = tracker.isProtected(pos);
        HiveMindSavedData hive = HiveMindSavedData.get(serverLevel);
        var tier = com.alex.mycelialmind.hive.HiveProgressionTier.resolveEffectiveTier(
                hive.getThreatLevel(), hive.getHighestTierReached());
        int height = com.alex.mycelialmind.world.SinkholeEcosystemEngine.computeUpdraftHeight(tier, purified);
        boolean rootNodeAlive = tracker.findNearestEnemyNode(pos, 28) != null;
        boolean sealed = com.alex.mycelialmind.world.SinkholeEcosystemEngine.isBreachSealed(rootNodeAlive, purified);
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_updraft_inspect",
                        Component.translatable(
                                purified ? "status.mycelialmind.protected" : "status.mycelialmind.exposed"),
                        height,
                        Component.translatable(
                                sealed
                                        ? "jade.mycelialmind.spore_updraft_vent_inactive"
                                        : "jade.mycelialmind.spore_updraft_vent_active"))
                .withStyle(purified ? ChatFormatting.AQUA : ChatFormatting.LIGHT_PURPLE));
        serverLevel.playSound(null, pos, ModSounds.BIO_SCANNER_PING.get(), SoundSource.PLAYERS, 0.7F, 1.35F);
    }

    private static void inspectRootSapMoss(
            ServerLevel serverLevel, BlockPos pos, Player player, BlockState clickedState) {
        boolean ready = clickedState.hasProperty(com.alex.mycelialmind.block.RootSapMossBlock.SAP_READY)
                && clickedState.getValue(com.alex.mycelialmind.block.RootSapMossBlock.SAP_READY);
        int signal = clickedState.getAnalogOutputSignal(serverLevel, pos);
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_sap_moss_inspect",
                        Component.translatable(
                                ready
                                        ? "jade.mycelialmind.root_sap_moss_ready"
                                        : "jade.mycelialmind.root_sap_moss_depleted"),
                        signal)
                .withStyle(ready ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
        serverLevel.playSound(null, pos, ModSounds.BIO_SCANNER_PING.get(), SoundSource.PLAYERS, 0.7F, 1.4F);
    }

    @org.jetbrains.annotations.Nullable
    private static String resolveSimpleBlockInfoKey(BlockState clickedState) {
        if (clickedState.is(ModBlocks.HIVE_ALTAR.get())) {
            return "jade.mycelialmind.hive_altar";
        }
        if (clickedState.is(ModBlocks.MATRIARCH_ALTAR.get())) {
            return "jade.mycelialmind.matriarch_altar";
        }
        if (clickedState.is(ModBlocks.MYCELIAL_RIFT.get())) {
            return "jade.mycelialmind.mycelial_rift";
        }
        if (clickedState.is(ModBlocks.SPORE_VENT.get())) {
            return "jade.mycelialmind.spore_vent";
        }
        if (clickedState.is(ModBlocks.SPORE_BULB.get())) {
            return "jade.mycelialmind.spore_bulb";
        }
        if (clickedState.is(ModBlocks.ROOT_CAP_SHELF.get())) {
            return "jade.mycelialmind.root_cap_shelf";
        }
        return null;
    }

    @Override
    public InteractionResult interactLivingEntity(
            ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!player.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
            PlayerDiscoveryData.unlockMilestone(serverPlayer, ProgressionGoalEngine.MILESTONE_BIO_SCANNER);
        }
        if (target instanceof MycelialMob mob) {
            if (player.level() instanceof ServerLevel serverLevel) {
                inspectMycelialMob(serverLevel, player, mob);
            }
            return InteractionResult.sidedSuccess(player.level().isClientSide());
        }
        if (target instanceof MycelialChimeraEntity chimera) {
            if (player.level() instanceof ServerLevel serverLevel) {
                inspectChimera(serverLevel, player, chimera);
            }
            return InteractionResult.sidedSuccess(player.level().isClientSide());
        }
        return interactFriendlyOrDroneEntity(player, target);
    }

    private static InteractionResult interactFriendlyOrDroneEntity(Player player, LivingEntity target) {
        if (target instanceof PurifierDroneEntity drone) {
            if (player.level() instanceof ServerLevel serverLevel) {
                inspectPurifierDrone(serverLevel, player, drone);
            }
            return InteractionResult.sidedSuccess(player.level().isClientSide());
        }
        if (target instanceof ColonySymbiontEntity symbiont) {
            if (player.level() instanceof ServerLevel serverLevel) {
                inspectColonySymbiont(serverLevel, player, symbiont);
            }
            return InteractionResult.sidedSuccess(player.level().isClientSide());
        }
        if (target instanceof SporeGliderEntity glider) {
            if (player.level() instanceof ServerLevel serverLevel) {
                inspectSporeGlider(serverLevel, player, glider);
            }
            return InteractionResult.sidedSuccess(player.level().isClientSide());
        }
        return InteractionResult.PASS;
    }

    private static void inspectMycelialMob(ServerLevel serverLevel, Player player, MycelialMob mob) {
        if (mob instanceof SynapticMimicEntity mimic) {
            inspectSynapticMimic(serverLevel, player, mimic);
        }
        Component tactical = formatMobTacticalStatus(mob);
        Component quorum = formatQuorumStatus(serverLevel, mob);
        boolean omitUnlinkedCommand =
                quorum != null && tactical.equals(Component.translatable("hud.mycelialmind.squad_unlinked"));
        player.sendSystemMessage(Component.translatable(
                        omitUnlinkedCommand
                                ? "message.mycelialmind.scanner_mob_inspect_quorum"
                                : "message.mycelialmind.scanner_mob_inspect",
                        mob.getDisplayName(),
                        MycelialText.rank(mob.getEvolutionRank()),
                        MycelialText.strain(mob.getHiveStrain()),
                        String.format("%.0f/%.0f", mob.getHealth(), mob.getMaxHealth()),
                        tactical)
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        if (quorum != null) {
            player.sendSystemMessage(quorum.copy().withStyle(ChatFormatting.AQUA));
        }
        if (mob.getThreatTable().size() > 0 || mob.getEpisodicMemory().size() > 0) {
            player.sendSystemMessage(Component.translatable(
                            "status.mycelialmind.mob_cognition",
                            mob.getThreatTable().size(),
                            mob.getEpisodicMemory().size())
                    .withStyle(ChatFormatting.AQUA));
        }
        sendBrainTelemetryIfPresent(player, serverLevel, mob);
        HiveMindSavedData hive = HiveMindSavedData.get(serverLevel);
        StimulusType dominantStimulus = findDominantStimulus(hive);
        double dominantScore = dominantStimulus != null ? hive.getStimulusScore(dominantStimulus) : 0.0D;
        boolean witnessedDeflection = player instanceof ServerPlayer sp
                && sp.getData(ModAttachments.DISCOVERY)
                        .hasResearchBit(ProgressionGoalEngine.RESEARCH_BIT_DEFLECTION_WITNESSED);
        ProgressionGoalEngine.CreatureObservation observation = ProgressionGoalEngine.resolveCreatureObservation(
                mob.hasTrait(AdaptationTrait.PROJECTILE_DEFLECT),
                hive.hasTrait(AdaptationTrait.PROJECTILE_DEFLECT),
                witnessedDeflection,
                hive.getStimulusScore(StimulusType.PROJECTILE),
                dominantStimulus,
                dominantScore,
                MycelialConfig.TRAIT_ACTIVATION_THRESHOLD.get());
        sendObservationMessage(player, observation, dominantStimulus);
        if (player instanceof ServerPlayer serverPlayer) {
            recordMycelialMobDiscovery(serverLevel, serverPlayer, mob, observation);
        }
        serverLevel.playSound(
                null, mob.blockPosition(), ModSounds.BIO_SCANNER_PING.get(), SoundSource.PLAYERS, 0.7F, 1.5F);
    }

    private static void inspectSynapticMimic(ServerLevel serverLevel, Player player, SynapticMimicEntity mimic) {
        if (!mimic.isUnmasked()) {
            mimic.unmaskWithSynapticShock(serverLevel, player);
        }
        Component mutagenComp = mimic.getParasitizedMutagen() != null
                ? MycelialText.mutagen(mimic.getParasitizedMutagen())
                : Component.translatable("message.mycelialmind.none");
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_mimic_inspect",
                        Component.translatable(mimic.getMimicPersona().translationKey()),
                        Component.translatable(mimic.getMimicStance().translationKey()),
                        mutagenComp)
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    @org.jetbrains.annotations.Nullable
    private static StimulusType findDominantStimulus(HiveMindSavedData hive) {
        StimulusType dominantStimulus = null;
        double dominantScore = 0.0D;
        for (Map.Entry<StimulusType, Double> entry : hive.getStimulusScores().entrySet()) {
            if (entry.getValue() > dominantScore) {
                dominantScore = entry.getValue();
                dominantStimulus = entry.getKey();
            }
        }
        return dominantStimulus;
    }

    private static void recordMycelialMobDiscovery(
            ServerLevel serverLevel,
            ServerPlayer serverPlayer,
            MycelialMob mob,
            ProgressionGoalEngine.CreatureObservation observation) {
        PlayerDiscoveryData discovery = serverPlayer.getData(ModAttachments.DISCOVERY);
        discovery.recordSpecies(mob.getType());
        discovery.recordStrain(mob.getHiveStrain());
        for (AdaptationTrait trait : mob.getTraits()) {
            discovery.recordTrait(trait);
            com.alex.mycelialmind.hive.HiveCampaignProgressData.get(serverLevel)
                    .record(com.alex.mycelialmind.hive.HiveCampaignProgressData.Evidence.ADAPTATION_SCANNED);
        }
        discovery.recordCreatureObservation(
                observation, serverLevel.dimension().location().toString());
        if (mob.isPrimordialVariant()) {
            discovery.incrementRareVariantsFound();
            PlayerDiscoveryData.unlockSecret(serverPlayer, ProgressionGoalEngine.SECRET_PRIMORDIAL_SPECIMEN);
            serverPlayer.sendSystemMessage(Component.translatable("message.mycelialmind.scanner_primordial_detected")
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        }
        DiscoverySyncPayload.syncToPlayer(serverPlayer);
        com.alex.mycelialmind.network.ModNetworking.sendToPlayerIfReady(
                serverPlayer, () -> HiveSyncPayload.forPlayer(serverLevel, serverPlayer));
    }

    private static void inspectChimera(ServerLevel serverLevel, Player player, MycelialChimeraEntity chimera) {
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_chimera_inspect",
                        String.format("%.0f/%.0f", chimera.getHealth(), chimera.getMaxHealth()),
                        MycelialText.rank(chimera.getEvolutionRank()),
                        MycelialText.chimeraMode(chimera.getCommandMode()),
                        MycelialText.trait(chimera.getChassisGene()),
                        MycelialText.trait(chimera.getMutationGene()))
                .withStyle(ChatFormatting.GREEN));
        if (player instanceof ServerPlayer serverPlayer) {
            PlayerDiscoveryData discovery = serverPlayer.getData(ModAttachments.DISCOVERY);
            discovery.recordSpecies(chimera.getType());
            discovery.recordTrait(chimera.getChassisGene());
            discovery.recordTrait(chimera.getMutationGene());
            DiscoverySyncPayload.syncToPlayer(serverPlayer);
        }
        sendBrainTelemetryIfPresent(player, serverLevel, chimera);
        serverLevel.playSound(
                null, chimera.blockPosition(), ModSounds.BIO_SCANNER_PING.get(), SoundSource.PLAYERS, 0.7F, 1.5F);
    }

    private static void inspectPurifierDrone(ServerLevel serverLevel, Player player, PurifierDroneEntity drone) {
        Component mode = MycelialText.chimeraMode(
                drone.isPatrolMode()
                        ? MycelialChimeraEntity.CommandMode.PATROL
                        : MycelialChimeraEntity.CommandMode.FOLLOW);
        Component status = drone.isJammed()
                ? Component.translatable(
                        "status.mycelialmind.jammed", Math.max(1, (int) Math.ceil(drone.getJammedTicks() / 20.0)))
                : Component.translatable("status.mycelialmind.operational");
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_drone_inspect",
                        String.format("%.0f/%.0f", drone.getHealth(), drone.getMaxHealth()),
                        mode,
                        status)
                .withStyle(drone.isJammed() ? ChatFormatting.YELLOW : ChatFormatting.AQUA));
        sendBrainTelemetryIfPresent(player, serverLevel, drone);
        if (player instanceof ServerPlayer serverPlayer) {
            PlayerDiscoveryData discovery = serverPlayer.getData(ModAttachments.DISCOVERY);
            discovery.recordSpecies(drone.getType());
            DiscoverySyncPayload.syncToPlayer(serverPlayer);
        }
        serverLevel.playSound(
                null, drone.blockPosition(), ModSounds.BIO_SCANNER_PING.get(), SoundSource.PLAYERS, 0.7F, 1.6F);
    }

    private static void inspectColonySymbiont(ServerLevel serverLevel, Player player, ColonySymbiontEntity symbiont) {
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_symbiont_inspect",
                        String.format("%.0f/%.0f", symbiont.getHealth(), symbiont.getMaxHealth()),
                        Component.translatable(symbiont.getCaste().nameKey()),
                        Component.translatable(symbiont.getRank().nameKey()),
                        Math.round(symbiont.getMorale()))
                .withStyle(ChatFormatting.AQUA));
        sendBrainTelemetryIfPresent(player, serverLevel, symbiont);
        reportSymbiontDialectRole(serverLevel, player, symbiont);
        if (player instanceof ServerPlayer serverPlayer) {
            PlayerDiscoveryData discovery = serverPlayer.getData(ModAttachments.DISCOVERY);
            discovery.recordSpecies(symbiont.getType());
            DiscoverySyncPayload.syncToPlayer(serverPlayer);
        }
        serverLevel.playSound(
                null, symbiont.blockPosition(), ModSounds.BIO_SCANNER_PING.get(), SoundSource.PLAYERS, 0.7F, 1.55F);
    }

    private static void reportSymbiontDialectRole(
            ServerLevel serverLevel, Player player, ColonySymbiontEntity symbiont) {
        SovereignColonyData colony = symbiont.getColonyData(serverLevel);
        var lesson = colony != null ? colony.getDialectLesson() : null;
        if (lesson == null
                || (!symbiont.getUUID().equals(lesson.teacher())
                        && !symbiont.getUUID().equals(lesson.apprentice()))) {
            return;
        }
        String roleKey = symbiont.getUUID().equals(lesson.teacher())
                ? "message.mycelialmind.scanner_symbiont_dialect_teacher"
                : "message.mycelialmind.scanner_symbiont_dialect_apprentice";
        String stageKey = "gui.mycelialmind.colony.dialect."
                + switch (lesson.stage()) {
                    case TRAVELLING -> "travelling";
                    case OBSERVING -> "observing";
                    case RETURNING -> "returning";
                };
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_symbiont_dialect_role",
                        Component.translatable(roleKey),
                        Component.translatable(lesson.meaning().translationKey()),
                        (lesson.call() / 3) + 1,
                        (lesson.call() % 3) + 1,
                        Component.translatable(stageKey))
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    private static void inspectSporeGlider(ServerLevel serverLevel, Player player, SporeGliderEntity glider) {
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_glider_inspect",
                        String.format("%.0f/%.0f", glider.getHealth(), glider.getMaxHealth()))
                .withStyle(ChatFormatting.AQUA));
        sendBrainTelemetryIfPresent(player, serverLevel, glider);
        serverLevel.playSound(
                null, glider.blockPosition(), ModSounds.BIO_SCANNER_PING.get(), SoundSource.PLAYERS, 0.7F, 1.7F);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            PlayerDiscoveryData.unlockMilestone(serverPlayer, ProgressionGoalEngine.MILESTONE_BIO_SCANNER);
        }
        if (!player.isShiftKeyDown()) {
            if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
                com.alex.mycelialmind.network.ModNetworking.sendToPlayerIfReady(
                        serverPlayer, () -> HiveSyncPayload.forPlayer(serverLevel, serverPlayer));
                PostMatriarchExpeditionSyncPayload.syncToPlayer(serverPlayer);
            } else if (level.isClientSide()) {
                ClientCodexOpener.openBioCodex();
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        if (level instanceof ServerLevel serverLevel) {
            if (player.getCooldowns().isOnCooldown(this)) {
                return InteractionResultHolder.fail(stack);
            }
            executeThermalPulseScan(serverLevel, player);
            player.getCooldowns().addCooldown(this, DimensionalHomeostasisEngine.THERMAL_PULSE_COOLDOWN_TICKS);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    private static void executeThermalPulseScan(ServerLevel serverLevel, Player player) {
        activateThermalPulse(serverLevel, player);
        HiveMindSavedData hive = HiveMindSavedData.get(serverLevel);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(serverLevel);
        if (player instanceof ServerPlayer serverPlayer) {
            com.alex.mycelialmind.network.ModNetworking.sendToPlayerIfReady(
                    serverPlayer, () -> HiveSyncPayload.forPlayer(serverLevel, serverPlayer));
        }
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_summary",
                        String.format("%.1f", hive.getThreatLevel()),
                        Component.translatable(
                                tracker.isProtected(player.blockPosition())
                                        ? "message.mycelialmind.yes"
                                        : "message.mycelialmind.no"),
                        formatActiveTraitsComponent(hive))
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        reportChunkAndColonyTelemetry(serverLevel, player, hive);
        reportNearestTargetGuidance(serverLevel, player, tracker, hive);
    }

    private static Component formatActiveTraitsComponent(HiveMindSavedData hive) {
        if (hive.getActiveTraits().isEmpty()) {
            return Component.translatable("message.mycelialmind.none");
        }
        var combined = Component.empty();
        boolean first = true;
        for (AdaptationTrait t : hive.getActiveTraits()) {
            if (!first) {
                combined.append(", ");
            }
            combined.append(MycelialText.trait(t));
            first = false;
        }
        return combined;
    }

    private static void reportChunkAndColonyTelemetry(ServerLevel serverLevel, Player player, HiveMindSavedData hive) {
        if (DimensionalHomeostasisDirector.isHomeostasisDimension(serverLevel)) {
            var homeoData = DimensionalHomeostasisSavedData.get(serverLevel);
            ChunkPos cp = new ChunkPos(player.blockPosition());
            double stress = homeoData.getEffectiveNeighborhoodStress(cp);
            int sens = homeoData.getEffectiveNeighborhoodSensitization(cp);
            var stage = DimensionalHomeostasisEngine.stageForStress(stress);
            player.sendSystemMessage(Component.translatable(
                            "message.mycelialmind.scanner_homeostasis_status",
                            String.format("%.0f", stress),
                            MycelialText.homeostasisStage(stage),
                            sens)
                    .withStyle(ChatFormatting.AQUA));
        }
        var epigenetics = com.alex.mycelialmind.world.ChunkEpigeneticsData.get(serverLevel, player.blockPosition());
        epigenetics.applyPassiveDecay(serverLevel.getGameTime());
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_chunk_epigenetics",
                        String.format("%.0f", epigenetics.getSporeSaturation()),
                        String.format("%.0f", epigenetics.getPurificationTrauma()),
                        String.format("%.2f", epigenetics.computeSpreadMultiplier()))
                .withStyle(ChatFormatting.GREEN));
        reportStructureAssimilationTelemetry(serverLevel, player, epigenetics);
        reportColonyResonanceTelemetry(serverLevel, player, epigenetics);
        reportEndgameEpigeneticsTelemetry(serverLevel, player, epigenetics);
        var accent = hive.getArchitecturalAccent();
        String accentBlock = accent.hasCustomAccent() ? accent.primaryBlockId() : "default";
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_hyphal_architecture_summary",
                        String.format("%.1f", hive.getHyphalDensityAt(player.blockPosition())),
                        accentBlock,
                        accent.proportion().id(),
                        String.format("%.1f", accent.typicalRoomSpan()),
                        String.format("%.0f", accent.lightDensity() * 100.0),
                        hive.getBlindSpotSites().size())
                .withStyle(ChatFormatting.DARK_AQUA));
        if (hive.isDeceptionActive(serverLevel.getGameTime())) {
            player.sendSystemMessage(Component.translatable("message.mycelialmind.scanner_hyphal_deception_active")
                    .withStyle(ChatFormatting.GOLD));
        }
    }

    private static void reportStructureAssimilationTelemetry(
            ServerLevel serverLevel, Player player, com.alex.mycelialmind.world.ChunkEpigeneticsData epigenetics) {
        var archetype = epigenetics.getAssimilatedArchetype();
        long now = serverLevel.getGameTime();
        if (epigenetics.isAssimilationCauterized(now)) {
            long remSeconds = Math.max(1L, (epigenetics.getAssimilationCauterizedUntilTick() - now) / 20L);
            player.sendSystemMessage(Component.translatable(
                            "message.mycelialmind.scanner_structure_cauterized",
                            Component.translatable("mycelialmind.structure_archetype." + archetype.id()),
                            remSeconds)
                    .withStyle(ChatFormatting.AQUA));
            return;
        }
        if (archetype != com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.NONE) {
            var stage = com.alex.mycelialmind.hive.StructureAssimilationEngine.stageForProgress(
                    epigenetics.getAssimilationProgress());
            player.sendSystemMessage(Component.translatable(
                            "message.mycelialmind.scanner_structure_assimilation",
                            Component.translatable("mycelialmind.structure_archetype." + archetype.id()),
                            Component.translatable("mycelialmind.assimilation_stage." + stage.id()),
                            Math.round(epigenetics.getAssimilationProgress()))
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    private static void reportColonyResonanceTelemetry(
            ServerLevel serverLevel, Player player, com.alex.mycelialmind.world.ChunkEpigeneticsData epigenetics) {
        var colony = com.alex.mycelialmind.colony.SovereignColonySavedData.get(serverLevel)
                .findContainingColony(player.blockPosition());
        if (colony == null
                || !com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity.isColonyActive(
                        serverLevel, colony.getNexusPos())) {
            return;
        }
        long now = serverLevel.getGameTime();
        int cautionSecs = com.alex.mycelialmind.colony.ColonySymbioticResonance.getCautionRemainingSeconds(
                serverLevel, colony, now);
        int echoSecs = com.alex.mycelialmind.colony.ColonySymbioticResonance.getTacticalEchoRemainingSeconds(
                serverLevel, colony, now);
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_neuro_epigenetic_circuit",
                        Component.translatable("mycelialmind.epigenetic_state." + epigenetics.getEpigeneticStateId()),
                        cautionSecs > 0 ? ("Caution " + cautionSecs + "s") : "Resonance",
                        echoSecs > 0 ? (echoSecs + "s") : "Inactive")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    private static void reportEndgameEpigeneticsTelemetry(
            ServerLevel serverLevel, Player player, com.alex.mycelialmind.world.ChunkEpigeneticsData epigenetics) {
        var cycles = com.alex.mycelialmind.hive.HiveCycleSavedData.get(serverLevel);
        if (!DimensionalHomeostasisDirector.isHomeostasisDimension(serverLevel) && !cycles.isCycleActive()) {
            return;
        }
        double pressureMult =
                com.alex.mycelialmind.hive.HiveCycleDirector.getActiveEpigeneticSporePressureMultiplier(serverLevel);
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.scanner_endgame_epigenetics",
                        cycles.isCycleActive() ? ("Cycle " + cycles.getActiveCycleNumber()) : "Inactive",
                        String.format("%.2f", pressureMult),
                        Component.translatable("mycelialmind.epigenetic_state." + epigenetics.getEpigeneticStateId()))
                .withStyle(ChatFormatting.AQUA));
    }

    private static void reportNearestTargetGuidance(
            ServerLevel serverLevel, Player player, PurificationZoneTracker tracker, HiveMindSavedData hive) {
        BlockPos nearestNode = tracker.findNearestNode(player.blockPosition());
        if (nearestNode != null) {
            int dist = (int) Math.sqrt(nearestNode.distSqr(player.blockPosition()));
            player.sendSystemMessage(Component.translatable(
                            "message.mycelialmind.scanner_nearest_node",
                            dist,
                            nearestNode.getX(),
                            nearestNode.getY(),
                            nearestNode.getZ())
                    .withStyle(ChatFormatting.AQUA));
            if (player instanceof ServerPlayer serverPlayer
                    && tracker.findNearestEnemyNode(player.blockPosition()) != null) {
                PlayerDiscoveryData discovery = serverPlayer.getData(ModAttachments.DISCOVERY);
                discovery.recordNodeThreatBaseline(
                        hive.getThreatLevel(),
                        serverLevel.dimension().location().toString());
                DiscoverySyncPayload.syncToPlayer(serverPlayer);
            }
            return;
        }
        BlockPos sanctum = serverLevel.findNearestMapStructure(SANCTUM_TAG, player.blockPosition(), 100, false);
        if (sanctum != null) {
            int dist = (int) Math.sqrt(sanctum.distSqr(player.blockPosition()));
            player.sendSystemMessage(Component.translatable(
                            "message.mycelialmind.scanner_nearest_sanctum", dist, sanctum.getX(), sanctum.getZ())
                    .withStyle(ChatFormatting.AQUA));
        } else {
            player.sendSystemMessage(Component.translatable("message.mycelialmind.scanner_no_targets")
                    .withStyle(ChatFormatting.GREEN));
        }
    }

    public static void activateThermalPulse(ServerLevel level, Player player) {
        player.addEffect(new MobEffectInstance(
                ModEffects.SYNAPTIC_VISION,
                DimensionalHomeostasisEngine.THERMAL_PULSE_DURATION_TICKS,
                0,
                false,
                false,
                true));
        level.playSound(
                null,
                player.blockPosition(),
                ModSounds.BIO_SCANNER_THERMAL_PULSE.get(),
                SoundSource.PLAYERS,
                0.9F,
                1.0F);
        MycelialParticles.thermalPulse(level, player);
        player.displayClientMessage(
                Component.translatable(
                                "message.mycelialmind.thermal_pulse_activated",
                                DimensionalHomeostasisEngine.THERMAL_PULSE_DURATION_TICKS / 20)
                        .withStyle(ChatFormatting.AQUA),
                true);

        BlockPos origin = player.blockPosition();
        for (SynapticMimicEntity mimic : level.getEntitiesOfClass(
                SynapticMimicEntity.class,
                new net.minecraft.world.phys.AABB(origin).inflate(16.0D),
                m -> m.isAlive() && !m.isUnmasked())) {
            mimic.unmaskWithSynapticShock(level, player);
        }
        if (level.dimension().equals(com.alex.mycelialmind.world.ModDimensions.DEEP_MYCELIUM_LEVEL)) {
            var expedition = com.alex.mycelialmind.hive.PostMatriarchExpeditionData.get(level);
            BlockPos garden = expedition.getActivePos();
            if (garden != null
                    && expedition.getActiveOutcome()
                            == com.alex.mycelialmind.hive.PostMatriarchExpeditionData.Outcome.GARDEN
                    && level.isLoaded(garden)
                    && level.getBlockState(garden).is(ModBlocks.SYMBIOTIC_NODE.get())
                    && garden.distSqr(origin) <= 48 * 48) {
                player.sendSystemMessage(Component.translatable("message.mycelialmind.expedition_flora_vision")
                        .withStyle(ChatFormatting.GREEN));
            }
        }
        BlockPos vaultChest = findNearbySealedVaultChest(level, origin, 16, 12);
        if (vaultChest != null) {
            int dist = (int) Math.round(Math.sqrt(vaultChest.distSqr(origin)));
            player.sendSystemMessage(Component.translatable(
                            "message.mycelialmind.scanner_hidden_vault_detected",
                            dist,
                            vaultChest.getX(),
                            vaultChest.getY(),
                            vaultChest.getZ())
                    .withStyle(ChatFormatting.GOLD));
            if (player instanceof ServerPlayer serverPlayer) {
                PlayerDiscoveryData.unlockSecret(serverPlayer, ProgressionGoalEngine.SECRET_SEALED_BIO_VAULT);
            }
        }
    }

    public static boolean isSealedVaultChest(net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        if (!level.getBlockState(pos).is(Blocks.CHEST)) {
            return false;
        }
        int vaultWalls = 0;
        BlockPos.MutableBlockPos adjPos = new BlockPos.MutableBlockPos();
        for (Direction dir : MycelialDirections.ALL) {
            adjPos.setWithOffset(pos, dir);
            BlockState adj = level.getBlockState(adjPos);
            if (adj.is(ModBlocks.MYCELIAL_ARCH_BRICK.get()) || adj.is(ModBlocks.LUMINESCENT_AMBER_VEIN.get())) {
                vaultWalls++;
            }
        }
        return vaultWalls >= 2;
    }

    private static BlockPos findNearbySealedVaultChest(
            ServerLevel level, BlockPos origin, int horizRadius, int vertRadius) {
        BlockPos best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(
                origin.offset(-horizRadius, -vertRadius, -horizRadius),
                origin.offset(horizRadius, vertRadius, horizRadius))) {
            if (isSealedVaultChest(level, p)) {
                double dSq = p.distSqr(origin);
                if (dSq < bestDistSq) {
                    bestDistSq = dSq;
                    best = p.immutable();
                }
            }
        }
        return best;
    }

    private static void sendObservationMessage(
            Player player, ProgressionGoalEngine.CreatureObservation observation, StimulusType dominantStimulus) {
        switch (observation) {
            case CONFIRMED_PROJECTILE_ADAPTATION -> player.sendSystemMessage(
                    Component.translatable(observation.translationKey()).withStyle(ChatFormatting.GOLD));
            case LEARNING_PROJECTILE -> player.sendSystemMessage(
                    Component.translatable(observation.translationKey()).withStyle(ChatFormatting.YELLOW));
            case INSUFFICIENT_EVIDENCE -> player.sendSystemMessage(
                    Component.translatable(observation.translationKey()).withStyle(ChatFormatting.GRAY));
            case OTHER_DOMINANT_RESPONSE -> player.sendSystemMessage(Component.translatable(
                            observation.translationKey(),
                            MycelialText.stimulus(dominantStimulus != null ? dominantStimulus : StimulusType.MELEE))
                    .withStyle(ChatFormatting.AQUA));
            case NONE -> {}
        }
    }

    @org.jetbrains.annotations.Nullable
    public static Component formatQuorumStatus(ServerLevel level, MycelialMob mob) {
        if (!HiveSquadBlackboard.hasSquadPeers(level, mob.getUUID())) return null;
        if (HiveSquadBlackboard.isMemberFractured(level, mob.getUUID(), level.getGameTime())) {
            return Component.translatable("message.mycelialmind.scanner_quorum_fractured");
        }
        return Component.translatable(
                HiveSquadBlackboard.isSquadAnchor(level, mob.getUUID())
                        ? "message.mycelialmind.scanner_quorum_anchor"
                        : "message.mycelialmind.scanner_quorum_member");
    }

    public static Component formatMobTacticalStatus(MycelialMob mob) {
        if (mob.isDesynced()) {
            return Component.translatable(
                    "hud.mycelialmind.squad_desynced", Math.max(1, (int) Math.ceil(mob.getDesyncTicks() / 20.0)));
        }
        if (mob.isFrenzyActive()) {
            return Component.translatable(
                    "hud.mycelialmind.squad_frenzy", Math.max(1, (int) Math.ceil(mob.getFrenzyTicks() / 20.0)));
        }
        if (mob.isPhalanxActive()) {
            return Component.translatable("hud.mycelialmind.squad_phalanx");
        }
        if (mob.getCommandRole() == SynapticCommandSystem.CommandRole.LEADER) {
            return Component.translatable("hud.mycelialmind.squad_leader");
        }
        if (mob.getCommandRole() == SynapticCommandSystem.CommandRole.LINKED) {
            return Component.translatable("hud.mycelialmind.squad_synced");
        }
        return Component.translatable("hud.mycelialmind.squad_unlinked");
    }

    private static void sendBrainTelemetryIfPresent(Player player, ServerLevel serverLevel, LivingEntity target) {
        if (target instanceof HiveBrainOwner<?> owner) {
            long gameTime = serverLevel.getGameTime();
            HiveBrainSnapshot snapshot = owner.captureBrainSnapshot(gameTime);
            if (snapshot != null) {
                String extra = "";
                HiveSquadBlackboard.SquadTacticalRole squadRole =
                        HiveSquadBlackboard.getAssignedRole(serverLevel, target.getUUID());
                if (squadRole != null) {
                    boolean fractured = HiveSquadBlackboard.isMemberFractured(serverLevel, target.getUUID(), gameTime);
                    var shared = HiveSquadBlackboard.readSharedTarget(serverLevel, target.getUUID(), gameTime);
                    extra += " | squad=" + squadRole.name()
                            + (fractured ? "[FRACTURED]" : "")
                            + (shared != null && shared.poisonedByDecoy() ? "[POISONED]" : "");
                }
                HiveBrain<?> rawBrain = owner.getHiveBrain();
                if (rawBrain != null) {
                    var queue = rawBrain.getBlackboard().get(HiveHtnPlanner.HTN_QUEUE_KEY);
                    var htnState = rawBrain.getHtnPlanState();
                    String rootLabel = htnState.getRootId().isEmpty() ? "-" : htnState.getRootId();
                    if ((queue != null && !queue.isEmpty())
                            || !htnState.getRootId().isEmpty()) {
                        extra += " | htn=" + rootLabel + ":" + HiveHtnPlanner.formatQueueCompact(queue);
                        if (!htnState.getActiveBarrierKey().isEmpty()) {
                            extra += " barrier="
                                    + HiveSquadBlackboard.describeBarrierStatus(
                                            serverLevel, target.getUUID(), htnState.getActiveBarrierKey(), gameTime);
                        }
                    }
                }
                player.sendSystemMessage(Component.translatable(
                                "message.mycelialmind.bio_scanner.hive_brain", snapshot.formatCompact() + extra)
                        .withStyle(ChatFormatting.DARK_AQUA));
            }
        }
    }

    @Override
    public java.util.Optional<net.minecraft.world.inventory.tooltip.TooltipComponent> getTooltipImage(ItemStack stack) {
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            return java.util.Optional.of(com.alex.mycelialmind.client.MycelialClientTooltips.createBioScannerTooltip());
        }
        return java.util.Optional.empty();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.mycelialmind.bio_scanner").withStyle(ChatFormatting.AQUA));
    }
}
