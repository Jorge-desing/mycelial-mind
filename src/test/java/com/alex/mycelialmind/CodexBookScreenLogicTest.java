package com.alex.mycelialmind;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.alex.mycelialmind.client.screen.CodexSynapticGraphView;
import com.alex.mycelialmind.client.screen.MycelialCodexBookScreen;
import com.alex.mycelialmind.client.screen.MycelialUiPalette;
import com.alex.mycelialmind.config.MycelialClientConfig;
import com.alex.mycelialmind.data.CodexBookData;
import com.alex.mycelialmind.data.CodexProgressionGuide;
import com.alex.mycelialmind.hive.HiveProgressionTier;
import com.alex.mycelialmind.hive.ProgressionGoalEngine;
import com.alex.mycelialmind.item.MycelialCodexItem;
import com.alex.mycelialmind.test.MycelialGameTestRegistry;
import com.google.gson.JsonParser;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class CodexBookScreenLogicTest {

    @Test
    void parseMarkdownComponentStripsMarkersAndAppliesStyles() {
        Component parsed = MycelialCodexBookScreen.parseMarkdownComponent(
                "Activa **Visión Sináptica** con `/mycelial status` — prueba • ok");
        assertEquals("Activa Visión Sináptica con /mycelial status - prueba * ok", parsed.getString());
        boolean sawBold =
                parsed.getSiblings().stream().anyMatch(c -> c.getStyle().isBold());
        boolean sawCode = parsed.getSiblings().stream()
                .anyMatch(c -> c.getStyle().getColor() != null
                        && c.getStyle().getColor().getValue() == 0x72EFDD);
        assertTrue(sawBold, "Expected bold sibling for **...**");
        assertTrue(sawCode, "Expected cyan code sibling for `...`");
    }

    @Test
    void parseMarkdownComponentHandlesEmptyNullAndUnclosedMarkers() {
        assertEquals("", MycelialCodexBookScreen.parseMarkdownComponent(null).getString());
        assertEquals("", MycelialCodexBookScreen.parseMarkdownComponent("").getString());
        assertEquals(
                "Sin cerrar **texto y `codigo",
                MycelialCodexBookScreen.parseMarkdownComponent("Sin cerrar **texto y `codigo")
                        .getString());
    }

    @Test
    void parseAccentColorParsesHexAndFallsBackSafely() {
        assertEquals(0xFF9B4DFF, MycelialCodexBookScreen.parseAccentColor("#9B4DFF", 0xFF000000));
        assertEquals(0xFF06D6A0, MycelialCodexBookScreen.parseAccentColor("06D6A0", 0xFF000000));
        assertEquals(0xFF123456, MycelialCodexBookScreen.parseAccentColor("not-a-color", 0xFF123456));
        assertEquals(0xFF123456, MycelialCodexBookScreen.parseAccentColor(null, 0xFF123456));

        assertTrue(
                MycelialUiPalette.contrastRatio(MycelialUiPalette.TEXT_PRIMARY, MycelialUiPalette.SURFACE_BASE) >= 4.5);
        assertTrue(MycelialUiPalette.contrastRatio(MycelialUiPalette.TEXT_SECONDARY, MycelialUiPalette.SURFACE_BASE)
                >= 4.5);
        assertTrue(MycelialUiPalette.contrastRatio(MycelialUiPalette.TEXT_MUTED, MycelialUiPalette.SURFACE_ELEVATED)
                >= 4.5);
        assertTrue(
                MycelialUiPalette.contrastRatio(MycelialUiPalette.ACCENT_CYAN, MycelialUiPalette.SURFACE_BASE) >= 4.5);
        assertTrue(
                MycelialUiPalette.contrastRatio(MycelialUiPalette.ACCENT_CORAL, MycelialUiPalette.SURFACE_BASE) >= 4.5);
        assertTrue(MycelialUiPalette.contrastRatio(MycelialUiPalette.ACCENT_CORAL, MycelialUiPalette.SURFACE_ELEVATED)
                >= 4.5);
        assertTrue(MycelialUiPalette.contrastRatio(MycelialUiPalette.ACCENT_CORAL, MycelialUiPalette.SURFACE_ACTIVE)
                >= 4.5);
        assertTrue(MycelialUiPalette.contrastRatio(MycelialUiPalette.STATUS_SUCCESS, MycelialUiPalette.SURFACE_BASE)
                >= 4.5);
        assertTrue(MycelialUiPalette.contrastRatio(MycelialUiPalette.STATUS_WARNING, MycelialUiPalette.SURFACE_BASE)
                >= 4.5);
        assertTrue(MycelialUiPalette.contrastRatio(MycelialUiPalette.STATUS_DANGER, MycelialUiPalette.SURFACE_BASE)
                >= 4.5);
        assertTrue(MycelialUiPalette.contrastRatio(MycelialUiPalette.BORDER_SUBTLE, MycelialUiPalette.SURFACE_BASE)
                >= 3.0);
        assertTrue(MycelialUiPalette.contrastRatio(MycelialUiPalette.BORDER_FOCUS, MycelialUiPalette.SURFACE_ELEVATED)
                >= 3.0);
        assertTrue(MycelialUiPalette.contrastRatio(MycelialUiPalette.ACCENT_VIOLET, MycelialUiPalette.SURFACE_BASE)
                >= 4.5);
        assertTrue(MycelialUiPalette.contrastRatio(MycelialUiPalette.ACCENT_VIOLET, MycelialUiPalette.SURFACE_ELEVATED)
                >= 4.5);
        assertTrue(MycelialUiPalette.contrastRatio(MycelialUiPalette.ACCENT_VIOLET, MycelialUiPalette.SURFACE_ACTIVE)
                >= 4.5);
        assertTrue(
                MycelialUiPalette.contrastRatio(MycelialUiPalette.ACCENT_VIOLET, MycelialUiPalette.SURFACE_GRAPH_NODE)
                        >= 4.5);
        assertFalse(MycelialClientConfig.isReducedUiMotion());
    }

    @Test
    void computeHeartbeatIntensityIsBoundedAndScalesWithThreat() {
        float lowMin = MycelialCodexBookScreen.computeHeartbeatIntensity(0.0F, 0L);
        float highFloor = 1.0F;
        float lowPeak = 0.0F;
        for (long t = 0; t <= 4000; t += 100) {
            float vLow = MycelialCodexBookScreen.computeHeartbeatIntensity(0.0F, t);
            float vHigh = MycelialCodexBookScreen.computeHeartbeatIntensity(100.0F, t);
            assertTrue(vLow >= 0.0F && vLow <= 1.0F);
            assertTrue(vHigh >= 0.0F && vHigh <= 1.0F);
            lowPeak = Math.max(lowPeak, vLow);
            highFloor = Math.min(highFloor, vHigh);
        }
        assertTrue(lowPeak <= 0.36F);
        assertTrue(highFloor >= 0.14F);
        assertTrue(lowMin >= 0.0F);
    }

    @Test
    void atlasForTierAndPreviewCyclingCoverAllFourEvolutionStages() {
        assertEquals(
                "mycelialmind:textures/gui/codex_book.png",
                MycelialCodexBookScreen.atlasForTier(HiveProgressionTier.DORMANT)
                        .toString());
        assertEquals(
                "mycelialmind:textures/gui/codex_book_awakened.png",
                MycelialCodexBookScreen.atlasForTier(HiveProgressionTier.AWAKENED)
                        .toString());
        assertEquals(
                "mycelialmind:textures/gui/codex_book_adaptive.png",
                MycelialCodexBookScreen.atlasForTier(HiveProgressionTier.ADAPTIVE)
                        .toString());
        assertEquals(
                "mycelialmind:textures/gui/codex_book_overmind.png",
                MycelialCodexBookScreen.atlasForTier(HiveProgressionTier.OVERMIND)
                        .toString());
        assertEquals(
                "mycelialmind:textures/gui/codex_book.png",
                MycelialCodexBookScreen.atlasForTier(null).toString());

        // Unlocked up to Act II (effectiveLevel=1), allowAllActs=false
        assertEquals(0, MycelialCodexBookScreen.cyclePreviewActTier(-1, 1, false));
        assertEquals(1, MycelialCodexBookScreen.cyclePreviewActTier(0, 1, false));
        assertEquals(-1, MycelialCodexBookScreen.cyclePreviewActTier(1, 1, false));

        // Spoilers/Creative mode allows cycling all 4 Acts (0..3) and returning to Auto (-1)
        int state = MycelialCodexBookScreen.cyclePreviewActTier(-1, 0, true);
        assertEquals(1, state);
        assertEquals(2, MycelialCodexBookScreen.cyclePreviewActTier(1, 0, true));
        assertEquals(3, MycelialCodexBookScreen.cyclePreviewActTier(2, 0, true));
        assertEquals(-1, MycelialCodexBookScreen.cyclePreviewActTier(3, 0, true));
    }

    @Test
    void codexBookDataFromJsonParsesDualRecipesEntityScaleAndCalloutAccent() {
        String json =
                """
                {
                  "book_id": "mycelialmind:mycelial_codex",
                  "title_key": "book.title",
                  "subtitle_key": "book.sub",
                  "tooltip_key": "book.tip",
                  "chapters": [
                    {
                      "id": "ch1",
                      "number": 1,
                      "title_key": "ch1.title",
                      "subtitle_key": "ch1.sub",
                      "icon_item": "mycelialmind:bio_scanner",
                      "unlock_gate": "always",
                      "entries": [
                        {
                          "id": "e1",
                          "order": 1,
                          "title_key": "e1.title",
                          "subtitle_key": "e1.sub",
                          "icon_item": "mycelialmind:mycelial_codex",
                          "unlock_gate": "act_2",
                          "x": 4,
                          "y": 2,
                          "parents": ["ch1/root_entry"],
                          "pages": [
                            {
                              "page_number": 1,
                              "id": "p1",
                              "type": "recipe",
                              "title_key": "p1.title",
                              "text_key": "p1.text",
                              "is_spoiler": false,
                              "recipe_id": "mycelialmind:bio_scanner",
                              "recipe_id_2": "mycelialmind:mycelial_codex",
                              "title2_key": "p1.title2"
                            },
                            {
                              "page_number": 2,
                              "id": "p2",
                              "type": "entity",
                              "title_key": "p2.title",
                              "text_key": "p2.text",
                              "is_spoiler": true,
                              "entity_id": "mycelialmind:sporeling",
                              "entity_name_key": "entity.mycelialmind.sporeling",
                              "entity_scale": 1.15,
                              "accent_color": "#06D6A0"
                            }
                          ]
                        }
                      ]
                    }
                  ]
                }
                """;
        CodexBookData data = CodexBookData.fromJson(JsonParser.parseString(json).getAsJsonObject());
        assertEquals(1, data.chapters().size());
        CodexBookData.Entry entry = data.chapters().get(0).entries().get(0);
        assertEquals("act_2", entry.unlockGate());
        assertEquals(4, entry.x());
        assertEquals(2, entry.y());
        assertEquals(List.of("root_entry"), entry.parents());
        assertEquals(2, entry.pages().size());

        CodexBookData.Page p1 = entry.pages().get(0);
        assertFalse(p1.isSpoiler());
        assertEquals("mycelialmind:bio_scanner", p1.recipeId());
        assertEquals("mycelialmind:mycelial_codex", p1.recipeId2());
        assertEquals("p1.title2", p1.title2Key());

        CodexBookData.Page p2 = entry.pages().get(1);
        assertTrue(p2.isSpoiler());
        assertNotNull(p2.entityId());
        assertEquals("entity.mycelialmind.sporeling", p2.entityNameKey());
        assertEquals(1.15F, p2.entityScale(), 0.001F);
        assertEquals("#06D6A0", p2.accentColor());
    }

    @Test
    void synapticGraphLayoutMapsDistinctCoordinatesInsideBounds() {
        List<CodexBookData.Entry> entries = List.of(
                new CodexBookData.Entry(
                        "n1", 1, "t1", "s1", "mycelialmind:bio_scanner", "always", 0, 0, List.of(), List.of()),
                new CodexBookData.Entry(
                        "n2", 2, "t2", "s2", "mycelialmind:mycelial_codex", "act_2", 3, 1, List.of("n1"), List.of()),
                new CodexBookData.Entry(
                        "n3",
                        3,
                        "t3",
                        "s3",
                        "mycelialmind:spore_lantern",
                        "post_matriarch",
                        6,
                        3,
                        List.of("n2"),
                        List.of()));
        CodexBookData.Chapter ch = new CodexBookData.Chapter(
                "archivo_engramas", 9, "ch.name", "ch.desc", "mycelialmind:mycelial_codex", "always", entries);
        List<CodexSynapticGraphView.GraphNode> nodes = CodexSynapticGraphView.computeNodeLayout(
                ch, 100, 50, 320, 160, e -> !"post_matriarch".equals(e.unlockGate()), (cid, eid) -> "n2".equals(eid));
        assertEquals(3, nodes.size());
        Set<Long> positions = new HashSet<>();
        for (CodexSynapticGraphView.GraphNode node : nodes) {
            assertTrue(node.x() >= 100 && node.x() + node.size() <= 420, "Node X out of bounds");
            assertTrue(node.y() >= 68 && node.y() + node.size() <= 210, "Node Y out of archive-padded bounds");
            assertTrue(positions.add((((long) node.x()) << 32) | (node.y() & 0xFFFFFFFFL)), "Duplicate pixel position");
        }
        assertTrue(nodes.get(0).unlocked());
        assertFalse(nodes.get(0).unread());
        assertTrue(nodes.get(1).unlocked());
        assertTrue(nodes.get(1).unread());
        assertFalse(nodes.get(2).unlocked());
    }

    @Test
    void entryFilterMatchesAllUnlockedRecipesAndEntities() {
        CodexBookData.Page recipePage = new CodexBookData.Page(
                1,
                "rp",
                "recipe",
                "t",
                "txt",
                false,
                null,
                "mycelialmind:bio_scanner",
                null,
                null,
                null,
                null,
                1.0F,
                null);
        CodexBookData.Page entityPage = new CodexBookData.Page(
                1,
                "ep",
                "entity",
                "t",
                "txt",
                false,
                null,
                null,
                null,
                null,
                "mycelialmind:sporeling",
                null,
                1.0F,
                null);
        CodexBookData.Entry hybridEntry = new CodexBookData.Entry(
                "hybrid",
                1,
                "t",
                "s",
                "mycelialmind:bio_scanner",
                "act_2",
                0,
                0,
                List.of(),
                List.of(recipePage, entityPage));
        CodexBookData.Entry lockedRecipe = new CodexBookData.Entry(
                "locked",
                2,
                "t",
                "s",
                "mycelialmind:bio_scanner",
                "post_matriarch",
                1,
                0,
                List.of(),
                List.of(recipePage));

        assertTrue(MycelialCodexBookScreen.matchesFilter(hybridEntry, MycelialCodexBookScreen.EntryFilter.ALL, true));
        assertTrue(
                MycelialCodexBookScreen.matchesFilter(hybridEntry, MycelialCodexBookScreen.EntryFilter.UNLOCKED, true));
        assertFalse(MycelialCodexBookScreen.matchesFilter(
                lockedRecipe, MycelialCodexBookScreen.EntryFilter.UNLOCKED, false));
        assertTrue(MycelialCodexBookScreen.matchesFilter(
                lockedRecipe, MycelialCodexBookScreen.EntryFilter.RECIPES, false));
        assertFalse(MycelialCodexBookScreen.matchesFilter(
                lockedRecipe, MycelialCodexBookScreen.EntryFilter.ENTITIES, false));
        assertTrue(
                MycelialCodexBookScreen.matchesFilter(hybridEntry, MycelialCodexBookScreen.EntryFilter.ENTITIES, true));
    }

    @Test
    void codexAccessoryAccessRequiresBookInSurvival() {
        // Bio-Scanner present -> opens scanner UI (which gates the Codex book button internally)
        assertEquals(
                MycelialCodexItem.CodexKeyAction.OPEN_SCANNER,
                MycelialCodexItem.resolveCodexKeyAction(false, true, false, false));
        assertEquals(
                MycelialCodexItem.CodexKeyAction.OPEN_SCANNER,
                MycelialCodexItem.resolveCodexKeyAction(false, true, true, true));

        // Non-scanner accessory (Crown/Seal) WITHOUT Codex book in Survival -> blocked with REQUIRE_BOOK
        assertEquals(
                MycelialCodexItem.CodexKeyAction.REQUIRE_BOOK,
                MycelialCodexItem.resolveCodexKeyAction(false, false, true, false));

        // Accessory or direct book WITH Codex book in Survival -> opens Codex book
        assertEquals(
                MycelialCodexItem.CodexKeyAction.OPEN_BOOK,
                MycelialCodexItem.resolveCodexKeyAction(false, false, true, true));
        assertEquals(
                MycelialCodexItem.CodexKeyAction.OPEN_BOOK,
                MycelialCodexItem.resolveCodexKeyAction(false, false, false, true));

        // Creative mode bypasses physical book requirement
        assertEquals(
                MycelialCodexItem.CodexKeyAction.OPEN_BOOK,
                MycelialCodexItem.resolveCodexKeyAction(true, false, false, false));

        // Nothing equipped or carried -> prompts for Bio-Scanner
        assertEquals(
                MycelialCodexItem.CodexKeyAction.REQUIRE_SCANNER,
                MycelialCodexItem.resolveCodexKeyAction(false, false, false, false));
    }

    @Test
    void granularCodexGatesRequireMatchingProgressAndFailClosed() {
        var fresh = new ProgressionGoalEngine.CodexProgressState(1, false, false, false, 0, false, 0, 0, 0, 0, 0, 0);
        assertTrue(ProgressionGoalEngine.isCodexGateUnlocked("always", fresh));
        assertFalse(ProgressionGoalEngine.isCodexGateUnlocked("milestone:bio_scanner", fresh));
        assertFalse(ProgressionGoalEngine.isCodexGateUnlocked("research:spore_found", fresh));
        assertFalse(ProgressionGoalEngine.isCodexGateUnlocked("species_count:2", fresh));
        assertFalse(ProgressionGoalEngine.isCodexGateUnlocked("trait_count:1", fresh));
        assertFalse(ProgressionGoalEngine.isCodexGateUnlocked("strain_count:1", fresh));
        assertFalse(ProgressionGoalEngine.isCodexGateUnlocked("secret_hint", fresh));
        assertFalse(ProgressionGoalEngine.isCodexGateUnlocked("secret_spoiler", fresh));
        assertFalse(ProgressionGoalEngine.isCodexGateUnlocked("admin", fresh));
        assertFalse(ProgressionGoalEngine.isCodexGateUnlocked("nonexistent_gate", fresh));

        var progressed = new ProgressionGoalEngine.CodexProgressState(
                2,
                false,
                false,
                false,
                0,
                false,
                0b11,
                0b1,
                0b1,
                0b1,
                1 << ProgressionGoalEngine.MILESTONE_BIO_SCANNER,
                ProgressionGoalEngine.RESEARCH_BIT_SPORE_FOUND);
        assertTrue(ProgressionGoalEngine.isCodexGateUnlocked("milestone:bio_scanner", progressed));
        assertTrue(ProgressionGoalEngine.isCodexGateUnlocked("research:spore_found", progressed));
        assertTrue(ProgressionGoalEngine.isCodexGateUnlocked("species_count:2", progressed));
        assertFalse(ProgressionGoalEngine.isCodexGateUnlocked("species_count:3", progressed));
        assertTrue(ProgressionGoalEngine.isCodexGateUnlocked("trait_count:1", progressed));
        assertTrue(ProgressionGoalEngine.isCodexGateUnlocked("strain_count:1", progressed));
        assertTrue(ProgressionGoalEngine.isCodexGateUnlocked("secret_hint", progressed));
        assertTrue(ProgressionGoalEngine.isCodexGateUnlocked("secret_spoiler", progressed));
        assertFalse(ProgressionGoalEngine.isCodexGateUnlocked("admin", progressed));

        var creative = new ProgressionGoalEngine.CodexProgressState(1, false, false, true, 0, false, 0, 0, 0, 0, 0, 0);
        assertTrue(ProgressionGoalEngine.isCodexGateUnlocked("admin", creative));
        assertTrue(ProgressionGoalEngine.isCodexGateUnlocked("post_matriarch", creative));
    }

    @Test
    void fogOfWarVisibilityChapterHidingAndNextFrontierWorkCorrectly() {
        CodexBookData.Entry root = new CodexBookData.Entry(
                "root", 1, "t1", "s1", "mycelialmind:bio_scanner", "always", 0, 0, List.of(), List.of());
        CodexBookData.Entry mid = new CodexBookData.Entry(
                "mid",
                2,
                "t2",
                "s2",
                "mycelialmind:bio_scanner",
                "milestone:bio_scanner",
                2,
                0,
                List.of("root"),
                List.of());
        CodexBookData.Entry leaf = new CodexBookData.Entry(
                "leaf", 3, "t3", "s3", "mycelialmind:bio_scanner", "act_2", 4, 0, List.of("mid"), List.of());
        CodexBookData.Chapter ch1 = new CodexBookData.Chapter(
                "primer_brote", 1, "ch1", "d1", "mycelialmind:bio_scanner", "always", List.of(root, mid, leaf));
        CodexBookData.Chapter ch2 = new CodexBookData.Chapter(
                "bestiario", 2, "ch2", "d2", "mycelialmind:bio_scanner", "milestone:bio_scanner", List.of(mid));
        CodexBookData.Chapter ch3 = new CodexBookData.Chapter(
                "endgame_colonia", 3, "ch3", "d3", "mycelialmind:sovereign_nexus", "post_matriarch", List.of(leaf));
        CodexBookData.Chapter adminCh = new CodexBookData.Chapter(
                "apendice_tecnico", 4, "ch4", "d4", "mycelialmind:bio_scanner", "admin", List.of(root));
        CodexBookData book = new CodexBookData(
                "mycelialmind:mycelial_codex", "title", "sub", "tip", List.of(ch1, ch2, ch3, adminCh));

        var fresh = new ProgressionGoalEngine.CodexProgressState(1, false, false, false, 0, false, 0, 0, 0, 0, 0, 0);
        java.util.function.Predicate<String> gateCheck = g -> ProgressionGoalEngine.isCodexGateUnlocked(g, fresh);

        assertEquals(
                CodexProgressionGuide.EntryVisibility.UNLOCKED,
                CodexProgressionGuide.resolveEntryVisibility(ch1, root, gateCheck, false));
        assertEquals(
                CodexProgressionGuide.EntryVisibility.FRONTIER_LOCKED,
                CodexProgressionGuide.resolveEntryVisibility(ch1, mid, gateCheck, false));
        assertEquals(
                CodexProgressionGuide.EntryVisibility.HIDDEN,
                CodexProgressionGuide.resolveEntryVisibility(ch1, leaf, gateCheck, false));

        List<CodexSynapticGraphView.GraphNode> visibleNodes = CodexSynapticGraphView.computeNodeLayout(
                ch1, 0, 0, 300, 140, e -> gateCheck.test(e.unlockGate()), (c, e) -> false, false);
        assertEquals(2, visibleNodes.size());
        assertEquals(
                CodexProgressionGuide.EntryVisibility.FRONTIER_LOCKED,
                visibleNodes.get(1).visibility());

        assertTrue(CodexProgressionGuide.isChapterVisible(book.chapters(), 0, gateCheck, false));
        assertTrue(CodexProgressionGuide.isChapterVisible(book.chapters(), 1, gateCheck, false));
        assertFalse(CodexProgressionGuide.isChapterVisible(book.chapters(), 2, gateCheck, false));
        assertFalse(CodexProgressionGuide.isChapterVisible(book.chapters(), 3, gateCheck, false));
        assertTrue(CodexProgressionGuide.isChapterVisible(book.chapters(), 3, gateCheck, true));

        CodexProgressionGuide.FrontierTarget frontier = CodexProgressionGuide.findNextFrontier(book, gateCheck, false);
        assertNotNull(frontier);
        assertEquals("mid", frontier.entry().id());

        var full = new ProgressionGoalEngine.CodexProgressState(
                4, true, false, false, 0, true, 0, 0, 0, 0, 1 << ProgressionGoalEngine.MILESTONE_BIO_SCANNER, 0);
        assertNull(CodexProgressionGuide.findNextFrontier(
                book, g -> ProgressionGoalEngine.isCodexGateUnlocked(g, full), false));
    }

    @Test
    void unlockedEntryMakesLockedChapterVisibleAndArrowStepSkipsHiddenEntries() {
        CodexBookData.Entry root = new CodexBookData.Entry(
                "root", 1, "t1", "s1", "mycelialmind:bio_scanner", "always", 0, 0, List.of(), List.of());
        CodexBookData.Entry lockedMid = new CodexBookData.Entry(
                "locked_mid", 2, "t2", "s2", "mycelialmind:bio_scanner", "act_2", 2, 0, List.of(), List.of());
        CodexBookData.Entry hiddenLeaf = new CodexBookData.Entry(
                "hidden_leaf",
                3,
                "t3",
                "s3",
                "mycelialmind:bio_scanner",
                "act_3",
                4,
                0,
                List.of("locked_mid"),
                List.of());
        CodexBookData.Entry benchUnlocked = new CodexBookData.Entry(
                "bench",
                4,
                "t4",
                "s4",
                "mycelialmind:synaptic_research_bench",
                "milestone:synaptic_bench",
                6,
                0,
                List.of(),
                List.of());
        CodexBookData.Chapter ch1 = new CodexBookData.Chapter(
                "primer_brote", 1, "ch1", "d1", "mycelialmind:bio_scanner", "always", List.of(root));
        CodexBookData.Chapter lockedChWithUnlockedEntry = new CodexBookData.Chapter(
                "red_biotecnologia",
                4,
                "ch4",
                "d4",
                "mycelialmind:synaptic_research_bench",
                "act_2",
                List.of(lockedMid, hiddenLeaf, benchUnlocked));

        var act1WithBench = new ProgressionGoalEngine.CodexProgressState(
                1, false, false, false, 0, false, 0, 0, 0, 0, 1 << ProgressionGoalEngine.MILESTONE_SYNAPTIC_BENCH, 0);
        java.util.function.Predicate<String> gateCheck =
                g -> ProgressionGoalEngine.isCodexGateUnlocked(g, act1WithBench);

        assertTrue(
                CodexProgressionGuide.isChapterVisible(List.of(ch1, lockedChWithUnlockedEntry), 1, gateCheck, false));

        // Stepping down from index 0 (lockedMid, FRONTIER_LOCKED) skips index 1 (hiddenLeaf, HIDDEN) -> index 2
        assertEquals(2, CodexProgressionGuide.stepVisibleEntryIndex(lockedChWithUnlockedEntry, 0, 1, gateCheck, false));
        // Stepping up from index 2 skips index 1 (HIDDEN) -> index 0
        assertEquals(
                0, CodexProgressionGuide.stepVisibleEntryIndex(lockedChWithUnlockedEntry, 2, -1, gateCheck, false));
        // Boundary stays at 2
        assertEquals(2, CodexProgressionGuide.stepVisibleEntryIndex(lockedChWithUnlockedEntry, 2, 1, gateCheck, false));
        // Admin/Creative revealAll traverses every entry including index 1
        assertEquals(1, CodexProgressionGuide.stepVisibleEntryIndex(lockedChWithUnlockedEntry, 0, 1, gateCheck, true));
    }

    @Test
    void survivalUnlockedSecretSpoilerIsNotMaskedWhileAdminToggleControlsPreview() {
        assertFalse(MycelialCodexBookScreen.shouldMaskSpoilerPage(false, false, false, "always", true));
        assertFalse(MycelialCodexBookScreen.shouldMaskSpoilerPage(true, false, false, "secret_spoiler", true));
        assertTrue(MycelialCodexBookScreen.shouldMaskSpoilerPage(true, false, false, "secret_spoiler", false));
        assertTrue(MycelialCodexBookScreen.shouldMaskSpoilerPage(true, false, true, "secret_spoiler", true));
        assertFalse(MycelialCodexBookScreen.shouldMaskSpoilerPage(true, true, true, "secret_spoiler", true));
    }

    @Test
    void gameTestShardSpecPartitionsBatchesAndDefaultBatchDeterministically() {
        assertNull(MycelialGameTestRegistry.parseShardSpec(null));
        assertNull(MycelialGameTestRegistry.parseShardSpec("  "));
        int[] s0 = MycelialGameTestRegistry.parseShardSpec("0/2");
        int[] s1 = MycelialGameTestRegistry.parseShardSpec("1/2");
        assertNotNull(s0);
        assertNotNull(s1);
        assertEquals(0, s0[0]);
        assertEquals(2, s0[1]);
        assertEquals(1, s1[0]);
        assertEquals(2, s1[1]);

        for (String bad : List.of("0", "2/2", "-1/2", "0/0", "a/2")) {
            org.junit.jupiter.api.Assertions.assertThrows(
                    IllegalArgumentException.class, () -> MycelialGameTestRegistry.parseShardSpec(bad));
        }

        List<String> defaultMethods = List.of("testAlpha", "testBeta", "testGamma", "testDelta", "testEpsilon");
        for (String method : defaultMethods) {
            boolean in0 = MycelialGameTestRegistry.matchesShard("defaultBatch", method, 0, 2);
            boolean in1 = MycelialGameTestRegistry.matchesShard("defaultBatch", method, 1, 2);
            assertTrue(in0 ^ in1, "Method " + method + " must belong to exactly one shard");
        }

        for (String batch : List.of("homeostasis", "hive_mind_cognitive", "structures", "outbreak_worldgen")) {
            boolean in0 = MycelialGameTestRegistry.matchesShard(batch, "anyMethodA", 0, 2);
            boolean in0b = MycelialGameTestRegistry.matchesShard(batch, "anyMethodB", 0, 2);
            boolean in1 = MycelialGameTestRegistry.matchesShard(batch, "anyMethodA", 1, 2);
            assertEquals(in0, in0b, "Dedicated batch " + batch + " must stay intact in one shard");
            assertTrue(in0 ^ in1, "Batch " + batch + " must belong to exactly one shard");
        }
    }
}
