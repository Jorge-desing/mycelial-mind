package com.alex.mycelialmind;

import static org.junit.jupiter.api.Assertions.*;

import com.alex.mycelialmind.colony.ColonySiteHabit;
import com.alex.mycelialmind.colony.SymbiontCaste;
import com.alex.mycelialmind.colony.SymbiontRank;
import com.alex.mycelialmind.colony.SymbiontTemperament;
import com.alex.mycelialmind.config.MycelialConfig;
import com.alex.mycelialmind.hive.AdaptationTrait;
import com.alex.mycelialmind.hive.HiveMindSavedData;
import com.alex.mycelialmind.hive.HiveSynergy;
import com.alex.mycelialmind.hive.HiveWaveDirector;
import com.alex.mycelialmind.hive.ProgressionGoalEngine;
import com.alex.mycelialmind.hive.StimulusType;
import com.alex.mycelialmind.hive.SynapticCommandSystem;
import com.alex.mycelialmind.network.ClientColonyCache;
import com.alex.mycelialmind.network.ClientExpeditionCache;
import com.alex.mycelialmind.network.DiscoverySyncPayload;
import com.alex.mycelialmind.network.EnclaveDirectoryPayload;
import com.alex.mycelialmind.network.HiveSyncPayload;
import com.alex.mycelialmind.network.PinExpeditionGoalPayload;
import com.alex.mycelialmind.network.PostMatriarchExpeditionSyncPayload;
import com.alex.mycelialmind.network.SovereignColonySyncPayload;
import com.alex.mycelialmind.network.SymbiosisSyncPayload;
import com.alex.mycelialmind.symbiosis.PlayerSymbiosisData;
import com.alex.mycelialmind.symbiosis.SymbioticMutagen;
import com.alex.mycelialmind.test.MycelialGameTestRegistry;
import com.alex.mycelialmind.world.DimensionalHomeostasisEngine;
import com.alex.mycelialmind.world.SynapticNodeType;
import com.alex.mycelialmind.world.WorldgenAuditEngine;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;

/**
 * Pure-logic tests migrated from MycelialGameTests so they execute in headless
 * JUnit 5 milliseconds without requiring a full MinecraftServer / ServerLevel tick.
 */
class MigratedGameTestLogicTest {

    @Test
    void sovereignColonySyncPayloadRoundTripIncludesCourierWorker() {
        BlockPos nexus = new BlockPos(12, 64, -8);
        BlockPos outpost = new BlockPos(20, 64, -8);
        UUID courierId = UUID.fromString("f7a71d64-fec4-4c35-b2fc-42d43eaf6710");
        var courier = new ClientColonyCache.WorkerSnapshot(
                courierId,
                SymbiontCaste.COURIER,
                SymbiontRank.ADEPT,
                SymbiontTemperament.CURIOUS,
                82,
                17,
                91,
                false,
                125);
        var memory = new ClientColonyCache.SiteMemorySnapshot(
                nexus, ColonySiteHabit.ESCORTED_COURIER.ordinal(), ColonySiteHabit.NONE.ordinal(), 2, 2, 0, 1, 2);
        var reconstructionWitness = new ClientColonyCache.ReconstructionWitnessSnapshot(
                courierId, ColonySiteHabit.ESCORTED_COURIER.ordinal(), outpost, 2);
        var reconstruction = new ClientColonyCache.ReconstructionSnapshot(
                outpost, nexus, true, 123L, 0b101, 0b001, courierId, 1, null, 0, 0, List.of(reconstructionWitness));
        SovereignColonySyncPayload original = new SovereignColonySyncPayload(
                true,
                true,
                nexus,
                2,
                40,
                8,
                96,
                250,
                3,
                91,
                1,
                1,
                0,
                2,
                1,
                0,
                List.of(courier),
                List.of(memory),
                true,
                nexus,
                outpost,
                ColonySiteHabit.ESCORTED_COURIER.ordinal(),
                true,
                List.of(reconstruction),
                true);
        ByteBuf buf = Unpooled.buffer();
        try {
            SovereignColonySyncPayload.STREAM_CODEC.encode(buf, original);
            SovereignColonySyncPayload decoded = SovereignColonySyncPayload.STREAM_CODEC.decode(buf);

            assertEquals(original, decoded);
            assertEquals(1, decoded.workers().size());
            assertEquals(courierId, decoded.workers().get(0).workerId());
            assertEquals(SymbiontCaste.COURIER, decoded.workers().get(0).caste());
            assertEquals(ColonySiteHabit.ESCORTED_COURIER.ordinal(), decoded.memoryTransferHabit());
            assertEquals(List.of(reconstruction), decoded.reconstructions());
        } finally {
            buf.release();
        }
    }

    @Test
    void hiveMindSavedDataBoundsAndNbtRoundTripPreserveMemoryFields() {
        HiveMindSavedData hive = new HiveMindSavedData();
        hive.addThreatPenalty(37.0);
        hive.addThreatPenalty(Double.NaN);
        hive.addThreatPenalty(-50.0);
        hive.recordStimulus(StimulusType.MAGIC, Double.NaN, 5L);
        hive.recordStimulus(StimulusType.EXPLOSION, -50.0, 6L);
        for (int i = 0; i < 30; i++) {
            hive.recordCombatHotspot(new BlockPos(i * 32, 64, i * 32), 10.0 + i, i, StimulusType.FIRE);
        }
        hive.recordMobCasualty(StimulusType.PROJECTILE);
        hive.recordMobCasualty(StimulusType.PROJECTILE);
        hive.reinforceTraitMastery(AdaptationTrait.MELEE_THORNS, 0.50);

        assertEquals(37.0, hive.getThreatLevel(), 0.0);
        assertEquals(0.0, hive.getStimulusScore(StimulusType.MAGIC), 0.0);
        assertEquals(0.0, hive.getStimulusScore(StimulusType.EXPLOSION), 0.0);
        assertEquals(HiveMindSavedData.MAX_HOTSPOTS, hive.getHotspots().size());
        assertEquals(new BlockPos(6 * 32, 64, 6 * 32), hive.getHotspots().get(0).pos());

        CompoundTag tag = hive.save(new CompoundTag(), null);
        tag.putDouble("ThreatLevel", 150.0);
        CompoundTag stimuli = tag.getCompound("Stimuli");
        stimuli.putDouble(StimulusType.MELEE.id(), 40.0);
        stimuli.putDouble(StimulusType.FIRE.id(), 210.0);
        stimuli.putDouble(StimulusType.MAGIC.id(), 15.0);
        stimuli.putDouble(StimulusType.EXPLOSION.id(), -50.0);
        tag.put("Stimuli", stimuli);
        tag.putInt("ActiveTraitMask", 1 << AdaptationTrait.FIRE_RESISTANT.ordinal());
        tag.putInt("Tier2TraitMask", 1 << AdaptationTrait.FIRE_RESISTANT.ordinal());
        tag.putInt("ActiveSynergyMask", 1 << HiveSynergy.PYROLYTIC_SHELL.ordinal());
        tag.putLong("ActiveTraitStateRevision", 12L);

        HiveMindSavedData loaded = HiveMindSavedData.load(tag, null);

        assertEquals(100.0, loaded.getThreatLevel(), 0.0);
        assertEquals(40.0, loaded.getStimulusScore(StimulusType.MELEE), 0.0);
        assertEquals(210.0, loaded.getStimulusScore(StimulusType.FIRE), 0.0);
        assertEquals(15.0, loaded.getStimulusScore(StimulusType.MAGIC), 0.0);
        assertEquals(0.0, loaded.getStimulusScore(StimulusType.EXPLOSION), 0.0);
        assertEquals(HiveMindSavedData.MAX_HOTSPOTS, loaded.getHotspots().size());
        assertNotNull(loaded.getHottestSpot());
        assertEquals(new BlockPos(29 * 32, 64, 29 * 32), loaded.getHottestSpot().pos());
        assertEquals(StimulusType.FIRE, loaded.getHottestSpot().dominantThreat());
        assertEquals(2, loaded.getCasualties(StimulusType.PROJECTILE));
        assertEquals(StimulusType.PROJECTILE, loaded.getMostLethalStimulus());
        assertEquals(
                hive.getTraitMastery(AdaptationTrait.MELEE_THORNS),
                loaded.getTraitMastery(AdaptationTrait.MELEE_THORNS),
                1.0E-6);
        assertEquals(12L, loaded.getActiveTraitStateRevision());
        assertTrue(loaded.hasTrait(AdaptationTrait.FIRE_RESISTANT));
        assertTrue(loaded.hasTier2Trait(AdaptationTrait.FIRE_RESISTANT));
        assertTrue(loaded.hasSynergy(HiveSynergy.PYROLYTIC_SHELL));

        CompoundTag roundTripTag = loaded.save(new CompoundTag(), null);
        HiveMindSavedData roundTripped = HiveMindSavedData.load(roundTripTag, null);
        assertEquals(100.0, roundTripped.getThreatLevel(), 0.0);
        assertEquals(210.0, roundTripped.getStimulusScore(StimulusType.FIRE), 0.0);
        assertEquals(HiveMindSavedData.MAX_HOTSPOTS, roundTripped.getHotspots().size());
        assertEquals(2, roundTripped.getCasualties(StimulusType.PROJECTILE));
        assertEquals(0.5, roundTripped.getTraitMastery(AdaptationTrait.MELEE_THORNS), 1.0E-6);
        assertEquals(12L, roundTripped.getActiveTraitStateRevision());
        assertTrue(roundTripped.hasSynergy(HiveSynergy.PYROLYTIC_SHELL));
    }

    @Test
    void hiveMindSavedDataLoadSanitizesNonFiniteNbtValues() {
        CompoundTag corrupted = new CompoundTag();
        corrupted.putDouble("ThreatLevel", Double.NaN);
        corrupted.putDouble("DeceptionAppliedBoost", Double.POSITIVE_INFINITY);

        CompoundTag stimuli = new CompoundTag();
        stimuli.putDouble(StimulusType.FIRE.id(), Double.NaN);
        stimuli.putDouble(StimulusType.MAGIC.id(), Double.NEGATIVE_INFINITY);
        corrupted.put("Stimuli", stimuli);

        CompoundTag mastery = new CompoundTag();
        mastery.putDouble(AdaptationTrait.FIRE_RESISTANT.id(), Double.NaN);
        corrupted.put("TraitMastery", mastery);

        CompoundTag habits = new CompoundTag();
        habits.putDouble(com.alex.mycelialmind.hive.PlayerHabit.SHIELD_TURTLE.id(), Double.NaN);
        corrupted.put("Habits", habits);

        net.minecraft.nbt.ListTag hyphalChunks = new net.minecraft.nbt.ListTag();
        CompoundTag badChunk = new CompoundTag();
        badChunk.putLong("Key", net.minecraft.world.level.ChunkPos.asLong(1, 2));
        badChunk.putDouble("Density", Double.NaN);
        badChunk.putInt("Traversals", 1);
        hyphalChunks.add(badChunk);
        corrupted.put("HyphalChunks", hyphalChunks);

        net.minecraft.nbt.ListTag blindSites = new net.minecraft.nbt.ListTag();
        CompoundTag badSite = new CompoundTag();
        badSite.putLong("CorePos", 0L);
        badSite.putString("PrimaryBlock", "minecraft:stone");
        badSite.putString("PillarBlock", "minecraft:deepslate");
        badSite.putString("Proportion", "standard");
        badSite.putDouble("RoomSpan", Double.NaN);
        badSite.putDouble("HWRatio", Double.POSITIVE_INFINITY);
        badSite.putDouble("LightDensity", Double.NEGATIVE_INFINITY);
        badSite.putInt("TotalSteps", 3);
        blindSites.add(badSite);
        corrupted.put("BlindSpotSites", blindSites);

        CompoundTag badArch = new CompoundTag();
        badArch.putDouble("RoomSpan", Double.NaN);
        badArch.putDouble("HWRatio", Double.POSITIVE_INFINITY);
        badArch.putDouble("LightDensity", Double.NEGATIVE_INFINITY);
        corrupted.put("ArchitecturalAccent", badArch);

        HiveMindSavedData loaded = HiveMindSavedData.load(corrupted, null);
        assertEquals(0.0, loaded.getThreatLevel(), 0.0);
        assertEquals(0.0, loaded.getStimulusScore(StimulusType.FIRE), 0.0);
        assertEquals(0.0, loaded.getStimulusScore(StimulusType.MAGIC), 0.0);
        assertEquals(0.0, loaded.getTraitMastery(AdaptationTrait.FIRE_RESISTANT), 0.0);
        assertEquals(0.0, loaded.getHabitScore(com.alex.mycelialmind.hive.PlayerHabit.SHIELD_TURTLE), 0.0);
        assertEquals(0.0, loaded.getHyphalDensity(new net.minecraft.world.level.ChunkPos(1, 2)), 0.0);
        var site = loaded.getBlindSpotSites().iterator().next();
        assertEquals(5.0, site.getRoomSpan(), 0.0);
        assertEquals(1.0, site.getHeightToWidthRatio(), 0.0);
        assertEquals(0.5, site.getLightDensity(), 0.0);
        var arch = loaded.getArchitecturalAccent();
        assertEquals(5.0, arch.typicalRoomSpan(), 0.0);
        assertEquals(1.0, arch.heightToWidthRatio(), 0.0);
        assertEquals(0.5, arch.lightDensity(), 0.0);
    }

    @Test
    void symbiosisSyncPayloadRoundTrip() {
        int mask = (1 << SymbioticMutagen.CHITIN_THORNS.ordinal()) | (1 << SymbioticMutagen.ARCANE_SYNAPSE.ordinal());
        SymbiosisSyncPayload original = new SymbiosisSyncPayload(mask, 2);
        var buf = Unpooled.buffer();
        try {
            SymbiosisSyncPayload.STREAM_CODEC.encode(buf, original);
            SymbiosisSyncPayload decoded = SymbiosisSyncPayload.STREAM_CODEC.decode(buf);

            var decodedSet = decoded.decodeMutagens();
            assertTrue(decodedSet.contains(SymbioticMutagen.CHITIN_THORNS));
            assertTrue(decodedSet.contains(SymbioticMutagen.ARCANE_SYNAPSE));
            assertEquals(2, decoded.infectionLevel());
        } finally {
            buf.release();
        }
    }

    @Test
    void hiveSyncPayloadIncludesTerritoryMarkers() {
        BlockPos anchor = new BlockPos(10, 64, 10);
        BlockPos nodePos = new BlockPos(20, 64, 15);
        BlockPos pylonPos = new BlockPos(5, 64, 5);
        HiveSyncPayload payload = HiveSyncPayload.builder()
                .threatLevel(42.0)
                .traits(Set.of(AdaptationTrait.PROJECTILE_DEFLECT))
                .inProtectedZone(true)
                .nearestNode(nodePos)
                .activeNetworkLinks(2)
                .meleeScore(10)
                .projectileScore(20)
                .fireScore(5)
                .totalNodes(3)
                .totalPylons(1)
                .playerAnchorPos(anchor)
                .nearbyNodes(List.of(new HiveSyncPayload.NodeMarker(nodePos, SynapticNodeType.INCUBATOR)))
                .nearbyPylons(List.of(pylonPos))
                .build();
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            HiveSyncPayload.STREAM_CODEC.encode(buf, payload);
            HiveSyncPayload decoded = HiveSyncPayload.STREAM_CODEC.decode(buf);
            assertEquals(payload.threatLevel(), decoded.threatLevel(), 0.001);
            assertTrue(decoded.decodeTraits().contains(AdaptationTrait.PROJECTILE_DEFLECT));
            assertTrue(decoded.inProtectedZone());
            assertTrue(decoded.hasNearestNode());
            assertEquals(nodePos, decoded.nearestNodePos());
            assertEquals(3, decoded.totalNodes());
            assertEquals(1, decoded.totalPylons());
            assertEquals(1, decoded.nearbyNodes().size());
            assertEquals(
                    SynapticNodeType.INCUBATOR, decoded.nearbyNodes().get(0).type());
            assertEquals(1, decoded.nearbyPylons().size());
            assertEquals(pylonPos, decoded.nearbyPylons().get(0));
        } finally {
            buf.release();
        }
    }

    @Test
    void hiveSyncPayloadV6PreservesFungalTideSeconds() {
        HiveSyncPayload payload = HiveSyncPayload.builder()
                .threatLevel(82.0)
                .traitMask(1)
                .activeNetworkLinks(2)
                .meleeScore(10)
                .projectileScore(20)
                .fireScore(30)
                .totalNodes(4)
                .totalPylons(1)
                .fungalTideSecondsRemaining(275)
                .build();
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            HiveSyncPayload.STREAM_CODEC.encode(buf, payload);
            HiveSyncPayload decoded = HiveSyncPayload.STREAM_CODEC.decode(buf);
            assertEquals(275, decoded.fungalTideSecondsRemaining());
        } finally {
            buf.release();
        }
    }

    @Test
    void worldgenAuditSpatialSpacingAndClusterMetrics() {
        List<BlockPos> outbreaks = List.of(new BlockPos(0, 64, 0), new BlockPos(30, 64, 0), new BlockPos(100, 64, 0));
        var nnStats = WorldgenAuditEngine.computeNearestNeighbor(outbreaks, outbreaks, true, true);
        assertEquals(3, nnStats.count());
        assertEquals(30.0, nnStats.min(), 0.1);
        assertEquals(30.0, nnStats.p50(), 0.1);
        assertEquals(70.0, nnStats.max(), 0.1);

        List<BlockPos> nodes = List.of(new BlockPos(0, 64, 0), new BlockPos(20, 64, 0), new BlockPos(80, 64, 0));
        var netStats = WorldgenAuditEngine.computeNetworkStats(nodes, 28, null);
        assertEquals(1, netStats.activeLinks());
        assertEquals(2, netStats.connectedComponents());
        assertEquals(2, netStats.largestClusterSize());
        assertEquals(1, netStats.isolatedNodes());
    }

    @Test
    void worldgenAuditPreservesQuantilesAndDisconnectedNodes() {
        var empty = WorldgenAuditEngine.computeNearestNeighbor(List.of(), List.of(), false, true);
        assertEquals(0, empty.count());
        var sources =
                List.of(new BlockPos(1, 0, 0), new BlockPos(2, 0, 0), new BlockPos(4, 0, 0), new BlockPos(8, 0, 0));
        var stats = WorldgenAuditEngine.computeNearestNeighbor(sources, List.of(BlockPos.ZERO), false, true);
        assertEquals(3.0, stats.p50(), 1e-12);
        assertEquals(6.8, stats.p90(), 1e-12);
        var single = WorldgenAuditEngine.computeNearestNeighbor(
                List.of(new BlockPos(7, 0, 0)), List.of(BlockPos.ZERO), false, true);
        assertEquals(7.0, single.p90(), 1e-12);
        var noNodes = WorldgenAuditEngine.computeNetworkStats(List.of(), 1, null);
        assertEquals(0, noNodes.connectedComponents());
        var duplicates = WorldgenAuditEngine.computeNetworkStats(
                List.of(BlockPos.ZERO, BlockPos.ZERO, new BlockPos(100, 0, 0)), 1, null);
        assertEquals(1, duplicates.activeLinks());
        assertEquals(2, duplicates.connectedComponents());
        assertEquals(1, duplicates.isolatedNodes());
    }

    @Test
    void worldgenGraphMatchesReferenceAcrossRandomLayouts() {
        var random = new java.util.Random(4271);
        for (int trial = 0; trial < 150; trial++) {
            int count = random.nextInt(30);
            int radius = random.nextInt(20) + 1;
            var nodes = new java.util.ArrayList<BlockPos>();
            for (int i = 0; i < count; i++) {
                nodes.add(new BlockPos(random.nextInt(31) - 15, 64, random.nextInt(31) - 15));
            }
            var parents = new int[count];
            for (int i = 0; i < count; i++) parents[i] = i;
            int links = 0;
            for (int i = 0; i < count; i++) {
                for (int j = i + 1; j < count; j++) {
                    if (com.alex.mycelialmind.world.PurificationZoneTracker.isWithinLinkRange(
                            nodes.get(i), nodes.get(j), radius)) {
                        links++;
                        int a = i, b = j;
                        while (parents[a] != a) a = parents[a];
                        while (parents[b] != b) b = parents[b];
                        parents[a] = b;
                    }
                }
            }
            var sizes = new java.util.HashMap<Integer, Integer>();
            for (int i = 0; i < count; i++) {
                int root = i;
                while (parents[root] != root) root = parents[root];
                sizes.merge(root, 1, Integer::sum);
            }
            var result = WorldgenAuditEngine.computeNetworkStats(nodes, radius, null);
            assertEquals(links, result.activeLinks());
            assertEquals(sizes.size(), result.connectedComponents());
            assertEquals(
                    sizes.values().stream().mapToInt(Integer::intValue).max().orElse(0), result.largestClusterSize());
            assertEquals(sizes.values().stream().filter(size -> size == 1).count(), result.isolatedNodes());
        }
    }

    @Test
    void worldgenQuantilesMatchPreviousInterpolation() {
        var random = new java.util.Random(91284);
        for (int count = 1; count <= 80; count++) {
            var sources = new java.util.ArrayList<BlockPos>();
            var distances = new java.util.ArrayList<Double>();
            for (int i = 0; i < count; i++) {
                int x = random.nextInt(101) - 50;
                int z = random.nextInt(101) - 50;
                sources.add(new BlockPos(x, 0, z));
                distances.add(Math.sqrt((double) x * x + (double) z * z));
            }
            java.util.Collections.sort(distances);
            var stats = WorldgenAuditEngine.computeNearestNeighbor(sources, List.of(BlockPos.ZERO), false, true);
            for (double q : new double[] {0.5, 0.9}) {
                double index = q * (count - 1);
                int lo = (int) Math.floor(index), hi = (int) Math.ceil(index);
                double fraction = index - lo;
                double expected = distances.get(lo) * (1 - fraction) + distances.get(hi) * fraction;
                assertEquals(expected, q == 0.5 ? stats.p50() : stats.p90(), 1e-12);
            }
        }
    }

    @Test
    void hiveSyncPayloadV9PreservesSquadTacticalStatus() {
        HiveSyncPayload original = HiveSyncPayload.builder()
                .threatLevel(55.0)
                .traitMask(1)
                .activeNetworkLinks(2)
                .meleeScore(10)
                .projectileScore(20)
                .totalNodes(1)
                .squadTacticalStatus(SynapticCommandSystem.SquadTacticalStatus.FRENZY.id())
                .squadStatusSecondsRemaining(8)
                .build();
        ByteBuf buf = Unpooled.buffer();
        try {
            HiveSyncPayload.STREAM_CODEC.encode(buf, original);
            HiveSyncPayload decoded = HiveSyncPayload.STREAM_CODEC.decode(buf);
            assertEquals(SynapticCommandSystem.SquadTacticalStatus.FRENZY.id(), decoded.squadTacticalStatus());
            assertEquals(8, decoded.squadStatusSecondsRemaining());
        } finally {
            buf.release();
        }
    }

    @Test
    void discoverySyncAndPinExpeditionGoalPayloadsRoundTrip() {
        DiscoverySyncPayload original = new DiscoverySyncPayload(
                0x15,
                0x02,
                0x01,
                0x04,
                0x07,
                2,
                65,
                2,
                ProgressionGoalEngine.CreatureObservation.CONFIRMED_PROJECTILE_ADAPTATION.id(),
                "minecraft:overworld",
                ProgressionGoalEngine.ExpeditionGoal.USE_TO_ADVANTAGE.id(),
                ProgressionGoalEngine.RESEARCH_BIT_SPORE_FOUND
                        | ProgressionGoalEngine.RESEARCH_BIT_DEFLECTION_WITNESSED
                        | ProgressionGoalEngine.RESEARCH_BIT_ADAPTATION_IDENTIFIED,
                14500,
                2500,
                0x19);
        ByteBuf buf = Unpooled.buffer();
        try {
            DiscoverySyncPayload.STREAM_CODEC.encode(buf, original);
            DiscoverySyncPayload decoded = DiscoverySyncPayload.STREAM_CODEC.decode(buf);
            assertEquals(original, decoded);
            assertEquals("minecraft:overworld", decoded.lastObservationDimension());
            assertEquals(2500, decoded.lastThreatDropPermille());
            assertEquals(0x19, decoded.discoveredEngramsMask());
        } finally {
            buf.release();
        }

        PinExpeditionGoalPayload pinOrig =
                new PinExpeditionGoalPayload(ProgressionGoalEngine.ExpeditionGoal.RECLAIM_CAVE.id());
        ByteBuf pinBuf = Unpooled.buffer();
        try {
            PinExpeditionGoalPayload.STREAM_CODEC.encode(pinBuf, pinOrig);
            PinExpeditionGoalPayload pinDecoded = PinExpeditionGoalPayload.STREAM_CODEC.decode(pinBuf);
            assertEquals(pinOrig, pinDecoded);
        } finally {
            pinBuf.release();
        }
    }

    @Test
    void gameTestRegistryFilterMatchesBatchClassMethodAndGlobs() {
        assertTrue(MycelialGameTestRegistry.matchesFilter("", "MycelialGameTests", "anyTest", "defaultBatch"));
        assertTrue(MycelialGameTestRegistry.matchesFilter(
                "homeostasis", "HomeostasisAndHyphalGameTests", "acidRainTest", "homeostasis"));
        assertTrue(MycelialGameTestRegistry.matchesFilter(
                "HomeostasisAndHyphalGameTests", "HomeostasisAndHyphalGameTests", "acidRainTest", "homeostasis"));
        assertTrue(MycelialGameTestRegistry.matchesFilter(
                "acidRainTest", "HomeostasisAndHyphalGameTests", "acidRainTest", "homeostasis"));
        assertTrue(MycelialGameTestRegistry.matchesFilter(
                "HomeostasisAndHyphalGameTests.acidRainTest",
                "HomeostasisAndHyphalGameTests",
                "acidRainTest",
                "homeostasis"));
        assertTrue(MycelialGameTestRegistry.matchesFilter(
                "other,*Rain*,nope", "HomeostasisAndHyphalGameTests", "acidRainTest", "homeostasis"));
        assertTrue(MycelialGameTestRegistry.matchesFilter(
                "HOMEOSTASIS", "HomeostasisAndHyphalGameTests", "acidRainTest", "homeostasis"));
        assertFalse(MycelialGameTestRegistry.matchesFilter(
                "structures,colony", "HomeostasisAndHyphalGameTests", "acidRainTest", "homeostasis"));
    }

    private static double stimulusForDefaultLearning(double score) {
        return score / MycelialConfig.readDoubleSafe(MycelialConfig.LEARNING_MULTIPLIER);
    }

    @Test
    void waveMilestoneTriggersAndRespectsPylonProtection() {
        HiveMindSavedData hive = new HiveMindSavedData();
        hive.recordStimulus(StimulusType.MELEE, 260.0); // threat += 26.0 (>= 25)

        int milestone = HiveWaveDirector.computePendingMilestone(hive);
        assertEquals(25, milestone, "Expected milestone 25 after MELEE stimulus");

        hive.setLastWaveMilestone(milestone, 1000L);
        assertEquals(
                0,
                HiveWaveDirector.computePendingMilestone(hive),
                "Expected no pending milestone immediately after recording milestone 25.");
    }

    @Test
    void tier2MutationAndSynergyActivation() {
        HiveMindSavedData hive = new HiveMindSavedData();
        double tier1 = MycelialConfig.readDoubleSafe(MycelialConfig.TRAIT_ACTIVATION_THRESHOLD);
        double tier2 = MycelialConfig.getEffectiveTier2ActivationThreshold();
        hive.recordStimulus(StimulusType.FIRE, stimulusForDefaultLearning(tier2 + 1.0), 100L);
        hive.recordStimulus(StimulusType.EXPLOSION, stimulusForDefaultLearning(tier1 + 1.0), 100L);

        assertTrue(
                hive.hasTier2Trait(AdaptationTrait.FIRE_RESISTANT),
                "Expected FIRE_RESISTANT Tier 2 mutation above the configured threshold.");
        assertTrue(
                hive.hasSynergy(HiveSynergy.PYROLYTIC_SHELL),
                "Expected PYROLYTIC_SHELL synergy when FIRE Tier 2 and BLAST Tier 1 are active.");

        double beforeFire = hive.getStimulusScore(StimulusType.FIRE);
        hive.tickDecay(2.0, 200L);
        double decayed = beforeFire - hive.getStimulusScore(StimulusType.FIRE);
        assertTrue(decayed > 2.0, "Expected accelerated Tier 2 decay (>2.0) when stimulus exceeds Tier 1 threshold.");
    }

    @Test
    void nodeDestructionBleedsHiveMemory() {
        HiveMindSavedData hive = new HiveMindSavedData();
        hive.recordStimulus(StimulusType.MELEE, 50.0, 100L);
        double threatBefore = hive.getThreatLevel();
        double meleeBefore = hive.getStimulusScore(StimulusType.MELEE);

        hive.applyNodeDestructionBleed(18.0, 2.5, 120L);
        assertTrue(hive.getStimulusScore(StimulusType.MELEE) < meleeBefore);
        assertTrue(hive.getThreatLevel() < threatBefore);
    }

    @Test
    void symbiosisAttachmentMaxSlotsAndMutagenEffects() {
        PlayerSymbiosisData data = new PlayerSymbiosisData();
        assertTrue(data.equipMutagen(SymbioticMutagen.CHITIN_THORNS));
        assertTrue(data.equipMutagen(SymbioticMutagen.PYRO_GLAND));
        assertFalse(data.equipMutagen(SymbioticMutagen.ARCANE_SYNAPSE));
        assertEquals(1.30, data.getThreatAmplifier(), 0.001);
        data.clearMutagens();
        assertEquals(0, data.getEquippedCount());
    }

    @Test
    void counterSerumBleedsTargetedStimulus() {
        HiveMindSavedData hive = new HiveMindSavedData();
        double initialScore = MycelialConfig.readDoubleSafe(MycelialConfig.TRAIT_ACTIVATION_THRESHOLD) * 1.5;
        hive.recordStimulus(StimulusType.FIRE, stimulusForDefaultLearning(initialScore), 100L);
        assertTrue(hive.hasTrait(AdaptationTrait.FIRE_RESISTANT));

        double bled = hive.bleedStimulusRatio(StimulusType.FIRE, 0.50, 120L);
        assertEquals(initialScore * 0.5, bled, 0.001);
        assertFalse(hive.hasTrait(AdaptationTrait.FIRE_RESISTANT));
    }

    @Test
    void hiveSyncPayloadV4PreservesStimulusScores() {
        HiveMindSavedData hive = new HiveMindSavedData();
        hive.recordStimulus(StimulusType.MELEE, 42.5, 100L);
        hive.recordStimulus(StimulusType.MAGIC, 88.0, 100L);
        hive.recordHabit(com.alex.mycelialmind.hive.PlayerHabit.SHIELD_TURTLE, 24.0);
        hive.recordHabit(com.alex.mycelialmind.hive.PlayerHabit.AERIAL_KITER, 31.5);
        hive.recordHabit(com.alex.mycelialmind.hive.PlayerHabit.TRAP_ENGINEER, 17.25);
        HiveSyncPayload original = HiveSyncPayload.fromSavedData(hive);

        ByteBuf buf = Unpooled.buffer();
        try {
            HiveSyncPayload.STREAM_CODEC.encode(buf, original);
            HiveSyncPayload decoded = HiveSyncPayload.STREAM_CODEC.decode(buf);
            assertEquals(original.meleeScore(), decoded.meleeScore(), 0.001);
            assertEquals(original.magicScore(), decoded.magicScore(), 0.001);
            assertEquals(original.shieldHabitScore(), decoded.shieldHabitScore(), 0.001);
            assertEquals(original.aerialHabitScore(), decoded.aerialHabitScore(), 0.001);
            assertEquals(original.trapHabitScore(), decoded.trapHabitScore(), 0.001);
        } finally {
            buf.release();
        }
    }

    @Test
    void epigeneticHomeostasisDeltaRespectsScarAndResonance() {
        double scarOnly = DimensionalHomeostasisEngine.computeEpigeneticHomeostasisDelta(10.0F, 90.0F, false);
        double scarBuffered = DimensionalHomeostasisEngine.computeEpigeneticHomeostasisDelta(10.0F, 90.0F, true);
        double hyperSaturatedResonant =
                DimensionalHomeostasisEngine.computeEpigeneticHomeostasisDelta(80.0F, 0.0F, true);

        assertTrue(
                scarOnly > 1.0D,
                "Cauterized epigenetic scars must irritate Deep Mycelium homeostasis (" + scarOnly + ").");
        assertTrue(
                scarBuffered < scarOnly,
                "Resonant Sovereign Colony must buffer epigenetic scar irritation (" + scarBuffered + " vs " + scarOnly
                        + ").");
        assertTrue(
                hyperSaturatedResonant < -1.0D,
                "Hyper-saturated soil inside a resonant colony must cool homeostasis stress (" + hyperSaturatedResonant
                        + ").");
    }

    @Test
    @ResourceLock("CLIENT_CACHES")
    void expeditionClientCacheClearsBetweenWorlds() {
        var pos = new BlockPos(12, 50, -32);
        try {
            ClientExpeditionCache.update(PostMatriarchExpeditionSyncPayload.builder()
                    .unlocked(true)
                    .active(true)
                    .activePos(pos.asLong())
                    .outcomeId(1)
                    .palette(2)
                    .progress(1)
                    .siteStress(50)
                    .siteFlags(1)
                    .defensePylon(pos)
                    .pulseInProgress(true)
                    .attackersRemaining(2)
                    .enclaves(List.of(new PostMatriarchExpeditionSyncPayload.Marker(pos, 1, 2, 0, true)))
                    .build());
            ClientExpeditionCache.updateDirectory(new EnclaveDirectoryPayload(
                    1, 7, List.of(new EnclaveDirectoryPayload.Entry(pos, 1, 2, "Route")), pos));
            ClientExpeditionCache.clear();
            assertFalse(ClientExpeditionCache.isUnlocked());
            assertFalse(ClientExpeditionCache.hasActiveExpedition());
            assertTrue(ClientExpeditionCache.getEnclaves().isEmpty());
            assertNull(ClientExpeditionCache.getDirectory().pinned());
            assertTrue(ClientExpeditionCache.getDirectory().entries().isEmpty());
        } finally {
            ClientExpeditionCache.clear();
        }
    }
}
