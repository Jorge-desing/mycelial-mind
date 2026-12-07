package com.alex.mycelialmind.util.perf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.alex.mycelialmind.hive.HiveInfluenceMap;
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
}
