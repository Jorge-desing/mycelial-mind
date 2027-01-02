package com.alex.mycelialmind.hive;

import java.util.Arrays;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Pure, world-independent classic Verlet rope physics solver for unified 3D Hyphal Veins:
 * endpoint pinning (both, root-only, tip-only, or free-fall), solid-block terrain collision
 * for interior nodes, wind sway, entity impulse deflection, rope splitting/extension,
 * tension snap detection, and length-scaled RGBA intensity.
 */
public final class HyphalVerletRope {
    public static final int DEFAULT_NODE_COUNT = 9;
    private static final Vec3 UNIT_X = new Vec3(1.0D, 0.0D, 0.0D);
    private static final Vec3 UNIT_Y = new Vec3(0.0D, 1.0D, 0.0D);
    public static final int MIN_NODE_COUNT = 2;
    public static final int MAX_NODE_COUNT = 32;
    public static final double DEFAULT_GRAVITY = 0.035D;
    public static final double DEFAULT_DAMPING = 0.94D;
    public static final int DEFAULT_CONSTRAINT_ITERATIONS = 5;
    public static final double DEFAULT_MAX_TENSION_RATIO = 1.65D;
    public static final double MAX_NODE_SPEED = 0.65D;
    public static final int MAX_ADAPTIVE_SUB_ITERATIONS = 16;
    public static final double SWEPT_COLLISION_THRESHOLD_SQ = 0.35D * 0.35D;
    public static final double QUARTER_COLLISION_SEG_THRESHOLD = 0.75D;
    public static final double QUADRATIC_AIR_DRAG_COEFF = 0.14D;
    public static final double PRIMED_TENDON_REST_LENGTH_FACTOR = 0.92D;
    public static final double EXPLORATORY_TROPIC_CURL_STRENGTH = 0.018D;
    public static final float MAX_COSSERAT_TWIST_RAD = 2.4F;
    public static final double MAX_TWIST_SEVER_RECOIL_BONUS = 0.35D;
    public static final float MAX_WORK_HARDENING = 1.0F;

    public record TwistState(float angle, float velocity) {}

    public static final double DEFAULT_STRETCH_DAMPING = 0.12D;
    public static final double DEFAULT_MAX_SEGMENT_STRETCH = 1.45D;

    /** Reusable zero-GC primitive workspace for {@link #stepVerletAdvanced}. */
    public static final class SolverWorkspace {
        double[] px = new double[0];
        double[] py = new double[0];
        double[] pz = new double[0];
        double[] ox = new double[0];
        double[] oy = new double[0];
        double[] oz = new double[0];
        double[] invMass = new double[0];
        boolean[] nodeHitSolid = new boolean[0];
        double[] nodeFriction = new double[0];
        double[] nodePushX = new double[0];
        double[] nodePushY = new double[0];
        double[] nodePushZ = new double[0];
        double[] xpbdLambdas = new double[0];
        double[] xpbdBendLambdas = new double[0];
        final double[] fluidOut = new double[6];
        final double[] colOut = new double[4];

        void ensureCapacity(int n) {
            if (px.length < n) {
                px = new double[n];
                py = new double[n];
                pz = new double[n];
                ox = new double[n];
                oy = new double[n];
                oz = new double[n];
                invMass = new double[n];
                nodeHitSolid = new boolean[n];
                nodeFriction = new double[n];
                nodePushX = new double[n];
                nodePushY = new double[n];
                nodePushZ = new double[n];
                xpbdLambdas = new double[n];
                xpbdBendLambdas = new double[n];
            }
            for (int i = 0; i < n; i++) {
                nodeHitSolid[i] = false;
                nodeFriction[i] = 0.0D;
                nodePushX[i] = 0.0D;
                nodePushY[i] = 0.0D;
                nodePushZ[i] = 0.0D;
            }
        }
    }

    public record SplitResult(Vec3[] rootSegment, Vec3[] severedSegment) {}

    public record StrandRgba(int r, int g, int b, int a) {
        public float alphaNormalized() {
            return a / 255.0F;
        }
    }

    public record RaycastHit(int segmentIndex, int closestNodeIndex, Vec3 hitPoint, double distance) {}

    @FunctionalInterface
    public interface SurfaceCollider {
        boolean resolve(double x, double y, double z, double[] outPosAndFriction);
    }

    @FunctionalInterface
    public interface FluidSampler {
        boolean sample(double x, double y, double z, double[] outFluid);
    }

    public record StepOutcome(
            boolean touchedSolid,
            boolean inFluid,
            boolean inHazardFluid,
            double maxSegmentStrain,
            int maxStrainSegmentIndex,
            double kineticEnergy,
            boolean tipTouchedSolid) {}

    private HyphalVerletRope() {}

    /** Preserve the previous pose when a single node is appended to an existing strand. */
    @Nullable
    public static Vec3[] growthRenderHistory(Vec3[] previous, Vec3[] incoming) {
        if (previous.length < MIN_NODE_COUNT || incoming.length != previous.length + 1) {
            return null;
        }
        for (int i = 0; i < previous.length; i++) {
            if (previous[i].distanceToSqr(incoming[i]) > 2.25D) {
                return null;
            }
        }
        Vec3[] history = Arrays.copyOf(previous, incoming.length);
        history[history.length - 1] = previous[previous.length - 1];
        return history;
    }

    /** Smooth the visual centerline without moving endpoints or changing physics nodes. */
    public static Vec3[] smoothVisualNodes(Vec3[] nodes) {
        if (nodes.length < 3) {
            return nodes.clone();
        }
        Vec3[] current = nodes.clone();
        for (int pass = 0; pass < 2; pass++) {
            Vec3[] next = new Vec3[current.length * 2];
            next[0] = current[0];
            for (int i = 0; i < current.length - 1; i++) {
                next[i * 2 + 1] = current[i].lerp(current[i + 1], 0.25D);
                next[i * 2 + 2] = current[i].lerp(current[i + 1], 0.75D);
            }
            next[next.length - 1] = current[current.length - 1];
            current = next;
        }
        return current;
    }

    /** Reject smoothing that moves the visible line away from its physical cutting geometry or through terrain. */
    public static Vec3[] safeVisualNodes(Vec3[] physical, double maxDeviation, BiPredicate<Vec3, Vec3> clearSegment) {
        if (physical.length < MIN_NODE_COUNT) {
            return physical.clone();
        }
        return validateVisualNodes(physical, smoothVisualNodes(physical), 4, maxDeviation, clearSegment);
    }

    /** Computes a Catmull-Rom visual spline passing smoothly through every physical node. */
    public static Vec3[] catmullRomVisualNodes(Vec3[] nodes, int subdivisionsPerSegment) {
        int n = nodes.length;
        if (n < 3) {
            return nodes.clone();
        }
        int sub = Math.max(1, Math.min(4, subdivisionsPerSegment));
        if (sub == 1) {
            return nodes.clone();
        }
        Vec3[] out = new Vec3[(n - 1) * sub + 1];
        int idx = 0;
        for (int i = 0; i < n - 1; i++) {
            Vec3 p0 = i == 0 ? nodes[0] : nodes[i - 1];
            Vec3 p1 = nodes[i];
            Vec3 p2 = nodes[i + 1];
            Vec3 p3 = (i + 2 >= n) ? nodes[n - 1] : nodes[i + 2];
            out[idx++] = p1;
            for (int s = 1; s < sub; s++) {
                double t = s / (double) sub;
                double t2 = t * t;
                double t3 = t2 * t;
                double x = 0.5D
                        * ((2.0D * p1.x)
                                + (-p0.x + p2.x) * t
                                + (2.0D * p0.x - 5.0D * p1.x + 4.0D * p2.x - p3.x) * t2
                                + (-p0.x + 3.0D * p1.x - 3.0D * p2.x + p3.x) * t3);
                double y = 0.5D
                        * ((2.0D * p1.y)
                                + (-p0.y + p2.y) * t
                                + (2.0D * p0.y - 5.0D * p1.y + 4.0D * p2.y - p3.y) * t2
                                + (-p0.y + 3.0D * p1.y - 3.0D * p2.y + p3.y) * t3);
                double z = 0.5D
                        * ((2.0D * p1.z)
                                + (-p0.z + p2.z) * t
                                + (2.0D * p0.z - 5.0D * p1.z + 4.0D * p2.z - p3.z) * t2
                                + (-p0.z + 3.0D * p1.z - 3.0D * p2.z + p3.z) * t3);
                out[idx++] = new Vec3(x, y, z);
            }
        }
        out[idx] = nodes[n - 1];
        return out;
    }

    /** Rejects Catmull-Rom subdivisions that deviate from physical segments or clip through solid terrain. */
    public static Vec3[] safeCatmullRomVisualNodes(
            Vec3[] physical, int subdivisions, double maxDeviation, BiPredicate<Vec3, Vec3> clearSegment) {
        if (physical.length < 3 || subdivisions <= 1) {
            return physical.clone();
        }
        return validateVisualNodes(
                physical,
                catmullRomVisualNodes(physical, subdivisions),
                Math.max(1, subdivisions),
                maxDeviation,
                clearSegment);
    }

    private static Vec3[] validateVisualNodes(
            Vec3[] physical,
            Vec3[] smooth,
            int sampleStride,
            double maxDeviation,
            BiPredicate<Vec3, Vec3> clearSegment) {
        double limitSq = maxDeviation * maxDeviation;
        int segmentCount = physical.length - 1;
        for (int sample = 0; sample < smooth.length; sample++) {
            Vec3 point = smooth[sample];
            boolean withinRange = false;
            int first = Math.min(segmentCount - 1, sample / sampleStride);
            for (int offset = 0; offset < segmentCount; offset++) {
                int i = (first + offset) % segmentCount;
                Vec3 delta = physical[i + 1].subtract(physical[i]);
                double lengthSq = delta.lengthSqr();
                double t = lengthSq < 1.0E-12D
                        ? 0.0D
                        : Mth.clamp(point.subtract(physical[i]).dot(delta) / lengthSq, 0.0D, 1.0D);
                if (point.distanceToSqr(physical[i].add(delta.scale(t))) <= limitSq) {
                    withinRange = true;
                    break;
                }
            }
            if (!withinRange) {
                return physical.clone();
            }
        }
        for (int i = 0; i < smooth.length - 1; i++) {
            if (!clearSegment.test(smooth[i], smooth[i + 1])) {
                return physical.clone();
            }
        }
        return smooth;
    }

    /** Selects 3D tube polygon sides by squared camera distance (6 <= 16m, 4 <= 36m, 2 > 36m). */
    public static int selectTubeSidesForDistanceSq(double distSq) {
        if (!Double.isFinite(distSq) || distSq <= 256.0D) {
            return 6;
        }
        if (distSq <= 1296.0D) {
            return 4;
        }
        return 2;
    }

    /** Spatially varying 3D wind gust acceleration per strand node. */
    public static Vec3 computeSpatialWind(int nodeIndex, double phase, double amplitude) {
        if (!Double.isFinite(amplitude) || amplitude <= 1.0E-7D) {
            return Vec3.ZERO;
        }
        double localPhase = phase - nodeIndex * 0.45D;
        double gust = 0.65D + 0.35D * Math.sin(phase * 0.23D);
        return new Vec3(
                Math.sin(localPhase) * amplitude * gust,
                Math.sin(localPhase * 1.3D) * amplitude * 0.15D,
                Math.cos(localPhase * 0.77D) * amplitude * gust);
    }

    /** Route strands need enough slack to bend on the ground, where gravity cannot create sag. */
    public static double effectiveRestLength(double savedLength, boolean route, boolean pinnedAtBothEnds) {
        double length = Double.isFinite(savedLength) ? Math.max(0.5D, savedLength) : 0.5D;
        return route && pinnedAtBothEnds ? length * (1.15D / 1.03D) : length;
    }

    /** Morphology-aware rest length: tendons maintain taut structural catenary without shrinking. */
    public static double effectiveRestLength(
            double savedLength, boolean route, boolean pinnedAtBothEnds, HyphalMorphology morphology) {
        double length = Double.isFinite(savedLength) ? Math.max(0.5D, savedLength) : 0.5D;
        if (pinnedAtBothEnds && morphology == HyphalMorphology.TENDON) {
            return length * (1.015D / 1.03D);
        }
        if (pinnedAtBothEnds && morphology == HyphalMorphology.SPORANGIAL) {
            return length * (1.04D / 1.03D);
        }
        return effectiveRestLength(savedLength, route, pinnedAtBothEnds);
    }

    public static Vec3[] initLine(Vec3 anchorA, Vec3 anchorB, int nodeCount) {
        int n = Math.max(MIN_NODE_COUNT, Math.min(MAX_NODE_COUNT, nodeCount));
        Vec3[] nodes = new Vec3[n];
        for (int i = 0; i < n; i++) {
            double t = i / (double) (n - 1);
            nodes[i] = anchorA.lerp(anchorB, t);
        }
        return nodes;
    }

    /** Initializes a suspended strand along a natural parabolic catenary to avoid initial drop bounce. */
    public static Vec3[] initCatenary(Vec3 anchorA, Vec3 anchorB, int nodeCount, double restLength) {
        int n = Math.max(MIN_NODE_COUNT, Math.min(MAX_NODE_COUNT, nodeCount));
        double span = anchorA.distanceTo(anchorB);
        double sag = (span > 0.25D && Double.isFinite(restLength) && restLength > span)
                ? Math.min(span * 0.35D, Math.sqrt(restLength * restLength - span * span) * 0.38D)
                : 0.0D;
        Vec3[] nodes = new Vec3[n];
        for (int i = 0; i < n; i++) {
            double t = i / (double) (n - 1);
            double drop = 4.0D * t * (1.0D - t) * sag;
            nodes[i] = anchorA.lerp(anchorB, t).subtract(0.0D, drop, 0.0D);
        }
        return nodes;
    }

    public static void stepVerlet(
            Vec3[] pos,
            Vec3[] prevPos,
            Vec3 anchorA,
            Vec3 anchorB,
            double restSegmentLen,
            double gravity,
            double damping,
            Vec3 windAccel,
            int constraintIterations) {
        stepVerlet(
                pos,
                prevPos,
                anchorA,
                anchorB,
                true,
                true,
                restSegmentLen,
                gravity,
                damping,
                windAccel,
                constraintIterations,
                null);
    }

    /**
     * Advances a classic Verlet strand one tick with configurable endpoint pinning and
     * optional solid-block terrain collision so unpinned interior nodes drape over solid
     * floors/steps and sag freely across gaps.
     *
     * @return {@code true} if any node collided with a solid block during this step.
     */
    public static boolean stepVerlet(
            Vec3[] pos,
            Vec3[] prevPos,
            Vec3 anchorA,
            Vec3 anchorB,
            boolean pinStart,
            boolean pinEnd,
            double restSegmentLen,
            double gravity,
            double damping,
            @Nullable Vec3 windAccel,
            int constraintIterations,
            @Nullable Predicate<BlockPos> isSolidBlock) {
        SurfaceCollider collider = isSolidBlock == null
                ? null
                : (x, y, z, out) -> {
                    Vec3 resolved = resolveSolidCollision(new Vec3(x, y, z), isSolidBlock);
                    if (resolved.x == x && resolved.y == y && resolved.z == z) {
                        return false;
                    }
                    out[0] = resolved.x;
                    out[1] = resolved.y;
                    out[2] = resolved.z;
                    out[3] = 0.35D;
                    return true;
                };
        return stepVerletAdvanced(
                        pos,
                        prevPos,
                        anchorA,
                        anchorB,
                        pinStart,
                        pinEnd,
                        restSegmentLen,
                        gravity,
                        damping,
                        0.0D,
                        windAccel,
                        constraintIterations,
                        collider,
                        null)
                .touchedSolid();
    }

    /**
     * Advances a Verlet strand using zero-allocation primitive arrays, root-to-tip mass taper,
     * 2-hop bending stiffness, exact surface collision with tangential friction, and fluid
     * buoyancy/viscosity/current forces.
     */
    public static StepOutcome stepVerletAdvanced(
            Vec3[] pos,
            Vec3[] prevPos,
            Vec3 anchorA,
            Vec3 anchorB,
            boolean pinStart,
            boolean pinEnd,
            double restSegmentLen,
            double gravity,
            double damping,
            double bendingStiffness,
            @Nullable Vec3 windAccel,
            int constraintIterations,
            @Nullable SurfaceCollider surfaceCollider,
            @Nullable FluidSampler fluidSampler) {
        return stepVerletAdvanced(
                pos,
                prevPos,
                anchorA,
                anchorB,
                pinStart,
                pinEnd,
                restSegmentLen,
                gravity,
                damping,
                bendingStiffness,
                windAccel,
                constraintIterations,
                surfaceCollider,
                fluidSampler,
                -1.0F,
                0.0F);
    }

    /**
     * Advances a Verlet strand using zero-allocation primitive arrays, root-to-tip mass taper,
     * 2-hop bending stiffness, exact surface collision with mid-segment corner protection and
     * tangential friction, peristaltic mass waves, and fluid buoyancy/viscosity/current forces.
     */
    public static StepOutcome stepVerletAdvanced(
            Vec3[] pos,
            Vec3[] prevPos,
            Vec3 anchorA,
            Vec3 anchorB,
            boolean pinStart,
            boolean pinEnd,
            double restSegmentLen,
            double gravity,
            double damping,
            double bendingStiffness,
            @Nullable Vec3 windAccel,
            int constraintIterations,
            @Nullable SurfaceCollider surfaceCollider,
            @Nullable FluidSampler fluidSampler,
            float bolusPhase,
            float bolusStrength) {
        return stepVerletAdvanced(
                pos,
                prevPos,
                anchorA,
                anchorB,
                pinStart,
                pinEnd,
                restSegmentLen,
                gravity,
                damping,
                bendingStiffness,
                windAccel,
                0.0D,
                0.0D,
                constraintIterations,
                1,
                DEFAULT_STRETCH_DAMPING,
                surfaceCollider,
                fluidSampler,
                bolusPhase,
                bolusStrength,
                null);
    }

    /**
     * Advances a Verlet strand using a zero-GC {@link SolverWorkspace}, adaptive sub-stepping,
     * velocity clamping, Rayleigh longitudinal stretch damping, spatially varying wind gusts,
     * mid-segment corner protection, peristaltic mass waves, and fluid buoyancy/viscosity/current.
     */
    public static StepOutcome stepVerletAdvanced(
            Vec3[] positions,
            Vec3[] prevPositions,
            Vec3 startAnchor,
            Vec3 endAnchor,
            boolean lockStart,
            boolean lockEnd,
            double segmentLen,
            double gravityAccel,
            double velDamping,
            double bendStiffness,
            @Nullable Vec3 windVector,
            double windClock,
            double windStrength,
            int solverIterations,
            int substepCount,
            double longitudinalDamping,
            @Nullable SurfaceCollider collider,
            @Nullable FluidSampler fluid,
            float wavePhase,
            float waveStrength,
            @Nullable SolverWorkspace scratch) {
        return stepVerletAdvanced(
                positions,
                prevPositions,
                startAnchor,
                endAnchor,
                lockStart,
                lockEnd,
                segmentLen,
                gravityAccel,
                velDamping,
                bendStiffness,
                windVector,
                windClock,
                windStrength,
                solverIterations,
                substepCount,
                longitudinalDamping,
                collider,
                fluid,
                wavePhase,
                waveStrength,
                scratch,
                0.0F,
                DEFAULT_MAX_SEGMENT_STRETCH);
    }

    /**
     * Advances a Verlet strand using a zero-GC {@link SolverWorkspace}, alternating Gauss-Seidel
     * constraint passes, strain limiting, localized sporangial sac mass loading, adaptive
     * sub-stepping, velocity clamping, Rayleigh longitudinal stretch damping, spatial wind gusts,
     * mid-segment corner protection, peristaltic mass waves, and fluid buoyancy/viscosity/current.
     */
    public static StepOutcome stepVerletAdvanced(
            Vec3[] pos,
            Vec3[] prevPos,
            Vec3 anchorA,
            Vec3 anchorB,
            boolean pinStart,
            boolean pinEnd,
            double restSegmentLen,
            double gravity,
            double damping,
            double bendingStiffness,
            @Nullable Vec3 windAccel,
            double windPhase,
            double windAmplitude,
            int constraintIterations,
            int substeps,
            double stretchDamping,
            @Nullable SurfaceCollider surfaceCollider,
            @Nullable FluidSampler fluidSampler,
            float bolusPhase,
            float bolusStrength,
            @Nullable SolverWorkspace workspace,
            float sporangialCharge,
            double maxSegmentStretch) {
        return stepVerletAdvanced(
                pos,
                prevPos,
                anchorA,
                anchorB,
                pinStart,
                pinEnd,
                restSegmentLen,
                gravity,
                damping,
                bendingStiffness,
                windAccel,
                windPhase,
                windAmplitude,
                constraintIterations,
                substeps,
                stretchDamping,
                surfaceCollider,
                fluidSampler,
                bolusPhase,
                bolusStrength,
                workspace,
                sporangialCharge,
                maxSegmentStretch,
                0.0D);
    }

    public static StepOutcome stepVerletAdvanced(
            Vec3[] pos,
            Vec3[] prevPos,
            Vec3 anchorA,
            Vec3 anchorB,
            boolean pinStart,
            boolean pinEnd,
            double restSegmentLen,
            double gravity,
            double damping,
            double bendingStiffness,
            @Nullable Vec3 windAccel,
            double windPhase,
            double windAmplitude,
            int constraintIterations,
            int substeps,
            double stretchDamping,
            @Nullable SurfaceCollider surfaceCollider,
            @Nullable FluidSampler fluidSampler,
            float bolusPhase,
            float bolusStrength,
            @Nullable SolverWorkspace workspace,
            float sporangialCharge,
            double maxSegmentStretch,
            double xpbdCompliance) {
        return stepVerletAdvanced(
                pos,
                prevPos,
                anchorA,
                anchorB,
                pinStart,
                pinEnd,
                restSegmentLen,
                gravity,
                damping,
                bendingStiffness,
                windAccel,
                windPhase,
                windAmplitude,
                constraintIterations,
                substeps,
                stretchDamping,
                surfaceCollider,
                fluidSampler,
                bolusPhase,
                bolusStrength,
                workspace,
                sporangialCharge,
                maxSegmentStretch,
                xpbdCompliance,
                0.0D);
    }

    public record VerletV5StepParams(
            Vec3 anchorA,
            Vec3 anchorB,
            boolean pinStart,
            boolean pinEnd,
            double restSegmentLen,
            double gravity,
            double damping,
            double bendingStiffness,
            @Nullable Vec3 windAccel,
            double windPhase,
            double windAmplitude,
            int constraintIterations,
            int substeps,
            double stretchDamping,
            float bolusPhase,
            float bolusStrength,
            float sporangialCharge,
            double maxSegmentStretch,
            double xpbdCompliance,
            double xpbdBendingCompliance) {
        public static VerletV5StepParams forMorphology(
                @Nullable HyphalMorphology morphology,
                float turgor,
                boolean cauterized,
                Vec3 anchorA,
                Vec3 anchorB,
                boolean pinStart,
                boolean pinEnd,
                double restSegmentLen,
                double windPhase,
                double baseWindAmplitude,
                int substeps,
                float bolusPhase,
                float bolusStrength,
                float sporangialCharge) {
            return forMorphology(
                    morphology,
                    turgor,
                    cauterized,
                    anchorA,
                    anchorB,
                    pinStart,
                    pinEnd,
                    restSegmentLen,
                    windPhase,
                    baseWindAmplitude,
                    substeps,
                    bolusPhase,
                    bolusStrength,
                    sporangialCharge,
                    0.0F);
        }

        public static VerletV5StepParams forMorphology(
                @Nullable HyphalMorphology morphology,
                float turgor,
                boolean cauterized,
                Vec3 anchorA,
                Vec3 anchorB,
                boolean pinStart,
                boolean pinEnd,
                double restSegmentLen,
                double windPhase,
                double baseWindAmplitude,
                int substeps,
                float bolusPhase,
                float bolusStrength,
                float sporangialCharge,
                float workHardening) {
            HyphalMorphology safe = morphology != null ? morphology : HyphalMorphology.EXPLORATORY;
            return new VerletV5StepParams(
                    anchorA,
                    anchorB,
                    pinStart,
                    pinEnd,
                    restSegmentLen,
                    effectiveGravityForMorphology(turgor, safe),
                    DEFAULT_DAMPING,
                    bendingStiffnessForMorphology(turgor, safe),
                    Vec3.ZERO,
                    windPhase,
                    baseWindAmplitude * windScaleForMorphology(safe),
                    constraintIterationsForTurgor(turgor),
                    substeps,
                    stretchDampingForMorphology(safe),
                    bolusPhase,
                    bolusStrength,
                    sporangialCharge,
                    DEFAULT_MAX_SEGMENT_STRETCH,
                    computeHardenedXpbdCompliance(safe, turgor, cauterized, workHardening),
                    computeHardenedXpbdBendingCompliance(safe, turgor, cauterized, workHardening));
        }
    }

    /** Unified Verlet v5 solver entry point delegating to the 25-arg XPBD/Cosserat implementation. */
    public static StepOutcome stepVerletV5(
            Vec3[] pos,
            Vec3[] prevPos,
            @Nullable VerletV5StepParams params,
            @Nullable SurfaceCollider surfaceCollider,
            @Nullable FluidSampler fluidSampler,
            @Nullable SolverWorkspace workspace) {
        if (params == null) {
            return new StepOutcome(false, false, false, 1.0D, 0, 0.0D, false);
        }
        return stepVerletAdvanced(
                pos,
                prevPos,
                params.anchorA(),
                params.anchorB(),
                params.pinStart(),
                params.pinEnd(),
                params.restSegmentLen(),
                params.gravity(),
                params.damping(),
                params.bendingStiffness(),
                params.windAccel(),
                params.windPhase(),
                params.windAmplitude(),
                params.constraintIterations(),
                params.substeps(),
                params.stretchDamping(),
                surfaceCollider,
                fluidSampler,
                params.bolusPhase(),
                params.bolusStrength(),
                workspace,
                params.sporangialCharge(),
                params.maxSegmentStretch(),
                params.xpbdCompliance(),
                params.xpbdBendingCompliance());
    }

    public static StepOutcome stepVerletAdvanced(
            Vec3[] pos,
            Vec3[] prevPos,
            Vec3 anchorA,
            Vec3 anchorB,
            boolean pinStart,
            boolean pinEnd,
            double restSegmentLen,
            double gravity,
            double damping,
            double bendingStiffness,
            @Nullable Vec3 windAccel,
            double windPhase,
            double windAmplitude,
            int constraintIterations,
            int substeps,
            double stretchDamping,
            @Nullable SurfaceCollider surfaceCollider,
            @Nullable FluidSampler fluidSampler,
            float bolusPhase,
            float bolusStrength,
            @Nullable SolverWorkspace workspace,
            float sporangialCharge,
            double maxSegmentStretch,
            double xpbdCompliance,
            double xpbdBendingCompliance) {
        int n = pos.length;
        if (n < MIN_NODE_COUNT || prevPos.length != n) {
            return new StepOutcome(false, false, false, 1.0D, 0, 0.0D, false);
        }
        double safeCompliance = Double.isFinite(xpbdCompliance) ? Math.max(0.0D, Math.min(0.1D, xpbdCompliance)) : 0.0D;
        double safeBendCompliance =
                Double.isFinite(xpbdBendingCompliance) ? Math.max(0.0D, Math.min(1.0D, xpbdBendingCompliance)) : 0.0D;
        double safeSeg = Math.max(0.05D, restSegmentLen);
        double safeDamping = Math.max(0.0D, Math.min(0.999D, damping));
        double safeBend = Double.isFinite(bendingStiffness) ? Math.max(0.0D, Math.min(0.8D, bendingStiffness)) : 0.0D;
        double safeStretchDamp = Double.isFinite(stretchDamping) ? Mth.clamp(stretchDamping, 0.0D, 0.45D) : 0.0D;
        Vec3 safeWind = windAccel != null ? windAccel : Vec3.ZERO;
        boolean hasSpatialWind = Double.isFinite(windAmplitude) && windAmplitude > 1.0E-7D;
        boolean hasBolus = Float.isFinite(bolusPhase)
                && bolusPhase >= 0.0F
                && Float.isFinite(bolusStrength)
                && bolusStrength > 1.0E-4F;
        double bolusNode = hasBolus ? Mth.clamp(bolusPhase, 0.0F, 1.0F) * (n - 1) : -10.0D;
        boolean hasSacLoad = Float.isFinite(sporangialCharge) && sporangialCharge >= 0.20F;
        double safeSacCharge = hasSacLoad ? Mth.clamp(sporangialCharge, 0.0F, 1.0F) : 0.0D;

        SolverWorkspace ws = workspace != null ? workspace : new SolverWorkspace();
        ws.ensureCapacity(n);
        double[] px = ws.px;
        double[] py = ws.py;
        double[] pz = ws.pz;
        double[] ox = ws.ox;
        double[] oy = ws.oy;
        double[] oz = ws.oz;
        double[] invMass = ws.invMass;
        boolean[] nodeHitSolid = ws.nodeHitSolid;
        double[] nodeFriction = ws.nodeFriction;
        double[] nodePushX = ws.nodePushX;
        double[] nodePushY = ws.nodePushY;
        double[] nodePushZ = ws.nodePushZ;
        double[] fluidOut = ws.fluidOut;
        double[] colOut = ws.colOut;

        int steps = Mth.clamp(substeps, 1, 2);
        double dt = 1.0D / steps;
        double dtSq = dt * dt;
        double subDamp = Math.pow(safeDamping, dt);
        double maxSubSpeed = MAX_NODE_SPEED * dt;
        double maxSubSpeedSq = maxSubSpeed * maxSubSpeed;

        for (int i = 0; i < n; i++) {
            px[i] = pos[i].x;
            py[i] = pos[i].y;
            pz[i] = pos[i].z;
            ox[i] = px[i] - (px[i] - prevPos[i].x) * dt;
            oy[i] = py[i] - (py[i] - prevPos[i].y) * dt;
            oz[i] = pz[i] - (pz[i] - prevPos[i].z) * dt;
            boolean pinned = (i == 0 && pinStart) || (i == n - 1 && pinEnd);
            if (pinned) {
                invMass[i] = 0.0D;
            } else {
                double t = i / (double) Math.max(1, n - 1);
                double mass = Mth.lerp(t, 1.35D, 0.65D);
                if (hasBolus) {
                    double d = Math.abs(i - bolusNode);
                    if (d < 1.8D) {
                        double w = 1.0D - d / 1.8D;
                        mass *= 1.0D + 0.45D * w * bolusStrength;
                    }
                }
                if (hasSacLoad) {
                    double sacW = sporangialSacNodeLoad(i, n);
                    if (sacW > 0.0D) {
                        mass *= 1.0D + 0.55D * sacW * safeSacCharge;
                    }
                }
                invMass[i] = 1.0D / mass;
            }
        }

        boolean inFluid = false;
        boolean inHazardFluid = false;
        boolean touchedSolid = false;
        boolean tipTouchedSolid = false;
        int iterations = Math.max(1, constraintIterations);
        int subIters = computeAdaptiveSubIterations(iterations, n, steps);
        double minChord = safeSeg * 1.85D;

        for (int step = 0; step < steps; step++) {
            for (int i = 0; i < n; i++) {
                nodeHitSolid[i] = false;
                nodeFriction[i] = 0.0D;
                nodePushX[i] = 0.0D;
                nodePushY[i] = 0.0D;
                nodePushZ[i] = 0.0D;
                if (invMass[i] == 0.0D) {
                    Vec3 pin = i == 0 ? anchorA : anchorB;
                    px[i] = pin.x;
                    py[i] = pin.y;
                    pz[i] = pin.z;
                    ox[i] = pin.x;
                    oy[i] = pin.y;
                    oz[i] = pin.z;
                } else {
                    double vx = (px[i] - ox[i]) * subDamp;
                    double vy = (py[i] - oy[i]) * subDamp;
                    double vz = (pz[i] - oz[i]) * subDamp;
                    double speedSq = vx * vx + vy * vy + vz * vz;
                    if (speedSq > maxSubSpeedSq) {
                        double scale = maxSubSpeed / Math.sqrt(speedSq);
                        vx *= scale;
                        vy *= scale;
                        vz *= scale;
                        speedSq = maxSubSpeedSq;
                    }
                    double dragScale = quadraticAirDragScale(speedSq, dt);
                    vx *= dragScale;
                    vy *= dragScale;
                    vz *= dragScale;

                    double localGravity = gravity;
                    if (hasBolus) {
                        double d = Math.abs(i - bolusNode);
                        if (d < 1.8D) {
                            double w = 1.0D - d / 1.8D;
                            localGravity *= 1.0D + 0.35D * w * bolusStrength;
                        }
                    }
                    if (hasSacLoad) {
                        double sacW = sporangialSacNodeLoad(i, n);
                        if (sacW > 0.0D) {
                            localGravity *= 1.0D + 0.45D * sacW * safeSacCharge;
                        }
                    }

                    double ax = safeWind.x;
                    double ay = safeWind.y - localGravity;
                    double az = safeWind.z;
                    if (hasSpatialWind) {
                        Vec3 sw = computeSpatialWind(i, windPhase, windAmplitude);
                        ax += sw.x;
                        ay += sw.y;
                        az += sw.z;
                    }

                    if (fluidSampler != null && fluidSampler.sample(px[i], py[i], pz[i], fluidOut)) {
                        inFluid = true;
                        if (fluidOut[5] > 0.05D) {
                            inHazardFluid = true;
                        }
                        double visc = Mth.clamp(fluidOut[4], 0.50D, 1.0D);
                        double subVisc = steps > 1 ? Math.pow(visc, dt) : visc;
                        vx *= subVisc;
                        vy *= subVisc;
                        vz *= subVisc;
                        ax += fluidOut[0] * 0.025D;
                        ay += fluidOut[1] * 0.025D + fluidOut[3];
                        az += fluidOut[2] * 0.025D;
                    }

                    ox[i] = px[i];
                    oy[i] = py[i];
                    oz[i] = pz[i];
                    px[i] += vx + ax * dtSq;
                    py[i] += vy + ay * dtSq;
                    pz[i] += vz + az * dtSq;
                }
            }

            if (surfaceCollider != null) {
                for (int i = 0; i < n; i++) {
                    if (invMass[i] == 0.0D) {
                        continue;
                    }
                    double dx = px[i] - ox[i];
                    double dy = py[i] - oy[i];
                    double dz = pz[i] - oz[i];
                    if (dx * dx + dy * dy + dz * dz > SWEPT_COLLISION_THRESHOLD_SQ) {
                        double mx = ox[i] + dx * 0.5D;
                        double my = oy[i] + dy * 0.5D;
                        double mz = oz[i] + dz * 0.5D;
                        if (surfaceCollider.resolve(mx, my, mz, colOut)) {
                            double nx = colOut[0];
                            double ny = colOut[1];
                            double nz = colOut[2];
                            nodePushX[i] += nx - px[i];
                            nodePushY[i] += ny - py[i];
                            nodePushZ[i] += nz - pz[i];
                            px[i] = nx;
                            py[i] = ny;
                            pz[i] = nz;
                            touchedSolid = true;
                            nodeHitSolid[i] = true;
                            nodeFriction[i] = Math.max(nodeFriction[i], Mth.clamp(colOut[3], 0.0D, 0.95D));
                            if (i == n - 1) {
                                tipTouchedSolid = true;
                            }
                        }
                    }
                }
            }

            double[] xpbdLambdas = ws.xpbdLambdas;
            double[] xpbdBendLambdas = ws.xpbdBendLambdas;
            double safeDtSq = Math.max(1.0E-6D, dtSq);
            double alphaTilde = safeCompliance > 0.0D ? (safeCompliance / safeDtSq) : 0.0D;
            double bendAlphaTilde = safeBendCompliance > 0.0D ? (safeBendCompliance / safeDtSq) : 0.0D;
            if (safeCompliance > 0.0D) {
                for (int i = 0; i < n - 1; i++) {
                    xpbdLambdas[i] = 0.0D;
                }
            }
            if (safeBendCompliance > 0.0D) {
                for (int i = 0; i < n - 2; i++) {
                    xpbdBendLambdas[i] = 0.0D;
                }
            }
            for (int iter = 0; iter < subIters; iter++) {
                pinEndpoints(px, py, pz, n, anchorA, anchorB, pinStart, pinEnd);

                boolean reversePass = (iter & 1) == 1;
                if (safeCompliance > 0.0D) {
                    solveXpbdSegmentPass(px, py, pz, invMass, xpbdLambdas, n, safeSeg, alphaTilde, reversePass);
                } else {
                    relaxSegmentPass(px, py, pz, invMass, n, safeSeg, reversePass, false);
                }

                if (safeBend > 1.0E-4D && n >= 3) {
                    if (safeBendCompliance > 0.0D) {
                        solveXpbdBendingPass(
                                px, py, pz, invMass, xpbdBendLambdas, n, minChord, bendAlphaTilde, reversePass);
                    } else {
                        for (int stepIdx = 0; stepIdx < n - 2; stepIdx++) {
                            int i = reversePass ? (n - 3 - stepIdx) : stepIdx;
                            double dx = px[i + 2] - px[i];
                            double dy = py[i + 2] - py[i];
                            double dz = pz[i + 2] - pz[i];
                            double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
                            if (dist < minChord && dist > 1.0E-6D) {
                                double wSum = invMass[i] + invMass[i + 2];
                                if (wSum > 0.0D) {
                                    double push = ((minChord - dist) / dist) * safeBend * 0.35D;
                                    double wA = invMass[i] / wSum;
                                    double wB = invMass[i + 2] / wSum;
                                    px[i] -= dx * push * wA;
                                    py[i] -= dy * push * wA;
                                    pz[i] -= dz * push * wA;
                                    px[i + 2] += dx * push * wB;
                                    py[i + 2] += dy * push * wB;
                                    pz[i + 2] += dz * push * wB;
                                }
                                if (invMass[i + 1] > 0.0D) {
                                    double midX = (px[i] + px[i + 2]) * 0.5D;
                                    double midY = (py[i] + py[i + 2]) * 0.5D;
                                    double midZ = (pz[i] + pz[i + 2]) * 0.5D;
                                    double pull = safeBend * 0.15D;
                                    px[i + 1] += (midX - px[i + 1]) * pull;
                                    py[i + 1] += (midY - py[i + 1]) * pull;
                                    pz[i + 1] += (midZ - pz[i + 1]) * pull;
                                }
                            }
                        }
                    }
                }

                if (surfaceCollider != null) {
                    for (int i = 0; i < n; i++) {
                        if (invMass[i] == 0.0D) {
                            continue;
                        }
                        if (surfaceCollider.resolve(px[i], py[i], pz[i], colOut)) {
                            double nx = colOut[0];
                            double ny = colOut[1];
                            double nz = colOut[2];
                            nodePushX[i] += nx - px[i];
                            nodePushY[i] += ny - py[i];
                            nodePushZ[i] += nz - pz[i];
                            px[i] = nx;
                            py[i] = ny;
                            pz[i] = nz;
                            touchedSolid = true;
                            nodeHitSolid[i] = true;
                            nodeFriction[i] = Math.max(nodeFriction[i], Mth.clamp(colOut[3], 0.0D, 0.95D));
                            if (i == n - 1) {
                                tipTouchedSolid = true;
                            }
                        }
                    }
                    for (int i = 0; i < n - 1; i++) {
                        if (resolveSegmentSampleCollision(px, py, pz, invMass, i, 0.5D, surfaceCollider, colOut)) {
                            touchedSolid = true;
                        }
                        if (safeSeg > QUARTER_COLLISION_SEG_THRESHOLD) {
                            if (resolveSegmentSampleCollision(px, py, pz, invMass, i, 0.25D, surfaceCollider, colOut)) {
                                touchedSolid = true;
                            }
                            if (resolveSegmentSampleCollision(px, py, pz, invMass, i, 0.75D, surfaceCollider, colOut)) {
                                touchedSolid = true;
                            }
                        }
                    }
                }
            }

            pinEndpoints(px, py, pz, n, anchorA, anchorB, pinStart, pinEnd);

            // Anti-bungee strain limiting: cap individual segment stretch via alternating clamp passes
            if (Double.isFinite(maxSegmentStretch) && maxSegmentStretch > 1.05D) {
                double maxSegLen = safeSeg * maxSegmentStretch;
                for (int pass = 0; pass < 2; pass++) {
                    boolean rev = (pass & 1) == 1;
                    relaxSegmentPass(px, py, pz, invMass, n, maxSegLen, rev, true);
                    pinEndpoints(px, py, pz, n, anchorA, anchorB, pinStart, pinEnd);
                }
            }

            if (surfaceCollider != null) {
                for (int i = 0; i < n; i++) {
                    if (invMass[i] == 0.0D) {
                        continue;
                    }
                    if (surfaceCollider.resolve(px[i], py[i], pz[i], colOut)) {
                        double nx = colOut[0];
                        double ny = colOut[1];
                        double nz = colOut[2];
                        nodePushX[i] += nx - px[i];
                        nodePushY[i] += ny - py[i];
                        nodePushZ[i] += nz - pz[i];
                        px[i] = nx;
                        py[i] = ny;
                        pz[i] = nz;
                        touchedSolid = true;
                        nodeHitSolid[i] = true;
                        nodeFriction[i] = Math.max(nodeFriction[i], Mth.clamp(colOut[3], 0.0D, 0.95D));
                        if (i == n - 1) {
                            tipTouchedSolid = true;
                        }
                    }
                }
                pinEndpoints(px, py, pz, n, anchorA, anchorB, pinStart, pinEnd);
            }

            // Rayleigh longitudinal stretch damping along segments
            if (safeStretchDamp > 1.0E-4D) {
                for (int i = 0; i < n - 1; i++) {
                    double wSum = invMass[i] + invMass[i + 1];
                    if (wSum <= 0.0D) {
                        continue;
                    }
                    int next = i + 1;
                    double dx = px[next] - px[i];
                    double dy = py[next] - py[i];
                    double dz = pz[next] - pz[i];
                    double lenSq = dx * dx + dy * dy + dz * dz;
                    if (lenSq < 1.0E-8D) {
                        continue;
                    }
                    double invLen = 1.0D / Math.sqrt(lenSq);
                    double ux = dx * invLen;
                    double uy = dy * invLen;
                    double uz = dz * invLen;
                    double rvx = (px[i + 1] - ox[i + 1]) - (px[i] - ox[i]);
                    double rvy = (py[i + 1] - oy[i + 1]) - (py[i] - oy[i]);
                    double rvz = (pz[i + 1] - oz[i + 1]) - (pz[i] - oz[i]);
                    double relAlong = (rvx * ux + rvy * uy + rvz * uz) * safeStretchDamp;
                    double wA = invMass[i] / wSum;
                    double wB = invMass[i + 1] / wSum;
                    ox[i] -= ux * relAlong * wA;
                    oy[i] -= uy * relAlong * wA;
                    oz[i] -= uz * relAlong * wA;
                    ox[i + 1] += ux * relAlong * wB;
                    oy[i + 1] += uy * relAlong * wB;
                    oz[i + 1] += uz * relAlong * wB;
                }
            }

            if (safeStretchDamp > 1.0E-4D && safeBend > 1.0E-4D && n >= 3) {
                applyTransverseRayleighDamping(
                        px, py, pz, ox, oy, oz, invMass, n, safeStretchDamp * Math.min(0.35D, safeBend * 0.5D));
            }

            for (int i = 0; i < n; i++) {
                if (invMass[i] == 0.0D || !nodeHitSolid[i] || nodeFriction[i] <= 1.0E-4D) {
                    continue;
                }
                double fric = nodeFriction[i];
                double vx = px[i] - ox[i];
                double vy = py[i] - oy[i];
                double vz = pz[i] - oz[i];
                double pushLenSq =
                        nodePushX[i] * nodePushX[i] + nodePushY[i] * nodePushY[i] + nodePushZ[i] * nodePushZ[i];
                double scale = 1.0D - fric;
                if (pushLenSq > 1.0E-10D) {
                    double invLen = 1.0D / Math.sqrt(pushLenSq);
                    double nrmX = nodePushX[i] * invLen;
                    double nrmY = nodePushY[i] * invLen;
                    double nrmZ = nodePushZ[i] * invLen;
                    double vDotN = vx * nrmX + vy * nrmY + vz * nrmZ;
                    double tx = vx - vDotN * nrmX;
                    double ty = vy - vDotN * nrmY;
                    double tz = vz - vDotN * nrmZ;
                    ox[i] = px[i] - (vDotN * nrmX + tx * scale);
                    oy[i] = py[i] - (vDotN * nrmY + ty * scale);
                    oz[i] = pz[i] - (vDotN * nrmZ + tz * scale);
                } else {
                    ox[i] = px[i] - vx * scale;
                    oy[i] = py[i] - vy * scale;
                    oz[i] = pz[i] - vz * scale;
                }
            }
        }

        if (steps > 1) {
            for (int i = 0; i < n; i++) {
                ox[i] = px[i] - (px[i] - ox[i]) * steps;
                oy[i] = py[i] - (py[i] - oy[i]) * steps;
                oz[i] = pz[i] - (pz[i] - oz[i]) * steps;
            }
        }

        double keSum = 0.0D;
        int unpinnedCount = 0;
        for (int i = 0; i < n; i++) {
            pos[i] = new Vec3(px[i], py[i], pz[i]);
            prevPos[i] = new Vec3(ox[i], oy[i], oz[i]);
            if (invMass[i] > 0.0D) {
                double dx = px[i] - ox[i];
                double dy = py[i] - oy[i];
                double dz = pz[i] - oz[i];
                keSum += dx * dx + dy * dy + dz * dz;
                unpinnedCount++;
            }
        }

        double maxStrain = 0.0D;
        int maxStrainIdx = 0;
        for (int i = 0; i < n - 1; i++) {
            double dx = px[i + 1] - px[i];
            double dy = py[i + 1] - py[i];
            double dz = pz[i + 1] - pz[i];
            double strain = Math.sqrt(dx * dx + dy * dy + dz * dz) / safeSeg;
            if (strain > maxStrain) {
                maxStrain = strain;
                maxStrainIdx = i;
            }
        }

        double kineticEnergy = unpinnedCount > 0 ? keSum / unpinnedCount : 0.0D;
        return new StepOutcome(
                touchedSolid, inFluid, inHazardFluid, maxStrain, maxStrainIdx, kineticEnergy, tipTouchedSolid);
    }

    /** Smooth quadratic air-drag damping factor that tames whiplash while preserving slow sway. */
    public static double quadraticAirDragScale(double speedSq, double dt) {
        if (!Double.isFinite(speedSq) || speedSq <= 1.0E-8D || !Double.isFinite(dt) || dt <= 0.0D) {
            return 1.0D;
        }
        double speed = Math.sqrt(speedSq);
        return 1.0D / (1.0D + QUADRATIC_AIR_DRAG_COEFF * speed * dt);
    }

    private static boolean resolveSegmentSampleCollision(
            double[] px,
            double[] py,
            double[] pz,
            double[] invMass,
            int i,
            double t,
            SurfaceCollider surfaceCollider,
            double[] colOut) {
        int next = i + 1;
        double wSum = invMass[i] + invMass[next];
        if (wSum <= 0.0D) {
            return false;
        }
        double sx = px[i] + (px[next] - px[i]) * t;
        double sy = py[i] + (py[next] - py[i]) * t;
        double sz = pz[i] + (pz[next] - pz[i]) * t;
        if (!surfaceCollider.resolve(sx, sy, sz, colOut)) {
            return false;
        }
        double dx = (colOut[0] - sx) * 1.15D;
        double dy = (colOut[1] - sy) * 1.15D;
        double dz = (colOut[2] - sz) * 1.15D;
        double wA = invMass[i] * (1.0D - t);
        double wB = invMass[next] * t;
        double wTotal = wA + wB;
        if (wTotal <= 1.0E-9D) {
            wA = invMass[i] / wSum;
            wB = invMass[next] / wSum;
        } else {
            wA /= wTotal;
            wB /= wTotal;
        }
        px[i] += dx * wA;
        py[i] += dy * wA;
        pz[i] += dz * wA;
        px[next] += dx * wB;
        py[next] += dy * wB;
        pz[next] += dz * wB;
        return true;
    }

    /**
     * Scales solver sub-iteration count with node count so long strands (16..32 nodes)
     * converge without leaning heavily on post-step strain clamping.
     */
    public static int computeAdaptiveSubIterations(int constraintIterations, int nodeCount, int substeps) {
        int safeIters = Math.max(1, constraintIterations);
        int baseSubIters = substeps > 1 ? Math.max(2, (safeIters + 1) / 2) : safeIters;
        int scaled = nodeCount > 8 ? Math.max(baseSubIters, nodeCount / 2) : baseSubIters;
        return Math.min(MAX_ADAPTIVE_SUB_ITERATIONS, scaled);
    }

    /**
     * Damps high-frequency alternating (zig-zag) transverse velocities on node triplets
     * while preserving rigid-body pendulum motion.
     */
    public static void applyTransverseRayleighDamping(
            double[] px,
            double[] py,
            double[] pz,
            double[] ox,
            double[] oy,
            double[] oz,
            double[] invMass,
            int n,
            double damping) {
        if (n < 3 || damping <= 1.0E-4D) {
            return;
        }
        double factor = Mth.clamp(damping, 0.0D, 0.45D);
        double halfFactor = factor * 0.5D;
        for (int i = 0; i < n - 2; i++) {
            int mid = i + 1;
            if (invMass[mid] <= 0.0D) {
                continue;
            }
            int b = i + 2;
            double vAX = px[i] - ox[i];
            double vAY = py[i] - oy[i];
            double vAZ = pz[i] - oz[i];
            double vMX = px[mid] - ox[mid];
            double vMY = py[mid] - oy[mid];
            double vMZ = pz[mid] - oz[mid];
            double vBX = px[b] - ox[b];
            double vBY = py[b] - oy[b];
            double vBZ = pz[b] - oz[b];

            double rx = vMX - 0.5D * (vAX + vBX);
            double ry = vMY - 0.5D * (vAY + vBY);
            double rz = vMZ - 0.5D * (vAZ + vBZ);

            ox[mid] += rx * factor;
            oy[mid] += ry * factor;
            oz[mid] += rz * factor;
            if (invMass[i] > 0.0D) {
                ox[i] -= rx * halfFactor;
                oy[i] -= ry * halfFactor;
                oz[i] -= rz * halfFactor;
            }
            if (invMass[b] > 0.0D) {
                ox[b] -= rx * halfFactor;
                oy[b] -= ry * halfFactor;
                oz[b] -= rz * halfFactor;
            }
        }
    }

    private static Vec3 resolveSolidCollision(Vec3 node, Predicate<BlockPos> isSolidBlock) {
        BlockPos bp = BlockPos.containing(node.x, node.y, node.z);
        if (!isSolidBlock.test(bp)) {
            return node;
        }
        double topY = bp.getY() + 1.05D;
        BlockPos above = bp.above();
        if (!isSolidBlock.test(above)) {
            return new Vec3(node.x, topY, node.z);
        }
        BlockPos below = bp.below();
        if (!isSolidBlock.test(below)) {
            return new Vec3(node.x, bp.getY() - 0.05D, node.z);
        }
        // Push horizontally out of solid wall toward closest open face
        double fracX = node.x - bp.getX();
        double fracZ = node.z - bp.getZ();
        double nx = node.x;
        double nz = node.z;
        if (Math.min(fracX, 1.0D - fracX) <= Math.min(fracZ, 1.0D - fracZ)) {
            nx = fracX < 0.5D ? bp.getX() - 0.06D : bp.getX() + 1.06D;
        } else {
            nz = fracZ < 0.5D ? bp.getZ() - 0.06D : bp.getZ() + 1.06D;
        }
        return new Vec3(nx, node.y, nz);
    }

    public static void applyEntityImpulse(Vec3[] pos, Vec3[] prevPos, Vec3 entityPos, Vec3 entityVel, double radius) {
        int n = pos.length;
        if (n < 3 || prevPos.length != n || radius <= 0.0D) {
            return;
        }
        double radiusSq = radius * radius;
        Vec3 safeVel = entityVel != null ? entityVel : Vec3.ZERO;
        for (int i = 1; i < n - 1; i++) {
            Vec3 node = pos[i];
            double dSq = node.distanceToSqr(entityPos);
            if (dSq <= radiusSq) {
                double falloff = 1.0D - Math.sqrt(dSq) / radius;
                Vec3 push = safeVel.scale(0.35D * falloff);
                if (push.lengthSqr() > 0.04D) {
                    push = push.normalize().scale(0.20D);
                }
                pos[i] = node.add(push);
            }
        }
    }

    /**
     * Applies a soft Verlet velocity impulse from an entity AABB onto nearby unpinned nodes
     * without teleporting node positions directly.
     */
    public static void applyEntityBoxImpulse(
            Vec3[] pos,
            Vec3[] prevPos,
            double minX,
            double minY,
            double minZ,
            double maxX,
            double maxY,
            double maxZ,
            @Nullable Vec3 entityVel,
            boolean pinStart,
            boolean pinEnd) {
        int n = pos.length;
        if (n < MIN_NODE_COUNT || prevPos.length != n) {
            return;
        }
        Vec3 safeVel = entityVel != null ? entityVel : Vec3.ZERO;
        double cx = (minX + maxX) * 0.5D;
        double cy = (minY + maxY) * 0.5D;
        double cz = (minZ + maxZ) * 0.5D;
        double maxDist = 0.35D;
        double maxDistSq = maxDist * maxDist;

        for (int i = 0; i < n; i++) {
            if ((i == 0 && pinStart) || (i == n - 1 && pinEnd)) {
                continue;
            }
            Vec3 node = pos[i];
            double clampedX = Mth.clamp(node.x, minX, maxX);
            double clampedY = Mth.clamp(node.y, minY, maxY);
            double clampedZ = Mth.clamp(node.z, minZ, maxZ);
            double dx = node.x - clampedX;
            double dy = node.y - clampedY;
            double dz = node.z - clampedZ;
            double dSq = dx * dx + dy * dy + dz * dz;
            if (dSq > maxDistSq) {
                continue;
            }
            double falloff = 1.0D - Math.sqrt(dSq) / maxDist;
            Vec3 impulse = safeVel.scale(0.30D * falloff);
            if (dSq < 1.0E-8D) {
                Vec3 outward = new Vec3(node.x - cx, node.y - cy, node.z - cz);
                if (outward.lengthSqr() > 1.0E-6D) {
                    impulse = impulse.add(outward.normalize().scale(0.05D));
                }
            }
            double lenSq = impulse.lengthSqr();
            if (lenSq > 0.0324D) {
                impulse = impulse.scale(0.18D / Math.sqrt(lenSq));
            }
            prevPos[i] = prevPos[i].subtract(impulse);
        }
    }

    /**
     * Imparts a physical transverse whip impulse onto nodes near the traveling seismic wave pulse.
     */
    public static void applyTransverseWaveImpulse(
            Vec3[] pos,
            Vec3[] prevPos,
            float wavePos,
            float waveAmp,
            int waveDirection,
            boolean pinStart,
            boolean pinEnd) {
        int n = pos.length;
        if (n < 3
                || prevPos.length != n
                || !Float.isFinite(wavePos)
                || !Float.isFinite(waveAmp)
                || waveAmp < HyphalPhysics.WAVE_MIN_AMPLITUDE) {
            return;
        }
        int centerIdx = Mth.clamp(Math.round(wavePos), 0, n - 1);
        Vec3 tan;
        if (centerIdx == 0) {
            tan = pos[1].subtract(pos[0]);
        } else if (centerIdx == n - 1) {
            tan = pos[n - 1].subtract(pos[n - 2]);
        } else {
            tan = pos[centerIdx + 1].subtract(pos[centerIdx - 1]);
        }
        if (tan.lengthSqr() < 1.0E-6D) {
            tan = UNIT_X;
        } else {
            tan = tan.normalize();
        }
        Vec3 perp = UNIT_Y.subtract(tan.scale(UNIT_Y.dot(tan)));
        if (perp.lengthSqr() < 1.0E-4D) {
            perp = UNIT_X.subtract(tan.scale(UNIT_X.dot(tan)));
        }
        perp = perp.normalize();
        if (waveDirection < 0) {
            Vec3 lateral = tan.cross(perp);
            if (lateral.lengthSqr() > 1.0E-6D) {
                perp = perp.add(lateral.normalize().scale(0.35D)).normalize();
            }
        }

        for (int i = 0; i < n; i++) {
            if ((i == 0 && pinStart) || (i == n - 1 && pinEnd)) {
                continue;
            }
            float dist = Math.abs(i - wavePos);
            if (dist <= 2.5F) {
                double w = 1.0D - dist / 2.5D;
                double mag = Math.min(0.14D, waveAmp * 0.09D * w);
                prevPos[i] = prevPos[i].subtract(perp.scale(mag));
            }
        }
    }

    public static int findClosestNodeIndex(Vec3[] pos, Vec3 target) {
        if (pos == null || pos.length == 0 || target == null) {
            return -1;
        }
        int best = 0;
        double bestDistSq = Double.MAX_VALUE;
        for (int i = 0; i < pos.length; i++) {
            double dSq = pos[i].distanceToSqr(target);
            if (dSq < bestDistSq) {
                bestDistSq = dSq;
                best = i;
            }
        }
        return best;
    }

    /**
     * Splits a rope at {@code splitIndex} into a root-side segment and a severed segment,
     * each containing at least 2 nodes. Returns {@code null} if the rope is too short to split.
     */
    @Nullable
    public static SplitResult splitRope(Vec3[] pos, int splitIndex) {
        if (pos == null || pos.length < 4) {
            return null;
        }
        int clampedSplit = Math.max(1, Math.min(pos.length - 3, splitIndex));
        Vec3[] left = Arrays.copyOfRange(pos, 0, clampedSplit + 1);
        Vec3[] right = Arrays.copyOfRange(pos, clampedSplit + 1, pos.length);
        if (left.length < MIN_NODE_COUNT || right.length < MIN_NODE_COUNT) {
            return null;
        }
        return new SplitResult(left, right);
    }

    public static Vec3[] extendRope(Vec3[] pos, Vec3 newTip, int maxNodes) {
        int cap = Math.max(MIN_NODE_COUNT, Math.min(MAX_NODE_COUNT, maxNodes));
        if (pos == null || pos.length == 0) {
            return new Vec3[] {newTip, newTip};
        }
        if (pos.length >= cap) {
            Vec3[] copy = pos.clone();
            copy[copy.length - 1] = newTip;
            return copy;
        }
        Vec3[] extended = Arrays.copyOf(pos, pos.length + 1);
        extended[extended.length - 1] = newTip;
        return extended;
    }

    public static double computeTotalLength(Vec3[] pos) {
        if (pos == null || pos.length < 2) {
            return 0.0D;
        }
        double total = 0.0D;
        for (int i = 0; i < pos.length - 1; i++) {
            total += pos[i].distanceTo(pos[i + 1]);
        }
        return total;
    }

    public static double computeTensionRatio(Vec3[] pos, double totalRestLength) {
        return computeTotalLength(pos) / Math.max(0.01D, totalRestLength);
    }

    public static boolean shouldSnap(double tensionRatio, double maxTensionRatio) {
        return Double.isFinite(tensionRatio) && tensionRatio > maxTensionRatio;
    }

    /**
     * Computes length-scaled visual RGBA: short/young strands are nearly transparent and pale
     * (alpha ~0.22, 0xB8B0C2), progressively deepening to fully opaque obsidian-violet
     * (alpha 1.0, 0x240533) on long mature hyphae (>= 24 nodes / >= 12 blocks).
     */
    public static StrandRgba computeColorAndAlphaForLength(int nodeCount, double totalLength) {
        double safeLen = Double.isFinite(totalLength) ? Math.max(0.0D, totalLength) : 0.0D;
        float nodeFactor = Mth.clamp((nodeCount - 2) / 22.0F, 0.0F, 1.0F);
        float lenFactor = Mth.clamp((float) ((safeLen - 1.0D) / 11.0D), 0.0F, 1.0F);
        float t = Math.max(nodeFactor, lenFactor);

        int r = Math.round(Mth.lerp(t, 0xB8, 0x24));
        int g = Math.round(Mth.lerp(t, 0xB0, 0x05));
        int b = Math.round(Mth.lerp(t, 0xC2, 0x33));
        int a = Math.round(Mth.lerp(t, 0.22F, 1.0F) * 255.0F);
        return new StrandRgba(r, g, b, Math.max(40, Math.min(255, a)));
    }

    public static float visualNutrition(int nutrient) {
        return Mth.clamp(nutrient / (float) HyphalPhysics.MAX_NUTRIENT, 0.0F, 1.0F);
    }

    public static float visualHalfWidth(int nutrient, float progress, float turgor) {
        float baseWidth = Mth.lerp(progress, 0.035F, 0.016F);
        float nourishedWidth = Mth.lerp(progress, 0.10F, 0.055F) + turgor * 0.018F;
        return Mth.lerp(visualNutrition(nutrient), baseWidth, nourishedWidth);
    }

    /** Applies Poisson-ratio thinning to strand half-width when stretched above rest length. */
    public static float visualHalfWidth(int nutrient, float progress, float turgor, float tensionRatio) {
        float base = visualHalfWidth(nutrient, progress, turgor);
        if (Float.isFinite(tensionRatio) && tensionRatio > 1.0F) {
            return (float) (base / Math.sqrt(Math.min(1.65F, tensionRatio)));
        }
        return base;
    }

    /** Computes peristaltic nutrient bolus pulse intensity [0..1] at normalized strand coordinate. */
    public static float bolusPulseAt(float nodeProgress, float bolusPhase, float bolusStrength) {
        if (!Float.isFinite(bolusPhase)
                || bolusPhase < 0.0F
                || !Float.isFinite(bolusStrength)
                || bolusStrength <= 1.0E-4F) {
            return 0.0F;
        }
        float d = Math.abs(nodeProgress - bolusPhase);
        if (d >= 0.18F) {
            return 0.0F;
        }
        float u = 1.0F - d / 0.18F;
        return u * u * Mth.clamp(bolusStrength, 0.0F, 1.0F);
    }

    /** Applies morphology scaling, distinct silhouette profile, and peristaltic bolus swelling. */
    public static float visualHalfWidth(
            int nutrient,
            float progress,
            float turgor,
            float tensionRatio,
            HyphalMorphology morphology,
            float bolusPhase,
            float bolusStrength) {
        HyphalMorphology safeMorph = morphology != null ? morphology : HyphalMorphology.EXPLORATORY;
        float clampedProgress = Mth.clamp(progress, 0.0F, 1.0F);
        float base = visualHalfWidth(nutrient, clampedProgress, turgor, tensionRatio) * safeMorph.widthScale();
        switch (safeMorph) {
            case EXPLORATORY -> base *= Mth.lerp(clampedProgress, 1.0F, 0.58F);
            case TENDON -> base *= 1.0F + 0.14F * (float) Math.sin(clampedProgress * Math.PI * 10.0D);
            case SPORANGIAL -> base *= 1.0F + 0.10F * (float) Math.sin(clampedProgress * Math.PI * 6.0D);
            case ARTERIAL -> {}
        }
        float bolusScale = safeMorph == HyphalMorphology.ARTERIAL ? 0.032F : 0.024F;
        return base + bolusScale * bolusPulseAt(clampedProgress, bolusPhase, bolusStrength);
    }

    /** Computes morphology-specific emissive highlight (exploratory sensory tip or stressed tendon). */
    public static float morphologyEmissiveBoost(
            HyphalMorphology morphology, float nodeProgress, float tensionRatio, boolean cauterized) {
        if (cauterized || morphology == null) {
            return 0.0F;
        }
        float p = Mth.clamp(nodeProgress, 0.0F, 1.0F);
        return switch (morphology) {
            case EXPLORATORY -> p > 0.72F ? Mth.clamp((p - 0.72F) / 0.28F, 0.0F, 1.0F) * 0.55F : 0.0F;
            case TENDON -> Float.isFinite(tensionRatio) && tensionRatio > 1.25F
                    ? Mth.clamp((tensionRatio - 1.25F) * 1.1F, 0.0F, 0.75F)
                    : 0.0F;
            case SPORANGIAL -> 0.18F;
            case ARTERIAL -> 0.0F;
        };
    }

    /** Computes 3D sporangial spore-sac radius for mature fertile strands. */
    public static float sporangialSacRadius(float baseHalfWidth, float sporangialCharge) {
        float c = Float.isFinite(sporangialCharge) ? Mth.clamp(sporangialCharge, 0.0F, 1.0F) : 0.0F;
        if (c < 0.20F) {
            return 0.0F;
        }
        return Math.max(0.01F, baseHalfWidth) * Mth.lerp(c, 0.85F, 2.35F);
    }

    /** Root-to-tip local blend factor for smooth 3D morphogenesis transitions. */
    public static float localMorphBlendFactor(float nodeProgress, float morphProgress) {
        float p = Mth.clamp(nodeProgress, 0.0F, 1.0F);
        float m = Mth.clamp(morphProgress, 0.0F, 1.0F);
        if (m <= 0.0F) {
            return 0.0F;
        }
        if (m >= 1.0F) {
            return 1.0F;
        }
        return Mth.clamp((m * 1.28F - p) / 0.28F, 0.0F, 1.0F);
    }

    /** Traveling luminous wave-front glow at the active morphogenesis boundary. */
    public static float morphWaveFrontGlow(float nodeProgress, float morphProgress) {
        if (!Float.isFinite(morphProgress) || morphProgress <= 0.01F || morphProgress >= 0.99F) {
            return 0.0F;
        }
        float dist = Math.abs(Mth.clamp(nodeProgress, 0.0F, 1.0F) - Mth.clamp(morphProgress, 0.0F, 1.0F));
        if (dist >= 0.22F) {
            return 0.0F;
        }
        return (1.0F - dist / 0.22F) * 0.70F;
    }

    /** Linearly interpolates two strand RGBA colors. */
    public static StrandRgba lerpStrandRgba(StrandRgba from, StrandRgba to, float t) {
        float clamped = Float.isFinite(t) ? Mth.clamp(t, 0.0F, 1.0F) : 1.0F;
        return new StrandRgba(
                Math.round(Mth.lerp(clamped, from.r(), to.r())),
                Math.round(Mth.lerp(clamped, from.g(), to.g())),
                Math.round(Mth.lerp(clamped, from.b(), to.b())),
                Math.round(Mth.lerp(clamped, from.a(), to.a())));
    }

    /** Computes morph-blended half-width along the strand during root-to-tip transitions. */
    public static float visualHalfWidthBlended(
            int nutrient,
            float progress,
            float turgor,
            float tensionRatio,
            HyphalMorphology fromMorph,
            HyphalMorphology toMorph,
            float morphProgress,
            float bolusPhase,
            float bolusStrength) {
        float localT = localMorphBlendFactor(progress, morphProgress);
        float wFrom = visualHalfWidth(nutrient, progress, turgor, tensionRatio, fromMorph, bolusPhase, bolusStrength);
        float wTo = visualHalfWidth(nutrient, progress, turgor, tensionRatio, toMorph, bolusPhase, bolusStrength);
        return Mth.lerp(localT, wFrom, wTo);
    }

    /** Computes final RGBA incorporating length, morphology, cauterization, symbiotic graft, and withering. */
    public static StrandRgba computeStrandAppearance(
            int nodeCount,
            double totalLength,
            float witherProgress,
            HyphalMorphology morphology,
            boolean cauterized,
            boolean symbioticGraft) {
        StrandRgba base = computeColorAndAlphaForLength(nodeCount, totalLength);
        HyphalMorphology safeMorph = morphology != null ? morphology : HyphalMorphology.EXPLORATORY;
        int r = base.r();
        int g = base.g();
        int b = base.b();
        int a = base.a();

        if (symbioticGraft) {
            r = Math.round(Mth.lerp(0.75F, r, 0x2A));
            g = Math.round(Mth.lerp(0.75F, g, 0xC8));
            b = Math.round(Mth.lerp(0.75F, b, 0xB8));
            a = Math.max(155, a);
        } else {
            switch (safeMorph) {
                case EXPLORATORY -> {
                    r = Math.round(Mth.lerp(0.45F, r, 0xC6));
                    g = Math.round(Mth.lerp(0.45F, g, 0xB8));
                    b = Math.round(Mth.lerp(0.45F, b, 0xD8));
                }
                case ARTERIAL -> {
                    r = Math.round(Mth.lerp(0.55F, r, 0x4A));
                    g = Math.round(Mth.lerp(0.55F, g, 0x0E));
                    b = Math.round(Mth.lerp(0.55F, b, 0x54));
                    a = Math.max(110, a);
                }
                case TENDON -> {
                    r = Math.round(Mth.lerp(0.65F, r, 0x1C));
                    g = Math.round(Mth.lerp(0.65F, g, 0x06));
                    b = Math.round(Mth.lerp(0.65F, b, 0x26));
                    a = Math.max(170, a);
                }
                case SPORANGIAL -> {
                    r = Math.round(Mth.lerp(0.60F, r, 0x8E));
                    g = Math.round(Mth.lerp(0.60F, g, 0x24));
                    b = Math.round(Mth.lerp(0.60F, b, 0x7A));
                    a = Math.max(145, a);
                }
            }
        }

        if (cauterized) {
            r = Math.round(Mth.lerp(0.55F, r, 0x5C));
            g = Math.round(Mth.lerp(0.55F, g, 0x43));
            b = Math.round(Mth.lerp(0.55F, b, 0x32));
        }

        return applyWitherTint(new StrandRgba(r, g, b, a), witherProgress);
    }

    /** Turgidity modulates flexural bending stiffness against sharp kinks. */
    public static double bendingStiffnessForTurgor(float turgor) {
        float t = Float.isFinite(turgor) ? Mth.clamp(turgor, 0.0F, 1.0F) : 0.5F;
        return Mth.lerp(t, 0.08F, 0.38F);
    }

    /** Morphology-differentiated effective gravity: tendons resist sag, sporangial/arterial weigh more. */
    public static double effectiveGravityForMorphology(float turgor, @Nullable HyphalMorphology morphology) {
        double base = effectiveGravityForTurgor(turgor);
        HyphalMorphology safe = morphology != null ? morphology : HyphalMorphology.EXPLORATORY;
        return switch (safe) {
            case EXPLORATORY -> base * 0.85D;
            case TENDON -> base * 0.78D;
            case ARTERIAL -> base * 1.05D;
            case SPORANGIAL -> base * 1.08D;
        };
    }

    /** Morphology-differentiated flexural bending stiffness. */
    public static double bendingStiffnessForMorphology(float turgor, @Nullable HyphalMorphology morphology) {
        double base = bendingStiffnessForTurgor(turgor);
        HyphalMorphology safe = morphology != null ? morphology : HyphalMorphology.EXPLORATORY;
        return switch (safe) {
            case TENDON -> Math.min(0.80D, base * 1.35D);
            case ARTERIAL -> Math.min(0.80D, base * 1.12D);
            case SPORANGIAL -> base * 0.92D;
            case EXPLORATORY -> base * 0.85D;
        };
    }

    /** Morphology-differentiated wind sway sensitivity. */
    public static double windScaleForMorphology(@Nullable HyphalMorphology morphology) {
        HyphalMorphology safe = morphology != null ? morphology : HyphalMorphology.EXPLORATORY;
        return switch (safe) {
            case EXPLORATORY -> 1.35D;
            case TENDON -> 0.65D;
            case ARTERIAL -> 0.90D;
            case SPORANGIAL -> 0.85D;
        };
    }

    /** Morphology-differentiated longitudinal Rayleigh stretch damping. */
    public static double stretchDampingForMorphology(@Nullable HyphalMorphology morphology) {
        HyphalMorphology safe = morphology != null ? morphology : HyphalMorphology.EXPLORATORY;
        return switch (safe) {
            case TENDON -> DEFAULT_STRETCH_DAMPING * 1.35D;
            case ARTERIAL -> DEFAULT_STRETCH_DAMPING * 1.15D;
            case SPORANGIAL -> DEFAULT_STRETCH_DAMPING * 1.05D;
            case EXPLORATORY -> DEFAULT_STRETCH_DAMPING * 0.85D;
        };
    }

    /** Helical frame twist angle (radians) along braided TENDON strands. */
    public static float helicalTwistAngle(float nodeProgress, @Nullable HyphalMorphology morphology) {
        if (morphology != HyphalMorphology.TENDON) {
            return 0.0F;
        }
        float p = Float.isFinite(nodeProgress) ? Mth.clamp(nodeProgress, 0.0F, 1.0F) : 0.0F;
        return p * (float) (Math.PI * 4.0D);
    }

    /** Elliptical cross-section major axis scale (braided profile on TENDON). */
    public static float crossSectionAxisScaleA(@Nullable HyphalMorphology morphology) {
        return morphology == HyphalMorphology.TENDON ? 1.18F : 1.0F;
    }

    /** Major axis scale with Poisson thinning under stretch and Cosserat twist flattening on TENDON. */
    public static float crossSectionAxisScaleA(
            @Nullable HyphalMorphology morphology, float tensionRatio, float twistAngle) {
        float base = crossSectionAxisScaleA(morphology);
        float excessStrain = Float.isFinite(tensionRatio) ? Mth.clamp(tensionRatio - 1.0F, 0.0F, 1.0F) : 0.0F;
        float poisson = Mth.clamp(1.0F - excessStrain * 0.22F, 0.75F, 1.0F);
        float twistNorm = (morphology == HyphalMorphology.TENDON && Float.isFinite(twistAngle))
                ? Mth.clamp(Math.abs(twistAngle) / MAX_COSSERAT_TWIST_RAD, 0.0F, 1.0F)
                : 0.0F;
        return base * poisson * (1.0F + twistNorm * 0.10F);
    }

    /** Elliptical cross-section minor axis scale (braided profile on TENDON). */
    public static float crossSectionAxisScaleB(@Nullable HyphalMorphology morphology) {
        return morphology == HyphalMorphology.TENDON ? 0.84F : 1.0F;
    }

    /** Minor axis scale with Poisson thinning under stretch and Cosserat twist flattening on TENDON. */
    public static float crossSectionAxisScaleB(
            @Nullable HyphalMorphology morphology, float tensionRatio, float twistAngle) {
        float base = crossSectionAxisScaleB(morphology);
        float excessStrain = Float.isFinite(tensionRatio) ? Mth.clamp(tensionRatio - 1.0F, 0.0F, 1.0F) : 0.0F;
        float poisson = Mth.clamp(1.0F - excessStrain * 0.22F, 0.75F, 1.0F);
        float twistNorm = (morphology == HyphalMorphology.TENDON && Float.isFinite(twistAngle))
                ? Mth.clamp(Math.abs(twistAngle) / MAX_COSSERAT_TWIST_RAD, 0.0F, 1.0F)
                : 0.0F;
        return base * poisson * (1.0F - twistNorm * 0.10F);
    }

    /** Smooth breathing scale multiplier for maturing SPORANGIAL spore sacs. */
    public static float sporangialBreathingScale(float charge, float timeTicks, boolean reducedMotion) {
        if (!Float.isFinite(charge) || charge < 0.20F) {
            return 1.0F;
        }
        float c = Mth.clamp(charge, 0.0F, 1.0F);
        if (reducedMotion) {
            return 1.0F + 0.06F * c;
        }
        float safeTime = Float.isFinite(timeTicks) ? timeTicks : 0.0F;
        return 1.0F + (0.04F + 0.08F * c) * (0.5F + 0.5F * Mth.sin(safeTime * 0.14F));
    }

    /** Updates local viscoelastic work-hardening memory from strain, rest, or cauterization/hazard loss. */
    public static float stepWorkHardening(float current, double maxStrain, boolean cauterized, boolean inHazardFluid) {
        float cur = Float.isFinite(current) ? Mth.clamp(current, 0.0F, MAX_WORK_HARDENING) : 0.0F;
        if (cauterized || inHazardFluid) {
            return Math.max(0.0F, cur - 0.045F);
        }
        if (Double.isFinite(maxStrain) && maxStrain > 1.08D) {
            float gain = (float) Math.min(0.035D, (maxStrain - 1.08D) * 0.12D);
            return Mth.clamp(cur + gain, 0.0F, MAX_WORK_HARDENING);
        }
        return Math.max(0.0F, cur - 0.0025F);
    }

    /** Effective XPBD distance compliance with strain-hardening stiffening or cauterized brittle creep. */
    public static double computeHardenedXpbdCompliance(
            @Nullable HyphalMorphology morphology, float turgor, boolean cauterized, float workHardening) {
        double base = computeXpbdCompliance(morphology, turgor, cauterized);
        if (cauterized) {
            return Math.min(0.1D, base * 1.45D);
        }
        float h = Float.isFinite(workHardening) ? Mth.clamp(workHardening, 0.0F, MAX_WORK_HARDENING) : 0.0F;
        return base * (1.0D - 0.35D * h);
    }

    /** Effective XPBD bending compliance with strain-hardening stiffening or cauterized brittle creep. */
    public static double computeHardenedXpbdBendingCompliance(
            @Nullable HyphalMorphology morphology, float turgor, boolean cauterized, float workHardening) {
        double base = computeXpbdBendingCompliance(morphology, turgor, cauterized);
        if (cauterized) {
            return Math.min(1.0D, base * 1.45D);
        }
        float h = Float.isFinite(workHardening) ? Mth.clamp(workHardening, 0.0F, MAX_WORK_HARDENING) : 0.0F;
        return base * (1.0D - 0.35D * h);
    }

    /** Gravity load factor modulated by SPORANGIAL breathing phase for solver coupling. */
    public static float effectiveSporangialBreathingLoad(float charge, float timeTicks) {
        if (!Float.isFinite(charge) || charge < 0.20F) {
            return 0.0F;
        }
        float c = Mth.clamp(charge, 0.0F, 1.0F);
        float breath = sporangialBreathingScale(c, timeTicks, false);
        return Mth.clamp(c * breath, 0.0F, 1.25F);
    }

    /** High-frequency transverse micro-vibration for primed or stressed TENDON strands. */
    public static float tendonVibrationOffset(
            @Nullable HyphalMorphology morphology,
            boolean primed,
            float tensionRatio,
            float nodeProgress,
            float timeTicks,
            boolean reducedMotion) {
        if (reducedMotion
                || morphology != HyphalMorphology.TENDON
                || (!primed && (!Float.isFinite(tensionRatio) || tensionRatio <= 1.25F))) {
            return 0.0F;
        }
        float p = Float.isFinite(nodeProgress) ? Mth.clamp(nodeProgress, 0.0F, 1.0F) : 0.5F;
        float envelope = Mth.sin(p * Mth.PI);
        if (envelope <= 1.0E-4F) {
            return 0.0F;
        }
        float amp = primed ? 0.012F : Mth.clamp((tensionRatio - 1.25F) * 0.025F, 0.0F, 0.010F);
        float safeTime = Float.isFinite(timeTicks) ? timeTicks : 0.0F;
        return envelope * amp * Mth.sin(safeTime * 1.85F + p * 12.0F);
    }

    /**
     * Transverse micro-vibration for TENDON strands coupled to Cosserat twist and traveling wave amplitude.
     */
    public static float tendonVibrationOffset(
            @Nullable HyphalMorphology morphology,
            boolean primed,
            float tensionRatio,
            float nodeProgress,
            float timeTicks,
            boolean reducedMotion,
            float twistAngle,
            float waveAmp) {
        if (reducedMotion || morphology != HyphalMorphology.TENDON) {
            return 0.0F;
        }
        float baseAmp = primed
                ? 0.012F
                : (Float.isFinite(tensionRatio) && tensionRatio > 1.25F
                        ? Mth.clamp((tensionRatio - 1.25F) * 0.025F, 0.0F, 0.010F)
                        : 0.0F);
        float twistBoost = Float.isFinite(twistAngle)
                ? Mth.clamp(Math.abs(twistAngle) / MAX_COSSERAT_TWIST_RAD, 0.0F, 1.0F) * 0.008F
                : 0.0F;
        float waveBoost = (Float.isFinite(waveAmp) && waveAmp > 0.05F) ? Mth.clamp(waveAmp, 0.0F, 1.0F) * 0.006F : 0.0F;
        if (baseAmp <= 1.0E-4F && twistBoost <= 1.0E-4F && waveBoost <= 1.0E-4F) {
            return 0.0F;
        }
        float p = Float.isFinite(nodeProgress) ? Mth.clamp(nodeProgress, 0.0F, 1.0F) : 0.5F;
        float envelope = Mth.sin(p * Mth.PI);
        if (envelope <= 1.0E-4F) {
            return 0.0F;
        }
        float totalAmp = Mth.clamp(baseAmp + twistBoost + waveBoost, 0.0F, 0.022F);
        float safeTime = Float.isFinite(timeTicks) ? timeTicks : 0.0F;
        return envelope * totalAmp * Mth.sin(safeTime * 1.85F + p * 12.0F);
    }

    /** Visual transverse bell displacement along the rope centered at the traveling wave position. */
    public static float waveTransverseOffset(
            float wavePos, float waveAmp, int nodeIndex, int nodeCount, boolean reducedMotion) {
        if (reducedMotion
                || !Float.isFinite(wavePos)
                || wavePos < 0.0F
                || !Float.isFinite(waveAmp)
                || waveAmp < 0.05F
                || nodeCount < 3
                || nodeIndex <= 0
                || nodeIndex >= nodeCount - 1) {
            return 0.0F;
        }
        float dist = Math.abs(nodeIndex - wavePos);
        if (dist > 2.2F) {
            return 0.0F;
        }
        float falloff = 1.0F - dist / 2.2F;
        return Mth.clamp(waveAmp, 0.0F, 1.0F) * falloff * falloff * 0.045F;
    }

    private static double sporangialSacNodeLoad(int nodeIndex, int nodeCount) {
        double t = nodeIndex / (double) Math.max(1, nodeCount - 1);
        double[] fracs = {0.30D, 0.55D, 0.80D};
        double wSum = 0.0D;
        for (double frac : fracs) {
            double d = Math.abs(t - frac);
            if (d < 0.12D) {
                wSum += 1.0D - d / 0.12D;
            }
        }
        return Math.min(1.0D, wSum);
    }

    public static float visualNutrientOpacity(int nutrient) {
        return Mth.lerp(visualNutrition(nutrient), 0.15F, 1.0F);
    }

    public static int strengthForLength(int nodeCount) {
        if (nodeCount <= 4) {
            return 0;
        }
        if (nodeCount <= 10) {
            return 1;
        }
        if (nodeCount <= 18) {
            return 2;
        }
        return 3;
    }

    /**
     * Turgidity modulates effective gravitational sag: turgid veins resist sag,
     * dry veins droop more noticeably.
     */
    public static double effectiveGravityForTurgor(float turgor) {
        float t = Float.isFinite(turgor) ? Mth.clamp(turgor, 0.0F, 1.0F) : 0.5F;
        return Mth.lerp(t, (float) (DEFAULT_GRAVITY * 1.35D), (float) (DEFAULT_GRAVITY * 0.72D));
    }

    /**
     * Turgidity modulates constraint solver stiffness (iterations per Verlet step).
     */
    public static int constraintIterationsForTurgor(float turgor) {
        float t = Float.isFinite(turgor) ? Mth.clamp(turgor, 0.0F, 1.0F) : 0.5F;
        return Math.round(Mth.lerp(t, 3.0F, 7.0F));
    }

    /**
     * Imparts an outward/upward recoil impulse to the 1-2 nodes adjacent to a severed end
     * by shifting {@code prevPos} so the next Verlet integration creates organic snapback.
     */
    public static void applySeverRecoil(
            Vec3[] pos, Vec3[] prevPos, boolean recoilAtEnd, Vec3 cutPoint, double impulseMagnitude) {
        int n = pos.length;
        if (n < MIN_NODE_COUNT || prevPos.length != n || impulseMagnitude <= 0.0D) {
            return;
        }
        int tipIdx = recoilAtEnd ? n - 1 : 0;
        int innerIdx = recoilAtEnd ? Math.max(0, n - 2) : Math.min(n - 1, 1);
        int neighborRef = recoilAtEnd ? Math.max(0, n - 2) : Math.min(n - 1, 1);

        Vec3 dir = pos[tipIdx].subtract(cutPoint);
        if (dir.lengthSqr() < 1.0E-6D) {
            dir = pos[tipIdx].subtract(pos[neighborRef]);
        }
        if (dir.lengthSqr() < 1.0E-6D) {
            dir = UNIT_Y;
        } else {
            dir = dir.normalize().add(0.0D, 0.15D, 0.0D).normalize();
        }
        Vec3 impulse = dir.scale(impulseMagnitude);
        // Move prevPos opposite to desired velocity (cur - prev = desired velocity)
        prevPos[tipIdx] = prevPos[tipIdx].subtract(impulse);
        if (innerIdx != tipIdx) {
            prevPos[innerIdx] = prevPos[innerIdx].subtract(impulse.scale(0.5D));
        }
    }

    /**
     * Desaturates and fades strand RGBA toward dry ash gray as {@code witherProgress} approaches 1.0.
     */
    public static StrandRgba applyWitherTint(StrandRgba base, float witherProgress) {
        float w = Float.isFinite(witherProgress) ? Mth.clamp(witherProgress, 0.0F, 0.90F) : 0.0F;
        if (w <= 1.0E-4F) {
            return base;
        }
        int r = Math.round(Mth.lerp(w * 0.85F, base.r(), 0x7A));
        int g = Math.round(Mth.lerp(w * 0.85F, base.g(), 0x78));
        int b = Math.round(Mth.lerp(w * 0.85F, base.b(), 0x76));
        int a = Math.max(24, Math.round(base.a() * (1.0F - w)));
        return new StrandRgba(r, g, b, a);
    }

    /**
     * Finds the closest segment in {@code pos} intersected within {@code maxPerpDistance}
     * by the bounded ray {@code rayOrigin + rayDir * s} ({@code s in [0, maxRayDistance]}).
     */
    @Nullable
    public static RaycastHit raycastClosestSegment(
            Vec3[] pos, Vec3 rayOrigin, Vec3 rayDir, double maxRayDistance, double maxPerpDistance) {
        if (pos == null
                || pos.length < MIN_NODE_COUNT
                || rayOrigin == null
                || rayDir == null
                || maxRayDistance <= 0.0D
                || maxPerpDistance < 0.0D) {
            return null;
        }
        double dirLenSq = rayDir.lengthSqr();
        if (dirLenSq < 1.0E-8D) {
            return null;
        }
        Vec3 normDir = rayDir.scale(1.0D / Math.sqrt(dirLenSq));
        Vec3 rayEnd = rayOrigin.add(normDir.scale(maxRayDistance));

        RaycastHit bestHit = null;
        double bestDistSq = maxPerpDistance * maxPerpDistance;
        double bestRayParam = Double.MAX_VALUE;

        for (int i = 0; i < pos.length - 1; i++) {
            Vec3 p0 = pos[i];
            Vec3 p1 = pos[i + 1];
            double[] st = closestParamsBetweenSegments(rayOrigin, rayEnd, p0, p1);
            double s = st[0];
            double t = st[1];
            Vec3 onRay = rayOrigin.lerp(rayEnd, s);
            Vec3 onSeg = p0.lerp(p1, t);
            double dSq = onRay.distanceToSqr(onSeg);
            if (dSq <= bestDistSq + 1.0E-9D) {
                boolean strictlyCloser = dSq < bestDistSq - 1.0E-5D;
                boolean tieNearerCamera = Math.abs(dSq - bestDistSq) <= 1.0E-5D && s < bestRayParam;
                if (bestHit == null || strictlyCloser || tieNearerCamera) {
                    bestDistSq = dSq;
                    bestRayParam = s;
                    int closestNode = t < 0.5D ? i : i + 1;
                    bestHit = new RaycastHit(i, closestNode, onSeg, Math.sqrt(dSq));
                }
            }
        }
        return bestHit;
    }

    /**
     * Standard bounded segment-segment closest parameters (s, t in [0, 1]) for P1->Q1 and P2->Q2.
     */
    private static double[] closestParamsBetweenSegments(Vec3 p1, Vec3 q1, Vec3 p2, Vec3 q2) {
        Vec3 d1 = q1.subtract(p1);
        Vec3 d2 = q2.subtract(p2);
        Vec3 r = p1.subtract(p2);
        double a = d1.lengthSqr();
        double e = d2.lengthSqr();
        double f = d2.dot(r);

        double s;
        double t;
        final double eps = 1.0E-8D;
        if (a <= eps && e <= eps) {
            return new double[] {0.0D, 0.0D};
        }
        if (a <= eps) {
            s = 0.0D;
            t = Mth.clamp(f / e, 0.0D, 1.0D);
        } else {
            double c = d1.dot(r);
            if (e <= eps) {
                t = 0.0D;
                s = Mth.clamp(-c / a, 0.0D, 1.0D);
            } else {
                double b = d1.dot(d2);
                double denom = a * e - b * b;
                if (denom != 0.0D) {
                    s = Mth.clamp((b * f - c * e) / denom, 0.0D, 1.0D);
                } else {
                    s = 0.0D;
                }
                t = (b * s + f) / e;
                if (t < 0.0D) {
                    t = 0.0D;
                    s = Mth.clamp(-c / a, 0.0D, 1.0D);
                } else if (t > 1.0D) {
                    t = 1.0D;
                    s = Mth.clamp((b - c) / a, 0.0D, 1.0D);
                }
            }
        }
        return new double[] {s, t};
    }

    private static void pinEndpoints(
            double[] px,
            double[] py,
            double[] pz,
            int n,
            Vec3 anchorA,
            Vec3 anchorB,
            boolean pinStart,
            boolean pinEnd) {
        if (pinStart) {
            px[0] = anchorA.x;
            py[0] = anchorA.y;
            pz[0] = anchorA.z;
        }
        if (pinEnd) {
            px[n - 1] = anchorB.x;
            py[n - 1] = anchorB.y;
            pz[n - 1] = anchorB.z;
        }
    }

    /**
     * Computes dynamic XPBD distance compliance modulated by morphology, turgor (higher turgor = tauter),
     * and cauterization (stiffer/more brittle when cauterized).
     */
    public static double computeXpbdCompliance(
            @Nullable HyphalMorphology morphology, float turgor, boolean cauterized) {
        double base = (morphology != null ? morphology : HyphalMorphology.EXPLORATORY).xpbdCompliance();
        double safeTurgor = Float.isFinite(turgor) ? Mth.clamp(turgor, 0.0F, 1.0F) : 0.5F;
        double turgorScale = 1.35D - 0.65D * safeTurgor;
        double result = base * turgorScale;
        return cauterized ? result * 0.55D : result;
    }

    /**
     * Solves one Gauss-Seidel XPBD distance constraint pass with Lagrange multiplier accumulation,
     * providing timestep-independent stiffness parameterized by {@code alphaTilde = alpha / dt^2}.
     */
    public static void solveXpbdSegmentPass(
            double[] px,
            double[] py,
            double[] pz,
            double[] invMass,
            double[] lambdas,
            int n,
            double restLen,
            double alphaTilde,
            boolean reverse) {
        double safeAlpha = Double.isFinite(alphaTilde) ? Math.max(0.0D, alphaTilde) : 0.0D;
        for (int stepIdx = 0; stepIdx < n - 1; stepIdx++) {
            int i = reverse ? (n - 2 - stepIdx) : stepIdx;
            int next = i + 1;
            double w1 = invMass[i];
            double w2 = invMass[next];
            double wSum = w1 + w2;
            if (wSum <= 0.0D) {
                continue;
            }
            double dx = px[next] - px[i];
            double dy = py[next] - py[i];
            double dz = pz[next] - pz[i];
            double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (dist < 1.0E-6D) {
                continue;
            }
            double constraint = dist - restLen;
            double dl = (-constraint - safeAlpha * lambdas[i]) / (wSum + safeAlpha);
            lambdas[i] += dl;
            double nx = dx / dist;
            double ny = dy / dist;
            double nz = dz / dist;
            px[i] -= w1 * dl * nx;
            py[i] -= w1 * dl * ny;
            pz[i] -= w1 * dl * nz;
            px[next] += w2 * dl * nx;
            py[next] += w2 * dl * ny;
            pz[next] += w2 * dl * nz;
        }
    }

    /**
     * Computes dynamic XPBD 2-hop bending compliance modulated by morphology, turgor (higher turgor = tauter),
     * and cauterization (stiffer/more brittle when cauterized).
     */
    public static double computeXpbdBendingCompliance(
            @Nullable HyphalMorphology morphology, float turgor, boolean cauterized) {
        double base = (morphology != null ? morphology : HyphalMorphology.EXPLORATORY).xpbdBendingCompliance();
        double safeTurgor = Float.isFinite(turgor) ? Mth.clamp(turgor, 0.0F, 1.0F) : 0.5F;
        double result = base * (1.35D - 0.65D * safeTurgor);
        return cauterized ? result * 0.55D : result;
    }

    /**
     * Solves one unilateral Gauss-Seidel XPBD 2-hop chord bending pass with Lagrange multiplier accumulation,
     * keeping sharp kinks separated above {@code minChord} with timestep-independent compliance.
     */
    public static void solveXpbdBendingPass(
            double[] px,
            double[] py,
            double[] pz,
            double[] invMass,
            double[] bendLambdas,
            int n,
            double minChord,
            double bendAlphaTilde,
            boolean reverse) {
        double safeAlpha = Double.isFinite(bendAlphaTilde) ? Math.max(0.0D, bendAlphaTilde) : 0.0D;
        for (int stepIdx = 0; stepIdx < n - 2; stepIdx++) {
            int i = reverse ? (n - 3 - stepIdx) : stepIdx;
            int far = i + 2;
            double dx = px[far] - px[i];
            double dy = py[far] - py[i];
            double dz = pz[far] - pz[i];
            double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (dist >= minChord || dist < 1.0E-6D) {
                continue;
            }
            double w1 = invMass[i];
            double w2 = invMass[far];
            double wSum = w1 + w2;
            if (wSum <= 0.0D) {
                continue;
            }
            double constraint = dist - minChord;
            double dl = (-constraint - safeAlpha * bendLambdas[i]) / (wSum + safeAlpha);
            bendLambdas[i] += dl;
            double nx = dx / dist;
            double ny = dy / dist;
            double nz = dz / dist;
            px[i] -= w1 * dl * nx;
            py[i] -= w1 * dl * ny;
            pz[i] -= w1 * dl * nz;
            px[far] += w2 * dl * nx;
            py[far] += w2 * dl * ny;
            pz[far] += w2 * dl * nz;
            int mid = i + 1;
            double wMid = invMass[mid];
            if (wMid > 0.0D) {
                double midPull = Math.min(0.25D, Math.abs(dl) * wMid * 0.5D);
                px[mid] += ((px[i] + px[far]) * 0.5D - px[mid]) * midPull;
                py[mid] += ((py[i] + py[far]) * 0.5D - py[mid]) * midPull;
                pz[mid] += ((pz[i] + pz[far]) * 0.5D - pz[mid]) * midPull;
            }
        }
    }

    /**
     * Returns the effective segment rest-length multiplier for primed {@code TENDON} strands,
     * contracting rest length to visibly tauten the tendon before snaring or whiplash.
     */
    public static double computePrimedRestLengthFactor(@Nullable HyphalMorphology morphology, boolean primed) {
        return (primed && morphology == HyphalMorphology.TENDON) ? PRIMED_TENDON_REST_LENGTH_FACTOR : 1.0D;
    }

    /**
     * Applies a smooth distal tropic curl impulse to the outer third of an unpinned strand tip
     * (thigmotropism toward solid support or photophobia away from bright light).
     */
    public static boolean applyDistalTropicCurl(
            Vec3[] pos,
            Vec3[] prevPos,
            @Nullable Vec3 tropicDirection,
            double strength,
            boolean pinStart,
            boolean pinEnd) {
        if (pos == null
                || prevPos == null
                || pos.length < MIN_NODE_COUNT
                || prevPos.length != pos.length
                || pinEnd
                || tropicDirection == null
                || !Double.isFinite(strength)
                || strength <= 1.0E-6D) {
            return false;
        }
        double lenSq = tropicDirection.lengthSqr();
        if (lenSq < 1.0E-6D) {
            return false;
        }
        Vec3 dir = tropicDirection.scale(1.0D / Math.sqrt(lenSq));
        double clampedStrength = Math.min(0.06D, strength);
        int startIdx = Math.max(pinStart ? 1 : 0, (pos.length * 2) / 3);
        int span = Math.max(1, pos.length - startIdx);
        for (int i = startIdx; i < pos.length; i++) {
            double weight = (double) (i - startIdx + 1) / (double) span;
            prevPos[i] = prevPos[i].subtract(dir.scale(clampedStrength * weight));
        }
        return true;
    }

    /**
     * Advances the damped Cosserat elastic torsion oscillator driven by excess segment strain
     * and primed {@code TENDON} contraction.
     */
    public static TwistState stepCosseratTwist(
            float angle,
            float velocity,
            double maxSegmentStrain,
            @Nullable HyphalMorphology morphology,
            boolean primedTendon,
            boolean cauterized) {
        float safeAngle = Float.isFinite(angle) ? angle : 0.0F;
        float safeVel = Float.isFinite(velocity) ? velocity : 0.0F;
        double safeStrain = Double.isFinite(maxSegmentStrain) ? maxSegmentStrain : 1.0D;
        double excessStrain = Math.max(0.0D, safeStrain - 1.0D);
        double morphScale = (morphology == HyphalMorphology.TENDON)
                ? 1.45D
                : (morphology == HyphalMorphology.ARTERIAL ? 0.85D : 0.55D);
        double targetTorque = excessStrain * 1.15D * morphScale + (primedTendon ? 0.28D : 0.0D);
        if (cauterized) {
            targetTorque *= 0.25D;
        }
        float nextVel = (safeVel + (float) (targetTorque - safeAngle * 0.14D)) * 0.82F;
        float nextAngle = Mth.clamp(safeAngle + nextVel, -MAX_COSSERAT_TWIST_RAD, MAX_COSSERAT_TWIST_RAD);
        if (Math.abs(nextAngle) < 1.0E-4F && Math.abs(nextVel) < 1.0E-4F) {
            return new TwistState(0.0F, 0.0F);
        }
        return new TwistState(nextAngle, nextVel);
    }

    /** Computes the proportional recoil impulse bonus released when severing a twisted strand. */
    public static double computeTwistSeverRecoilBonus(float twistAngle) {
        if (!Float.isFinite(twistAngle)) {
            return 0.0D;
        }
        return Mth.clamp(Math.abs(twistAngle) / MAX_COSSERAT_TWIST_RAD, 0.0F, 1.0F) * MAX_TWIST_SEVER_RECOIL_BONUS;
    }

    /** Helical twist angle incorporating dynamic Cosserat torsion while respecting reduced motion. */
    public static float helicalTwistAngle(
            float nodeProgress, @Nullable HyphalMorphology morphology, float dynamicTwistAngle, boolean reducedMotion) {
        float base = helicalTwistAngle(nodeProgress, morphology);
        if (reducedMotion || !Float.isFinite(dynamicTwistAngle)) {
            return base;
        }
        return base + dynamicTwistAngle * Mth.clamp(nodeProgress, 0.0F, 1.0F);
    }

    private static void relaxSegmentPass(
            double[] px,
            double[] py,
            double[] pz,
            double[] invMass,
            int n,
            double targetDist,
            boolean reversePass,
            boolean onlyWhenStretched) {
        for (int stepIdx = 0; stepIdx < n - 1; stepIdx++) {
            int i = reversePass ? (n - 2 - stepIdx) : stepIdx;
            double wSum = invMass[i] + invMass[i + 1];
            if (wSum <= 0.0D) {
                continue;
            }
            double dx = px[i + 1] - px[i];
            double dy = py[i + 1] - py[i];
            double dz = pz[i + 1] - pz[i];
            double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (dist < 1.0E-6D || (onlyWhenStretched && dist <= targetDist)) {
                continue;
            }
            double diff = (dist - targetDist) / dist;
            double wA = invMass[i] / wSum;
            double wB = invMass[i + 1] / wSum;
            px[i] += dx * diff * wA;
            py[i] += dy * diff * wA;
            pz[i] += dz * diff * wA;
            px[i + 1] -= dx * diff * wB;
            py[i + 1] -= dy * diff * wB;
            pz[i + 1] -= dz * diff * wB;
        }
    }
}
