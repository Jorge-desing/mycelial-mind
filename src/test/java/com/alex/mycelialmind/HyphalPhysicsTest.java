package com.alex.mycelialmind;

import static org.junit.jupiter.api.Assertions.*;

import com.alex.mycelialmind.hive.HiveDoctrine;
import com.alex.mycelialmind.hive.HyphalMorphology;
import com.alex.mycelialmind.hive.HyphalPhysics;
import com.alex.mycelialmind.hive.HyphalVerletRope;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * Pure headless JUnit 5 tests for Hyphal entity drag, mechanical wave decay,
 * fluid turgor calculation, and Verlet filament rope physics.
 */
class HyphalPhysicsTest {
    @Test
    void unsafeVisualCurveFallsBackToPhysicalCuttingPath() {
        assertEquals(0, HyphalVerletRope.safeVisualNodes(new Vec3[0], 0.2D, (a, b) -> true).length);
        assertEquals(1, HyphalVerletRope.safeVisualNodes(new Vec3[] {Vec3.ZERO}, 0.2D, (a, b) -> true).length);
        Vec3[] corner = {new Vec3(0, 0, 0), new Vec3(1, 0, 0), new Vec3(1, 0, 1)};
        assertArrayEquals(corner, HyphalVerletRope.safeVisualNodes(corner, 0.01D, (a, b) -> true));
        assertArrayEquals(corner, HyphalVerletRope.safeVisualNodes(corner, 1.0D, (a, b) -> false));
        assertTrue(HyphalVerletRope.safeVisualNodes(corner, 1.0D, (a, b) -> true).length > corner.length);
    }

    @Test
    void visualSmoothingPreservesEndpointsAndRoundsCornerWithoutOvershoot() {
        Vec3[] nodes = {new Vec3(0, 0, 0), new Vec3(1, 0, 0), new Vec3(1, 0, 1)};
        Vec3[] smooth = HyphalVerletRope.smoothVisualNodes(nodes);
        assertEquals(nodes[0], smooth[0]);
        assertEquals(nodes[2], smooth[smooth.length - 1]);
        assertTrue(smooth.length > nodes.length);
        for (Vec3 point : smooth) {
            assertTrue(point.x >= 0 && point.x <= 1 && point.z >= 0 && point.z <= 1);
            assertEquals(0, point.y, 1.0E-9D);
        }
        assertFalse(java.util.Arrays.asList(smooth).contains(nodes[1]));
    }

    @Test
    void routeSlackIsAppliedWithoutChangingStoredLengthOrFreeEnds() {
        double saved = 7.23D;
        assertEquals(saved * (1.15D / 1.03D), HyphalVerletRope.effectiveRestLength(saved, true, true), 1.0E-9D);
        assertEquals(saved, HyphalVerletRope.effectiveRestLength(saved, true, false), 1.0E-9D);
        assertEquals(saved, HyphalVerletRope.effectiveRestLength(saved, false, true), 1.0E-9D);
        Vec3[] oldNodes = {Vec3.ZERO, new Vec3(1, 0, 0)};
        Vec3[] grownNodes = {Vec3.ZERO, new Vec3(1, 0, 0), new Vec3(2, 0, 0)};
        Vec3[] history = HyphalVerletRope.growthRenderHistory(oldNodes, grownNodes);
        assertNotNull(history);
        assertEquals(oldNodes[1], history[2]);
        assertNull(HyphalVerletRope.growthRenderHistory(oldNodes, new Vec3[] {Vec3.ZERO, Vec3.ZERO}));
        assertNull(
                HyphalVerletRope.growthRenderHistory(oldNodes, new Vec3[] {new Vec3(5, 0, 0), Vec3.ZERO, Vec3.ZERO}));
    }

    @Test
    void visualWidthAndOpacityIncreaseWithNutrients() {
        float previousWidth = 0.0F;
        float previousOpacity = 0.0F;
        for (int nutrient = 0; nutrient <= HyphalPhysics.MAX_NUTRIENT; nutrient++) {
            float width = HyphalVerletRope.visualHalfWidth(nutrient, 0.5F, 0.5F);
            float opacity = HyphalVerletRope.visualNutrientOpacity(nutrient);
            assertTrue(width > previousWidth);
            assertTrue(opacity > previousOpacity);
            previousWidth = width;
            previousOpacity = opacity;
        }
        assertEquals(0.15F, HyphalVerletRope.visualNutrientOpacity(0), 1.0E-5F);
        assertEquals(1.0F, HyphalVerletRope.visualNutrientOpacity(HyphalPhysics.MAX_NUTRIENT), 1.0E-5F);
    }

    @Test
    void entityDragSlowsNonMycelialBoostsMycelialAndMitigatesBootsOrSneak() {
        assertEquals(1.10F, HyphalPhysics.computeEntityDragFactor(3, 1.0F, true, false, false), 1.0E-4F);
        assertEquals(1.0F, HyphalPhysics.computeEntityDragFactor(1, 1.0F, false, false, false), 1.0E-4F);

        float denseBare = HyphalPhysics.computeEntityDragFactor(3, 0.80F, false, false, false);
        float denseBoots = HyphalPhysics.computeEntityDragFactor(3, 0.80F, false, true, false);
        float denseSneak = HyphalPhysics.computeEntityDragFactor(3, 0.80F, false, false, true);

        assertTrue(denseBare < 0.75F, "Dense turgid vein should significantly slow unarmored non-mycelial entities");
        assertTrue(denseBoots > denseBare && denseBoots < 1.0F, "Chitin boots should mitigate 50% of drag");
        assertEquals(1.0F - (1.0F - denseBare) * 0.50F, denseBoots, 1.0E-4F);
        assertEquals(denseBoots, denseSneak, 1.0E-4F);
    }

    @Test
    void mechanicalWaveDecaysMonotonicallyAndDetachesFragileDryVeins() {
        float amp = 1.0F;
        for (int hop = 0; hop < 8; hop++) {
            float next = HyphalPhysics.nextWaveAmplitude(amp);
            assertTrue(next < amp || next == 0.0F);
            amp = next;
        }
        float low = HyphalPhysics.nextWaveAmplitude(0.09F);
        assertEquals(0.0F, low, 1.0E-5F, "Amplitudes below WAVE_MIN_AMPLITUDE should terminate to 0");

        assertTrue(HyphalPhysics.shouldDetachFromWave(0.80F, 0, 0.20F));
        assertFalse(HyphalPhysics.shouldDetachFromWave(0.80F, 1, 0.20F));
        assertFalse(HyphalPhysics.shouldDetachFromWave(0.80F, 0, 0.80F));
        assertFalse(HyphalPhysics.shouldDetachFromWave(0.40F, 0, 0.10F));
    }

    @Test
    void fluidTurgorRespondsToNutrientsMoistureHeatAndPressurizesThreshold() {
        float dryRoot = HyphalPhysics.computeTurgor(15, false, false);
        float wetRoot = HyphalPhysics.computeTurgor(15, true, false);
        float hotRoot = HyphalPhysics.computeTurgor(15, false, true);
        float starvedHot = HyphalPhysics.computeTurgor(0, false, true);

        assertEquals(0.70F, dryRoot, 1.0E-4F);
        assertEquals(0.95F, wetRoot, 1.0E-4F);
        assertEquals(0.35F, hotRoot, 1.0E-4F);
        assertEquals(0.0F, starvedHot, 1.0E-4F);

        assertTrue(HyphalPhysics.isPressurizedForSpray(dryRoot));
        assertTrue(HyphalPhysics.isPressurizedForSpray(wetRoot));
        assertFalse(HyphalPhysics.isPressurizedForSpray(hotRoot));
    }

    @Test
    void verletRopeSagsUnderGravityPinsEndsDeflectsAndSnapsUnderExcessTension() {
        Vec3 anchorA = new Vec3(0.5D, 10.5D, 0.5D);
        Vec3 anchorB = new Vec3(4.5D, 10.5D, 0.5D);
        int n = HyphalVerletRope.DEFAULT_NODE_COUNT;
        Vec3[] pos = HyphalVerletRope.initLine(anchorA, anchorB, n);
        Vec3[] prev = pos.clone();
        double restLength = anchorA.distanceTo(anchorB) * 1.05D;
        double segLen = restLength / (double) (n - 1);

        for (int step = 0; step < 15; step++) {
            HyphalVerletRope.stepVerlet(
                    pos,
                    prev,
                    anchorA,
                    anchorB,
                    segLen,
                    HyphalVerletRope.DEFAULT_GRAVITY,
                    HyphalVerletRope.DEFAULT_DAMPING,
                    Vec3.ZERO,
                    HyphalVerletRope.DEFAULT_CONSTRAINT_ITERATIONS);
        }

        assertEquals(anchorA, pos[0]);
        assertEquals(anchorB, pos[n - 1]);
        assertTrue(pos[n / 2].y < anchorA.y - 0.10D, "Midpoint should sag below horizontal anchor line");

        Vec3 beforeHit = pos[n / 2];
        HyphalVerletRope.applyEntityImpulse(pos, prev, beforeHit, new Vec3(0.0D, 0.0D, 0.5D), 1.5D);
        assertTrue(pos[n / 2].z > beforeHit.z, "Entity velocity impulse should deflect nearby filament nodes");

        // Overstretch beyond max tension ratio -> snap threshold reached
        Vec3 pulledB = new Vec3(12.5D, 10.5D, 0.5D);
        HyphalVerletRope.stepVerlet(
                pos,
                prev,
                anchorA,
                pulledB,
                segLen,
                HyphalVerletRope.DEFAULT_GRAVITY,
                HyphalVerletRope.DEFAULT_DAMPING,
                Vec3.ZERO,
                1);
        double tension = HyphalVerletRope.computeTensionRatio(pos, restLength);
        assertTrue(
                HyphalVerletRope.shouldSnap(tension, HyphalVerletRope.DEFAULT_MAX_TENSION_RATIO),
                "Overstretched rope should exceed tension snap threshold");
    }

    @Test
    void verletSingleEndpointPinHangsAndCollidesWithSolidTerrain() {
        Vec3 anchorA = new Vec3(0.5D, 11.0D, 0.5D);
        Vec3 anchorB = new Vec3(4.5D, 11.0D, 0.5D);
        int n = 9;
        Vec3[] pos = HyphalVerletRope.initLine(anchorA, anchorB, n);
        Vec3[] prev = pos.clone();
        double segLen = anchorA.distanceTo(anchorB) / (double) (n - 1);

        boolean touchedAny = false;
        for (int step = 0; step < 30; step++) {
            boolean hit = HyphalVerletRope.stepVerlet(
                    pos,
                    prev,
                    anchorA,
                    anchorB,
                    true,
                    false,
                    segLen,
                    HyphalVerletRope.DEFAULT_GRAVITY,
                    HyphalVerletRope.DEFAULT_DAMPING,
                    Vec3.ZERO,
                    HyphalVerletRope.DEFAULT_CONSTRAINT_ITERATIONS,
                    bp -> bp.getY() <= 9);
            touchedAny |= hit;
        }

        assertEquals(anchorA, pos[0], "Pinned root endpoint must stay fixed");
        assertTrue(pos[n - 1].y < anchorB.y - 0.5D, "Unpinned tip endpoint should hang under gravity");
        assertTrue(touchedAny, "Hanging rope should collide with solid floor at y <= 9");
        for (Vec3 node : pos) {
            assertTrue(node.y >= 10.0D, "Solid terrain collision must keep nodes above y=9 floor, got " + node.y);
        }
    }

    @Test
    void verletSplitAndExtendRespectNodeBoundsAndSplitContinuously() {
        Vec3[] shortRope = HyphalVerletRope.initLine(new Vec3(0, 10, 0), new Vec3(2, 10, 0), 3);
        assertNull(HyphalVerletRope.splitRope(shortRope, 1), "Strands with < 4 nodes must not split");

        Vec3[] longRope = HyphalVerletRope.initLine(new Vec3(0, 10, 0), new Vec3(7, 10, 0), 8);
        HyphalVerletRope.SplitResult split = HyphalVerletRope.splitRope(longRope, 3);
        assertNotNull(split);
        assertEquals(4, split.rootSegment().length);
        assertEquals(4, split.severedSegment().length);
        assertEquals(longRope[0], split.rootSegment()[0]);
        assertEquals(longRope[7], split.severedSegment()[3]);

        Vec3[] grown = HyphalVerletRope.extendRope(shortRope, new Vec3(3, 10, 0), HyphalVerletRope.MAX_NODE_COUNT);
        assertEquals(4, grown.length);
        assertEquals(new Vec3(3, 10, 0), grown[3]);
        assertEquals(3, HyphalVerletRope.findClosestNodeIndex(grown, new Vec3(3.1, 10, 0)));

        Vec3[] capped =
                HyphalVerletRope.initLine(new Vec3(0, 10, 0), new Vec3(15, 10, 0), HyphalVerletRope.MAX_NODE_COUNT);
        Vec3[] afterCap = HyphalVerletRope.extendRope(capped, new Vec3(16, 10, 0), HyphalVerletRope.MAX_NODE_COUNT);
        assertEquals(HyphalVerletRope.MAX_NODE_COUNT, afterCap.length, "extendRope must not exceed MAX_NODE_COUNT");
    }

    @Test
    void lengthScalingDarkensAndIncreasesOpacityFromShortToLongStrands() {
        HyphalVerletRope.StrandRgba tiny = HyphalVerletRope.computeColorAndAlphaForLength(2, 0.5D);
        HyphalVerletRope.StrandRgba medium = HyphalVerletRope.computeColorAndAlphaForLength(12, 6.0D);
        HyphalVerletRope.StrandRgba mature = HyphalVerletRope.computeColorAndAlphaForLength(24, 12.0D);

        assertTrue(tiny.a() <= 70, "Very short strands must be nearly transparent, got alpha=" + tiny.a());
        assertTrue(medium.a() > tiny.a() && medium.a() < mature.a(), "Opacity must increase monotonically with length");
        assertEquals(255, mature.a(), "Mature long strands (>=24 nodes / >=12m) must be fully opaque");

        int tinyLuma = tiny.r() + tiny.g() + tiny.b();
        int matureLuma = mature.r() + mature.g() + mature.b();
        assertTrue(matureLuma < tinyLuma / 2, "Long strands must be significantly darker than short strands");

        assertEquals(0, HyphalVerletRope.strengthForLength(3));
        assertEquals(1, HyphalVerletRope.strengthForLength(8));
        assertEquals(2, HyphalVerletRope.strengthForLength(15));
        assertEquals(3, HyphalVerletRope.strengthForLength(24));
    }

    @Test
    void verletRaycastHitsClosestSegmentAndMissesDiagonalEmptySpace() {
        Vec3[] diagonal = HyphalVerletRope.initLine(new Vec3(0.5D, 10.06D, 0.5D), new Vec3(4.5D, 10.06D, 4.5D), 9);

        // Aim directly down onto the midpoint (2.5, 10.06, 2.5)
        HyphalVerletRope.RaycastHit midHit = HyphalVerletRope.raycastClosestSegment(
                diagonal, new Vec3(2.5D, 11.8D, 2.5D), new Vec3(0.0D, -1.0D, 0.0D), 6.0D, 0.45D);
        assertNotNull(midHit, "Ray aimed directly at diagonal midpoint must hit");
        assertTrue(
                midHit.distance() < 0.05D, "Midpoint raycast distance should be near zero, got " + midHit.distance());
        assertEquals(4, midHit.closestNodeIndex());

        // Aim into the empty corner of the diagonal AABB (4.2, 10.06, 0.8) -> >2.3m away from strand
        HyphalVerletRope.RaycastHit missHit = HyphalVerletRope.raycastClosestSegment(
                diagonal, new Vec3(4.2D, 11.8D, 0.8D), new Vec3(0.0D, -1.0D, 0.0D), 6.0D, 0.45D);
        assertNull(missHit, "Ray aimed into empty space inside diagonal AABB must return null");
    }

    @Test
    void turgorModulatesEffectiveGravityAndConstraintStiffness() {
        double lowTurgorGrav = HyphalVerletRope.effectiveGravityForTurgor(0.0F);
        double highTurgorGrav = HyphalVerletRope.effectiveGravityForTurgor(1.0F);
        int lowTurgorIters = HyphalVerletRope.constraintIterationsForTurgor(0.0F);
        int highTurgorIters = HyphalVerletRope.constraintIterationsForTurgor(1.0F);

        assertTrue(highTurgorGrav < lowTurgorGrav, "High turgor should resist gravitational sag more than dry strand");
        assertTrue(highTurgorIters > lowTurgorIters, "High turgor should yield stiffer constraint iterations");
    }

    @Test
    void severRecoilImpartsOutwardVelocityAndWitherDesaturatesColor() {
        Vec3[] pos = HyphalVerletRope.initLine(new Vec3(0.5D, 10.0D, 0.5D), new Vec3(3.5D, 10.0D, 0.5D), 5);
        Vec3[] prev = pos.clone();
        Vec3 posBefore = pos[4];

        HyphalVerletRope.applySeverRecoil(pos, prev, true, new Vec3(4.0D, 10.0D, 0.5D), 0.16D);
        assertEquals(posBefore, pos[4], "Recoil impulse must not teleport pos directly");
        Vec3 impliedVelocity = pos[4].subtract(prev[4]);
        assertTrue(impliedVelocity.x < -0.05D, "Recoil at tip facing +X cutPoint should accelerate backward (-X)");
        assertTrue(impliedVelocity.y > 0.0D, "Recoil should add slight upward snapback velocity");

        HyphalVerletRope.StrandRgba healthy = HyphalVerletRope.computeColorAndAlphaForLength(24, 12.0D);
        HyphalVerletRope.StrandRgba withering = HyphalVerletRope.applyWitherTint(healthy, 0.70F);
        assertTrue(withering.a() < healthy.a(), "Withering must reduce opacity");
        int healthySpread = Math.abs(healthy.b() - healthy.g());
        int witherSpread = Math.abs(withering.b() - withering.g());
        assertTrue(witherSpread < healthySpread, "Withering must desaturate violet hue toward dry ash gray");
    }

    @Test
    void bendingStiffnessResistsSharpKinkMoreWhenTurgid() {
        double dryBend = HyphalVerletRope.bendingStiffnessForTurgor(0.0F);
        double turgidBend = HyphalVerletRope.bendingStiffnessForTurgor(1.0F);
        assertTrue(turgidBend > dryBend);

        Vec3 anchorA = new Vec3(0.0D, 10.0D, 0.0D);
        Vec3 anchorB = new Vec3(2.0D, 10.0D, 0.0D);
        Vec3[] dryPos = {anchorA, new Vec3(1.0D, 9.0D, 0.0D), anchorB};
        Vec3[] dryPrev = dryPos.clone();
        Vec3[] turgidPos = {anchorA, new Vec3(1.0D, 9.0D, 0.0D), anchorB};
        Vec3[] turgidPrev = turgidPos.clone();

        for (int step = 0; step < 5; step++) {
            HyphalVerletRope.stepVerletAdvanced(
                    dryPos, dryPrev, anchorA, anchorB, true, true, 1.45D, 0.0D, 0.94D, dryBend, Vec3.ZERO, 5, null,
                    null);
            HyphalVerletRope.stepVerletAdvanced(
                    turgidPos,
                    turgidPrev,
                    anchorA,
                    anchorB,
                    true,
                    true,
                    1.45D,
                    0.0D,
                    0.94D,
                    turgidBend,
                    Vec3.ZERO,
                    5,
                    null,
                    null);
        }
        assertTrue(
                turgidPos[1].y > dryPos[1].y,
                "Turgid strand with higher bending stiffness should straighten sharp kink faster than dry strand");
    }

    @Test
    void surfaceFrictionDampsTangentialSlidingAndCeilingPushesDownward() {
        Vec3 anchorA = new Vec3(0.5D, 11.0D, 0.5D);
        Vec3 anchorB = new Vec3(3.5D, 11.0D, 0.5D);
        Vec3[] noFricPos = HyphalVerletRope.initLine(anchorA, anchorB, 5);
        Vec3[] noFricPrev = noFricPos.clone();
        Vec3[] highFricPos = HyphalVerletRope.initLine(anchorA, anchorB, 5);
        Vec3[] highFricPrev = highFricPos.clone();

        noFricPrev[2] = noFricPos[2].subtract(0.0D, 0.0D, 0.25D);
        highFricPrev[2] = highFricPos[2].subtract(0.0D, 0.0D, 0.25D);

        HyphalVerletRope.SurfaceCollider noFricFloor = (x, y, z, out) -> {
            if (y < 11.05D) {
                out[0] = x;
                out[1] = 11.05D;
                out[2] = z;
                out[3] = 0.0D;
                return true;
            }
            return false;
        };
        HyphalVerletRope.SurfaceCollider highFricFloor = (x, y, z, out) -> {
            if (y < 11.05D) {
                out[0] = x;
                out[1] = 11.05D;
                out[2] = z;
                out[3] = 0.85D;
                return true;
            }
            return false;
        };

        for (int step = 0; step < 3; step++) {
            HyphalVerletRope.stepVerletAdvanced(
                    noFricPos,
                    noFricPrev,
                    anchorA,
                    anchorB,
                    true,
                    false,
                    0.75D,
                    0.035D,
                    0.94D,
                    0.0D,
                    Vec3.ZERO,
                    4,
                    noFricFloor,
                    null);
            HyphalVerletRope.stepVerletAdvanced(
                    highFricPos,
                    highFricPrev,
                    anchorA,
                    anchorB,
                    true,
                    false,
                    0.75D,
                    0.035D,
                    0.94D,
                    0.0D,
                    Vec3.ZERO,
                    4,
                    highFricFloor,
                    null);
        }
        assertTrue(
                highFricPos[2].z < noFricPos[2].z,
                "High tangential surface friction must damp horizontal sliding along floor");

        // Ceiling push test via stepVerlet Predicate<BlockPos>: ceiling block at y=12 with air below at y=11
        Vec3[] ceilPos = {new Vec3(0.5D, 11.5D, 0.5D), new Vec3(1.5D, 12.4D, 0.5D), new Vec3(2.5D, 11.5D, 0.5D)};
        Vec3[] ceilPrev = ceilPos.clone();
        boolean touchedCeil = HyphalVerletRope.stepVerlet(
                ceilPos,
                ceilPrev,
                ceilPos[0],
                ceilPos[2],
                true,
                true,
                1.25D,
                0.0D,
                0.94D,
                Vec3.ZERO,
                3,
                bp -> bp.getY() >= 12);
        assertTrue(touchedCeil);
        assertTrue(ceilPos[1].y < 12.0D, "Ceiling block with air below must push node downward below y=12");
    }

    @Test
    void fluidBuoyancyViscosityAndFlowCurrentAffectSubmergedStrand() {
        Vec3 anchorA = new Vec3(0.5D, 10.5D, 0.5D);
        Vec3 anchorB = new Vec3(4.5D, 10.5D, 0.5D);
        Vec3[] airPos = HyphalVerletRope.initLine(anchorA, anchorB, 7);
        Vec3[] airPrev = airPos.clone();
        Vec3[] waterPos = HyphalVerletRope.initLine(anchorA, anchorB, 7);
        Vec3[] waterPrev = waterPos.clone();

        HyphalVerletRope.FluidSampler waterFlow = (x, y, z, out) -> {
            out[0] = 0.0D;
            out[1] = 0.0D;
            out[2] = 1.0D;
            out[3] = 0.028D;
            out[4] = 0.84D;
            out[5] = 0.0D;
            return true;
        };

        HyphalVerletRope.StepOutcome waterOutcome = null;
        for (int step = 0; step < 12; step++) {
            HyphalVerletRope.stepVerletAdvanced(
                    airPos, airPrev, anchorA, anchorB, true, true, 0.72D, 0.035D, 0.94D, 0.1D, Vec3.ZERO, 5, null,
                    null);
            waterOutcome = HyphalVerletRope.stepVerletAdvanced(
                    waterPos, waterPrev, anchorA, anchorB, true, true, 0.72D, 0.035D, 0.94D, 0.1D, Vec3.ZERO, 5, null,
                    waterFlow);
        }
        assertNotNull(waterOutcome);
        assertTrue(waterOutcome.inFluid());
        assertFalse(waterOutcome.inHazardFluid());
        assertTrue(waterPos[3].y > airPos[3].y, "Water buoyancy should reduce sag compared to air");
        assertTrue(waterPos[3].z > airPos[3].z + 0.05D, "Water flow along +Z should drift submerged midpoint");
    }

    @Test
    void transverseWaveImpulseAndEntityBoxImpulseMoveInteriorNodesWithoutMovingPins() {
        Vec3 anchorA = new Vec3(0.5D, 10.5D, 0.5D);
        Vec3 anchorB = new Vec3(5.5D, 10.5D, 0.5D);
        Vec3[] pos = HyphalVerletRope.initLine(anchorA, anchorB, 7);
        Vec3[] prev = pos.clone();

        HyphalVerletRope.applyTransverseWaveImpulse(pos, prev, 3.0F, 0.90F, 1, true, true);
        assertEquals(pos[0], prev[0], "Pinned start must not receive wave velocity");
        assertEquals(pos[6], prev[6], "Pinned end must not receive wave velocity");
        assertTrue(pos[3].subtract(prev[3]).lengthSqr() > 1.0E-4D, "Wave center node must receive transverse velocity");

        Vec3[] boxPos = HyphalVerletRope.initLine(anchorA, anchorB, 7);
        Vec3[] boxPrev = boxPos.clone();
        HyphalVerletRope.applyEntityBoxImpulse(
                boxPos, boxPrev, 2.5D, 10.0D, 0.0D, 3.5D, 11.5D, 1.0D, new Vec3(0.0D, 0.0D, 0.4D), true, true);
        assertEquals(boxPos[0], boxPrev[0]);
        assertTrue(boxPos[3].z - boxPrev[3].z > 0.05D, "Entity box impulse should push nearby interior node along +Z");
    }

    @Test
    void poissonStretchThinsVisualWidthUnderTension() {
        float relaxed = HyphalVerletRope.visualHalfWidth(15, 0.5F, 0.8F, 1.0F);
        float stretched = HyphalVerletRope.visualHalfWidth(15, 0.5F, 0.8F, 1.5F);
        assertTrue(stretched < relaxed, "Stretched strand must visibly thin via Poisson effect");
    }

    @Test
    void tropicScoringPrefersDarkMoistSaturatedAndAnastomosisTargetsOverBrightOrHotCells() {
        double ideal = HyphalPhysics.scoreTropicCandidate(4, 70.0F, true, true, 2, false);
        double dimDry = HyphalPhysics.scoreTropicCandidate(2, 10.0F, false, false, 6, false);
        double bright = HyphalPhysics.scoreTropicCandidate(5, 80.0F, true, true, 14, false);
        double scarred = HyphalPhysics.scoreTropicCandidate(5, 80.0F, true, true, 2, true);

        assertTrue(ideal > dimDry, "Dark moist saturated anastomosis cell must outscore dim dry cell");
        assertTrue(bright < -5.0D, "Light >= 13 must reject growth via negative phototropism");
        assertTrue(scarred < -5.0D, "Heat/cauterized scar must reject growth");
    }

    @Test
    void vascularGraphBfsDisconnectsOrphanedBranchesAndPreservesAnastomosedLoops() {
        // After severing the shared trunk: 0-1 is an orphaned branch, while 2-3 remains fed by primary source 3
        boolean[] directPrimary = {false, false, false, true};
        boolean[] cauterized = {false, false, false, false};
        int[][] adj = {{1}, {0}, {3}, {2}};
        int[] nutrients = HyphalPhysics.computeVascularNutrients(4, directPrimary, cauterized, adj);
        assertEquals(0, nutrients[0]);
        assertEquals(0, nutrients[1], "Orphan branch without alternative primary route must lose nutrients");
        assertEquals(13, nutrients[2], "Anastomosed branch connected to secondary primary source must stay fed");
        assertEquals(15, nutrients[3]);

        // Cauterized relay blocks downstream flow
        boolean[] cautPrimary = {true, false};
        boolean[] cautMask = {true, false};
        int[][] cautAdj = {{1}, {0}};
        int[] blocked = HyphalPhysics.computeVascularNutrients(2, cautPrimary, cautMask, cautAdj);
        assertEquals(15, blocked[0]);
        assertEquals(0, blocked[1], "Cauterized strand must seal off downstream nutrient relay");
    }

    @Test
    void midSegmentCollisionPreventsBlockCornerClippingBetweenNodes() {
        // Put nodes on either side of a narrow wall at x in [1.2, 1.8], y <= 11.0 so midpoint hits it
        Vec3[] wallPos = {new Vec3(0.8D, 10.8D, 0.5D), new Vec3(2.2D, 10.8D, 0.5D)};
        Vec3[] wallPrev = wallPos.clone();

        HyphalVerletRope.SurfaceCollider cornerStep = (x, y, z, out) -> {
            if (x >= 1.2D && x <= 1.8D && y <= 11.0D) {
                out[0] = x;
                out[1] = 11.05D;
                out[2] = z;
                out[3] = 0.2D;
                return true;
            }
            return false;
        };

        HyphalVerletRope.StepOutcome outcome = HyphalVerletRope.stepVerletAdvanced(
                wallPos,
                wallPrev,
                wallPos[0],
                wallPos[1],
                false,
                false,
                1.4D,
                0.0D,
                0.94D,
                0.0D,
                Vec3.ZERO,
                3,
                cornerStep,
                null,
                -1.0F,
                0.0F);
        assertTrue(outcome.touchedSolid(), "Midpoint of segment straddling corner must trigger collision");
        assertTrue(wallPos[0].y > 10.85D && wallPos[1].y > 10.85D, "Both endpoints must be lifted clear of corner");
    }

    @Test
    void peristalticBolusIncreasesLocalSagAndVisualWidthAlongStrand() {
        Vec3 anchorA = new Vec3(0.5D, 11.0D, 0.5D);
        Vec3 anchorB = new Vec3(4.5D, 11.0D, 0.5D);
        Vec3[] plainPos = HyphalVerletRope.initLine(anchorA, anchorB, 7);
        Vec3[] plainPrev = plainPos.clone();
        Vec3[] bolusPos = HyphalVerletRope.initLine(anchorA, anchorB, 7);
        Vec3[] bolusPrev = bolusPos.clone();

        for (int step = 0; step < 6; step++) {
            HyphalVerletRope.stepVerletAdvanced(
                    plainPos, plainPrev, anchorA, anchorB, true, true, 0.72D, 0.035D, 0.94D, 0.1D, Vec3.ZERO, 5, null,
                    null, -1.0F, 0.0F);
            HyphalVerletRope.stepVerletAdvanced(
                    bolusPos, bolusPrev, anchorA, anchorB, true, true, 0.72D, 0.035D, 0.94D, 0.1D, Vec3.ZERO, 5, null,
                    null, 0.5F, 1.0F);
        }
        assertTrue(bolusPos[3].y < plainPos[3].y, "Peristaltic mass bolus at midpoint must increase local sag");

        float plainWidth =
                HyphalVerletRope.visualHalfWidth(15, 0.5F, 0.8F, 1.0F, HyphalMorphology.ARTERIAL, -1.0F, 0.0F);
        float bolusWidth =
                HyphalVerletRope.visualHalfWidth(15, 0.5F, 0.8F, 1.0F, HyphalMorphology.ARTERIAL, 0.5F, 1.0F);
        assertTrue(bolusWidth > plainWidth, "Peristaltic bolus peak must widen arterial strand visually");
    }

    @Test
    void morphologyClassificationAndSymbioticDragBehaveDeterministically() {
        assertEquals(
                HyphalMorphology.EXPLORATORY,
                HyphalPhysics.resolveMorphology(true, false, false, false, false, 1, 10, 0.5F, 2.0D, false));
        assertEquals(
                HyphalMorphology.ARTERIAL,
                HyphalPhysics.resolveMorphology(true, true, true, false, false, 1, 10, 0.5F, 2.0D, false));
        assertEquals(
                HyphalMorphology.TENDON,
                HyphalPhysics.resolveMorphology(true, true, false, false, false, 3, 10, 0.5F, 5.5D, true));

        float symAlly = HyphalPhysics.computeEntityDragFactor(
                3, 0.8F, HyphalMorphology.TENDON, true, false, true, false, false);
        float symPlayer = HyphalPhysics.computeEntityDragFactor(
                3, 0.8F, HyphalMorphology.TENDON, true, false, false, false, false);
        float bareTendon = HyphalPhysics.computeEntityDragFactor(
                3, 0.8F, HyphalMorphology.TENDON, false, false, false, false, false);

        assertEquals(1.10F, symAlly, 1.0E-4F);
        assertEquals(1.00F, symPlayer, 1.0E-4F);
        assertTrue(bareTendon < 0.60F, "Hostile tendon must strongly slow unarmored non-mycelial intruders");
        assertEquals(3.0F, HyphalPhysics.TENDON_WHIPLASH_DAMAGE, 1.0E-4F);
        assertEquals(8, HyphalPhysics.MAX_STRANDS_PER_CHUNK);
        assertEquals(0.74F, HyphalMorphology.ARTERIAL.bareDragBase(), 1.0E-4F);
        assertEquals(0.56F, HyphalMorphology.TENDON.bareDragBase(), 1.0E-4F);
    }

    @Test
    void adaptiveSubsteppingAndRayleighDampingStabilizeHighEnergyStrand() {
        Vec3 anchorA = new Vec3(0.5D, 12.0D, 0.5D);
        Vec3 anchorB = new Vec3(5.5D, 12.0D, 0.5D);
        Vec3[] pos = HyphalVerletRope.initCatenary(anchorA, anchorB, 9, 5.4D);
        Vec3[] prev = pos.clone();
        // Inject strong downward velocity spike into midpoint
        prev[4] = pos[4].add(0.0D, 1.2D, 0.0D);
        HyphalVerletRope.SolverWorkspace ws = new HyphalVerletRope.SolverWorkspace();

        HyphalVerletRope.StepOutcome outcome = null;
        for (int step = 0; step < 12; step++) {
            outcome = HyphalVerletRope.stepVerletAdvanced(
                    pos,
                    prev,
                    anchorA,
                    anchorB,
                    true,
                    true,
                    0.68D,
                    0.035D,
                    0.94D,
                    0.25D,
                    Vec3.ZERO,
                    step * 0.2D,
                    0.004D,
                    5,
                    2,
                    HyphalVerletRope.DEFAULT_STRETCH_DAMPING,
                    null,
                    null,
                    -1.0F,
                    0.0F,
                    ws);
        }
        assertNotNull(outcome);
        assertTrue(Double.isFinite(outcome.kineticEnergy()));
        assertTrue(outcome.kineticEnergy() < 0.05D, "Substepping + Rayleigh damping must dissipate impulse smoothly");
        assertTrue(outcome.maxSegmentStrain() < 1.35D, "Max segment strain must remain bounded under 2 substeps");
    }

    @Test
    void initCatenaryProducesNaturalSymmetricSagAndZeroBounce() {
        Vec3 anchorA = new Vec3(0.5D, 12.0D, 0.5D);
        Vec3 anchorB = new Vec3(6.5D, 12.0D, 0.5D);
        Vec3[] cat = HyphalVerletRope.initCatenary(anchorA, anchorB, 9, 6.8D);
        assertEquals(anchorA, cat[0]);
        assertEquals(anchorB, cat[8]);
        assertTrue(cat[4].y < anchorA.y - 0.5D, "Catenary midpoint must start naturally sagged");
        assertEquals(cat[2].y, cat[6].y, 1.0E-9D, "Catenary sag must be symmetric around midpoint");
    }

    @Test
    void catmullRomVisualSplineInterpolatesPhysicalNodesAndRespectsClearance() {
        Vec3[] nodes = {
            new Vec3(0.0D, 10.0D, 0.0D),
            new Vec3(1.0D, 9.6D, 0.0D),
            new Vec3(2.0D, 9.6D, 0.0D),
            new Vec3(3.0D, 10.0D, 0.0D)
        };
        Vec3[] smooth = HyphalVerletRope.catmullRomVisualNodes(nodes, 3);
        assertEquals(10, smooth.length);
        assertEquals(nodes[0], smooth[0]);
        assertEquals(nodes[1], smooth[3]);
        assertEquals(nodes[2], smooth[6]);
        assertEquals(nodes[3], smooth[9]);

        Vec3[] blocked = HyphalVerletRope.safeCatmullRomVisualNodes(nodes, 3, 0.5D, (a, b) -> false);
        assertArrayEquals(nodes, blocked, "Blocked clearance predicate must fall back to physical nodes");
        Vec3[] clear = HyphalVerletRope.safeCatmullRomVisualNodes(nodes, 3, 0.5D, (a, b) -> true);
        assertEquals(10, clear.length);
    }

    @Test
    void spatialWindGustsVaryAlongStrandAndLodSelectsTubeSidesByDistance() {
        Vec3 w0 = HyphalVerletRope.computeSpatialWind(0, 1.2D, 0.006D);
        Vec3 w4 = HyphalVerletRope.computeSpatialWind(4, 1.2D, 0.006D);
        assertNotEquals(w0, w4, "Spatial wind must vary across nodes along the strand");
        assertEquals(Vec3.ZERO, HyphalVerletRope.computeSpatialWind(2, 1.2D, 0.0D));

        assertEquals(6, HyphalVerletRope.selectTubeSidesForDistanceSq(100.0D));
        assertEquals(6, HyphalVerletRope.selectTubeSidesForDistanceSq(256.0D));
        assertEquals(4, HyphalVerletRope.selectTubeSidesForDistanceSq(256.01D));
        assertEquals(4, HyphalVerletRope.selectTubeSidesForDistanceSq(900.0D));
        assertEquals(4, HyphalVerletRope.selectTubeSidesForDistanceSq(1296.0D));
        assertEquals(2, HyphalVerletRope.selectTubeSidesForDistanceSq(1296.01D));
        assertEquals(2, HyphalVerletRope.selectTubeSidesForDistanceSq(3600.0D));
    }

    @Test
    void xpbdComplianceAndSegmentPassStabilizeMorphologies() {
        double cTendon = HyphalVerletRope.computeXpbdCompliance(HyphalMorphology.TENDON, 0.5F, false);
        double cArterial = HyphalVerletRope.computeXpbdCompliance(HyphalMorphology.ARTERIAL, 0.5F, false);
        double cSporangial = HyphalVerletRope.computeXpbdCompliance(HyphalMorphology.SPORANGIAL, 0.5F, false);
        double cExploratory = HyphalVerletRope.computeXpbdCompliance(HyphalMorphology.EXPLORATORY, 0.5F, false);

        assertTrue(cTendon < cArterial && cArterial < cSporangial && cSporangial < cExploratory);
        assertTrue(HyphalVerletRope.computeXpbdCompliance(HyphalMorphology.TENDON, 1.0F, false)
                < HyphalVerletRope.computeXpbdCompliance(HyphalMorphology.TENDON, 0.0F, false));
        assertTrue(HyphalVerletRope.computeXpbdCompliance(HyphalMorphology.EXPLORATORY, 0.5F, true) < cExploratory);

        double[] px = {0.0D, 1.4D, 2.0D};
        double[] py = {0.0D, 0.0D, 0.0D};
        double[] pz = {0.0D, 0.0D, 0.0D};
        double[] invMass = {0.0D, 1.0D, 0.0D};
        double[] lambdas = {0.0D, 0.0D};
        HyphalVerletRope.solveXpbdSegmentPass(px, py, pz, invMass, lambdas, 3, 1.0D, 0.001D, false);
        assertEquals(0.0D, px[0], 1.0E-9D);
        assertEquals(2.0D, px[2], 1.0E-9D);
        assertTrue(Math.abs(px[1] - 1.0D) < 0.01D, "XPBD pass must pull stretched midpoint back near equilibrium");

        Vec3 a = new Vec3(0.0D, 5.0D, 0.0D);
        Vec3 b = new Vec3(4.0D, 5.0D, 0.0D);
        var ws = new HyphalVerletRope.SolverWorkspace();
        for (HyphalMorphology morph : HyphalMorphology.VALUES) {
            Vec3[] pos = HyphalVerletRope.initCatenary(a, b, 9, 4.32D);
            Vec3[] prev = pos.clone();
            double compliance = HyphalVerletRope.computeXpbdCompliance(morph, 0.75F, false);
            HyphalVerletRope.StepOutcome outcome = null;
            for (int tick = 0; tick < 60; tick++) {
                outcome = HyphalVerletRope.stepVerletAdvanced(
                        pos,
                        prev,
                        a,
                        b,
                        true,
                        true,
                        4.32D / 8.0D,
                        HyphalVerletRope.effectiveGravityForMorphology(0.75F, morph),
                        HyphalVerletRope.DEFAULT_DAMPING,
                        HyphalVerletRope.bendingStiffnessForMorphology(0.75F, morph),
                        Vec3.ZERO,
                        tick * 0.08D,
                        0.0D,
                        5,
                        2,
                        HyphalVerletRope.stretchDampingForMorphology(morph),
                        null,
                        null,
                        -1.0F,
                        0.0F,
                        ws,
                        0.0F,
                        HyphalVerletRope.DEFAULT_MAX_SEGMENT_STRETCH,
                        compliance);
            }
            assertNotNull(outcome);
            assertTrue(Double.isFinite(outcome.kineticEnergy()));
            assertTrue(outcome.maxSegmentStrain() <= morph.maxTensionRatio());
        }
    }

    @Test
    void xpbdBendingComplianceAndPassStraightenKinksAndStabilizeMorphologies() {
        double bTendon = HyphalVerletRope.computeXpbdBendingCompliance(HyphalMorphology.TENDON, 0.5F, false);
        double bArterial = HyphalVerletRope.computeXpbdBendingCompliance(HyphalMorphology.ARTERIAL, 0.5F, false);
        double bSporangial = HyphalVerletRope.computeXpbdBendingCompliance(HyphalMorphology.SPORANGIAL, 0.5F, false);
        double bExploratory = HyphalVerletRope.computeXpbdBendingCompliance(HyphalMorphology.EXPLORATORY, 0.5F, false);

        assertTrue(bTendon < bArterial && bArterial < bSporangial && bSporangial < bExploratory);
        assertTrue(HyphalVerletRope.computeXpbdBendingCompliance(HyphalMorphology.TENDON, 1.0F, false)
                < HyphalVerletRope.computeXpbdBendingCompliance(HyphalMorphology.TENDON, 0.0F, false));
        assertTrue(
                HyphalVerletRope.computeXpbdBendingCompliance(HyphalMorphology.EXPLORATORY, 0.5F, true) < bExploratory);

        // Pinned outer nodes must not move
        double[] ppx = {0.0D, 0.5D, 1.0D};
        double[] ppy = {0.0D, 0.8D, 0.0D};
        double[] ppz = {0.0D, 0.0D, 0.0D};
        double[] pinnedMass = {0.0D, 1.0D, 0.0D};
        double[] pLambdas = {0.0D};
        HyphalVerletRope.solveXpbdBendingPass(ppx, ppy, ppz, pinnedMass, pLambdas, 3, 1.85D, 0.02D, false);
        assertEquals(0.0D, ppx[0], 1.0E-9D);
        assertEquals(1.0D, ppx[2], 1.0E-9D);

        // Unpinned outer nodes of a sharp kink must spread apart toward minChord
        double[] px = {0.0D, 0.5D, 1.0D};
        double[] py = {0.0D, 0.8D, 0.0D};
        double[] pz = {0.0D, 0.0D, 0.0D};
        double[] freeMass = {1.0D, 1.0D, 1.0D};
        double[] lambdas = {0.0D};
        double chordBefore = Math.hypot(px[2] - px[0], py[2] - py[0]);
        HyphalVerletRope.solveXpbdBendingPass(px, py, pz, freeMass, lambdas, 3, 1.85D, 0.02D, false);
        double chordAfter = Math.hypot(px[2] - px[0], py[2] - py[0]);
        assertTrue(chordAfter > chordBefore, "XPBD bending pass must spread sharp kink outer nodes apart");
        assertTrue(py[1] < 0.8D, "3-point XPBD bending pass must pull sharp kink middle node toward chord");

        Vec3 a = new Vec3(0.0D, 5.0D, 0.0D);
        Vec3 b = new Vec3(4.0D, 5.0D, 0.0D);
        var ws = new HyphalVerletRope.SolverWorkspace();
        for (HyphalMorphology morph : HyphalMorphology.VALUES) {
            Vec3[] pos = HyphalVerletRope.initCatenary(a, b, 9, 4.32D);
            Vec3[] prev = pos.clone();
            double compliance = HyphalVerletRope.computeXpbdCompliance(morph, 0.75F, false);
            double bendCompliance = HyphalVerletRope.computeXpbdBendingCompliance(morph, 0.75F, false);
            HyphalVerletRope.StepOutcome outcome = null;
            for (int tick = 0; tick < 60; tick++) {
                outcome = HyphalVerletRope.stepVerletAdvanced(
                        pos,
                        prev,
                        a,
                        b,
                        true,
                        true,
                        4.32D / 8.0D,
                        HyphalVerletRope.effectiveGravityForMorphology(0.75F, morph),
                        HyphalVerletRope.DEFAULT_DAMPING,
                        HyphalVerletRope.bendingStiffnessForMorphology(0.75F, morph),
                        Vec3.ZERO,
                        tick * 0.08D,
                        0.0D,
                        5,
                        2,
                        HyphalVerletRope.stretchDampingForMorphology(morph),
                        null,
                        null,
                        -1.0F,
                        0.0F,
                        ws,
                        0.0F,
                        HyphalVerletRope.DEFAULT_MAX_SEGMENT_STRETCH,
                        compliance,
                        bendCompliance);
            }
            assertNotNull(outcome);
            assertTrue(Double.isFinite(outcome.kineticEnergy()));
            assertTrue(outcome.maxSegmentStrain() <= morph.maxTensionRatio());
        }
    }

    @Test
    void cosseratActiveTropicCurlAndPrimedTendonContractionWork() {
        assertEquals(0.92D, HyphalVerletRope.computePrimedRestLengthFactor(HyphalMorphology.TENDON, true), 1.0E-6D);
        assertEquals(1.0D, HyphalVerletRope.computePrimedRestLengthFactor(HyphalMorphology.TENDON, false), 1.0E-6D);
        assertEquals(1.0D, HyphalVerletRope.computePrimedRestLengthFactor(HyphalMorphology.EXPLORATORY, true), 1.0E-6D);

        Vec3 root = new Vec3(0.0D, 5.0D, 0.0D);
        Vec3 tip = new Vec3(3.0D, 5.0D, 0.0D);
        Vec3[] basePos = HyphalVerletRope.initLine(root, tip, 9);
        Vec3[] basePrev = basePos.clone();
        Vec3[] curlPos = basePos.clone();
        Vec3[] curlPrev = basePos.clone();

        assertFalse(HyphalVerletRope.applyDistalTropicCurl(
                curlPos, curlPrev, new Vec3(0.0D, 1.0D, 0.0D), 0.018D, true, true));
        assertFalse(HyphalVerletRope.applyDistalTropicCurl(curlPos, curlPrev, Vec3.ZERO, 0.018D, true, false));

        var ws = new HyphalVerletRope.SolverWorkspace();
        double segLen = 3.0D / 8.0D;
        double grav = HyphalVerletRope.effectiveGravityForMorphology(0.5F, HyphalMorphology.EXPLORATORY);
        double bend = HyphalVerletRope.bendingStiffnessForMorphology(0.5F, HyphalMorphology.EXPLORATORY);
        double comp = HyphalVerletRope.computeXpbdCompliance(HyphalMorphology.EXPLORATORY, 0.5F, false);
        double bendComp = HyphalVerletRope.computeXpbdBendingCompliance(HyphalMorphology.EXPLORATORY, 0.5F, false);
        HyphalVerletRope.StepOutcome curlOutcome = null;
        for (int tick = 0; tick < 60; tick++) {
            assertTrue(HyphalVerletRope.applyDistalTropicCurl(
                    curlPos,
                    curlPrev,
                    new Vec3(0.0D, 0.0D, 1.0D),
                    HyphalVerletRope.EXPLORATORY_TROPIC_CURL_STRENGTH,
                    true,
                    false));
            HyphalVerletRope.stepVerletAdvanced(
                    basePos,
                    basePrev,
                    root,
                    tip,
                    true,
                    false,
                    segLen,
                    grav,
                    HyphalVerletRope.DEFAULT_DAMPING,
                    bend,
                    Vec3.ZERO,
                    0.0D,
                    0.0D,
                    5,
                    2,
                    0.12D,
                    null,
                    null,
                    -1.0F,
                    0.0F,
                    ws,
                    0.0F,
                    HyphalVerletRope.DEFAULT_MAX_SEGMENT_STRETCH,
                    comp,
                    bendComp);
            curlOutcome = HyphalVerletRope.stepVerletAdvanced(
                    curlPos,
                    curlPrev,
                    root,
                    tip,
                    true,
                    false,
                    segLen,
                    grav,
                    HyphalVerletRope.DEFAULT_DAMPING,
                    bend,
                    Vec3.ZERO,
                    0.0D,
                    0.0D,
                    5,
                    2,
                    0.12D,
                    null,
                    null,
                    -1.0F,
                    0.0F,
                    ws,
                    0.0F,
                    HyphalVerletRope.DEFAULT_MAX_SEGMENT_STRETCH,
                    comp,
                    bendComp);
        }
        assertNotNull(curlOutcome);
        assertEquals(root.y, curlPos[0].y, 1.0E-6D);
        assertTrue(curlPos[8].z > basePos[8].z, "Free-tip EXPLORATORY curl must displace tip laterally toward target");
        assertTrue(curlOutcome.maxSegmentStrain() <= HyphalMorphology.EXPLORATORY.maxTensionRatio());

        // Primed TENDON (0.92x rest length) reduces sag without self-snapping
        Vec3 tA = new Vec3(0.0D, 5.0D, 0.0D);
        Vec3 tB = new Vec3(4.0D, 5.0D, 0.0D);
        double unprimedSeg = 4.32D / 8.0D;
        double primedSeg = unprimedSeg * HyphalVerletRope.computePrimedRestLengthFactor(HyphalMorphology.TENDON, true);
        Vec3[] uPos = HyphalVerletRope.initCatenary(tA, tB, 9, 4.32D);
        Vec3[] uPrev = uPos.clone();
        Vec3[] pPos = HyphalVerletRope.initCatenary(tA, tB, 9, 4.32D);
        Vec3[] pPrev = pPos.clone();
        double tGrav = HyphalVerletRope.effectiveGravityForMorphology(0.75F, HyphalMorphology.TENDON);
        double tBend = HyphalVerletRope.bendingStiffnessForMorphology(0.75F, HyphalMorphology.TENDON);
        double tComp = HyphalVerletRope.computeXpbdCompliance(HyphalMorphology.TENDON, 0.75F, false);
        double tBendComp = HyphalVerletRope.computeXpbdBendingCompliance(HyphalMorphology.TENDON, 0.75F, false);
        HyphalVerletRope.StepOutcome primedOutcome = null;
        for (int tick = 0; tick < 60; tick++) {
            HyphalVerletRope.stepVerletAdvanced(
                    uPos,
                    uPrev,
                    tA,
                    tB,
                    true,
                    true,
                    unprimedSeg,
                    tGrav,
                    HyphalVerletRope.DEFAULT_DAMPING,
                    tBend,
                    Vec3.ZERO,
                    0.0D,
                    0.0D,
                    5,
                    2,
                    0.12D,
                    null,
                    null,
                    -1.0F,
                    0.0F,
                    ws,
                    0.0F,
                    HyphalVerletRope.DEFAULT_MAX_SEGMENT_STRETCH,
                    tComp,
                    tBendComp);
            primedOutcome = HyphalVerletRope.stepVerletAdvanced(
                    pPos,
                    pPrev,
                    tA,
                    tB,
                    true,
                    true,
                    primedSeg,
                    tGrav,
                    HyphalVerletRope.DEFAULT_DAMPING,
                    tBend,
                    Vec3.ZERO,
                    0.0D,
                    0.0D,
                    5,
                    2,
                    0.12D,
                    null,
                    null,
                    -1.0F,
                    0.0F,
                    ws,
                    0.0F,
                    HyphalVerletRope.DEFAULT_MAX_SEGMENT_STRETCH,
                    tComp,
                    tBendComp);
        }
        assertNotNull(primedOutcome);
        assertTrue(pPos[4].y > uPos[4].y, "Primed TENDON contraction must reduce midpoint sag");
        assertTrue(primedOutcome.maxSegmentStrain() <= HyphalMorphology.TENDON.maxTensionRatio());
    }

    @Test
    void cosseratBendTwistCouplingChargesUnderStrainRespectsReducedMotionAndBoostsRecoil() {
        float angle = 0.0F;
        float vel = 0.0F;
        for (int t = 0; t < 40; t++) {
            var next = HyphalVerletRope.stepCosseratTwist(angle, vel, 1.25D, HyphalMorphology.TENDON, true, false);
            angle = next.angle();
            vel = next.velocity();
        }
        assertTrue(angle > 0.25F, "Primed strained TENDON must accumulate elastic twist");
        assertTrue(angle <= HyphalVerletRope.MAX_COSSERAT_TWIST_RAD);
        assertTrue(HyphalVerletRope.computeTwistSeverRecoilBonus(angle) > 0.0D);

        float chargedAngle = angle;
        for (int t = 0; t < 80; t++) {
            var next = HyphalVerletRope.stepCosseratTwist(angle, vel, 1.0D, HyphalMorphology.TENDON, false, false);
            angle = next.angle();
            vel = next.velocity();
        }
        assertTrue(Math.abs(angle) < Math.abs(chargedAngle) * 0.25F, "Unloaded twist must decay toward rest");

        float base = HyphalVerletRope.helicalTwistAngle(0.5F, HyphalMorphology.TENDON);
        float reduced = HyphalVerletRope.helicalTwistAngle(0.5F, HyphalMorphology.TENDON, 1.0F, true);
        float dynamic = HyphalVerletRope.helicalTwistAngle(0.5F, HyphalMorphology.TENDON, 1.0F, false);
        assertEquals(base, reduced, 1.0E-6F);
        assertTrue(dynamic > reduced);
    }

    @Test
    void morphologyHysteresisPreventsSingleTickFlickerAndSupportsImmediateSwitch() {
        var first = HyphalPhysics.stepMorphologyHysteresis(
                HyphalMorphology.EXPLORATORY, null, 0, HyphalMorphology.TENDON, false);
        assertFalse(first.changed());
        assertEquals(HyphalMorphology.EXPLORATORY, first.active());
        assertEquals(HyphalMorphology.TENDON, first.pending());
        assertEquals(1, first.pendingCount());

        var second = HyphalPhysics.stepMorphologyHysteresis(
                first.active(), first.pending(), first.pendingCount(), HyphalMorphology.TENDON, false);
        assertTrue(second.changed());
        assertEquals(HyphalMorphology.TENDON, second.active());
        assertNull(second.pending());
        assertEquals(0, second.pendingCount());

        var immediate = HyphalPhysics.stepMorphologyHysteresis(
                HyphalMorphology.EXPLORATORY, null, 0, HyphalMorphology.ARTERIAL, true);
        assertTrue(immediate.changed());
        assertEquals(HyphalMorphology.ARTERIAL, immediate.active());
    }

    @Test
    void tendonResistanceSoftensWhenCauterizedAndArterialBonusRequiresLivePressurizedTool() {
        assertTrue(HyphalPhysics.canTendonResistHit(HyphalMorphology.TENDON, false, false, 1.0F, false));
        assertFalse(
                HyphalPhysics.canTendonResistHit(HyphalMorphology.TENDON, false, true, 1.0F, false),
                "Cauterized tendon must soften chitin so bare-hand hits sever it");
        assertFalse(HyphalPhysics.canTendonResistHit(HyphalMorphology.TENDON, false, false, 1.0F, true));

        assertEquals(1, HyphalPhysics.computeSeverBiomassBonus(HyphalMorphology.ARTERIAL, true, false, 0.80F, true));
        assertEquals(0, HyphalPhysics.computeSeverBiomassBonus(HyphalMorphology.ARTERIAL, true, true, 0.80F, true));
        assertEquals(0, HyphalPhysics.computeSeverBiomassBonus(HyphalMorphology.ARTERIAL, true, false, 0.40F, true));
        assertEquals(0, HyphalPhysics.computeSeverBiomassBonus(HyphalMorphology.TENDON, true, false, 0.80F, true));
    }

    @Test
    void morphologySilhouettesAndEmissiveBoostDifferAcrossExploratoryArterialTendon() {
        float expRoot =
                HyphalVerletRope.visualHalfWidth(15, 0.05F, 0.8F, 1.0F, HyphalMorphology.EXPLORATORY, -1.0F, 0.0F);
        float expTip =
                HyphalVerletRope.visualHalfWidth(15, 0.95F, 0.8F, 1.0F, HyphalMorphology.EXPLORATORY, -1.0F, 0.0F);
        assertTrue(expTip < expRoot * 0.65F, "Exploratory strand must taper sharply toward its sensory tip");

        float tendonPeak =
                HyphalVerletRope.visualHalfWidth(15, 0.25F, 0.8F, 1.0F, HyphalMorphology.TENDON, -1.0F, 0.0F);
        float tendonTrough =
                HyphalVerletRope.visualHalfWidth(15, 0.35F, 0.8F, 1.0F, HyphalMorphology.TENDON, -1.0F, 0.0F);
        assertTrue(tendonPeak > tendonTrough, "Tendon must exhibit periodic chitinous ribbing along its span");

        assertTrue(HyphalVerletRope.morphologyEmissiveBoost(HyphalMorphology.EXPLORATORY, 0.95F, 1.0F, false) > 0.35F);
        assertEquals(0.0F, HyphalVerletRope.morphologyEmissiveBoost(HyphalMorphology.EXPLORATORY, 0.95F, 1.0F, true));
        assertTrue(HyphalVerletRope.morphologyEmissiveBoost(HyphalMorphology.TENDON, 0.5F, 1.6F, false) > 0.30F);
        assertEquals(0.0F, HyphalVerletRope.morphologyEmissiveBoost(HyphalMorphology.TENDON, 0.5F, 1.1F, false));
    }

    @Test
    void exploratoryWaveDetachVulnerabilityExceedsArterialAndTendon() {
        assertFalse(
                HyphalPhysics.shouldDetachFromWave(0.58F, 1, 0.50F, HyphalMorphology.EXPLORATORY),
                "Exploratory strand must not self-detach from its own 0.58F footstep wave");
        assertTrue(HyphalPhysics.shouldDetachFromWave(0.63F, 1, 0.50F, HyphalMorphology.EXPLORATORY));
        assertFalse(HyphalPhysics.shouldDetachFromWave(0.63F, 1, 0.50F, HyphalMorphology.ARTERIAL));
        assertFalse(HyphalPhysics.shouldDetachFromWave(0.63F, 0, 0.40F, HyphalMorphology.TENDON));
        assertTrue(HyphalPhysics.shouldDetachFromWave(0.90F, 0, 0.20F, HyphalMorphology.TENDON));
    }

    @Test
    void doctrinalAndEpigeneticMorphologyBiasFollowsRecoverySiegeAndTrauma() {
        assertEquals(
                HyphalMorphology.ARTERIAL,
                HyphalPhysics.resolveMorphology(
                        true, true, false, false, false, 1, 10, 0.60F, 3.0D, HiveDoctrine.RECOVERY, 10.0F, 0.0F),
                "RECOVERY doctrine must promote nourished pinned strands into ARTERIAL conduits");

        assertEquals(
                HyphalMorphology.TENDON,
                HyphalPhysics.resolveMorphology(
                        true, true, false, false, false, 2, 12, 0.75F, 3.0D, HiveDoctrine.ADAPTIVE_HUNT, 10.0F, 30.0F),
                "ADAPTIVE_HUNT with high purification trauma must harden strands into TENDON");

        assertEquals(
                HyphalMorphology.EXPLORATORY,
                HyphalPhysics.resolveMorphology(
                        true, true, false, false, false, 1, 10, 0.60F, 3.0D, HiveDoctrine.FORAGING, 10.0F, 0.0F));
    }

    @Test
    void dualArteryCauterizationPurgeRespectsConvergenceAndEpigeneticScar() {
        assertFalse(HyphalPhysics.canPurgeCauterization(1, 3, false), "Single artery cannot purge cauterization");
        assertFalse(HyphalPhysics.canPurgeCauterization(2, 2, false), "Requires 3 infusion cycles");
        assertFalse(HyphalPhysics.canPurgeCauterization(2, 4, true), "Epigenetic scar blocks cauterization purge");
        assertTrue(HyphalPhysics.canPurgeCauterization(2, 3, false), "2+ arteries over 3 cycles purge unscarred seal");
    }

    @Test
    void morphBlendWaveFrontSmoothlyInterpolatesWidthColorAndGlow() {
        assertEquals(0.0F, HyphalVerletRope.localMorphBlendFactor(0.5F, 0.0F), 1.0E-5F);
        assertEquals(1.0F, HyphalVerletRope.localMorphBlendFactor(0.5F, 1.0F), 1.0E-5F);
        assertTrue(
                HyphalVerletRope.localMorphBlendFactor(0.1F, 0.5F) > HyphalVerletRope.localMorphBlendFactor(0.9F, 0.5F),
                "Morph-lerp must advance from root (0.1) toward tip (0.9)");

        assertTrue(HyphalVerletRope.morphWaveFrontGlow(0.5F, 0.5F) > 0.5F);
        assertEquals(0.0F, HyphalVerletRope.morphWaveFrontGlow(0.5F, 1.0F), 1.0E-5F);

        float wMid = HyphalVerletRope.visualHalfWidthBlended(
                15, 0.5F, 0.8F, 1.0F, HyphalMorphology.EXPLORATORY, HyphalMorphology.ARTERIAL, 0.5F, -1.0F, 0.0F);
        float wExp = HyphalVerletRope.visualHalfWidth(15, 0.5F, 0.8F, 1.0F, HyphalMorphology.EXPLORATORY, -1.0F, 0.0F);
        float wArt = HyphalVerletRope.visualHalfWidth(15, 0.5F, 0.8F, 1.0F, HyphalMorphology.ARTERIAL, -1.0F, 0.0F);
        assertTrue(wMid >= wExp && wMid <= wArt, "Blended half-width must stay bounded between morphologies");

        var cMid = HyphalVerletRope.lerpStrandRgba(
                new HyphalVerletRope.StrandRgba(100, 100, 100, 100),
                new HyphalVerletRope.StrandRgba(200, 200, 200, 200),
                0.5F);
        assertEquals(150, cMid.r());
    }

    @Test
    void arterialGrowthBoostAcceleratesExploratoryInterval() {
        float normal = HyphalPhysics.computeArterialGrowthIntervalFactor(false);
        float boosted = HyphalPhysics.computeArterialGrowthIntervalFactor(true);
        assertEquals(1.0F, normal, 1.0E-5F);
        assertTrue(boosted < 0.76F, "Arterial growth boost must accelerate exploratory interval (~1/1.35)");
    }

    @Test
    void sporangialMorphologyEmergesUnderFertileConditionsAndRespectsSiegeAndCauterization() {
        assertEquals(
                HyphalMorphology.SPORANGIAL,
                HyphalPhysics.resolveMorphology(
                        true, true, false, false, false, 2, 13, 0.80F, 3.0D, HiveDoctrine.FORAGING, 55.0F, 0.0F, false),
                "High spore saturation + high turgor must promote SPORANGIAL");

        assertEquals(
                HyphalMorphology.SPORANGIAL,
                HyphalPhysics.resolveMorphology(
                        true, true, false, false, true, 1, 12, 0.78F, 3.0D, HiveDoctrine.FORAGING, 10.0F, 0.0F, true),
                "Near sporangial anchor + high turgor must promote SPORANGIAL even on symbiotic graft");

        assertNotEquals(
                HyphalMorphology.SPORANGIAL,
                HyphalPhysics.resolveMorphology(
                        true,
                        true,
                        false,
                        false,
                        false,
                        2,
                        13,
                        0.80F,
                        3.0D,
                        HiveDoctrine.SIEGE_ASSAULT,
                        60.0F,
                        0.0F,
                        true),
                "SIEGE_ASSAULT must favor TENDON rather than SPORANGIAL");
    }

    @Test
    void sporangialHarvestAndBurstThresholdsRequireUncauterizedRootedCharge() {
        assertFalse(HyphalPhysics.canHarvestSporangialSac(HyphalMorphology.SPORANGIAL, true, false, 0.64F, true));
        assertTrue(HyphalPhysics.canHarvestSporangialSac(HyphalMorphology.SPORANGIAL, true, false, 0.65F, true));
        assertFalse(HyphalPhysics.canHarvestSporangialSac(HyphalMorphology.SPORANGIAL, true, true, 0.90F, true));
        assertFalse(HyphalPhysics.canHarvestSporangialSac(HyphalMorphology.SPORANGIAL, true, false, 0.90F, false));

        assertFalse(HyphalPhysics.canBurstSporangialCloud(HyphalMorphology.SPORANGIAL, true, false, 0.95F));
        assertTrue(HyphalPhysics.canBurstSporangialCloud(HyphalMorphology.SPORANGIAL, true, false, 1.0F));
        assertFalse(HyphalPhysics.canBurstSporangialCloud(HyphalMorphology.SPORANGIAL, true, true, 1.0F));
    }

    @Test
    void tendonWhiplashDamageAndSporangialSacRadiusScaleDeterministically() {
        assertEquals(
                3.0F, HyphalPhysics.computeTendonWhiplashDamage(HyphalMorphology.TENDON, false, false, 2.10D), 1.0E-5F);
        assertEquals(
                0.0F, HyphalPhysics.computeTendonWhiplashDamage(HyphalMorphology.TENDON, true, false, 2.10D), 1.0E-5F);
        assertEquals(
                0.0F, HyphalPhysics.computeTendonWhiplashDamage(HyphalMorphology.TENDON, false, true, 2.10D), 1.0E-5F);
        assertEquals(
                0.0F,
                HyphalPhysics.computeTendonWhiplashDamage(HyphalMorphology.ARTERIAL, false, false, 2.10D),
                1.0E-5F);

        assertEquals(0.0F, HyphalVerletRope.sporangialSacRadius(0.06F, 0.15F), 1.0E-5F);
        assertEquals(0.005F, HyphalPhysics.SPORANGIAL_MATURATION_STEP, 1.0E-5F);
        assertEquals(0.65F, HyphalPhysics.SPORANGIAL_HARVEST_THRESHOLD, 1.0E-5F);
        assertEquals(2.6D, HyphalMorphology.EXPLORATORY.sensoryRadius(), 1.0E-5D);
        assertEquals(4, com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.MAX_ACTIVE_BLIND_SPOTS);
        assertEquals(3, com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.BLIND_SPOT_MAX_BLOCK_LIGHT);
        assertTrue(
                HyphalVerletRope.sporangialSacRadius(0.06F, 1.0F) > HyphalVerletRope.sporangialSacRadius(0.06F, 0.50F));
    }

    @Test
    void sporangialWaveDetachVulnerabilitySitsBetweenExploratoryAndArterial() {
        assertTrue(HyphalPhysics.shouldDetachFromWave(0.60F, 1, 0.45F, HyphalMorphology.SPORANGIAL));
        assertFalse(HyphalPhysics.shouldDetachFromWave(0.60F, 1, 0.55F, HyphalMorphology.SPORANGIAL));
        assertEquals(3, HyphalMorphology.SPORANGIAL.id());
        assertEquals(HyphalMorphology.SPORANGIAL, HyphalMorphology.fromId(3));
    }

    @Test
    void morphologyDifferentiatedVerletParametersScaleByOrganRole() {
        float turgor = 0.75F;
        double gravTendon = HyphalVerletRope.effectiveGravityForMorphology(turgor, HyphalMorphology.TENDON);
        double gravExp = HyphalVerletRope.effectiveGravityForMorphology(turgor, HyphalMorphology.EXPLORATORY);
        double gravSpor = HyphalVerletRope.effectiveGravityForMorphology(turgor, HyphalMorphology.SPORANGIAL);
        assertTrue(gravTendon < gravExp && gravExp < gravSpor);

        double bendTendon = HyphalVerletRope.bendingStiffnessForMorphology(turgor, HyphalMorphology.TENDON);
        double bendExp = HyphalVerletRope.bendingStiffnessForMorphology(turgor, HyphalMorphology.EXPLORATORY);
        assertTrue(bendTendon > bendExp);

        assertTrue(HyphalVerletRope.windScaleForMorphology(HyphalMorphology.EXPLORATORY)
                > HyphalVerletRope.windScaleForMorphology(HyphalMorphology.TENDON));
        assertTrue(HyphalVerletRope.stretchDampingForMorphology(HyphalMorphology.TENDON)
                > HyphalVerletRope.stretchDampingForMorphology(HyphalMorphology.EXPLORATORY));
    }

    @Test
    void alternatingGaussSeidelAndStrainLimitKeepSymmetricRopeBounded() {
        Vec3 a = new Vec3(0.0D, 10.0D, 0.0D);
        Vec3 b = new Vec3(4.0D, 10.0D, 0.0D);
        Vec3[] pos = HyphalVerletRope.initLine(a, b, 9);
        Vec3[] prev = pos.clone();
        // Inject downward impulse on middle node
        prev[4] = pos[4].add(0.0D, 1.5D, 0.0D);
        var ws = new HyphalVerletRope.SolverWorkspace();
        HyphalVerletRope.StepOutcome outcome = HyphalVerletRope.stepVerletAdvanced(
                pos,
                prev,
                a,
                b,
                true,
                true,
                0.55D,
                0.035D,
                0.94D,
                0.25D,
                Vec3.ZERO,
                0.0D,
                0.0D,
                6,
                2,
                0.15D,
                null,
                null,
                -1.0F,
                0.0F,
                ws,
                0.0F,
                HyphalVerletRope.DEFAULT_MAX_SEGMENT_STRETCH);
        assertTrue(
                outcome.maxSegmentStrain() <= HyphalVerletRope.DEFAULT_MAX_SEGMENT_STRETCH + 0.05D,
                "Strain limit must bound segment stretch under strong impulse");
        assertEquals(pos[1].y, pos[7].y, 0.05D, "Alternating Gauss-Seidel must keep symmetric rope balanced");
    }

    @Test
    void sporangialSacChargeAddsLocalizedGravitySag() {
        Vec3 a = new Vec3(0.0D, 10.0D, 0.0D);
        Vec3 b = new Vec3(4.0D, 10.0D, 0.0D);
        double restSeg = 4.6D / 8.0D;
        Vec3[] dryPos = HyphalVerletRope.initCatenary(a, b, 9, 4.6D);
        Vec3[] dryPrev = dryPos.clone();
        Vec3[] sacPos = HyphalVerletRope.initCatenary(a, b, 9, 4.6D);
        Vec3[] sacPrev = sacPos.clone();
        var ws = new HyphalVerletRope.SolverWorkspace();

        for (int t = 0; t < 20; t++) {
            HyphalVerletRope.stepVerletAdvanced(
                    dryPos,
                    dryPrev,
                    a,
                    b,
                    true,
                    true,
                    restSeg,
                    0.035D,
                    0.94D,
                    0.20D,
                    Vec3.ZERO,
                    0.0D,
                    0.0D,
                    5,
                    1,
                    0.12D,
                    null,
                    null,
                    -1.0F,
                    0.0F,
                    ws,
                    0.0F,
                    HyphalVerletRope.DEFAULT_MAX_SEGMENT_STRETCH);
            HyphalVerletRope.stepVerletAdvanced(
                    sacPos,
                    sacPrev,
                    a,
                    b,
                    true,
                    true,
                    restSeg,
                    0.035D,
                    0.94D,
                    0.20D,
                    Vec3.ZERO,
                    0.0D,
                    0.0D,
                    5,
                    1,
                    0.12D,
                    null,
                    null,
                    -1.0F,
                    0.0F,
                    ws,
                    1.0F,
                    HyphalVerletRope.DEFAULT_MAX_SEGMENT_STRETCH);
        }
        assertTrue(sacPos[4].y < dryPos[4].y - 0.01D, "Mature sporangial sacs must add localized downward sag");
    }

    @Test
    void rendererV5HelicalTwistBreathingAndTendonVibrationRespectReducedMotion() {
        assertEquals(0.0F, HyphalVerletRope.helicalTwistAngle(0.5F, HyphalMorphology.ARTERIAL), 1.0E-5F);
        assertEquals(
                (float) (Math.PI * 2.0D), HyphalVerletRope.helicalTwistAngle(0.5F, HyphalMorphology.TENDON), 1.0E-4F);
        assertTrue(HyphalVerletRope.crossSectionAxisScaleA(HyphalMorphology.TENDON)
                > HyphalVerletRope.crossSectionAxisScaleB(HyphalMorphology.TENDON));

        float breath = HyphalVerletRope.sporangialBreathingScale(1.0F, 10.0F, false);
        float breathReduced = HyphalVerletRope.sporangialBreathingScale(1.0F, 10.0F, true);
        assertTrue(breath >= 1.04F && breath <= 1.13F);
        assertEquals(1.06F, breathReduced, 1.0E-5F);

        assertEquals(
                0.0F,
                HyphalVerletRope.tendonVibrationOffset(HyphalMorphology.TENDON, true, 1.5F, 0.5F, 10.0F, true),
                1.0E-5F);
        assertEquals(
                0.0F,
                HyphalVerletRope.tendonVibrationOffset(HyphalMorphology.TENDON, true, 1.5F, 0.0F, 10.0F, false),
                1.0E-5F);
        assertNotEquals(
                0.0F,
                HyphalVerletRope.tendonVibrationOffset(HyphalMorphology.TENDON, true, 1.5F, 0.5F, 1.0F, false),
                1.0E-5F);
    }

    @Test
    void adaptiveSubIterationsScaleWithNodeCountAndRespectCap() {
        assertEquals(3, HyphalVerletRope.computeAdaptiveSubIterations(5, 4, 2));
        assertEquals(5, HyphalVerletRope.computeAdaptiveSubIterations(5, 4, 1));
        assertTrue(HyphalVerletRope.computeAdaptiveSubIterations(5, 16, 2) >= 8);
        assertTrue(HyphalVerletRope.computeAdaptiveSubIterations(5, 24, 2) >= 12);
        assertEquals(
                HyphalVerletRope.MAX_ADAPTIVE_SUB_ITERATIONS, HyphalVerletRope.computeAdaptiveSubIterations(5, 48, 2));
        assertEquals(16, HyphalVerletRope.MAX_ADAPTIVE_SUB_ITERATIONS);
    }

    @Test
    void transverseRayleighDampingQuellsZigZagWithoutStoppingPendulum() {
        int n = 7;
        double[] px = new double[n];
        double[] py = new double[n];
        double[] pz = new double[n];
        double[] oxZig = new double[n];
        double[] oyZig = new double[n];
        double[] ozZig = new double[n];
        double[] invMass = new double[n];
        for (int i = 0; i < n; i++) {
            px[i] = i * 0.5D;
            invMass[i] = (i == 0 || i == n - 1) ? 0.0D : 1.0D;
            double vZig = (i == 0 || i == n - 1) ? 0.0D : ((i & 1) == 0 ? 0.15D : -0.15D);
            oxZig[i] = px[i];
            oyZig[i] = py[i] - vZig;
            ozZig[i] = pz[i];
        }
        double keBefore = 0.0D;
        for (int i = 1; i < n - 1; i++) {
            double vy = py[i] - oyZig[i];
            keBefore += vy * vy;
        }
        HyphalVerletRope.applyTransverseRayleighDamping(px, py, pz, oxZig, oyZig, ozZig, invMass, n, 0.25D);
        double keAfter = 0.0D;
        for (int i = 1; i < n - 1; i++) {
            double vy = py[i] - oyZig[i];
            keAfter += vy * vy;
        }
        assertTrue(keAfter < keBefore * 0.65D, "Transverse Rayleigh damping must quell zig-zag kinetic energy");

        double[] oxPend = new double[n];
        double[] oyPend = new double[n];
        double[] ozPend = new double[n];
        for (int i = 0; i < n; i++) {
            oxPend[i] = px[i];
            oyPend[i] = py[i] - 0.15D;
            ozPend[i] = pz[i];
        }
        HyphalVerletRope.applyTransverseRayleighDamping(px, py, pz, oxPend, oyPend, ozPend, invMass, n, 0.25D);
        for (int i = 2; i < n - 2; i++) {
            assertEquals(
                    0.15D,
                    py[i] - oyPend[i],
                    1.0E-9D,
                    "Uniform rigid-body pendulum velocity must not be damped by interior triplets");
        }
    }

    @Test
    void sweptAntiTunnelingStopsFastNodeCrossingThinWallAndPostStrainClampStaysOutsideSolid() {
        Vec3 root = new Vec3(0.0D, 5.0D, 0.0D);
        Vec3 tip = new Vec3(0.0D, 2.0D, 0.0D);
        Vec3[] pos = new Vec3[] {root, new Vec3(0.0D, 4.0D, 0.0D), tip};
        Vec3[] prev = new Vec3[] {root, new Vec3(-0.60D, 4.0D, 0.0D), tip};
        HyphalVerletRope.SurfaceCollider thinWall = (x, y, z, out) -> {
            if (x >= 0.25D && x <= 0.50D) {
                out[0] = 0.24D;
                out[1] = y;
                out[2] = z;
                out[3] = 0.2D;
                return true;
            }
            return false;
        };
        HyphalVerletRope.SolverWorkspace ws = new HyphalVerletRope.SolverWorkspace();
        HyphalVerletRope.StepOutcome outcome = HyphalVerletRope.stepVerletAdvanced(
                pos, prev, root, tip, true, true, 1.5D, 0.0D, 1.0D, 0.0D, Vec3.ZERO, 0.0D, 0.0D, 4, 1, 0.12D, thinWall,
                null, -1.0F, 0.0F, ws, 0.0F, 1.25D, 0.0D, 0.0D);
        assertTrue(outcome.touchedSolid(), "Swept anti-tunneling must detect fast node crossing thin wall");
        assertFalse(
                pos[1].x >= 0.25D && pos[1].x <= 0.50D,
                "Node must not remain embedded inside the thin wall after strain limiting");
        assertTrue(pos[1].x <= 0.25D, "Fast node must be stopped on the entry side of the thin wall");
    }

    @Test
    void verletV5PhysicsIntegrationCouplesTwistWaveAndSporangialBreathing() {
        assertEquals(0.0F, HyphalVerletRope.effectiveSporangialBreathingLoad(0.19F, 10.0F), 1.0E-6F);
        float minLoad = Float.MAX_VALUE;
        float maxLoad = -Float.MAX_VALUE;
        for (int t = 0; t < 80; t++) {
            float load = HyphalVerletRope.effectiveSporangialBreathingLoad(0.85F, t);
            assertTrue(load >= 0.85F && load <= 1.25F, "Breathing load must oscillate above base and stay capped");
            minLoad = Math.min(minLoad, load);
            maxLoad = Math.max(maxLoad, load);
        }
        assertTrue(maxLoad > minLoad + 0.05F, "Breathing load must modulate across ticks");

        float vibTwist = HyphalVerletRope.tendonVibrationOffset(
                HyphalMorphology.TENDON, false, 1.0F, 0.5F, 1.0F, false, 1.6F, 0.0F);
        float vibWave = HyphalVerletRope.tendonVibrationOffset(
                HyphalMorphology.TENDON, false, 1.0F, 0.5F, 1.0F, false, 0.0F, 0.7F);
        float vibReduced = HyphalVerletRope.tendonVibrationOffset(
                HyphalMorphology.TENDON, false, 1.0F, 0.5F, 1.0F, true, 1.6F, 0.7F);
        assertNotEquals(0.0F, vibTwist, 1.0E-6F);
        assertNotEquals(0.0F, vibWave, 1.0E-6F);
        assertEquals(0.0F, vibReduced, 1.0E-6F);

        float wavePeak = HyphalVerletRope.waveTransverseOffset(4.0F, 0.8F, 4, 9, false);
        float waveSide = HyphalVerletRope.waveTransverseOffset(4.0F, 0.8F, 5, 9, false);
        assertTrue(wavePeak > waveSide && waveSide > 0.0F, "Traveling wave displacement must peak at wavePos");
        assertEquals(0.0F, HyphalVerletRope.waveTransverseOffset(4.0F, 0.8F, 0, 9, false), 1.0E-6F);
        assertEquals(0.0F, HyphalVerletRope.waveTransverseOffset(4.0F, 0.8F, 8, 9, false), 1.0E-6F);
        assertEquals(0.0F, HyphalVerletRope.waveTransverseOffset(4.0F, 0.8F, 4, 9, true), 1.0E-6F);
    }

    @Test
    void verletV5CrossSectionAppliesPoissonThinningAndTwistAnisotropy() {
        float restA = HyphalVerletRope.crossSectionAxisScaleA(HyphalMorphology.TENDON, 1.0F, 0.0F);
        float restB = HyphalVerletRope.crossSectionAxisScaleB(HyphalMorphology.TENDON, 1.0F, 0.0F);
        float stretchA = HyphalVerletRope.crossSectionAxisScaleA(HyphalMorphology.TENDON, 1.6F, 0.0F);
        float stretchB = HyphalVerletRope.crossSectionAxisScaleB(HyphalMorphology.TENDON, 1.6F, 0.0F);
        assertTrue(stretchA > 0.0F && stretchA < restA, "Poisson thinning must reduce major axis under stretch");
        assertTrue(stretchB > 0.0F && stretchB < restB, "Poisson thinning must reduce minor axis under stretch");

        float twistA = HyphalVerletRope.crossSectionAxisScaleA(HyphalMorphology.TENDON, 1.0F, 1.8F);
        float twistB = HyphalVerletRope.crossSectionAxisScaleB(HyphalMorphology.TENDON, 1.0F, 1.8F);
        assertTrue(
                (twistA / twistB) > (restA / restB),
                "Cosserat twist must increase cross-section ellipticity on TENDON");

        float artA = HyphalVerletRope.crossSectionAxisScaleA(HyphalMorphology.ARTERIAL, 1.25F, 1.8F);
        float artB = HyphalVerletRope.crossSectionAxisScaleB(HyphalMorphology.ARTERIAL, 1.25F, 1.8F);
        assertEquals(artA, artB, 1.0E-6F, "Non-TENDON morphologies must stay isotropic under twist");
    }

    @Test
    void stepVerletV5MatchesLegacyOverloadBitForBitAndRejectsNullParams() {
        Vec3 anchorA = new Vec3(0.0D, 5.0D, 0.0D);
        Vec3 anchorB = new Vec3(4.0D, 5.0D, 0.0D);
        Vec3[] posA = HyphalVerletRope.initCatenary(anchorA, anchorB, 9, 4.4D);
        Vec3[] prevA = posA.clone();
        Vec3[] posB = posA.clone();
        Vec3[] prevB = posA.clone();
        double segLen = 4.4D / 8.0D;
        HyphalVerletRope.SolverWorkspace wsA = new HyphalVerletRope.SolverWorkspace();
        HyphalVerletRope.SolverWorkspace wsB = new HyphalVerletRope.SolverWorkspace();
        HyphalMorphology morph = HyphalMorphology.TENDON;
        float turgor = 0.8F;
        HyphalVerletRope.VerletV5StepParams params = HyphalVerletRope.VerletV5StepParams.forMorphology(
                morph, turgor, false, anchorA, anchorB, true, true, segLen, 0.5D, 0.004D, 2, -1.0F, 0.0F, 0.0F);
        HyphalVerletRope.StepOutcome outA = null;
        HyphalVerletRope.StepOutcome outB = null;
        for (int t = 0; t < 10; t++) {
            outA = HyphalVerletRope.stepVerletV5(posA, prevA, params, null, null, wsA);
            outB = HyphalVerletRope.stepVerletAdvanced(
                    posB,
                    prevB,
                    anchorA,
                    anchorB,
                    true,
                    true,
                    segLen,
                    HyphalVerletRope.effectiveGravityForMorphology(turgor, morph),
                    HyphalVerletRope.DEFAULT_DAMPING,
                    HyphalVerletRope.bendingStiffnessForMorphology(turgor, morph),
                    Vec3.ZERO,
                    0.5D,
                    0.004D * HyphalVerletRope.windScaleForMorphology(morph),
                    HyphalVerletRope.constraintIterationsForTurgor(turgor),
                    2,
                    HyphalVerletRope.stretchDampingForMorphology(morph),
                    null,
                    null,
                    -1.0F,
                    0.0F,
                    wsB,
                    0.0F,
                    HyphalVerletRope.DEFAULT_MAX_SEGMENT_STRETCH,
                    HyphalVerletRope.computeXpbdCompliance(morph, turgor, false),
                    HyphalVerletRope.computeXpbdBendingCompliance(morph, turgor, false));
        }
        assertNotNull(outA);
        assertNotNull(outB);
        assertEquals(outB.maxSegmentStrain(), outA.maxSegmentStrain(), 1.0E-9D);
        assertEquals(outB.kineticEnergy(), outA.kineticEnergy(), 1.0E-9D);
        for (int i = 0; i < posA.length; i++) {
            assertEquals(posB[i].x, posA[i].x, 1.0E-9D);
            assertEquals(posB[i].y, posA[i].y, 1.0E-9D);
            assertEquals(posB[i].z, posA[i].z, 1.0E-9D);
        }
        HyphalVerletRope.StepOutcome nullOut = HyphalVerletRope.stepVerletV5(posA, prevA, null, null, null, wsA);
        assertEquals(0.0D, nullOut.kineticEnergy(), 1.0E-9D);
    }

    @Test
    void viscoelasticWorkHardeningStiffensUnderLoadRelaxesAtRestAndCreepsWhenCauterized() {
        float h = 0.0F;
        for (int t = 0; t < 40; t++) {
            h = HyphalVerletRope.stepWorkHardening(h, 1.20D, false, false);
        }
        assertTrue(
                h > 0.35F && h <= HyphalVerletRope.MAX_WORK_HARDENING,
                "Repeated strain must build work hardening memory");

        double baseComp = HyphalVerletRope.computeHardenedXpbdCompliance(HyphalMorphology.ARTERIAL, 0.75F, false, 0.0F);
        double hardComp = HyphalVerletRope.computeHardenedXpbdCompliance(HyphalMorphology.ARTERIAL, 0.75F, false, h);
        double baseBend =
                HyphalVerletRope.computeHardenedXpbdBendingCompliance(HyphalMorphology.ARTERIAL, 0.75F, false, 0.0F);
        double hardBend =
                HyphalVerletRope.computeHardenedXpbdBendingCompliance(HyphalMorphology.ARTERIAL, 0.75F, false, h);
        assertTrue(hardComp < baseComp, "Work hardening must reduce XPBD distance compliance");
        assertTrue(hardBend < baseBend, "Work hardening must reduce XPBD bending compliance");

        float relaxed = h;
        for (int t = 0; t < 60; t++) {
            relaxed = HyphalVerletRope.stepWorkHardening(relaxed, 1.0D, false, false);
        }
        assertTrue(relaxed < h, "Rest ticks must slowly relax viscoelastic work hardening");

        float cauterized = h;
        for (int t = 0; t < 15; t++) {
            cauterized = HyphalVerletRope.stepWorkHardening(cauterized, 1.20D, true, false);
        }
        assertTrue(cauterized < 0.15F, "Cauterization must rapidly strip work hardening memory");
        double baseCaut = HyphalVerletRope.computeXpbdCompliance(HyphalMorphology.ARTERIAL, 0.75F, true);
        double creepComp = HyphalVerletRope.computeHardenedXpbdCompliance(HyphalMorphology.ARTERIAL, 0.75F, true, h);
        assertTrue(creepComp > baseCaut, "Cauterized strands must exhibit brittle creep compliance increase");
    }

    @Test
    void quarterSegmentCollisionStopsCornerClippingAndQuadraticDragDampsHighSpeedMoreThanSlow() {
        double slowScale = HyphalVerletRope.quadraticAirDragScale(0.0001D, 1.0D);
        double fastScale = HyphalVerletRope.quadraticAirDragScale(0.36D, 1.0D);
        assertTrue(slowScale > 0.995D, "Slow natural sway must stay nearly undamped");
        assertTrue(fastScale < 0.94D, "High-speed whiplash must receive stronger quadratic air drag");
        assertTrue(fastScale < slowScale);

        Vec3 anchorA = new Vec3(0.0D, 5.0D, 0.0D);
        Vec3 anchorB = new Vec3(2.4D, 5.0D, 0.0D);
        Vec3[] pos = new Vec3[] {anchorA, new Vec3(1.2D, 5.0D, 0.0D), anchorB};
        Vec3[] prev = pos.clone();
        // Corner obstacle placed strictly on the quarter sample (t=0.25 -> x=0.30), missing nodes and midpoint (0.60)
        HyphalVerletRope.SurfaceCollider quarterCorner = (x, y, z, out) -> {
            if (x >= 0.25D && x <= 0.35D && y >= 4.9D && y <= 5.1D) {
                out[0] = x;
                out[1] = 5.25D;
                out[2] = z;
                out[3] = 0.2D;
                return true;
            }
            return false;
        };
        HyphalVerletRope.VerletV5StepParams params = HyphalVerletRope.VerletV5StepParams.forMorphology(
                HyphalMorphology.EXPLORATORY,
                0.75F,
                false,
                anchorA,
                anchorB,
                true,
                true,
                1.2D,
                0.0D,
                0.0D,
                1,
                -1.0F,
                0.0F,
                0.0F);
        HyphalVerletRope.StepOutcome outcome = HyphalVerletRope.stepVerletV5(
                pos, prev, params, quarterCorner, null, new HyphalVerletRope.SolverWorkspace());
        assertTrue(
                outcome.touchedSolid(),
                "Quarter-segment sampling (0.25/0.75) must catch corner blocks on segments longer than 0.75");
        assertTrue(pos[1].y > 5.0D, "Corner collision impulse must deflect the free interior node upward");
    }
}
