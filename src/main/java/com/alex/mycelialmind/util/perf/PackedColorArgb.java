package com.alex.mycelialmind.util.perf;

/**
 * Zero-allocation packed 32-bit ARGB color math utilities ({@code 0xAARRGGBB}).
 */
public final class PackedColorArgb {
    private PackedColorArgb() {}

    /** Packs four 8-bit channels into {@code 0xAARRGGBB}. */
    public static int pack(int alpha, int red, int green, int blue) {
        return ((alpha & 0xFF) << 24) | ((red & 0xFF) << 16) | ((green & 0xFF) << 8) | (blue & 0xFF);
    }

    /** Packs normalized float channels {@code [0..1]} into {@code 0xAARRGGBB}. */
    public static int packFloats(float alpha, float red, float green, float blue) {
        return pack(toByte(alpha), toByte(red), toByte(green), toByte(blue));
    }

    /** Extracts the 8-bit alpha channel {@code [0..255]}. */
    public static int alpha(int argb) {
        return (argb >>> 24) & 0xFF;
    }

    /** Extracts the 8-bit red channel {@code [0..255]}. */
    public static int red(int argb) {
        return (argb >>> 16) & 0xFF;
    }

    /** Extracts the 8-bit green channel {@code [0..255]}. */
    public static int green(int argb) {
        return (argb >>> 8) & 0xFF;
    }

    /** Extracts the 8-bit blue channel {@code [0..255]}. */
    public static int blue(int argb) {
        return argb & 0xFF;
    }

    /** Replaces only the alpha channel of {@code argb}. */
    public static int withAlpha(int argb, int alpha) {
        return (argb & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    private static int toByte(float value) {
        if (value <= 0.0F) {
            return 0;
        }
        if (value >= 1.0F) {
            return 255;
        }
        return Math.round(value * 255.0F);
    }
}
