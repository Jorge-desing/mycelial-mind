package com.alex.mycelialmind.client.screen;

import com.alex.mycelialmind.util.perf.PackedColorArgb;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * Stateless typography, markdown inline parser, and bio-luminescent color utilities for the Mycelial Codex UI.
 */
public final class CodexMarkdownFormatter {

    private CodexMarkdownFormatter() {}

    /**
     * Parses inline {@code **bold**} and {@code `code`} markers into styled Minecraft Components.
     */
    public static Component parseMarkdownComponent(@Nullable String raw) {
        if (raw == null || raw.isEmpty()) {
            return Component.empty();
        }
        String normalized = raw.replace(" — ", " - ").replace("•", "*");
        MutableComponent root = Component.empty();
        Style normalStyle = Style.EMPTY.withColor(MycelialUiPalette.rgb(MycelialUiPalette.TEXT_LAVENDER));
        Style boldStyle = Style.EMPTY
                .withColor(MycelialUiPalette.rgb(MycelialUiPalette.ACCENT_AMBER))
                .withBold(true);
        Style codeStyle = Style.EMPTY.withColor(MycelialUiPalette.rgb(MycelialUiPalette.ACCENT_CYAN));

        int idx = 0;
        int len = normalized.length();
        StringBuilder plain = new StringBuilder();

        while (idx < len) {
            if (idx + 1 < len && normalized.charAt(idx) == '*' && normalized.charAt(idx + 1) == '*') {
                int end = normalized.indexOf("**", idx + 2);
                if (end > idx + 2) {
                    if (!plain.isEmpty()) {
                        root.append(Component.literal(plain.toString()).withStyle(normalStyle));
                        plain.setLength(0);
                    }
                    String boldContent = normalized.substring(idx + 2, end);
                    root.append(Component.literal(boldContent).withStyle(boldStyle));
                    idx = end + 2;
                    continue;
                }
            }
            if (normalized.charAt(idx) == '`') {
                int end = normalized.indexOf('`', idx + 1);
                if (end > idx + 1) {
                    if (!plain.isEmpty()) {
                        root.append(Component.literal(plain.toString()).withStyle(normalStyle));
                        plain.setLength(0);
                    }
                    String codeContent = normalized.substring(idx + 1, end);
                    root.append(Component.literal(codeContent).withStyle(codeStyle));
                    idx = end + 1;
                    continue;
                }
            }
            plain.append(normalized.charAt(idx));
            idx++;
        }
        if (!plain.isEmpty()) {
            root.append(Component.literal(plain.toString()).withStyle(normalStyle));
        }
        return root;
    }

    /**
     * Parses an optional hex RGB/ARGB accent color string, returning {@code fallback} when absent or invalid.
     */
    public static int parseAccentColor(@Nullable String hex, int fallback) {
        if (hex == null || hex.isBlank()) {
            return fallback;
        }
        String clean = hex.startsWith("#") ? hex.substring(1) : hex;
        try {
            int rgb = Integer.parseInt(clean, 16);
            return 0xFF000000 | (rgb & 0xFFFFFF);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /**
     * Linearly interpolates two ARGB colors across {@code t} clamped to [0, 1].
     */
    public static int lerpBioColor(int argbA, int argbB, float t) {
        float clamped = Mth.clamp(t, 0.0F, 1.0F);
        int a = Math.round(((argbA >>> 24) & 0xFF) * (1.0F - clamped) + ((argbB >>> 24) & 0xFF) * clamped);
        int r = Math.round(((argbA >>> 16) & 0xFF) * (1.0F - clamped) + ((argbB >>> 16) & 0xFF) * clamped);
        int g = Math.round(((argbA >>> 8) & 0xFF) * (1.0F - clamped) + ((argbB >>> 8) & 0xFF) * clamped);
        int b = Math.round((argbA & 0xFF) * (1.0F - clamped) + (argbB & 0xFF) * clamped);
        return PackedColorArgb.pack(a, r, g, b);
    }
}
