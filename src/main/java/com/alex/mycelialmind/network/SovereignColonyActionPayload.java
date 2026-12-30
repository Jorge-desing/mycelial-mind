package com.alex.mycelialmind.network;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity;
import com.alex.mycelialmind.colony.ColonyDialectCallDirector;
import com.alex.mycelialmind.colony.ColonyReconstruction;
import com.alex.mycelialmind.colony.ColonyReconstructionStatus;
import com.alex.mycelialmind.colony.ColonySiteHabit;
import com.alex.mycelialmind.colony.ColonySiteMemory;
import com.alex.mycelialmind.colony.ColonyWitnessMemory;
import com.alex.mycelialmind.colony.SovereignColonyData;
import com.alex.mycelialmind.colony.SovereignColonySavedData;
import com.alex.mycelialmind.colony.SymbiontCaste;
import com.alex.mycelialmind.entity.ColonySymbiontEntity;
import com.alex.mycelialmind.hive.ColonyReconstructionDirector;
import com.alex.mycelialmind.registry.ModSounds;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client-to-server control actions for the Sovereign Nexus screen.
 */
public record SovereignColonyActionPayload(
        int action,
        BlockPos nexusPos,
        int param,
        UUID targetWorkerId,
        BlockPos sourceSitePos,
        BlockPos targetSitePos,
        UUID teacherId)
        implements CustomPacketPayload {
    public SovereignColonyActionPayload(
            int action,
            BlockPos nexusPos,
            int param,
            UUID targetWorkerId,
            BlockPos sourceSitePos,
            BlockPos targetSitePos) {
        this(action, nexusPos, param, targetWorkerId, sourceSitePos, targetSitePos, ZERO_UUID);
    }

    public static final int ACTION_INCUBATE = 1;
    public static final int ACTION_UPGRADE_TIER = 2;
    public static final int ACTION_RECALL_ALL = 3;
    public static final int ACTION_CYCLE_WORKER_CASTE = 4;
    public static final int ACTION_TOGGLE_WORKER_STANDBY = 5;
    public static final int ACTION_REQUEST_SYNC = 6;
    public static final int ACTION_ADOPT_SITE_MEMORY = 7;
    public static final int ACTION_FORGET_SITE_MEMORY = 8;
    public static final int ACTION_TEACH_SITE_MEMORY = 9;
    public static final int ACTION_CANCEL_MEMORY_TRANSFER = 10;
    public static final int ACTION_SET_RECONSTRUCTION_SUCCESSOR = 11;
    public static final int ACTION_CALL_RECONSTRUCTION_WITNESS = 12;
    public static final int ACTION_ABANDON_RECONSTRUCTION = 13;
    public static final int ACTION_START_DIALECT_LESSON = 14;
    public static final int ACTION_CANCEL_DIALECT_LESSON = 15;
    public static final int ACTION_CLEAR_DIALECT_CALL = 16;

    private static final UUID ZERO_UUID = new UUID(0L, 0L);

    public static final Type<SovereignColonyActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "sovereign_colony_action"));

    public static final StreamCodec<ByteBuf, SovereignColonyActionPayload> STREAM_CODEC =
            NeoForgeStreamCodecs.composite(
                    ByteBufCodecs.VAR_INT,
                    SovereignColonyActionPayload::action,
                    BlockPos.STREAM_CODEC,
                    SovereignColonyActionPayload::nexusPos,
                    ByteBufCodecs.VAR_INT,
                    SovereignColonyActionPayload::param,
                    NetworkCodecSupport.UUID_CODEC,
                    SovereignColonyActionPayload::targetWorkerId,
                    BlockPos.STREAM_CODEC,
                    SovereignColonyActionPayload::sourceSitePos,
                    BlockPos.STREAM_CODEC,
                    SovereignColonyActionPayload::targetSitePos,
                    NetworkCodecSupport.UUID_CODEC,
                    SovereignColonyActionPayload::teacherId,
                    SovereignColonyActionPayload::new);

    public static void sendToServer(int action, BlockPos nexusPos, int param, UUID workerId) {
        PacketDistributor.sendToServer(new SovereignColonyActionPayload(
                action,
                nexusPos != null ? nexusPos : BlockPos.ZERO,
                param,
                workerId != null ? workerId : ZERO_UUID,
                BlockPos.ZERO,
                BlockPos.ZERO));
    }

    public static void sendMemoryAction(int action, BlockPos nexusPos, BlockPos sourceSitePos, BlockPos targetSitePos) {
        PacketDistributor.sendToServer(new SovereignColonyActionPayload(
                action,
                nexusPos != null ? nexusPos : BlockPos.ZERO,
                0,
                ZERO_UUID,
                sourceSitePos != null ? sourceSitePos : BlockPos.ZERO,
                targetSitePos != null ? targetSitePos : BlockPos.ZERO));
    }

    public static void sendReconstructionAction(
            int action,
            BlockPos nexusPos,
            BlockPos ruinedSite,
            BlockPos successorSite,
            UUID witnessId,
            ColonyWitnessMemory.Type memoryType) {
        PacketDistributor.sendToServer(new SovereignColonyActionPayload(
                action,
                nexusPos != null ? nexusPos : BlockPos.ZERO,
                memoryType != null ? memoryType.ordinal() : 0,
                witnessId != null ? witnessId : ZERO_UUID,
                ruinedSite != null ? ruinedSite : BlockPos.ZERO,
                successorSite != null ? successorSite : BlockPos.ZERO));
    }

    public static void sendDialectLesson(
            BlockPos nexus,
            BlockPos source,
            BlockPos target,
            UUID apprentice,
            UUID teacher,
            int meaning,
            int call,
            boolean coinage) {
        int param = meaning | (call << 2) | (coinage ? 64 : 0);
        PacketDistributor.sendToServer(new SovereignColonyActionPayload(
                ACTION_START_DIALECT_LESSON, nexus, param, apprentice, source, target, teacher));
    }

    public static void handleOnServer(SovereignColonyActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        context.enqueueWork(() -> applyOnServer(payload, player));
    }

    /** Executes the same validated action on the server thread, including progression checks. */
    public static void applyOnServer(SovereignColonyActionPayload payload, ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos nexusPos = payload.nexusPos();
        if (!level.isLoaded(nexusPos) || player.blockPosition().distSqr(nexusPos) > 128.0D * 128.0D) {
            return;
        }
        if (!(level.getBlockEntity(nexusPos) instanceof SovereignNexusBlockEntity nexus)) {
            return;
        }
        if (!SovereignNexusBlockEntity.isColonyActive(level, nexusPos) && !creativeBypass(player)) {
            return;
        }
        boolean creativeBypass = creativeBypass(player);
        if (creativeBypass) {
            nexus.enableAdministrativeOverride(level);
        }
        SovereignColonyData colony = nexus.getOrCreateColony(level);
        boolean isOwner = player.getUUID().equals(colony.getOwnerId());
        boolean canManageBasic = colony.getOwnerId() == null || isOwner || creativeBypass;
        if (!dispatchBasicColonyAction(payload, level, player, nexus, canManageBasic) && isOwner) {
            dispatchOwnerColonyAction(payload, level, player, colony);
        }
        nexus.syncLiveWorkers(level, colony);
        SovereignColonySyncPayload.syncToPlayer(player, nexusPos, false);
    }

    private static boolean creativeBypass(ServerPlayer player) {
        return player.isCreative() || player.getAbilities().instabuild;
    }

    private static boolean dispatchBasicColonyAction(
            SovereignColonyActionPayload payload,
            ServerLevel level,
            ServerPlayer player,
            SovereignNexusBlockEntity nexus,
            boolean canManageBasic) {
        switch (payload.action()) {
            case ACTION_INCUBATE -> {
                if (canManageBasic) {
                    nexus.incubateSymbiont(level, player, SymbiontCaste.fromIndex(payload.param()), false);
                }
            }
            case ACTION_UPGRADE_TIER -> {
                if (canManageBasic) {
                    nexus.upgradeTier(level, player, false);
                }
            }
            case ACTION_RECALL_ALL -> {
                if (canManageBasic) {
                    nexus.recallAllWorkers(level);
                }
            }
            case ACTION_CYCLE_WORKER_CASTE -> {
                if (canManageBasic) {
                    cycleWorkerCaste(payload, level, nexus);
                }
            }
            case ACTION_TOGGLE_WORKER_STANDBY -> {
                if (canManageBasic) {
                    nexus.toggleWorkerStandby(level, payload.targetWorkerId());
                }
            }
            case ACTION_REQUEST_SYNC -> {}
            default -> {
                return false;
            }
        }
        return true;
    }

    private static void cycleWorkerCaste(
            SovereignColonyActionPayload payload, ServerLevel level, SovereignNexusBlockEntity nexus) {
        if (level.getEntity(payload.targetWorkerId()) instanceof ColonySymbiontEntity worker) {
            nexus.setWorkerCaste(
                    level, payload.targetWorkerId(), worker.getCaste().next());
        }
    }

    private static void dispatchOwnerColonyAction(
            SovereignColonyActionPayload payload, ServerLevel level, ServerPlayer player, SovereignColonyData colony) {
        switch (payload.action()) {
            case ACTION_ADOPT_SITE_MEMORY -> handleAdoptSiteMemory(payload, level, colony);
            case ACTION_FORGET_SITE_MEMORY -> handleForgetSiteMemory(payload, level, colony);
            case ACTION_TEACH_SITE_MEMORY -> handleTeachSiteMemory(payload, level, colony);
            case ACTION_CANCEL_MEMORY_TRANSFER -> handleCancelMemoryTransfer(level, colony);
            case ACTION_SET_RECONSTRUCTION_SUCCESSOR -> handleSetReconstructionSuccessor(payload, level, colony);
            case ACTION_CALL_RECONSTRUCTION_WITNESS -> handleCallReconstructionWitness(payload, level, player, colony);
            case ACTION_ABANDON_RECONSTRUCTION -> handleAbandonReconstruction(payload, level, colony);
            case ACTION_START_DIALECT_LESSON -> handleStartDialectLesson(payload, level, player, colony);
            case ACTION_CANCEL_DIALECT_LESSON -> handleCancelDialectLesson(level, colony);
            case ACTION_CLEAR_DIALECT_CALL -> handleClearDialectCall(payload, level, colony);
            default -> {}
        }
    }

    private static void handleAdoptSiteMemory(
            SovereignColonyActionPayload payload, ServerLevel level, SovereignColonyData colony) {
        ColonySiteMemory memory = colony.getSiteMemory(payload.sourceSitePos());
        if (memory != null && memory.adoptTrialHabit()) {
            SovereignColonySavedData.get(level).setDirty();
        }
    }

    private static void handleForgetSiteMemory(
            SovereignColonyActionPayload payload, ServerLevel level, SovereignColonyData colony) {
        ColonySiteMemory memory = colony.getSiteMemory(payload.sourceSitePos());
        if (memory == null) {
            return;
        }
        memory.forget();
        SovereignColonyData.MemoryTransferSnapshot transfer = colony.getMemoryTransferSnapshot();
        if (transfer != null
                && (transfer.sourcePos().equals(payload.sourceSitePos())
                        || transfer.targetPos().equals(payload.sourceSitePos()))) {
            colony.cancelMemoryTransfer();
        }
        SovereignColonySavedData.get(level).setDirty();
    }

    private static void handleTeachSiteMemory(
            SovereignColonyActionPayload payload, ServerLevel level, SovereignColonyData colony) {
        if (colony.startMemoryTransfer(payload.sourceSitePos(), payload.targetSitePos(), level.getGameTime())) {
            SovereignColonySavedData.get(level).setDirty();
        }
    }

    private static void handleCancelMemoryTransfer(ServerLevel level, SovereignColonyData colony) {
        if (colony.getMemoryTransferSnapshot() != null) {
            colony.cancelMemoryTransfer();
            SovereignColonySavedData.get(level).setDirty();
        }
    }

    private static void handleSetReconstructionSuccessor(
            SovereignColonyActionPayload payload, ServerLevel level, SovereignColonyData colony) {
        if (colony.setReconstructionSuccessor(payload.sourceSitePos(), payload.targetSitePos())) {
            SovereignColonySavedData.get(level).setDirty();
        }
    }

    private static void handleAbandonReconstruction(
            SovereignColonyActionPayload payload, ServerLevel level, SovereignColonyData colony) {
        if (colony.abandonReconstruction(payload.sourceSitePos())) {
            SovereignColonySavedData.get(level).setDirty();
        }
    }

    private static void handleCallReconstructionWitness(
            SovereignColonyActionPayload payload, ServerLevel level, ServerPlayer player, SovereignColonyData colony) {
        ColonyWitnessMemory.Type type = ColonyWitnessMemory.Type.fromIndex(payload.param());
        ColonyReconstruction entry = colony.getReconstruction(payload.sourceSitePos());
        ColonyWitnessMemory memory =
                type == null ? null : colony.getWitnessMemory(payload.targetWorkerId(), payload.sourceSitePos(), type);
        if (entry == null || memory == null) {
            return;
        }
        ColonyReconstructionStatus status =
                ColonyReconstructionDirector.getCandidateStatus(level, colony, entry, memory);
        if (isReconstructionWitnessCallable(status)
                && colony.beginReconstructionTrip(payload.sourceSitePos(), payload.targetWorkerId(), type)) {
            SovereignColonySavedData.get(level).setDirty();
        } else {
            player.displayClientMessage(
                    Component.translatable(
                            "message.mycelialmind.colony.reconstruction_unavailable",
                            Component.translatable(status.translationKey())),
                    true);
        }
    }

    private static boolean isReconstructionWitnessCallable(ColonyReconstructionStatus status) {
        return status == ColonyReconstructionStatus.READY
                || status == ColonyReconstructionStatus.NO_PATH
                || status == ColonyReconstructionStatus.HABIT_ALREADY_PRESENT;
    }

    private static void handleStartDialectLesson(
            SovereignColonyActionPayload payload, ServerLevel level, ServerPlayer player, SovereignColonyData colony) {
        int meaningIndex = payload.param() & 3;
        int call = (payload.param() >> 2) & 15;
        boolean coinage = (payload.param() & 64) != 0;
        ColonySiteHabit meaning = ColonySiteHabit.fromIndex(meaningIndex);
        if (colony.startDialectLesson(
                payload.sourceSitePos(),
                payload.targetSitePos(),
                meaning,
                call,
                payload.targetWorkerId(),
                payload.teacherId(),
                coinage)) {
            SovereignColonySavedData.get(level).setDirty();
            return;
        }
        ColonySiteHabit conflict =
                resolveDialectConflict(colony, payload.sourceSitePos(), payload.targetSitePos(), meaning, call);
        player.displayClientMessage(
                conflict == ColonySiteHabit.NONE
                        ? Component.translatable("message.mycelialmind.colony.dialect_unavailable")
                        : Component.translatable(
                                "message.mycelialmind.colony.dialect_conflict",
                                Component.translatable(meaning.translationKey()),
                                Component.translatable(conflict.translationKey())),
                true);
        if (conflict != ColonySiteHabit.NONE) {
            level.playSound(
                    null,
                    payload.sourceSitePos(),
                    ModSounds.COLONY_DIALECT_CONFLICT.get(),
                    SoundSource.BLOCKS,
                    0.78F,
                    0.96F);
        }
    }

    private static ColonySiteHabit resolveDialectConflict(
            SovereignColonyData colony, BlockPos sourcePos, BlockPos targetPos, ColonySiteHabit meaning, int call) {
        var sourceDialect = colony.getDialect(sourcePos);
        var targetDialect = colony.getDialect(targetPos);
        ColonySiteHabit sourceMeaning =
                sourceDialect == null ? ColonySiteHabit.NONE : sourceDialect.meaningForCall(call);
        ColonySiteHabit targetMeaning =
                targetDialect == null ? ColonySiteHabit.NONE : targetDialect.meaningForCall(call);
        if (targetMeaning != meaning && targetMeaning != ColonySiteHabit.NONE) {
            return targetMeaning;
        }
        return sourceMeaning != meaning ? sourceMeaning : ColonySiteHabit.NONE;
    }

    private static void handleCancelDialectLesson(ServerLevel level, SovereignColonyData colony) {
        if (colony.getDialectLesson() == null) {
            return;
        }
        var cancelled = colony.getDialectLesson();
        colony.cancelDialectLesson();
        SovereignColonySavedData.get(level).setDirty();
        ColonyDialectCallDirector.notifyNearbyPlayers(
                level,
                cancelled.source(),
                Component.translatable(
                        "message.mycelialmind.colony.dialect_cancelled",
                        Component.translatable(cancelled.meaning().translationKey())));
    }

    private static void handleClearDialectCall(
            SovereignColonyActionPayload payload, ServerLevel level, SovereignColonyData colony) {
        if (!colony.clearDialectCall(payload.sourceSitePos(), payload.param())) {
            return;
        }
        SovereignColonySavedData.get(level).setDirty();
        level.playSound(
                null,
                payload.sourceSitePos(),
                ModSounds.COLONY_DIALECT_CONFLICT.get(),
                SoundSource.BLOCKS,
                0.72F,
                1.12F);
        ColonyDialectCallDirector.notifyNearbyPlayers(
                level,
                payload.sourceSitePos(),
                Component.translatable(
                        "message.mycelialmind.colony.dialect_cleared",
                        (payload.param() / 3) + 1,
                        (payload.param() % 3) + 1));
    }

    public static void sendClearDialectCall(BlockPos nexusPos, BlockPos sitePos, int call) {
        PacketDistributor.sendToServer(new SovereignColonyActionPayload(
                ACTION_CLEAR_DIALECT_CALL,
                nexusPos == null ? BlockPos.ZERO : nexusPos,
                call,
                ZERO_UUID,
                sitePos == null ? BlockPos.ZERO : sitePos,
                BlockPos.ZERO));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
