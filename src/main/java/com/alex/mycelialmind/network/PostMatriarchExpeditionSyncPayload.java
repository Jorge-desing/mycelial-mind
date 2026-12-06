package com.alex.mycelialmind.network;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.hive.HiveMindSavedData;
import com.alex.mycelialmind.hive.PostMatriarchExpeditionData;
import com.alex.mycelialmind.hive.PostMatriarchExpeditionRules;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.world.DimensionalHomeostasisDirector;
import com.alex.mycelialmind.world.DimensionalHomeostasisEngine;
import com.alex.mycelialmind.world.DimensionalHomeostasisSavedData;
import com.alex.mycelialmind.world.PurificationZoneTracker;
import io.netty.buffer.ByteBuf;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Syncs the shared expedition and recovered enclave markers from the deep dimension. */
public record PostMatriarchExpeditionSyncPayload(
        boolean unlocked,
        boolean active,
        long activePos,
        int outcomeId,
        int palette,
        int progress,
        int linkedFlora,
        int siteStress,
        int siteFlags,
        BlockPos defensePylon,
        boolean pulseInProgress,
        int attackersRemaining,
        List<Marker> enclaves,
        int synapseSamples,
        int counterMeasureId,
        boolean triadActive,
        int directiveId,
        boolean directiveFailed,
        int directiveRemainingSeconds,
        int corridorCount,
        boolean siegeActive,
        BlockPos siegePos,
        int siegeAttackersRemaining,
        int dimensionHazardId,
        int anchoredDimensionMask)
        implements CustomPacketPayload {
    public PostMatriarchExpeditionSyncPayload {
        enclaves = enclaves == null ? List.of() : List.copyOf(enclaves);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private boolean unlocked;
        private boolean active;
        private long activePos;
        private int outcomeId;
        private int palette;
        private int progress;
        private int linkedFlora;
        private int siteStress;
        private int siteFlags;
        private BlockPos defensePylon;
        private boolean pulseInProgress;
        private int attackersRemaining;
        private List<Marker> enclaves = List.of();
        private int synapseSamples;
        private int counterMeasureId;
        private boolean triadActive;
        private int directiveId;
        private boolean directiveFailed;
        private int directiveRemainingSeconds;
        private int corridorCount;
        private boolean siegeActive;
        private BlockPos siegePos;
        private int siegeAttackersRemaining;
        private int dimensionHazardId;
        private int anchoredDimensionMask;

        private Builder() {}

        public Builder unlocked(boolean unlocked) {
            this.unlocked = unlocked;
            return this;
        }

        public Builder active(boolean active) {
            this.active = active;
            return this;
        }

        public Builder activePos(long activePos) {
            this.activePos = activePos;
            return this;
        }

        public Builder outcomeId(int outcomeId) {
            this.outcomeId = outcomeId;
            return this;
        }

        public Builder palette(int palette) {
            this.palette = palette;
            return this;
        }

        public Builder progress(int progress) {
            this.progress = progress;
            return this;
        }

        public Builder linkedFlora(int linkedFlora) {
            this.linkedFlora = linkedFlora;
            return this;
        }

        public Builder siteStress(int siteStress) {
            this.siteStress = siteStress;
            return this;
        }

        public Builder siteFlags(int siteFlags) {
            this.siteFlags = siteFlags;
            return this;
        }

        public Builder defensePylon(BlockPos defensePylon) {
            this.defensePylon = defensePylon;
            return this;
        }

        public Builder pulseInProgress(boolean pulseInProgress) {
            this.pulseInProgress = pulseInProgress;
            return this;
        }

        public Builder attackersRemaining(int attackersRemaining) {
            this.attackersRemaining = attackersRemaining;
            return this;
        }

        public Builder enclaves(List<Marker> enclaves) {
            this.enclaves = enclaves != null ? enclaves : List.of();
            return this;
        }

        public Builder synapseSamples(int synapseSamples) {
            this.synapseSamples = synapseSamples;
            return this;
        }

        public Builder counterMeasureId(int counterMeasureId) {
            this.counterMeasureId = counterMeasureId;
            return this;
        }

        public Builder triadActive(boolean triadActive) {
            this.triadActive = triadActive;
            return this;
        }

        public Builder directiveId(int directiveId) {
            this.directiveId = directiveId;
            return this;
        }

        public Builder directiveFailed(boolean directiveFailed) {
            this.directiveFailed = directiveFailed;
            return this;
        }

        public Builder directiveRemainingSeconds(int directiveRemainingSeconds) {
            this.directiveRemainingSeconds = directiveRemainingSeconds;
            return this;
        }

        public Builder corridorCount(int corridorCount) {
            this.corridorCount = corridorCount;
            return this;
        }

        public Builder siegeActive(boolean siegeActive) {
            this.siegeActive = siegeActive;
            return this;
        }

        public Builder siegePos(BlockPos siegePos) {
            this.siegePos = siegePos;
            return this;
        }

        public Builder siegeAttackersRemaining(int siegeAttackersRemaining) {
            this.siegeAttackersRemaining = siegeAttackersRemaining;
            return this;
        }

        public Builder dimensionHazardId(int dimensionHazardId) {
            this.dimensionHazardId = dimensionHazardId;
            return this;
        }

        public Builder anchoredDimensionMask(int anchoredDimensionMask) {
            this.anchoredDimensionMask = anchoredDimensionMask;
            return this;
        }

        public PostMatriarchExpeditionSyncPayload build() {
            return new PostMatriarchExpeditionSyncPayload(
                    unlocked,
                    active,
                    activePos,
                    outcomeId,
                    palette,
                    progress,
                    linkedFlora,
                    siteStress,
                    siteFlags,
                    defensePylon,
                    pulseInProgress,
                    attackersRemaining,
                    enclaves,
                    synapseSamples,
                    counterMeasureId,
                    triadActive,
                    directiveId,
                    directiveFailed,
                    directiveRemainingSeconds,
                    corridorCount,
                    siegeActive,
                    siegePos,
                    siegeAttackersRemaining,
                    dimensionHazardId,
                    anchoredDimensionMask);
        }
    }

    public static final int TIDE = 1;
    public static final int ACID = 2;
    public static final int PYLON_SMOTHERED = 4;
    public static final int PYLON_MISSING = 8;
    public static final int SITE_UNLOADED = 16;
    public static final Type<PostMatriarchExpeditionSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "post_matriarch_expedition_sync"));

    private static final int MAX_ENCLAVE_MARKERS = 128;
    private static final StreamCodec<ByteBuf, List<Marker>> MARKERS_CODEC = NetworkCodecSupport.strictBoundedListCodec(
            MAX_ENCLAVE_MARKERS, "recovered enclave markers", Marker.STREAM_CODEC);

    public static final StreamCodec<ByteBuf, PostMatriarchExpeditionSyncPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public PostMatriarchExpeditionSyncPayload decode(ByteBuf buffer) {
            return new PostMatriarchExpeditionSyncPayload(
                    ByteBufCodecs.BOOL.decode(buffer),
                    ByteBufCodecs.BOOL.decode(buffer),
                    ByteBufCodecs.VAR_LONG.decode(buffer),
                    ByteBufCodecs.VAR_INT.decode(buffer),
                    ByteBufCodecs.VAR_INT.decode(buffer),
                    ByteBufCodecs.VAR_INT.decode(buffer),
                    ByteBufCodecs.VAR_INT.decode(buffer),
                    ByteBufCodecs.VAR_INT.decode(buffer),
                    ByteBufCodecs.VAR_INT.decode(buffer),
                    NetworkCodecSupport.readOptionalBlockPos(buffer),
                    ByteBufCodecs.BOOL.decode(buffer),
                    ByteBufCodecs.VAR_INT.decode(buffer),
                    MARKERS_CODEC.decode(buffer),
                    ByteBufCodecs.VAR_INT.decode(buffer),
                    ByteBufCodecs.VAR_INT.decode(buffer),
                    ByteBufCodecs.BOOL.decode(buffer),
                    ByteBufCodecs.VAR_INT.decode(buffer),
                    ByteBufCodecs.BOOL.decode(buffer),
                    ByteBufCodecs.VAR_INT.decode(buffer),
                    ByteBufCodecs.VAR_INT.decode(buffer),
                    ByteBufCodecs.BOOL.decode(buffer),
                    NetworkCodecSupport.readOptionalBlockPos(buffer),
                    ByteBufCodecs.VAR_INT.decode(buffer),
                    ByteBufCodecs.VAR_INT.decode(buffer),
                    ByteBufCodecs.VAR_INT.decode(buffer));
        }

        @Override
        public void encode(ByteBuf buffer, PostMatriarchExpeditionSyncPayload payload) {
            ByteBufCodecs.BOOL.encode(buffer, payload.unlocked());
            ByteBufCodecs.BOOL.encode(buffer, payload.active());
            ByteBufCodecs.VAR_LONG.encode(buffer, payload.activePos());
            ByteBufCodecs.VAR_INT.encode(buffer, payload.outcomeId());
            ByteBufCodecs.VAR_INT.encode(buffer, payload.palette());
            ByteBufCodecs.VAR_INT.encode(buffer, payload.progress());
            ByteBufCodecs.VAR_INT.encode(buffer, payload.linkedFlora());
            ByteBufCodecs.VAR_INT.encode(buffer, payload.siteStress());
            ByteBufCodecs.VAR_INT.encode(buffer, payload.siteFlags());
            NetworkCodecSupport.writeOptionalBlockPos(buffer, payload.defensePylon());
            ByteBufCodecs.BOOL.encode(buffer, payload.pulseInProgress());
            ByteBufCodecs.VAR_INT.encode(buffer, payload.attackersRemaining());
            MARKERS_CODEC.encode(buffer, payload.enclaves());
            ByteBufCodecs.VAR_INT.encode(buffer, payload.synapseSamples());
            ByteBufCodecs.VAR_INT.encode(buffer, payload.counterMeasureId());
            ByteBufCodecs.BOOL.encode(buffer, payload.triadActive());
            ByteBufCodecs.VAR_INT.encode(buffer, payload.directiveId());
            ByteBufCodecs.BOOL.encode(buffer, payload.directiveFailed());
            ByteBufCodecs.VAR_INT.encode(buffer, payload.directiveRemainingSeconds());
            ByteBufCodecs.VAR_INT.encode(buffer, payload.corridorCount());
            ByteBufCodecs.BOOL.encode(buffer, payload.siegeActive());
            NetworkCodecSupport.writeOptionalBlockPos(buffer, payload.siegePos());
            ByteBufCodecs.VAR_INT.encode(buffer, payload.siegeAttackersRemaining());
            ByteBufCodecs.VAR_INT.encode(buffer, payload.dimensionHazardId());
            ByteBufCodecs.VAR_INT.encode(buffer, payload.anchoredDimensionMask());
        }
    };

    public record Marker(
            BlockPos pos, int outcomeId, int palette, int floraCount, boolean protectedZone, int stability) {
        public Marker(BlockPos pos, int outcomeId, int palette, int floraCount, boolean protectedZone) {
            this(
                    pos,
                    outcomeId,
                    palette,
                    floraCount,
                    protectedZone,
                    PostMatriarchExpeditionRules.ENCLAVE_MAX_STABILITY);
        }

        public static final StreamCodec<ByteBuf, Marker> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC,
                Marker::pos,
                ByteBufCodecs.VAR_INT,
                Marker::outcomeId,
                ByteBufCodecs.VAR_INT,
                Marker::palette,
                ByteBufCodecs.VAR_INT,
                Marker::floraCount,
                ByteBufCodecs.BOOL,
                Marker::protectedZone,
                ByteBufCodecs.VAR_INT,
                Marker::stability,
                Marker::new);
    }

    public static PostMatriarchExpeditionSyncPayload forPlayer(ServerPlayer player) {
        ServerLevel expLevel =
                com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector.resolveExpeditionLevel(player);
        if (expLevel == null) {
            return empty(false);
        }
        HiveMindSavedData hive = HiveMindSavedData.get(expLevel);
        PostMatriarchExpeditionData data = PostMatriarchExpeditionData.get(expLevel);
        BlockPos activePos = data.getActivePos();
        int siteStress = 0;
        int siteFlags = 0;
        if (activePos != null) {
            double stress = DimensionalHomeostasisSavedData.get(expLevel)
                    .getEffectiveNeighborhoodStress(new ChunkPos(activePos));
            siteStress = (int) Math.round(stress);
            if (hive.isFungalTideActive(expLevel.getGameTime())) siteFlags |= TIDE;
            if (!expLevel.isLoaded(activePos)) {
                siteFlags |= SITE_UNLOADED;
            } else if (DimensionalHomeostasisEngine.stageForStress(stress)
                            == DimensionalHomeostasisEngine.HomeostasisStage.IMMUNE_RESPONSE
                    && DimensionalHomeostasisDirector.isExposedToCeilingAcidRain(expLevel, activePos)) {
                siteFlags |= ACID;
            }
            BlockPos pylon = data.getDefensePylon();
            if (pylon != null && expLevel.isLoaded(pylon)) {
                if (!expLevel.getBlockState(pylon).is(ModBlocks.PURIFICATION_PYLON.get())) siteFlags |= PYLON_MISSING;
                else if (PurificationZoneTracker.get(expLevel).isPylonSmothered(pylon)) siteFlags |= PYLON_SMOTHERED;
            }
        }
        BlockPos origin = player.blockPosition();
        List<Marker> markers = data.getEnclaves().stream()
                .sorted(Comparator.comparingDouble(enclave -> enclave.pos().distSqr(origin)))
                .limit(MAX_ENCLAVE_MARKERS)
                .map(enclave -> new Marker(
                        enclave.pos(),
                        enclave.outcome().id(),
                        enclave.palette(),
                        enclave.floraPositions().size(),
                        PurificationZoneTracker.get(expLevel).isProtected(enclave.pos()),
                        enclave.stability()))
                .toList();
        int directiveRemSec = 0;
        if (data.hasActiveExpedition()
                && data.getActiveDirective() == PostMatriarchExpeditionRules.ExpeditionDirective.TIDAL_EXTRACTION
                && !data.isDirectiveFailed()) {
            long elapsed = Math.max(0L, expLevel.getGameTime() - data.getExpeditionStartedGameTime());
            long remTicks = Math.max(0L, PostMatriarchExpeditionRules.TIDAL_EXTRACTION_WINDOW_TICKS - elapsed);
            directiveRemSec = (int) ((remTicks + 19L) / 20L);
        }
        int hazardId = com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector.hazardForDimension(
                        expLevel.dimension())
                .id();
        int anchorMask =
                com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector.computeAnchoredDimensionMask(player.server);
        boolean unlocked = com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector.isExpeditionUnlocked(expLevel);
        return new PostMatriarchExpeditionSyncPayload(
                unlocked,
                data.hasActiveExpedition(),
                activePos == null ? 0L : activePos.asLong(),
                data.getActiveOutcome().id(),
                data.getActivePalette(),
                data.getPulsesCompleted(),
                data.getLinkedFlora().size(),
                siteStress,
                siteFlags,
                data.getDefensePylon(),
                data.isPulseInProgress(),
                data.getPulseAttackers().size(),
                markers,
                data.getSynapseSamples(),
                data.getActiveCounterMeasure().id(),
                data.hasResonantTriad(),
                data.getActiveDirective().id(),
                data.isDirectiveFailed(),
                directiveRemSec,
                data.getActiveCorridorCount(),
                data.isSiegeActive(),
                data.getSiegeTargetPos(),
                data.getSiegeAttackers().size(),
                hazardId,
                anchorMask);
    }

    public static void syncToPlayer(ServerPlayer player) {
        if (player != null && player.connection != null) {
            syncSummaryToPlayer(player);
            EnclaveDirectoryPayload.refreshPage(player);
        }
    }

    public static void syncSummaryToPlayer(ServerPlayer player) {
        ModNetworking.sendToPlayerIfReady(player, () -> forPlayer(player));
    }

    public static void syncToAll(ServerLevel deepLevel) {
        for (ServerPlayer player : deepLevel.getServer().getPlayerList().getPlayers()) {
            syncToPlayer(player);
        }
    }

    public static PostMatriarchExpeditionSyncPayload empty(boolean unlocked) {
        return builder().unlocked(unlocked).build();
    }

    public static void handleOnClient(PostMatriarchExpeditionSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientExpeditionCache.update(payload));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
