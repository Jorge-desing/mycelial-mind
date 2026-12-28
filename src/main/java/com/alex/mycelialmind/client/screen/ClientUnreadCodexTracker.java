package com.alex.mycelialmind.client.screen;

import com.alex.mycelialmind.client.hud.DiegeticToastManager;
import com.alex.mycelialmind.data.CodexBookData;
import com.alex.mycelialmind.data.CodexReloadListener;
import com.alex.mycelialmind.hive.ProgressionGoalEngine;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;

/**
 * Tracks Codex entries newly unlocked during the current client session
 * so the Codex index and HUD can surface clean "NEW" badges until read.
 */
public final class ClientUnreadCodexTracker {
    private static final Map<String, Set<String>> UNREAD_BY_CHAPTER = new HashMap<>();

    private ClientUnreadCodexTracker() {}

    public static synchronized void clear() {
        UNREAD_BY_CHAPTER.clear();
    }

    public static synchronized void markUnread(@Nullable String chapterId, @Nullable String entryId) {
        if (chapterId == null || chapterId.isBlank() || entryId == null || entryId.isBlank()) {
            return;
        }
        UNREAD_BY_CHAPTER.computeIfAbsent(chapterId, ignored -> new HashSet<>()).add(entryId);
    }

    public static synchronized void markRead(@Nullable String chapterId, @Nullable String entryId) {
        if (chapterId == null || entryId == null) {
            return;
        }
        Set<String> set = UNREAD_BY_CHAPTER.get(chapterId);
        if (set != null) {
            set.remove(entryId);
            if (set.isEmpty()) {
                UNREAD_BY_CHAPTER.remove(chapterId);
            }
        }
    }

    public static synchronized boolean hasUnreadInChapter(@Nullable String chapterId) {
        if (chapterId == null) {
            return false;
        }
        Set<String> set = UNREAD_BY_CHAPTER.get(chapterId);
        return set != null && !set.isEmpty();
    }

    public static synchronized boolean isEntryUnread(@Nullable String chapterId, @Nullable String entryId) {
        if (chapterId == null || entryId == null) {
            return false;
        }
        Set<String> set = UNREAD_BY_CHAPTER.get(chapterId);
        return set != null && set.contains(entryId);
    }

    public static synchronized int getTotalUnreadCount() {
        int count = 0;
        for (Set<String> set : UNREAD_BY_CHAPTER.values()) {
            count += set.size();
        }
        return count;
    }

    public static void markActEntriesUnread(int actNumber) {
        if (actNumber < 2 || actNumber > 4) {
            return;
        }
        String gate = "act_" + actNumber;
        CodexBookData book = CodexReloadListener.getBook();
        if (book == null) {
            return;
        }
        for (CodexBookData.Chapter ch : book.chapters()) {
            for (CodexBookData.Entry entry : ch.entries()) {
                if (gate.equals(entry.unlockGate())) {
                    markUnread(ch.id(), entry.id());
                }
            }
        }
    }

    /**
     * Marks any newly unlocked non-admin, non-engram Codex entries as unread and enqueues
     * a single diegetic HUD toast summarizing what was just revealed.
     */
    public static void notifyNewlyUnlockedEntries(
            ProgressionGoalEngine.CodexProgressState prev, ProgressionGoalEngine.CodexProgressState next) {
        if (prev == null || next == null || prev.equals(next)) {
            return;
        }
        CodexBookData book = CodexReloadListener.getBook();
        if (book == null) {
            return;
        }
        List<CodexBookData.Entry> unlocked = new ArrayList<>();
        for (CodexBookData.Chapter ch : book.chapters()) {
            if (!"admin".equals(ch.unlockGate())) {
                collectNewlyUnlockedInChapter(ch, prev, next, unlocked);
            }
        }
        if (unlocked.isEmpty()) {
            return;
        }
        Component firstTitle = Component.translatable(unlocked.get(0).titleKey());
        Component subtitle = unlocked.size() == 1
                ? firstTitle
                : Component.translatable(
                        "toast.mycelialmind.codex_unlocked.sub_multi", firstTitle, unlocked.size() - 1);
        DiegeticToastManager.enqueue(
                DiegeticToastManager.ToastCategory.CODEX_ENTRY,
                Component.translatable("toast.mycelialmind.codex_unlocked.title"),
                subtitle);
    }

    private static void collectNewlyUnlockedInChapter(
            CodexBookData.Chapter ch,
            ProgressionGoalEngine.CodexProgressState prev,
            ProgressionGoalEngine.CodexProgressState next,
            List<CodexBookData.Entry> unlocked) {
        for (CodexBookData.Entry entry : ch.entries()) {
            String gate = entry.unlockGate();
            if ("admin".equals(gate) || (gate != null && gate.startsWith("engram:"))) {
                continue;
            }
            if (!ProgressionGoalEngine.isCodexGateUnlocked(gate, prev)
                    && ProgressionGoalEngine.isCodexGateUnlocked(gate, next)) {
                markUnread(ch.id(), entry.id());
                unlocked.add(entry);
            }
        }
    }
}
