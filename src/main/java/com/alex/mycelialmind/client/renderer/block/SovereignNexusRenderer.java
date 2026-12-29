package com.alex.mycelialmind.client.renderer.block;

import com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FastColor;
import net.minecraft.world.phys.AABB;

/**
 * Renders the Sovereign Colony core crystal and tier orbital rings above the Sovereign Nexus cradle.
 */
public class SovereignNexusRenderer implements BlockEntityRenderer<SovereignNexusBlockEntity> {
    private final ModelPart crystalParts;

    public SovereignNexusRenderer(BlockEntityRendererProvider.Context ctx) {
        this.crystalParts = ctx.bakeLayer(MonumentRenderParts.CRYSTAL_LAYER);
    }

    @Override
    public void render(
            SovereignNexusBlockEntity be,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay) {
        if (be.getLevel() == null) {
            return;
        }
        float time =
                (be.getLevel().getGameTime() + partialTick) + (be.getBlockPos().hashCode() & 63);
        boolean active = be.isSyncedActive();
        int tier = be.getSyncedTier();
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityTranslucent(MonumentRenderParts.ATLAS_HIVE));

        int light = active ? LightTexture.FULL_BRIGHT : packedLight;
        int coreTint = active ? FastColor.ARGB32.color(235, 130, 255, 190) : FastColor.ARGB32.color(190, 135, 105, 165);
        double bob = Math.sin(time * 0.06F) * (active ? 0.05D : 0.02D);

        poseStack.pushPose();
        poseStack.translate(0.5D, 0.88D + bob, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(time * (active ? 1.8F : 0.6F)));
        float coreScale = active ? 0.34F : 0.25F;
        poseStack.scale(coreScale, coreScale + 0.04F, coreScale);
        crystalParts.getChild("crystal").render(poseStack, consumer, light, OverlayTexture.NO_OVERLAY, coreTint);
        poseStack.popPose();

        if (active && tier >= 2) {
            poseStack.pushPose();
            poseStack.translate(0.5D, 0.88D + bob, 0.5D);
            poseStack.mulPose(Axis.YP.rotationDegrees(-time * 2.2F));
            poseStack.mulPose(Axis.XP.rotationDegrees(14.0F));
            poseStack.scale(0.42F, 0.42F, 0.42F);
            crystalParts
                    .getChild("ring_inner")
                    .render(
                            poseStack,
                            consumer,
                            LightTexture.FULL_BRIGHT,
                            OverlayTexture.NO_OVERLAY,
                            FastColor.ARGB32.color(220, 110, 240, 210));
            poseStack.popPose();
        }

        if (active && tier >= 3) {
            poseStack.pushPose();
            poseStack.translate(0.5D, 0.90D + bob, 0.5D);
            poseStack.mulPose(Axis.YP.rotationDegrees(time * 2.6F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(-16.0F));
            poseStack.scale(0.48F, 0.48F, 0.48F);
            crystalParts
                    .getChild("ring_outer")
                    .render(
                            poseStack,
                            consumer,
                            LightTexture.FULL_BRIGHT,
                            OverlayTexture.NO_OVERLAY,
                            FastColor.ARGB32.color(230, 245, 210, 115));
            poseStack.popPose();
        }
    }

    @Override
    public AABB getRenderBoundingBox(SovereignNexusBlockEntity blockEntity) {
        return new AABB(blockEntity.getBlockPos()).inflate(1.0D, 1.5D, 1.0D);
    }
}
