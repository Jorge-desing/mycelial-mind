package com.alex.mycelialmind.world;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.config.MycelialConfig;
import com.alex.mycelialmind.hive.HiveProgressionTier;
import com.alex.mycelialmind.hive.StructureAssimilationEngine;
import com.alex.mycelialmind.registry.ModAttachments;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModItems;
import com.alex.mycelialmind.world.structure.EndSpireStructure;
import com.alex.mycelialmind.world.structure.HiveSanctumStructure;
import com.alex.mycelialmind.world.structure.NetherBreachStructure;
import com.alex.mycelialmind.world.structure.StructureProgressionPolicy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import org.apache.commons.statistics.descriptive.Quantile;
import org.jgrapht.alg.connectivity.ConnectivityInspector;
import org.jgrapht.graph.DefaultEdge;
import org.jgrapht.graph.SimpleGraph;

/**
 * Optional advanced terrain generation auditor for Mycelial Mind.
 * Measures outbreak/hive density, nearest-neighbor spacing, synaptic network
 * connectivity, SurfaceHive structural integrity, and hive_sanctum Jigsaw grid
 * spacing, emitting both compact AI-friendly telemetry and structured JSON.
 */
public final class WorldgenAuditEngine {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final DateTimeFormatter FILE_TS =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC);

    public static final ResourceKey<StructureSet> HIVE_SANCTUM_SET = ResourceKey.create(
            Registries.STRUCTURE_SET, ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "hive_sanctum"));

    private WorldgenAuditEngine() {}

    public record DistanceStats(int count, double min, double mean, double p50, double p90, double max) {
        public static DistanceStats empty() {
            return new DistanceStats(0, 0.0, 0.0, 0.0, 0.0, 0.0);
        }

        public JsonObject toJson() {
            JsonObject obj = new JsonObject();
            obj.addProperty("count", count);
            obj.addProperty("min", round1(min));
            obj.addProperty("mean", round1(mean));
            obj.addProperty("p50", round1(p50));
            obj.addProperty("p90", round1(p90));
            obj.addProperty("max", round1(max));
            return obj;
        }
    }

    public record NetworkStats(
            int totalNodes,
            int activeLinks,
            int connectedComponents,
            int largestClusterSize,
            int isolatedNodes,
            double isolationRatio) {
        public JsonObject toJson() {
            JsonObject obj = new JsonObject();
            obj.addProperty("total_nodes", totalNodes);
            obj.addProperty("active_links", activeLinks);
            obj.addProperty("connected_components", connectedComponents);
            obj.addProperty("largest_cluster_size", largestClusterSize);
            obj.addProperty("isolated_nodes", isolatedNodes);
            obj.addProperty("isolation_ratio", round3(isolationRatio));
            return obj;
        }
    }

    public record HiveIntegrityReport(
            BlockPos origin,
            int mycelialStoneCount,
            int creepingMyceliumCount,
            boolean hasIncubator,
            boolean hasSentinel,
            boolean hasChestWithExpectedLoot,
            boolean trackerRegistered,
            boolean valid) {
        public JsonObject toJson() {
            JsonObject obj = new JsonObject();
            obj.addProperty("x", origin.getX());
            obj.addProperty("y", origin.getY());
            obj.addProperty("z", origin.getZ());
            obj.addProperty("mycelial_stone_count", mycelialStoneCount);
            obj.addProperty("creeping_mycelium_count", creepingMyceliumCount);
            obj.addProperty("has_incubator", hasIncubator);
            obj.addProperty("has_sentinel", hasSentinel);
            obj.addProperty("has_chest_with_expected_loot", hasChestWithExpectedLoot);
            obj.addProperty("tracker_registered", trackerRegistered);
            obj.addProperty("valid", valid);
            return obj;
        }
    }

    public record SanctumGridStats(
            boolean structureSetRegistered,
            int gridChunks,
            int spacingChunks,
            int separationChunks,
            String spreadType,
            int candidateCount,
            DistanceStats chunkNearestNeighbor,
            DistanceStats blockNearestNeighbor,
            boolean separationInvariantOk) {
        public JsonObject toJson() {
            JsonObject obj = new JsonObject();
            obj.addProperty("structure_set_registered", structureSetRegistered);
            obj.addProperty("grid_chunks", gridChunks);
            obj.addProperty("spacing_chunks", spacingChunks);
            obj.addProperty("separation_chunks", separationChunks);
            obj.addProperty("spread_type", spreadType);
            obj.addProperty("candidate_count", candidateCount);
            obj.add("chunk_nearest_neighbor", chunkNearestNeighbor.toJson());
            obj.add("block_nearest_neighbor", blockNearestNeighbor.toJson());
            obj.addProperty("separation_invariant_ok", separationInvariantOk);
            return obj;
        }
    }

    public record TerrainQualityStats(
            int inspectedSurfaceSites,
            int floatingFoundationViolations,
            int fluidIntrusionViolations,
            int spawnSafeZoneViolations,
            int excludedBiomeViolations,
            boolean passed) {
        public JsonObject toJson() {
            JsonObject obj = new JsonObject();
            obj.addProperty("inspected_surface_sites", inspectedSurfaceSites);
            obj.addProperty("floating_foundation_violations", floatingFoundationViolations);
            obj.addProperty("fluid_intrusion_violations", fluidIntrusionViolations);
            obj.addProperty("spawn_safe_zone_violations", spawnSafeZoneViolations);
            obj.addProperty("excluded_biome_violations", excludedBiomeViolations);
            obj.addProperty("passed", passed);
            return obj;
        }
    }

    public record DeepMyceliumStats(
            boolean isDeepMycelium,
            int sampledColumns,
            int cavernColumns,
            int multiTierColumns,
            int bedrockViolations,
            int biomeFeatureBlocks,
            SanctumGridStats matriarchGrid,
            SanctumGridStats twistedGrid,
            boolean passed) {
        public static DeepMyceliumStats inactive() {
            return new DeepMyceliumStats(false, 0, 0, 0, 0, 0, emptyGridStats(), emptyGridStats(), true);
        }

        public JsonObject toJson() {
            JsonObject obj = new JsonObject();
            obj.addProperty("is_deep_mycelium", isDeepMycelium);
            obj.addProperty("sampled_columns", sampledColumns);
            obj.addProperty("cavern_columns", cavernColumns);
            obj.addProperty("multi_tier_columns", multiTierColumns);
            obj.addProperty("bedrock_violations", bedrockViolations);
            obj.addProperty("biome_feature_blocks", biomeFeatureBlocks);
            obj.add("matriarch_citadel_grid", matriarchGrid.toJson());
            obj.add("twisted_citadel_grid", twistedGrid.toJson());
            obj.addProperty("passed", passed);
            return obj;
        }
    }

    public record EpigeneticAuditStats(
            int chunksSampled,
            int cauterizedScarChunks,
            int hyperSaturatedChunks,
            int hijackedChunks,
            double meanSporeSaturation,
            double meanPurificationTrauma) {
        public static EpigeneticAuditStats empty() {
            return new EpigeneticAuditStats(0, 0, 0, 0, 0.0D, 0.0D);
        }

        public JsonObject toJson() {
            JsonObject obj = new JsonObject();
            obj.addProperty("chunks_sampled", chunksSampled);
            obj.addProperty("cauterized_scar_chunks", cauterizedScarChunks);
            obj.addProperty("hyper_saturated_chunks", hyperSaturatedChunks);
            obj.addProperty("hijacked_chunks", hijackedChunks);
            obj.addProperty("mean_spore_saturation", round1(meanSporeSaturation));
            obj.addProperty("mean_purification_trauma", round1(meanPurificationTrauma));
            return obj;
        }
    }

    public record SinkholeAuditStats(
            int updraftVentsTotal, int activeUpdraftVents, int purifiedUpdraftVents, int rootSapMossBlocks) {
        public static SinkholeAuditStats empty() {
            return new SinkholeAuditStats(0, 0, 0, 0);
        }

        public JsonObject toJson() {
            JsonObject obj = new JsonObject();
            obj.addProperty("updraft_vents_total", updraftVentsTotal);
            obj.addProperty("active_updraft_vents", activeUpdraftVents);
            obj.addProperty("purified_updraft_vents", purifiedUpdraftVents);
            obj.addProperty("root_sap_moss_blocks", rootSapMossBlocks);
            return obj;
        }
    }

    public record EdaphicAuditStats(
            int buriedMycelialStoneBlocks,
            int aquiferSapMossBlocks,
            int activeOutbreakFrontiers,
            int totalFrontierCells) {
        public static EdaphicAuditStats empty() {
            return new EdaphicAuditStats(0, 0, 0, 0);
        }

        public JsonObject toJson() {
            JsonObject obj = new JsonObject();
            obj.addProperty("buried_mycelial_stone_blocks", buriedMycelialStoneBlocks);
            obj.addProperty("aquifer_sap_moss_blocks", aquiferSapMossBlocks);
            obj.addProperty("active_outbreak_frontiers", activeOutbreakFrontiers);
            obj.addProperty("total_frontier_cells", totalFrontierCells);
            return obj;
        }
    }

    public record WorldgenAuditReport(
            String dimension,
            long seed,
            BlockPos origin,
            int radiusChunks,
            int chunksScanned,
            long durationMs,
            int totalNodes,
            int relayNodes,
            int incubatorNodes,
            int sentinelNodes,
            int caveOutbreaks,
            int surfaceOutbreaks,
            int surfaceHives,
            int creepingMyceliumBlocks,
            int mycelialStoneBlocks,
            int floraBlocks,
            DistanceStats outbreakNearestXz,
            DistanceStats outbreakNearest3d,
            DistanceStats hiveNearestXz,
            DistanceStats outbreakToHiveNearestXz,
            DistanceStats nodeNearest3d,
            NetworkStats networkStats,
            List<HiveIntegrityReport> hiveIntegrityReports,
            SanctumGridStats sanctumGridStats,
            TerrainQualityStats terrainQualityStats,
            DeepMyceliumStats deepMyceliumStats,
            EpigeneticAuditStats epigeneticStats,
            SinkholeAuditStats sinkholeStats,
            EdaphicAuditStats edaphicStats,
            List<String> failures,
            boolean passed) {
        public String toCompactAgentLine() {
            int validHives = (int) hiveIntegrityReports.stream()
                    .filter(HiveIntegrityReport::valid)
                    .count();
            StringBuilder sb = new StringBuilder(String.format(
                    Locale.ROOT,
                    "[Mycelial WorldgenAudit] %s | dim=%s | chunks=%d ms=%d | outbreaks=%d(cave=%d,surf=%d) hives=%d(valid=%d/%d) nodes=%d(R=%d,I=%d,S=%d) | nn_xz(outbreak=%.1f/%.1f/%.1f,hive=%.1f,o2h=%.1f) | net(links=%d,clusters=%d,max=%d,iso=%.2f) | sanctum(cand=%d,min_chk=%.1f,sep=%d) | terrain(sites=%d,float=%d,fluid=%d,spawn=%d,biome=%d) | epi(scar=%d,hyper=%d,hijack=%d) | sinkhole(vents=%d[act=%d,pur=%d],sap=%d) | edaphic(stone=%d,frontiers=%d,cells=%d)",
                    passed ? "PASS" : "FAIL",
                    dimension,
                    chunksScanned,
                    durationMs,
                    caveOutbreaks + surfaceOutbreaks,
                    caveOutbreaks,
                    surfaceOutbreaks,
                    surfaceHives,
                    validHives,
                    hiveIntegrityReports.size(),
                    totalNodes,
                    relayNodes,
                    incubatorNodes,
                    sentinelNodes,
                    outbreakNearestXz.min(),
                    outbreakNearestXz.mean(),
                    outbreakNearestXz.p90(),
                    hiveNearestXz.mean(),
                    outbreakToHiveNearestXz.mean(),
                    networkStats.activeLinks(),
                    networkStats.connectedComponents(),
                    networkStats.largestClusterSize(),
                    networkStats.isolationRatio(),
                    sanctumGridStats.candidateCount(),
                    sanctumGridStats.chunkNearestNeighbor().min(),
                    sanctumGridStats.separationChunks(),
                    terrainQualityStats.inspectedSurfaceSites(),
                    terrainQualityStats.floatingFoundationViolations(),
                    terrainQualityStats.fluidIntrusionViolations(),
                    terrainQualityStats.spawnSafeZoneViolations(),
                    terrainQualityStats.excludedBiomeViolations(),
                    epigeneticStats.cauterizedScarChunks(),
                    epigeneticStats.hyperSaturatedChunks(),
                    epigeneticStats.hijackedChunks(),
                    sinkholeStats.updraftVentsTotal(),
                    sinkholeStats.activeUpdraftVents(),
                    sinkholeStats.purifiedUpdraftVents(),
                    sinkholeStats.rootSapMossBlocks(),
                    edaphicStats.buriedMycelialStoneBlocks(),
                    edaphicStats.activeOutbreakFrontiers(),
                    edaphicStats.totalFrontierCells()));
            if (deepMyceliumStats.isDeepMycelium()) {
                sb.append(String.format(
                        Locale.ROOT,
                        " | deep(cols=%d,cavern=%d,tiers=%d,br_err=%d,feat=%d,mat_cand=%d,tw_cand=%d)",
                        deepMyceliumStats.sampledColumns(),
                        deepMyceliumStats.cavernColumns(),
                        deepMyceliumStats.multiTierColumns(),
                        deepMyceliumStats.bedrockViolations(),
                        deepMyceliumStats.biomeFeatureBlocks(),
                        deepMyceliumStats.matriarchGrid().candidateCount(),
                        deepMyceliumStats.twistedGrid().candidateCount()));
            }
            return sb.toString();
        }

        public JsonObject toJson() {
            JsonObject root = new JsonObject();

            JsonObject meta = new JsonObject();
            meta.addProperty("timestamp_utc", Instant.now().toString());
            meta.addProperty("dimension", dimension);
            meta.addProperty("seed", seed);
            meta.addProperty("origin_x", origin.getX());
            meta.addProperty("origin_y", origin.getY());
            meta.addProperty("origin_z", origin.getZ());
            meta.addProperty("radius_chunks", radiusChunks);
            meta.addProperty("chunks_scanned", chunksScanned);
            meta.addProperty("duration_ms", durationMs);
            root.add("meta", meta);

            JsonObject counts = new JsonObject();
            counts.addProperty("outbreaks_total", caveOutbreaks + surfaceOutbreaks);
            counts.addProperty("outbreaks_cave", caveOutbreaks);
            counts.addProperty("outbreaks_surface", surfaceOutbreaks);
            counts.addProperty("surface_hives", surfaceHives);
            counts.addProperty("nodes_total", totalNodes);
            counts.addProperty("nodes_relay", relayNodes);
            counts.addProperty("nodes_incubator", incubatorNodes);
            counts.addProperty("nodes_sentinel", sentinelNodes);
            counts.addProperty("creeping_mycelium_blocks", creepingMyceliumBlocks);
            counts.addProperty("mycelial_stone_blocks", mycelialStoneBlocks);
            counts.addProperty("flora_blocks", floraBlocks);
            root.add("counts", counts);

            JsonObject spacing = new JsonObject();
            spacing.add("outbreak_to_outbreak_xz", outbreakNearestXz.toJson());
            spacing.add("outbreak_to_outbreak_3d", outbreakNearest3d.toJson());
            spacing.add("hive_to_hive_xz", hiveNearestXz.toJson());
            spacing.add("outbreak_to_hive_xz", outbreakToHiveNearestXz.toJson());
            spacing.add("node_to_node_3d", nodeNearest3d.toJson());
            root.add("spacing", spacing);

            root.add("synaptic_network", networkStats.toJson());

            JsonObject integrity = new JsonObject();
            integrity.addProperty("inspected_hives", hiveIntegrityReports.size());
            integrity.addProperty(
                    "valid_hives",
                    hiveIntegrityReports.stream()
                            .filter(HiveIntegrityReport::valid)
                            .count());
            JsonArray hiveArr = new JsonArray();
            for (HiveIntegrityReport report : hiveIntegrityReports) {
                hiveArr.add(report.toJson());
            }
            integrity.add("hives", hiveArr);
            root.add("surface_hive_integrity", integrity);

            root.add("sanctum_jigsaw_grid", sanctumGridStats.toJson());
            root.add("terrain_quality", terrainQualityStats.toJson());
            root.add("deep_mycelium", deepMyceliumStats.toJson());
            root.add("epigenetics", epigeneticStats.toJson());
            root.add("sinkhole_ecosystem", sinkholeStats.toJson());
            root.add("edaphic_substrates", edaphicStats.toJson());

            JsonObject invariants = new JsonObject();
            invariants.addProperty("passed", passed);
            JsonArray failArr = new JsonArray();
            for (String f : failures) {
                failArr.add(f);
            }
            invariants.add("failures", failArr);
            root.add("invariants", invariants);
            root.addProperty("passed", passed);
            return root;
        }
    }

    private static final class AuditAccumulator {
        final Block relayBlock = ModBlocks.MYCELIAL_NODE.get();
        final Block incubatorBlock = ModBlocks.INCUBATOR_NODE.get();
        final Block sentinelBlock = ModBlocks.SENTINEL_NODE.get();
        final Block myceliumBlock = ModBlocks.CREEPING_MYCELIUM.get();
        final Block stoneBlock = ModBlocks.MYCELIAL_STONE.get();
        final Block ventBlock = ModBlocks.SPORE_VENT.get();
        final Block capBlock = ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.get();
        final Block bulbBlock = ModBlocks.SPORE_BULB.get();
        final Block tendrilsBlock = ModBlocks.MYCELIAL_TENDRILS.get();
        final Block sapMossBlock = ModBlocks.ROOT_SAP_MOSS.get();
        final Block updraftVentBlock = ModBlocks.SPORE_UPDRAFT_VENT.get();
        final Block amberBlock = ModBlocks.LUMINESCENT_AMBER_VEIN.get();
        final Block archBrickBlock = ModBlocks.MYCELIAL_ARCH_BRICK.get();
        final Block chitinPillarBlock = ModBlocks.CHITIN_PILLAR.get();
        final boolean isDeepMycelium;
        final Map<BlockPos, SynapticNodeType> detectedNodes = new HashMap<>();
        final List<BlockPos> updraftVentPositions = new ArrayList<>();
        int myceliumCount;
        int stoneCount;
        int floraCount;
        int deepFeatureBlocks;
        int rootSapMossBlocks;
        int epigeneticChunksSampled;
        int cauterizedScarChunks;
        int hyperSaturatedChunks;
        int hijackedChunks;
        double totalSporeSaturation;
        double totalPurificationTrauma;
        int sampledColumns;
        int cavernColumns;
        int multiTierColumns;
        int bedrockViolations;
        int chunksScanned;

        AuditAccumulator(boolean isDeepMycelium) {
            this.isDeepMycelium = isDeepMycelium;
        }

        boolean isInterestingSectionState(BlockState state) {
            return state.is(relayBlock)
                    || state.is(incubatorBlock)
                    || state.is(sentinelBlock)
                    || state.is(myceliumBlock)
                    || state.is(stoneBlock)
                    || state.is(ventBlock)
                    || state.is(capBlock)
                    || state.is(bulbBlock)
                    || state.is(tendrilsBlock)
                    || state.is(updraftVentBlock)
                    || state.is(sapMossBlock)
                    || (isDeepMycelium && isDeepFeatureBlock(state.getBlock()));
        }

        boolean isDeepFeatureBlock(Block block) {
            return block == sapMossBlock
                    || block == amberBlock
                    || block == archBrickBlock
                    || block == chitinPillarBlock;
        }

        void recordBlock(Block block, int wx, int wy, int wz) {
            if (block == relayBlock) {
                detectedNodes.put(new BlockPos(wx, wy, wz), SynapticNodeType.RELAY);
            } else if (block == incubatorBlock) {
                detectedNodes.put(new BlockPos(wx, wy, wz), SynapticNodeType.INCUBATOR);
            } else if (block == sentinelBlock) {
                detectedNodes.put(new BlockPos(wx, wy, wz), SynapticNodeType.SENTINEL);
            } else if (block == updraftVentBlock) {
                updraftVentPositions.add(new BlockPos(wx, wy, wz));
            } else if (block == myceliumBlock) {
                myceliumCount++;
            } else if (block == stoneBlock) {
                stoneCount++;
            } else if (block == ventBlock || block == capBlock || block == bulbBlock || block == tendrilsBlock) {
                floraCount++;
            } else {
                if (block == sapMossBlock) {
                    rootSapMossBlocks++;
                }
                if (isDeepMycelium && isDeepFeatureBlock(block)) {
                    deepFeatureBlocks++;
                }
            }
        }
    }

    public static WorldgenAuditReport runAudit(
            ServerLevel level, BlockPos origin, int radiusChunks, int sanctumGridChunks) {
        long startNs = System.nanoTime();
        ChunkPos centerChunk = new ChunkPos(origin);
        boolean isDeepMycelium = ModDimensions.DEEP_MYCELIUM_LEVEL.equals(level.dimension());
        boolean isNether = Level.NETHER.equals(level.dimension());
        boolean isEnd = Level.END.equals(level.dimension());

        AuditAccumulator acc = new AuditAccumulator(isDeepMycelium);
        scanChunkRange(level, centerChunk, radiusChunks, acc);

        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        List<BlockPos> surfaceHives = new ArrayList<>();
        Set<BlockPos> hiveOwnedNodes = new HashSet<>();
        List<HiveIntegrityReport> hiveIntegrityReports =
                collectSurfaceHives(level, tracker, acc.detectedNodes, surfaceHives, hiveOwnedNodes);

        List<BlockPos> caveOutbreaks = new ArrayList<>();
        List<BlockPos> surfaceOutbreaks = new ArrayList<>();
        int[] nodeTypeCounts =
                classifyOutbreakNodes(level, acc.detectedNodes, hiveOwnedNodes, caveOutbreaks, surfaceOutbreaks);

        List<BlockPos> allOutbreaks = new ArrayList<>(caveOutbreaks.size() + surfaceOutbreaks.size());
        allOutbreaks.addAll(caveOutbreaks);
        allOutbreaks.addAll(surfaceOutbreaks);
        List<BlockPos> allNodes = new ArrayList<>(acc.detectedNodes.keySet());

        NetworkStats networkStats =
                computeNetworkStats(allNodes, MycelialConfig.SYNAPTIC_NODE_LINK_RADIUS.get(), tracker);
        String activeSetLabel = isNether ? "nether_mycelial_breach" : (isEnd ? "end_spore_spire" : "hive_sanctum");
        SanctumGridStats sanctumGridStats =
                resolveSanctumGridStats(level, centerChunk, sanctumGridChunks, isNether, isEnd);
        TerrainQualityStats terrainQualityStats = auditTerrainQuality(level, surfaceHives, surfaceOutbreaks);
        DeepMyceliumStats deepMyceliumStats =
                buildDeepMyceliumStats(level, centerChunk, sanctumGridChunks, isDeepMycelium, acc);
        EpigeneticAuditStats epigeneticStats = buildEpigeneticStats(acc);
        SinkholeAuditStats sinkholeStats = buildSinkholeStats(acc, tracker);
        EdaphicAuditStats edaphicStats = buildEdaphicStats(level, acc);
        List<String> failures = collectAuditFailures(
                level,
                isNether,
                isEnd,
                isDeepMycelium,
                acc,
                nodeTypeCounts,
                hiveIntegrityReports,
                sanctumGridStats,
                activeSetLabel,
                terrainQualityStats,
                deepMyceliumStats);

        long durationMs = (System.nanoTime() - startNs) / 1_000_000L;
        return new WorldgenAuditReport(
                level.dimension().location().toString(),
                level.getSeed(),
                origin,
                radiusChunks,
                acc.chunksScanned,
                durationMs,
                acc.detectedNodes.size(),
                nodeTypeCounts[0],
                nodeTypeCounts[1],
                nodeTypeCounts[2],
                caveOutbreaks.size(),
                surfaceOutbreaks.size(),
                surfaceHives.size(),
                acc.myceliumCount,
                acc.stoneCount,
                acc.floraCount,
                computeNearestNeighbor(allOutbreaks, allOutbreaks, true, true),
                computeNearestNeighbor(allOutbreaks, allOutbreaks, true, false),
                computeNearestNeighbor(surfaceHives, surfaceHives, true, true),
                computeNearestNeighbor(allOutbreaks, surfaceHives, false, true),
                computeNearestNeighbor(allNodes, allNodes, true, false),
                networkStats,
                hiveIntegrityReports,
                sanctumGridStats,
                terrainQualityStats,
                deepMyceliumStats,
                epigeneticStats,
                sinkholeStats,
                edaphicStats,
                failures,
                failures.isEmpty());
    }

    private static void scanChunkRange(
            ServerLevel level, ChunkPos centerChunk, int radiusChunks, AuditAccumulator acc) {
        ServerChunkCache chunkSource = level.getChunkSource();
        int minCx = centerChunk.x - radiusChunks;
        int maxCx = centerChunk.x + radiusChunks;
        int minCz = centerChunk.z - radiusChunks;
        int maxCz = centerChunk.z + radiusChunks;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                chunkSource.getChunkFuture(cx, cz, ChunkStatus.FULL, true);
            }
        }
        Predicate<BlockState> sectionInteresting = acc::isInterestingSectionState;
        int[][] columnProbes = {{3, 3}, {3, 12}, {12, 3}, {12, 12}};
        BlockPos.MutableBlockPos probePos = new BlockPos.MutableBlockPos();
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                scanSingleChunk(level.getChunk(cx, cz), sectionInteresting, columnProbes, probePos, acc);
            }
        }
    }

    private static void scanSingleChunk(
            LevelChunk chunk,
            Predicate<BlockState> sectionInteresting,
            int[][] columnProbes,
            BlockPos.MutableBlockPos probePos,
            AuditAccumulator acc) {
        acc.chunksScanned++;
        int baseX = chunk.getPos().getMinBlockX();
        int baseZ = chunk.getPos().getMinBlockZ();
        LevelChunkSection[] sections = chunk.getSections();
        int minSectionY = chunk.getMinSection();
        for (int sIdx = 0; sIdx < sections.length; sIdx++) {
            LevelChunkSection section = sections[sIdx];
            if (section != null && !section.hasOnlyAir() && section.maybeHas(sectionInteresting)) {
                scanSectionBlocks(section, (minSectionY + sIdx) << 4, baseX, baseZ, acc);
            }
        }
        if (acc.isDeepMycelium) {
            sampleDeepChunkColumns(chunk, baseX, baseZ, columnProbes, probePos, acc);
        }
        sampleChunkEpigenetics(chunk, acc);
    }

    private static void sampleChunkEpigenetics(LevelChunk chunk, AuditAccumulator acc) {
        acc.epigeneticChunksSampled++;
        if (!chunk.hasData(ModAttachments.CHUNK_EPIGENETICS)) {
            return;
        }
        ChunkEpigeneticsData epi = chunk.getData(ModAttachments.CHUNK_EPIGENETICS);
        acc.totalSporeSaturation += epi.getSporeSaturation();
        acc.totalPurificationTrauma += epi.getPurificationTrauma();
        if (epi.isCauterizedScar()) {
            acc.cauterizedScarChunks++;
        }
        if (epi.isHyperSaturated()) {
            acc.hyperSaturatedChunks++;
        }
        if (StructureAssimilationEngine.stageForProgress(epi.getAssimilationProgress())
                == StructureAssimilationEngine.AssimilationStage.HIJACKED) {
            acc.hijackedChunks++;
        }
    }

    private static EpigeneticAuditStats buildEpigeneticStats(AuditAccumulator acc) {
        if (acc.epigeneticChunksSampled <= 0) {
            return EpigeneticAuditStats.empty();
        }
        double n = acc.epigeneticChunksSampled;
        return new EpigeneticAuditStats(
                acc.epigeneticChunksSampled,
                acc.cauterizedScarChunks,
                acc.hyperSaturatedChunks,
                acc.hijackedChunks,
                acc.totalSporeSaturation / n,
                acc.totalPurificationTrauma / n);
    }

    private static SinkholeAuditStats buildSinkholeStats(AuditAccumulator acc, PurificationZoneTracker tracker) {
        int purified = 0;
        for (BlockPos pos : acc.updraftVentPositions) {
            if (tracker != null && tracker.isProtected(pos)) {
                purified++;
            }
        }
        int total = acc.updraftVentPositions.size();
        return new SinkholeAuditStats(total, total - purified, purified, acc.rootSapMossBlocks);
    }

    private static EdaphicAuditStats buildEdaphicStats(ServerLevel level, AuditAccumulator acc) {
        int activeFrontiers = 0;
        int totalCells = 0;
        for (BlockPos nodePos : acc.detectedNodes.keySet()) {
            if (level.isLoaded(nodePos)
                    && level.getBlockEntity(nodePos)
                            instanceof com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity be
                    && be.isOutbreakOrigin()
                    && be.getEdaphicFrontierSize() > 0) {
                activeFrontiers++;
                totalCells += be.getEdaphicFrontierSize();
            }
        }
        return new EdaphicAuditStats(acc.stoneCount, acc.rootSapMossBlocks, activeFrontiers, totalCells);
    }

    private static void scanSectionBlocks(
            LevelChunkSection section, int baseY, int baseX, int baseZ, AuditAccumulator acc) {
        for (int ly = 0; ly < 16; ly++) {
            int wy = baseY + ly;
            for (int lz = 0; lz < 16; lz++) {
                int wz = baseZ + lz;
                for (int lx = 0; lx < 16; lx++) {
                    acc.recordBlock(section.getBlockState(lx, ly, lz).getBlock(), baseX + lx, wy, wz);
                }
            }
        }
    }

    private static void sampleDeepChunkColumns(
            LevelChunk chunk,
            int baseX,
            int baseZ,
            int[][] columnProbes,
            BlockPos.MutableBlockPos probePos,
            AuditAccumulator acc) {
        for (int[] col : columnProbes) {
            acc.sampledColumns++;
            int wx = baseX + col[0];
            int wz = baseZ + col[1];
            if (!chunk.getBlockState(probePos.set(wx, 0, wz)).is(Blocks.BEDROCK)
                    || !chunk.getBlockState(probePos.set(wx, 191, wz)).is(Blocks.BEDROCK)) {
                acc.bedrockViolations++;
            }
            int floorBands = countFloorBandsInColumn(chunk, probePos, wx, wz);
            if (floorBands >= 1) {
                acc.cavernColumns++;
            }
            if (floorBands >= 2) {
                acc.multiTierColumns++;
            }
        }
    }

    private static int countFloorBandsInColumn(LevelChunk chunk, BlockPos.MutableBlockPos probePos, int wx, int wz) {
        int floorBands = 0;
        int lastFloorY = Integer.MIN_VALUE;
        boolean prevSolidDry = false;
        int dryAirStreak = 0;
        int candidateFloorY = 0;
        for (int y = 20; y <= 168; y++) {
            BlockState st = chunk.getBlockState(probePos.set(wx, y, wz));
            boolean hasFluid = !st.getFluidState().isEmpty();
            if (!hasFluid && !st.isAir() && !st.canBeReplaced()) {
                prevSolidDry = true;
                dryAirStreak = 0;
                candidateFloorY = y;
            } else if (!hasFluid && prevSolidDry) {
                dryAirStreak++;
                if (dryAirStreak == 3 && (lastFloorY == Integer.MIN_VALUE || candidateFloorY - lastFloorY >= 6)) {
                    floorBands++;
                    lastFloorY = candidateFloorY;
                }
            } else {
                prevSolidDry = false;
                dryAirStreak = 0;
            }
        }
        return floorBands;
    }

    private static List<HiveIntegrityReport> collectSurfaceHives(
            ServerLevel level,
            PurificationZoneTracker tracker,
            Map<BlockPos, SynapticNodeType> detectedNodes,
            List<BlockPos> surfaceHives,
            Set<BlockPos> hiveOwnedNodes) {
        List<HiveIntegrityReport> reports = new ArrayList<>();
        for (Map.Entry<BlockPos, SynapticNodeType> entry : detectedNodes.entrySet()) {
            if (entry.getValue() != SynapticNodeType.INCUBATOR) {
                continue;
            }
            BlockPos pos = entry.getKey();
            BlockPos sentinelPos = pos.above(3);
            if (detectedNodes.get(sentinelPos) == SynapticNodeType.SENTINEL) {
                surfaceHives.add(pos);
                hiveOwnedNodes.add(pos);
                hiveOwnedNodes.add(sentinelPos);
                reports.add(inspectSurfaceHive(level, tracker, pos));
            }
        }
        return reports;
    }

    private static int[] classifyOutbreakNodes(
            ServerLevel level,
            Map<BlockPos, SynapticNodeType> detectedNodes,
            Set<BlockPos> hiveOwnedNodes,
            List<BlockPos> caveOutbreaks,
            List<BlockPos> surfaceOutbreaks) {
        int[] counts = new int[3];
        for (Map.Entry<BlockPos, SynapticNodeType> entry : detectedNodes.entrySet()) {
            counts[entry.getValue().ordinal()]++;
            BlockPos pos = entry.getKey();
            if (hiveOwnedNodes.contains(pos)) {
                continue;
            }
            int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ());
            if (pos.getY() >= Math.min(level.getSeaLevel() - 4, surfaceY - 6)) {
                surfaceOutbreaks.add(pos);
            } else {
                caveOutbreaks.add(pos);
            }
        }
        return counts;
    }

    private static SanctumGridStats resolveSanctumGridStats(
            ServerLevel level, ChunkPos centerChunk, int sanctumGridChunks, boolean isNether, boolean isEnd) {
        if (isNether) {
            return auditStructureSetGrid(
                    level, ModWorldgenKeys.NETHER_MYCELIAL_BREACH_SET, centerChunk, Math.max(sanctumGridChunks, 96));
        }
        if (isEnd) {
            return auditStructureSetGrid(
                    level, ModWorldgenKeys.END_SPORE_SPIRE_SET, centerChunk, Math.max(sanctumGridChunks, 96));
        }
        return auditSanctumJigsawGrid(level, centerChunk, sanctumGridChunks);
    }

    private static DeepMyceliumStats buildDeepMyceliumStats(
            ServerLevel level,
            ChunkPos centerChunk,
            int sanctumGridChunks,
            boolean isDeepMycelium,
            AuditAccumulator acc) {
        if (!isDeepMycelium) {
            return DeepMyceliumStats.inactive();
        }
        SanctumGridStats matriarchGrid = auditStructureSetGrid(
                level, ModWorldgenKeys.MATRIARCH_CITADEL_SET, centerChunk, Math.max(sanctumGridChunks, 96));
        SanctumGridStats twistedGrid =
                auditStructureSetGrid(level, ModWorldgenKeys.TWISTED_CITADEL_SET, centerChunk, sanctumGridChunks);
        boolean deepOk = acc.cavernColumns > 0
                && acc.bedrockViolations == 0
                && matriarchGrid.structureSetRegistered()
                && matriarchGrid.separationInvariantOk()
                && twistedGrid.structureSetRegistered()
                && twistedGrid.separationInvariantOk();
        return new DeepMyceliumStats(
                true,
                acc.sampledColumns,
                acc.cavernColumns,
                acc.multiTierColumns,
                acc.bedrockViolations,
                acc.deepFeatureBlocks,
                matriarchGrid,
                twistedGrid,
                deepOk);
    }

    private static List<String> collectAuditFailures(
            ServerLevel level,
            boolean isNether,
            boolean isEnd,
            boolean isDeepMycelium,
            AuditAccumulator acc,
            int[] nodeTypeCounts,
            List<HiveIntegrityReport> hiveIntegrityReports,
            SanctumGridStats sanctumGridStats,
            String activeSetLabel,
            TerrainQualityStats terrainQualityStats,
            DeepMyceliumStats deepMyceliumStats) {
        List<String> failures = new ArrayList<>();
        if (!isNether
                && !isEnd
                && acc.chunksScanned > 0
                && acc.detectedNodes.isEmpty()
                && acc.myceliumCount == 0
                && acc.stoneCount == 0
                && acc.floraCount == 0) {
            failures.add(
                    "No Mycelial Mind worldgen content found in scanned chunks; density and integrity checks are inconclusive");
        }
        if (acc.detectedNodes.size() != nodeTypeCounts[0] + nodeTypeCounts[1] + nodeTypeCounts[2]) {
            failures.add("Node type sum mismatch");
        }
        for (HiveIntegrityReport report : hiveIntegrityReports) {
            if (!report.valid()) {
                failures.add("Invalid SurfaceHive at " + report.origin().toShortString());
            }
        }
        if (!sanctumGridStats.structureSetRegistered()) {
            failures.add("StructureSet mycelialmind:" + activeSetLabel + " is not registered");
        }
        if (!sanctumGridStats.separationInvariantOk()) {
            failures.add(String.format(
                    Locale.ROOT,
                    "%s min chunk distance %.1f < separation %d",
                    activeSetLabel,
                    sanctumGridStats.chunkNearestNeighbor().min(),
                    sanctumGridStats.separationChunks()));
        }
        checkExpectedStructureRegistration(level, isNether, isEnd, failures);
        if (!terrainQualityStats.passed()) {
            failures.add(String.format(
                    Locale.ROOT,
                    "Terrain quality violation(s): float=%d, fluid=%d, spawn=%d, biome=%d",
                    terrainQualityStats.floatingFoundationViolations(),
                    terrainQualityStats.fluidIntrusionViolations(),
                    terrainQualityStats.spawnSafeZoneViolations(),
                    terrainQualityStats.excludedBiomeViolations()));
        }
        if (isDeepMycelium && !deepMyceliumStats.passed()) {
            failures.add(String.format(
                    Locale.ROOT,
                    "Deep Mycelium audit failed: cavern=%d/%d, bedrock_err=%d, mat_ok=%s, tw_ok=%s",
                    deepMyceliumStats.cavernColumns(),
                    deepMyceliumStats.sampledColumns(),
                    deepMyceliumStats.bedrockViolations(),
                    deepMyceliumStats.matriarchGrid().separationInvariantOk(),
                    deepMyceliumStats.twistedGrid().separationInvariantOk()));
        }
        return failures;
    }

    private static void checkExpectedStructureRegistration(
            ServerLevel level, boolean isNether, boolean isEnd, List<String> failures) {
        var structureKey = isNether
                ? ModWorldgenKeys.NETHER_MYCELIAL_BREACH
                : (isEnd ? ModWorldgenKeys.END_SPORE_SPIRE : ModWorldgenKeys.HIVE_SANCTUM);
        Class<?> expectedClass =
                isNether ? NetherBreachStructure.class : (isEnd ? EndSpireStructure.class : HiveSanctumStructure.class);
        boolean ok = level.registryAccess()
                .registry(Registries.STRUCTURE)
                .map(reg -> expectedClass.isInstance(reg.get(structureKey)))
                .orElse(false);
        if (!ok) {
            failures.add(
                    "Structure " + structureKey.location() + " is not registered as " + expectedClass.getSimpleName());
        }
    }

    public static TerrainQualityStats auditTerrainQuality(
            ServerLevel level, List<BlockPos> surfaceHives, List<BlockPos> surfaceOutbreaks) {
        boolean isOverworld = Level.OVERWORLD.equals(level.dimension());
        BlockPos spawnPos = level.getSharedSpawnPos();
        HiveProgressionTier tier = StructureProgressionPolicy.resolveTier(level);
        int hiveMinSpawn = StructureProgressionPolicy.surfaceHiveMinSpawnDistance(tier);
        int outbreakMinSpawn = StructureProgressionPolicy.surfaceOutbreakMinSpawnDistance(tier);

        int inspected = surfaceHives.size() + surfaceOutbreaks.size();
        int floatingViolations = 0;
        int fluidViolations = 0;
        int spawnViolations = 0;
        int biomeViolations = 0;

        for (BlockPos origin : surfaceHives) {
            if (isOverworld) {
                if (TerrainPlacementPolicy.isWithinSpawnSafeZone(
                        origin.getX(), origin.getZ(), spawnPos.getX(), spawnPos.getZ(), hiveMinSpawn)) {
                    spawnViolations++;
                }
                if (TerrainPlacementPolicy.isExcludedSurfaceBiome(level, origin)) {
                    biomeViolations++;
                }
            }
            if (!level.getFluidState(origin).isEmpty()
                    || !level.getFluidState(origin.below()).isEmpty()) {
                fluidViolations++;
            }
            for (int dx = -7; dx <= 7; dx++) {
                for (int dz = -7; dz <= 7; dz++) {
                    int rSq = dx * dx + dz * dz;
                    if (rSq < 25 || rSq > 49) {
                        continue;
                    }
                    if (isFloatingStructuralBlock(level, origin.offset(dx, -1, dz))) {
                        floatingViolations++;
                    }
                }
            }
        }

        for (BlockPos origin : surfaceOutbreaks) {
            if (isOverworld) {
                if (TerrainPlacementPolicy.isWithinSpawnSafeZone(
                        origin.getX(), origin.getZ(), spawnPos.getX(), spawnPos.getZ(), outbreakMinSpawn)) {
                    spawnViolations++;
                }
                if (TerrainPlacementPolicy.isExcludedSurfaceBiome(level, origin)) {
                    biomeViolations++;
                }
            }
            if (!level.getFluidState(origin).isEmpty()
                    || !level.getFluidState(origin.below()).isEmpty()) {
                fluidViolations++;
            }
            for (int sx : new int[] {-2, 2}) {
                for (int sz : new int[] {-2, 2}) {
                    if (isFloatingStructuralBlock(level, origin.offset(sx, 0, sz))) {
                        floatingViolations++;
                    }
                }
            }
        }

        boolean ok = floatingViolations == 0 && fluidViolations == 0 && spawnViolations == 0 && biomeViolations == 0;
        return new TerrainQualityStats(
                inspected, floatingViolations, fluidViolations, spawnViolations, biomeViolations, ok);
    }

    private static boolean isFloatingStructuralBlock(ServerLevel level, BlockPos pos) {
        if (level.isOutsideBuildHeight(pos) || level.isOutsideBuildHeight(pos.below())) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        boolean modStructural = state.is(ModBlocks.MYCELIAL_STONE.get())
                || state.is(ModBlocks.MYCELIAL_ARCH_BRICK.get())
                || state.is(ModBlocks.CREEPING_MYCELIUM.get())
                || state.is(Blocks.DEEPSLATE_BRICKS);
        if (!modStructural) {
            return false;
        }
        BlockPos below = pos.below();
        BlockState belowState = level.getBlockState(below);
        return !belowState.isFaceSturdy(level, below, Direction.UP) && !belowState.isSolid();
    }

    public static HiveIntegrityReport inspectSurfaceHive(
            ServerLevel level, PurificationZoneTracker tracker, BlockPos origin) {
        int stoneCount = 0;
        for (int dy = 0; dy <= 10; dy++) {
            for (int dx = -7; dx <= 7; dx++) {
                for (int dz = -7; dz <= 7; dz++) {
                    BlockState state = level.getBlockState(origin.offset(dx, dy, dz));
                    if (state.is(ModBlocks.MYCELIAL_STONE.get())
                            || state.is(ModBlocks.MYCELIAL_ARCH_BRICK.get())
                            || state.is(ModBlocks.CHITIN_PILLAR.get())) {
                        stoneCount++;
                    }
                }
            }
        }

        int myceliumCount = 0;
        BlockPos ground = origin.below();
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                if (level.getBlockState(ground.offset(dx, 0, dz)).is(ModBlocks.CREEPING_MYCELIUM.get())) {
                    myceliumCount++;
                }
            }
        }

        boolean hasIncubator = level.getBlockState(origin).is(ModBlocks.INCUBATOR_NODE.get());
        boolean hasSentinel = level.getBlockState(origin.above(3)).is(ModBlocks.SENTINEL_NODE.get());

        boolean hasChestLoot = false;
        BlockPos chestPos = origin.east();
        if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
            boolean hasBiomass = false;
            boolean hasChitin = false;
            boolean hasSpore = false;
            boolean hasCore = false;
            for (int i = 0; i < chest.getContainerSize(); i++) {
                ItemStack stack = chest.getItem(i);
                if (stack.is(ModItems.MYCELIAL_BIOMASS.get())) {
                    hasBiomass = true;
                } else if (stack.is(ModItems.CHITIN_PLATE.get())) {
                    hasChitin = true;
                } else if (stack.is(ModItems.LATENT_SPORE.get())) {
                    hasSpore = true;
                } else if (stack.is(ModItems.SYNAPTIC_CORE.get())) {
                    hasCore = true;
                }
            }
            hasChestLoot = hasBiomass && hasChitin && hasSpore && hasCore;
        }

        boolean trackerRegistered = tracker.getNodeType(origin) == SynapticNodeType.INCUBATOR
                && tracker.getNodeType(origin.above(3)) == SynapticNodeType.SENTINEL;

        boolean valid = stoneCount >= 12
                && myceliumCount >= 12
                && hasIncubator
                && hasSentinel
                && hasChestLoot
                && trackerRegistered;

        return new HiveIntegrityReport(
                origin, stoneCount, myceliumCount, hasIncubator, hasSentinel, hasChestLoot, trackerRegistered, valid);
    }

    private static SanctumGridStats emptyGridStats() {
        return new SanctumGridStats(false, 0, 0, 0, "none", 0, DistanceStats.empty(), DistanceStats.empty(), false);
    }

    public static SanctumGridStats auditSanctumJigsawGrid(ServerLevel level, ChunkPos centerChunk, int gridChunks) {
        return auditStructureSetGrid(level, HIVE_SANCTUM_SET, centerChunk, gridChunks);
    }

    public static SanctumGridStats auditStructureSetGrid(
            ServerLevel level, ResourceKey<StructureSet> setKey, ChunkPos centerChunk, int gridChunks) {
        Optional<Registry<StructureSet>> optReg = level.registryAccess().registry(Registries.STRUCTURE_SET);
        if (optReg.isEmpty()) {
            return new SanctumGridStats(
                    false, gridChunks, 0, 0, "none", 0, DistanceStats.empty(), DistanceStats.empty(), false);
        }
        StructureSet set = optReg.get().get(setKey);
        if (set == null || !(set.placement() instanceof RandomSpreadStructurePlacement spread)) {
            return new SanctumGridStats(
                    false, gridChunks, 0, 0, "none", 0, DistanceStats.empty(), DistanceStats.empty(), false);
        }

        int spacing = spread.spacing();
        int separation = spread.separation();
        String spreadType = spread.spreadType().getSerializedName();
        long seed = level.getSeed();

        int half = Math.max(1, gridChunks / 2);
        int minCx = centerChunk.x - half;
        int maxCx = centerChunk.x + half;
        int minCz = centerChunk.z - half;
        int maxCz = centerChunk.z + half;

        int minRegX = Math.floorDiv(minCx, spacing);
        int maxRegX = Math.floorDiv(maxCx, spacing);
        int minRegZ = Math.floorDiv(minCz, spacing);
        int maxRegZ = Math.floorDiv(maxCz, spacing);

        List<BlockPos> chunkCoords = new ArrayList<>();
        List<BlockPos> blockCoords = new ArrayList<>();

        for (int rx = minRegX; rx <= maxRegX; rx++) {
            for (int rz = minRegZ; rz <= maxRegZ; rz++) {
                ChunkPos candidate = spread.getPotentialStructureChunk(seed, rx * spacing, rz * spacing);
                if (candidate.x >= minCx && candidate.x <= maxCx && candidate.z >= minCz && candidate.z <= maxCz) {
                    chunkCoords.add(new BlockPos(candidate.x, 0, candidate.z));
                    blockCoords.add(new BlockPos(candidate.getMiddleBlockX(), 0, candidate.getMiddleBlockZ()));
                }
            }
        }

        DistanceStats chunkNn = computeNearestNeighbor(chunkCoords, chunkCoords, true, true);
        DistanceStats blockNn = computeNearestNeighbor(blockCoords, blockCoords, true, true);
        boolean invariantOk = chunkCoords.size() < 2 || chunkNn.min() + 1e-6 >= separation;

        return new SanctumGridStats(
                true, gridChunks, spacing, separation, spreadType, chunkCoords.size(), chunkNn, blockNn, invariantOk);
    }

    public static DistanceStats computeNearestNeighbor(
            List<BlockPos> sources, List<BlockPos> targets, boolean excludeSelf, boolean horizontalOnly) {
        if (sources.isEmpty() || targets.isEmpty() || (excludeSelf && sources == targets && sources.size() < 2)) {
            return DistanceStats.empty();
        }
        List<Double> distances = new ArrayList<>(sources.size());
        for (int i = 0; i < sources.size(); i++) {
            BlockPos a = sources.get(i);
            double bestSq = Double.MAX_VALUE;
            for (int j = 0; j < targets.size(); j++) {
                if (excludeSelf && i == j && a.equals(targets.get(j))) {
                    continue;
                }
                BlockPos b = targets.get(j);
                double dx = a.getX() - b.getX();
                double dz = a.getZ() - b.getZ();
                double dy = horizontalOnly ? 0.0 : (a.getY() - b.getY());
                double distSq = dx * dx + dy * dy + dz * dz;
                if (distSq < bestSq) {
                    bestSq = distSq;
                }
            }
            if (bestSq < Double.MAX_VALUE) {
                distances.add(Math.sqrt(bestSq));
            }
        }
        if (distances.isEmpty()) {
            return DistanceStats.empty();
        }
        Collections.sort(distances);
        double sum = 0.0;
        for (double d : distances) {
            sum += d;
        }
        double min = distances.get(0);
        double max = distances.get(distances.size() - 1);
        double mean = sum / distances.size();
        double p50 = percentile(distances, 0.50);
        double p90 = percentile(distances, 0.90);
        return new DistanceStats(distances.size(), min, mean, p50, p90, max);
    }

    public static NetworkStats computeNetworkStats(
            List<BlockPos> nodes, int linkRadius, PurificationZoneTracker tracker) {
        int n = nodes.size();
        if (n == 0) {
            return new NetworkStats(0, 0, 0, 0, 0, 0.0);
        }
        SimpleGraph<Integer, DefaultEdge> graph = new SimpleGraph<>(DefaultEdge.class);
        for (int i = 0; i < n; i++) {
            graph.addVertex(i);
        }
        int links = 0;
        for (int i = 0; i < n; i++) {
            BlockPos a = nodes.get(i);
            boolean aProtected = tracker != null && tracker.isProtected(a);
            if (aProtected) {
                continue;
            }
            for (int j = i + 1; j < n; j++) {
                BlockPos b = nodes.get(j);
                boolean bProtected = tracker != null && tracker.isProtected(b);
                if (bProtected) {
                    continue;
                }
                if (PurificationZoneTracker.isWithinLinkRange(a, b, linkRadius)
                        && (tracker == null || !tracker.isSegmentBlockedByPylon(a, b))) {
                    graph.addEdge(i, j);
                    links++;
                }
            }
        }

        var components = new ConnectivityInspector<>(graph).connectedSets();
        int largest = 0;
        int isolated = 0;
        for (var component : components) {
            int size = component.size();
            largest = Math.max(largest, size);
            if (size == 1) {
                isolated++;
            }
        }

        double isolationRatio = (double) isolated / (double) n;
        return new NetworkStats(n, links, components.size(), largest, isolated, isolationRatio);
    }

    public static Optional<Path> writeDiagnosticFiles(WorldgenAuditReport report) {
        try {
            Path cwd = Path.of("").toAbsolutePath().normalize();
            Path repoRoot = resolveRepoRoot(cwd);
            Path diagDir = repoRoot.resolve("artifacts").resolve("diagnostics");
            Files.createDirectories(diagDir);

            String json = GSON.toJson(report.toJson());
            Path latest = diagDir.resolve("worldgen-audit-latest.json");
            Path stamped = diagDir.resolve("worldgen-audit-" + FILE_TS.format(Instant.now()) + ".json");
            Files.writeString(latest, json, StandardCharsets.UTF_8);
            Files.writeString(stamped, json, StandardCharsets.UTF_8);
            return Optional.of(latest);
        } catch (IOException ex) {
            MycelialMind.LOGGER.warn("Failed to write worldgen audit JSON report", ex);
            return Optional.empty();
        }
    }

    private static Path resolveRepoRoot(Path cwd) {
        Path cur = cwd;
        for (int i = 0; i < 6 && cur != null; i++) {
            if (Files.isRegularFile(cur.resolve("build.gradle")) && Files.isDirectory(cur.resolve("src"))) {
                return cur;
            }
            cur = cur.getParent();
        }
        return cwd;
    }

    private static double percentile(List<Double> sorted, double q) {
        return Quantile.withDefaults().with(Quantile.EstimationMethod.HF7).evaluate(sorted.size(), sorted::get, q);
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    private static double round3(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }
}
