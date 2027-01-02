package com.alex.mycelialmind.client.screen;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.compat.curios.MycelialCuriosCompat;
import com.alex.mycelialmind.config.MycelialClientConfig;
import com.alex.mycelialmind.data.CodexBookData;
import com.alex.mycelialmind.data.CodexProgressionGuide;
import com.alex.mycelialmind.data.CodexReloadListener;
import com.alex.mycelialmind.hive.FieldEngramId;
import com.alex.mycelialmind.hive.HiveProgressionTier;
import com.alex.mycelialmind.hive.ProgressionGoalEngine;
import com.alex.mycelialmind.network.ClientDiscoveryCache;
import com.alex.mycelialmind.network.ClientHiveCache;
import com.alex.mycelialmind.registry.ModItems;
import com.alex.mycelialmind.registry.ModSounds;
import com.alex.mycelialmind.util.MycelialText;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/**
 * Custom evolving bio-mycelial dual-mode Codex Book GUI rendering {@code codex_book.json}
 * across 4 evolutionary Hive Mind atlases ({@code codex_book{,_awakened,_adaptive,_overmind}.png}),
 * 9 thematic chapter fungal ribbon tabs, interactive Synaptic Web node-constellation view,
 * double-spread Reading view with live cross-book search, quick filter chips, synaptic jump links,
 * recipe/entity widgets, spoiler masking, and bio-telemetry audio cues.
 */
public class MycelialCodexBookScreen extends Screen {
    private static final ResourceLocation ATLAS_DORMANT =
            ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "textures/gui/codex_book.png");
    private static final ResourceLocation ATLAS_AWAKENED =
            ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "textures/gui/codex_book_awakened.png");
    private static final ResourceLocation ATLAS_ADAPTIVE =
            ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "textures/gui/codex_book_adaptive.png");
    private static final ResourceLocation ATLAS_OVERMIND =
            ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "textures/gui/codex_book_overmind.png");

    private static final int PANEL_W = 368;
    private static final int PANEL_H = 228;
    private static final int INDEX_X_OFFSET = 12;
    private static final int INDEX_W = 112;
    private static final int SPINE_X_OFFSET = 126;
    private static final int SPINE_W = 8;
    private static final int PAGE_X_OFFSET = 136;
    private static final int PAGE_W = 220;
    private static final int MAX_VISIBLE_ENTRIES = 6;
    private static final int HEADER_INFO_X_OFFSET = 162;
    private static final int HEADER_INFO_W = 90;

    public enum ViewMode {
        SYNAPTIC_WEB,
        READING_SPREAD
    }

    public enum EntryFilter {
        ALL("gui.mycelialmind.codex.filter_all"),
        UNLOCKED("gui.mycelialmind.codex.filter_unlocked"),
        RECIPES("gui.mycelialmind.codex.filter_recipes"),
        ENTITIES("gui.mycelialmind.codex.filter_entities");

        private final String translationKey;

        EntryFilter(String translationKey) {
            this.translationKey = translationKey;
        }

        public String translationKey() {
            return this.translationKey;
        }
    }

    // Persist last reading state across screen reopenings during the client session
    private static int savedChapterIdx = 0;
    private static int savedEntryIdx = 0;
    private static int savedPageIdx = 0;
    private static boolean savedShowSpoilers = false;
    private static ViewMode savedViewMode = ViewMode.SYNAPTIC_WEB;
    private static EntryFilter savedFilter = EntryFilter.ALL;

    @Nullable
    private CodexBookData book;

    private int chapterIdx = savedChapterIdx;
    private int entryIdx = savedEntryIdx;
    private int pageIdx = savedPageIdx;
    private int entryScrollOffset = 0;
    private int textScrollOffset = 0;
    private int maxTextScroll = 0;
    private boolean showSpoilers = savedShowSpoilers;
    private ViewMode viewMode = savedViewMode;
    private EntryFilter activeFilter = savedFilter;
    private int previewActOverride = -1;
    private String searchQuery = "";

    @Nullable
    private EditBox searchBox;

    @Nullable
    private CodexButton prevPageBtn;

    @Nullable
    private CodexButton nextPageBtn;

    private final CodexPageWidgetRenderer pageRenderer = new CodexPageWidgetRenderer();
    private final List<ChapterTabHitbox> chapterTabs = new ArrayList<>();
    private final List<EntryCardHitbox> entryCards = new ArrayList<>();
    private final List<FilterChipHitbox> filterChips = new ArrayList<>();
    private final List<RelatedLinkHitbox> relatedLinks = new ArrayList<>();
    private List<CodexSynapticGraphView.GraphNode> graphNodes = List.of();

    @Nullable
    private CodexProgressionGuide.FrontierTarget nextFrontier = null;

    @Nullable
    private NextStepHitbox nextStepHitbox = null;

    @Nullable
    private List<Component> hoveredTooltipLines = null;

    private record NextStepHitbox(CodexProgressionGuide.FrontierTarget target, int x, int y, int w, int h) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private record ChapterTabHitbox(
            int index, int x, int y, int w, int h, CodexBookData.Chapter chapter, ItemStack icon) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private record EntryCardHitbox(
            int chapterIndex,
            int entryIndex,
            int x,
            int y,
            int w,
            int h,
            CodexBookData.Entry entry,
            ItemStack icon,
            boolean unlocked,
            boolean fromSearch) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private record FilterChipHitbox(EntryFilter filter, int x, int y, int w, int h) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private record RelatedLinkHitbox(
            int entryIndex, int x, int y, int w, int h, CodexBookData.Entry entry, boolean isParent) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    /**
     * Sprite-backed chitin & mycelial violet button matching the active evolutionary Codex atlas.
     */
    private static final class CodexButton extends Button {
        private final boolean accent;
        private final Supplier<ResourceLocation> atlasSupplier;

        CodexButton(
                int x,
                int y,
                int w,
                int h,
                Component message,
                OnPress onPress,
                boolean accent,
                Supplier<ResourceLocation> atlasSupplier) {
            super(x, y, w, h, message, onPress, DEFAULT_NARRATION);
            this.accent = accent;
            this.atlasSupplier = atlasSupplier;
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            boolean hovered = this.isHoveredOrFocused() && this.active;
            int u = hovered || (accent && this.active) ? 220 : 184;
            graphics.blit(this.atlasSupplier.get(), getX(), getY(), width, height, u, 204, 36, 16, 256, 256);
            int textColor;
            if (!this.active) {
                graphics.fill(getX(), getY(), getX() + width, getY() + height, MycelialUiPalette.SURFACE_INSET);
                graphics.renderOutline(getX(), getY(), width, height, MycelialUiPalette.BORDER_SUBTLE);
                textColor = MycelialUiPalette.TEXT_MUTED;
            } else if (hovered) {
                graphics.renderOutline(
                        getX(),
                        getY(),
                        width,
                        height,
                        accent ? MycelialUiPalette.STATUS_SUCCESS : MycelialUiPalette.ACCENT_CYAN);
                textColor = MycelialUiPalette.TEXT_PRIMARY;
            } else {
                graphics.renderOutline(
                        getX(),
                        getY(),
                        width,
                        height,
                        accent ? MycelialUiPalette.BORDER_PANEL : MycelialUiPalette.BORDER_SUBTLE);
                textColor = accent ? MycelialUiPalette.STATUS_SUCCESS : MycelialUiPalette.TEXT_PRIMARY;
            }
            var font = Minecraft.getInstance().font;
            Component msg = getMessage();
            int tw = font.width(msg);
            int maxW = width - 6;
            if (tw <= maxW || maxW <= 4) {
                graphics.drawCenteredString(font, msg, getX() + width / 2, getY() + (height - 8) / 2, textColor);
            } else {
                float scale = Math.max(0.65F, (float) maxW / (float) tw);
                graphics.pose().pushPose();
                graphics.pose().translate(getX() + width / 2.0F, getY() + height / 2.0F, 0);
                graphics.pose().scale(scale, scale, 1.0F);
                graphics.drawCenteredString(font, msg, 0, -4, textColor);
                graphics.pose().popPose();
            }
        }
    }

    public MycelialCodexBookScreen() {
        super(Component.translatable("book.mycelialmind.mycelial_codex.name"));
    }

    public static ResourceLocation atlasForTier(@Nullable HiveProgressionTier tier) {
        if (tier == null) {
            return ATLAS_DORMANT;
        }
        return switch (tier) {
            case DORMANT -> ATLAS_DORMANT;
            case AWAKENED -> ATLAS_AWAKENED;
            case ADAPTIVE -> ATLAS_ADAPTIVE;
            case OVERMIND -> ATLAS_OVERMIND;
        };
    }

    public static int cyclePreviewActTier(int currentOverride, int effectiveActLevel, boolean allowAllActs) {
        int maxAllowed = Mth.clamp(allowAllActs ? 3 : effectiveActLevel, 0, 3);
        if (currentOverride < 0) {
            return maxAllowed > 0 ? Math.min(maxAllowed, effectiveActLevel == 0 ? 1 : 0) : 0;
        }
        int next = currentOverride + 1;
        return next > maxAllowed ? -1 : next;
    }

    /**
     * Pure entry filter helper exposed for deterministic unit testing and index filtering.
     */
    public static boolean matchesFilter(CodexBookData.Entry entry, EntryFilter filter, boolean unlocked) {
        return switch (filter) {
            case ALL -> true;
            case UNLOCKED -> unlocked;
            case RECIPES -> entry.pages().stream().anyMatch(p -> "recipe".equals(p.type()));
            case ENTITIES -> entry.pages().stream().anyMatch(p -> "entity".equals(p.type()));
        };
    }

    private HiveProgressionTier resolveEffectiveHiveTier() {
        return HiveProgressionTier.resolveEffectiveTier(
                ClientHiveCache.getThreatLevel(),
                ClientDiscoveryCache.getEffectiveActTier().level());
    }

    private HiveProgressionTier resolveDisplayedTier() {
        HiveProgressionTier effective = resolveEffectiveHiveTier();
        if (this.previewActOverride >= 0 && this.previewActOverride < HiveProgressionTier.values().length) {
            return HiveProgressionTier.values()[this.previewActOverride];
        }
        return effective;
    }

    private ResourceLocation getActiveAtlas() {
        return atlasForTier(resolveDisplayedTier());
    }

    @Override
    protected void init() {
        this.book = CodexReloadListener.getBook();
        clampReadingPosition();
        rebuildNav();
    }

    private void clampReadingPosition() {
        if (!canUseAdminFeatures()) {
            this.showSpoilers = false;
        }
        if (book == null || book.chapters().isEmpty()) {
            this.chapterIdx = 0;
            this.entryIdx = 0;
            this.pageIdx = 0;
            return;
        }
        this.chapterIdx = Mth.clamp(this.chapterIdx, 0, book.chapters().size() - 1);
        if (!CodexProgressionGuide.isChapterVisible(
                book.chapters(), this.chapterIdx, MycelialCodexBookScreen::isGateUnlocked, canUseAdminFeatures())) {
            this.chapterIdx = 0;
        }
        CodexBookData.Chapter activeChapter = book.chapters().get(this.chapterIdx);
        List<CodexBookData.Entry> entries = activeChapter.entries();
        if (entries.isEmpty()) {
            this.entryIdx = 0;
            this.pageIdx = 0;
        } else {
            this.entryIdx = Mth.clamp(this.entryIdx, 0, entries.size() - 1);
            CodexBookData.Entry currentEntry = entries.get(this.entryIdx);
            int pages = Math.max(1, currentEntry.pages().size());
            this.pageIdx = Mth.clamp(this.pageIdx, 0, pages - 1);
            if (this.viewMode == ViewMode.READING_SPREAD && isGateUnlocked(currentEntry.unlockGate())) {
                ClientUnreadCodexTracker.markRead(activeChapter.id(), currentEntry.id());
            }
        }
        persistReadingPosition();
    }

    private void persistReadingPosition() {
        savedChapterIdx = this.chapterIdx;
        savedEntryIdx = this.entryIdx;
        savedPageIdx = this.pageIdx;
        savedShowSpoilers = this.showSpoilers;
        savedViewMode = this.viewMode;
        savedFilter = this.activeFilter;
    }

    private void toggleViewMode() {
        this.viewMode = this.viewMode == ViewMode.SYNAPTIC_WEB ? ViewMode.READING_SPREAD : ViewMode.SYNAPTIC_WEB;
        if (this.viewMode == ViewMode.READING_SPREAD) {
            clampReadingPosition();
        }
        persistReadingPosition();
        playUiSound(ModSounds.UI_CODEX_TAB.get(), 1.08F);
        rebuildNav();
    }

    private void rebuildNav() {
        this.clearWidgets();
        this.chapterTabs.clear();
        this.filterChips.clear();
        this.relatedLinks.clear();
        this.nextStepHitbox = null;
        this.textScrollOffset = 0;
        boolean adminMode = canUseAdminFeatures();
        if (!adminMode) {
            this.showSpoilers = false;
        }

        if (book == null || book.chapters().isEmpty()) {
            this.addRenderableWidget(new CodexButton(
                    width / 2 - 40,
                    height / 2 + 60,
                    80,
                    20,
                    CommonComponents.GUI_DONE,
                    b -> onClose(),
                    true,
                    this::getActiveAtlas));
            return;
        }

        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;

        // Top-bar Chapter < / > cycle buttons + Dual-Mode Web/Read toggle
        this.addRenderableWidget(new CodexButton(
                left + 10,
                top + 8,
                46,
                16,
                Component.translatable("gui.mycelialmind.codex.prev_chapter"),
                b -> cycleVisibleChapter(-1),
                false,
                this::getActiveAtlas));

        this.addRenderableWidget(new CodexButton(
                left + 59,
                top + 8,
                46,
                16,
                Component.translatable("gui.mycelialmind.codex.next_chapter"),
                b -> cycleVisibleChapter(1),
                false,
                this::getActiveAtlas));

        this.addRenderableWidget(new CodexButton(
                left + 110,
                top + 8,
                48,
                16,
                Component.translatable(
                        this.viewMode == ViewMode.SYNAPTIC_WEB
                                ? "gui.mycelialmind.codex.view_read"
                                : "gui.mycelialmind.codex.view_web"),
                b -> toggleViewMode(),
                this.viewMode == ViewMode.SYNAPTIC_WEB,
                this::getActiveAtlas));

        // Spoiler toggle button restricted to Creative / OP so Survival preserves mystery
        if (adminMode) {
            this.addRenderableWidget(new CodexButton(
                    left + PANEL_W - 114,
                    top + 8,
                    82,
                    16,
                    Component.translatable(
                            showSpoilers
                                    ? "gui.mycelialmind.codex.spoilers_on"
                                    : "gui.mycelialmind.codex.spoilers_off"),
                    b -> {
                        showSpoilers = !showSpoilers;
                        persistReadingPosition();
                        playUiSound(ModSounds.BIO_SCANNER_PING.get(), 1.15F);
                        rebuildNav();
                    },
                    showSpoilers,
                    this::getActiveAtlas));
        }

        // Close button
        this.addRenderableWidget(new CodexButton(
                left + PANEL_W - 28,
                top + 8,
                18,
                16,
                Component.literal("X"),
                b -> onClose(),
                false,
                this::getActiveAtlas));

        // Visible Chapter Ribbon Tabs centered along the top spine edge
        List<CodexBookData.Chapter> chapters = book.chapters();
        List<Integer> visibleChapterIndices = new ArrayList<>();
        for (int i = 0; i < chapters.size(); i++) {
            if (CodexProgressionGuide.isChapterVisible(
                    chapters, i, MycelialCodexBookScreen::isGateUnlocked, adminMode)) {
                visibleChapterIndices.add(i);
            }
        }
        int tabStride = Math.min(36, Math.max(24, (PANEL_W - 44) / Math.max(1, visibleChapterIndices.size())));
        int totalTabW = visibleChapterIndices.size() * tabStride - (tabStride - 30);
        int tabStartX = left + (PANEL_W - totalTabW) / 2;
        int tabY = top - 17;
        for (int slot = 0; slot < visibleChapterIndices.size(); slot++) {
            int i = visibleChapterIndices.get(slot);
            CodexBookData.Chapter ch = chapters.get(i);
            ItemStack icon = CodexPageWidgetRenderer.resolveItem(ch.iconItem());
            chapterTabs.add(new ChapterTabHitbox(i, tabStartX + slot * tabStride, tabY, 30, 18, ch, icon));
        }

        this.nextFrontier =
                CodexProgressionGuide.findNextFrontier(book, MycelialCodexBookScreen::isGateUnlocked, adminMode);
        if (this.nextFrontier != null) {
            if (this.viewMode == ViewMode.SYNAPTIC_WEB) {
                this.nextStepHitbox = new NextStepHitbox(this.nextFrontier, left + 128, top + PANEL_H - 25, 134, 16);
            } else {
                this.nextStepHitbox = new NextStepHitbox(this.nextFrontier, left + 173, top + PANEL_H - 25, 52, 16);
            }
        }

        // Bidirectional Bio-Scanner telemetry shortcut
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null
                && (mc.player.isCreative()
                        || hasItemInInventory(mc.player, ModItems.BIO_SCANNER.get())
                        || MycelialCuriosCompat.hasEquippedScanner(mc.player))) {
            this.addRenderableWidget(new CodexButton(
                    left + 14,
                    top + PANEL_H - 25,
                    108,
                    16,
                    Component.translatable("gui.mycelialmind.codex.open_scanner"),
                    b -> {
                        playUiSound(ModSounds.BIO_SCANNER_PING.get(), 1.0F);
                        ClientCodexOpener.openBioCodex();
                    },
                    true,
                    this::getActiveAtlas));
        }

        if (this.viewMode == ViewMode.SYNAPTIC_WEB) {
            this.searchBox = null;
            this.prevPageBtn = null;
            this.nextPageBtn = null;
            rebuildGraphNodes(left, top);
        } else {
            this.graphNodes = List.of();
            this.searchBox = new EditBox(
                    this.font,
                    left + INDEX_X_OFFSET + 4,
                    top + 47,
                    INDEX_W - 8,
                    13,
                    Component.translatable("gui.mycelialmind.codex.search_placeholder"));
            this.searchBox.setMaxLength(40);
            this.searchBox.setBordered(false);
            this.searchBox.setTextColor(MycelialUiPalette.TEXT_LAVENDER);
            this.searchBox.setValue(this.searchQuery);
            this.searchBox.setResponder(val -> {
                this.searchQuery = val == null ? "" : val;
                this.entryScrollOffset = 0;
                rebuildEntryCards(left, top);
            });
            this.addRenderableWidget(this.searchBox);

            EntryFilter[] filters = EntryFilter.values();
            int chipY = top + 62;
            for (int i = 0; i < filters.length; i++) {
                this.filterChips.add(
                        new FilterChipHitbox(filters[i], left + INDEX_X_OFFSET + 3 + i * 27, chipY, 25, 11));
            }

            rebuildEntryCards(left, top);
            rebuildRelatedLinks(left, top);

            this.prevPageBtn = this.addRenderableWidget(new CodexButton(
                    left + PAGE_X_OFFSET + 6,
                    top + PANEL_H - 25,
                    28,
                    16,
                    Component.literal("<"),
                    b -> turnPage(-1),
                    false,
                    this::getActiveAtlas));
            this.nextPageBtn = this.addRenderableWidget(new CodexButton(
                    left + PANEL_W - 42,
                    top + PANEL_H - 25,
                    28,
                    16,
                    Component.literal(">"),
                    b -> turnPage(1),
                    false,
                    this::getActiveAtlas));
            updatePageButtonStates();
        }
    }

    private void rebuildGraphNodes(int left, int top) {
        if (book == null || book.chapters().isEmpty()) {
            this.graphNodes = List.of();
            return;
        }
        CodexBookData.Chapter ch = book.chapters().get(this.chapterIdx);
        this.graphNodes = CodexSynapticGraphView.computeNodeLayout(
                ch,
                left + 16,
                top + 32,
                PANEL_W - 32,
                PANEL_H - 64,
                entry -> isGateUnlocked(entry.unlockGate()),
                ClientUnreadCodexTracker::isEntryUnread,
                canUseAdminFeatures());
    }

    private void cycleVisibleChapter(int delta) {
        if (this.chapterTabs.isEmpty()) {
            return;
        }
        int curPos = 0;
        for (int i = 0; i < this.chapterTabs.size(); i++) {
            if (this.chapterTabs.get(i).index() == this.chapterIdx) {
                curPos = i;
                break;
            }
        }
        int nextPos = (curPos + delta + this.chapterTabs.size()) % this.chapterTabs.size();
        selectChapter(this.chapterTabs.get(nextPos).index());
    }

    private void rebuildRelatedLinks(int left, int top) {
        this.relatedLinks.clear();
        if (book == null || book.chapters().isEmpty()) {
            return;
        }
        CodexBookData.Chapter ch = book.chapters().get(this.chapterIdx);
        if (ch.entries().isEmpty()) {
            return;
        }
        CodexBookData.Entry current =
                ch.entries().get(Math.min(this.entryIdx, ch.entries().size() - 1));
        List<int[]> candidates = new ArrayList<>();
        Set<String> seenIds = new LinkedHashSet<>();

        boolean revealAll = canUseAdminFeatures();
        for (String parentId : current.parents()) {
            if (!seenIds.add(parentId)) {
                continue;
            }
            for (int i = 0; i < ch.entries().size(); i++) {
                CodexBookData.Entry candidate = ch.entries().get(i);
                if (candidate.id().equals(parentId)
                        && CodexProgressionGuide.resolveEntryVisibility(
                                        ch, candidate, MycelialCodexBookScreen::isGateUnlocked, revealAll)
                                != CodexProgressionGuide.EntryVisibility.HIDDEN) {
                    candidates.add(new int[] {i, 1});
                    break;
                }
            }
        }
        for (int i = 0; i < ch.entries().size(); i++) {
            CodexBookData.Entry other = ch.entries().get(i);
            if (!other.id().equals(current.id())
                    && other.parents().contains(current.id())
                    && seenIds.add(other.id())
                    && CodexProgressionGuide.resolveEntryVisibility(
                                    ch, other, MycelialCodexBookScreen::isGateUnlocked, revealAll)
                            != CodexProgressionGuide.EntryVisibility.HIDDEN) {
                candidates.add(new int[] {i, 0});
            }
        }

        int maxLinks = Math.min(3, candidates.size());
        if (maxLinks == 0) {
            return;
        }
        int contentX = left + PAGE_X_OFFSET + 8;
        int contentW = PAGE_W - 16;
        int labelReserve = 66;
        int pillW = Math.max(36, (contentW - labelReserve - (maxLinks - 1) * 3) / maxLinks);
        int pillY = top + PANEL_H - 44;
        for (int i = 0; i < maxLinks; i++) {
            int targetIdx = candidates.get(i)[0];
            boolean isParent = candidates.get(i)[1] == 1;
            int px = contentX + labelReserve + i * (pillW + 3);
            this.relatedLinks.add(new RelatedLinkHitbox(
                    targetIdx, px, pillY, pillW, 11, ch.entries().get(targetIdx), isParent));
        }
    }

    private void rebuildEntryCards(int left, int top) {
        this.entryCards.clear();
        if (book == null || book.chapters().isEmpty()) {
            return;
        }
        String query = this.searchQuery.trim().toLowerCase(Locale.ROOT);
        int cardX = left + INDEX_X_OFFSET + 3;
        int cardY = top + 76;
        int cardW = INDEX_W - 6;
        int cardH = 17;

        boolean revealAll = canUseAdminFeatures();
        List<int[]> matches = new ArrayList<>();
        if (!query.isEmpty()) {
            for (int ci = 0; ci < book.chapters().size(); ci++) {
                CodexBookData.Chapter ch = book.chapters().get(ci);
                if (!CodexProgressionGuide.isChapterVisible(
                        book.chapters(), ci, MycelialCodexBookScreen::isGateUnlocked, revealAll)) {
                    continue;
                }
                for (int ei = 0; ei < ch.entries().size(); ei++) {
                    CodexBookData.Entry e = ch.entries().get(ei);
                    boolean unlocked = isGateUnlocked(e.unlockGate());
                    if ((revealAll || unlocked)
                            && matchesQuery(ch, e, query)
                            && matchesFilter(e, this.activeFilter, unlocked)) {
                        matches.add(new int[] {ci, ei});
                    }
                }
            }
        } else {
            CodexBookData.Chapter activeCh = book.chapters().get(chapterIdx);
            List<CodexBookData.Entry> entries = activeCh.entries();
            for (int ei = 0; ei < entries.size(); ei++) {
                CodexBookData.Entry e = entries.get(ei);
                CodexProgressionGuide.EntryVisibility vis = CodexProgressionGuide.resolveEntryVisibility(
                        activeCh, e, MycelialCodexBookScreen::isGateUnlocked, revealAll);
                if (vis == CodexProgressionGuide.EntryVisibility.HIDDEN) {
                    continue;
                }
                if (matchesFilter(e, this.activeFilter, isGateUnlocked(e.unlockGate()))) {
                    matches.add(new int[] {chapterIdx, ei});
                }
            }
        }

        boolean fromSearch = !query.isEmpty();
        int maxScroll = Math.max(0, matches.size() - MAX_VISIBLE_ENTRIES);
        this.entryScrollOffset = Mth.clamp(this.entryScrollOffset, 0, maxScroll);
        for (int slot = 0; slot < MAX_VISIBLE_ENTRIES && (slot + this.entryScrollOffset) < matches.size(); slot++) {
            int[] pair = matches.get(slot + this.entryScrollOffset);
            CodexBookData.Entry e = book.chapters().get(pair[0]).entries().get(pair[1]);
            boolean unlocked = isGateUnlocked(e.unlockGate());
            entryCards.add(new EntryCardHitbox(
                    pair[0],
                    pair[1],
                    cardX,
                    cardY + slot * 19,
                    cardW,
                    cardH,
                    e,
                    CodexPageWidgetRenderer.resolveItem(e.iconItem()),
                    unlocked,
                    fromSearch));
        }
    }

    private static boolean matchesQuery(CodexBookData.Chapter ch, CodexBookData.Entry entry, String query) {
        if (entry.id().toLowerCase(Locale.ROOT).contains(query)
                || Component.translatable(entry.titleKey())
                        .getString()
                        .toLowerCase(Locale.ROOT)
                        .contains(query)
                || Component.translatable(ch.titleKey())
                        .getString()
                        .toLowerCase(Locale.ROOT)
                        .contains(query)) {
            return true;
        }
        for (CodexBookData.Page p : entry.pages()) {
            if (Component.translatable(p.titleKey())
                    .getString()
                    .toLowerCase(Locale.ROOT)
                    .contains(query)) {
                return true;
            }
            if (p.itemId() != null && p.itemId().toLowerCase(Locale.ROOT).contains(query)) {
                return true;
            }
            if (p.entityId() != null && p.entityId().toLowerCase(Locale.ROOT).contains(query)) {
                return true;
            }
        }
        return false;
    }

    private void updatePageButtonStates() {
        if (this.prevPageBtn == null
                || this.nextPageBtn == null
                || book == null
                || book.chapters().isEmpty()) {
            return;
        }
        List<CodexBookData.Entry> entries = book.chapters().get(chapterIdx).entries();
        if (entries.isEmpty()) {
            this.prevPageBtn.active = false;
            this.nextPageBtn.active = false;
            return;
        }
        CodexBookData.Entry curEntry = entries.get(Math.min(entryIdx, entries.size() - 1));
        if (!isGateUnlocked(curEntry.unlockGate())) {
            this.prevPageBtn.active = false;
            this.nextPageBtn.active = false;
            return;
        }
        int totalPages = Math.max(1, curEntry.pages().size());
        this.prevPageBtn.active = this.pageIdx > 0;
        this.nextPageBtn.active = this.pageIdx + 1 < totalPages;
    }

    private void selectChapter(int newChapterIdx) {
        if (book == null || book.chapters().isEmpty()) {
            return;
        }
        this.chapterIdx = Mth.clamp(newChapterIdx, 0, book.chapters().size() - 1);
        this.entryIdx = 0;
        this.pageIdx = 0;
        this.entryScrollOffset = 0;
        this.textScrollOffset = 0;
        this.searchQuery = "";
        CodexBookData.Chapter ch = book.chapters().get(this.chapterIdx);
        if (this.viewMode == ViewMode.READING_SPREAD && !ch.entries().isEmpty()) {
            CodexBookData.Entry firstEntry = ch.entries().get(0);
            if (isGateUnlocked(firstEntry.unlockGate())) {
                ClientUnreadCodexTracker.markRead(ch.id(), firstEntry.id());
            }
        }
        persistReadingPosition();
        playUiSound(ModSounds.SYNAPTIC_PULSE.get(), 1.05F);
        rebuildNav();
    }

    private void selectEntry(int targetChapterIdx, int newEntryIdx) {
        if (book == null || book.chapters().isEmpty()) {
            return;
        }
        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;
        this.chapterIdx = Mth.clamp(targetChapterIdx, 0, book.chapters().size() - 1);
        List<CodexBookData.Entry> entries = book.chapters().get(chapterIdx).entries();
        if (entries.isEmpty()) {
            return;
        }
        this.entryIdx = Mth.clamp(newEntryIdx, 0, entries.size() - 1);
        this.pageIdx = 0;
        this.textScrollOffset = 0;
        CodexBookData.Chapter ch = book.chapters().get(this.chapterIdx);
        CodexBookData.Entry curEntry = entries.get(this.entryIdx);
        if (isGateUnlocked(curEntry.unlockGate())) {
            ClientUnreadCodexTracker.markRead(ch.id(), curEntry.id());
        }
        persistReadingPosition();
        if (this.viewMode == ViewMode.READING_SPREAD) {
            rebuildRelatedLinks(left, top);
            updatePageButtonStates();
        }
        playUiSound(ModSounds.UI_CODEX_TAB.get(), 1.04F);
    }

    private void turnPage(int delta) {
        if (book == null || book.chapters().isEmpty()) {
            return;
        }
        List<CodexBookData.Entry> entries = book.chapters().get(chapterIdx).entries();
        if (entries.isEmpty()) {
            return;
        }
        CodexBookData.Entry curEntry = entries.get(Math.min(entryIdx, entries.size() - 1));
        if (!isGateUnlocked(curEntry.unlockGate())) {
            return;
        }
        int totalPages = Math.max(1, curEntry.pages().size());
        int next = Mth.clamp(this.pageIdx + delta, 0, totalPages - 1);
        if (next != this.pageIdx) {
            this.pageIdx = next;
            this.textScrollOffset = 0;
            persistReadingPosition();
            updatePageButtonStates();
            playUiSound(ModSounds.UI_CODEX_TAB.get(), delta > 0 ? 1.02F : 0.96F);
        }
    }

    private static void playUiSound(SoundEvent sound, float pitch) {
        com.alex.mycelialmind.client.ClientUiAudio.playUiSound(sound, pitch, 0.75F);
    }

    private static boolean hasItemInInventory(Player player, Item item) {
        if (player.getMainHandItem().is(item) || player.getOffhandItem().is(item)) {
            return true;
        }
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(item)) {
                return true;
            }
        }
        return false;
    }

    private static boolean canUseAdminFeatures() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && (mc.player.isCreative() || mc.player.hasPermissions(2));
    }

    private static boolean isGateUnlocked(String gate) {
        Minecraft mc = Minecraft.getInstance();
        ProgressionGoalEngine.CodexProgressState state = ClientDiscoveryCache.buildProgressState(
                mc.player != null && mc.player.hasPermissions(2), mc.player != null && mc.player.isCreative());
        return ProgressionGoalEngine.isCodexGateUnlocked(gate, state);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int left = (this.width - PANEL_W) / 2;
            int top = (this.height - PANEL_H) / 2;
            int medX = left + INDEX_X_OFFSET + 3;
            int medY = top + 29;
            int telX = left + HEADER_INFO_X_OFFSET;
            int telY = top + 8;
            boolean clickedMedallion = this.viewMode == ViewMode.READING_SPREAD
                    && mouseX >= medX
                    && mouseX < medX + 18
                    && mouseY >= medY
                    && mouseY < medY + 18;
            boolean clickedTelemetry =
                    mouseX >= telX && mouseX < telX + HEADER_INFO_W && mouseY >= telY && mouseY < telY + 19;
            if (clickedMedallion || clickedTelemetry) {
                Minecraft mc = Minecraft.getInstance();
                boolean allowAll = this.showSpoilers || (mc.player != null && mc.player.isCreative());
                int effectiveLevel = resolveEffectiveHiveTier().level();
                this.previewActOverride = cyclePreviewActTier(this.previewActOverride, effectiveLevel, allowAll);
                playUiSound(ModSounds.SYNAPTIC_PULSE.get(), 1.15F);
                return true;
            }
            if (this.nextStepHitbox != null && this.nextStepHitbox.contains(mouseX, mouseY)) {
                CodexProgressionGuide.FrontierTarget target = this.nextStepHitbox.target();
                this.viewMode = ViewMode.READING_SPREAD;
                selectEntry(target.chapterIndex(), target.entryIndex());
                rebuildNav();
                return true;
            }
            for (ChapterTabHitbox tab : this.chapterTabs) {
                if (tab.contains(mouseX, mouseY)) {
                    selectChapter(tab.index());
                    return true;
                }
            }
            if (this.viewMode == ViewMode.SYNAPTIC_WEB) {
                for (CodexSynapticGraphView.GraphNode node : this.graphNodes) {
                    if (node.contains(mouseX, mouseY)) {
                        this.viewMode = ViewMode.READING_SPREAD;
                        selectEntry(this.chapterIdx, node.entryIndex());
                        rebuildNav();
                        return true;
                    }
                }
            } else {
                for (FilterChipHitbox chip : this.filterChips) {
                    if (chip.contains(mouseX, mouseY)) {
                        if (this.activeFilter != chip.filter()) {
                            this.activeFilter = chip.filter();
                            this.entryScrollOffset = 0;
                            persistReadingPosition();
                            playUiSound(ModSounds.UI_CODEX_TAB.get(), 1.1F);
                            rebuildEntryCards(left, top);
                        }
                        return true;
                    }
                }
                for (EntryCardHitbox card : this.entryCards) {
                    if (card.contains(mouseX, mouseY)) {
                        selectEntry(card.chapterIndex(), card.entryIndex());
                        return true;
                    }
                }
                for (RelatedLinkHitbox link : this.relatedLinks) {
                    if (link.contains(mouseX, mouseY)) {
                        selectEntry(this.chapterIdx, link.entryIndex());
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.viewMode == ViewMode.SYNAPTIC_WEB) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;
        if (mouseX >= left + INDEX_X_OFFSET && mouseX < left + SPINE_X_OFFSET) {
            this.entryScrollOffset = Math.max(0, this.entryScrollOffset - (int) Math.signum(scrollY));
            rebuildEntryCards(left, top);
            return true;
        }
        if (mouseX >= left + PAGE_X_OFFSET) {
            if (this.maxTextScroll > 0) {
                int nextScroll = Mth.clamp(this.textScrollOffset - (int) Math.signum(scrollY), 0, this.maxTextScroll);
                if (nextScroll != this.textScrollOffset) {
                    this.textScrollOffset = nextScroll;
                    return true;
                }
            }
            if (scrollY < 0) {
                turnPage(1);
                return true;
            } else if (scrollY > 0) {
                turnPage(-1);
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.searchBox != null && this.searchBox.isFocused()) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                this.searchBox.setFocused(false);
                return true;
            }
            if (this.searchBox.keyPressed(keyCode, scanCode, modifiers)) {
                return true;
            }
        }
        if (keyCode == GLFW.GLFW_KEY_TAB) {
            toggleViewMode();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE && this.viewMode == ViewMode.READING_SPREAD) {
            toggleViewMode();
            return true;
        }
        if (this.viewMode == ViewMode.READING_SPREAD) {
            if (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_PAGE_UP) {
                turnPage(-1);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_RIGHT || keyCode == GLFW.GLFW_KEY_PAGE_DOWN) {
                turnPage(1);
                return true;
            }
            if ((keyCode == GLFW.GLFW_KEY_UP || keyCode == GLFW.GLFW_KEY_DOWN)
                    && book != null
                    && !book.chapters().isEmpty()) {
                CodexBookData.Chapter activeCh = book.chapters().get(this.chapterIdx);
                int nextEntryIdx = CodexProgressionGuide.stepVisibleEntryIndex(
                        activeCh,
                        this.entryIdx,
                        keyCode == GLFW.GLFW_KEY_UP ? -1 : 1,
                        MycelialCodexBookScreen::isGateUnlocked,
                        canUseAdminFeatures());
                if (nextEntryIdx != this.entryIdx) {
                    selectEntry(this.chapterIdx, nextEntryIdx);
                    return true;
                }
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        this.pageRenderer.clearHoveredStack();
        this.hoveredTooltipLines = null;

        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;
        long nowMs = System.currentTimeMillis();
        float threatLevel = (float) ClientHiveCache.getThreatLevel();
        boolean reducedMotion = MycelialClientConfig.isReducedUiMotion();
        float pulse = reducedMotion ? 0.0F : computeHeartbeatIntensity(threatLevel, nowMs);
        HiveProgressionTier displayedTier = resolveDisplayedTier();
        ResourceLocation atlas = atlasForTier(displayedTier);

        if (!reducedMotion) {
            renderFloatingSpores(graphics, left, top, nowMs, pulse, displayedTier.level());
        }
        renderChapterRibbonTabs(graphics, atlas, mouseX, mouseY, pulse);
        renderBookTomeFrame(graphics, atlas, left, top, threatLevel, pulse);

        if (book == null || book.chapters().isEmpty()) {
            graphics.drawCenteredString(
                    this.font,
                    Component.translatable("gui.mycelialmind.codex.not_loaded"),
                    this.width / 2,
                    this.height / 2,
                    MycelialUiPalette.ACCENT_RED_CRITICAL);
            super.render(graphics, mouseX, mouseY, partialTick);
            return;
        }

        CodexBookData.Chapter ch = book.chapters().get(chapterIdx);
        Component chHeader = Component.translatable(
                "gui.mycelialmind.codex.chapter_header", ch.number(), Component.translatable(ch.titleKey()));
        drawScaledText(
                graphics,
                chHeader,
                left + HEADER_INFO_X_OFFSET,
                top + 8,
                HEADER_INFO_W,
                MycelialUiPalette.TEXT_PRIMARY,
                true);
        renderSynapticHeaderTelemetry(
                graphics, left + HEADER_INFO_X_OFFSET, top + 18, HEADER_INFO_W, displayedTier, threatLevel, pulse);
        if (mouseX >= left + HEADER_INFO_X_OFFSET
                && mouseX < left + HEADER_INFO_X_OFFSET + HEADER_INFO_W
                && mouseY >= top + 8
                && mouseY < top + 27) {
            this.hoveredTooltipLines = List.of(
                    buildActTooltip(displayedTier),
                    Component.translatable(ClientDiscoveryCache.nextCampaignRequirementKey()));
        }

        if (this.viewMode == ViewMode.SYNAPTIC_WEB) {
            if (this.graphNodes.isEmpty()) {
                rebuildGraphNodes(left, top);
            }
            CodexSynapticGraphView.GraphNode hoveredNode = CodexSynapticGraphView.renderSynapticWeb(
                    graphics,
                    this.font,
                    atlas,
                    ch,
                    this.graphNodes,
                    left + 16,
                    top + 32,
                    PANEL_W - 32,
                    PANEL_H - 64,
                    this.entryIdx,
                    nowMs,
                    pulse,
                    mouseX,
                    mouseY);
            if (hoveredNode != null) {
                List<Component> tip = new ArrayList<>();
                if (hoveredNode.unlocked()) {
                    tip.add(Component.translatable(hoveredNode.entry().titleKey())
                            .withStyle(ChatFormatting.AQUA));
                    tip.add(Component.translatable(hoveredNode.entry().subtitleKey())
                            .withStyle(ChatFormatting.GRAY));
                } else {
                    tip.add(Component.translatable("gui.mycelialmind.codex.redacted_title")
                            .withStyle(ChatFormatting.GOLD));
                    tip.add(buildLockedEntryMessage(hoveredNode.entry().unlockGate())
                            .copy()
                            .withStyle(ChatFormatting.YELLOW));
                }
                this.hoveredTooltipLines = tip;
            }
            int unlockedCount = (int) ch.entries().stream()
                    .filter(e -> isGateUnlocked(e.unlockGate()))
                    .count();
            String progress = "[" + unlockedCount + " / " + ch.entries().size() + "]";
            graphics.drawCenteredString(
                    this.font, progress, left + PANEL_W - 60, top + PANEL_H - 21, MycelialUiPalette.ACCENT_LIME);
        } else {
            renderLeftIndexSpread(graphics, atlas, left, top, ch, displayedTier, mouseX, mouseY, pulse);
            renderRightReadingSpread(graphics, atlas, left, top, ch, displayedTier, mouseX, mouseY, pulse);
        }

        renderNextStepGuidePill(graphics, left, top, mouseX, mouseY);

        super.render(graphics, mouseX, mouseY, partialTick);

        if (this.searchBox != null
                && this.viewMode == ViewMode.READING_SPREAD
                && this.searchQuery.isEmpty()
                && !this.searchBox.isFocused()) {
            graphics.drawString(
                    this.font,
                    "...",
                    this.searchBox.getX() + 2,
                    this.searchBox.getY() + 1,
                    MycelialUiPalette.TEXT_MUTED,
                    false);
        }

        ItemStack hoveredStack = this.pageRenderer.getHoveredStack();
        if (hoveredStack != null && !hoveredStack.isEmpty()) {
            graphics.renderTooltip(this.font, hoveredStack, mouseX, mouseY);
        } else if (this.hoveredTooltipLines != null && !this.hoveredTooltipLines.isEmpty()) {
            graphics.renderComponentTooltip(this.font, this.hoveredTooltipLines, mouseX, mouseY);
        }
    }

    /**
     * Computes an organic Hive-Mind synaptic pulse intensity in [0.0, 1.0] whose cadence
     * and baseline amplitude scale with {@code threatLevel} (0..100).
     */
    public static float computeHeartbeatIntensity(float threatLevel, long timeMs) {
        float threatNorm = Mth.clamp(threatLevel / 100.0F, 0.0F, 1.0F);
        double speedHz = 0.0022 + threatNorm * 0.0048;
        float wave = 0.5F + 0.5F * (float) Math.sin(timeMs * speedHz);
        return Mth.clamp(0.15F * threatNorm + wave * (0.35F + 0.50F * threatNorm), 0.0F, 1.0F);
    }

    private void renderFloatingSpores(GuiGraphics graphics, int left, int top, long nowMs, float pulse, int stage) {
        double t = nowMs * 0.001;
        int w = Math.max(1, this.width);
        int h = Math.max(1, this.height);
        int[] xs = new int[24];
        int[] ys = new int[24];
        boolean[] visible = new boolean[24];
        for (int i = 0; i < 24; i++) {
            float seedX = ((i * 73 + 19) % 100) / 100.0F;
            float seedY = ((i * 41 + 37) % 100) / 100.0F;
            double driftY = (seedY - t * (0.024 + (i % 4) * 0.007)) % 1.0;
            if (driftY < 0.0) driftY += 1.0;
            double swayX = seedX + Math.sin(t * 0.85 + i * 1.6) * 0.028;
            int sx = Mth.clamp((int) (swayX * w), 2, w - 4);
            int sy = Mth.clamp((int) (driftY * h), 2, h - 4);
            xs[i] = sx;
            ys[i] = sy;
            boolean insideReadZone = sx > left + INDEX_X_OFFSET + 4
                    && sx < left + PANEL_W - 8
                    && sy > top + 28
                    && sy < top + PANEL_H - 26;
            if (insideReadZone && (i % 3 != 0)) {
                continue;
            }
            visible[i] = true;
            int size = i % 5 == 0 ? 3 : 2;
            int alpha = Math.round(60 + 75 * pulse) << 24;
            int rgb =
                    switch (i % 3) {
                        case 0 -> MycelialUiPalette.rgb(MycelialUiPalette.ACCENT_LIME);
                        case 1 -> MycelialUiPalette.rgb(MycelialUiPalette.ACCENT_CYAN);
                        default -> MycelialUiPalette.rgb(MycelialUiPalette.ACCENT_VIOLET);
                    };
            graphics.fill(sx, sy, sx + size, sy + size, alpha | rgb);
        }
        if (stage >= 1) {
            int maxDistSq = (42 + stage * 22) * (42 + stage * 22);
            int linkAlpha = Math.round(28 + stage * 18 + pulse * 30) << 24;
            int linksDrawn = 0;
            int maxLinks = 10 + stage * 8;
            for (int i = 0; i < 24 && linksDrawn < maxLinks; i++) {
                if (!visible[i]) continue;
                for (int j = i + 1; j < 24 && linksDrawn < maxLinks; j++) {
                    if (!visible[j]) continue;
                    int dx = xs[j] - xs[i];
                    int dy = ys[j] - ys[i];
                    if (dx * dx + dy * dy <= maxDistSq) {
                        int linkCol = linkAlpha
                                | (linksDrawn % 2 == 0
                                        ? MycelialUiPalette.rgb(MycelialUiPalette.ACCENT_CYAN)
                                        : MycelialUiPalette.rgb(MycelialUiPalette.ACCENT_LIME));
                        for (int s = 1; s < 5; s++) {
                            int lx = xs[i] + (dx * s) / 5;
                            int ly = ys[i] + (dy * s) / 5;
                            graphics.fill(lx, ly, lx + 1, ly + 1, linkCol);
                        }
                        linksDrawn++;
                    }
                }
            }
        }
    }

    private void renderChapterRibbonTabs(
            GuiGraphics graphics, ResourceLocation atlas, int mouseX, int mouseY, float pulse) {
        for (ChapterTabHitbox tab : this.chapterTabs) {
            boolean active = tab.index() == this.chapterIdx;
            boolean hovered = tab.contains(mouseX, mouseY);
            boolean isArchive = "archivo_engramas".equals(tab.chapter().id());
            int ty = active ? tab.y() - 2 : (hovered ? tab.y() - 1 : tab.y());
            int u = active ? 90 : 68;
            graphics.blit(atlas, tab.x(), ty, u, 204, 20, 18, 256, 256);
            graphics.fill(
                    tab.x() + 20,
                    ty,
                    tab.x() + tab.w(),
                    ty + 18,
                    active
                            ? MycelialUiPalette.SURFACE_ACTIVE
                            : (isArchive ? MycelialUiPalette.SURFACE_ELEVATED : MycelialUiPalette.SURFACE_INSET));
            if (active || hovered || isArchive) {
                int outline = active
                        ? CodexMarkdownFormatter.lerpBioColor(
                                MycelialUiPalette.STATUS_SUCCESS, MycelialUiPalette.ACCENT_CYAN, pulse)
                        : (isArchive ? MycelialUiPalette.STATUS_WARNING : MycelialUiPalette.BORDER_PANEL);
                graphics.renderOutline(tab.x(), ty, tab.w(), 18, outline);
            }
            graphics.pose().pushPose();
            graphics.pose().translate(tab.x() + 7, ty + 1, 0);
            graphics.renderItem(tab.icon(), 0, 0);
            graphics.pose().popPose();

            if (ClientUnreadCodexTracker.hasUnreadInChapter(tab.chapter().id())) {
                int bx = tab.x() + tab.w() - 7;
                int by = ty - 2;
                graphics.fill(bx, by, bx + 7, by + 9, MycelialUiPalette.SURFACE_BASE);
                graphics.renderOutline(bx, by, 7, 9, MycelialUiPalette.ACCENT_CYAN);
                graphics.drawString(this.font, "!", bx + 2, by + 1, MycelialUiPalette.ACCENT_CYAN, false);
            }

            if (hovered) {
                this.hoveredTooltipLines = List.of(Component.translatable(
                        "gui.mycelialmind.codex.chapter_header",
                        tab.chapter().number(),
                        Component.translatable(tab.chapter().titleKey())));
            }
        }
    }

    private void renderBookTomeFrame(
            GuiGraphics graphics, ResourceLocation atlas, int left, int top, float threatLevel, float pulse) {
        graphics.fill(
                left - 3,
                top - 3,
                left + PANEL_W + 3,
                top + PANEL_H + 3,
                MycelialUiPalette.withAlpha(MycelialUiPalette.SURFACE_INSET, 0xCC));
        graphics.fill(left, top, left + PANEL_W, top + PANEL_H, MycelialUiPalette.SURFACE_BASE);
        int outerBorder = threatLevel >= 50.0F
                ? CodexMarkdownFormatter.lerpBioColor(
                        MycelialUiPalette.BORDER_PANEL, MycelialUiPalette.ACCENT_CYAN, pulse)
                : CodexMarkdownFormatter.lerpBioColor(
                        MycelialUiPalette.BORDER_SUBTLE, MycelialUiPalette.BORDER_PANEL, pulse);
        int innerBorder = CodexMarkdownFormatter.lerpBioColor(
                MycelialUiPalette.BORDER_SUBTLE,
                MycelialUiPalette.STATUS_SUCCESS,
                pulse * (threatLevel >= 50.0F ? 0.55F : 0.30F));
        graphics.renderOutline(left, top, PANEL_W, PANEL_H, outerBorder);
        graphics.renderOutline(left + 2, top + 2, PANEL_W - 4, PANEL_H - 4, innerBorder);

        int axonGlow = CodexMarkdownFormatter.lerpBioColor(
                MycelialUiPalette.BORDER_SUBTLE, MycelialUiPalette.ACCENT_CYAN, pulse);
        graphics.fill(left + 12, top + 4, left + PANEL_W - 12, top + 5, axonGlow);
        graphics.fill(left + 12, top + PANEL_H - 5, left + PANEL_W - 12, top + PANEL_H - 4, axonGlow);

        if (this.viewMode == ViewMode.READING_SPREAD) {
            int indexX = left + INDEX_X_OFFSET;
            int indexY = top + 28;
            int indexH = PANEL_H - 56;
            graphics.blit(atlas, indexX, indexY, INDEX_W, indexH, 9, 9, 76, 182, 256, 256);
            graphics.renderOutline(indexX, indexY, INDEX_W, indexH, MycelialUiPalette.BORDER_SUBTLE);

            int spineX = left + SPINE_X_OFFSET;
            graphics.blit(atlas, spineX, top + 6, SPINE_W, PANEL_H - 12, 85, 7, 7, 186, 256, 256);
            if (threatLevel >= 50.0F) {
                int surgeAlpha = Math.round(36 + 64 * pulse) << 24;
                graphics.fill(
                        spineX + 1,
                        top + 14,
                        spineX + SPINE_W - 1,
                        top + PANEL_H - 14,
                        surgeAlpha | MycelialUiPalette.rgb(MycelialUiPalette.ACCENT_CYAN));
            }

            int pageX = left + PAGE_X_OFFSET;
            int pageY = top + 28;
            int pageH = PANEL_H - 56;
            graphics.blit(atlas, pageX, pageY, PAGE_W, pageH, 92, 9, 155, 182, 256, 256);
            graphics.renderOutline(pageX, pageY, PAGE_W, pageH, MycelialUiPalette.BORDER_PANEL);
        }

        graphics.blit(atlas, left + 1, top + 1, 2, 2, 10, 10, 256, 256);
        graphics.blit(atlas, left + PANEL_W - 11, top + 1, 243, 2, 10, 10, 256, 256);
        graphics.blit(atlas, left + 1, top + PANEL_H - 11, 2, 187, 10, 10, 256, 256);
        graphics.blit(atlas, left + PANEL_W - 11, top + PANEL_H - 11, 243, 187, 10, 10, 256, 256);
    }

    private void renderLeftIndexSpread(
            GuiGraphics graphics,
            ResourceLocation atlas,
            int left,
            int top,
            CodexBookData.Chapter ch,
            HiveProgressionTier displayedTier,
            int mouseX,
            int mouseY,
            float pulse) {
        int indexX = left + INDEX_X_OFFSET;
        int indexY = top + 28;

        int unlockedCount = 0;
        for (CodexBookData.Entry e : ch.entries()) {
            if (isGateUnlocked(e.unlockGate())) {
                unlockedCount++;
            }
        }
        int medU = 112 + displayedTier.level() * 18;
        graphics.blit(atlas, indexX + 3, indexY + 2, 14, 14, medU, 204, 16, 16, 256, 256);
        String chBadge =
                "#" + ch.number() + "  [" + unlockedCount + "/" + ch.entries().size() + "]";
        drawScaledText(
                graphics,
                Component.literal(chBadge),
                indexX + 20,
                indexY + 5,
                INDEX_W - 24,
                MycelialUiPalette.TEXT_SECONDARY,
                true);

        if (mouseX >= indexX + 3 && mouseX < indexX + 19 && mouseY >= indexY + 2 && mouseY < indexY + 18) {
            this.hoveredTooltipLines = List.of(buildActTooltip(displayedTier));
        }

        int sx = indexX + 3;
        int sy = top + 45;
        int sw = INDEX_W - 6;
        graphics.blit(atlas, sx, sy, sw, 15, 0, 228, 106, 15, 256, 256);
        boolean searchFocused = this.searchBox != null && this.searchBox.isFocused();
        int searchBorder = searchFocused
                ? CodexMarkdownFormatter.lerpBioColor(
                        MycelialUiPalette.STATUS_SUCCESS, MycelialUiPalette.ACCENT_CYAN, pulse)
                : MycelialUiPalette.BORDER_SUBTLE;
        graphics.renderOutline(sx, sy, sw, 15, searchBorder);

        for (FilterChipHitbox chip : this.filterChips) {
            boolean selected = chip.filter() == this.activeFilter;
            boolean hovered = chip.contains(mouseX, mouseY);
            graphics.fill(
                    chip.x(),
                    chip.y(),
                    chip.x() + chip.w(),
                    chip.y() + chip.h(),
                    selected
                            ? MycelialUiPalette.SURFACE_ACTIVE
                            : (hovered ? MycelialUiPalette.SURFACE_HOVER : MycelialUiPalette.SURFACE_ELEVATED));
            graphics.renderOutline(
                    chip.x(),
                    chip.y(),
                    chip.w(),
                    chip.h(),
                    selected
                            ? MycelialUiPalette.ACCENT_CYAN
                            : (hovered ? MycelialUiPalette.BORDER_HOVER : MycelialUiPalette.BORDER_SUBTLE));
            if (selected) {
                graphics.fill(
                        chip.x(),
                        chip.y() + chip.h() - 2,
                        chip.x() + chip.w(),
                        chip.y() + chip.h(),
                        MycelialUiPalette.ACCENT_CYAN);
            }
            Component chipLabel = Component.translatable(chip.filter().translationKey());
            drawScaledText(
                    graphics,
                    chipLabel,
                    chip.x() + 2,
                    chip.y() + 2,
                    chip.w() - 4,
                    selected ? MycelialUiPalette.ACCENT_CYAN : MycelialUiPalette.TEXT_SECONDARY,
                    false);
            if (hovered) {
                this.hoveredTooltipLines = List.of(chipLabel);
            }
        }

        if (this.entryCards.isEmpty()) {
            List<FormattedCharSequence> emptyLines =
                    this.font.split(Component.translatable("gui.mycelialmind.codex.empty_results"), INDEX_W - 8);
            for (int i = 0; i < emptyLines.size(); i++) {
                graphics.drawString(
                        this.font,
                        emptyLines.get(i),
                        indexX + 4,
                        top + 82 + i * 10,
                        MycelialUiPalette.TEXT_SECONDARY,
                        false);
            }
        }

        for (EntryCardHitbox card : this.entryCards) {
            boolean selected = card.chapterIndex() == this.chapterIdx && card.entryIndex() == this.entryIdx;
            boolean hovered = card.contains(mouseX, mouseY);

            graphics.blit(atlas, card.x(), card.y(), card.w(), card.h(), 180, 228, 72, 17, 256, 256);
            if (selected) {
                graphics.fill(
                        card.x(),
                        card.y(),
                        card.x() + card.w(),
                        card.y() + card.h(),
                        MycelialUiPalette.withAlpha(MycelialUiPalette.SURFACE_ACTIVE, 0x55));
            } else if (hovered) {
                graphics.fill(
                        card.x(),
                        card.y(),
                        card.x() + card.w(),
                        card.y() + card.h(),
                        MycelialUiPalette.withAlpha(MycelialUiPalette.SURFACE_HOVER, 0x33));
            }
            int border = selected
                    ? MycelialUiPalette.ACCENT_CYAN
                    : (hovered ? MycelialUiPalette.BORDER_HOVER : MycelialUiPalette.BORDER_SUBTLE);
            graphics.renderOutline(card.x(), card.y(), card.w(), card.h(), border);

            if (selected) {
                graphics.fill(card.x(), card.y(), card.x() + 2, card.y() + card.h(), MycelialUiPalette.ACCENT_CYAN);
            }

            if (card.unlocked()) {
                graphics.pose().pushPose();
                graphics.pose().translate(card.x() + 3, card.y() + 2.5F, 0);
                graphics.pose().scale(0.75F, 0.75F, 1.0F);
                graphics.renderItem(card.icon(), 0, 0);
                graphics.pose().popPose();
            } else {
                graphics.drawString(this.font, "?", card.x() + 6, card.y() + 5, MycelialUiPalette.ACCENT_AMBER, false);
            }

            boolean unread = card.unlocked()
                    && ClientUnreadCodexTracker.isEntryUnread(
                            book.chapters().get(card.chapterIndex()).id(),
                            card.entry().id());
            Component titleComp;
            if (card.unlocked()) {
                String prefix = card.fromSearch() ? ("#" + (card.chapterIndex() + 1) + " ") : "";
                titleComp = Component.literal(prefix)
                        .append(Component.translatable(card.entry().titleKey()));
            } else {
                titleComp = Component.translatable("gui.mycelialmind.codex.redacted_title");
            }
            int textColor = card.unlocked()
                    ? (selected ? MycelialUiPalette.STATUS_SUCCESS : MycelialUiPalette.TEXT_PRIMARY)
                    : MycelialUiPalette.ACCENT_AMBER;
            int badgeReserve = 0;
            if (unread) {
                Component newBadge = Component.translatable("gui.mycelialmind.codex.new_badge");
                int bw = this.font.width(newBadge) + 6;
                int bx = card.x() + card.w() - bw - 3;
                int by = card.y() + 4;
                graphics.fill(bx, by, bx + bw, by + 10, MycelialUiPalette.SURFACE_ACTIVE);
                graphics.renderOutline(bx, by, bw, 10, MycelialUiPalette.ACCENT_CYAN);
                graphics.drawString(this.font, newBadge, bx + 3, by + 1, MycelialUiPalette.ACCENT_CYAN, false);
                badgeReserve = bw + 4;
            }
            drawClippedOrScaledText(
                    graphics,
                    titleComp,
                    card.x() + 18,
                    card.y() + 5,
                    card.w() - 21 - badgeReserve,
                    textColor,
                    selected);

            if (hovered) {
                if (card.unlocked()) {
                    this.hoveredTooltipLines =
                            List.of(Component.translatable(card.entry().titleKey()));
                } else {
                    this.hoveredTooltipLines = List.of(
                            Component.translatable("gui.mycelialmind.codex.redacted_title")
                                    .withStyle(ChatFormatting.GOLD),
                            buildLockedEntryMessage(card.entry().unlockGate())
                                    .copy()
                                    .withStyle(ChatFormatting.YELLOW));
                }
            }
        }
    }

    private Component buildActTooltip(HiveProgressionTier tier) {
        String mode = this.previewActOverride >= 0 ? "Preview" : "Live";
        return Component.literal(String.format(
                Locale.ROOT,
                "Act %d (%s) [%s] - HP x%.2f  DMG x%.2f  ARM +%.0f  SPD x%.2f",
                tier.actNumber(),
                MycelialText.progressionTier(tier).getString(),
                mode,
                tier.healthMultiplier(),
                tier.damageMultiplier(),
                tier.armorBonus(),
                tier.speedMultiplier()));
    }

    private static Component buildLockedEntryMessage(String gate) {
        if (gate == null || gate.isBlank()) {
            return Component.translatable("gui.mycelialmind.codex.locked", "");
        }
        if (gate.startsWith("engram:")) {
            FieldEngramId engram = FieldEngramId.byIdOrNull(gate.substring("engram:".length()));
            if (engram != null) {
                return Component.translatable(
                        "gui.mycelialmind.codex.locked.engram",
                        Component.translatable(engram.titleKey()),
                        Component.translatable(engram.hintKey()));
            }
        }
        if (gate.startsWith("milestone:")) {
            String key = "gui.mycelialmind.codex.locked.milestone_" + gate.substring("milestone:".length());
            return Component.translatable(key);
        }
        if (gate.startsWith("research:")) {
            String suffix = gate.substring("research:".length());
            String key = "spore_found".equals(suffix)
                    ? "gui.mycelialmind.codex.locked.research_spore_found"
                    : "gui.mycelialmind.codex.locked.research_default";
            return Component.translatable(key);
        }
        if (gate.startsWith("species_count:")) {
            return Component.translatable("gui.mycelialmind.codex.locked.species_count", parseGateCount(gate, 1));
        }
        if (gate.startsWith("trait_count:")) {
            return Component.translatable("gui.mycelialmind.codex.locked.trait_count", parseGateCount(gate, 1));
        }
        if (gate.startsWith("strain_count:")) {
            return Component.translatable("gui.mycelialmind.codex.locked.strain_count", parseGateCount(gate, 1));
        }
        if (gate.startsWith("secret_count:")) {
            return Component.translatable("gui.mycelialmind.codex.locked.secret_count", parseGateCount(gate, 1));
        }
        return switch (gate) {
            case "act_2" -> Component.translatable("gui.mycelialmind.codex.locked.act_2");
            case "act_3" -> Component.translatable("gui.mycelialmind.codex.locked.act_3");
            case "act_4" -> Component.translatable("gui.mycelialmind.codex.locked.act_4");
            case "deep_mycelium" -> Component.translatable("gui.mycelialmind.codex.locked.deep_mycelium");
            case "post_matriarch" -> Component.translatable("gui.mycelialmind.codex.locked.post_matriarch");
            case "secret_hint" -> Component.translatable("gui.mycelialmind.codex.locked.secret_hint");
            case "secret_spoiler" -> Component.translatable("gui.mycelialmind.codex.locked.secret_spoiler");
            case "admin" -> Component.translatable("gui.mycelialmind.codex.locked.admin");
            default -> Component.translatable("gui.mycelialmind.codex.locked", gate);
        };
    }

    private static int parseGateCount(String gate, int fallback) {
        int colon = gate.indexOf(':');
        if (colon < 0 || colon + 1 >= gate.length()) {
            return fallback;
        }
        try {
            return Math.max(1, Integer.parseInt(gate.substring(colon + 1).trim()));
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private void renderNextStepGuidePill(GuiGraphics graphics, int left, int top, int mouseX, int mouseY) {
        if (this.nextStepHitbox == null) {
            if (this.viewMode == ViewMode.SYNAPTIC_WEB && this.nextFrontier == null) {
                Component done = Component.translatable("gui.mycelialmind.codex.next_step_complete");
                drawScaledText(
                        graphics, done, left + 128, top + PANEL_H - 21, 134, MycelialUiPalette.STATUS_SUCCESS, false);
            }
            return;
        }
        NextStepHitbox box = this.nextStepHitbox;
        boolean hovered = box.contains(mouseX, mouseY);
        graphics.fill(
                box.x(),
                box.y(),
                box.x() + box.w(),
                box.y() + box.h(),
                hovered ? MycelialUiPalette.SURFACE_ACTIVE : MycelialUiPalette.SURFACE_ELEVATED);
        graphics.renderOutline(
                box.x(),
                box.y(),
                box.w(),
                box.h(),
                hovered ? MycelialUiPalette.ACCENT_AMBER : MycelialUiPalette.BORDER_SUBTLE);
        Component label = this.viewMode == ViewMode.SYNAPTIC_WEB
                ? Component.translatable(
                        "gui.mycelialmind.codex.next_step",
                        Component.translatable(box.target().chapter().titleKey()))
                : Component.translatable(
                        "gui.mycelialmind.codex.next_step",
                        Component.translatable("gui.mycelialmind.codex.redacted_title"));
        drawScaledText(
                graphics,
                label,
                box.x() + 4,
                box.y() + 4,
                box.w() - 8,
                hovered ? MycelialUiPalette.ACCENT_AMBER : MycelialUiPalette.TEXT_SECONDARY,
                false);
        if (hovered) {
            this.hoveredTooltipLines = List.of(
                    Component.translatable(
                                    "gui.mycelialmind.codex.chapter_header",
                                    box.target().chapter().number(),
                                    Component.translatable(
                                            box.target().chapter().titleKey()))
                            .withStyle(ChatFormatting.AQUA),
                    buildLockedEntryMessage(box.target().entry().unlockGate())
                            .copy()
                            .withStyle(ChatFormatting.YELLOW));
        }
    }

    private void renderRightReadingSpread(
            GuiGraphics graphics,
            ResourceLocation atlas,
            int left,
            int top,
            CodexBookData.Chapter ch,
            HiveProgressionTier displayedTier,
            int mouseX,
            int mouseY,
            float pulse) {
        if (ch.entries().isEmpty()) {
            return;
        }

        CodexBookData.Entry entry =
                ch.entries().get(Math.min(entryIdx, ch.entries().size() - 1));
        int contentX = left + PAGE_X_OFFSET + 8;
        int contentW = PAGE_W - 16;
        int pageTop = top + 33;
        int pageBottom = this.relatedLinks.isEmpty() ? (top + PANEL_H - 32) : (top + PANEL_H - 47);

        if (!isGateUnlocked(entry.unlockGate())) {
            int medU = 112 + displayedTier.level() * 18;
            graphics.blit(atlas, contentX, pageTop, 16, 16, medU, 204, 16, 16, 256, 256);
            drawScaledText(
                    graphics,
                    Component.translatable("gui.mycelialmind.codex.redacted_title"),
                    contentX + 20,
                    pageTop + 4,
                    contentW - 22,
                    MycelialUiPalette.ACCENT_GOLD,
                    true);
            graphics.fill(
                    contentX, pageTop + 20, contentX + contentW, pageTop + 21, MycelialUiPalette.DIVIDER_HAIRLINE);

            Component lockedMsg = buildLockedEntryMessage(entry.unlockGate());
            int boxY = pageTop + 30;
            List<FormattedCharSequence> lines = this.font.split(lockedMsg, contentW - 12);
            int boxH = Math.max(46, lines.size() * 10 + 16);
            graphics.fill(contentX, boxY, contentX + contentW, boxY + boxH, MycelialUiPalette.SURFACE_ELEVATED);
            graphics.renderOutline(contentX, boxY, contentW, boxH, MycelialUiPalette.ACCENT_GOLD);
            for (int i = 0; i < lines.size(); i++) {
                graphics.drawString(
                        this.font,
                        lines.get(i),
                        contentX + 6,
                        boxY + 8 + i * 10,
                        MycelialUiPalette.ACCENT_AMBER,
                        false);
            }
            renderRelatedLinksStrip(graphics, contentX, mouseX, mouseY);
            return;
        }

        if (entry.pages().isEmpty()) {
            return;
        }

        CodexBookData.Page page =
                entry.pages().get(Math.min(pageIdx, entry.pages().size() - 1));
        ItemStack headerIcon =
                CodexPageWidgetRenderer.resolveItem(page.itemId() != null ? page.itemId() : entry.iconItem());
        graphics.pose().pushPose();
        graphics.pose().translate(contentX, pageTop - 1, 0);
        graphics.pose().scale(0.85F, 0.85F, 1.0F);
        graphics.renderItem(headerIcon, 0, 0);
        graphics.pose().popPose();

        drawScaledText(
                graphics,
                Component.translatable(page.titleKey()),
                contentX + 17,
                pageTop + 3,
                contentW - 18,
                MycelialUiPalette.ACCENT_CYAN,
                true);
        int ruleColor = CodexMarkdownFormatter.lerpBioColor(
                MycelialUiPalette.BORDER_SUBTLE, MycelialUiPalette.BORDER_PANEL, pulse);
        graphics.fill(contentX, pageTop + 15, contentX + contentW, pageTop + 16, ruleColor);
        graphics.fill(
                contentX + contentW / 2 - 8,
                pageTop + 15,
                contentX + contentW / 2 + 8,
                pageTop + 16,
                MycelialUiPalette.ACCENT_LIME);

        int textY = pageTop + 20;
        String type = page.type() != null ? page.type() : "text";

        if ("spotlight".equals(type) && page.itemId() != null) {
            textY = this.pageRenderer.renderSpotlightWidget(
                    graphics, this.font, atlas, page, contentX, textY, contentW, mouseX, mouseY);
        } else if ("recipe".equals(type) && page.recipeId() != null) {
            textY = this.pageRenderer.renderRecipeWidget(
                    graphics, this.font, atlas, page, contentX, textY, contentW, mouseX, mouseY);
        } else if ("entity".equals(type) && page.entityId() != null) {
            textY = this.pageRenderer.renderEntityWidget(
                    graphics, this.font, atlas, page, contentX, textY, contentW, mouseX, mouseY, pulse);
        }

        if (shouldMaskSpoilerPage(
                page.isSpoiler(), this.showSpoilers, canUseAdminFeatures(), entry.unlockGate(), true)) {
            graphics.fill(
                    contentX,
                    textY,
                    contentX + contentW,
                    textY + 26,
                    MycelialUiPalette.withAlpha(MycelialUiPalette.SURFACE_WARN_TINT, 0xAA));
            graphics.renderOutline(contentX, textY, contentW, 26, MycelialUiPalette.ACCENT_GOLD);
            List<FormattedCharSequence> spLines =
                    this.font.split(Component.translatable("gui.mycelialmind.codex.spoiler_hidden"), contentW - 8);
            for (int i = 0; i < spLines.size() && i < 2; i++) {
                graphics.drawString(
                        this.font,
                        spLines.get(i),
                        contentX + 4,
                        textY + 4 + i * 10,
                        MycelialUiPalette.ACCENT_GOLD,
                        false);
            }
            this.maxTextScroll = 0;
        } else {
            int[] scrollState = this.pageRenderer.renderFormattedBodyText(
                    graphics,
                    this.font,
                    atlas,
                    page,
                    type,
                    contentX,
                    textY,
                    contentW,
                    pageBottom,
                    this.textScrollOffset);
            this.maxTextScroll = scrollState[0];
            this.textScrollOffset = scrollState[1];
        }

        renderRelatedLinksStrip(graphics, contentX, mouseX, mouseY);

        String pageCounter = (pageIdx + 1) + " / " + entry.pages().size();
        graphics.drawCenteredString(
                this.font,
                pageCounter,
                left + PAGE_X_OFFSET + PAGE_W / 2,
                top + PANEL_H - 21,
                MycelialUiPalette.TEXT_SECONDARY);
    }

    private void renderRelatedLinksStrip(GuiGraphics graphics, int contentX, int mouseX, int mouseY) {
        if (this.relatedLinks.isEmpty()) {
            return;
        }
        int stripY = this.relatedLinks.get(0).y();
        drawScaledText(
                graphics,
                Component.translatable("gui.mycelialmind.codex.related_entries"),
                contentX,
                stripY + 2,
                62,
                MycelialUiPalette.TEXT_MUTED,
                false);
        for (RelatedLinkHitbox link : this.relatedLinks) {
            boolean hovered = link.contains(mouseX, mouseY);
            graphics.fill(
                    link.x(),
                    link.y(),
                    link.x() + link.w(),
                    link.y() + link.h(),
                    hovered ? MycelialUiPalette.SURFACE_HOVER : MycelialUiPalette.SURFACE_ELEVATED);
            graphics.renderOutline(
                    link.x(),
                    link.y(),
                    link.w(),
                    link.h(),
                    hovered
                            ? MycelialUiPalette.ACCENT_CYAN
                            : (link.isParent() ? MycelialUiPalette.BORDER_PANEL : MycelialUiPalette.BORDER_SUBTLE));
            boolean linkUnlocked = isGateUnlocked(link.entry().unlockGate());
            String prefix = link.isParent() ? "< " : "> ";
            Component linkLabel = linkUnlocked
                    ? Component.translatable(link.entry().titleKey())
                    : Component.translatable("gui.mycelialmind.codex.redacted_title");
            Component title = Component.literal(prefix).append(linkLabel);
            drawClippedOrScaledText(
                    graphics,
                    title,
                    link.x() + 3,
                    link.y() + 2,
                    link.w() - 6,
                    linkUnlocked
                            ? (hovered ? MycelialUiPalette.TEXT_PRIMARY : MycelialUiPalette.ACCENT_CYAN)
                            : MycelialUiPalette.ACCENT_AMBER,
                    false);
            if (hovered) {
                this.hoveredTooltipLines = List.of(linkLabel);
            }
        }
    }

    private void renderSynapticHeaderTelemetry(
            GuiGraphics graphics, int x, int y, int width, HiveProgressionTier tier, float threatLevel, float pulse) {
        float fillFrac = Mth.clamp(threatLevel / 100.0F, 0.0F, 1.0F);
        int barH = 4;
        graphics.fill(x, y, x + width, y + barH, MycelialUiPalette.SURFACE_INSET);
        graphics.renderOutline(x, y, width, barH, MycelialUiPalette.BORDER_SUBTLE);
        int fillW = Math.max(fillFrac > 0.01F ? 2 : 0, Math.round((width - 2) * fillFrac));
        int fillColor =
                switch (tier) {
                    case DORMANT -> CodexMarkdownFormatter.lerpBioColor(
                            MycelialUiPalette.BORDER_PANEL, MycelialUiPalette.ACCENT_CYAN, pulse);
                    case AWAKENED -> CodexMarkdownFormatter.lerpBioColor(
                            MycelialUiPalette.STATUS_SUCCESS, MycelialUiPalette.ACCENT_CYAN, pulse);
                    case ADAPTIVE -> CodexMarkdownFormatter.lerpBioColor(
                            MycelialUiPalette.STATUS_WARNING, MycelialUiPalette.ACCENT_CYAN, pulse);
                    case OVERMIND -> CodexMarkdownFormatter.lerpBioColor(
                            MycelialUiPalette.STATUS_DANGER, MycelialUiPalette.ACCENT_CYAN, pulse);
                };
        if (fillW > 0) {
            graphics.fill(x + 1, y + 1, x + 1 + fillW, y + barH - 1, fillColor);
        }
        Component tierLabel = MycelialText.progressionTier(tier);
        String prefix = this.previewActOverride >= 0 ? "[Vista] " : "";
        String statText = prefix + tierLabel.getString() + " (" + Math.round(threatLevel) + "%)";
        drawScaledText(graphics, Component.literal(statText), x, y + 5, width, MycelialUiPalette.TEXT_MUTED, false);
    }

    public static boolean shouldMaskSpoilerPage(
            boolean isSpoilerPage,
            boolean showSpoilers,
            boolean adminMode,
            @Nullable String entryUnlockGate,
            boolean entryUnlocked) {
        if (!isSpoilerPage || showSpoilers) {
            return false;
        }
        return !(!adminMode && entryUnlocked && "secret_spoiler".equals(entryUnlockGate));
    }

    /**
     * Parses inline {@code **bold**} and {@code `code`} markers into styled Minecraft Components.
     */
    public static Component parseMarkdownComponent(@Nullable String raw) {
        return CodexMarkdownFormatter.parseMarkdownComponent(raw);
    }

    public static int parseAccentColor(@Nullable String hex, int fallback) {
        return CodexMarkdownFormatter.parseAccentColor(hex, fallback);
    }

    private void drawScaledText(
            GuiGraphics graphics, Component text, int x, int y, int maxWidth, int color, boolean shadow) {
        MycelialScreenDrawing.drawScaledText(graphics, this.font, text, x, y, maxWidth, color, shadow, 0.62F, 8, 3.5F);
    }

    private void drawClippedOrScaledText(
            GuiGraphics graphics, Component text, int x, int y, int maxWidth, int color, boolean shadow) {
        int w = this.font.width(text);
        if (w <= maxWidth) {
            graphics.drawString(this.font, text, x, y, color, shadow);
        } else if (w <= maxWidth * 1.32F) {
            drawScaledText(graphics, text, x, y, maxWidth, color, shadow);
        } else {
            String raw = text.getString();
            String clipped = this.font.plainSubstrByWidth(raw, Math.max(8, maxWidth - 6)) + "..";
            graphics.drawString(this.font, clipped, x, y, color, shadow);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
