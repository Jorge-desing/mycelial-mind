package com.alex.mycelialmind.data;

import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;

/**
 * Pure fog-of-war visibility and active "Next Step" frontier resolution for the Mycelial Codex.
 * Keeps client/server boundaries clean so JUnit 5 can test progression rules headlessly.
 */
public final class CodexProgressionGuide {

    public enum EntryVisibility {
        UNLOCKED,
        FRONTIER_LOCKED,
        HIDDEN
    }

    public record FrontierTarget(
            int chapterIndex, int entryIndex, CodexBookData.Chapter chapter, CodexBookData.Entry entry) {}

    private CodexProgressionGuide() {}

    /**
     * Resolves whether an entry is unlocked, visible as a veiled immediate frontier ({@code [???]}),
     * or completely hidden behind an unrevealed parent in its chapter graph.
     */
    public static EntryVisibility resolveEntryVisibility(
            CodexBookData.Chapter chapter, CodexBookData.Entry entry, Predicate<String> gateCheck, boolean revealAll) {
        if (revealAll || gateCheck.test(entry.unlockGate())) {
            return EntryVisibility.UNLOCKED;
        }
        if (entry.parents().isEmpty()) {
            return EntryVisibility.FRONTIER_LOCKED;
        }
        for (String parentId : entry.parents()) {
            for (CodexBookData.Entry candidate : chapter.entries()) {
                if (candidate.id().equals(parentId) && gateCheck.test(candidate.unlockGate())) {
                    return EntryVisibility.FRONTIER_LOCKED;
                }
            }
        }
        return EntryVisibility.HIDDEN;
    }

    /**
     * Determines whether a chapter tab is visible to the player.
     * Technical/admin chapters require {@code canSeeAdmin}; future chapters remain veiled
     * until either they have an unlocked entry or the preceding player chapter has at least one unlocked entry.
     */
    public static boolean isChapterVisible(
            List<CodexBookData.Chapter> chapters, int chapterIndex, Predicate<String> gateCheck, boolean canSeeAdmin) {
        if (chapters == null || chapterIndex < 0 || chapterIndex >= chapters.size()) {
            return false;
        }
        CodexBookData.Chapter ch = chapters.get(chapterIndex);
        if ("admin".equals(ch.unlockGate())) {
            return canSeeAdmin;
        }
        if (canSeeAdmin || chapterIndex == 0) {
            return true;
        }
        if (hasAnyUnlockedEntry(ch, gateCheck)) {
            return true;
        }
        for (int prevIdx = chapterIndex - 1; prevIdx >= 0; prevIdx--) {
            CodexBookData.Chapter prev = chapters.get(prevIdx);
            if (!"admin".equals(prev.unlockGate())) {
                return hasAnyUnlockedEntry(prev, gateCheck);
            }
        }
        return false;
    }

    private static boolean hasAnyUnlockedEntry(CodexBookData.Chapter chapter, Predicate<String> gateCheck) {
        for (CodexBookData.Entry entry : chapter.entries()) {
            if (gateCheck.test(entry.unlockGate())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Finds the next immediate frontier entry across visible non-admin chapters for the active guide bar.
     */
    @Nullable
    public static FrontierTarget findNextFrontier(
            @Nullable CodexBookData book, Predicate<String> gateCheck, boolean canSeeAdmin) {
        if (book == null || book.chapters().isEmpty()) {
            return null;
        }
        List<CodexBookData.Chapter> chapters = book.chapters();
        for (int ci = 0; ci < chapters.size(); ci++) {
            CodexBookData.Chapter ch = chapters.get(ci);
            if ("admin".equals(ch.unlockGate()) || !isChapterVisible(chapters, ci, gateCheck, canSeeAdmin)) {
                continue;
            }
            List<CodexBookData.Entry> entries = ch.entries();
            for (int ei = 0; ei < entries.size(); ei++) {
                CodexBookData.Entry entry = entries.get(ei);
                if (resolveEntryVisibility(ch, entry, gateCheck, false) == EntryVisibility.FRONTIER_LOCKED) {
                    return new FrontierTarget(ci, ei, ch, entry);
                }
            }
        }
        return null;
    }

    /**
     * Steps from {@code currentIndex} in direction {@code Integer.signum(delta)} and returns the first
     * non-{@code HIDDEN} entry index in {@code chapter}, or {@code currentIndex} if none exists.
     */
    public static int stepVisibleEntryIndex(
            @Nullable CodexBookData.Chapter chapter,
            int currentIndex,
            int delta,
            Predicate<String> gateCheck,
            boolean revealAll) {
        if (chapter == null || chapter.entries().isEmpty() || delta == 0) {
            return currentIndex;
        }
        int dir = Integer.signum(delta);
        List<CodexBookData.Entry> entries = chapter.entries();
        for (int idx = currentIndex + dir; idx >= 0 && idx < entries.size(); idx += dir) {
            if (resolveEntryVisibility(chapter, entries.get(idx), gateCheck, revealAll) != EntryVisibility.HIDDEN) {
                return idx;
            }
        }
        return currentIndex;
    }
}
