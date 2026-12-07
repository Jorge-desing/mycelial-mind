package com.alex.mycelialmind.benchmark;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;

@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(2)
@State(Scope.Thread)
public class OptimizationPrimitivesBenchmark {
    private enum SampleAxis {
        DOWN,
        UP,
        NORTH,
        SOUTH,
        WEST,
        EAST;
        static final List<SampleAxis> VALUES = List.of(values());
    }

    private record Slot<T>(T key, boolean value) {}

    private static final class IsolatedDirectMappedCache<T> {
        private final int mask;
        private final Slot<T>[] way0;
        private final Slot<T>[] way1;
        private final Predicate<T> predicate;

        @SuppressWarnings("unchecked")
        IsolatedDirectMappedCache(int capacity, Predicate<T> predicate) {
            int buckets = capacity >>> 1;
            this.mask = buckets - 1;
            this.way0 = (Slot<T>[]) new Slot<?>[buckets];
            this.way1 = (Slot<T>[]) new Slot<?>[buckets];
            this.predicate = predicate;
        }

        boolean get(T key) {
            int h = System.identityHashCode(key);
            h ^= (h >>> 16);
            int bucket = ((h * 0x85ebca6b) ^ ((h * 0x85ebca6b) >>> 13)) & mask;
            Slot<T> s0 = way0[bucket];
            if (s0 != null && s0.key() == key) {
                return s0.value();
            }
            Slot<T> s1 = way1[bucket];
            if (s1 != null && s1.key() == key) {
                return s1.value();
            }
            boolean computed = predicate.test(key);
            way1[bucket] = s0;
            way0[bucket] = new Slot<>(key, computed);
            return computed;
        }
    }

    private Object[] flyweights;
    private int index;
    private IsolatedDirectMappedCache<Object> predicateCache;
    private byte[] packedVisibility;
    private int packedSide;
    private HashMap<Long, Byte> boxedVisibility;
    private Long2ObjectOpenHashMap<Object> primitiveCells;
    private ConcurrentHashMap<Long, Object> boxedCells;
    private long[] chunkKeys;
    private boolean[] denseFlags;
    private BitSet sparseActiveMask;
    private Long2IntOpenHashMap unboxedSpatialCounts;
    private HashMap<Long, Integer> boxedSpatialCounts;

    @Setup(Level.Iteration)
    public void setup() {
        flyweights = new Object[32];
        for (int i = 0; i < flyweights.length; i++) {
            flyweights[i] = new Object();
        }
        predicateCache = new IsolatedDirectMappedCache<>(256, o -> (System.identityHashCode(o) & 1) == 0);
        for (Object obj : flyweights) {
            predicateCache.get(obj);
        }

        int radius = 8;
        packedSide = radius * 2 + 1;
        int volume = packedSide * packedSide * packedSide;
        packedVisibility = new byte[(volume + 3) >> 2];
        Arrays.fill(packedVisibility, (byte) 0x55);
        boxedVisibility = new HashMap<>(volume);

        primitiveCells = new Long2ObjectOpenHashMap<>(64);
        boxedCells = new ConcurrentHashMap<>(64);
        chunkKeys = new long[32];
        denseFlags = new boolean[256];
        sparseActiveMask = new BitSet(256);
        unboxedSpatialCounts = new Long2IntOpenHashMap(64);
        boxedSpatialCounts = new HashMap<>(64);
        Object sentinel = new Object();
        for (int i = 0; i < 32; i++) {
            long k = (((long) i) << 32) | (i & 0xffffffffL);
            chunkKeys[i] = k;
            primitiveCells.put(k, sentinel);
            boxedCells.put(k, sentinel);
            unboxedSpatialCounts.put(k, i);
            boxedSpatialCounts.put(k, i);
        }
        for (int i = 0; i < 256; i += 64) {
            denseFlags[i] = true;
            sparseActiveMask.set(i);
        }

        for (int y = -radius; y <= radius; y++) {
            for (int z = -radius; z <= radius; z++) {
                for (int x = -radius; x <= radius; x++) {
                    boxedVisibility.put(packPos(x, y, z), (byte) 1);
                }
            }
        }
        index = 0;
    }

    private static long packPos(int x, int y, int z) {
        return (((long) x & 0x3FFFFFFL) << 38) | (((long) z & 0x3FFFFFFL) << 12) | ((long) y & 0xFFFL);
    }

    private Object nextKey() {
        Object k = flyweights[index];
        index = (index + 1) & 31;
        return k;
    }

    @Benchmark
    public boolean directMappedPredicateHit() {
        return predicateCache.get(nextKey());
    }

    @Benchmark
    public int enumValuesCloningLoop() {
        int sum = 0;
        for (SampleAxis axis : SampleAxis.values()) {
            sum += axis.ordinal();
        }
        return sum;
    }

    @Benchmark
    public int enumCachedListLoop() {
        int sum = 0;
        List<SampleAxis> list = SampleAxis.VALUES;
        for (int i = 0, len = list.size(); i < len; i++) {
            sum += list.get(i).ordinal();
        }
        return sum;
    }

    @Benchmark
    public int compactVisibilityLookup() {
        int lx = 3 + 8;
        int ly = -2 + 8;
        int lz = 5 + 8;
        int flat = (ly * packedSide + lz) * packedSide + lx;
        int shift = (flat & 3) << 1;
        return (packedVisibility[flat >> 2] >>> shift) & 0x3;
    }

    @Benchmark
    public byte boxedVisibilityLookup() {
        return boxedVisibility.getOrDefault(packPos(3, -2, 5), (byte) 0);
    }

    @Benchmark
    public Object unboxedInfluenceLookup() {
        int idx = index;
        index = (idx + 1) & 31;
        return primitiveCells.get(chunkKeys[idx]);
    }

    @Benchmark
    public Object boxedConcurrentInfluenceLookup() {
        int idx = index;
        index = (idx + 1) & 31;
        return boxedCells.get(chunkKeys[idx]);
    }

    @Benchmark
    public int bitSetMaskedActiveIteration() {
        int sum = 0;
        for (int i = sparseActiveMask.nextSetBit(0); i >= 0; i = sparseActiveMask.nextSetBit(i + 1)) {
            sum += i;
        }
        return sum;
    }

    @Benchmark
    public int fullScanActiveIteration() {
        int sum = 0;
        for (int i = 0; i < denseFlags.length; i++) {
            if (denseFlags[i]) {
                sum += i;
            }
        }
        return sum;
    }

    @Benchmark
    public int unboxedSpatialCoalesceLookup() {
        int idx = index;
        index = (idx + 1) & 31;
        return unboxedSpatialCounts.get(chunkKeys[idx]);
    }

    @Benchmark
    public int boxedSpatialCoalesceLookup() {
        int idx = index;
        index = (idx + 1) & 31;
        return boxedSpatialCounts.getOrDefault(chunkKeys[idx], 0);
    }
}
