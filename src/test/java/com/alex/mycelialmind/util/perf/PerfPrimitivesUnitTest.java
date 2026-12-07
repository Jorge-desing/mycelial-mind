package com.alex.mycelialmind.util.perf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainBlackboard;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainKey;
import com.alex.mycelialmind.hive.HiveInfluenceMap;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/**
 * Pure JUnit 5 verification suite for the clean-room performance optimization primitives
 * and unboxed {@link HiveInfluenceMap} behavior.
 */
class PerfPrimitivesUnitTest {

    @Test
    void directMappedCacheAvoidsReevaluatingHitsAndHandlesCollisions() {
        AtomicInteger calls = new AtomicInteger();
        DirectMappedPredicateCache<String> cache = new DirectMappedPredicateCache<>(4, s -> {
            calls.incrementAndGet();
            return s.startsWith("hit");
        });
        assertEquals(4, cache.capacity());

        String a = "hit-alpha";
        String b = "miss-beta";
        assertTrue(cache.get(a));
        assertTrue(cache.get(a));
        assertFalse(cache.get(b));
        assertFalse(cache.get(b));
        assertEquals(2, calls.get());

        // Stress direct-mapped eviction across distinct flyweight instances while staying exact.
        String[] many = new String[16];
        for (int i = 0; i < many.length; i++) {
            many[i] = (i % 2 == 0 ? "hit-" : "miss-") + i;
            boolean expected = i % 2 == 0;
            assertEquals(expected, cache.get(many[i]));
        }

        cache.clear();
        int before = calls.get();
        assertTrue(cache.get(a));
        assertEquals(before + 1, calls.get());

        assertThrows(IllegalArgumentException.class, () -> new DirectMappedPredicateCache<>(3, s -> true));
        assertThrows(IllegalArgumentException.class, () -> new DirectMappedPredicateCache<>(1, s -> true));
    }

    @Test
    void directMappedCacheTwoWayAssociativityEliminatesPairwiseThrashing() {
        AtomicInteger calls = new AtomicInteger();
        // capacity=2 yields 1 bucket with 2 ways so every key maps into the same bucket.
        DirectMappedPredicateCache<String> singleBucketCache = new DirectMappedPredicateCache<>(2, s -> {
            calls.incrementAndGet();
            return s.startsWith("allow");
        });
        assertEquals(2, singleBucketCache.capacity());

        String first = "allow-1";
        String second = "deny-2";
        String third = "allow-3";
        assertTrue(singleBucketCache.get(first));
        assertFalse(singleBucketCache.get(second));
        assertEquals(2, calls.get());

        for (int i = 0; i < 10; i++) {
            assertTrue(singleBucketCache.get(first));
            assertFalse(singleBucketCache.get(second));
        }
        assertEquals(2, calls.get());

        assertTrue(singleBucketCache.get(third));
        assertEquals(3, calls.get());
        assertFalse(singleBucketCache.get(second));
        assertEquals(3, calls.get());
    }

    @Test
    void compactVoxelVisibilityCachePacksFourStatesPerByteAndResetsCleanly() {
        CompactVoxelVisibilityCache cache = new CompactVoxelVisibilityCache(4);
        assertEquals(729, cache.volume());
        assertEquals(183, cache.byteLength());

        cache.reset(10, 64, -20);
        assertTrue(cache.inBounds(10, 64, -20));
        assertTrue(cache.inBounds(14, 68, -16));
        assertFalse(cache.inBounds(15, 64, -20));
        assertEquals(CompactVoxelVisibilityCache.OUT_OF_BOUNDS, cache.getState(15, 64, -20));

        // Verify adjacent 2-bit slots inside the same packed byte do not clobber one another.
        cache.setVisible(6, 60, -24);
        cache.setHidden(7, 60, -24);
        cache.setState(8, 60, -24, 3);
        assertEquals(CompactVoxelVisibilityCache.VISIBLE, cache.getState(6, 60, -24));
        assertEquals(CompactVoxelVisibilityCache.HIDDEN, cache.getState(7, 60, -24));
        assertEquals(3, cache.getState(8, 60, -24));
        assertEquals(CompactVoxelVisibilityCache.UNKNOWN, cache.getState(9, 60, -24));

        cache.reset(0, 0, 0);
        assertEquals(CompactVoxelVisibilityCache.OUT_OF_BOUNDS, cache.getState(6, 60, -24));
        assertEquals(CompactVoxelVisibilityCache.UNKNOWN, cache.getState(0, 0, 0));

        assertThrows(IllegalArgumentException.class, () -> new CompactVoxelVisibilityCache(-1));
        assertThrows(IllegalArgumentException.class, () -> new CompactVoxelVisibilityCache(65));
        assertThrows(IllegalArgumentException.class, () -> cache.setState(0, 0, 0, 4));
    }

    @Test
    void packedSectionIndexRoundTripsAll4096LocalCoordinates() {
        assertEquals(4096, PackedSectionIndex.SECTION_VOLUME);
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    int packed = PackedSectionIndex.pack(x, y, z);
                    assertTrue(packed >= 0 && packed < PackedSectionIndex.SECTION_VOLUME);
                    assertEquals(x, PackedSectionIndex.unpackX(packed));
                    assertEquals(y, PackedSectionIndex.unpackY(packed));
                    assertEquals(z, PackedSectionIndex.unpackZ(packed));
                }
            }
        }
    }

    @Test
    void packedColorArgbRoundTripsChannelsAndNormalizedFloats() {
        int color = PackedColorArgb.pack(0xAB, 0x12, 0x34, 0x56);
        assertEquals(0xAB123456, color);
        assertEquals(0xAB, PackedColorArgb.alpha(color));
        assertEquals(0x12, PackedColorArgb.red(color));
        assertEquals(0x34, PackedColorArgb.green(color));
        assertEquals(0x56, PackedColorArgb.blue(color));
        assertEquals(0xFF123456, PackedColorArgb.withAlpha(color, 0xFF));

        int white = PackedColorArgb.packFloats(1.0F, 1.0F, 1.0F, 1.0F);
        assertEquals(0xFFFFFFFF, white);
    }

    @Test
    void mycelialDirectionsCoversAllCardinalAxesWithoutCloning() {
        assertEquals(6, MycelialDirections.count());
        assertEquals(6, MycelialDirections.ALL.size());
        assertEquals(4, MycelialDirections.HORIZONTAL.size());
        assertEquals(2, MycelialDirections.VERTICAL.size());
        for (int i = 0; i < MycelialDirections.count(); i++) {
            assertEquals(MycelialDirections.ALL.get(i), MycelialDirections.byIndex(i));
        }
        assertThrows(
                UnsupportedOperationException.class, () -> MycelialDirections.ALL.add(MycelialDirections.byIndex(0)));
    }

    @Test
    void hiveInfluenceMapPreservesExactDiffusionTraumaAndDecayWithoutBoxing() {
        HiveInfluenceMap map = new HiveInfluenceMap();
        BlockPos origin = new BlockPos(8, 64, 8);

        HiveInfluenceMap.Cell emptySample = map.sample(origin);
        assertEquals(0.0F, emptySample.control(), 1.0E-5F);
        assertEquals(0.0F, emptySample.trauma(), 1.0E-5F);

        map.addInfluence(origin, 0.50F, 0.40F, 0.30F);
        assertEquals(5, map.cellCount());
        HiveInfluenceMap.Cell center = map.sample(origin);
        assertEquals(0.50F, center.control(), 1.0E-5F);
        assertEquals(0.40F, center.threat(), 1.0E-5F);
        assertEquals(0.30F, center.pheromone(), 1.0E-5F);

        HiveInfluenceMap.Cell east = map.sample(origin.offset(16, 0, 0));
        assertEquals(0.50F * 0.35F, east.control(), 1.0E-5F);

        map.addTrauma(new BlockPos(24, 64, 8), 0.60F);
        assertTrue(map.sample(new BlockPos(24, 64, 8)).trauma() >= 0.60F);
        assertTrue(map.sampleTraumaEscapeVector(new BlockPos(8, 64, 8)).x < 0.0D);

        map.stepDecay(0.0F);
        assertTrue(map.cellCount() < 5);

        map.clear();
        assertEquals(0, map.cellCount());
    }

    @Test
    void bitMaskedListSkipsInactiveElementsInOrder() {
        BitMaskedList<String> masked = new BitMaskedList<>(4);
        String a = "sensor-a";
        String b = "sensor-b";
        String c = "sensor-c";
        masked.add(a, true);
        masked.add(b, false);
        masked.add(c, true);
        assertEquals(3, masked.totalSize());
        assertEquals(2, masked.activeCount());
        assertTrue(masked.contains(b));
        assertFalse(masked.contains(new String("sensor-a")));
        assertEquals(b, masked.get(1));

        List<String> seen = new ArrayList<>();
        masked.forEachActive(seen::add);
        assertEquals(List.of(a, c), seen);

        assertEquals(0, masked.nextActiveIndex(0));
        assertEquals(2, masked.nextActiveIndex(1));
        assertEquals(-1, masked.nextActiveIndex(3));
        assertEquals(-1, masked.nextActiveIndex(-1));

        assertTrue(masked.setActive(b, true));
        assertTrue(masked.setActive(a, false));
        assertFalse(masked.setActive("missing", true));
        assertFalse(masked.isActive(a));
        assertTrue(masked.isActive(b));
        assertTrue(masked.isActiveAt(1));
        masked.setActiveAt(1, false);
        assertFalse(masked.isActiveAt(1));
        masked.setActiveAt(1, true);

        seen.clear();
        masked.forEachActive(seen::add);
        assertEquals(List.of(b, c), seen);

        // Swap-with-last removal compacts active mask without shifting remaining active flags.
        assertTrue(masked.remove(a));
        assertFalse(masked.remove(a));
        assertFalse(masked.contains(a));
        assertEquals(2, masked.totalSize());
        assertEquals(2, masked.activeCount());
        assertTrue(masked.isActive(c));
        assertTrue(masked.isActive(b));

        masked.setAllActive(false);
        assertEquals(0, masked.activeCount());
        masked.setAllActive(true);
        assertEquals(2, masked.activeCount());

        masked.clear();
        assertEquals(0, masked.totalSize());
        assertEquals(0, masked.activeCount());
    }

    @Test
    void hashedReferenceListPreservesOrderAndFastRejects() {
        HashedReferenceList<String> list = new HashedReferenceList<>(4);
        String s1 = "node-1";
        String s2 = "node-2";
        String s3 = "node-3";
        assertTrue(list.add(s1));
        assertFalse(list.add(s1));
        assertTrue(list.add(s2));
        assertTrue(list.add(s3));

        assertEquals(3, list.size());
        assertTrue(list.contains(s2));
        assertFalse(list.contains(new String("node-1"))); // Reference identity semantics

        List<String> iterated = new ArrayList<>();
        list.forEach(iterated::add);
        assertEquals(List.of(s1, s2, s3), iterated);

        assertTrue(list.remove(s2));
        assertFalse(list.remove("not-present"));
        assertEquals(List.of(s1, s3), List.of(list.get(0), list.get(1)));

        list.clear();
        assertTrue(list.isEmpty());
    }

    @Test
    void syncPayloadDeduplicatorSuppressesDuplicatesUntilHeartbeatOrChange() {
        SyncPayloadDeduplicator<UUID, String> dedup = new SyncPayloadDeduplicator<>(100L);
        assertEquals(100L, dedup.heartbeatTicks());
        UUID p1 = UUID.randomUUID();

        assertTrue(dedup.shouldSend(p1, "state-v1", 10L));
        assertEquals(1, dedup.trackedCount());
        // Duplicate within heartbeat window is suppressed.
        assertFalse(dedup.shouldSend(p1, "state-v1", 50L));
        // Any payload mutation triggers immediate resend.
        assertTrue(dedup.shouldSend(p1, "state-v2", 55L));
        assertFalse(dedup.shouldSend(p1, "state-v2", 154L));
        // Heartbeat elapsed forces periodic refresh.
        assertTrue(dedup.shouldSend(p1, "state-v2", 155L));

        dedup.recordSent(p1, "state-v3", 200L);
        assertFalse(dedup.shouldSend(p1, "state-v3", 250L));

        dedup.invalidate(p1);
        assertEquals(0, dedup.trackedCount());
        assertTrue(dedup.shouldSend(p1, "state-v3", 251L));

        dedup.clear();
        assertEquals(0, dedup.trackedCount());
        assertThrows(IllegalArgumentException.class, () -> new SyncPayloadDeduplicator<UUID, String>(0L));
    }

    @Test
    void spatialCoalescerEnforcesBucketCapsWithoutBoxing() {
        SpatialCoalescer coalescer = new SpatialCoalescer(2); // 4x4x4 cells
        assertEquals(2, coalescer.cellShift());
        assertTrue(coalescer.tryAccept(0, 64, 0, 2));
        assertTrue(coalescer.tryAccept(3, 67, 3, 2)); // Same 4x4x4 bucket
        assertFalse(coalescer.tryAccept(1, 65, 2, 2)); // Cap reached
        assertTrue(coalescer.tryAccept(4, 64, 0, 2)); // Neighbor bucket
        assertEquals(2, coalescer.cellCount());
        assertEquals(2, coalescer.getCount(0, 64, 0));

        assertEquals(15, coalescer.addAmount(4, 64, 0, 14));
        assertEquals(0, coalescer.addAmount(4, 64, 0, -15));
        assertEquals(1, coalescer.cellCount());
        coalescer.removeCell(0, 64, 0);
        assertEquals(0, coalescer.cellCount());

        coalescer.clear();
        assertEquals(0, coalescer.cellCount());
        assertThrows(IllegalArgumentException.class, () -> new SpatialCoalescer(-1));
        assertThrows(IllegalArgumentException.class, () -> new SpatialCoalescer(9));
    }

    @Test
    void hiveBrainBlackboardTracksModificationRevision() {
        HiveBrainBlackboard blackboard = new HiveBrainBlackboard();
        HiveBrainKey<Integer> key = HiveBrainKey.of("perf_test_rev", Integer.class);
        assertEquals(0L, blackboard.getModificationRevision());

        blackboard.set(key, 42);
        long rev1 = blackboard.getModificationRevision();
        assertTrue(rev1 > 0L);

        blackboard.remove(key);
        long rev2 = blackboard.getModificationRevision();
        assertTrue(rev2 > rev1);

        // Removing an absent key does not bump revision.
        blackboard.remove(key);
        assertEquals(rev2, blackboard.getModificationRevision());

        blackboard.setCooldown("burst", 10L, 5);
        long rev3 = blackboard.getModificationRevision();
        assertTrue(rev3 > rev2);
        assertTrue(blackboard.isOnCooldown("burst", 12L));
        assertFalse(blackboard.isOnCooldown("burst", 20L));
        assertTrue(blackboard.getModificationRevision() > rev3);
    }
}
