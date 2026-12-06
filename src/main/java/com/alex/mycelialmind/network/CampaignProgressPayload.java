package com.alex.mycelialmind.network;

import com.alex.mycelialmind.MycelialMind;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record CampaignProgressPayload(int evidence, int gates) implements CustomPacketPayload {
    public static final Type<CampaignProgressPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "campaign_progress"));
    public static final StreamCodec<ByteBuf, CampaignProgressPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            CampaignProgressPayload::evidence,
            ByteBufCodecs.VAR_INT,
            CampaignProgressPayload::gates,
            CampaignProgressPayload::new);

    public static void handleOnClient(CampaignProgressPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientDiscoveryCache.updateCampaign(payload.evidence(), payload.gates()));
    }

    public static void syncToPlayer(ServerPlayer player) {
        var campaign = com.alex.mycelialmind.hive.HiveCampaignProgressData.get(player.serverLevel());
        ModNetworking.sendToPlayerIfReady(
                player, () -> new CampaignProgressPayload(campaign.evidenceMask(), campaign.openGatesMask()));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
