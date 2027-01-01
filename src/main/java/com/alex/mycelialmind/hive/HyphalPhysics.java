package com.alex.mycelialmind.hive;

import com.alex.mycelialmind.config.MycelialConfig;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

/**
 * Pure, world-independent physics and topology primitives for literal-trail Hyphal Veins:
 * 3D Bresenham/supercover interpolation (preserving diagonal steps), root-node thresholding,
 * 0-15 nutrient attenuation, traffic-based thickening, and bitmask encoding for diagonals/faces.
 */
public final class HyphalPhysics {
    public static final int DEFAULT_ROOT_TRAVERSAL_THRESHOLD = 10;
    public static final int DEFAULT_GROWTH_INTERVAL_TICKS = 20;
    public static final int WITHER_INTERVAL_TICKS = 20;
    public static final int MAX_NUTRIENT = 15;
    public static final int INITIAL_SPROUT_NUTRIENT = 3;
    public static final int MIN_ACTIVE_GROWTH_NUTRIENT = 5;
    public static final int DORMANT_NUTRIENT_FLOOR = 1;
    public static final int TRAFFIC_FEED_NORMAL = 2;
    public static final int TRAFFIC_FEED_CROUCH = 1;
    public static final double TRAFFIC_FEED_RADIUS = 3.5D;
    public static final long NUTRIENT_STALE_TICKS = 600L;
    public static final long NUTRIENT_DECAY_INTERVAL_TICKS = 200L;
    public static final long ABANDONMENT_WITHER_TICKS = 6000L;
    public static final int CHARGED_NUTRIENT_THRESHOLD = 8;
    public static final int DEFAULT_MAX_TRAIL_POINTS_PER_CHUNK = 64;
    public static final int MAX_TRAVERSAL_ENTRIES_PER_CHUNK = 256;
    public static final int MAX_SUPERCOVER_STEPS = 16;
    public static final int MAX_STRANDS_PER_CHUNK = 8;

    // Entity organic drag/boost constants
    public static final float MYCELIAL_MOB_SPEED_BOOST = 1.10F;

    // Mechanical/seismic wave propagation constants
    public static final int WAVE_STEP_TICKS = 2;
    public static final float WAVE_MIN_AMPLITUDE = 0.08F;
    public static final float WAVE_DECAY_PER_HOP = 0.78F;
    public static final float WAVE_EXPLOSION_DETACH_THRESHOLD = 0.65F;
    public static final long WAVE_COOLDOWN_TICKS = 6L;

    // Internal fluid turgor / pressure constants
    public static final float HIGH_TURGOR_SPRAY_THRESHOLD = 0.65F;
    public static final int PHOTOPHOBIC_CAUTERIZE_LIGHT = 13;
    public static final int MORPHOLOGY_HYSTERESIS_STEPS = 2;
    public static final int TENDON_PRIMED_TICKS = 80;
    public static final int DUAL_ARTERY_PURGE_INFUSIONS = 3;
    public static final float SPORANGIAL_HARVEST_THRESHOLD = 0.65F;
    public static final float SPORANGIAL_MATURATION_STEP = 0.005F;
    public static final double TENDON_WHIPLASH_RADIUS = 1.8D;
    public static final float TENDON_WHIPLASH_DAMAGE = 3.0F;
    public static final float CHITIN_BOOTS_RESIDUAL_DRAG = 0.50F;

    // Diagonal connection bitmask (horizontal plane: X/Z)
    public static final byte DIAG_NE = 1 << 0; // +X, -Z
    public static final byte DIAG_NW = 1 << 1; // -X, -Z
    public static final byte DIAG_SE = 1 << 2; // +X, +Z
    public static final byte DIAG_SW = 1 << 3; // -X, +Z
    public static final byte ALL_DIAGONALS_MASK = DIAG_NE | DIAG_NW | DIAG_SE | DIAG_SW;

    // Attached surface bitmask (direction from vein block toward the supporting solid face)
    public static final byte FACE_DOWN = 1 << 0;
    public static final byte FACE_NORTH = 1 << 1;
    public static final byte FACE_EAST = 1 << 2;
    public static final byte FACE_SOUTH = 1 << 3;
    public static final byte FACE_WEST = 1 << 4;
    public static final byte FACE_UP = 1 << 5;
    public static final byte ALL_FACES_MASK = FACE_DOWN | FACE_NORTH | FACE_EAST | FACE_SOUTH | FACE_WEST | FACE_UP;

    private HyphalPhysics() {}

    public static int getRootTraversalThreshold() {
        return MycelialConfig.SPEC.isLoaded()
                ? MycelialConfig.ROOT_TRAVERSAL_THRESHOLD.get()
                : DEFAULT_ROOT_TRAVERSAL_THRESHOLD;
    }

    public static int getGrowthIntervalTicks() {
        return MycelialConfig.SPEC.isLoaded()
                ? MycelialConfig.GROWTH_INTERVAL_TICKS.get()
                : DEFAULT_GROWTH_INTERVAL_TICKS;
    }

    public static int getMaxTrailPointsPerChunk() {
        return MycelialConfig.SPEC.isLoaded()
                ? MycelialConfig.MAX_TRAIL_POINTS_PER_CHUNK.get()
                : DEFAULT_MAX_TRAIL_POINTS_PER_CHUNK;
    }

    /**
     * Computes a 3D Bresenham line between {@code a} and {@code b} without gaps (26-connected),
     * taking diagonal steps directly instead of L-shaped cardinal detours.
     * Distances beyond 16 blocks horizontally or vertically are treated as teleports and not interpolated.
     */
    public static List<BlockPos> supercoverLine(@Nullable BlockPos a, @Nullable BlockPos b, int maxSteps) {
        if (a == null) {
            return List.of();
        }
        if (b == null) {
            return List.of(a.immutable());
        }
        int dxRaw = b.getX() - a.getX();
        int dyRaw = b.getY() - a.getY();
        int dzRaw = b.getZ() - a.getZ();
        if ((dxRaw * dxRaw + dzRaw * dzRaw) > 256 || Math.abs(dyRaw) > 16) {
            return List.of(a.immutable());
        }

        int cappedSteps = Math.max(1, maxSteps);
        List<BlockPos> result = new ArrayList<>();
        int x = a.getX();
        int y = a.getY();
        int z = a.getZ();
        result.add(new BlockPos(x, y, z));
        if (dxRaw == 0 && dyRaw == 0 && dzRaw == 0) {
            return result;
        }

        int dx = Math.abs(dxRaw);
        int dy = Math.abs(dyRaw);
        int dz = Math.abs(dzRaw);
        int sx = Integer.compare(dxRaw, 0);
        int sy = Integer.compare(dyRaw, 0);
        int sz = Integer.compare(dzRaw, 0);

        int steps = 0;
        if (dx >= dy && dx >= dz) {
            int p1 = 2 * dy - dx;
            int p2 = 2 * dz - dx;
            while (x != b.getX() && steps < cappedSteps) {
                x += sx;
                if (p1 >= 0) {
                    y += sy;
                    p1 -= 2 * dx;
                }
                if (p2 >= 0) {
                    z += sz;
                    p2 -= 2 * dx;
                }
                p1 += 2 * dy;
                p2 += 2 * dz;
                result.add(new BlockPos(x, y, z));
                steps++;
            }
        } else if (dy >= dx && dy >= dz) {
            int p1 = 2 * dx - dy;
            int p2 = 2 * dz - dy;
            while (y != b.getY() && steps < cappedSteps) {
                y += sy;
                if (p1 >= 0) {
                    x += sx;
                    p1 -= 2 * dy;
                }
                if (p2 >= 0) {
                    z += sz;
                    p2 -= 2 * dy;
                }
                p1 += 2 * dx;
                p2 += 2 * dz;
                result.add(new BlockPos(x, y, z));
                steps++;
            }
        } else {
            int p1 = 2 * dy - dz;
            int p2 = 2 * dx - dz;
            while (z != b.getZ() && steps < cappedSteps) {
                z += sz;
                if (p1 >= 0) {
                    y += sy;
                    p1 -= 2 * dz;
                }
                if (p2 >= 0) {
                    x += sx;
                    p2 -= 2 * dz;
                }
                p1 += 2 * dy;
                p2 += 2 * dx;
                result.add(new BlockPos(x, y, z));
                steps++;
            }
        }
        return result;
    }

    public static boolean isRootCandidate(int traversals) {
        return isRootCandidate(traversals, getRootTraversalThreshold());
    }

    public static boolean isRootCandidate(int traversals, int threshold) {
        return traversals >= Math.max(1, threshold);
    }

    public static int nextNutrient(int maxNeighborNutrient, boolean isRoot) {
        if (isRoot) {
            return MAX_NUTRIENT;
        }
        int clampedNeighbor = Math.max(0, Math.min(MAX_NUTRIENT, maxNeighborNutrient));
        return Math.max(0, clampedNeighbor - 1);
    }

    public static int strengthForTraversals(int count) {
        if (count < 10) {
            return 0;
        }
        if (count < 18) {
            return 1;
        }
        if (count < 30) {
            return 2;
        }
        return 3;
    }

    public static int computeTrafficFedNutrient(int currentNutrient, boolean isCrouching) {
        int clamped = Mth.clamp(currentNutrient, 0, MAX_NUTRIENT);
        int gain = isCrouching ? TRAFFIC_FEED_CROUCH : TRAFFIC_FEED_NORMAL;
        return Math.min(MAX_NUTRIENT, clamped + gain);
    }

    public static int computeDecayedTrafficNutrient(int currentNutrient, long ticksSinceLastFed) {
        int clamped = Mth.clamp(currentNutrient, 0, MAX_NUTRIENT);
        if (clamped <= DORMANT_NUTRIENT_FLOOR || ticksSinceLastFed < NUTRIENT_STALE_TICKS) {
            return clamped;
        }
        return Math.max(DORMANT_NUTRIENT_FLOOR, clamped - 1);
    }

    public static boolean shouldWitherFromAbandonment(
            long ticksSinceLastFed, boolean symbioticGraft, boolean anastomosed) {
        if (symbioticGraft || ticksSinceLastFed < ABANDONMENT_WITHER_TICKS) {
            return false;
        }
        return !anastomosed || ticksSinceLastFed >= ABANDONMENT_WITHER_TICKS * 2L;
    }

    public static boolean chargedForNutrient(int nutrient) {
        return nutrient >= CHARGED_NUTRIENT_THRESHOLD;
    }

    public static byte diagonalBit(int dx, int dz) {
        if (dx == 1 && dz == -1) {
            return DIAG_NE;
        }
        if (dx == -1 && dz == -1) {
            return DIAG_NW;
        }
        if (dx == 1 && dz == 1) {
            return DIAG_SE;
        }
        if (dx == -1 && dz == 1) {
            return DIAG_SW;
        }
        return 0;
    }

    public static byte oppositeDiagonalBit(int dx, int dz) {
        return diagonalBit(-dx, -dz);
    }

    public static int diagonalDx(byte bit) {
        return bit == DIAG_NE || bit == DIAG_SE ? 1 : (bit == DIAG_NW || bit == DIAG_SW ? -1 : 0);
    }

    public static int diagonalDz(byte bit) {
        return bit == DIAG_SE || bit == DIAG_SW ? 1 : (bit == DIAG_NE || bit == DIAG_NW ? -1 : 0);
    }

    public static byte faceBit(Direction attachDir) {
        return switch (attachDir) {
            case DOWN -> FACE_DOWN;
            case NORTH -> FACE_NORTH;
            case EAST -> FACE_EAST;
            case SOUTH -> FACE_SOUTH;
            case WEST -> FACE_WEST;
            case UP -> FACE_UP;
        };
    }

    public static byte effectiveFaces(byte faces) {
        return (faces & ALL_FACES_MASK) == 0 ? FACE_DOWN : (byte) (faces & ALL_FACES_MASK);
    }

    public static boolean hasFace(byte faces, byte bit) {
        return (effectiveFaces(faces) & bit) != 0;
    }

    /**
     * Computes horizontal movement multiplier when an entity steps through a Hyphal Vein.
     * Mycelial mobs receive a 1.10x surge; non-mycelial entities are slowed on dense (STRENGTH 2-3)
     * veins amplified by turgor, with 50% penalty mitigation for Chitin Boots or crouching.
     */
    public static float computeEntityDragFactor(
            int strength, float turgor, boolean isMycelialMob, boolean wearingChitinBoots, boolean isCrouching) {
        if (isMycelialMob) {
            return MYCELIAL_MOB_SPEED_BOOST;
        }
        if (strength < 2) {
            return 1.0F;
        }
        float safeTurgor = Float.isFinite(turgor) ? Math.max(0.0F, Math.min(1.0F, turgor)) : 0.0F;
        float baseDrag = strength >= 3 ? 0.72F : 0.84F;
        float drag = Math.max(0.50F, baseDrag - 0.06F * safeTurgor);
        if (wearingChitinBoots || isCrouching) {
            drag = 1.0F - (1.0F - drag) * CHITIN_BOOTS_RESIDUAL_DRAG;
        }
        return drag;
    }

    public static float nextWaveAmplitude(float incomingAmplitude) {
        if (!Float.isFinite(incomingAmplitude) || incomingAmplitude <= 0.0F) {
            return 0.0F;
        }
        float decayed = incomingAmplitude * WAVE_DECAY_PER_HOP;
        return decayed < WAVE_MIN_AMPLITUDE ? 0.0F : decayed;
    }

    public static boolean shouldDetachFromWave(float waveAmplitude, int strength, float turgor) {
        return shouldDetachFromWave(waveAmplitude, strength, turgor, HyphalMorphology.ARTERIAL);
    }

    public static boolean shouldDetachFromWave(
            float waveAmplitude, int strength, float turgor, @Nullable HyphalMorphology morphology) {
        float safeAmp = Float.isFinite(waveAmplitude) ? waveAmplitude : 0.0F;
        float safeTurgor = Float.isFinite(turgor) ? turgor : 0.0F;
        HyphalMorphology safeMorph = morphology != null ? morphology : HyphalMorphology.ARTERIAL;
        float threshold = safeMorph.waveDetachVulnerability();
        return switch (safeMorph) {
            case EXPLORATORY -> safeAmp >= threshold && strength <= 1 && safeTurgor < 0.60F;
            case ARTERIAL -> safeAmp >= threshold && strength == 0 && safeTurgor < 0.45F;
            case TENDON -> safeAmp >= threshold && strength == 0 && safeTurgor < 0.30F;
            case SPORANGIAL -> safeAmp >= threshold && strength <= 1 && safeTurgor < 0.50F;
        };
    }

    public record MorphologyTransition(
            HyphalMorphology active, @Nullable HyphalMorphology pending, int pendingCount, boolean changed) {}

    public static MorphologyTransition stepMorphologyHysteresis(
            HyphalMorphology current,
            @Nullable HyphalMorphology pending,
            int pendingCount,
            HyphalMorphology target,
            boolean immediate) {
        HyphalMorphology safeCurrent = current != null ? current : HyphalMorphology.EXPLORATORY;
        HyphalMorphology safeTarget = target != null ? target : HyphalMorphology.EXPLORATORY;
        if (safeTarget == safeCurrent) {
            return new MorphologyTransition(safeCurrent, null, 0, false);
        }
        if (immediate) {
            return new MorphologyTransition(safeTarget, null, 0, true);
        }
        if (pending == safeTarget) {
            int nextCount = Math.max(0, pendingCount) + 1;
            if (nextCount >= MORPHOLOGY_HYSTERESIS_STEPS) {
                return new MorphologyTransition(safeTarget, null, 0, true);
            }
            return new MorphologyTransition(safeCurrent, safeTarget, nextCount, false);
        }
        return new MorphologyTransition(safeCurrent, safeTarget, 1, false);
    }

    public static boolean canTendonResistHit(
            HyphalMorphology morphology,
            boolean symbioticGraft,
            boolean cauterized,
            float damageAmount,
            boolean isSeveringTool) {
        return morphology == HyphalMorphology.TENDON
                && !symbioticGraft
                && !cauterized
                && damageAmount < 3.0F
                && !isSeveringTool;
    }

    public static int computeSeverBiomassBonus(
            HyphalMorphology morphology, boolean hasRoot, boolean cauterized, float turgor, boolean isSeveringTool) {
        if (morphology == HyphalMorphology.ARTERIAL
                && hasRoot
                && !cauterized
                && isPressurizedForSpray(turgor)
                && isSeveringTool) {
            return 1;
        }
        return 0;
    }

    public static boolean canPurgeCauterization(
            int convergingArterialCount, int infusionCycles, boolean chunkCauterizedScar) {
        return !chunkCauterizedScar && convergingArterialCount >= 2 && infusionCycles >= DUAL_ARTERY_PURGE_INFUSIONS;
    }

    public static float computeArterialGrowthIntervalFactor(boolean arterialFed) {
        return arterialFed ? (1.0F / 1.35F) : 1.0F;
    }

    public static boolean canHarvestSporangialSac(
            HyphalMorphology morphology,
            boolean hasRoot,
            boolean cauterized,
            float sporangialCharge,
            boolean isShears) {
        return morphology == HyphalMorphology.SPORANGIAL
                && hasRoot
                && !cauterized
                && isShears
                && Float.isFinite(sporangialCharge)
                && sporangialCharge >= SPORANGIAL_HARVEST_THRESHOLD;
    }

    public static boolean canBurstSporangialCloud(
            HyphalMorphology morphology, boolean hasRoot, boolean cauterized, float sporangialCharge) {
        return morphology == HyphalMorphology.SPORANGIAL
                && hasRoot
                && !cauterized
                && Float.isFinite(sporangialCharge)
                && sporangialCharge >= 0.999F;
    }

    public static float computeTendonWhiplashDamage(
            HyphalMorphology morphology, boolean cauterized, boolean symbioticGraft, double tensionRatio) {
        if (morphology == HyphalMorphology.TENDON
                && !cauterized
                && !symbioticGraft
                && Double.isFinite(tensionRatio)
                && tensionRatio > morphology.maxTensionRatio()) {
            return TENDON_WHIPLASH_DAMAGE;
        }
        return 0.0F;
    }

    public static float computeTurgor(int nutrient, boolean inRainOrWaterNearby, boolean nearHeatOrNether) {
        int clampedNutrient = Math.max(0, Math.min(MAX_NUTRIENT, nutrient));
        float turgor = (clampedNutrient / (float) MAX_NUTRIENT) * 0.70F;
        if (inRainOrWaterNearby) {
            turgor += 0.25F;
        }
        if (nearHeatOrNether) {
            turgor -= 0.35F;
        }
        return Math.max(0.0F, Math.min(1.0F, turgor));
    }

    public static boolean isPressurizedForSpray(float turgor) {
        return Float.isFinite(turgor) && turgor >= HIGH_TURGOR_SPRAY_THRESHOLD;
    }

    /**
     * Evaluates a growth candidate using chemotropism (trail traffic), epigenetic spore saturation,
     * anastomosis attraction, hydrotropism, negative phototropism, and thermal/scar repulsion.
     */
    public static double scoreTropicCandidate(
            int trailTraversals,
            float sporeSaturation,
            boolean nearAnastomosisTarget,
            boolean moist,
            int blockLight,
            boolean nearHeatOrScar) {
        if (blockLight >= PHOTOPHOBIC_CAUTERIZE_LIGHT || nearHeatOrScar) {
            return -10.0D;
        }
        double safeSpore = Float.isFinite(sporeSaturation) ? Mth.clamp(sporeSaturation / 100.0F, 0.0F, 1.0F) : 0.0D;
        double chemo = Math.min(0.55D, Math.max(0, trailTraversals) * 0.08D);
        double spore = safeSpore * 0.30D;
        double anastomosis = nearAnastomosisTarget ? 0.45D : 0.0D;
        double hydro = moist ? 0.15D : 0.0D;
        double photo = blockLight >= 9 ? -0.35D * ((blockLight - 8) / 4.0D) : (blockLight <= 4 ? 0.12D : 0.0D);
        return chemo + spore + anastomosis + hydro + photo;
    }

    /** Resolves dynamic strand morphology from vascular connectivity, span, strength, and doctrine. */
    public static HyphalMorphology resolveMorphology(
            boolean pinStart,
            boolean pinEnd,
            boolean anastomosed,
            boolean feedsNodeOrOutbreak,
            boolean symbioticGraft,
            int effectiveStrength,
            int nutrient,
            float turgor,
            double spanDistance,
            boolean siegeDoctrine) {
        return resolveMorphology(
                pinStart,
                pinEnd,
                anastomosed,
                feedsNodeOrOutbreak,
                symbioticGraft,
                effectiveStrength,
                nutrient,
                turgor,
                spanDistance,
                siegeDoctrine ? HiveDoctrine.SIEGE_ASSAULT : HiveDoctrine.FORAGING,
                0.0F,
                0.0F);
    }

    /** Resolves dynamic strand morphology with full HiveDoctrine and chunk epigenetic bias. */
    public static HyphalMorphology resolveMorphology(
            boolean pinStart,
            boolean pinEnd,
            boolean anastomosed,
            boolean feedsNodeOrOutbreak,
            boolean symbioticGraft,
            int effectiveStrength,
            int nutrient,
            float turgor,
            double spanDistance,
            @Nullable HiveDoctrine doctrine,
            float chunkSporeSaturation,
            float chunkPurificationTrauma) {
        return resolveMorphology(
                pinStart,
                pinEnd,
                anastomosed,
                feedsNodeOrOutbreak,
                symbioticGraft,
                effectiveStrength,
                nutrient,
                turgor,
                spanDistance,
                doctrine,
                chunkSporeSaturation,
                chunkPurificationTrauma,
                false);
    }

    /** Resolves dynamic strand morphology including SPORANGIAL fertile anchors and saturation. */
    public static HyphalMorphology resolveMorphology(
            boolean pinStart,
            boolean pinEnd,
            boolean anastomosed,
            boolean feedsNodeOrOutbreak,
            boolean symbioticGraft,
            int effectiveStrength,
            int nutrient,
            float turgor,
            double spanDistance,
            @Nullable HiveDoctrine doctrine,
            float chunkSporeSaturation,
            float chunkPurificationTrauma,
            boolean nearSporangialAnchor) {
        HiveDoctrine safeDoc = doctrine != null ? doctrine : HiveDoctrine.FORAGING;
        float safeSpore = Float.isFinite(chunkSporeSaturation) ? Math.max(0.0F, chunkSporeSaturation) : 0.0F;
        float safeTrauma = Float.isFinite(chunkPurificationTrauma) ? Math.max(0.0F, chunkPurificationTrauma) : 0.0F;
        if (pinStart
                && pinEnd
                && nutrient >= 12
                && turgor >= 0.75F
                && (nearSporangialAnchor || safeSpore >= 50.0F)
                && !anastomosed
                && !feedsNodeOrOutbreak
                && safeDoc != HiveDoctrine.SIEGE_ASSAULT) {
            return HyphalMorphology.SPORANGIAL;
        }
        if (symbioticGraft || anastomosed || feedsNodeOrOutbreak) {
            return HyphalMorphology.ARTERIAL;
        }
        if (safeDoc == HiveDoctrine.RECOVERY
                && pinStart
                && pinEnd
                && nutrient >= 9
                && turgor >= 0.55F
                && effectiveStrength >= 1) {
            return HyphalMorphology.ARTERIAL;
        }
        if (pinStart
                && pinEnd
                && effectiveStrength >= 2
                && (safeDoc == HiveDoctrine.SIEGE_ASSAULT
                        || (safeDoc == HiveDoctrine.ADAPTIVE_HUNT && (spanDistance >= 3.8D || safeTrauma >= 25.0F))
                        || spanDistance >= 4.5D
                        || effectiveStrength >= 3
                        || safeTrauma >= 40.0F)) {
            return HyphalMorphology.TENDON;
        }
        if (pinStart
                && pinEnd
                && nutrient >= 12
                && turgor >= 0.72F
                && effectiveStrength >= 2
                && safeDoc != HiveDoctrine.SIEGE_ASSAULT
                && spanDistance < 4.5D) {
            return HyphalMorphology.ARTERIAL;
        }
        return HyphalMorphology.EXPLORATORY;
    }

    /**
     * Propagates vascular nutrients across a local strand graph via BFS from primary sources.
     * Cauterized strands seal off downstream nutrient relay; unreachable branches receive 0.
     */
    public static int[] computeVascularNutrients(
            int strandCount, boolean[] directPrimarySource, boolean[] cauterized, int[][] adjacency) {
        int[] defaultSources = new int[Math.max(0, strandCount)];
        java.util.Arrays.fill(defaultSources, MAX_NUTRIENT);
        return computeVascularNutrients(strandCount, directPrimarySource, defaultSources, cauterized, adjacency);
    }

    /**
     * Propagates vascular nutrients across a local strand graph via BFS from primary sources,
     * seeding each primary source with its current traffic-fed nutrient level.
     */
    public static int[] computeVascularNutrients(
            int strandCount,
            boolean[] directPrimarySource,
            int[] sourceNutrients,
            boolean[] cauterized,
            int[][] adjacency) {
        if (strandCount <= 0
                || directPrimarySource == null
                || sourceNutrients == null
                || cauterized == null
                || adjacency == null
                || directPrimarySource.length < strandCount
                || sourceNutrients.length < strandCount
                || cauterized.length < strandCount
                || adjacency.length < strandCount) {
            return new int[0];
        }
        int[] nutrients = new int[strandCount];
        Queue<Integer> queue = new ArrayDeque<>();
        for (int i = 0; i < strandCount; i++) {
            if (directPrimarySource[i]) {
                nutrients[i] = Mth.clamp(sourceNutrients[i], 0, MAX_NUTRIENT);
                if (!cauterized[i] && nutrients[i] > 0) {
                    queue.add(i);
                }
            }
        }
        while (!queue.isEmpty()) {
            int u = queue.poll();
            int nextNutrient = Math.max(0, nutrients[u] - 2);
            if (nextNutrient <= 0) {
                continue;
            }
            int[] neighbors = adjacency[u];
            if (neighbors == null) {
                continue;
            }
            for (int v : neighbors) {
                if (v < 0 || v >= strandCount || v == u) {
                    continue;
                }
                if (nextNutrient > nutrients[v]) {
                    nutrients[v] = nextNutrient;
                    if (!cauterized[v]) {
                        queue.add(v);
                    }
                }
            }
        }
        return nutrients;
    }

    /** Morphology- and symbiotic-graft-aware horizontal movement multiplier. */
    public static float computeEntityDragFactor(
            int strength,
            float turgor,
            HyphalMorphology morphology,
            boolean symbioticGraft,
            boolean isMycelialMob,
            boolean isColonyAlly,
            boolean wearingChitinBoots,
            boolean isCrouching) {
        HyphalMorphology safeMorph = morphology != null ? morphology : HyphalMorphology.EXPLORATORY;
        if (symbioticGraft) {
            return (isColonyAlly || wearingChitinBoots) ? 1.10F : 1.0F;
        }
        if (isMycelialMob) {
            return safeMorph.mycelialSpeedBoost();
        }
        if (strength < 2 && safeMorph != HyphalMorphology.TENDON) {
            return 1.0F;
        }
        float safeTurgor = Float.isFinite(turgor) ? Math.max(0.0F, Math.min(1.0F, turgor)) : 0.0F;
        float baseDrag =
                safeMorph == HyphalMorphology.TENDON ? safeMorph.bareDragBase() : (strength >= 3 ? 0.72F : 0.84F);
        float drag = Math.max(0.48F, baseDrag - 0.06F * safeTurgor);
        if (wearingChitinBoots || isCrouching) {
            drag = 1.0F - (1.0F - drag) * CHITIN_BOOTS_RESIDUAL_DRAG;
        }
        return drag;
    }
}
