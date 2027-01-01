package com.alex.mycelialmind.hive;

import com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity;
import com.alex.mycelialmind.colony.SovereignColonySavedData;
import com.alex.mycelialmind.entity.HyphalVeinEntity;
import com.alex.mycelialmind.registry.ModAttachments;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModParticles;
import com.alex.mycelialmind.util.perf.MycelialDirections;
import com.alex.mycelialmind.world.ChunkEpigeneticsData;
import com.alex.mycelialmind.world.PurificationZoneTracker;
import com.alex.mycelialmind.world.SynapticNodeType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Coordinates causal vascular root verification, tip-to-strand anastomosis,
 * local graph BFS nutrient reconciliation on sever/cauterize, and tropic lateral branching.
 */
public final class HyphalVascularNetwork {
    private static final double ANASTOMOSIS_LINK_RADIUS = 1.55D;
    private static final double ANASTOMOSIS_LINK_RADIUS_SQ = ANASTOMOSIS_LINK_RADIUS * ANASTOMOSIS_LINK_RADIUS;

    private HyphalVascularNetwork() {}

    /**
     * Checks whether {@code anchor} is backed by a primary vascular source:
     * a living fungal block, active Blind-Spot core, saturated epigenetic spore substrate,
     * or (when {@code allowRouteSaturation} is true) dense non-cauterized route traversal.
     */
    public static boolean isPrimaryRootSource(
            ServerLevel level,
            HiveMindSavedData hive,
            BlockPos anchor,
            boolean allowRouteSaturation,
            boolean symbiotic) {
        if (!level.isLoaded(anchor)) {
            return false;
        }
        if (!symbiotic && PurificationZoneTracker.get(level).isProtected(anchor)) {
            return false;
        }
        if (hasAdjacentFungalOrNodeEndpoint(level, hive, anchor, symbiotic)) {
            return true;
        }
        if (symbiotic && SovereignColonySavedData.get(level).findContainingColony(anchor) != null) {
            return true;
        }
        LevelChunk chunk = level.getChunkAt(anchor);
        if (chunk.hasData(ModAttachments.CHUNK_EPIGENETICS)) {
            ChunkEpigeneticsData epi = chunk.getData(ModAttachments.CHUNK_EPIGENETICS);
            if (epi.isCauterizedScar()) {
                return false;
            }
            if (epi.getSporeSaturation() >= 55.0F
                    && level.getBrightness(LightLayer.BLOCK, anchor) < HyphalPhysics.PHOTOPHOBIC_CAUTERIZE_LIGHT) {
                return true;
            }
        }
        if (!allowRouteSaturation) {
            return false;
        }
        if (level.getBrightness(LightLayer.BLOCK, anchor) >= HyphalPhysics.PHOTOPHOBIC_CAUTERIZE_LIGHT) {
            return false;
        }
        ChunkPos cp = new ChunkPos(anchor);
        return hive.getHyphalDensity(cp) >= HyphalAdaptiveArchitectureEngine.VEIN_GROWTH_THRESHOLD
                || hive.hasRootCandidateInChunk(cp, HyphalPhysics.getRootTraversalThreshold());
    }

    public static boolean hasAdjacentFungalOrNodeEndpoint(
            ServerLevel level, HiveMindSavedData hive, BlockPos pos, boolean symbiotic) {
        if (!level.isLoaded(pos)) {
            return false;
        }
        if (isFungalSourceCell(level, hive, pos, symbiotic)) {
            return true;
        }
        BlockPos.MutableBlockPos adj = new BlockPos.MutableBlockPos();
        for (Direction dir : MycelialDirections.ALL) {
            adj.setWithOffset(pos, dir);
            if (level.isLoaded(adj) && isFungalSourceCell(level, hive, adj, symbiotic)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isFungalSourceCell(
            ServerLevel level, HiveMindSavedData hive, BlockPos pos, boolean symbiotic) {
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();
        if (symbiotic) {
            return block == ModBlocks.SYMBIOTIC_NODE.get()
                    || block == ModBlocks.SOVEREIGN_NEXUS.get()
                    || block == ModBlocks.RECLAIMED_BLOOM.get();
        }
        if (hive.getBlindSpotSite(pos) != null) {
            return true;
        }
        if (level.getBlockEntity(pos) instanceof SynapticNodeBlockEntity node) {
            return node.getNodeType() != SynapticNodeType.SYMBIOTIC;
        }
        return block == ModBlocks.CREEPING_MYCELIUM.get()
                || block == ModBlocks.INCUBATOR_NODE.get()
                || block == ModBlocks.SPORE_BULB.get()
                || block == ModBlocks.SPORE_VENT.get()
                || block == ModBlocks.LUMINESCENT_AMBER_VEIN.get()
                || block == ModBlocks.ROOT_SAP_MOSS.get()
                || block == ModBlocks.MYCELIAL_STONE.get();
    }

    /**
     * Checks whether {@code strand}'s distal tip contacts another living strand of the same alignment
     * or a fungal/synaptic endpoint, forming an anastomosed vascular circuit.
     */
    public static boolean tryAnastomoseTip(ServerLevel level, HyphalVeinEntity strand) {
        if (strand.isRemoved() || !strand.hasRoot() || strand.isCauterized()) {
            return false;
        }
        BlockPos tip = strand.getTipAnchor();
        if (!level.isLoaded(tip)) {
            return false;
        }
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        boolean linked = false;

        if (!tip.equals(strand.getRootAnchor())
                && hasAdjacentFungalOrNodeEndpoint(level, hive, tip, strand.isSymbioticGraft())) {
            linked = true;
        }

        AABB search = new AABB(tip).inflate(ANASTOMOSIS_LINK_RADIUS + 0.5D);
        for (HyphalVeinEntity other : level.getEntitiesOfClass(HyphalVeinEntity.class, search)) {
            if (other == strand
                    || other.isRemoved()
                    || !other.hasRoot()
                    || other.isCauterized()
                    || other.isSymbioticGraft() != strand.isSymbioticGraft()) {
                continue;
            }
            if (other.touchesBlockPos(tip, ANASTOMOSIS_LINK_RADIUS)) {
                other.setAnastomosed(true);
                other.refreshMorphology(level);
                linked = true;
            }
        }

        if (linked) {
            strand.setAnastomosed(true);
            strand.refreshMorphology(level);
            Vec3 tipVec = HyphalVeinEntity.computeAnchorVec(level, tip);
            level.sendParticles(
                    ModParticles.SYNAPSE_SPARK.get(),
                    tipVec.x,
                    tipVec.y + 0.06D,
                    tipVec.z,
                    4,
                    0.1D,
                    0.06D,
                    0.1D,
                    0.01D);
        }
        return linked;
    }

    /**
     * Reconciles causal vascular nutrient flow across nearby strands via BFS:
     * orphaned branches lose {@code hasRoot} and wither, while anastomosed loops
     * connected to an alternative primary source remain fed.
     */
    public static void reconcileLocalConnectivity(ServerLevel level, BlockPos center, double radius) {
        List<HyphalVeinEntity> strands =
                level.getEntitiesOfClass(HyphalVeinEntity.class, new AABB(center).inflate(radius));
        strands.removeIf(HyphalVeinEntity::isRemoved);
        int m = strands.size();
        if (m == 0) {
            return;
        }

        HiveMindSavedData hive = HiveMindSavedData.get(level);
        boolean[] directPrimary = new boolean[m];
        int[] sourceNutrients = new int[m];
        boolean[] cauterized = new boolean[m];
        Vec3[][] allNodes = new Vec3[m][];

        for (int i = 0; i < m; i++) {
            HyphalVeinEntity s = strands.get(i);
            allNodes[i] = s.getNodePositions();
            cauterized[i] = s.isCauterized();

            boolean sym = s.isSymbioticGraft();
            boolean rootPinned = s.isPinStart() && HyphalVeinEntity.isAnchorSupported(level, s.getRootAnchor());
            boolean tipPinned = s.isPinEnd() && HyphalVeinEntity.isAnchorSupported(level, s.getTipAnchor());

            if (sym) {
                directPrimary[i] = s.hasRoot() && (rootPinned || tipPinned);
                sourceNutrients[i] = HyphalPhysics.MAX_NUTRIENT;
            } else if (!s.isSecondaryBranch()) {
                directPrimary[i] = s.hasRoot()
                        && (rootPinned
                                || (s.isAnastomosed()
                                        && tipPinned
                                        && hasAdjacentFungalOrNodeEndpoint(level, hive, s.getTipAnchor(), false)));
                sourceNutrients[i] = s.getNutrient();
            } else {
                boolean rootFungal =
                        rootPinned && hasAdjacentFungalOrNodeEndpoint(level, hive, s.getRootAnchor(), false);
                boolean tipFungal = tipPinned && hasAdjacentFungalOrNodeEndpoint(level, hive, s.getTipAnchor(), false);
                directPrimary[i] = s.hasRoot() && (rootFungal || tipFungal);
                sourceNutrients[i] = s.getNutrient();
            }
        }

        int[][] adjacency = buildLocalAdjacency(strands, allNodes);
        int[] resolved =
                HyphalPhysics.computeVascularNutrients(m, directPrimary, sourceNutrients, cauterized, adjacency);
        for (int i = 0; i < m; i++) {
            HyphalVeinEntity s = strands.get(i);
            if (!s.hasRoot()) {
                continue;
            }
            if (resolved[i] <= 0) {
                s.setHasRoot(false);
                s.setNutrient(0);
            } else {
                s.setNutrient(resolved[i]);
                s.refreshMorphology(level);
            }
        }
    }

    private static int[][] buildLocalAdjacency(List<HyphalVeinEntity> strands, Vec3[][] allNodes) {
        int m = strands.size();
        List<List<Integer>> adjList = new ArrayList<>(m);
        AABB[] broadBoxes = new AABB[m];
        for (int i = 0; i < m; i++) {
            adjList.add(new ArrayList<>());
            if (strands.get(i).hasRoot() && allNodes[i].length > 0) {
                broadBoxes[i] = computeExpandedBounds(allNodes[i]);
            }
        }
        for (int i = 0; i < m; i++) {
            AABB boxA = broadBoxes[i];
            if (boxA == null) {
                continue;
            }
            HyphalVeinEntity a = strands.get(i);
            Vec3[] nodesA = allNodes[i];
            for (int j = i + 1; j < m; j++) {
                AABB boxB = broadBoxes[j];
                if (boxB == null
                        || !boxA.intersects(boxB)
                        || a.isSymbioticGraft() != strands.get(j).isSymbioticGraft()) {
                    continue;
                }
                Vec3[] nodesB = allNodes[j];
                if (endpointsTouchNodes(nodesA, nodesB) || endpointsTouchNodes(nodesB, nodesA)) {
                    adjList.get(i).add(j);
                    adjList.get(j).add(i);
                }
            }
        }
        int[][] adjacency = new int[m][];
        for (int i = 0; i < m; i++) {
            List<Integer> list = adjList.get(i);
            adjacency[i] = new int[list.size()];
            for (int k = 0; k < list.size(); k++) {
                adjacency[i][k] = list.get(k);
            }
        }
        return adjacency;
    }

    private static AABB computeExpandedBounds(Vec3[] nodes) {
        double minX = nodes[0].x;
        double minY = nodes[0].y;
        double minZ = nodes[0].z;
        double maxX = minX;
        double maxY = minY;
        double maxZ = minZ;
        for (int i = 1; i < nodes.length; i++) {
            Vec3 p = nodes[i];
            if (p.x < minX) minX = p.x;
            if (p.y < minY) minY = p.y;
            if (p.z < minZ) minZ = p.z;
            if (p.x > maxX) maxX = p.x;
            if (p.y > maxY) maxY = p.y;
            if (p.z > maxZ) maxZ = p.z;
        }
        return new AABB(
                minX - ANASTOMOSIS_LINK_RADIUS,
                minY - ANASTOMOSIS_LINK_RADIUS,
                minZ - ANASTOMOSIS_LINK_RADIUS,
                maxX + ANASTOMOSIS_LINK_RADIUS,
                maxY + ANASTOMOSIS_LINK_RADIUS,
                maxZ + ANASTOMOSIS_LINK_RADIUS);
    }

    private static boolean endpointsTouchNodes(Vec3[] sourceNodes, Vec3[] targetNodes) {
        Vec3 start = sourceNodes[0];
        Vec3 end = sourceNodes[sourceNodes.length - 1];
        for (Vec3 node : targetNodes) {
            if (start.distanceToSqr(node) <= ANASTOMOSIS_LINK_RADIUS_SQ
                    || end.distanceToSqr(node) <= ANASTOMOSIS_LINK_RADIUS_SQ) {
                return true;
            }
        }
        return false;
    }

    /**
     * Emits a lateral {@code EXPLORATORY} branch from a nourished parent strand toward
     * the highest-scoring tropic neighbor cell.
     */
    public static boolean trySpawnLateralBranch(ServerLevel level, HiveMindSavedData hive, HyphalVeinEntity parent) {
        if (!parent.hasRoot() || parent.isCauterized() || parent.getNutrient() < 8 || parent.getNodeCount() < 5) {
            return false;
        }
        BlockPos origin = parent.getTipAnchor();
        ChunkPos cp = new ChunkPos(origin);
        List<HyphalVeinEntity> chunkStrands = HyphalSiegeDirector.getChunkHyphalStrands(level, cp);
        if (chunkStrands.size() >= HyphalPhysics.MAX_STRANDS_PER_CHUNK) {
            return false;
        }
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        if (tracker.isProtected(origin)) {
            return false;
        }

        BlockPos bestPos = null;
        double bestScore = 0.15D;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                BlockPos hint = origin.offset(dx, 0, dz);
                HyphalSiegeDirector.VeinPlacement placement =
                        HyphalSiegeDirector.resolveVeinPlacementForGround(level, hint);
                if (placement == null) {
                    continue;
                }
                BlockPos cand = placement.veinPos();
                if (!level.isLoaded(cand) || tracker.isProtected(cand) || parent.touchesBlockPos(cand, 0.85D)) {
                    continue;
                }
                double score = scoreWorldCandidate(level, hive, cand, parent.isSymbioticGraft(), chunkStrands);
                if (score > bestScore) {
                    bestScore = score;
                    bestPos = cand;
                }
            }
        }
        if (bestPos == null) {
            return false;
        }

        HyphalVeinEntity branch = new HyphalVeinEntity(level, origin, bestPos, 3, true, parent.getTurgor());
        branch.setSecondaryBranch(true);
        branch.setSymbioticGraft(parent.isSymbioticGraft());
        branch.setNutrient(Math.max(4, parent.getNutrient() - 2));
        branch.setMorphology(HyphalMorphology.EXPLORATORY);
        level.addFreshEntity(branch);
        tryAnastomoseTip(level, branch);
        return true;
    }

    public static double scoreWorldCandidate(
            ServerLevel level,
            HiveMindSavedData hive,
            BlockPos pos,
            boolean symbiotic,
            List<HyphalVeinEntity> nearbyStrands) {
        int light = level.getBrightness(LightLayer.BLOCK, pos);
        float sporeSat = 0.0F;
        boolean scar = false;
        LevelChunk chunk = level.getChunkAt(pos);
        if (chunk.hasData(ModAttachments.CHUNK_EPIGENETICS)) {
            ChunkEpigeneticsData epi = chunk.getData(ModAttachments.CHUNK_EPIGENETICS);
            sporeSat = epi.getSporeSaturation();
            scar = epi.isCauterizedScar();
        }
        boolean nearAnastomosis = false;
        for (HyphalVeinEntity other : nearbyStrands) {
            if (!other.isRemoved()
                    && other.hasRoot()
                    && !other.isCauterized()
                    && other.isSymbioticGraft() == symbiotic
                    && other.touchesBlockPos(pos, ANASTOMOSIS_LINK_RADIUS)) {
                nearAnastomosis = true;
                break;
            }
        }
        int traversals = hive.getBlockTraversalsInChunk(new ChunkPos(pos)).getOrDefault(pos.below(), 0);
        boolean moist =
                level.isRainingAt(pos) || !level.getFluidState(pos.below()).isEmpty();
        return HyphalPhysics.scoreTropicCandidate(traversals, sporeSat, nearAnastomosis, moist, light, scar);
    }

    /**
     * Relays a completed {@code ARTERIAL} peristaltic bolus to connected/nearby strands:
     * rehydrates and nourishes live strands (boosting {@code EXPLORATORY} growth), and infuses
     * cauterized strands when 2+ healthy arteries converge outside a cauterized epigenetic scar.
     */
    public static int relayArterialBolus(ServerLevel level, HyphalVeinEntity source, Vec3 tipVec) {
        List<HyphalVeinEntity> nearby =
                level.getEntitiesOfClass(HyphalVeinEntity.class, new AABB(tipVec, tipVec).inflate(2.2D));
        int relayed = 0;
        for (HyphalVeinEntity other : nearby) {
            if (other == source
                    || other.isRemoved()
                    || !other.hasRoot()
                    || other.isSymbioticGraft() != source.isSymbioticGraft()) {
                continue;
            }
            if (!other.isCauterized()) {
                other.setTurgor(Math.min(1.0F, other.getTurgor() + 0.12F));
                other.setNutrient(Math.min(HyphalPhysics.MAX_NUTRIENT, other.getNutrient() + 2));
                if (other.getMorphology() == HyphalMorphology.EXPLORATORY) {
                    other.grantArterialGrowthBoost(level.getGameTime() + 80L);
                }
                relayed++;
            } else {
                int convergingArteries = countConvergingHealthyArteries(level, other, tipVec);
                LevelChunk chunk = level.getChunkAt(other.blockPosition());
                boolean scarred = chunk.hasData(ModAttachments.CHUNK_EPIGENETICS)
                        && chunk.getData(ModAttachments.CHUNK_EPIGENETICS).isCauterizedScar();
                other.receiveArterialPurgeInfusion(level, convergingArteries, scarred);
                relayed++;
            }
        }
        return relayed;
    }

    private static int countConvergingHealthyArteries(ServerLevel level, HyphalVeinEntity target, Vec3 tipVec) {
        Vec3 mid = target.getMidpointNode();
        AABB box = new AABB(
                        Math.min(mid.x, tipVec.x),
                        Math.min(mid.y, tipVec.y),
                        Math.min(mid.z, tipVec.z),
                        Math.max(mid.x, tipVec.x),
                        Math.max(mid.y, tipVec.y),
                        Math.max(mid.z, tipVec.z))
                .inflate(2.4D);
        int count = 0;
        for (HyphalVeinEntity candidate : level.getEntitiesOfClass(HyphalVeinEntity.class, box)) {
            if (candidate != target
                    && !candidate.isRemoved()
                    && candidate.hasRoot()
                    && !candidate.isCauterized()
                    && candidate.getMorphology() == HyphalMorphology.ARTERIAL
                    && candidate.isSymbioticGraft() == target.isSymbioticGraft()) {
                count++;
            }
        }
        return count;
    }
}
