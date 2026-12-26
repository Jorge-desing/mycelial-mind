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

    private MycelialUiPalette() {}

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
