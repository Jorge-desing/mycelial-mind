package com.alex.mycelialmind.util.perf;

import java.util.Arrays;

/**
 * Clean-room 2-bit packed visibility cache (4 voxel states per byte) for bounded cubic volumes
 * centered on an integer origin, avoiding boxed coordinate maps during short-lived spatial traversals.
 */
public final class CompactVoxelVisibilityCache {
    public static final int UNKNOWN = 0;
    public static final int VISIBLE = 1;
    public static final int HIDDEN = 2;
    public static final int OUT_OF_BOUNDS = -1;

    private final int radius;
    private final int side;
    private final byte[] states;
    private int originX;
    private int originY;
    private int originZ;

    /**
     * Creates a packed visibility cache covering {@code [-radius, +radius]} on all three axes.
     *
     * @param radius inclusive voxel radius (>= 0 and <= 64)
     */
    public CompactVoxelVisibilityCache(int radius) {
        if (radius < 0 || radius > 64) {
            throw new IllegalArgumentException("radius must be in [0, 64], got " + radius);
        }
        this.radius = radius;
        this.side = radius * 2 + 1;
        long total = (long) side * side * side;
        this.states = new byte[(int) ((total + 3L) >> 2)];
    }

    /** Re-centers the volume at {@code (originX, originY, originZ)} and resets all states to {@link #UNKNOWN}. */
    public void reset(int originX, int originY, int originZ) {
        this.originX = originX;
        this.originY = originY;
        this.originZ = originZ;
        Arrays.fill(states, (byte) 0);
    }

    /** Returns true if {@code (x, y, z)} lies within the current centered bounds. */
    public boolean inBounds(int x, int y, int z) {
        int dx = x - originX;
        int dy = y - originY;
        int dz = z - originZ;
        return Math.abs(dx) <= radius && Math.abs(dy) <= radius && Math.abs(dz) <= radius;
    }

    /** Returns the cached 2-bit state for {@code (x, y, z)}, or {@link #OUT_OF_BOUNDS} if outside bounds. */
    public int getState(int x, int y, int z) {
        int flat = flatIndex(x, y, z);
        if (flat < 0) {
            return OUT_OF_BOUNDS;
        }
        int shift = (flat & 3) << 1;
        return (states[flat >> 2] >>> shift) & 0x3;
    }

    /** Marks {@code (x, y, z)} as {@link #VISIBLE} if within bounds. */
    public void setVisible(int x, int y, int z) {
        setState(x, y, z, VISIBLE);
    }

    /** Marks {@code (x, y, z)} as {@link #HIDDEN} if within bounds. */
    public void setHidden(int x, int y, int z) {
        setState(x, y, z, HIDDEN);
    }

    /** Updates the 2-bit state for {@code (x, y, z)} if within bounds. */
    public void setState(int x, int y, int z, int state) {
        if (state < UNKNOWN || state > 3) {
            throw new IllegalArgumentException("state must fit in 2 bits [0..3], got " + state);
        }
        int flat = flatIndex(x, y, z);
        if (flat < 0) {
            return;
        }
        int byteIdx = flat >> 2;
        int shift = (flat & 3) << 1;
        int mask = 0x3 << shift;
        states[byteIdx] = (byte) ((states[byteIdx] & ~mask) | ((state & 0x3) << shift));
    }

    /** Returns the backing byte array length. */
    public int byteLength() {
        return states.length;
    }

    /** Returns the total number of indexed voxels in the cube. */
    public int volume() {
        return side * side * side;
    }

    private int flatIndex(int x, int y, int z) {
        int lx = x - originX + radius;
        int ly = y - originY + radius;
        int lz = z - originZ + radius;
        if (lx < 0 || lx >= side || ly < 0 || ly >= side || lz < 0 || lz >= side) {
            return -1;
        }
        return (ly * side + lz) * side + lx;
    }
}
