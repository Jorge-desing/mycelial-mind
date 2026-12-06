package com.alex.mycelialmind.network;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.hive.PlayerDiscoveryData;
import com.alex.mycelialmind.registry.ModAttachments;
import com.alex.mycelialmind.world.structure.StructureProgressionPolicy;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Synchronizes player bestiary, experimental secrets, milestones, and bastion score to the client.
 */
public record DiscoverySyncPayload(
        int scannedSpeciesMask,
        int discoveredTraitsMask,
        int discoveredStrainsMask,
        int discoveredSecretsMask,
        int craftedMilestonesMask,
        int rareVariantsFound,
        int bastionScore,
        int highestActTier,
        int lastObservationCode,
        String lastObservationDimension,
        int pinnedExpeditionGoal,
        int researchStageMask,
        int recordedThreatPermille,
        int lastThreatDropPermille,
        int discoveredEngramsMask)
        implements CustomPacketPayload {
    public static final Type<DiscoverySyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "discovery_sync"));

    public DiscoverySyncPayload(
            int scannedSpeciesMask,
            int discoveredTraitsMask,
            int discoveredStrainsMask,
            int discoveredSecretsMask,
            int craftedMilestonesMask,
            int rareVariantsFound,
            int bastionScore,
            int highestActTier) {
        this(
                scannedSpeciesMask,
                discoveredTraitsMask,
                discoveredStrainsMask,
                discoveredSecretsMask,
                craftedMilestonesMask,
                rareVariantsFound,
                bastionScore,
                highestActTier,
                0,
                "",
                0,
                0,
                0,
                0,
                0);
    }

    public DiscoverySyncPayload(
            int scannedSpeciesMask,
            int discoveredTraitsMask,
            int discoveredStrainsMask,
            int discoveredSecretsMask,
            int craftedMilestonesMask,
            int rareVariantsFound,
            int bastionScore,
            int highestActTier,
            int lastObservationCode,
            String lastObservationDimension,
            int pinnedExpeditionGoal,
            int researchStageMask,
            int recordedThreatPermille,
            int lastThreatDropPermille) {
        this(
                scannedSpeciesMask,
                discoveredTraitsMask,
                discoveredStrainsMask,
                discoveredSecretsMask,
                craftedMilestonesMask,
                rareVariantsFound,
                bastionScore,
                highestActTier,
                lastObservationCode,
                lastObservationDimension,
                pinnedExpeditionGoal,
                researchStageMask,
                recordedThreatPermille,
                lastThreatDropPermille,
                0);
    }

    public static final StreamCodec<ByteBuf, DiscoverySyncPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public DiscoverySyncPayload decode(ByteBuf buf) {
            int[] head = NetworkCodecSupport.decodeVarInts(buf, 9);
            String lastObservationDimension = ByteBufCodecs.STRING_UTF8.decode(buf);
            int[] tail = NetworkCodecSupport.decodeVarInts(buf, 5);
            return new DiscoverySyncPayload(
                    head[0],
                    head[1],
                    head[2],
                    head[3],
                    head[4],
                    head[5],
                    head[6],
                    head[7],
                    head[8],
                    lastObservationDimension,
                    tail[0],
                    tail[1],
                    tail[2],
                    tail[3],
                    tail[4]);
        }

        @Override
        public void encode(ByteBuf buf, DiscoverySyncPayload payload) {
            NetworkCodecSupport.encodeVarInts(
                    buf,
                    payload.scannedSpeciesMask(),
                    payload.discoveredTraitsMask(),
                    payload.discoveredStrainsMask(),
                    payload.discoveredSecretsMask(),
                    payload.craftedMilestonesMask(),
                    payload.rareVariantsFound(),
                    payload.bastionScore(),
                    payload.highestActTier(),
                    payload.lastObservationCode());
            ByteBufCodecs.STRING_UTF8.encode(
                    buf, payload.lastObservationDimension() != null ? payload.lastObservationDimension() : "");
            NetworkCodecSupport.encodeVarInts(
                    buf,
                    payload.pinnedExpeditionGoal(),
                    payload.researchStageMask(),
                    payload.recordedThreatPermille(),
                    payload.lastThreatDropPermille(),
                    payload.discoveredEngramsMask());
        }
    };

    public static DiscoverySyncPayload forPlayer(ServerPlayer player) {
        PlayerDiscoveryData data = player.getData(ModAttachments.DISCOVERY);
        int highestActTier =
                StructureProgressionPolicy.resolveTier(player.serverLevel()).level();
        return new DiscoverySyncPayload(
                data.getScannedSpeciesMask(),
                data.getDiscoveredTraitsMask(),
                data.getDiscoveredStrainsMask(),
                data.getDiscoveredSecretsMask(),
                data.getCraftedMilestonesMask(),
                data.getRareVariantsFound(),
                data.getBastionScore(),
                highestActTier,
                data.getLastObservationCode(),
                data.getLastObservationDimension(),
                data.getPinnedExpeditionGoalId(),
                data.getResearchStageMask(),
                data.getRecordedThreatPermille(),
                data.getLastThreatDropPermille(),
                data.getDiscoveredEngramsMask());
    }

    public static void syncToPlayer(ServerPlayer player) {
        ModNetworking.sendToPlayerIfReady(player, () -> forPlayer(player));
    }

    public static void handleOnClient(DiscoverySyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientDiscoveryCache.update(payload));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
