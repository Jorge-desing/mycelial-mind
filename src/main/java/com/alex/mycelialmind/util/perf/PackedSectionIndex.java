package com.alex.mycelialmind.util.perf;

/**
 * Bit-packed 12-bit index helpers for local chunk-section coordinates {@code (x, y, z) in [0..15]}.
 * Mirrors the {@code (y << 8) | (z << 4) | x} layout used in compact 4096-entry section arrays.
 */
public final class PackedSectionIndex {
    public static final int SECTION_VOLUME = 4096;

    private PackedSectionIndex() {}

    /** Packs local section coordinates {@code (lx, ly, lz)} into {@code [0..4095]}. */
    public static int pack(int lx, int ly, int lz) {
        return ((ly & 0xF) << 8) | ((lz & 0xF) << 4) | (lx & 0xF);
    }

    /** Unpacks local X coordinate {@code [0..15]} from a packed section index. */
    public static int unpackX(int packed) {
        return packed & 0xF;
    }

    /** Unpacks local Z coordinate {@code [0..15]} from a packed section index. */
    public static int unpackZ(int packed) {
        return (packed >>> 4) & 0xF;
    }

    /** Unpacks local Y coordinate {@code [0..15]} from a packed section index. */
    public static int unpackY(int packed) {
        return (packed >>> 8) & 0xF;
    }
}
