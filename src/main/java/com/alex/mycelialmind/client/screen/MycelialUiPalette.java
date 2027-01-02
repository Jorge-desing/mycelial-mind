package com.alex.mycelialmind.client.screen;

/**
 * Canonical Abyssal Bio-Synaptic Laboratory color tokens synchronized with DESIGN.md.
 * Pure constants and WCAG 2.x contrast math with zero client-only imports so headless
 * JUnit tests can verify every text (>= 4.5:1) and border (>= 3.0:1) contrast ratio.
 */
public final class MycelialUiPalette {
    public static final int SURFACE_BASE = 0xF20B1117;
    public static final int SURFACE_ELEVATED = 0xEB111B24;
    public static final int SURFACE_INSET = 0xF0080D12;
    public static final int SURFACE_ACTIVE = 0xF2162733;
    public static final int SURFACE_HOVER = 0xEB15222E;
    public static final int SURFACE_SLOT = 0xFF0E1720;

    public static final int TEXT_PRIMARY = 0xFFF2EFE9;
    public static final int TEXT_SECONDARY = 0xFFC9D4DC;
    public static final int TEXT_MUTED = 0xFF94A6B4;

    public static final int BORDER_SUBTLE = 0xFF5D768A;
    public static final int BORDER_PANEL = 0xFF4FB3BF;
    public static final int BORDER_HOVER = 0xFF8AA8BE;
    public static final int BORDER_FOCUS = 0xFFFFD166;
    public static final int DIVIDER_HAIRLINE = 0x665D768A;

    public static final int ACCENT_CYAN = 0xFF72EFDD;
    public static final int ACCENT_AMBER = 0xFFFFD166;
    public static final int ACCENT_CORAL = 0xFFFF9B71;

    public static final int STATUS_SUCCESS = 0xFF7AE582;
    public static final int STATUS_WARNING = 0xFFFFD166;
    public static final int STATUS_DANGER = 0xFFFF7A90;

    // Extended semantic UI accents preserving exact historical RGB values across screens/HUD.
    public static final int WHITE = 0xFFFFFFFF;
    public static final int TEXT_LAVENDER = 0xFFEDE7F6;
    public static final int TEXT_LAVENDER_MUTED = 0xFFC7BCE0;
    public static final int TEXT_SLATE = 0xFF8D99AE;
    public static final int TEXT_STEEL = 0xFF9EAAB5;
    public static final int TEXT_SILVER = 0xFFADB5BD;

    public static final int SURFACE_GRAPH_NODE = 0xFF182633;
    public static final int SURFACE_GRAPH_EDGE = 0xFF2E3F4D;
    public static final int SURFACE_SCAN_TINT = 0xFF05262E;
    public static final int SURFACE_WARN_TINT = 0xFF2A1810;
    public static final int SURFACE_VIOLET_TINT = 0xFF221330;

    public static final int ACCENT_CYBER_CYAN = 0xFF00F5D4;
    public static final int ACCENT_SKY = 0xFF4CC9F0;
    public static final int ACCENT_VIOLET = 0xFFB880FF;
    public static final int ACCENT_LIME = 0xFFB5E48C;
    public static final int ACCENT_MINT = 0xFF9DE0AD;
    public static final int ACCENT_MINT_BRIGHT = 0xFFA3F7B5;
    public static final int ACCENT_EMERALD = 0xFF4AD66D;
    public static final int ACCENT_GREEN = 0xFF38B000;
    public static final int ACCENT_GOLD = 0xFFFFB703;
    public static final int ACCENT_CREAM = 0xFFFFE599;
    public static final int ACCENT_LEMON = 0xFFFDE68A;
    public static final int ACCENT_ORANGE = 0xFFFF9F1C;
    public static final int ACCENT_ROSE = 0xFFFCA5A5;
    public static final int ACCENT_RED_SOFT = 0xFFFF6B6B;
    public static final int ACCENT_RED_ALERT = 0xFFFF595E;
    public static final int ACCENT_RED_CRITICAL = 0xFFFF5555;

    private MycelialUiPalette() {}

    /** Returns {@code argb} with its alpha byte replaced by {@code alpha} (clamped to 0..255). */
    public static int withAlpha(int argb, int alpha) {
        int clamped = Math.max(0, Math.min(255, alpha));
        return (clamped << 24) | (argb & 0x00FFFFFF);
    }

    /** Returns the opaque 24-bit RGB portion of {@code argb}. */
    public static int rgb(int argb) {
        return argb & 0x00FFFFFF;
    }

    public static double relativeLuminance(int argbOrRgb) {
        double r = linearize(((argbOrRgb >> 16) & 0xFF) / 255.0);
        double g = linearize(((argbOrRgb >> 8) & 0xFF) / 255.0);
        double b = linearize((argbOrRgb & 0xFF) / 255.0);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    public static double contrastRatio(int foreground, int background) {
        double l1 = relativeLuminance(foreground);
        double l2 = relativeLuminance(background);
        double lighter = Math.max(l1, l2);
        double darker = Math.min(l1, l2);
        return (lighter + 0.05) / (darker + 0.05);
    }

    private static double linearize(double channel) {
        return channel <= 0.03928 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4);
    }
}
