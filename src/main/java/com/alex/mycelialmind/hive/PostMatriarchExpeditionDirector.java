package com.alex.mycelialmind.hive;

import com.alex.mycelialmind.block.BioluminescentMycelialCapBlock;
import com.alex.mycelialmind.block.IncubatorNodeBlock;
import com.alex.mycelialmind.block.MycelialNodeBlock;
import com.alex.mycelialmind.block.ReclaimedBloomBlock;
import com.alex.mycelialmind.block.SentinelNodeBlock;
import com.alex.mycelialmind.block.SporeBulbBlock;
import com.alex.mycelialmind.block.SymbioticNodeBlock;
import com.alex.mycelialmind.block.entity.MonumentFocusBlockEntity;
import com.alex.mycelialmind.colony.ColonyOrder;
import com.alex.mycelialmind.colony.ColonySymbioticResonance;
import com.alex.mycelialmind.colony.SovereignColonyData;
import com.alex.mycelialmind.colony.SovereignColonySavedData;
import com.alex.mycelialmind.diplomacy.PlayerDiplomacyData;
import com.alex.mycelialmind.entity.MycelialChimeraEntity;
import com.alex.mycelialmind.entity.MycelialMob;
import com.alex.mycelialmind.network.JuiceCuePayload;
import com.alex.mycelialmind.network.PostMatriarchExpeditionSyncPayload;
import com.alex.mycelialmind.registry.ModAdvancements;
import com.alex.mycelialmind.registry.ModAttachments;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModEntities;
import com.alex.mycelialmind.registry.ModItems;
import com.alex.mycelialmind.registry.ModParticles;
import com.alex.mycelialmind.registry.ModSounds;
import com.alex.mycelialmind.util.MycelialText;
import com.alex.mycelialmind.world.ChunkEpigeneticsData;
import com.alex.mycelialmind.world.DimensionalHomeostasisSavedData;
import com.alex.mycelialmind.world.ModDimensions;
import com.alex.mycelialmind.world.PurificationZoneTracker;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Runs persistent recovery expeditions across deep_mycelium, overworld, the_nether, and the_end. */
public final class PostMatriarchExpeditionDirector {
    private static final int MAX_NODE_RANGE = 24;
    private static final int PYLON_RANGE = 20;
    private static final Map<ServerLevel, Map<BlockPos, Long>> LAST_DIALECT_SIEGE_DISRUPTION =
            Collections.synchronizedMap(new WeakHashMap<>());

    private PostMatriarchExpeditionDirector() {}

    public static List<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>> expeditionDimensions() {
        return List.of(
                ModDimensions.DEEP_MYCELIUM_LEVEL,
                net.minecraft.world.level.Level.OVERWORLD,
                net.minecraft.world.level.Level.NETHER,
                net.minecraft.world.level.Level.END);
    }

    public static boolean isExpeditionDimension(
            @javax.annotation.Nullable net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension) {
        return dimension != null && expeditionDimensions().contains(dimension);
    }

    public static PostMatriarchExpeditionRules.ExpeditionDimensionHazard hazardForDimension(
            @javax.annotation.Nullable net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension) {
        if (dimension == null) {
            return PostMatriarchExpeditionRules.ExpeditionDimensionHazard.CORE_HOMEOSTASIS;
        }
        var hazard = PostMatriarchExpeditionRules.ExpeditionDimensionHazard.fromDimensionId(
                dimension.location().toString());
        return hazard != null ? hazard : PostMatriarchExpeditionRules.ExpeditionDimensionHazard.CORE_HOMEOSTASIS;
    }

    public static ServerLevel resolveExpeditionLevel(ServerPlayer player) {
        if (player == null) {
            return null;
        }
        ServerLevel current = player.serverLevel();
        if (isExpeditionDimension(current.dimension())) {
            return current;
        }
        ServerLevel deep = player.server.getLevel(ModDimensions.DEEP_MYCELIUM_LEVEL);
        return deep != null ? deep : player.server.overworld();
    }

    public static boolean isExpeditionUnlocked(ServerLevel level) {
        if (level == null) {
            return false;
        }
        if (PostMatriarchExpeditionRules.isUnlocked(HiveMindSavedData.get(level))) {
            return true;
        }
        if (level.getServer() != null) {
            ServerLevel deep = level.getServer().getLevel(ModDimensions.DEEP_MYCELIUM_LEVEL);
            if (deep != null && PostMatriarchExpeditionRules.isUnlocked(HiveMindSavedData.get(deep))) {
                return true;
            }
        }
        return false;
    }

    public static int computeAnchoredDimensionMask(
            @javax.annotation.Nullable net.minecraft.server.MinecraftServer server) {
        if (server == null) {
            return 0;
        }
        int mask = 0;
        for (var dimKey : expeditionDimensions()) {
            ServerLevel lvl = server.getLevel(dimKey);
            if (lvl != null && PostMatriarchExpeditionData.get(lvl).hasStableAnchorEnclave()) {
                mask |= hazardForDimension(dimKey).anchorBit();
            }
        }
        return mask;
    }

    public static int countTotalStableSynapseEnclaves(
            @javax.annotation.Nullable net.minecraft.server.MinecraftServer server) {
        if (server == null) {
            return 0;
        }
        int total = 0;
        for (var dimKey : expeditionDimensions()) {
            ServerLevel lvl = server.getLevel(dimKey);
            if (lvl != null) {
                total += PostMatriarchExpeditionData.get(lvl).countStableSynapseEnclaves();
            }
        }
        return total;
    }

    public static boolean handleScannerUseOn(ServerPlayer player, ServerLevel level, BlockPos pos, boolean sneaking) {
        if (!isExpeditionDimension(level.dimension())) {
            return false;
        }
        PostMatriarchExpeditionData data = PostMatriarchExpeditionData.get(level);
        BlockState state = level.getBlockState(pos);
        if (!sneaking
                && data.hasActiveExpedition()
                && data.getActiveCounterMeasure()
                        == PostMatriarchExpeditionRules.ExpeditionCounterMeasure.OVERPRESSURE_VEIN
                && data.getActivePos() != null
                && pos.distSqr(data.getActivePos()) <= 64.0D
                && !(player instanceof FakePlayer)
                && level.getDifficulty() != Difficulty.PEACEFUL) {
            resolveOverpressureVein(player, level, data, data.getActivePos());
            return true;
        }
        if (state.is(ModBlocks.PURIFICATION_PYLON.get())) {
            BlockPos target = data.getActivePos();
            if (!sneaking
                    && data.hasActiveExpedition()
                    && data.getActiveCounterMeasure()
                            == PostMatriarchExpeditionRules.ExpeditionCounterMeasure.PYLON_SIPHON
                    && target != null
                    && target.distSqr(pos) <= (double) PYLON_RANGE * PYLON_RANGE
                    && isActivePylon(level, pos)) {
                if (level.getBlockEntity(pos) instanceof MonumentFocusBlockEntity mf) {
                    mf.setPurificationCharge(mf.getPurificationCharge() + 3);
                }
                resolveAndNotifyCounterMeasure(level, data, pos);
                sync(level);
                return true;
            }
            if (data.hasActiveExpedition()
                    && data.getActiveOutcome() == PostMatriarchExpeditionData.Outcome.ROUTE
                    && target != null
                    && target.distSqr(pos) <= (double) PYLON_RANGE * PYLON_RANGE) {
                if (!isActivePylon(level, pos)) {
                    player.displayClientMessage(
                            Component.translatable("message.mycelialmind.expedition_pylon_unavailable")
                                    .withStyle(ChatFormatting.YELLOW),
                            true);
                    return true;
                }
                if (!data.bindDefensePylon(pos)) {
                    player.displayClientMessage(
                            Component.translatable(
                                            "message.mycelialmind.expedition_clear_hostiles",
                                            data.getPulseAttackers().size())
                                    .withStyle(ChatFormatting.YELLOW),
                            true);
                    return true;
                }
                showAdaptationBriefing(player, HiveMindSavedData.get(level));
                beginRoutePulse(player, level, data, target);
                return true;
            }
        }
        if (isEnemyNode(state)) {
            return handleNodeScan(player, level, data, pos, sneaking);
        }
        if (data.hasActiveExpedition() && data.getActiveOutcome() == PostMatriarchExpeditionData.Outcome.GARDEN) {
            BlockPos activePos = data.getActivePos();
            if (pos.equals(activePos) && state.getBlock() instanceof SymbioticNodeBlock) {
                showGardenStatus(player, data, pos);
                return true;
            }
            if (isFloraFocus(state)) {
                return linkGardenFocus(player, level, data, pos);
            }
        }
        if (data.hasActiveExpedition()
                && pos.equals(data.getActivePos())
                && state.getBlock() instanceof SymbioticNodeBlock) {
            showGardenStatus(player, data, pos);
            return true;
        }
        return false;
    }

    private static boolean handleNodeScan(
            ServerPlayer player, ServerLevel level, PostMatriarchExpeditionData data, BlockPos pos, boolean sneaking) {
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        if (!isExpeditionUnlocked(level)) {
            if (sneaking) {
                player.displayClientMessage(
                        Component.translatable("message.mycelialmind.expedition_locked")
                                .withStyle(ChatFormatting.GRAY),
                        true);
                return true;
            }
            return false;
        }
        if (data.hasCompletedEnclave(pos)) {
            player.displayClientMessage(
                    Component.translatable("message.mycelialmind.expedition_already_recovered")
                            .withStyle(ChatFormatting.GREEN),
                    true);
            return true;
        }
        if (!data.hasActiveExpedition()) {
            if (!sneaking) {
                showAdaptationBriefing(player, hive);
                return false;
            }
            showAdaptationBriefing(player, hive);
            int palette = PostMatriarchExpeditionRules.paletteForStimuli(hive.getStimulusScores());
            data.start(pos, PostMatriarchExpeditionData.Outcome.ROUTE, palette, level.getGameTime());
            player.sendSystemMessage(Component.translatable(
                            "message.mycelialmind.expedition_started", pos.getX(), pos.getY(), pos.getZ())
                    .withStyle(ChatFormatting.GOLD));
            player.sendSystemMessage(Component.translatable("message.mycelialmind.expedition_choices")
                    .withStyle(ChatFormatting.AQUA));
            player.sendSystemMessage(Component.translatable("message.mycelialmind.expedition_toggle_hint")
                    .withStyle(ChatFormatting.GRAY));
            sync(level);
            return true;
        }

        if (!pos.equals(data.getActivePos())) {
            if (sneaking) {
                player.displayClientMessage(
                        Component.translatable("message.mycelialmind.expedition_one_active")
                                .withStyle(ChatFormatting.YELLOW),
                        true);
                return true;
            }
            showAdaptationBriefing(player, hive);
            return false;
        }
        showAdaptationBriefing(player, hive);
        if (sneaking) {
            PostMatriarchExpeditionData.Outcome next =
                    switch (data.getActiveOutcome()) {
                        case ROUTE -> PostMatriarchExpeditionData.Outcome.GARDEN;
                        case GARDEN -> PostMatriarchExpeditionData.Outcome.SYNAPSE;
                        default -> PostMatriarchExpeditionData.Outcome.ROUTE;
                    };
            if (data.switchOutcome(next)) {
                player.displayClientMessage(
                        Component.translatable(
                                        "message.mycelialmind.expedition_outcome_selected",
                                        Component.translatable(outcomeTranslationKey(next)))
                                .withStyle(ChatFormatting.GOLD),
                        true);
                if (next == PostMatriarchExpeditionData.Outcome.GARDEN) {
                    player.displayClientMessage(
                            Component.translatable("message.mycelialmind.expedition_graft_warning")
                                    .withStyle(ChatFormatting.YELLOW),
                            true);
                } else if (next == PostMatriarchExpeditionData.Outcome.SYNAPSE) {
                    player.displayClientMessage(
                            Component.translatable("message.mycelialmind.expedition_synapse_hint")
                                    .withStyle(ChatFormatting.AQUA),
                            true);
                }
                sync(level);
            } else {
                player.displayClientMessage(
                        Component.translatable("message.mycelialmind.expedition_outcome_locked")
                                .withStyle(ChatFormatting.YELLOW),
                        true);
            }
            return true;
        }
        if (data.getActiveOutcome() == PostMatriarchExpeditionData.Outcome.GARDEN) {
            player.displayClientMessage(
                    Component.translatable("message.mycelialmind.expedition_use_graft")
                            .withStyle(ChatFormatting.AQUA),
                    true);
            return true;
        }
        if (data.getActiveOutcome() == PostMatriarchExpeditionData.Outcome.SYNAPSE) {
            return handleSynapseScan(player, level, data, hive, pos);
        }
        player.displayClientMessage(
                Component.translatable("message.mycelialmind.expedition_route_needs_pylon", PYLON_RANGE)
                        .withStyle(ChatFormatting.YELLOW),
                true);
        return true;
    }

    public static boolean beforeNodeGrafted(ServerPlayer player, ServerLevel level, BlockPos pos) {
        if (!isExpeditionDimension(level.dimension())) {
            return true;
        }
        PostMatriarchExpeditionData data = PostMatriarchExpeditionData.get(level);
        if (!data.hasActiveExpedition() || !pos.equals(data.getActivePos())) {
            return true;
        }
        if (data.getActiveOutcome() == PostMatriarchExpeditionData.Outcome.ROUTE) {
            if (data.getPulsesCompleted() > 0 || !data.switchOutcome(PostMatriarchExpeditionData.Outcome.GARDEN)) {
                player.displayClientMessage(
                        Component.translatable("message.mycelialmind.expedition_outcome_locked")
                                .withStyle(ChatFormatting.RED),
                        true);
                return false;
            }
            player.displayClientMessage(
                    Component.translatable(
                                    "message.mycelialmind.expedition_outcome_selected",
                                    Component.translatable(
                                            outcomeTranslationKey(PostMatriarchExpeditionData.Outcome.GARDEN)))
                            .withStyle(ChatFormatting.GOLD),
                    true);
            player.displayClientMessage(
                    Component.translatable("message.mycelialmind.expedition_graft_confirm")
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            sync(level);
            return false;
        }
        sync(level);
        return true;
    }

    private static void showAdaptationBriefing(ServerPlayer player, HiveMindSavedData hive) {
        var active = Component.empty();
        for (AdaptationTrait trait : AdaptationTrait.values()) {
            if (hive.hasTrait(trait)) {
                if (!active.getSiblings().isEmpty()) active.append(", ");
                active.append(MycelialText.trait(trait));
            }
        }
        if (active.getSiblings().isEmpty()) active.append(Component.translatable("message.mycelialmind.none"));
        player.sendSystemMessage(Component.translatable("message.mycelialmind.expedition_active_traits", active)
                .withStyle(ChatFormatting.AQUA));
        if (hive.isSuppressed(player.serverLevel().getGameTime())) {
            player.sendSystemMessage(Component.translatable("message.mycelialmind.expedition_suppressed")
                    .withStyle(ChatFormatting.YELLOW));
        }
        StimulusType dominant = PostMatriarchExpeditionRules.dominantStimulus(hive.getStimulusScores());
        if (dominant == null) {
            player.sendSystemMessage(Component.translatable("message.mycelialmind.expedition_adaptation_none")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        AdaptationTrait trait = HiveMindSavedData.traitFor(dominant);
        if (hive.hasTrait(trait)) {
            Component advice = Component.translatable("message.mycelialmind.expedition_advice." + dominant.id());
            player.sendSystemMessage(Component.translatable(
                            "message.mycelialmind.expedition_adaptation_active", MycelialText.trait(trait), advice)
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        } else {
            player.sendSystemMessage(Component.translatable(
                            "message.mycelialmind.expedition_adaptation_learning", MycelialText.stimulus(dominant))
                    .withStyle(ChatFormatting.AQUA));
        }
    }

    private static void beginRoutePulse(
            ServerPlayer player, ServerLevel level, PostMatriarchExpeditionData data, BlockPos pos) {
        BlockPos pylon = data.getDefensePylon();
        boolean hasPylon = pylon != null && isActivePylon(level, pylon);
        if (!hasPylon) {
            player.displayClientMessage(
                    Component.translatable("message.mycelialmind.expedition_route_needs_pylon", PYLON_RANGE)
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return;
        }
        if (data.isPulseInProgress()) {
            player.displayClientMessage(
                    Component.translatable(
                                    "message.mycelialmind.expedition_clear_hostiles",
                                    data.getPulseAttackers().size())
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return;
        }
        long now = level.getGameTime();
        if (!PostMatriarchExpeditionRules.canStartNextRoutePulse(
                true, 0, data.getPulsesCompleted(), now, data.getLastPulseGameTime())) {
            long waitSeconds = Math.max(
                    1L,
                    (PostMatriarchExpeditionRules.ROUTE_PULSE_COOLDOWN_TICKS
                                    - (now - data.getLastPulseGameTime())
                                    + 19L)
                            / 20L);
            player.displayClientMessage(
                    Component.translatable("message.mycelialmind.expedition_pulse_wait", waitSeconds)
                            .withStyle(ChatFormatting.GRAY),
                    true);
            return;
        }
        int pulse = data.getPulsesCompleted() + 1;
        WaveSpawnResult wave = spawnPulseWave(level, pylon, pos, pulse);
        List<UUID> attackers = wave.attackers();
        if (attackers.isEmpty()) {
            String reason = !wave.foundSpace()
                    ? "message.mycelialmind.expedition_no_space"
                    : !wave.foundTarget()
                            ? "message.mycelialmind.expedition_no_target"
                            : "message.mycelialmind.expedition_spawn_failed";
            player.displayClientMessage(Component.translatable(reason).withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        if (!data.beginPulse(pylon, attackers, now)) {
            for (UUID id : attackers) {
                var entity = level.getEntity(id);
                if (entity != null) entity.discard();
            }
            return;
        }
        applyPulseEpigeneticEffects(player, level, pos, attackers, wave.cauterizedScar(), wave.hyperSaturated(), now);
        maybeTriggerAdaptiveCounterMeasure(player, level, data, HiveMindSavedData.get(level), pos, pulse - 1);
        level.sendParticles(
                ModParticles.SPORE_MOTE.get(),
                pos.getX() + 0.5,
                pos.getY() + 1.0,
                pos.getZ() + 0.5,
                24,
                0.9,
                0.8,
                0.9,
                0.03);
        level.playSound(
                null, pos, ModSounds.HIVE_THREAT_MILESTONE.get(), SoundSource.BLOCKS, 0.9F, 0.75F + pulse * 0.12F);
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.expedition_pulse_started",
                        pulse,
                        PostMatriarchExpeditionRules.REQUIRED_ROUTE_PULSES)
                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        sync(level);
    }

    private record WaveSpawnResult(
            List<UUID> attackers,
            boolean foundSpace,
            boolean foundTarget,
            boolean cauterizedScar,
            boolean hyperSaturated) {}

    private static WaveSpawnResult spawnPulseWave(ServerLevel level, BlockPos center, BlockPos enclavePos, int pulse) {
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        ChunkEpigeneticsData epigenetics = ChunkEpigeneticsData.get(level, enclavePos);
        epigenetics.applyPassiveDecay(level.getGameTime());
        boolean cauterizedScar = epigenetics.isCauterizedScar();
        boolean hyperSaturated = epigenetics.isHyperSaturated();
        boolean hyphalOverload = HiveCycleDirector.isHyphalOverloadActive(level);

        List<EntityType<? extends MycelialMob>> squad = new ArrayList<>(HiveSquadComposer.composeWaveSquad(
                hive,
                HiveBlackboard.getDoctrine(level),
                pulse * 25,
                level.random,
                HiveBlackboard.getPacingPhase(level),
                tracker.countSymbioticNodes(),
                hive.isFungalTideActive(level.getGameTime())));
        int extraAttackers = PostMatriarchExpeditionRules.computePulseExtraAttackers(
                HiveCycleDirector.getActiveExpeditionExtraAttackers(level)
                        + (PostMatriarchExpeditionData.get(level).getActiveDirective()
                                        == PostMatriarchExpeditionRules.ExpeditionDirective.EPIGENETIC_OVERDRIVE
                                ? 1
                                : 0),
                hyperSaturated,
                hyphalOverload);
        for (int i = 0; i < extraAttackers && !squad.isEmpty(); i++) {
            squad.add(squad.get(i % squad.size()));
        }
        List<UUID> attackers = new ArrayList<>();
        boolean foundSpace = false;
        boolean foundTarget = false;
        double rawPromotionChance = hive.getEffectivenessPressure()
                + HiveProgressionTier.fromThreat(hive.getThreatLevel()).wavePromotionBonus()
                + HiveCycleDirector.getActiveExpeditionEliteBonus(level);
        double promotionChance = PostMatriarchExpeditionRules.computePulsePromotionChance(
                rawPromotionChance, cauterizedScar, hyperSaturated);
        for (EntityType<? extends MycelialMob> type : squad) {
            MycelialMob mob = type.create(level);
            if (mob == null) continue;
            boolean spawned = false;
            boolean prepared = false;
            for (int attempt = 0; attempt < 40 && !spawned; attempt++) {
                int dx = level.random.nextIntBetweenInclusive(-10, 10);
                int dz = level.random.nextIntBetweenInclusive(-10, 10);
                if (dx * dx + dz * dz < 16) continue;
                for (int dy = 4; dy >= -4 && !spawned; dy--) {
                    BlockPos at = center.offset(dx, dy, dz);
                    if (!level.isLoaded(at)
                            || !level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP)) continue;
                    mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360.0F, 0.0F);
                    if (!level.noCollision(mob)) continue;
                    foundSpace = true;
                    if (!prepared) {
                        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
                        HiveWaveDirector.prepareWaveMob(mob, hive, level.random, promotionChance);
                        prepared = true;
                    }
                    ServerPlayer target = level.players().stream()
                            .filter(candidate -> candidate.distanceToSqr(
                                                    center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5)
                                            <= 32.0 * 32.0
                                    && mob.canAttack(candidate))
                            .min(java.util.Comparator.comparingDouble(mob::distanceToSqr))
                            .orElse(null);
                    if (target == null) break;
                    foundTarget = true;
                    mob.setPersistenceRequired();
                    mob.setTarget(target);
                    if (level.addFreshEntity(mob)) {
                        attackers.add(mob.getUUID());
                        spawned = true;
                    }
                }
            }
        }
        return new WaveSpawnResult(attackers, foundSpace, foundTarget, cauterizedScar, hyperSaturated);
    }

    private static void applyPulseEpigeneticEffects(
            ServerPlayer player,
            ServerLevel level,
            BlockPos enclavePos,
            List<UUID> attackers,
            boolean cauterizedScar,
            boolean hyperSaturated,
            long now) {
        if (cauterizedScar) {
            HiveMindSavedData hive = HiveMindSavedData.get(level);
            StimulusType dominant = PostMatriarchExpeditionRules.dominantStimulus(hive.getStimulusScores());
            StimulusType exposureStimulus = dominant != null ? dominant : StimulusType.MELEE;
            int cap = PostMatriarchExpeditionRules.computeEpigeneticCounterTargetCap(true);
            int exposed = 0;
            for (UUID attackerId : attackers) {
                if (exposed >= cap) {
                    break;
                }
                if (level.getEntity(attackerId) instanceof MycelialMob mob
                        && mob.applyCauterizationEchoExposure(exposureStimulus, now)) {
                    exposed++;
                }
            }
            if (exposed > 0) {
                ChunkEpigeneticsData.consumePurificationTrauma(
                        level, enclavePos, PostMatriarchExpeditionRules.EPIGENETIC_PULSE_TRAUMA_COST);
                level.sendParticles(
                        ModParticles.PURIFIER_CROSS.get(),
                        enclavePos.getX() + 0.5,
                        enclavePos.getY() + 1.0,
                        enclavePos.getZ() + 0.5,
                        14,
                        0.6,
                        0.5,
                        0.6,
                        0.03);
                player.sendSystemMessage(
                        Component.translatable("message.mycelialmind.expedition_epigenetic_counter_pulse", exposed)
                                .withStyle(ChatFormatting.AQUA));
            }
            return;
        }
        if (hyperSaturated) {
            float sporeDelta = (float) (4.0D * HiveCycleDirector.getActiveEpigeneticSporePressureMultiplier(level));
            ChunkEpigeneticsData.recordSporeActivity(level, enclavePos, sporeDelta);
            player.sendSystemMessage(Component.translatable("message.mycelialmind.expedition_epigenetic_overpressure")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    private static boolean linkGardenFocus(
            ServerPlayer player, ServerLevel level, PostMatriarchExpeditionData data, BlockPos focusPos) {
        BlockPos nodePos = data.getActivePos();
        if (focusPos.distSqr(nodePos) > (double) MAX_NODE_RANGE * MAX_NODE_RANGE) {
            player.displayClientMessage(
                    Component.translatable("message.mycelialmind.expedition_focus_too_far", MAX_NODE_RANGE)
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return true;
        }
        if (!(level.getBlockState(nodePos).getBlock() instanceof SymbioticNodeBlock)) {
            player.displayClientMessage(
                    Component.translatable("message.mycelialmind.expedition_use_graft")
                            .withStyle(ChatFormatting.AQUA),
                    true);
            return true;
        }
        BlockState bloom = ModBlocks.RECLAIMED_BLOOM
                .get()
                .defaultBlockState()
                .setValue(ReclaimedBloomBlock.PALETTE, data.getActivePalette());
        if (!bloom.canSurvive(level, focusPos)) {
            player.displayClientMessage(
                    Component.translatable("message.mycelialmind.expedition_focus_support")
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return true;
        }
        if (!level.setBlock(focusPos, bloom, 3) || !data.addFlora(focusPos)) {
            return true;
        }
        level.sendParticles(
                ModParticles.SPORE_MOTE.get(),
                focusPos.getX() + 0.5,
                focusPos.getY() + 0.5,
                focusPos.getZ() + 0.5,
                16,
                0.35,
                0.4,
                0.35,
                0.02);
        level.playSound(null, focusPos, ModSounds.BIO_SCANNER_PING.get(), SoundSource.BLOCKS, 0.75F, 1.4F);
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.expedition_focus_linked",
                        data.getLinkedFlora().size(),
                        PostMatriarchExpeditionRules.REQUIRED_GARDEN_FOCI)
                .withStyle(ChatFormatting.GREEN));
        double homeostasisCalm = applyGardenFocusEpigenetics(level, focusPos);
        if (homeostasisCalm > 0.0D) {
            player.sendSystemMessage(Component.translatable(
                            "message.mycelialmind.expedition_garden_epigenetic_calm",
                            String.format("%.1f", homeostasisCalm))
                    .withStyle(ChatFormatting.AQUA));
        }
        if (PostMatriarchExpeditionRules.gardenIsComplete(data.getLinkedFlora().size())) {
            resolveActiveCounterMeasureQuietly(level, data, focusPos);
            completeEnclave(level, data, false);
        } else {
            maybeTriggerAdaptiveCounterMeasure(
                    player,
                    level,
                    data,
                    HiveMindSavedData.get(level),
                    nodePos,
                    data.getLinkedFlora().size());
            sync(level);
        }
        return true;
    }

    /**
     * Metabolizes local chunk spore saturation when a Garden flora focus links, calming dimensional homeostasis
     * stress only when real spores were consumed (anti-cheese against zero-spore farming).
     */
    public static double applyGardenFocusEpigenetics(ServerLevel level, BlockPos focusPos) {
        if (level == null || focusPos == null) {
            return 0.0D;
        }
        float drained = ChunkEpigeneticsData.assimilateSporeSaturation(
                level, focusPos, PostMatriarchExpeditionRules.GARDEN_FOCUS_SPORE_DRAIN);
        double calm = PostMatriarchExpeditionRules.computeGardenHomeostasisRelief(drained);
        if (calm > 0.0D) {
            DimensionalHomeostasisSavedData.get(level).addStress(new ChunkPos(focusPos), -calm, level.getGameTime());
        }
        return calm;
    }

    private static void showGardenStatus(ServerPlayer player, PostMatriarchExpeditionData data, BlockPos pos) {
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.expedition_garden_status",
                        pos.getX(),
                        pos.getY(),
                        pos.getZ(),
                        data.getLinkedFlora().size(),
                        PostMatriarchExpeditionRules.REQUIRED_GARDEN_FOCI)
                .withStyle(ChatFormatting.AQUA));
        List<BlockPos> linked = data.getLinkedFlora();
        int needed = PostMatriarchExpeditionRules.REQUIRED_GARDEN_FOCI - linked.size();
        if (needed <= 0) return;
        ServerLevel level = player.serverLevel();
        int found = 0;
        BlockState bloom = ModBlocks.RECLAIMED_BLOOM.get().defaultBlockState();
        for (BlockPos candidate : BlockPos.betweenClosed(
                pos.offset(-MAX_NODE_RANGE, -MAX_NODE_RANGE, -MAX_NODE_RANGE),
                pos.offset(MAX_NODE_RANGE, MAX_NODE_RANGE, MAX_NODE_RANGE))) {
            if (pos.distSqr(candidate) <= MAX_NODE_RANGE * MAX_NODE_RANGE
                    && !level.isOutsideBuildHeight(candidate)
                    && level.isLoaded(candidate)
                    && isFloraFocus(level.getBlockState(candidate))
                    && !linked.contains(candidate)
                    && bloom.canSurvive(level, candidate)
                    && ++found >= needed) {
                return;
            }
        }
        player.sendSystemMessage(
                Component.translatable("message.mycelialmind.expedition_flora_shortfall", found, needed, MAX_NODE_RANGE)
                        .withStyle(ChatFormatting.YELLOW));
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !isExpeditionDimension(level.dimension())
                || level.getGameTime() % 20L != 0L) {
            return;
        }
        PostMatriarchExpeditionData data = PostMatriarchExpeditionData.get(level);
        if (!data.hasActiveExpedition() && data.getEnclaves().isEmpty() && !data.isSiegeActive()) {
            return;
        }
        if (level.getGameTime() % 60L == 0L && data.getActiveCorridorCount() > 0) {
            emitCorridorBioParticles(level, data);
        }
        if (level.getGameTime() % 600L == 0L && !data.getEnclaves().isEmpty()) {
            maintainEnclaveEcosystem(level, data);
        }
        evaluateActiveDirectiveConstraints(level, data);
        if (data.isSiegeActive()) {
            tickActiveEnclaveSiege(level, data);
        }
        if (level.getGameTime() % 100L == 0L
                && (data.hasActiveExpedition() || !data.getEnclaves().isEmpty())) {
            for (ServerPlayer player : level.players()) {
                PostMatriarchExpeditionSyncPayload.syncSummaryToPlayer(player);
            }
        }
        if (!data.hasActiveExpedition() || data.getActiveOutcome() != PostMatriarchExpeditionData.Outcome.ROUTE) {
            return;
        }
        BlockPos nodePos = data.getActivePos();
        if (!level.isLoaded(nodePos) || !isEnemyNode(level.getBlockState(nodePos))) return;
        boolean playerNearby = level.players().stream()
                .filter(player -> player.isAlive() && !player.isSpectator())
                .anyMatch(
                        player -> player.distanceToSqr(nodePos.getX() + 0.5, nodePos.getY() + 0.5, nodePos.getZ() + 0.5)
                                <= (double) MAX_NODE_RANGE * MAX_NODE_RANGE);
        boolean pausedChanged = data.setPulsePaused(data.isPulseInProgress() && !playerNearby);
        if (pausedChanged) {
            boolean pause = data.isPulsePaused();
            for (UUID attacker : data.getPulseAttackers()) {
                if (level.getEntity(attacker) instanceof MycelialMob mob) mob.setNoAi(pause);
            }
            Component notice = Component.translatable("message.mycelialmind.expedition_pulse_resumed")
                    .withStyle(ChatFormatting.YELLOW);
            for (ServerPlayer player : level.players()) {
                if (!pause
                        && player.distanceToSqr(nodePos.getX() + 0.5, nodePos.getY() + 0.5, nodePos.getZ() + 0.5)
                                <= (double) MAX_NODE_RANGE * MAX_NODE_RANGE) {
                    player.displayClientMessage(notice, true);
                }
            }
            sync(level);
        }
        BlockPos pylon = data.getDefensePylon();
        if (pylon == null) pylon = findActivePylon(level, nodePos);
        if (playerNearby
                && pylon != null
                && level.isLoaded(pylon)
                && !isActivePylon(level, pylon)
                && data.isPulseInProgress()) {
            onDefensePylonDisabled(level, pylon);
        }
        if (!playerNearby || pylon == null || !isActivePylon(level, pylon)) return;
        boolean resolvedEscort = false;
        for (UUID attacker : data.getPulseAttackers()) {
            if (level.getEntity(attacker) instanceof MycelialMob mob && mob.isAlliedEscortActive()) {
                resolvedEscort |= data.resolveAttacker(attacker);
            }
        }
        if (resolvedEscort) sync(level);
        if (data.isPulseInProgress() && data.getPulseAttackers().isEmpty()) {
            if (data.finishPulse(level.getGameTime())) {
                resolveActiveCounterMeasureQuietly(level, data, pylon);
                level.playSound(
                        null, pylon, ModSounds.PURIFICATION_PYLON_PULSE.get(), SoundSource.BLOCKS, 0.85F, 1.25F);
                level.sendParticles(
                        ModParticles.PURIFIER_CROSS.get(),
                        pylon.getX() + 0.5,
                        pylon.getY() + 1.1,
                        pylon.getZ() + 0.5,
                        16,
                        0.45,
                        0.35,
                        0.45,
                        0.03);
            }
            sync(level);
        }
        if (PostMatriarchExpeditionRules.routeIsComplete(data.getPulsesCompleted(), 0)) {
            completeEnclave(level, data, true);
        }
    }

    /** Called when the bound pylon is removed or becomes smothered, before it can be restored. */
    public static void onDefensePylonDisabled(ServerLevel level, BlockPos pylon) {
        if (!isExpeditionDimension(level.dimension())) return;
        PostMatriarchExpeditionData data = PostMatriarchExpeditionData.get(level);
        BlockPos nodePos = data.getActivePos();
        if (!data.isPulseInProgress() || nodePos == null || !pylon.equals(data.getDefensePylon())) return;
        discardRetiredLoadedAttackers(level, data.interruptPulse());
        level.sendParticles(
                ModParticles.DESYNC_FRAGMENT.get(),
                pylon.getX() + 0.5,
                pylon.getY() + 0.8,
                pylon.getZ() + 0.5,
                16,
                0.5,
                0.4,
                0.5,
                0.04);
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(nodePos.getX() + 0.5, nodePos.getY() + 0.5, nodePos.getZ() + 0.5)
                    <= (double) MAX_NODE_RANGE * MAX_NODE_RANGE) {
                player.sendSystemMessage(Component.translatable("message.mycelialmind.expedition_pulse_interrupted")
                        .withStyle(ChatFormatting.YELLOW));
            }
        }
        sync(level);
    }

    public static void onAttackerRemoved(ServerLevel level, UUID attacker) {
        if (isExpeditionDimension(level.dimension())) {
            var data = PostMatriarchExpeditionData.get(level);
            data.consumeRetiredAttacker(attacker);
            if (data.resolveSiegeAttacker(attacker)) {
                if (data.getSiegeAttackers().isEmpty()) {
                    completeSiegeRepelled(level, data);
                } else {
                    sync(level);
                }
            }
            if (data.resolveAttacker(attacker)) {
                if (data.getActiveCounterMeasure()
                                == PostMatriarchExpeditionRules.ExpeditionCounterMeasure.SYNAPTIC_INTERFERENCE
                        && data.getPulseAttackers().isEmpty()) {
                    resolveAndNotifyCounterMeasure(level, data, data.getActivePos());
                }
                if (data.getActiveOutcome() == PostMatriarchExpeditionData.Outcome.SYNAPSE) {
                    BlockPos nodePos = data.getActivePos();
                    if (data.hasSynapseStage(0)
                            && !data.hasSynapseStage(1)
                            && nodePos != null
                            && level.getDifficulty() != Difficulty.PEACEFUL) {
                        boolean realWitness = level.players().stream()
                                .anyMatch(sp -> !(sp instanceof FakePlayer)
                                        && !sp.isSpectator()
                                        && sp.distanceToSqr(
                                                        nodePos.getX() + 0.5,
                                                        nodePos.getY() + 0.5,
                                                        nodePos.getZ() + 0.5)
                                                <= 32.0D * 32.0D);
                        if (realWitness && data.recordSynapseSample(1)) {
                            JuiceCuePayload.sendToNearbyPlayers(
                                    level,
                                    Vec3.atCenterOf(nodePos),
                                    24.0D,
                                    UxJuiceEngine.JuiceCueType.WEAKPOINT_CRIT,
                                    0.85F,
                                    Vec3.atCenterOf(nodePos));
                        }
                    }
                    data.clearFinishedSynapseGuardiansIfEmpty();
                }
                sync(level);
            }
        }
    }

    @SubscribeEvent
    public static void onAttackerLoad(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof MycelialMob mob
                && event.getLevel() instanceof ServerLevel level
                && isExpeditionDimension(level.dimension())) {
            PostMatriarchExpeditionData data = PostMatriarchExpeditionData.get(level);
            if (data.consumeRetiredAttacker(mob.getUUID())) {
                event.setCanceled(true);
            } else if (data.getPulseAttackers().contains(mob.getUUID())) {
                // The entity may have been unloaded when the pulse resumed.
                mob.setNoAi(data.isPulsePaused());
            }
        }
    }

    public static void discardRetiredLoadedAttackers(ServerLevel level, List<UUID> attackers) {
        for (UUID attacker : attackers) {
            var entity = level.getEntity(attacker);
            if (entity instanceof MycelialMob mob) mob.discard();
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PostMatriarchExpeditionSyncPayload.syncToPlayer(player);
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled()
                || !(event.getLevel() instanceof ServerLevel level)
                || !isExpeditionDimension(level.dimension())
                || !(event.getState().getBlock() instanceof ReclaimedBloomBlock bloom)
                || !PostMatriarchExpeditionData.get(level).isGardenFloraPosition(event.getPos())) {
            return;
        }
        event.setCanceled(true);
        bloom.harvest(level, event.getPos(), event.getState(), event.getPlayer());
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PostMatriarchExpeditionSyncPayload.syncToPlayer(player);
        }
    }

    private static void completeEnclave(ServerLevel level, PostMatriarchExpeditionData data, boolean shutDownNode) {
        BlockPos pos = data.getActivePos();
        if (pos == null) {
            return;
        }
        evaluateActiveDirectiveConstraints(level, data);
        PostMatriarchExpeditionData.Outcome outcome = data.getActiveOutcome();
        PostMatriarchExpeditionRules.ExpeditionDirective directive = data.getActiveDirective();
        boolean directiveFailed = data.isDirectiveFailed();
        long directiveStartedAt = data.getExpeditionStartedGameTime();
        int expeditionCmResolved = data.getCounterMeasuresResolved();
        applyEnclaveOutcomeBlockAndEpigenetics(level, pos, outcome, shutDownNode);

        var hazard = hazardForDimension(level.dimension());
        int prevAnchorCount =
                PostMatriarchExpeditionRules.countAnchoredDimensions(computeAnchoredDimensionMask(level.getServer()));
        PostMatriarchExpeditionData.Enclave enclave = data.complete();
        if (enclave == null) {
            return;
        }
        HiveCampaignProgressData.get(level).record(HiveCampaignProgressData.Evidence.EXPEDITION_COMPLETED);
        int afterAnchorCount =
                PostMatriarchExpeditionRules.countAnchoredDimensions(computeAnchoredDimensionMask(level.getServer()));
        if (hazard == PostMatriarchExpeditionRules.ExpeditionDimensionHazard.BREACH_CONTAGION) {
            DimensionalHomeostasisSavedData.get(level).addStress(new ChunkPos(pos), -5.0D, level.getGameTime());
            HiveMindSavedData.get(level).reduceThreat(5.0D);
        }
        boolean directiveSucceeded = isDirectiveSucceeded(level, directive, directiveFailed, directiveStartedAt);
        int[] rewards = applyEnclaveRewardsAndDirective(
                level, data, pos, outcome, hazard, directive, expeditionCmResolved, directiveSucceeded);
        rewardNearestOrOverworldColony(level, pos, rewards[0], rewards[1]);
        finalizeEnclaveCompletionEffects(
                level, data, pos, outcome, hazard, directive, directiveSucceeded, prevAnchorCount, afterAnchorCount);
    }

    private static void applyEnclaveOutcomeBlockAndEpigenetics(
            ServerLevel level, BlockPos pos, PostMatriarchExpeditionData.Outcome outcome, boolean shutDownNode) {
        if (shutDownNode && outcome == PostMatriarchExpeditionData.Outcome.ROUTE) {
            level.setBlockAndUpdate(pos, ModBlocks.MYCELIAL_STONE.get().defaultBlockState());
            PurificationZoneTracker.get(level).removeNode(pos);
        } else if (outcome == PostMatriarchExpeditionData.Outcome.SYNAPSE && level.isLoaded(pos)) {
            level.setBlockAndUpdate(pos, ModBlocks.SYMBIOTIC_NODE.get().defaultBlockState());
            PurificationZoneTracker.get(level).addNode(pos, com.alex.mycelialmind.world.SynapticNodeType.SYMBIOTIC);
        }
        if (outcome == PostMatriarchExpeditionData.Outcome.ROUTE) {
            ChunkEpigeneticsData.recordPurificationTrauma(
                    level, pos, PostMatriarchExpeditionRules.EPIGENETIC_ROUTE_COMPLETE_TRAUMA);
        } else if (outcome == PostMatriarchExpeditionData.Outcome.SYNAPSE) {
            ChunkEpigeneticsData.recordPurificationTrauma(level, pos, 10.0F);
            HiveMindSavedData.get(level).reduceThreat(8.0D);
        } else {
            float drained = ChunkEpigeneticsData.assimilateSporeSaturation(
                    level, pos, PostMatriarchExpeditionRules.EPIGENETIC_GARDEN_COMPLETE_SPORE_DRAIN);
            if (drained >= PostMatriarchExpeditionRules.GARDEN_FOCUS_MIN_REAL_DRAIN) {
                DimensionalHomeostasisSavedData.get(level)
                        .addStress(
                                new ChunkPos(pos),
                                -PostMatriarchExpeditionRules.EPIGENETIC_GARDEN_COMPLETE_HOMEOSTASIS_CALM,
                                level.getGameTime());
            }
        }
    }

    private static boolean isDirectiveSucceeded(
            ServerLevel level,
            PostMatriarchExpeditionRules.ExpeditionDirective directive,
            boolean directiveFailed,
            long directiveStartedAt) {
        return directive != PostMatriarchExpeditionRules.ExpeditionDirective.NONE
                && !directiveFailed
                && (directive != PostMatriarchExpeditionRules.ExpeditionDirective.TIDAL_EXTRACTION
                        || (level.getDifficulty() != Difficulty.PEACEFUL
                                && PostMatriarchExpeditionRules.isTidalExtractionWithinWindow(
                                        directiveStartedAt, level.getGameTime())));
    }

    private static int[] applyEnclaveRewardsAndDirective(
            ServerLevel level,
            PostMatriarchExpeditionData data,
            BlockPos pos,
            PostMatriarchExpeditionData.Outcome outcome,
            PostMatriarchExpeditionRules.ExpeditionDimensionHazard hazard,
            PostMatriarchExpeditionRules.ExpeditionDirective directive,
            int expeditionCmResolved,
            boolean directiveSucceeded) {
        double colonyScale = PostMatriarchExpeditionRules.computeColonyRewardScale(hazard);
        int xpReward =
                (int) Math.round((outcome == PostMatriarchExpeditionData.Outcome.SYNAPSE ? 35 : 25) * colonyScale);
        int biomassReward =
                (int) Math.round((outcome == PostMatriarchExpeditionData.Outcome.SYNAPSE ? 15 : 10) * colonyScale);
        if (!directiveSucceeded) {
            return new int[] {xpReward, biomassReward};
        }
        data.recordDirectiveCompleted();
        switch (directive) {
            case THERMAL_SILENCE -> {
                data.addCounterMeasuresResolvedCredit(expeditionCmResolved);
                for (BlockPos neighbor : data.getConnectedEnclavePositions(pos)) {
                    data.adjustEnclaveStability(neighbor, PostMatriarchExpeditionRules.THERMAL_SILENCE_STABILITY_BONUS);
                }
            }
            case TIDAL_EXTRACTION -> {
                xpReward += 20;
                biomassReward += 15;
                for (BlockPos neighbor : data.getConnectedEnclavePositions(pos)) {
                    data.adjustEnclaveStability(neighbor, 12);
                }
            }
            case EPIGENETIC_OVERDRIVE -> {
                ChunkEpigeneticsData.recordPurificationTrauma(
                        level, pos, PostMatriarchExpeditionRules.EPIGENETIC_OVERDRIVE_TRAUMA_REWARD);
                HiveMindSavedData.get(level)
                        .reduceThreat(PostMatriarchExpeditionRules.EPIGENETIC_OVERDRIVE_THREAT_RELIEF);
            }
            default -> {}
        }
        return new int[] {xpReward, biomassReward};
    }

    private static void rewardNearestOrOverworldColony(
            ServerLevel level, BlockPos pos, int xpReward, int biomassReward) {
        SovereignColonySavedData colonySaved = SovereignColonySavedData.get(level);
        SovereignColonyData rewardColony = colonySaved.findNearestColony(pos, null, 128.0D);
        if (rewardColony != null) {
            rewardColony.addDomainXp(xpReward);
            rewardColony.addBiomass(biomassReward);
            rewardColony.recalculateMorale();
            colonySaved.setDirty();
            return;
        }
        ServerLevel overworld = level.getServer().overworld();
        SovereignColonySavedData overworldSaved = SovereignColonySavedData.get(overworld);
        SovereignColonyData primary =
                overworldSaved.getAllColonies().stream().findFirst().orElse(null);
        if (primary != null) {
            primary.addDomainXp(xpReward);
            primary.addBiomass(biomassReward);
            primary.recalculateMorale();
            overworldSaved.setDirty();
        }
    }

    private static void finalizeEnclaveCompletionEffects(
            ServerLevel level,
            PostMatriarchExpeditionData data,
            BlockPos pos,
            PostMatriarchExpeditionData.Outcome outcome,
            PostMatriarchExpeditionRules.ExpeditionDimensionHazard hazard,
            PostMatriarchExpeditionRules.ExpeditionDirective directive,
            boolean directiveSucceeded,
            int prevAnchorCount,
            int afterAnchorCount) {
        ServerPlayer nearestParticipant = findNearestRealPlayer(level, pos, 48.0D);
        if (nearestParticipant != null) {
            int mutagenMask =
                    nearestParticipant.getData(ModAttachments.SYMBIOSIS).encodeMask();
            var mutMods = EcosystemSynergyEngine.computeMutagenExpeditionModifiers(mutagenMask, hazard);
            if (mutMods.completionThreatCalm() > 0.0D) {
                HiveMindSavedData.get(level).reduceThreat(mutMods.completionThreatCalm());
            }
        }
        if (level.getDifficulty() != Difficulty.PEACEFUL) {
            spawnContextualDimensionalReward(level, pos, hazard, false, directiveSucceeded);
        }
        if (blessNearbyChimeras(level, pos) > 0) {
            DimensionalHomeostasisSavedData.get(level)
                    .addStress(
                            new ChunkPos(pos),
                            -EcosystemSynergyEngine.CHIMERA_EXPEDITION_HOMEOSTASIS_CALM,
                            level.getGameTime());
        }
        boolean hasCorridorLink = !data.getConnectedEnclavePositions(pos).isEmpty();
        boolean anchoredResonance = afterAnchorCount >= 2;
        awardEnclaveAdvancements(level, pos, outcome, hasCorridorLink, directiveSucceeded, anchoredResonance);
        emitEnclaveCompletionCues(
                level,
                pos,
                outcome,
                directive,
                directiveSucceeded,
                hasCorridorLink,
                prevAnchorCount,
                afterAnchorCount,
                anchoredResonance);
        sync(level);
    }

    private static void awardEnclaveAdvancements(
            ServerLevel level,
            BlockPos pos,
            PostMatriarchExpeditionData.Outcome outcome,
            boolean hasCorridorLink,
            boolean directiveSucceeded,
            boolean anchoredResonance) {
        ModAdvancements.TriggeredAdvancement targetAdvancement = outcome == PostMatriarchExpeditionData.Outcome.ROUTE
                ? ModAdvancements.RECOVERED_ROUTE
                : ModAdvancements.RECOVERED_GARDEN;
        for (ServerPlayer participant : level.players()) {
            if (participant.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 48.0 * 48.0) {
                continue;
            }
            ModAdvancements.award(participant, targetAdvancement);
            if (hasCorridorLink) {
                ModAdvancements.award(participant, ModAdvancements.MYCORRHIZAL_CORRIDOR);
            }
            if (directiveSucceeded) {
                ModAdvancements.award(participant, ModAdvancements.TACTICAL_DIRECTIVE);
            }
            if (anchoredResonance) {
                ModAdvancements.award(participant, ModAdvancements.INTERDIMENSIONAL_ANCHORS);
            }
        }
    }

    private static void emitEnclaveCompletionCues(
            ServerLevel level,
            BlockPos pos,
            PostMatriarchExpeditionData.Outcome outcome,
            PostMatriarchExpeditionRules.ExpeditionDirective directive,
            boolean directiveSucceeded,
            boolean hasCorridorLink,
            int prevAnchorCount,
            int afterAnchorCount,
            boolean anchoredResonance) {
        JuiceCuePayload.sendToNearbyPlayers(
                level, Vec3.atCenterOf(pos), 40.0D, UxJuiceEngine.JuiceCueType.RELIC_PULSE, 1.0F, Vec3.atCenterOf(pos));
        if (hasCorridorLink) {
            JuiceCuePayload.sendToNearbyPlayers(
                    level,
                    Vec3.atCenterOf(pos),
                    32.0D,
                    UxJuiceEngine.JuiceCueType.MYCORRHIZAL_TRAVEL,
                    0.65F,
                    Vec3.atCenterOf(pos));
        }
        if (afterAnchorCount > prevAnchorCount && anchoredResonance) {
            JuiceCuePayload.sendToNearbyPlayers(
                    level,
                    Vec3.atCenterOf(pos),
                    48.0D,
                    UxJuiceEngine.JuiceCueType.RELIC_PULSE,
                    1.15F,
                    Vec3.atCenterOf(pos));
            level.sendParticles(
                    ModParticles.BIO_LUME.get(),
                    pos.getX() + 0.5,
                    pos.getY() + 1.2,
                    pos.getZ() + 0.5,
                    24,
                    1.4,
                    1.0,
                    1.4,
                    0.04);
        }
        level.sendParticles(
                ModParticles.SPORE_MOTE.get(),
                pos.getX() + 0.5,
                pos.getY() + 1.0,
                pos.getZ() + 0.5,
                48,
                1.6,
                1.4,
                1.6,
                0.04);
        level.playSound(null, pos, ModSounds.HIVE_THREAT_MILESTONE.get(), SoundSource.BLOCKS, 1.0F, 1.15F);
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            player.sendSystemMessage(Component.translatable(
                            "message.mycelialmind.expedition_completed",
                            Component.translatable(outcomeTranslationKey(outcome)),
                            pos.getX(),
                            pos.getY(),
                            pos.getZ())
                    .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
            if (directiveSucceeded) {
                player.sendSystemMessage(Component.translatable(
                                "message.mycelialmind.expedition_directive_completed",
                                Component.translatable("codex.mycelialmind.expedition.directive." + directive.key()))
                        .withStyle(ChatFormatting.AQUA));
            }
            if (afterAnchorCount > prevAnchorCount && afterAnchorCount >= 2) {
                player.sendSystemMessage(
                        Component.translatable("message.mycelialmind.expedition_anchor_resonating", afterAnchorCount)
                                .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
            }
        }
    }

    private static BlockPos findActivePylon(ServerLevel level, BlockPos center) {
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        int centerChunkX = center.getX() >> 4;
        int centerChunkZ = center.getZ() >> 4;
        double rangeSqr = (double) PYLON_RANGE * PYLON_RANGE;
        for (int chunkX = centerChunkX - 1; chunkX <= centerChunkX + 1; chunkX++) {
            for (int chunkZ = centerChunkZ - 1; chunkZ <= centerChunkZ + 1; chunkZ++) {
                for (BlockPos pylon : tracker.getPylonsInChunk(chunkX, chunkZ)) {
                    if (!tracker.isPylonSmothered(pylon)
                            && pylon.distSqr(center) <= rangeSqr
                            && level.getBlockState(pylon).is(ModBlocks.PURIFICATION_PYLON.get())) {
                        return pylon;
                    }
                }
            }
        }
        return null;
    }

    private static boolean isActivePylon(ServerLevel level, BlockPos pylon) {
        return level.isLoaded(pylon)
                && level.getBlockState(pylon).is(ModBlocks.PURIFICATION_PYLON.get())
                && !PurificationZoneTracker.get(level).isPylonSmothered(pylon);
    }

    private static boolean isEnemyNode(BlockState state) {
        return (state.getBlock() instanceof MycelialNodeBlock && !(state.getBlock() instanceof SymbioticNodeBlock))
                || state.getBlock() instanceof IncubatorNodeBlock
                || state.getBlock() instanceof SentinelNodeBlock;
    }

    public static boolean isExpeditionNode(BlockState state, PostMatriarchExpeditionData.Outcome outcome) {
        return isEnemyNode(state)
                || (outcome == PostMatriarchExpeditionData.Outcome.GARDEN
                        && state.getBlock() instanceof SymbioticNodeBlock);
    }

    private static boolean isFloraFocus(BlockState state) {
        return state.getBlock() instanceof BioluminescentMycelialCapBlock
                || state.getBlock() instanceof SporeBulbBlock
                || state.getBlock() instanceof com.alex.mycelialmind.block.MycelialTendrilsBlock;
    }

    private static boolean handleSynapseScan(
            ServerPlayer player,
            ServerLevel level,
            PostMatriarchExpeditionData data,
            HiveMindSavedData hive,
            BlockPos pos) {
        boolean peaceful = level.getDifficulty() == Difficulty.PEACEFUL;
        boolean fake = player instanceof FakePlayer;
        if (!data.hasSynapseStage(0)) {
            if (!PostMatriarchExpeditionRules.canRecordSynapseSample(peaceful, fake, data.getSynapseSamples(), true)) {
                player.displayClientMessage(
                        Component.translatable("message.mycelialmind.expedition_synapse_blocked")
                                .withStyle(ChatFormatting.RED),
                        true);
                return true;
            }
            WaveSpawnResult guardians = spawnPulseWave(level, pos, pos, 1);
            if (!guardians.attackers().isEmpty()) {
                data.beginSynapseGuardians(guardians.attackers());
            }
            data.recordSynapseSample(0);
            maybeTriggerAdaptiveCounterMeasure(player, level, data, hive, pos, 0);
            level.sendParticles(
                    ModParticles.BIO_LUME.get(),
                    pos.getX() + 0.5,
                    pos.getY() + 1.0,
                    pos.getZ() + 0.5,
                    18,
                    0.6,
                    0.5,
                    0.6,
                    0.04);
            level.playSound(null, pos, ModSounds.BIO_SCANNER_PING.get(), SoundSource.PLAYERS, 0.9F, 1.35F);
            JuiceCuePayload.sendToPlayer(player, UxJuiceEngine.JuiceCueType.RELIC_PULSE, 0.85F, Vec3.atCenterOf(pos));
            player.sendSystemMessage(Component.translatable(
                            "message.mycelialmind.expedition_synapse_stage",
                            data.getSynapseSamples(),
                            PostMatriarchExpeditionRules.REQUIRED_SYNAPSE_SAMPLES)
                    .withStyle(ChatFormatting.AQUA));
            sync(level);
            return true;
        }
        if (!data.hasSynapseStage(1)) {
            player.displayClientMessage(
                    Component.translatable("message.mycelialmind.expedition_synapse_need_sample")
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return true;
        }
        if (!data.getPulseAttackers().isEmpty()) {
            player.displayClientMessage(
                    Component.translatable(
                                    "message.mycelialmind.expedition_clear_hostiles",
                                    data.getPulseAttackers().size())
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return true;
        }
        if (!PostMatriarchExpeditionRules.canRecordSynapseSample(peaceful, fake, data.getSynapseSamples(), true)) {
            player.displayClientMessage(
                    Component.translatable("message.mycelialmind.expedition_synapse_blocked")
                            .withStyle(ChatFormatting.RED),
                    true);
            return true;
        }
        data.recordSynapseSample(2);
        resolveActiveCounterMeasureQuietly(level, data, pos);
        completeEnclave(level, data, false);
        return true;
    }

    public static void onSynapseBiopsySample(ServerPlayer player, ServerLevel level, MycelialMob target) {
        if (player == null
                || level == null
                || target == null
                || !isExpeditionDimension(level.dimension())
                || player instanceof FakePlayer
                || level.getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }
        PostMatriarchExpeditionData data = PostMatriarchExpeditionData.get(level);
        if (!data.hasActiveExpedition()
                || data.getActiveOutcome() != PostMatriarchExpeditionData.Outcome.SYNAPSE
                || !data.hasSynapseStage(0)
                || data.hasSynapseStage(1)) {
            return;
        }
        BlockPos nodePos = data.getActivePos();
        if (nodePos == null) {
            return;
        }
        boolean isTracked = data.getPulseAttackers().contains(target.getUUID());
        boolean inRange =
                target.distanceToSqr(nodePos.getX() + 0.5, nodePos.getY() + 0.5, nodePos.getZ() + 0.5) <= 32.0D * 32.0D;
        if (!isTracked && !inRange) {
            return;
        }
        if (!data.recordSynapseSample(1)) {
            return;
        }
        JuiceCuePayload.sendToPlayer(player, UxJuiceEngine.JuiceCueType.WEAKPOINT_CRIT, 0.9F, target.position());
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.expedition_synapse_stage",
                        data.getSynapseSamples(),
                        PostMatriarchExpeditionRules.REQUIRED_SYNAPSE_SAMPLES)
                .withStyle(ChatFormatting.GREEN));
        maybeTriggerAdaptiveCounterMeasure(player, level, data, HiveMindSavedData.get(level), nodePos, 1);
        sync(level);
    }

    private static void maybeTriggerAdaptiveCounterMeasure(
            ServerPlayer player,
            ServerLevel level,
            PostMatriarchExpeditionData data,
            HiveMindSavedData hive,
            BlockPos enclavePos,
            int phaseIndex) {
        if (!data.hasActiveExpedition()
                || data.getActiveCounterMeasure() != PostMatriarchExpeditionRules.ExpeditionCounterMeasure.NONE
                || enclavePos == null) {
            return;
        }
        long now = level.getGameTime();
        var hazard = hazardForDimension(level.dimension());
        if (!PostMatriarchExpeditionRules.canTriggerCounterMeasure(
                data.getCounterMeasuresTriggered(),
                now,
                data.getLastCounterMeasureGameTime(),
                data.getActiveDirective(),
                hazard)) {
            return;
        }
        boolean bastionDominant = hive.getHabitScore(PlayerHabit.BASTION_BUILDER) >= 20.0D
                || PostMatriarchExpeditionRules.dominantStimulus(hive.getStimulusScores()) == StimulusType.EXPLOSION;
        ChunkEpigeneticsData epi = ChunkEpigeneticsData.get(level, enclavePos);
        boolean hyperSaturated = epi.isHyperSaturated();
        BlockPos pylon = data.getDefensePylon();
        boolean hasPylon = pylon != null && isActivePylon(level, pylon);
        var measure = PostMatriarchExpeditionRules.selectAdaptiveCounterMeasure(
                bastionDominant, hyperSaturated, hasPylon, phaseIndex, hazard);
        if (!data.triggerCounterMeasure(measure, now, hazard)) {
            return;
        }
        switch (measure) {
            case PYLON_SIPHON -> {
                if (pylon != null && level.getBlockEntity(pylon) instanceof MonumentFocusBlockEntity mf) {
                    mf.setPurificationCharge(
                            Math.max(1, mf.getPurificationCharge() - PostMatriarchExpeditionRules.PYLON_SIPHON_DRAIN));
                }
                BlockPos cuePos = pylon != null ? pylon : enclavePos;
                level.sendParticles(
                        ModParticles.DESYNC_FRAGMENT.get(),
                        cuePos.getX() + 0.5,
                        cuePos.getY() + 0.9,
                        cuePos.getZ() + 0.5,
                        18,
                        0.5,
                        0.4,
                        0.5,
                        0.04);
                JuiceCuePayload.sendToNearbyPlayers(
                        level,
                        Vec3.atCenterOf(cuePos),
                        32.0D,
                        UxJuiceEngine.JuiceCueType.AMBUSH_ALERT,
                        0.9F,
                        Vec3.atCenterOf(cuePos));
            }
            case SYNAPTIC_INTERFERENCE -> {
                BlockPos spawnAt = enclavePos.offset(
                        level.random.nextIntBetweenInclusive(-4, 4), 1, level.random.nextIntBetweenInclusive(-4, 4));
                MycelialMob mimic = ModEntities.SYNAPTIC_MIMIC.get().create(level);
                if (mimic != null) {
                    mimic.moveTo(spawnAt.getX() + 0.5, spawnAt.getY(), spawnAt.getZ() + 0.5, 0.0F, 0.0F);
                    mimic.finalizeSpawn(level, level.getCurrentDifficultyAt(spawnAt), MobSpawnType.EVENT, null);
                    mimic.applyGlobalHiveState(level, hive);
                    if (player != null) {
                        mimic.setTarget(player);
                    }
                    if (level.addFreshEntity(mimic)
                            && data.getActiveOutcome() == PostMatriarchExpeditionData.Outcome.SYNAPSE) {
                        data.beginSynapseGuardians(List.of(mimic.getUUID()));
                    }
                }
                level.playSound(null, enclavePos, ModSounds.SWARM_FLANK_CALL.get(), SoundSource.HOSTILE, 0.9F, 1.0F);
                JuiceCuePayload.sendToNearbyPlayers(
                        level,
                        Vec3.atCenterOf(spawnAt),
                        32.0D,
                        UxJuiceEngine.JuiceCueType.AMBUSH_ALERT,
                        0.95F,
                        Vec3.atCenterOf(spawnAt));
            }
            case OVERPRESSURE_VEIN -> {
                ChunkEpigeneticsData.recordSporeActivity(
                        level, enclavePos, PostMatriarchExpeditionRules.OVERPRESSURE_VEIN_SPORE_DELTA);
                level.sendParticles(
                        ModParticles.SPORE_CLOUD.get(),
                        enclavePos.getX() + 0.5,
                        enclavePos.getY() + 0.8,
                        enclavePos.getZ() + 0.5,
                        20,
                        0.8,
                        0.5,
                        0.8,
                        0.03);
                JuiceCuePayload.sendToNearbyPlayers(
                        level,
                        Vec3.atCenterOf(enclavePos),
                        32.0D,
                        UxJuiceEngine.JuiceCueType.BOSS_TELEGRAPH,
                        0.9F,
                        Vec3.atCenterOf(enclavePos));
            }
            default -> {}
        }
        if (player != null) {
            player.sendSystemMessage(Component.translatable(
                            "message.mycelialmind.expedition_countermeasure_active",
                            Component.translatable("codex.mycelialmind.expedition.countermeasure." + measure.key()))
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    private static void resolveOverpressureVein(
            ServerPlayer player, ServerLevel level, PostMatriarchExpeditionData data, BlockPos sitePos) {
        ChunkEpigeneticsData.recordPurificationTrauma(
                level, sitePos, PostMatriarchExpeditionRules.OVERPRESSURE_COUNTER_TRAUMA);
        level.sendParticles(
                ModParticles.PURIFIER_CROSS.get(),
                sitePos.getX() + 0.5,
                sitePos.getY() + 1.0,
                sitePos.getZ() + 0.5,
                16,
                0.5,
                0.4,
                0.5,
                0.04);
        JuiceCuePayload.sendToPlayer(
                player, UxJuiceEngine.JuiceCueType.WEAKPOINT_CRIT, 0.85F, Vec3.atCenterOf(sitePos));
        resolveAndNotifyCounterMeasure(level, data, sitePos);
        sync(level);
    }

    private static void resolveActiveCounterMeasureQuietly(
            ServerLevel level, PostMatriarchExpeditionData data, BlockPos pos) {
        if (data.getActiveCounterMeasure() != PostMatriarchExpeditionRules.ExpeditionCounterMeasure.NONE) {
            resolveAndNotifyCounterMeasure(level, data, pos);
        }
    }

    private static void resolveAndNotifyCounterMeasure(
            ServerLevel level, PostMatriarchExpeditionData data, @javax.annotation.Nullable BlockPos pos) {
        var resolved = data.resolveCounterMeasure();
        if (resolved == PostMatriarchExpeditionRules.ExpeditionCounterMeasure.NONE) {
            return;
        }
        BlockPos effectPos = pos != null ? pos : data.getActivePos();
        if (effectPos != null) {
            level.playSound(null, effectPos, ModSounds.PURIFICATION_PYLON_PULSE.get(), SoundSource.BLOCKS, 0.8F, 1.3F);
            JuiceCuePayload.sendToNearbyPlayers(
                    level,
                    Vec3.atCenterOf(effectPos),
                    28.0D,
                    UxJuiceEngine.JuiceCueType.RELIC_PULSE,
                    0.75F,
                    Vec3.atCenterOf(effectPos));
        }
    }

    private static void maintainEnclaveEcosystem(ServerLevel level, PostMatriarchExpeditionData data) {
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        boolean underTide = hive.isFungalTideActive(level.getGameTime());
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        SovereignColonySavedData colonySaved = SovereignColonySavedData.get(level);
        boolean anyChanged = false;
        long now = level.getGameTime();
        var hazard = hazardForDimension(level.dimension());
        List<PostMatriarchExpeditionData.Enclave> enclaves = data.getEnclaves();
        List<PostMatriarchExpeditionRules.EnclaveSnapshot> snapshots = data.getEnclaveSnapshots();
        for (int idx = 0; idx < enclaves.size(); idx++) {
            PostMatriarchExpeditionData.Enclave enclave = enclaves.get(idx);
            boolean protectedZone = tracker.isProtected(enclave.pos());
            SovereignColonyData colony = colonySaved.findNearestColony(enclave.pos(), null, 128.0D);
            boolean patrolled = colony != null
                    && colony.getOrderBoard().getOrdersSnapshot().stream()
                            .anyMatch(o -> o.getType() == ColonyOrder.OrderType.DEFEND_THREAT
                                    && o.getTargetPos().equals(enclave.pos()));
            boolean strongCorridor = PostMatriarchExpeditionRules.hasStrongCorridorNeighbor(snapshots, idx);
            int delta = PostMatriarchExpeditionRules.computeEnclaveStabilityDelta(
                    underTide, protectedZone, patrolled, strongCorridor, hazard);
            if (delta != 0) {
                anyChanged |= data.adjustEnclaveStability(enclave.pos(), delta);
            }
            if (hazard == PostMatriarchExpeditionRules.ExpeditionDimensionHazard.BREACH_CONTAGION
                    && !protectedZone
                    && enclave.stability() < 60
                    && level.isLoaded(enclave.pos())) {
                ChunkEpigeneticsData.recordSporeActivity(level, enclave.pos(), 3.0F);
            }
            if (colony != null && !patrolled && enclave.stability() < 60) {
                colony.getOrderBoard().postOrRefreshOrder(ColonyOrder.OrderType.DEFEND_THREAT, enclave.pos(), 75, now);
                colonySaved.setDirty();
            }
        }
        if (maybeTriggerEnclaveSiege(level, data, hive)) {
            anyChanged = true;
        }
        if (anyChanged) {
            sync(level);
        }
    }

    public static boolean selectDirective(
            @javax.annotation.Nullable ServerPlayer player,
            ServerLevel targetLevel,
            PostMatriarchExpeditionRules.ExpeditionDirective directive) {
        if (targetLevel == null
                || !isExpeditionDimension(targetLevel.dimension())
                || directive == null
                || player instanceof FakePlayer) {
            return false;
        }
        PostMatriarchExpeditionData data = PostMatriarchExpeditionData.get(targetLevel);
        if (!data.hasActiveExpedition()) {
            return false;
        }
        if (!PostMatriarchExpeditionRules.canSelectDirective(
                true,
                data.getPulsesCompleted(),
                data.isPulseInProgress(),
                data.getLinkedFlora().size(),
                data.getSynapseSamples())) {
            if (player != null) {
                player.displayClientMessage(
                        Component.translatable("message.mycelialmind.expedition_directive_locked")
                                .withStyle(ChatFormatting.YELLOW),
                        true);
            }
            return false;
        }
        if (directive == PostMatriarchExpeditionRules.ExpeditionDirective.TIDAL_EXTRACTION
                && targetLevel.getDifficulty() == Difficulty.PEACEFUL) {
            if (player != null) {
                player.displayClientMessage(
                        Component.translatable("message.mycelialmind.expedition_directive_peaceful_blocked")
                                .withStyle(ChatFormatting.RED),
                        true);
            }
            return false;
        }
        long now = targetLevel.getGameTime();
        if (!data.setActiveDirective(directive, now)) {
            return false;
        }
        BlockPos activePos = data.getActivePos();
        if (directive == PostMatriarchExpeditionRules.ExpeditionDirective.EPIGENETIC_OVERDRIVE && activePos != null) {
            ChunkEpigeneticsData.recordSporeActivity(
                    targetLevel, activePos, PostMatriarchExpeditionRules.EPIGENETIC_OVERDRIVE_SPORE_SURGE);
        }
        if (player != null) {
            var cue = directive == PostMatriarchExpeditionRules.ExpeditionDirective.EPIGENETIC_OVERDRIVE
                            || directive == PostMatriarchExpeditionRules.ExpeditionDirective.TIDAL_EXTRACTION
                    ? UxJuiceEngine.JuiceCueType.BOSS_TELEGRAPH
                    : UxJuiceEngine.JuiceCueType.RELIC_PULSE;
            Vec3 cuePos = activePos != null ? Vec3.atCenterOf(activePos) : player.position();
            JuiceCuePayload.sendToPlayer(player, cue, 0.85F, cuePos);
            player.displayClientMessage(
                    Component.translatable(
                                    "message.mycelialmind.expedition_directive_selected",
                                    Component.translatable(
                                            "codex.mycelialmind.expedition.directive." + directive.key()))
                            .withStyle(ChatFormatting.GOLD),
                    true);
        }
        sync(targetLevel);
        return true;
    }

    private static int countNearbyActivePylons(ServerLevel level, BlockPos center) {
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        int centerChunkX = center.getX() >> 4;
        int centerChunkZ = center.getZ() >> 4;
        double rangeSqr = (double) PYLON_RANGE * PYLON_RANGE;
        int count = 0;
        for (int chunkX = centerChunkX - 1; chunkX <= centerChunkX + 1; chunkX++) {
            for (int chunkZ = centerChunkZ - 1; chunkZ <= centerChunkZ + 1; chunkZ++) {
                for (BlockPos pylon : tracker.getPylonsInChunk(chunkX, chunkZ)) {
                    if (!tracker.isPylonSmothered(pylon)
                            && pylon.distSqr(center) <= rangeSqr
                            && level.isLoaded(pylon)
                            && level.getBlockState(pylon).is(ModBlocks.PURIFICATION_PYLON.get())) {
                        count++;
                    }
                }
            }
        }
        return count;
    }

    private static void evaluateActiveDirectiveConstraints(ServerLevel level, PostMatriarchExpeditionData data) {
        if (!data.hasActiveExpedition() || data.isDirectiveFailed()) {
            return;
        }
        var directive = data.getActiveDirective();
        if (directive == PostMatriarchExpeditionRules.ExpeditionDirective.NONE) {
            return;
        }
        BlockPos activePos = data.getActivePos();
        boolean violated = false;
        if (directive == PostMatriarchExpeditionRules.ExpeditionDirective.THERMAL_SILENCE) {
            if (activePos != null && level.isLoaded(activePos)) {
                int pylons = countNearbyActivePylons(level, activePos);
                violated =
                        data.getActiveOutcome() == PostMatriarchExpeditionData.Outcome.ROUTE ? pylons > 1 : pylons >= 1;
            }
        } else if (directive == PostMatriarchExpeditionRules.ExpeditionDirective.TIDAL_EXTRACTION) {
            violated = level.getDifficulty() == Difficulty.PEACEFUL
                    || !PostMatriarchExpeditionRules.isTidalExtractionWithinWindow(
                            data.getExpeditionStartedGameTime(), level.getGameTime());
        }
        if (!violated || !data.markDirectiveFailed()) {
            return;
        }
        if (activePos != null) {
            JuiceCuePayload.sendToNearbyPlayers(
                    level,
                    Vec3.atCenterOf(activePos),
                    32.0D,
                    UxJuiceEngine.JuiceCueType.AMBUSH_ALERT,
                    0.9F,
                    Vec3.atCenterOf(activePos));
        }
        for (ServerPlayer player : level.players()) {
            if (activePos == null
                    || player.distanceToSqr(activePos.getX() + 0.5, activePos.getY() + 0.5, activePos.getZ() + 0.5)
                            <= 64.0D * 64.0D) {
                player.sendSystemMessage(Component.translatable(
                                "message.mycelialmind.expedition_directive_failed",
                                Component.translatable("codex.mycelialmind.expedition.directive." + directive.key()))
                        .withStyle(ChatFormatting.RED));
            }
        }
        sync(level);
    }

    private static void emitCorridorBioParticles(ServerLevel level, PostMatriarchExpeditionData data) {
        if (level.players().isEmpty()) {
            return;
        }
        List<PostMatriarchExpeditionData.Enclave> enclaves = data.getEnclaves();
        for (PostMatriarchExpeditionRules.CorridorLink link : data.getActiveCorridors()) {
            if (link.indexA() >= enclaves.size() || link.indexB() >= enclaves.size()) {
                continue;
            }
            BlockPos a = enclaves.get(link.indexA()).pos();
            BlockPos b = enclaves.get(link.indexB()).pos();
            boolean anyNearby = level.players().stream()
                    .anyMatch(p -> !p.isSpectator()
                            && (p.distanceToSqr(a.getX() + 0.5, a.getY() + 0.5, a.getZ() + 0.5) <= 40.0D * 40.0D
                                    || p.distanceToSqr(b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5)
                                            <= 40.0D * 40.0D));
            if (!anyNearby) {
                continue;
            }
            var particle = link.outcomeA() == 3 || link.outcomeB() == 3
                    ? ModParticles.BIO_LUME.get()
                    : (link.outcomeA() == 1 || link.outcomeB() == 1
                            ? ModParticles.PURIFIER_CROSS.get()
                            : ModParticles.SPORE_MOTE.get());
            Vec3 va = Vec3.atCenterOf(a);
            Vec3 vb = Vec3.atCenterOf(b);
            Vec3 dir = vb.subtract(va);
            double len = dir.length();
            if (len < 1.0D) {
                continue;
            }
            Vec3 stepDir = dir.normalize().scale(Math.min(20.0D, len));
            for (int step = 1; step <= 4; step++) {
                double t = step / 5.0D;
                if (level.isLoaded(a)) {
                    Vec3 p = va.add(stepDir.scale(t));
                    level.sendParticles(particle, p.x, p.y + 0.4D, p.z, 1, 0.15D, 0.15D, 0.15D, 0.01D);
                }
                if (level.isLoaded(b)) {
                    Vec3 p2 = vb.subtract(stepDir.scale(t));
                    level.sendParticles(particle, p2.x, p2.y + 0.4D, p2.z, 1, 0.15D, 0.15D, 0.15D, 0.01D);
                }
            }
        }
    }

    private static boolean maybeTriggerEnclaveSiege(
            ServerLevel level, PostMatriarchExpeditionData data, HiveMindSavedData hive) {
        if (data.isSiegeActive() || data.getEnclaves().isEmpty()) {
            return false;
        }
        long now = level.getGameTime();
        boolean peaceful = level.getDifficulty() == Difficulty.PEACEFUL;
        boolean underTide = hive.isFungalTideActive(now);
        boolean triad = data.hasResonantTriad();
        PostMatriarchExpeditionData.Enclave target = null;
        for (PostMatriarchExpeditionData.Enclave enclave : data.getEnclaves()) {
            if (!level.isLoaded(enclave.pos())) {
                continue;
            }
            boolean realPlayerNear = level.players().stream()
                    .anyMatch(p -> p.isAlive()
                            && !p.isSpectator()
                            && !(p instanceof FakePlayer)
                            && p.distanceToSqr(
                                            enclave.pos().getX() + 0.5,
                                            enclave.pos().getY() + 0.5,
                                            enclave.pos().getZ() + 0.5)
                                    <= 96.0D * 96.0D);
            if (!realPlayerNear) {
                continue;
            }
            if (PostMatriarchExpeditionRules.canStartEnclaveSiege(
                            peaceful,
                            data.isSiegeActive(),
                            now,
                            data.getLastSiegeEndGameTime(),
                            data.getSiegeImmunityUntilGameTime(),
                            enclave.stability(),
                            underTide,
                            triad)
                    && (target == null || enclave.stability() < target.stability())) {
                target = enclave;
            }
        }
        return target != null && triggerEnclaveSiege(level, data, target.pos(), false);
    }

    public static boolean triggerEnclaveSiege(
            ServerLevel level, PostMatriarchExpeditionData data, BlockPos enclavePos, boolean force) {
        if (!canTriggerEnclaveSiege(level, data, enclavePos, force)) {
            return false;
        }
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        List<EntityType<? extends MycelialMob>> squad = buildSiegeSquadTypes(level, hive);
        ServerPlayer nearestPlayer = findNearestRealPlayer(level, enclavePos, 96.0D);
        var hazard = hazardForDimension(level.dimension());
        long now = level.getGameTime();
        double localStress = DimensionalHomeostasisSavedData.get(level).getStress(new ChunkPos(enclavePos));
        var deceptionMods =
                EcosystemSynergyEngine.computeDeceptionSiegeModifiers(hive.isDeceptionActive(now), localStress);
        double synergyPromoDelta = computeSiegePromotionDelta(nearestPlayer, hazard, deceptionMods);
        MycelialChimeraEntity nearbyChimera = findNearbyChimera(level, enclavePos);

        List<UUID> attackers = spawnSiegeAttackers(
                level, enclavePos, hive, squad, hazard, synergyPromoDelta, deceptionMods, nearestPlayer, nearbyChimera);
        if (attackers.isEmpty()) {
            return false;
        }
        applySiegeStartEpigenetics(level, enclavePos, now, deceptionMods, nearbyChimera);
        if (!data.beginSiege(enclavePos, attackers, now)) {
            discardRetiredLoadedAttackers(level, attackers);
            return false;
        }
        dispatchSiegeColonyOrderAndBroadcast(level, enclavePos, now);
        sync(level);
        return true;
    }

    private static boolean canTriggerEnclaveSiege(
            ServerLevel level, PostMatriarchExpeditionData data, BlockPos enclavePos, boolean force) {
        return level != null
                && data != null
                && enclavePos != null
                && isExpeditionDimension(level.dimension())
                && !data.isSiegeActive()
                && data.hasCompletedEnclave(enclavePos)
                && (force || level.getDifficulty() != Difficulty.PEACEFUL);
    }

    private static List<EntityType<? extends MycelialMob>> buildSiegeSquadTypes(
            ServerLevel level, HiveMindSavedData hive) {
        List<EntityType<? extends MycelialMob>> squad = new ArrayList<>(HiveSquadComposer.composeWaveSquad(
                hive,
                HiveBlackboard.getDoctrine(level),
                40,
                level.random,
                HiveBlackboard.getPacingPhase(level),
                PurificationZoneTracker.get(level).countSymbioticNodes(),
                hive.isFungalTideActive(level.getGameTime())));
        if (squad.isEmpty()) {
            squad.add(ModEntities.MYCELIAL_STALKER.get());
            squad.add(ModEntities.CHITIN_BRUTE.get());
        }
        return squad;
    }

    private static double computeSiegePromotionDelta(
            @org.jetbrains.annotations.Nullable ServerPlayer nearestPlayer,
            PostMatriarchExpeditionRules.ExpeditionDimensionHazard hazard,
            EcosystemSynergyEngine.DeceptionSiegeModifiers deceptionMods) {
        double delta = deceptionMods.elitePromotionDelta();
        if (nearestPlayer != null) {
            PlayerDiplomacyData dip = nearestPlayer.getData(ModAttachments.DIPLOMACY);
            var dipMods = EcosystemSynergyEngine.computeDiplomacySiegeModifiers(
                    dip.getReputation(HiveStrain.AMBER), dip.getReputation(HiveStrain.CRIMSON));
            var mutMods = EcosystemSynergyEngine.computeMutagenExpeditionModifiers(
                    nearestPlayer.getData(ModAttachments.SYMBIOSIS).encodeMask(), hazard);
            delta += dipMods.elitePromotionDelta() + mutMods.elitePromotionDelta();
        }
        return delta;
    }

    @org.jetbrains.annotations.Nullable
    private static MycelialChimeraEntity findNearbyChimera(ServerLevel level, BlockPos enclavePos) {
        return level
                .getEntitiesOfClass(
                        MycelialChimeraEntity.class,
                        new AABB(enclavePos).inflate(EcosystemSynergyEngine.CHIMERA_FIELD_RADIUS),
                        MycelialChimeraEntity::isAlive)
                .stream()
                .findFirst()
                .orElse(null);
    }

    private static List<UUID> spawnSiegeAttackers(
            ServerLevel level,
            BlockPos enclavePos,
            HiveMindSavedData hive,
            List<EntityType<? extends MycelialMob>> squad,
            PostMatriarchExpeditionRules.ExpeditionDimensionHazard hazard,
            double synergyPromoDelta,
            EcosystemSynergyEngine.DeceptionSiegeModifiers deceptionMods,
            @org.jetbrains.annotations.Nullable ServerPlayer nearestPlayer,
            @org.jetbrains.annotations.Nullable MycelialChimeraEntity nearbyChimera) {
        int targetSize = Math.min(3, Math.max(2, squad.size()));
        List<UUID> attackers = new ArrayList<>();
        for (int i = 0; i < targetSize; i++) {
            MycelialMob mob = squad.get(i % squad.size()).create(level);
            if (mob != null
                    && trySpawnSingleSiegeAttacker(
                            level,
                            enclavePos,
                            mob,
                            hive,
                            hazard,
                            synergyPromoDelta,
                            deceptionMods,
                            attackers.isEmpty(),
                            nearestPlayer,
                            nearbyChimera)) {
                attackers.add(mob.getUUID());
            }
        }
        return attackers;
    }

    private static boolean trySpawnSingleSiegeAttacker(
            ServerLevel level,
            BlockPos enclavePos,
            MycelialMob mob,
            HiveMindSavedData hive,
            PostMatriarchExpeditionRules.ExpeditionDimensionHazard hazard,
            double synergyPromoDelta,
            EcosystemSynergyEngine.DeceptionSiegeModifiers deceptionMods,
            boolean firstAttacker,
            @org.jetbrains.annotations.Nullable ServerPlayer nearestPlayer,
            @org.jetbrains.annotations.Nullable MycelialChimeraEntity nearbyChimera) {
        double promoChance = Math.max(
                0.0D,
                Math.min(
                        0.95D,
                        PostMatriarchExpeditionRules.computeSiegePromotionChance(0.15D, hazard) + synergyPromoDelta));
        for (int attempt = 0; attempt < 24; attempt++) {
            int dx = attempt == 23 ? 0 : level.random.nextIntBetweenInclusive(-6, 6);
            int dz = attempt == 23 ? 0 : level.random.nextIntBetweenInclusive(-6, 6);
            if (tryPlaceSiegeAttackerColumn(
                    level,
                    enclavePos,
                    mob,
                    hive,
                    promoChance,
                    deceptionMods,
                    firstAttacker,
                    nearestPlayer,
                    nearbyChimera,
                    dx,
                    dz,
                    attempt < 20)) {
                return true;
            }
        }
        return false;
    }

    private static boolean tryPlaceSiegeAttackerColumn(
            ServerLevel level,
            BlockPos enclavePos,
            MycelialMob mob,
            HiveMindSavedData hive,
            double promoChance,
            EcosystemSynergyEngine.DeceptionSiegeModifiers deceptionMods,
            boolean firstAttacker,
            @org.jetbrains.annotations.Nullable ServerPlayer nearestPlayer,
            @org.jetbrains.annotations.Nullable MycelialChimeraEntity nearbyChimera,
            int dx,
            int dz,
            boolean requireSturdyFloor) {
        for (int dy = 3; dy >= -2; dy--) {
            BlockPos at = enclavePos.offset(dx, dy, dz);
            if (!canPlaceSiegeMobAt(level, mob, at, requireSturdyFloor)) {
                continue;
            }
            prepareAndTargetSiegeMob(
                    level, mob, at, hive, promoChance, deceptionMods, firstAttacker, nearestPlayer, nearbyChimera);
            if (level.addFreshEntity(mob)) {
                return true;
            }
        }
        return false;
    }

    private static boolean canPlaceSiegeMobAt(
            ServerLevel level, MycelialMob mob, BlockPos at, boolean requireSturdyFloor) {
        if (!level.isLoaded(at)) {
            return false;
        }
        if (requireSturdyFloor && !level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP)) {
            return false;
        }
        mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360.0F, 0.0F);
        return level.noCollision(mob);
    }

    private static void prepareAndTargetSiegeMob(
            ServerLevel level,
            MycelialMob mob,
            BlockPos at,
            HiveMindSavedData hive,
            double promoChance,
            EcosystemSynergyEngine.DeceptionSiegeModifiers deceptionMods,
            boolean firstAttacker,
            @org.jetbrains.annotations.Nullable ServerPlayer nearestPlayer,
            @org.jetbrains.annotations.Nullable MycelialChimeraEntity nearbyChimera) {
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
        HiveWaveDirector.prepareWaveMob(mob, hive, level.random, promoChance);
        mob.setPersistenceRequired();
        if (firstAttacker && deceptionMods.initialDesyncTicks() > 0) {
            mob.triggerDesync(deceptionMods.initialDesyncTicks());
        }
        if (nearestPlayer != null && mob.canAttack(nearestPlayer)) {
            mob.setTarget(nearestPlayer);
        } else if (firstAttacker && nearbyChimera != null && mob.canAttack(nearbyChimera)) {
            mob.setTarget(nearbyChimera);
        }
    }

    private static void applySiegeStartEpigenetics(
            ServerLevel level,
            BlockPos enclavePos,
            long now,
            EcosystemSynergyEngine.DeceptionSiegeModifiers deceptionMods,
            @org.jetbrains.annotations.Nullable MycelialChimeraEntity nearbyChimera) {
        if (deceptionMods.triggersCognitiveBacklash()) {
            DimensionalHomeostasisSavedData.get(level)
                    .addStress(
                            new ChunkPos(enclavePos),
                            EcosystemSynergyEngine.DECEPTION_BACKLASH_HOMEOSTASIS_STRESS,
                            now);
            ChunkEpigeneticsData.recordSporeActivity(
                    level, enclavePos, EcosystemSynergyEngine.DECEPTION_BACKLASH_SPORE_SURGE);
            level.sendParticles(
                    ModParticles.SPORE_CLOUD.get(),
                    enclavePos.getX() + 0.5,
                    enclavePos.getY() + 1.1,
                    enclavePos.getZ() + 0.5,
                    12,
                    0.7,
                    0.4,
                    0.7,
                    0.03);
        }
        if (nearbyChimera != null) {
            ChunkEpigeneticsData.recordSporeActivity(
                    level, enclavePos, EcosystemSynergyEngine.CHIMERA_SIGNATURE_SPORE_SURGE);
        }
    }

    private static void dispatchSiegeColonyOrderAndBroadcast(ServerLevel level, BlockPos enclavePos, long now) {
        SovereignColonySavedData colonySaved = SovereignColonySavedData.get(level);
        SovereignColonyData colony = colonySaved.findNearestColony(enclavePos, null, 192.0D);
        if (colony != null) {
            colony.getOrderBoard().postOrRefreshOrder(ColonyOrder.OrderType.DEFEND_THREAT, enclavePos, 95, now);
            colonySaved.setDirty();
        }
        level.playSound(null, enclavePos, ModSounds.HIVE_THREAT_MILESTONE.get(), SoundSource.HOSTILE, 1.0F, 0.8F);
        level.sendParticles(
                ModParticles.SPORE_CLOUD.get(),
                enclavePos.getX() + 0.5,
                enclavePos.getY() + 1.0,
                enclavePos.getZ() + 0.5,
                28,
                1.2,
                0.8,
                1.2,
                0.04);
        JuiceCuePayload.sendToNearbyPlayers(
                level,
                Vec3.atCenterOf(enclavePos),
                64.0D,
                UxJuiceEngine.JuiceCueType.BOSS_TELEGRAPH,
                1.0F,
                Vec3.atCenterOf(enclavePos));
        for (ServerPlayer player : level.players()) {
            player.sendSystemMessage(Component.translatable(
                            "message.mycelialmind.expedition_siege_started",
                            enclavePos.getX(),
                            enclavePos.getY(),
                            enclavePos.getZ())
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        }
    }

    private static void tickActiveEnclaveSiege(ServerLevel level, PostMatriarchExpeditionData data) {
        if (!data.isSiegeActive()) {
            return;
        }
        boolean resolved = false;
        for (UUID attacker : data.getSiegeAttackers()) {
            var entity = level.getEntity(attacker);
            if (entity instanceof MycelialMob mob && (!mob.isAlive() || mob.isAlliedEscortActive())) {
                resolved |= data.resolveSiegeAttacker(attacker);
            }
        }
        if (data.getSiegeAttackers().isEmpty()) {
            completeSiegeRepelled(level, data);
            return;
        }
        long now = level.getGameTime();
        if (now - data.getSiegeStartedGameTime() >= PostMatriarchExpeditionRules.SIEGE_MAX_DURATION_TICKS) {
            BlockPos lostTarget = data.getSiegeTargetPos();
            discardRetiredLoadedAttackers(level, data.abortOrExpireSiege(now));
            if (lostTarget != null) {
                data.adjustEnclaveStability(lostTarget, PostMatriarchExpeditionRules.SIEGE_TIMEOUT_STABILITY_PENALTY);
                JuiceCuePayload.sendToNearbyPlayers(
                        level,
                        Vec3.atCenterOf(lostTarget),
                        48.0D,
                        UxJuiceEngine.JuiceCueType.AMBUSH_ALERT,
                        0.9F,
                        Vec3.atCenterOf(lostTarget));
                for (ServerPlayer player : level.players()) {
                    player.sendSystemMessage(Component.translatable(
                                    "message.mycelialmind.expedition_siege_expired",
                                    lostTarget.getX(),
                                    lostTarget.getY(),
                                    lostTarget.getZ())
                            .withStyle(ChatFormatting.YELLOW));
                }
            }
            sync(level);
            return;
        }
        if (resolved) {
            sync(level);
        }
    }

    public static int disruptActiveSiegeByDialect(ServerLevel level, SovereignColonyData colony, BlockPos callPos) {
        if (level == null || colony == null || callPos == null || !isExpeditionDimension(level.dimension())) {
            return 0;
        }
        PostMatriarchExpeditionData data = PostMatriarchExpeditionData.get(level);
        if (!data.isSiegeActive()
                || data.getSiegeTargetPos() == null
                || data.getSiegeTargetPos().distSqr(callPos) > 32.0D * 32.0D) {
            return 0;
        }
        long now = level.getGameTime();
        Map<BlockPos, Long> disruptions =
                LAST_DIALECT_SIEGE_DISRUPTION.computeIfAbsent(level, ignored -> new HashMap<>());
        long last = disruptions.getOrDefault(callPos, 0L);
        if (!EcosystemSynergyEngine.canDisruptSiegeByDialect(
                ColonySymbioticResonance.isAcousticCautionActive(level, colony, now), last, now)) {
            return 0;
        }
        int disrupted = 0;
        for (MycelialMob mob : level.getEntitiesOfClass(
                MycelialMob.class,
                new AABB(callPos).inflate(EcosystemSynergyEngine.DIALECT_SIEGE_DISRUPTION_RADIUS),
                m -> m.isAlive() && data.getSiegeAttackers().contains(m.getUUID()))) {
            mob.triggerDesync(EcosystemSynergyEngine.DIALECT_SIEGE_DESYNC_TICKS);
            disrupted++;
        }
        if (disrupted > 0) {
            if (disruptions.size() > 1024) {
                disruptions.clear();
            }
            disruptions.put(callPos.immutable(), now);
            level.sendParticles(
                    ModParticles.SYNAPSE_SPARK.get(),
                    callPos.getX() + 0.5D,
                    callPos.getY() + 1.1D,
                    callPos.getZ() + 0.5D,
                    12,
                    0.5D,
                    0.4D,
                    0.5D,
                    0.04D);
            level.playSound(null, callPos, ModSounds.SYNAPTIC_PULSE.get(), SoundSource.BLOCKS, 0.9F, 1.35F);
            JuiceCuePayload.sendToNearbyPlayers(
                    level,
                    Vec3.atCenterOf(callPos),
                    32.0D,
                    UxJuiceEngine.JuiceCueType.WEAKPOINT_CRIT,
                    0.75F,
                    Vec3.atCenterOf(callPos));
        }
        return disrupted;
    }

    private static int blessNearbyChimeras(ServerLevel level, BlockPos center) {
        int blessed = 0;
        for (MycelialChimeraEntity chimera : level.getEntitiesOfClass(
                MycelialChimeraEntity.class,
                new AABB(center).inflate(EcosystemSynergyEngine.CHIMERA_FIELD_RADIUS),
                MycelialChimeraEntity::isAlive)) {
            chimera.heal(EcosystemSynergyEngine.CHIMERA_COMPLETION_HEAL);
            chimera.addEffect(new MobEffectInstance(
                    MobEffects.REGENERATION, EcosystemSynergyEngine.CHIMERA_COMPLETION_REGEN_TICKS, 0));
            level.sendParticles(
                    ModParticles.BIO_LUME.get(),
                    chimera.getX(),
                    chimera.getY() + 0.8D,
                    chimera.getZ(),
                    10,
                    0.35D,
                    0.35D,
                    0.35D,
                    0.03D);
            blessed++;
        }
        return blessed;
    }

    public static boolean infuseEnclaveWithSap(ServerLevel level, BlockPos pos, boolean resonantElixir) {
        if (level == null || pos == null || !isExpeditionDimension(level.dimension())) {
            return false;
        }
        PostMatriarchExpeditionData data = PostMatriarchExpeditionData.get(level);
        if (!data.hasCompletedEnclave(pos)) {
            return false;
        }
        int delta = resonantElixir
                ? EcosystemSynergyEngine.RESONANT_ELIXIR_ENCLAVE_STABILITY
                : EcosystemSynergyEngine.ROOT_SAP_ENCLAVE_STABILITY;
        data.adjustEnclaveStability(pos, delta);
        JuiceCuePayload.sendToNearbyPlayers(
                level,
                Vec3.atCenterOf(pos),
                32.0D,
                UxJuiceEngine.JuiceCueType.MYCORRHIZAL_TRAVEL,
                0.55F,
                Vec3.atCenterOf(pos));
        sync(level);
        return true;
    }

    private static ServerPlayer findNearestRealPlayer(ServerLevel level, BlockPos center, double maxDist) {
        double maxSq = maxDist * maxDist;
        return level.players().stream()
                .filter(p -> p.isAlive()
                        && !p.isSpectator()
                        && !(p instanceof FakePlayer)
                        && p.distanceToSqr(center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5) <= maxSq)
                .min(java.util.Comparator.comparingDouble(
                        p -> p.distanceToSqr(center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5)))
                .orElse(null);
    }

    public static void spawnContextualDimensionalReward(
            ServerLevel level,
            BlockPos pos,
            PostMatriarchExpeditionRules.ExpeditionDimensionHazard hazard,
            boolean isSiege,
            boolean bonus) {
        if (level == null || pos == null || level.getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }
        EcosystemSynergyEngine.DimensionalRewardTier tier = EcosystemSynergyEngine.rewardTierForHazard(hazard);
        int count = EcosystemSynergyEngine.computeContextualLootCount(isSiege, bonus);
        List<ItemStack> drops =
                switch (tier) {
                    case CORE_SAMPLE -> {
                        List<ItemStack> list = new ArrayList<>();
                        list.add(new ItemStack(ModItems.GENETIC_SAMPLE.get(), count));
                        if (bonus) {
                            list.add(new ItemStack(ModItems.NEURAL_ECHO_CORE.get(), 1));
                        }
                        yield list;
                    }
                    case OVERWORLD_SAP -> List.of(
                            new ItemStack(ModItems.ROOT_SAP_VIAL.get(), count),
                            new ItemStack(ModItems.MYCELIAL_BIOMASS.get(), count * 2));
                    case NETHER_RESIN -> List.of(
                            new ItemStack(ModItems.ROOT_HEART_RESIN.get(), count),
                            new ItemStack(ModItems.CHITIN_PLATE.get(), count));
                    case END_SYNAPSE -> List.of(
                            new ItemStack(ModItems.SYNAPTIC_CORE.get(), count),
                            new ItemStack(ModItems.LATENT_SPORE.get(), count * 2));
                };
        for (ItemStack drop : drops) {
            ItemEntity item = new ItemEntity(level, pos.getX() + 0.5D, pos.getY() + 0.85D, pos.getZ() + 0.5D, drop);
            item.setDeltaMovement(
                    (level.random.nextDouble() - 0.5D) * 0.14D, 0.22D, (level.random.nextDouble() - 0.5D) * 0.14D);
            level.addFreshEntity(item);
        }
    }

    private static void completeSiegeRepelled(ServerLevel level, PostMatriarchExpeditionData data) {
        BlockPos defended = data.finishSiegeRepelled(level.getGameTime());
        if (defended == null) {
            return;
        }
        var hazard = hazardForDimension(level.dimension());
        int synergyStabilityBonus = 0;
        boolean hostileLootBonus = false;
        ServerPlayer defender = findNearestRealPlayer(level, defended, 64.0D);
        if (defender != null) {
            PlayerDiplomacyData dip = defender.getData(ModAttachments.DIPLOMACY);
            var dipMods = EcosystemSynergyEngine.computeDiplomacySiegeModifiers(
                    dip.getReputation(HiveStrain.AMBER), dip.getReputation(HiveStrain.CRIMSON));
            var mutMods = EcosystemSynergyEngine.computeMutagenExpeditionModifiers(
                    defender.getData(ModAttachments.SYMBIOSIS).encodeMask(), hazard);
            synergyStabilityBonus = dipMods.repelStabilityBonus() + mutMods.repelStabilityBonus();
            hostileLootBonus = dipMods.hostileLootBonus();
        }
        int chimeraBlessings = blessNearbyChimeras(level, defended);
        int chimeraBonus = chimeraBlessings > 0 ? EcosystemSynergyEngine.CHIMERA_SIEGE_REPEL_STABILITY_BONUS : 0;
        data.adjustEnclaveStability(
                defended,
                PostMatriarchExpeditionRules.SIEGE_REPEL_STABILITY_BONUS + synergyStabilityBonus + chimeraBonus);
        for (BlockPos neighbor : data.getConnectedEnclavePositions(defended)) {
            data.adjustEnclaveStability(neighbor, PostMatriarchExpeditionRules.SIEGE_REPEL_NEIGHBOR_BONUS);
        }
        if (level.getDifficulty() != Difficulty.PEACEFUL) {
            spawnContextualDimensionalReward(level, defended, hazard, true, hostileLootBonus);
        }
        SovereignColonySavedData colonySaved = SovereignColonySavedData.get(level);
        SovereignColonyData colony = colonySaved.findNearestColony(defended, null, 192.0D);
        if (colony != null) {
            colony.addDomainXp(20);
            colony.addBiomass(10);
            colony.recalculateMorale();
            colonySaved.setDirty();
        }
        level.playSound(null, defended, ModSounds.PURIFICATION_PYLON_PULSE.get(), SoundSource.BLOCKS, 0.9F, 1.2F);
        level.sendParticles(
                ModParticles.PURIFIER_CROSS.get(),
                defended.getX() + 0.5,
                defended.getY() + 1.0,
                defended.getZ() + 0.5,
                24,
                0.8,
                0.6,
                0.8,
                0.04);
        JuiceCuePayload.sendToNearbyPlayers(
                level,
                Vec3.atCenterOf(defended),
                48.0D,
                UxJuiceEngine.JuiceCueType.RELIC_PULSE,
                1.0F,
                Vec3.atCenterOf(defended));
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(defended.getX() + 0.5, defended.getY() + 0.5, defended.getZ() + 0.5)
                    <= 64.0 * 64.0) {
                ModAdvancements.award(player, ModAdvancements.SIEGE_BREAKER);
            }
            player.sendSystemMessage(Component.translatable(
                            "message.mycelialmind.expedition_siege_repelled",
                            defended.getX(),
                            defended.getY(),
                            defended.getZ())
                    .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
        }
        sync(level);
    }

    public static boolean dispatchColonyToEnclave(ServerPlayer player, ServerLevel deepLevel, BlockPos enclavePos) {
        if (player == null || deepLevel == null || enclavePos == null || player instanceof FakePlayer) {
            return false;
        }
        PostMatriarchExpeditionData data = PostMatriarchExpeditionData.get(deepLevel);
        if (!data.hasCompletedEnclave(enclavePos)) {
            return false;
        }
        SovereignColonySavedData colonySaved = SovereignColonySavedData.get(deepLevel);
        SovereignColonyData colony = colonySaved.findNearestColony(enclavePos, player.getUUID(), 192.0D);
        if (colony == null) {
            colony = colonySaved.getAllColonies().stream().findFirst().orElse(null);
        }
        if (colony == null) {
            player.displayClientMessage(
                    Component.translatable("message.mycelialmind.expedition_no_colony_nearby")
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return false;
        }
        colony.getOrderBoard()
                .postOrRefreshOrder(ColonyOrder.OrderType.DEFEND_THREAT, enclavePos, 85, deepLevel.getGameTime());
        colonySaved.setDirty();
        data.adjustEnclaveStability(enclavePos, 12);
        JuiceCuePayload.sendToPlayer(
                player, UxJuiceEngine.JuiceCueType.RELIC_PULSE, 0.75F, Vec3.atCenterOf(enclavePos));
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.expedition_colony_dispatched",
                        enclavePos.getX(),
                        enclavePos.getY(),
                        enclavePos.getZ())
                .withStyle(ChatFormatting.AQUA));
        sync(deepLevel);
        return true;
    }

    private static String outcomeTranslationKey(PostMatriarchExpeditionData.Outcome outcome) {
        return switch (outcome) {
            case GARDEN -> "codex.mycelialmind.expedition.outcome.garden";
            case SYNAPSE -> "codex.mycelialmind.expedition.outcome.synapse";
            default -> "codex.mycelialmind.expedition.outcome.route";
        };
    }

    private static void sync(ServerLevel level) {
        PostMatriarchExpeditionSyncPayload.syncToAll(level);
    }
}
