package com.alex.mycelialmind.network;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.hive.UxJuiceEngine;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Lightweight server->client cue packet for tactile camera/FOV pulses and minimalist directional reticle cues.
 * Strictly common-safe: delegates client execution through a handler registered during client setup.
 */
public record JuiceCuePayload(
        byte cueId,
        float intensity,
        boolean hasSource,
        double sourceX,
        double sourceY,
        double sourceZ
) implements CustomPacketPayload {
    public static final Type<JuiceCuePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "juice_cue"));

    public static final StreamCodec<ByteBuf, JuiceCuePayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public JuiceCuePayload decode(ByteBuf buf) {
            return new JuiceCuePayload(
                    ByteBufCodecs.BYTE.decode(buf),
                    ByteBufCodecs.FLOAT.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf)
            );
        }

        @Override
        public void encode(ByteBuf buf, JuiceCuePayload payload) {
            ByteBufCodecs.BYTE.encode(buf, payload.cueId());
            ByteBufCodecs.FLOAT.encode(buf, payload.intensity());
            ByteBufCodecs.BOOL.encode(buf, payload.hasSource());
            ByteBufCodecs.DOUBLE.encode(buf, payload.sourceX());
            ByteBufCodecs.DOUBLE.encode(buf, payload.sourceY());
            ByteBufCodecs.DOUBLE.encode(buf, payload.sourceZ());
        }
    };

    private static volatile @Nullable Consumer<JuiceCuePayload> clientHandler;

    public static void setClientHandler(@Nullable Consumer<JuiceCuePayload> handler) {
        clientHandler = handler;
    }

    public static JuiceCuePayload of(
            UxJuiceEngine.JuiceCueType cue,
            float intensity,
            @Nullable Vec3 sourcePos
    ) {
        UxJuiceEngine.JuiceCueType safeCue = cue != null ? cue : UxJuiceEngine.JuiceCueType.RELIC_PULSE;
        float clampedIntensity = Float.isFinite(intensity) ? Math.max(0.0F, Math.min(1.5F, intensity)) : 1.0F;
        if (sourcePos != null) {
            return new JuiceCuePayload(safeCue.id(), clampedIntensity, true, sourcePos.x, sourcePos.y, sourcePos.z);
        }
        return new JuiceCuePayload(safeCue.id(), clampedIntensity, false, 0.0D, 0.0D, 0.0D);
    }

    public UxJuiceEngine.JuiceCueType resolveType() {
        return UxJuiceEngine.JuiceCueType.fromId(cueId);
    }

    public static void sendToPlayer(
            @Nullable ServerPlayer player,
            UxJuiceEngine.JuiceCueType cue,
            float intensity,
            @Nullable Vec3 sourcePos
    ) {
        if (player == null || player.connection == null) {
            return;
        }
        JuiceCuePayload payload = of(cue, intensity, sourcePos);
        ModNetworking.sendToPlayerIfReady(player, () -> payload);
    }

    public static void sendToNearbyPlayers(
            @Nullable ServerLevel level,
            @Nullable Vec3 origin,
            double radius,
            UxJuiceEngine.JuiceCueType cue,
            float intensity,
            @Nullable Vec3 sourcePos
    ) {
        if (level == null || origin == null || !Double.isFinite(radius) || radius <= 0.0D) {
            return;
        }
        double radiusSq = radius * radius;
        JuiceCuePayload payload = of(cue, intensity, sourcePos);
        for (ServerPlayer player : level.players()) {
            if (player.connection != null && player.distanceToSqr(origin) <= radiusSq) {
                ModNetworking.sendToPlayerIfReady(player, () -> payload);
            }
        }
    }

    public static void handleOnClient(JuiceCuePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Consumer<JuiceCuePayload> handler = clientHandler;
            if (handler != null) {
                handler.accept(payload);
            }
        });
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
