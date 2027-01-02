package com.alex.mycelialmind.client.screen;

import com.alex.mycelialmind.config.MycelialClientConfig;
import com.alex.mycelialmind.data.CodexBookData;
import com.alex.mycelialmind.data.CodexProgressionGuide;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * Interactive constellation/synaptic web renderer and pure node-layout calculator for Codex chapters.
 */
public final class CodexSynapticGraphView {

    public static final int NODE_SIZE = 20;

    public record GraphNode(
            int entryIndex,
            CodexBookData.Entry entry,
            int x,
            int y,
            int size,
            boolean unlocked,
            boolean unread,
            CodexProgressionGuide.EntryVisibility visibility) {
        public GraphNode(
                int entryIndex, CodexBookData.Entry entry, int x, int y, int size, boolean unlocked, boolean unread) {
            this(
                    entryIndex,
                    entry,
                    x,
                    y,
                    size,
                    unlocked,
                    unread,
                    unlocked
                            ? CodexProgressionGuide.EntryVisibility.UNLOCKED
                            : CodexProgressionGuide.EntryVisibility.FRONTIER_LOCKED);
        }

        public int centerX() {
            return x + size / 2;
        }

        public int centerY() {
            return y + size / 2;
        }

        public boolean contains(double mx, double my) {
            return mx >= x && mx < x + size && my >= y && my < y + size;
        }
    }

    private CodexSynapticGraphView() {}

    /**
     * Computes non-overlapping ganglion node coordinates mapped into the supplied canvas rectangle.
     * Pure and client-independent so it can be verified directly from unit tests.
     */
    public static List<GraphNode> computeNodeLayout(
            CodexBookData.Chapter chapter,
            int areaX,
            int areaY,
            int areaW,
            int areaH,
            Predicate<CodexBookData.Entry> unlockedCheck,
            BiPredicate<String, String> unreadCheck) {
        return computeNodeLayout(chapter, areaX, areaY, areaW, areaH, unlockedCheck, unreadCheck, true);
    }

    /**
     * Computes node layout with optional fog-of-war filtering that omits {@code HIDDEN} entries
     * whose parent nodes are still unrevealed.
     */
    public static List<GraphNode> computeNodeLayout(
            CodexBookData.Chapter chapter,
            int areaX,
            int areaY,
            int areaW,
            int areaH,
            Predicate<CodexBookData.Entry> unlockedCheck,
            BiPredicate<String, String> unreadCheck,
            boolean revealAll) {
        List<CodexBookData.Entry> entries = chapter.entries();
        if (entries.isEmpty()) {
            return List.of();
        }
        Map<String, Boolean> unlockedById = new HashMap<>(entries.size() * 2);
        for (CodexBookData.Entry e : entries) {
            unlockedById.put(e.id(), unlockedCheck.test(e));
        }

        int minX = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (CodexBookData.Entry e : entries) {
            minX = Math.min(minX, e.x());
            maxX = Math.max(maxX, e.x());
            minY = Math.min(minY, e.y());
            maxY = Math.max(maxY, e.y());
        }
        int spanX = Math.max(1, maxX - minX);
        int spanY = Math.max(1, maxY - minY);

        int padX = 18;
        int padTop = "archivo_engramas".equals(chapter.id()) ? 20 : 12;
        int padBottom = 14;
        int usableW = Math.max(NODE_SIZE, areaW - padX * 2 - NODE_SIZE);
        int usableH = Math.max(NODE_SIZE, areaH - padTop - padBottom - NODE_SIZE);
        int minLeft = areaX + 4;
        int maxLeft = Math.max(minLeft, areaX + areaW - NODE_SIZE - 4);
        int minTop = areaY + ("archivo_engramas".equals(chapter.id()) ? 18 : 4);
        int maxTop = Math.max(minTop, areaY + areaH - NODE_SIZE - 10);

        List<GraphNode> nodes = new ArrayList<>(entries.size());
        for (int i = 0; i < entries.size(); i++) {
            CodexBookData.Entry entry = entries.get(i);
            boolean unlocked = Boolean.TRUE.equals(unlockedById.get(entry.id()));
            CodexProgressionGuide.EntryVisibility vis =
                    resolveEntryVisibilityByIds(chapter, entry, unlockedById, revealAll);
            if (vis == CodexProgressionGuide.EntryVisibility.HIDDEN) {
                continue;
            }
            float normX = maxX == minX ? 0.5F : (float) (entry.x() - minX) / (float) spanX;
            float normY = maxY == minY ? 0.5F : (float) (entry.y() - minY) / (float) spanY;
            int nx = Mth.clamp(areaX + padX + Math.round(normX * usableW), minLeft, maxLeft);
            int ny = Mth.clamp(areaY + padTop + Math.round(normY * usableH), minTop, maxTop);
            boolean unread = unlocked && unreadCheck.test(chapter.id(), entry.id());
            nodes.add(new GraphNode(i, entry, nx, ny, NODE_SIZE, unlocked, unread, vis));
        }
        return List.copyOf(nodes);
    }

    private static CodexProgressionGuide.EntryVisibility resolveEntryVisibilityByIds(
            CodexBookData.Chapter chapter,
            CodexBookData.Entry entry,
            Map<String, Boolean> unlockedById,
            boolean revealAll) {
        if (revealAll || Boolean.TRUE.equals(unlockedById.get(entry.id()))) {
            return CodexProgressionGuide.EntryVisibility.UNLOCKED;
        }
        if (entry.parents().isEmpty()) {
            return CodexProgressionGuide.EntryVisibility.FRONTIER_LOCKED;
        }
        for (String parentId : entry.parents()) {
            if (Boolean.TRUE.equals(unlockedById.get(parentId))) {
                return CodexProgressionGuide.EntryVisibility.FRONTIER_LOCKED;
            }
        }
        return CodexProgressionGuide.EntryVisibility.HIDDEN;
    }

    /**
     * Renders the full Synaptic Web constellation canvas and returns the hovered node (or {@code null}).
     */
    @Nullable
    public static GraphNode renderSynapticWeb(
            GuiGraphics graphics,
            Font font,
            ResourceLocation atlas,
            CodexBookData.Chapter chapter,
            List<GraphNode> nodes,
            int areaX,
            int areaY,
            int areaW,
            int areaH,
            int selectedEntryIdx,
            long nowMs,
            float pulse,
            int mouseX,
            int mouseY) {
        graphics.fill(
                areaX,
                areaY,
                areaX + areaW,
                areaY + areaH,
                MycelialUiPalette.withAlpha(MycelialUiPalette.SURFACE_BASE, 0xDD));
        graphics.renderOutline(
                areaX,
                areaY,
                areaW,
                areaH,
                CodexMarkdownFormatter.lerpBioColor(
                        MycelialUiPalette.BORDER_SUBTLE, MycelialUiPalette.ACCENT_CYAN, pulse * 0.45F));

        for (int gx = areaX + 24; gx < areaX + areaW - 8; gx += 28) {
            graphics.fill(
                    gx,
                    areaY + 2,
                    gx + 1,
                    areaY + areaH - 2,
                    MycelialUiPalette.withAlpha(MycelialUiPalette.BORDER_SUBTLE, 0x18));
        }
        for (int gy = areaY + 20; gy < areaY + areaH - 8; gy += 24) {
            graphics.fill(
                    areaX + 2,
                    gy,
                    areaX + areaW - 2,
                    gy + 1,
                    MycelialUiPalette.withAlpha(MycelialUiPalette.BORDER_SUBTLE, 0x18));
        }

        Map<String, GraphNode> byId = new HashMap<>(nodes.size() * 2);
        for (GraphNode node : nodes) {
            byId.put(node.entry().id(), node);
        }

        int edgeIdx = 0;
        for (GraphNode child : nodes) {
            for (String parentId : child.entry().parents()) {
                GraphNode parent = byId.get(parentId);
                if (parent == null) {
                    continue;
                }
                boolean edgeActive = parent.unlocked() && child.unlocked();
                int baseColor = edgeActive
                        ? CodexMarkdownFormatter.lerpBioColor(
                                MycelialUiPalette.BORDER_SUBTLE, MycelialUiPalette.ACCENT_CYAN, pulse * 0.65F)
                        : MycelialUiPalette.withAlpha(MycelialUiPalette.SURFACE_GRAPH_EDGE, 0x55);
                drawHyphaLine(
                        graphics, parent.centerX(), parent.centerY(), child.centerX(), child.centerY(), baseColor);

                if (edgeActive && !MycelialClientConfig.isReducedUiMotion()) {
                    float travel = (float) (((nowMs * 0.00095) + edgeIdx * 0.31) % 1.0);
                    int px = Math.round(Mth.lerp(travel, parent.centerX(), child.centerX()));
                    int py = Math.round(Mth.lerp(travel, parent.centerY(), child.centerY()));
                    graphics.fill(px - 1, py - 1, px + 2, py + 2, MycelialUiPalette.STATUS_SUCCESS);
                }
                edgeIdx++;
            }
        }

        GraphNode hovered = null;
        for (GraphNode node : nodes) {
            boolean selected = node.entryIndex() == selectedEntryIdx;
            boolean isHovered = node.contains(mouseX, mouseY);
            if (isHovered) {
                hovered = node;
            }

            // Sprite frame from Codex atlas
            int frameU = selected || isHovered ? 20 : 0;
            int frameSize = selected || isHovered ? 22 : 18;
            graphics.blit(
                    atlas, node.x(), node.y(), node.size(), node.size(), frameU, 204, frameSize, frameSize, 256, 256);

            if (!node.unlocked()) {
                graphics.fill(
                        node.x() + 1,
                        node.y() + 1,
                        node.x() + node.size() - 1,
                        node.y() + node.size() - 1,
                        MycelialUiPalette.withAlpha(MycelialUiPalette.SURFACE_BASE, 0x88));
            } else if (selected) {
                graphics.fill(
                        node.x() + 1,
                        node.y() + 1,
                        node.x() + node.size() - 1,
                        node.y() + node.size() - 1,
                        MycelialUiPalette.withAlpha(MycelialUiPalette.SURFACE_GRAPH_NODE, 0x44));
            }

            int border;
            if (!node.unlocked()) {
                border = isHovered ? MycelialUiPalette.STATUS_WARNING : 0xFF5C4228;
            } else if (selected) {
                border = CodexMarkdownFormatter.lerpBioColor(
                        MycelialUiPalette.STATUS_SUCCESS, MycelialUiPalette.ACCENT_CYAN, pulse);
            } else if (isHovered) {
                border = MycelialUiPalette.ACCENT_CYAN;
            } else if (node.unread()) {
                border = CodexMarkdownFormatter.lerpBioColor(
                        MycelialUiPalette.ACCENT_CYAN, MycelialUiPalette.TEXT_PRIMARY, pulse);
            } else {
                border = MycelialUiPalette.BORDER_SUBTLE;
            }
            graphics.renderOutline(node.x(), node.y(), node.size(), node.size(), border);

            if (node.unlocked()) {
                graphics.renderItem(
                        CodexPageWidgetRenderer.resolveItem(node.entry().iconItem()), node.x() + 2, node.y() + 2);
            } else {
                graphics.drawCenteredString(
                        font,
                        Component.literal("?"),
                        node.centerX(),
                        node.centerY() - 4,
                        MycelialUiPalette.STATUS_WARNING);
            }

            if (node.unread()) {
                int bx = node.x() + node.size() - 6;
                int by = node.y() - 3;
                graphics.fill(
                        bx, by, bx + 7, by + 8, MycelialUiPalette.withAlpha(MycelialUiPalette.SURFACE_BASE, 0xEE));
                graphics.renderOutline(bx, by, 7, 8, MycelialUiPalette.ACCENT_CYAN);
                graphics.drawString(font, "!", bx + 2, by, MycelialUiPalette.ACCENT_CYAN, false);
            }

            String tag = node.unlocked() ? ("#" + node.entry().order()) : "#?";
            graphics.drawCenteredString(
                    font,
                    Component.literal(tag),
                    node.centerX(),
                    node.y() + node.size() + 2,
                    node.unlocked()
                            ? (selected ? MycelialUiPalette.STATUS_SUCCESS : MycelialUiPalette.TEXT_MUTED)
                            : MycelialUiPalette.TEXT_STEEL);
        }

        // Archive Engram discovery progress banner when viewing Chapter 9
        if ("archivo_engramas".equals(chapter.id())) {
            long unlockedEngrams = nodes.stream().filter(GraphNode::unlocked).count();
            Component banner = Component.translatable(
                    "gui.mycelialmind.codex.engram_archive_progress",
                    (int) unlockedEngrams,
                    chapter.entries().size());
            int bw = Math.min(areaW - 12, font.width(banner) + 12);
            int bx = areaX + (areaW - bw) / 2;
            int by = areaY + 4;
            graphics.fill(
                    bx, by, bx + bw, by + 12, MycelialUiPalette.withAlpha(MycelialUiPalette.SURFACE_ELEVATED, 0xCC));
            graphics.renderOutline(bx, by, bw, 12, MycelialUiPalette.STATUS_WARNING);
            graphics.drawCenteredString(font, banner, areaX + areaW / 2, by + 2, MycelialUiPalette.STATUS_WARNING);
        }

        return hovered;
    }

    private static void drawHyphaLine(GuiGraphics graphics, int x0, int y0, int x1, int y1, int argb) {
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int steps = Math.max(4, Math.max(dx, dy) / 2);
        for (int i = 0; i <= steps; i++) {
            float t = (float) i / (float) steps;
            int px = Math.round(Mth.lerp(t, x0, x1));
            int py = Math.round(Mth.lerp(t, y0, y1));
            graphics.fill(px, py, px + 2, py + 2, argb);
        }
    }
}
