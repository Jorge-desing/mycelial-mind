package com.alex.mycelialmind.client.renderer;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.entity.HyphalVeinEntity;
import com.alex.mycelialmind.hive.HyphalMorphology;
import com.alex.mycelialmind.hive.HyphalVerletRope;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Translucent 3D Verlet strand renderer for {@link HyphalVeinEntity}.
 * Renders smooth partialTick-interpolated crossed ribbons with continuous joint tangents,
 * per-segment block light sampling, emissive seismic wave pulses, length-scaled opacity/color,
 * dry ash desaturation when withering, and a subtle root knot marker.
 */
public class HyphalVeinRenderer extends EntityRenderer<HyphalVeinEntity> {
    private static final ResourceLocation VEIN_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "textures/block/hyphal_vein_line.png");
    private static final ResourceLocation CLIMB_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "textures/block/hyphal_vein_climb.png");
    private static final ResourceLocation ROOT_DOT_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "textures/block/hyphal_vein_dot.png");

    public HyphalVeinRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(HyphalVeinEntity entity) {
        return VEIN_TEXTURE;
    }

    @Override
    public boolean shouldRender(HyphalVeinEntity entity, Frustum camera, double camX, double camY, double camZ) {
        return camera.isVisible(entity.getStrandBoundingBox().inflate(1.5D));
    }

    @Override
    public void render(
            HyphalVeinEntity entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight) {
        Vec3[] physicalNodes = entity.getInterpolatedNodePositions(partialTick);
        Vec3[] nodes = HyphalVerletRope.safeVisualNodes(
                physicalNodes,
                HyphalVeinEntity.PICK_TOLERANCE * 0.5D,
                (start, end) -> entity.level()
                                .clip(new ClipContext(
                                        start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity))
                                .getType()
                        == HitResult.Type.MISS);
        int n = nodes.length;
        if (n < 2) {
            return;
        }
        Vec3 origin = entity.getPosition(partialTick);
        double totalLen = HyphalVerletRope.computeTotalLength(physicalNodes);
        float witherProgress = entity.getWitherProgress();
        HyphalMorphology morphology = entity.getMorphology();
        boolean cauterized = entity.isCauterized();
        boolean symbiotic = entity.isSymbioticGraft();
        float bolusPhase = entity.getEffectiveBolusPhase(partialTick);
        float bolusStrength = entity.getBolusStrength();
        HyphalVerletRope.StrandRgba tintedBase = HyphalVerletRope.computeStrandAppearance(
                physicalNodes.length, totalLen, witherProgress, morphology, cauterized, symbiotic);

        float turgor = entity.getTurgor();
        float tensionRatio = entity.getTensionRatio();
        int nutrient = entity.getNutrient();
        float nutrientOpacity = HyphalVerletRope.visualNutrientOpacity(nutrient);
        float wavePos = entity.getWavePos();
        float waveAmp = entity.getWaveAmp();

        // Precompute smooth tangents, twist-free parallel-transport ribbon axes, and root-to-tip width taper per node
        Vec3[] unitA = new Vec3[n];
        Vec3[] unitB = new Vec3[n];
        float[] halfWidths = new float[n];
        Vec3 prevTangent = new Vec3(1.0D, 0.0D, 0.0D);

        for (int i = 0; i < n; i++) {
            Vec3 tan;
            if (i == 0) {
                tan = nodes[1].subtract(nodes[0]);
            } else if (i == n - 1) {
                tan = nodes[n - 1].subtract(nodes[n - 2]);
            } else {
                tan = nodes[i + 1].subtract(nodes[i - 1]);
            }
            if (tan.lengthSqr() < 1.0E-6D) {
                tan = prevTangent;
            } else {
                tan = tan.normalize();
                prevTangent = tan;
            }

            Vec3 sA;
            if (i == 0) {
                Vec3 refUp = Math.abs(tan.y) > 0.92D ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(0.0D, 1.0D, 0.0D);
                sA = tan.cross(refUp);
                if (sA.lengthSqr() < 1.0E-6D) {
                    sA = tan.cross(new Vec3(0.0D, 0.0D, 1.0D));
                }
                sA = sA.normalize();
            } else {
                Vec3 proj = unitA[i - 1].subtract(tan.scale(unitA[i - 1].dot(tan)));
                if (proj.lengthSqr() > 1.0E-6D) {
                    sA = proj.normalize();
                } else {
                    Vec3 refUp = Math.abs(tan.y) > 0.92D ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(0.0D, 1.0D, 0.0D);
                    sA = tan.cross(refUp).normalize();
                }
            }
            Vec3 sB = tan.cross(sA).normalize();
            unitA[i] = sA;
            unitB[i] = sB;

            float nodeProgress = i / (float) Math.max(1, n - 1);
            halfWidths[i] = HyphalVerletRope.visualHalfWidth(
                    nutrient, nodeProgress, turgor, tensionRatio, morphology, bolusPhase, bolusStrength);
        }

        PoseStack.Pose pose = poseStack.last();

        float accV = 0.0F;
        for (int i = 0; i < n - 1; i++) {
            Vec3 p0 = nodes[i].subtract(origin);
            Vec3 p1 = nodes[i + 1].subtract(origin);
            Vec3 dir = p1.subtract(p0);
            double segLenSq = dir.lengthSqr();
            if (segLenSq < 1.0E-6D) {
                continue;
            }
            double segLen = Math.sqrt(segLenSq);
            float v0 = accV;
            accV += (float) (segLen * 1.5D);
            float v1 = accV;

            // Luminous wave pulse and peristaltic bolus glow along the strand
            float pulse = 0.0F;
            if (wavePos >= 0.0F && waveAmp > 0.05F) {
                float physicalProgress = (i + 0.5F) * (physicalNodes.length - 1) / (n - 1);
                float distToWave = Math.abs(physicalProgress - wavePos);
                if (distToWave < 2.2F) {
                    pulse = (1.0F - distToWave / 2.2F) * waveAmp;
                }
            }
            float segProgress = (i + 0.5F) / (float) Math.max(1, n - 1);
            float bolus = HyphalVerletRope.bolusPulseAt(segProgress, bolusPhase, bolusStrength);

            int r = Math.min(255, Math.round(tintedBase.r() + pulse * 175.0F + bolus * (symbiotic ? 110.0F : 135.0F)));
            int g = Math.min(255, Math.round(tintedBase.g() + pulse * 95.0F + bolus * (symbiotic ? 165.0F : 75.0F)));
            int b = Math.min(255, Math.round(tintedBase.b() + pulse * 195.0F + bolus * (symbiotic ? 130.0F : 95.0F)));
            int a = Math.min(255, Math.round(tintedBase.a() * nutrientOpacity + (pulse + bolus * 0.5F) * 75.0F));

            Vec3 midWorld = nodes[i].add(nodes[i + 1]).scale(0.5D);
            int segLight = LevelRenderer.getLightColor(entity.level(), BlockPos.containing(midWorld));
            float glow = Math.max(pulse, bolus * 0.7F);
            if (glow > 0.15F) {
                int blk = Math.max(LightTexture.block(segLight), Math.min(15, Math.round(glow * 15.0F)));
                int sky = Math.max(LightTexture.sky(segLight), Math.min(15, Math.round(glow * 12.0F)));
                segLight = LightTexture.pack(blk, sky);
            }

            Vec3 off0A = unitA[i].scale(halfWidths[i]);
            Vec3 off1A = unitA[i + 1].scale(halfWidths[i + 1]);
            Vec3 off0B = unitB[i].scale(halfWidths[i]);
            Vec3 off1B = unitB[i + 1].scale(halfWidths[i + 1]);

            ResourceLocation texture = Math.abs(dir.y) / segLen > 0.75D ? CLIMB_TEXTURE : VEIN_TEXTURE;
            VertexConsumer vc = bufferSource.getBuffer(RenderType.entityTranslucent(texture));
            Vec3 normA = unitB[i];
            Vec3 normB = unitA[i];
            emitRibbonQuad(vc, pose, p0, p1, off0A, off1A, normA, v0, v1, r, g, b, a, segLight);
            emitRibbonQuad(vc, pose, p0, p1, off0B, off1B, normB, v0, v1, r, g, b, a, segLight);
        }

        // Subtle root knot marker on node 0 when strand is connected to a live Hive root
        if (entity.hasRoot() && witherProgress < 0.85F) {
            emitEndpointKnot(
                    bufferSource,
                    pose,
                    nodes[0],
                    nodes[1].subtract(nodes[0]),
                    origin,
                    unitA[0],
                    unitB[0],
                    halfWidths[0] * 1.45F,
                    entity.level(),
                    tintedBase,
                    nutrientOpacity);
        }
        // Anastomosis knot marker on distal tip when fused into a vascular circuit
        if (entity.isAnastomosed() && witherProgress < 0.85F) {
            emitEndpointKnot(
                    bufferSource,
                    pose,
                    nodes[n - 1],
                    nodes[n - 1].subtract(nodes[n - 2]),
                    origin,
                    unitA[n - 1],
                    unitB[n - 1],
                    halfWidths[n - 1] * 1.35F,
                    entity.level(),
                    tintedBase,
                    nutrientOpacity);
        }

        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private static void emitEndpointKnot(
            MultiBufferSource bufferSource,
            PoseStack.Pose pose,
            Vec3 worldNode,
            Vec3 dirVec,
            Vec3 origin,
            Vec3 axisA,
            Vec3 axisB,
            float knotRadius,
            net.minecraft.world.level.Level level,
            HyphalVerletRope.StrandRgba tintedBase,
            float nutrientOpacity) {
        Vec3 local = worldNode.subtract(origin);
        int knotLight = LevelRenderer.getLightColor(level, BlockPos.containing(worldNode));
        int ka = Math.round(tintedBase.a() * nutrientOpacity * 0.92F);
        int kr = Math.min(255, tintedBase.r() + 45);
        int kg = Math.min(255, tintedBase.g() + 18);
        int kb = Math.min(255, tintedBase.b() + 65);

        VertexConsumer dotVc = bufferSource.getBuffer(RenderType.entityTranslucent(ROOT_DOT_TEXTURE));
        Vec3 kx = axisA.scale(knotRadius);
        Vec3 ky = axisB.scale(knotRadius);
        Vec3 kz =
                dirVec.lengthSqr() > 1.0E-6D ? dirVec.normalize().scale(knotRadius) : new Vec3(0.0D, 0.0D, knotRadius);

        emitRibbonQuad(
                dotVc, pose, local.subtract(kz), local.add(kz), kx, kx, axisB, 0.0F, 1.0F, kr, kg, kb, ka, knotLight);
        emitRibbonQuad(
                dotVc, pose, local.subtract(kz), local.add(kz), ky, ky, axisA, 0.0F, 1.0F, kr, kg, kb, ka, knotLight);
    }

    private static void emitRibbonQuad(
            VertexConsumer vc,
            PoseStack.Pose pose,
            Vec3 p0,
            Vec3 p1,
            Vec3 offset0,
            Vec3 offset1,
            Vec3 normal,
            float v0,
            float v1,
            int r,
            int g,
            int b,
            int a,
            int packedLight) {
        float nx = (float) normal.x;
        float ny = (float) normal.y;
        float nz = (float) normal.z;

        vc.addVertex(pose, (float) (p0.x - offset0.x), (float) (p0.y - offset0.y), (float) (p0.z - offset0.z))
                .setColor(r, g, b, a)
                .setUv(0.0F, v0)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(packedLight)
                .setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, (float) (p0.x + offset0.x), (float) (p0.y + offset0.y), (float) (p0.z + offset0.z))
                .setColor(r, g, b, a)
                .setUv(1.0F, v0)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(packedLight)
                .setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, (float) (p1.x + offset1.x), (float) (p1.y + offset1.y), (float) (p1.z + offset1.z))
                .setColor(r, g, b, a)
                .setUv(1.0F, v1)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(packedLight)
                .setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, (float) (p1.x - offset1.x), (float) (p1.y - offset1.y), (float) (p1.z - offset1.z))
                .setColor(r, g, b, a)
                .setUv(0.0F, v1)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(packedLight)
                .setNormal(pose, nx, ny, nz);
    }
}
