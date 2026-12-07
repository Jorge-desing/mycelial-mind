package com.alex.mycelialmind.util.perf;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.core.BlockPos;

/**
 * Clean-room bounded spatial coalescer packing coarse {@code (x >> shift, y >> shift, z >> shift)}
 * cell coordinates into primitive {@code long} keys for zero-boxing density caps and aggregation.
 */
public final class SpatialCoalescer {
    private final int cellShift;
    private final Long2IntOpenHashMap counts = new Long2IntOpenHashMap();

    /**
     * @param cellShift bit-shift exponent for cell size {@code 2^cellShift} blocks (in {@code [0, 8]})
     */
    public SpatialCoalescer(int cellShift) {
        if (cellShift < 0 || cellShift > 8) {
            throw new IllegalArgumentException("cellShift must be in [0, 8], got " + cellShift);
        }
        this.cellShift = cellShift;
        this.counts.defaultReturnValue(0);
    }

    public int cellShift() {
        return cellShift;
    }

    /**
     * Increments the count in the quantized cell containing {@code (x, y, z)} only while below
     * {@code maxPerCell}, returning {@code true} if accepted and {@code false} if already saturated.
     */
    public boolean tryAccept(int x, int y, int z, int maxPerCell) {
        if (maxPerCell <= 0) {
            return false;
        }
        long key = cellKey(x, y, z);
        int current = counts.get(key);
        if (current >= maxPerCell) {
            return false;
        }
        counts.put(key, current + 1);
        return true;
    }

    /** Adds {@code delta} to the quantized cell containing {@code (x, y, z)} and returns the updated sum. */
    public int addAmount(int x, int y, int z, int delta) {
        long key = cellKey(x, y, z);
        int next = counts.get(key) + delta;
        if (next == 0) {
            counts.remove(key);
        } else {
            counts.put(key, next);
        }
        return next;
    }

    /** Removes the quantized cell containing {@code (x, y, z)} from active tracking. */
    public void removeCell(int x, int y, int z) {
        counts.remove(cellKey(x, y, z));
    }

    /** Returns the accumulated count/amount in the quantized cell containing {@code (x, y, z)}. */
    public int getCount(int x, int y, int z) {
        return counts.get(cellKey(x, y, z));
    }

    /** Returns the number of active coarse cells. */
    public int cellCount() {
        return counts.size();
    }

    /** Clears all coarse cell counts. */
    public void clear() {
        counts.clear();
    }

    private long cellKey(int x, int y, int z) {
        return BlockPos.asLong(x >> cellShift, y >> cellShift, z >> cellShift);
    }
}
