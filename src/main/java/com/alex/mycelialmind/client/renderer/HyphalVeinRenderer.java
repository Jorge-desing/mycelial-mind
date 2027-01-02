package com.alex.mycelialmind.client.renderer;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.config.MycelialClientConfig;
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
import net.minecraft.world.phys.Vec3;

/**
 * Volumetric 3D Verlet strand renderer for {@link HyphalVeinEntity}.
 * Uses distance-based polygonal tube LOD (6-sided close, 4-sided mid, crossed ribbon far),
 * tick-cached Catmull-Rom spline smoothing, smooth outward radial normals, per-vertex
 * color/light interpolation, animated UV sap scroll, emissive pulse shell, and 3D endpoint bulbs.
 */
public class HyphalVeinRenderer extends EntityRenderer<HyphalVeinEntity> {
    private static final ResourceLocation VEIN_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "textures/block/hyphal_vein_line.png");
    private static final ResourceLocation CLIMB_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "textures/block/hyphal_vein_climb.png");
    private static final ResourceLocation ROOT_DOT_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "textures/block/hyphal_vein_dot.png");

    private static final float[] HEX_COS = new float[6];
    private static final float[] HEX_SIN = new float[6];
    private static final float[] QUAD_COS = new float[4];
    private static final float[] QUAD_SIN = new float[4];
    private static final Vec3 UNIT_X = new Vec3(1.0D, 0.0D, 0.0D);
    private static final Vec3 UNIT_Y = new Vec3(0.0D, 1.0D, 0.0D);
    private static final Vec3 UNIT_Z = new Vec3(0.0D, 0.0D, 1.0D);
    private static final ThreadLocal<RenderScratch> RENDER_SCRATCH = ThreadLocal.withInitial(RenderScratch::new);

    private static final class RenderScratch {
        Vec3[] unitA = new Vec3[0];
        Vec3[] unitB = new Vec3[0];
        Vec3[] renderPos = new Vec3[0];
        float[] halfWidths = new float[0];
        float[] nodeEmissive = new float[0];
        int[] nodeR = new int[0];
        int[] nodeG = new int[0];
        int[] nodeB = new int[0];
        int[] nodeA = new int[0];
        int[] nodeLight = new int[0];

        void ensureCapacity(int n) {
            if (unitA.length < n) {
                unitA = new Vec3[n];
                unitB = new Vec3[n];
                renderPos = new Vec3[n];
                halfWidths = new float[n];
                nodeEmissive = new float[n];
                nodeR = new int[n];
                nodeG = new int[n];
                nodeB = new int[n];
                nodeA = new int[n];
                nodeLight = new int[n];
            }
        }
    }

    static {
        for (int i = 0; i < 6; i++) {
            double ang = (Math.PI * 2.0D * i) / 6.0D;
            HEX_COS[i] = (float) Math.cos(ang);
            HEX_SIN[i] = (float) Math.sin(ang);
        }
        for (int i = 0; i < 4; i++) {
            double ang = (Math.PI * 2.0D * i) / 4.0D + Math.PI * 0.25D;
            QUAD_COS[i] = (float) Math.cos(ang);
            QUAD_SIN[i] = (float) Math.sin(ang);
        }
    }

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
        double distSq = this.entityRenderDispatcher.distanceToSqr(entity);
        int sides = HyphalVerletRope.selectTubeSidesForDistanceSq(distSq);
        int subs = sides >= 6 ? 3 : (sides == 4 ? 2 : 1);
        Vec3[] nodes = sides >= 4 ? entity.resolveVisualSplineNodes(physicalNodes, subs) : physicalNodes;
        int n = nodes.length;
        if (n < 2) {
            return;
        }

        Vec3 origin = entity.getPosition(partialTick);
        double totalLen = HyphalVerletRope.computeTotalLength(physicalNodes);
        float witherProgress = entity.getWitherProgress();
        HyphalMorphology morphology = entity.getMorphology();
        HyphalMorphology prevMorph = entity.getVisualPrevMorphology();
        float morphProgress = entity.getMorphTransitionProgress(partialTick);
        boolean isMorphing = prevMorph != morphology && morphProgress < 0.999F;
        boolean cauterized = entity.isCauterized();
        boolean symbiotic = entity.isSymbioticGraft();
        boolean primed = entity.isTendonPrimed();
        float bolusPhase = entity.getEffectiveBolusPhase(partialTick);
        float bolusStrength = entity.getBolusStrength();
        HyphalVerletRope.StrandRgba tintedBase = HyphalVerletRope.computeStrandAppearance(
                physicalNodes.length, totalLen, witherProgress, morphology, cauterized, symbiotic);
        HyphalVerletRope.StrandRgba prevBaseRgba = isMorphing
                ? HyphalVerletRope.computeStrandAppearance(
                        physicalNodes.length, totalLen, witherProgress, prevMorph, cauterized, symbiotic)
                : tintedBase;

        float turgor = entity.getTurgor();
        float tensionRatio = entity.getTensionRatio();
        int nutrient = entity.getNutrient();
        float nutrientOpacity = HyphalVerletRope.visualNutrientOpacity(nutrient);
        float wavePos = entity.getWavePos();
        float waveAmp = entity.getWaveAmp();

        boolean reducedMotion = MycelialClientConfig.isReducedUiMotion();
        float renderTime = entity.tickCount + partialTick;
        float scaleA = HyphalVerletRope.crossSectionAxisScaleA(morphology, tensionRatio, entity.getTwistAngle());
        float scaleB = HyphalVerletRope.crossSectionAxisScaleB(morphology, tensionRatio, entity.getTwistAngle());

        RenderScratch scratch = RENDER_SCRATCH.get();
        scratch.ensureCapacity(n);
        Vec3[] unitA = scratch.unitA;
        Vec3[] unitB = scratch.unitB;
        Vec3[] renderPos = scratch.renderPos;
        float[] halfWidths = scratch.halfWidths;
        int[] nodeR = scratch.nodeR;
        int[] nodeG = scratch.nodeG;
        int[] nodeB = scratch.nodeB;
        int[] nodeA = scratch.nodeA;
        int[] nodeLight = scratch.nodeLight;
        float[] nodeEmissive = scratch.nodeEmissive;
        Vec3 prevTangent = UNIT_X;
        Vec3 prevBaseA = UNIT_Y;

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
                Vec3 refUp = Math.abs(tan.y) > 0.92D ? UNIT_X : UNIT_Y;
                sA = tan.cross(refUp);
                if (sA.lengthSqr() < 1.0E-6D) {
                    sA = tan.cross(UNIT_Z);
                }
                sA = sA.normalize();
            } else {
                Vec3 proj = prevBaseA.subtract(tan.scale(prevBaseA.dot(tan)));
                if (proj.lengthSqr() > 1.0E-6D) {
                    sA = proj.normalize();
                } else {
                    Vec3 refUp = Math.abs(tan.y) > 0.92D ? UNIT_X : UNIT_Y;
                    sA = tan.cross(refUp).normalize();
                }
            }
            prevBaseA = sA;
            Vec3 sB = tan.cross(sA).normalize();

            float nodeProgress = i / (float) Math.max(1, n - 1);
            float twist =
                    HyphalVerletRope.helicalTwistAngle(nodeProgress, morphology, entity.getTwistAngle(), reducedMotion);
            if (twist != 0.0F) {
                float ct = (float) Math.cos(twist);
                float st = (float) Math.sin(twist);
                unitA[i] = sA.scale(ct).add(sB.scale(st));
                unitB[i] = sB.scale(ct).subtract(sA.scale(st));
            } else {
                unitA[i] = sA;
                unitB[i] = sB;
            }
            float vib = HyphalVerletRope.tendonVibrationOffset(
                    morphology,
                    primed,
                    tensionRatio,
                    nodeProgress,
                    renderTime,
                    reducedMotion,
                    entity.getTwistAngle(),
                    waveAmp);
            float waveDisp = HyphalVerletRope.waveTransverseOffset(wavePos, waveAmp, i, n, reducedMotion);
            Vec3 offset = nodes[i];
            if (vib != 0.0F) {
                offset = offset.add(unitA[i].scale(vib));
            }
            if (waveDisp != 0.0F) {
                offset = offset.add(unitB[i].scale(waveDisp));
            }
            renderPos[i] = offset;
            halfWidths[i] = isMorphing
                    ? HyphalVerletRope.visualHalfWidthBlended(
                            nutrient,
                            nodeProgress,
                            turgor,
                            tensionRatio,
                            prevMorph,
                            morphology,
                            morphProgress,
                            bolusPhase,
                            bolusStrength)
                    : HyphalVerletRope.visualHalfWidth(
                            nutrient, nodeProgress, turgor, tensionRatio, morphology, bolusPhase, bolusStrength);
            HyphalVerletRope.StrandRgba nodeBase = isMorphing
                    ? HyphalVerletRope.lerpStrandRgba(
                            prevBaseRgba,
                            tintedBase,
                            HyphalVerletRope.localMorphBlendFactor(nodeProgress, morphProgress))
                    : tintedBase;

            float pulse = 0.0F;
            if (wavePos >= 0.0F && waveAmp > 0.05F) {
                float physicalProgress = nodeProgress * (physicalNodes.length - 1);
                float distToWave = Math.abs(physicalProgress - wavePos);
                if (distToWave < 2.2F) {
                    pulse = (1.0F - distToWave / 2.2F) * waveAmp;
                }
            }
            float bolus = HyphalVerletRope.bolusPulseAt(nodeProgress, bolusPhase, bolusStrength);
            float morphBoost =
                    HyphalVerletRope.morphologyEmissiveBoost(morphology, nodeProgress, tensionRatio, cauterized);
            float morphWave = isMorphing ? HyphalVerletRope.morphWaveFrontGlow(nodeProgress, morphProgress) : 0.0F;
            float primedPulse = primed
                    ? (MycelialClientConfig.isReducedUiMotion()
                            ? 0.48F
                            : (0.35F + 0.30F * (float) Math.sin((entity.tickCount + partialTick) * 0.45F)))
                    : 0.0F;
            nodeEmissive[i] = Math.min(
                    1.0F,
                    Math.max(Math.max(Math.max(pulse, bolus * 0.85F), morphBoost), Math.max(morphWave, primedPulse)));

            boolean stressedTendon = primed
                    || (morphology == HyphalMorphology.TENDON && tensionRatio > 1.25F && !cauterized && !symbiotic);
            boolean sensoryTip =
                    morphology == HyphalMorphology.EXPLORATORY && nodeProgress > 0.72F && !cauterized && !symbiotic;
            float effectiveMorphBoost = Math.max(morphBoost, Math.max(morphWave, primedPulse));
            int boostR = stressedTendon
                    ? Math.round(effectiveMorphBoost * 195.0F)
                    : (sensoryTip || isMorphing ? Math.round(effectiveMorphBoost * 110.0F) : 0);
            int boostG = stressedTendon
                    ? Math.round(effectiveMorphBoost * 120.0F)
                    : (sensoryTip || isMorphing ? Math.round(effectiveMorphBoost * 165.0F) : 0);
            int boostB = stressedTendon
                    ? Math.round(effectiveMorphBoost * 25.0F)
                    : (sensoryTip || isMorphing ? Math.round(effectiveMorphBoost * 210.0F) : 0);

            nodeR[i] = Math.min(
                    255, Math.round(nodeBase.r() + pulse * 175.0F + bolus * (symbiotic ? 110.0F : 135.0F)) + boostR);
            nodeG[i] = Math.min(
                    255, Math.round(nodeBase.g() + pulse * 95.0F + bolus * (symbiotic ? 165.0F : 75.0F)) + boostG);
            nodeB[i] = Math.min(
                    255, Math.round(nodeBase.b() + pulse * 195.0F + bolus * (symbiotic ? 130.0F : 95.0F)) + boostB);
            nodeA[i] = Math.min(255, Math.round(nodeBase.a() * nutrientOpacity + (pulse + bolus * 0.5F) * 75.0F));

            int baseLight = LevelRenderer.getLightColor(entity.level(), BlockPos.containing(nodes[i]));
            float glow = Math.max(Math.max(pulse, bolus * 0.7F), effectiveMorphBoost * 0.85F);
            if (glow > 0.15F) {
                int blk = Math.max(LightTexture.block(baseLight), Math.min(15, Math.round(glow * 15.0F)));
                int sky = Math.max(LightTexture.sky(baseLight), Math.min(15, Math.round(glow * 12.0F)));
                baseLight = LightTexture.pack(blk, sky);
            }
            nodeLight[i] = baseLight;
        }

        PoseStack.Pose pose = poseStack.last();
        float uvScroll = (entity.hasActiveBolus() && !reducedMotion) ? -(renderTime * 0.035F) : 0.0F;
        float[] cosTable = sides >= 6 ? HEX_COS : QUAD_COS;
        float[] sinTable = sides >= 6 ? HEX_SIN : QUAD_SIN;

        float accV = uvScroll;
        for (int i = 0; i < n - 1; i++) {
            Vec3 p0 = renderPos[i].subtract(origin);
            Vec3 p1 = renderPos[i + 1].subtract(origin);
            Vec3 dir = p1.subtract(p0);
            double segLenSq = dir.lengthSqr();
            if (segLenSq < 1.0E-6D) {
                continue;
            }
            double segLen = Math.sqrt(segLenSq);
            float v0 = accV;
            accV += (float) (segLen * 1.5D);
            float v1 = accV;

            ResourceLocation texture = Math.abs(dir.y) / segLen > 0.75D ? CLIMB_TEXTURE : VEIN_TEXTURE;
            VertexConsumer vc = bufferSource.getBuffer(RenderType.entityTranslucent(texture));

            if (sides >= 4) {
                emitVolumetricSegment(
                        vc,
                        pose,
                        p0,
                        p1,
                        unitA[i],
                        unitB[i],
                        unitA[i + 1],
                        unitB[i + 1],
                        halfWidths[i],
                        halfWidths[i + 1],
                        scaleA,
                        scaleB,
                        cosTable,
                        sinTable,
                        v0,
                        v1,
                        nodeR[i],
                        nodeG[i],
                        nodeB[i],
                        nodeA[i],
                        nodeLight[i],
                        nodeR[i + 1],
                        nodeG[i + 1],
                        nodeB[i + 1],
                        nodeA[i + 1],
                        nodeLight[i + 1]);
            } else {
                emitCrossedRibbonPair(
                        vc, pose, p0, p1, unitA, unitB, halfWidths, v0, v1, nodeR, nodeG, nodeB, nodeA, nodeLight, i);
            }

            float maxEmissive = Math.max(nodeEmissive[i], nodeEmissive[i + 1]);
            if (sides >= 4 && maxEmissive > 0.12F) {
                VertexConsumer glowVc = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(VEIN_TEXTURE));
                int ga0 = Math.round(nodeEmissive[i] * 165.0F);
                int ga1 = Math.round(nodeEmissive[i + 1] * 165.0F);
                boolean stressedTendon = primed
                        || (morphology == HyphalMorphology.TENDON && tensionRatio > 1.25F && !cauterized && !symbiotic);
                boolean sensoryTip = morphology == HyphalMorphology.EXPLORATORY
                        && (i / (float) Math.max(1, n - 1)) > 0.72F
                        && !cauterized
                        && !symbiotic;
                int gr = symbiotic ? 90 : (stressedTendon ? 255 : (sensoryTip ? 175 : 210));
                int gg = symbiotic ? 245 : (stressedTendon ? 175 : (sensoryTip ? 225 : 135));
                int gb = symbiotic ? 215 : (stressedTendon ? 55 : (sensoryTip ? 255 : 255));
                emitVolumetricSegment(
                        glowVc,
                        pose,
                        p0,
                        p1,
                        unitA[i],
                        unitB[i],
                        unitA[i + 1],
                        unitB[i + 1],
                        halfWidths[i] * 1.14F,
                        halfWidths[i + 1] * 1.14F,
                        scaleA,
                        scaleB,
                        QUAD_COS,
                        QUAD_SIN,
                        v0,
                        v1,
                        gr,
                        gg,
                        gb,
                        ga0,
                        LightTexture.FULL_BRIGHT,
                        gr,
                        gg,
                        gb,
                        ga1,
                        LightTexture.FULL_BRIGHT);
            }
        }

        // 3D organic octahedral bulbs or closed conical end-caps (culled beyond 48m)
        if (sides >= 4 && witherProgress < 0.85F) {
            if (entity.hasRoot()) {
                emitEndpointBulb(
                        bufferSource,
                        pose,
                        renderPos[0].subtract(origin),
                        renderPos[1].subtract(renderPos[0]),
                        unitA[0],
                        unitB[0],
                        halfWidths[0] * 1.45F,
                        tintedBase,
                        nutrientOpacity,
                        nodeLight[0]);
            } else {
                emitEndCap(
                        bufferSource,
                        pose,
                        renderPos[0].subtract(origin),
                        renderPos[0].subtract(renderPos[1]),
                        unitA[0],
                        unitB[0],
                        halfWidths[0],
                        scaleA,
                        scaleB,
                        nodeR[0],
                        nodeG[0],
                        nodeB[0],
                        nodeA[0],
                        nodeLight[0]);
            }

            boolean hasDistalBulb =
                    entity.isAnastomosed() || (morphology == HyphalMorphology.EXPLORATORY && !entity.isPinEnd());
            if (hasDistalBulb) {
                float tipScale = entity.isAnastomosed() ? 1.35F : 1.25F;
                int tipLight = morphology == HyphalMorphology.EXPLORATORY && !cauterized
                        ? LightTexture.FULL_BRIGHT
                        : nodeLight[n - 1];
                emitEndpointBulb(
                        bufferSource,
                        pose,
                        renderPos[n - 1].subtract(origin),
                        renderPos[n - 1].subtract(renderPos[n - 2]),
                        unitA[n - 1],
                        unitB[n - 1],
                        halfWidths[n - 1] * tipScale,
                        tintedBase,
                        nutrientOpacity,
                        tipLight);
            } else if (!entity.isPinEnd()) {
                emitEndCap(
                        bufferSource,
                        pose,
                        renderPos[n - 1].subtract(origin),
                        renderPos[n - 1].subtract(renderPos[n - 2]),
                        unitA[n - 1],
                        unitB[n - 1],
                        halfWidths[n - 1],
                        scaleA,
                        scaleB,
                        nodeR[n - 1],
                        nodeG[n - 1],
                        nodeB[n - 1],
                        nodeA[n - 1],
                        nodeLight[n - 1]);
            }
        }

        // 3D mature spore sacs along SPORANGIAL organ strands with breathing & bioluminescence
        if (morphology == HyphalMorphology.SPORANGIAL && !cauterized && witherProgress < 0.85F) {
            float charge = entity.getSporangialCharge();
            if (charge >= 0.20F) {
                int sacLight = charge >= 0.70F ? LightTexture.FULL_BRIGHT : nodeLight[n / 2];
                HyphalVerletRope.StrandRgba sacTint = symbiotic
                        ? new HyphalVerletRope.StrandRgba(75, 225, 195, tintedBase.a())
                        : (charge >= 0.70F
                                ? new HyphalVerletRope.StrandRgba(
                                        Math.min(255, tintedBase.r() + 55),
                                        Math.min(255, tintedBase.g() + 35),
                                        Math.min(255, tintedBase.b() + 10),
                                        tintedBase.a())
                                : tintedBase);
                float[] sacFractions = {0.30F, 0.55F, 0.80F};
                for (float frac : sacFractions) {
                    int idx = Math.max(1, Math.min(n - 2, Math.round((n - 1) * frac)));
                    float breathing =
                            HyphalVerletRope.sporangialBreathingScale(charge, renderTime + frac * 17.0F, reducedMotion);
                    float sacR = HyphalVerletRope.sporangialSacRadius(halfWidths[idx], charge) * breathing;
                    if (sacR > 0.0F) {
                        Vec3 sacCenter = renderPos[idx].subtract(origin);
                        Vec3 dirVec = renderPos[Math.min(n - 1, idx + 1)].subtract(renderPos[Math.max(0, idx - 1)]);
                        emitEndpointBulb(
                                bufferSource,
                                pose,
                                sacCenter,
                                dirVec,
                                unitA[idx],
                                unitB[idx],
                                sacR,
                                sacTint,
                                nutrientOpacity,
                                sacLight);
                        if (sides >= 4 && charge >= 0.50F) {
                            int haloAlpha = Math.round(charge * 155.0F);
                            HyphalVerletRope.StrandRgba haloTint = symbiotic
                                    ? new HyphalVerletRope.StrandRgba(90, 245, 215, haloAlpha)
                                    : new HyphalVerletRope.StrandRgba(245, 185, 255, haloAlpha);
                            emitBulbWithRenderType(
                                    bufferSource.getBuffer(RenderType.entityTranslucentEmissive(ROOT_DOT_TEXTURE)),
                                    pose,
                                    sacCenter,
                                    dirVec,
                                    unitA[idx],
                                    unitB[idx],
                                    sacR * 1.18F,
                                    haloTint,
                                    1.0F,
                                    LightTexture.FULL_BRIGHT);
                        }
                    }
                }
            }
        }

        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private static void emitVolumetricSegment(
            VertexConsumer vc,
            PoseStack.Pose pose,
            Vec3 p0,
            Vec3 p1,
            Vec3 a0,
            Vec3 b0,
            Vec3 a1,
            Vec3 b1,
            float r0,
            float r1,
            float scaleA,
            float scaleB,
            float[] cosTable,
            float[] sinTable,
            float v0,
            float v1,
            int cr0,
            int cg0,
            int cb0,
            int ca0,
            int light0,
            int cr1,
            int cg1,
            int cb1,
            int ca1,
            int light1) {
        int sides = cosTable.length;
        for (int k = 0; k < sides; k++) {
            int next = (k + 1) % sides;
            float u0 = k / (float) sides;
            float u1 = (k + 1) / (float) sides;

            float caK = cosTable[k] * scaleA;
            float sbK = sinTable[k] * scaleB;
            float caN = cosTable[next] * scaleA;
            float sbN = sinTable[next] * scaleB;

            Vec3 n0A = a0.scale(caK).add(b0.scale(sbK));
            Vec3 n0B = a0.scale(caN).add(b0.scale(sbN));
            Vec3 n1A = a1.scale(caK).add(b1.scale(sbK));
            Vec3 n1B = a1.scale(caN).add(b1.scale(sbN));

            vc.addVertex(pose, (float) (p0.x + n0A.x * r0), (float) (p0.y + n0A.y * r0), (float) (p0.z + n0A.z * r0))
                    .setColor(cr0, cg0, cb0, ca0)
                    .setUv(u0, v0)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light0)
                    .setNormal(pose, (float) n0A.x, (float) n0A.y, (float) n0A.z);
            vc.addVertex(pose, (float) (p0.x + n0B.x * r0), (float) (p0.y + n0B.y * r0), (float) (p0.z + n0B.z * r0))
                    .setColor(cr0, cg0, cb0, ca0)
                    .setUv(u1, v0)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light0)
                    .setNormal(pose, (float) n0B.x, (float) n0B.y, (float) n0B.z);
            vc.addVertex(pose, (float) (p1.x + n1B.x * r1), (float) (p1.y + n1B.y * r1), (float) (p1.z + n1B.z * r1))
                    .setColor(cr1, cg1, cb1, ca1)
                    .setUv(u1, v1)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light1)
                    .setNormal(pose, (float) n1B.x, (float) n1B.y, (float) n1B.z);
            vc.addVertex(pose, (float) (p1.x + n1A.x * r1), (float) (p1.y + n1A.y * r1), (float) (p1.z + n1A.z * r1))
                    .setColor(cr1, cg1, cb1, ca1)
                    .setUv(u0, v1)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light1)
                    .setNormal(pose, (float) n1A.x, (float) n1A.y, (float) n1A.z);
        }
    }

    private static void emitEndpointBulb(
            MultiBufferSource bufferSource,
            PoseStack.Pose pose,
            Vec3 center,
            Vec3 dirVec,
            Vec3 axisA,
            Vec3 axisB,
            float radius,
            HyphalVerletRope.StrandRgba tintedBase,
            float nutrientOpacity,
            int packedLight) {
        emitBulbWithRenderType(
                bufferSource.getBuffer(RenderType.entityTranslucent(ROOT_DOT_TEXTURE)),
                pose,
                center,
                dirVec,
                axisA,
                axisB,
                radius,
                tintedBase,
                nutrientOpacity,
                packedLight);
    }

    private static void emitBulbWithRenderType(
            VertexConsumer vc,
            PoseStack.Pose pose,
            Vec3 center,
            Vec3 dirVec,
            Vec3 axisA,
            Vec3 axisB,
            float radius,
            HyphalVerletRope.StrandRgba tintedBase,
            float nutrientOpacity,
            int packedLight) {
        int ka = Math.round(tintedBase.a() * nutrientOpacity * 0.94F);
        int kr = Math.min(255, tintedBase.r() + 45);
        int kg = Math.min(255, tintedBase.g() + 18);
        int kb = Math.min(255, tintedBase.b() + 65);

        Vec3 tan = dirVec.lengthSqr() > 1.0E-6D ? dirVec.normalize() : new Vec3(0.0D, 0.0D, 1.0D);
        Vec3 apexPos = center.add(tan.scale(radius * 1.15D));
        Vec3 apexNeg = center.subtract(tan.scale(radius * 1.15D));

        for (int k = 0; k < 4; k++) {
            int next = (k + 1) % 4;
            Vec3 rA = axisA.scale(QUAD_COS[k]).add(axisB.scale(QUAD_SIN[k])).scale(radius);
            Vec3 rB =
                    axisA.scale(QUAD_COS[next]).add(axisB.scale(QUAD_SIN[next])).scale(radius);
            Vec3 pA = center.add(rA);
            Vec3 pB = center.add(rB);
            Vec3 nPos = rA.add(rB).add(tan.scale(radius)).normalize();
            Vec3 nNeg = rA.add(rB).subtract(tan.scale(radius)).normalize();

            emitTriAsQuad(vc, pose, pA, pB, apexPos, nPos, kr, kg, kb, ka, packedLight);
            emitTriAsQuad(vc, pose, pB, pA, apexNeg, nNeg, kr, kg, kb, ka, packedLight);
        }
    }

    private static void emitEndCap(
            MultiBufferSource bufferSource,
            PoseStack.Pose pose,
            Vec3 center,
            Vec3 outwardDir,
            Vec3 axisA,
            Vec3 axisB,
            float radius,
            float scaleA,
            float scaleB,
            int r,
            int g,
            int b,
            int a,
            int packedLight) {
        Vec3 tan = outwardDir.lengthSqr() > 1.0E-6D ? outwardDir.normalize() : new Vec3(0.0D, -1.0D, 0.0D);
        Vec3 apex = center.add(tan.scale(radius * 1.35D));
        VertexConsumer vc = bufferSource.getBuffer(RenderType.entityTranslucent(VEIN_TEXTURE));
        for (int k = 0; k < 4; k++) {
            int next = (k + 1) % 4;
            Vec3 rA = axisA.scale(QUAD_COS[k] * scaleA)
                    .add(axisB.scale(QUAD_SIN[k] * scaleB))
                    .scale(radius);
            Vec3 rB = axisA.scale(QUAD_COS[next] * scaleA)
                    .add(axisB.scale(QUAD_SIN[next] * scaleB))
                    .scale(radius);
            Vec3 normal = rA.add(rB).add(tan.scale(radius)).normalize();
            emitTriAsQuad(vc, pose, center.add(rA), center.add(rB), apex, normal, r, g, b, a, packedLight);
        }
    }

    private static void emitTriAsQuad(
            VertexConsumer vc,
            PoseStack.Pose pose,
            Vec3 a,
            Vec3 b,
            Vec3 apex,
            Vec3 normal,
            int r,
            int g,
            int bCol,
            int aCol,
            int packedLight) {
        float nx = (float) normal.x;
        float ny = (float) normal.y;
        float nz = (float) normal.z;
        vc.addVertex(pose, (float) a.x, (float) a.y, (float) a.z)
                .setColor(r, g, bCol, aCol)
                .setUv(0.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(packedLight)
                .setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, (float) b.x, (float) b.y, (float) b.z)
                .setColor(r, g, bCol, aCol)
                .setUv(1.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(packedLight)
                .setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, (float) apex.x, (float) apex.y, (float) apex.z)
                .setColor(r, g, bCol, aCol)
                .setUv(0.5F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(packedLight)
                .setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, (float) apex.x, (float) apex.y, (float) apex.z)
                .setColor(r, g, bCol, aCol)
                .setUv(0.5F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(packedLight)
                .setNormal(pose, nx, ny, nz);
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
            int r0,
            int g0,
            int b0,
            int a0,
            int light0,
            int r1,
            int g1,
            int b1,
            int a1,
            int light1) {
        float nx = (float) normal.x;
        float ny = (float) normal.y;
        float nz = (float) normal.z;

        vc.addVertex(pose, (float) (p0.x - offset0.x), (float) (p0.y - offset0.y), (float) (p0.z - offset0.z))
                .setColor(r0, g0, b0, a0)
                .setUv(0.0F, v0)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light0)
                .setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, (float) (p0.x + offset0.x), (float) (p0.y + offset0.y), (float) (p0.z + offset0.z))
                .setColor(r0, g0, b0, a0)
                .setUv(1.0F, v0)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light0)
                .setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, (float) (p1.x + offset1.x), (float) (p1.y + offset1.y), (float) (p1.z + offset1.z))
                .setColor(r1, g1, b1, a1)
                .setUv(1.0F, v1)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light1)
                .setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, (float) (p1.x - offset1.x), (float) (p1.y - offset1.y), (float) (p1.z - offset1.z))
                .setColor(r1, g1, b1, a1)
                .setUv(0.0F, v1)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light1)
                .setNormal(pose, nx, ny, nz);
    }

    private static void emitCrossedRibbonPair(
            VertexConsumer vc,
            PoseStack.Pose pose,
            Vec3 p0,
            Vec3 p1,
            Vec3[] unitA,
            Vec3[] unitB,
            float[] halfWidths,
            float v0,
            float v1,
            int[] nodeR,
            int[] nodeG,
            int[] nodeB,
            int[] nodeA,
            int[] nodeLight,
            int i) {
        Vec3[] off0 = {unitA[i].scale(halfWidths[i]), unitB[i].scale(halfWidths[i])};
        Vec3[] off1 = {unitA[i + 1].scale(halfWidths[i + 1]), unitB[i + 1].scale(halfWidths[i + 1])};
        Vec3[] normals = {unitB[i], unitA[i]};
        int r0 = nodeR[i];
        int g0 = nodeG[i];
        int b0 = nodeB[i];
        int a0 = nodeA[i];
        int l0 = nodeLight[i];
        int r1 = nodeR[i + 1];
        int g1 = nodeG[i + 1];
        int b1 = nodeB[i + 1];
        int a1 = nodeA[i + 1];
        int l1 = nodeLight[i + 1];
        for (int plane = 0; plane < 2; plane++) {
            emitRibbonQuad(
                    vc,
                    pose,
                    p0,
                    p1,
                    off0[plane],
                    off1[plane],
                    normals[plane],
                    v0,
                    v1,
                    r0,
                    g0,
                    b0,
                    a0,
                    l0,
                    r1,
                    g1,
                    b1,
                    a1,
                    l1);
        }
    }
}
