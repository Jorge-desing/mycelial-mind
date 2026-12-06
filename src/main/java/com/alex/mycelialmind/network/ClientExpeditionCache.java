package com.alex.mycelialmind.network;

import java.util.List;
import net.minecraft.core.BlockPos;

/** Client snapshot of the shared post-Matriarch expedition state. */
public final class ClientExpeditionCache {
    private static final PostMatriarchExpeditionSyncPayload EMPTY = PostMatriarchExpeditionSyncPayload.empty(false);

    private static PostMatriarchExpeditionSyncPayload state = EMPTY;
    private static EnclaveDirectoryPayload directory = new EnclaveDirectoryPayload(0, 0, List.of(), null);

    private ClientExpeditionCache() {}

    public static void clear() {
        state = EMPTY;
        directory = new EnclaveDirectoryPayload(0, 0, List.of(), null);
    }

    public static void update(PostMatriarchExpeditionSyncPayload payload) {
        state = payload != null ? payload : EMPTY;
    }

    public static boolean isUnlocked() {
        return state.unlocked();
    }

    public static boolean hasActiveExpedition() {
        return state.active();
    }

    public static BlockPos getActivePos() {
        return state.active() ? BlockPos.of(state.activePos()) : null;
    }

    public static int getOutcomeId() {
        return state.outcomeId();
    }

    public static int getPalette() {
        return state.palette();
    }

    public static int getProgress() {
        return state.progress();
    }

    public static int getLinkedFlora() {
        return state.linkedFlora();
    }

    public static int getSiteStress() {
        return state.siteStress();
    }

    public static int getSiteFlags() {
        return state.siteFlags();
    }

    public static BlockPos getDefensePylon() {
        return state.defensePylon();
    }

    public static boolean isPulseInProgress() {
        return state.pulseInProgress();
    }

    public static int getAttackersRemaining() {
        return state.attackersRemaining();
    }

    public static List<PostMatriarchExpeditionSyncPayload.Marker> getEnclaves() {
        return state.enclaves();
    }

    public static int getSynapseSamples() {
        return state.synapseSamples();
    }

    public static int getCounterMeasureId() {
        return state.counterMeasureId();
    }

    public static boolean isTriadActive() {
        return state.triadActive();
    }

    public static int getDirectiveId() {
        return state.directiveId();
    }

    public static boolean isDirectiveFailed() {
        return state.directiveFailed();
    }

    public static int getDirectiveRemainingSeconds() {
        return state.directiveRemainingSeconds();
    }

    public static int getCorridorCount() {
        return state.corridorCount();
    }

    public static boolean isSiegeActive() {
        return state.siegeActive();
    }

    public static BlockPos getSiegePos() {
        return state.siegePos();
    }

    public static int getSiegeAttackersRemaining() {
        return state.siegeAttackersRemaining();
    }

    public static int getDimensionHazardId() {
        return state.dimensionHazardId();
    }

    public static int getAnchoredDimensionMask() {
        return state.anchoredDimensionMask();
    }

    public static int getAnchoredDimensionCount() {
        return com.alex.mycelialmind.hive.PostMatriarchExpeditionRules.countAnchoredDimensions(
                state.anchoredDimensionMask());
    }

    public static void updateDirectory(EnclaveDirectoryPayload page) {
        directory = page;
    }

    public static EnclaveDirectoryPayload getDirectory() {
        return directory;
    }
}
