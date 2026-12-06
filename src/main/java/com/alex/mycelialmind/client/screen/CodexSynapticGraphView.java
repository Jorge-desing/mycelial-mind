package com.alex.mycelialmind.client.screen;

import com.alex.mycelialmind.data.CodexBookData;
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
            int entryIndex, CodexBookData.Entry entry, int x, int y, int size, boolean unlocked, boolean unread) {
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
        List<CodexBookData.Entry> entries = chapter.entries();
        if (entries.isEmpty()) {
            return List.of();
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
            float normX = (maxX == minX) ? 0.5F : (float) (entry.x() - minX) / (float) spanX;
            float normY = (maxY == minY) ? 0.5F : (float) (entry.y() - minY) / (float) spanY;
            int nx = Mth.clamp(areaX + padX + Math.round(normX * usableW), minLeft, maxLeft);
            int ny = Mth.clamp(areaY + padTop + Math.round(normY * usableH), minTop, maxTop);
            boolean unlocked = unlockedCheck.test(entry);
            boolean unread = unlocked && unreadCheck.test(chapter.id(), entry.id());
            nodes.add(new GraphNode(i, entry, nx, ny, NODE_SIZE, unlocked, unread));
        }
        return List.copyOf(nodes);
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
        // Dark synaptic membrane backdrop with subtle lattice grid
        graphics.fill(areaX, areaY, areaX + areaW, areaY + areaH, 0xDD0D0816);
        graphics.renderOutline(
                areaX, areaY, areaW, areaH, CodexMarkdownFormatter.lerpBioColor(0xFF5A3E85, 0xFF72EFDD, pulse * 0.45F));

        for (int gx = areaX + 24; gx < areaX + areaW - 8; gx += 28) {
            graphics.fill(gx, areaY + 2, gx + 1, areaY + areaH - 2, 0x185A3E85);
        }
        for (int gy = areaY + 20; gy < areaY + areaH - 8; gy += 24) {
            graphics.fill(areaX + 2, gy, areaX + areaW - 2, gy + 1, 0x185A3E85);
        }

        // Index nodes by entry id for parent hyphae edges
        Map<String, GraphNode> byId = new HashMap<>(nodes.size() * 2);
        for (GraphNode node : nodes) {
            byId.put(node.entry().id(), node);
        }

        // 1. Render parent -> child hyphae strands & travelling pulse sparks
        int edgeIdx = 0;
        for (GraphNode child : nodes) {
            for (String parentId : child.entry().parents()) {
                GraphNode parent = byId.get(parentId);
                if (parent == null) {
                    continue;
                }
                boolean edgeActive = parent.unlocked() && child.unlocked();
                int baseColor = edgeActive
                        ? CodexMarkdownFormatter.lerpBioColor(0xFF5E3A94, 0xFF72EFDD, pulse * 0.65F)
                        : 0x553B2B54;
                drawHyphaLine(
                        graphics, parent.centerX(), parent.centerY(), child.centerX(), child.centerY(), baseColor);

                if (edgeActive) {
                    float travel = (float) (((nowMs * 0.00095) + edgeIdx * 0.31) % 1.0);
                    int px = Math.round(Mth.lerp(travel, parent.centerX(), child.centerX()));
                    int py = Math.round(Mth.lerp(travel, parent.centerY(), child.centerY()));
                    graphics.fill(px - 1, py - 1, px + 2, py + 2, 0xFFB5E48C);
                }
                edgeIdx++;
            }
        }

        // 2. Render ganglion entry nodes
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
                        node.x() + 1, node.y() + 1, node.x() + node.size() - 1, node.y() + node.size() - 1, 0x88140C18);
            } else if (selected) {
                graphics.fill(
                        node.x() + 1, node.y() + 1, node.x() + node.size() - 1, node.y() + node.size() - 1, 0x444A2B78);
            }

            int border;
            if (!node.unlocked()) {
                border = isHovered ? 0xFFFFB703 : 0xFF5C4228;
            } else if (selected) {
                border = CodexMarkdownFormatter.lerpBioColor(0xFFB5E48C, 0xFF72EFDD, pulse);
            } else if (isHovered) {
                border = 0xFF72EFDD;
            } else if (node.unread()) {
                border = CodexMarkdownFormatter.lerpBioColor(0xFF72EFDD, 0xFFFFFFFF, pulse);
            } else {
                border = 0xFF6B3FA0;
            }
            graphics.renderOutline(node.x(), node.y(), node.size(), node.size(), border);

            graphics.renderItem(
                    CodexPageWidgetRenderer.resolveItem(node.entry().iconItem()), node.x() + 2, node.y() + 2);

            if (node.unread()) {
                int bx = node.x() + node.size() - 6;
                int by = node.y() - 3;
                graphics.fill(bx, by, bx + 7, by + 8, 0xEE0B2220);
                graphics.renderOutline(bx, by, 7, 8, 0xFF72EFDD);
                graphics.drawString(font, "!", bx + 2, by, 0xFF72EFDD, false);
            } else if (!node.unlocked()) {
                graphics.drawString(
                        font, "?", node.x() + node.size() - 6, node.y() + node.size() - 8, 0xFFFFB703, true);
            }

            // Short order tag under node
            String tag = "#" + node.entry().order();
            graphics.drawCenteredString(
                    font,
                    Component.literal(tag),
                    node.centerX(),
                    node.y() + node.size() + 2,
                    node.unlocked() ? (selected ? 0xFFB5E48C : 0xFFBFA8DA) : 0xFF8C7355);
        }

        // Archive Engram discovery progress banner when viewing Chapter 9
        if ("archivo_engramas".equals(chapter.id())) {
            long unlockedEngrams = nodes.stream().filter(GraphNode::unlocked).count();
            Component banner = Component.translatable(
                    "gui.mycelialmind.codex.engram_archive_progress", (int) unlockedEngrams, nodes.size());
            int bw = Math.min(areaW - 12, font.width(banner) + 12);
            int bx = areaX + (areaW - bw) / 2;
            int by = areaY + 4;
            graphics.fill(bx, by, bx + bw, by + 12, 0xBB190D2E);
            graphics.renderOutline(bx, by, bw, 12, 0xFFFFD166);
            graphics.drawCenteredString(font, banner, areaX + areaW / 2, by + 2, 0xFFFFD166);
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
