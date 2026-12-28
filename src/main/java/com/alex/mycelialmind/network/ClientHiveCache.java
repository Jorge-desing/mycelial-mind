package com.alex.mycelialmind.network;

import com.alex.mycelialmind.hive.AdaptationTrait;
import com.alex.mycelialmind.hive.HiveSynergy;
import com.alex.mycelialmind.hive.PlayerHabit;
import com.alex.mycelialmind.hive.StimulusType;
import com.alex.mycelialmind.hive.SynapticCommandSystem;
import com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;

/**
 * Client-side cache of the latest synchronized Hive Mind state, stimulus scores,
 * Tier 2 mutations, active synergies, zone protection, network links, nearest Node,
 * and nearby territory markers for the Bio-Scanner Codex radar.
 */
public final class ClientHiveCache {
    private static double threatLevel = 0.0;
    private static Set<AdaptationTrait> activeTraits = EnumSet.noneOf(AdaptationTrait.class);
    private static Set<AdaptationTrait> tier2Traits = EnumSet.noneOf(AdaptationTrait.class);
    private static Set<HiveSynergy> activeSynergies = EnumSet.noneOf(HiveSynergy.class);
    private static final EnumMap<StimulusType, Double> stimulusScores = new EnumMap<>(StimulusType.class);
    private static boolean inProtectedZone = false;

    @Nullable
    private static BlockPos nearestNodePos = null;

    private static int activeNetworkLinks = 0;
    private static int suppressionSecondsRemaining = 0;
    private static int totalNodes = 0;
    private static int totalPylons = 0;
    private static int pylonRadius = 24;
    private static int linkRadius = 28;
    private static BlockPos playerAnchorPos = BlockPos.ZERO;
    private static List<HiveSyncPayload.NodeMarker> nearbyNodes = List.of();
    private static List<BlockPos> nearbyPylons = List.of();
    private static int fungalTideSecondsRemaining = 0;
    private static final EnumMap<PlayerHabit, Double> habitScores = new EnumMap<>(PlayerHabit.class);
    private static int falseStimulusOrdinal = -1;
    private static int deceptionSecondsRemaining = 0;
    private static int deceptionCooldownSecondsRemaining = 0;
    private static double nearestVolatileBuffer = 0.0;
    private static int squadTacticalStatus = 0;
    private static int squadStatusSecondsRemaining = 0;
    private static double homeostasisStress = 0.0;
    private static int homeostasisStage = 0;
    private static boolean acidRainExposed = false;
    private static int smotheredPylonCount = 0;
    private static double traitActivationThreshold = 70.0;
    private static double tier2ActivationThreshold = 200.0;
    private static int homeostasisSensitization = 0;
    private static Set<BlockPos> smotheredPylons = Set.of();
    private static List<HiveSyncPayload.InflamedChunkMarker> inflamedChunks = List.of();
    private static boolean deepMyceliumBreached = false;
    private static boolean matriarchDefeated = false;
    private static int matriarchRemissionSecondsRemaining = 0;
    private static final CopyOnWriteArrayList<Runnable> UPDATE_LISTENERS = new CopyOnWriteArrayList<>();

    static {
        for (StimulusType type : StimulusType.VALUES) {
            stimulusScores.put(type, 0.0);
        }
        for (PlayerHabit habit : PlayerHabit.VALUES) {
            habitScores.put(habit, 0.0);
        }
    }

    private ClientHiveCache() {}

    public static void clear() {
        apply(HiveSyncPayload.EMPTY);
    }

    public static void apply(HiveSyncPayload payload) {
        HiveSyncPayload safe = payload != null ? payload : HiveSyncPayload.EMPTY;
        threatLevel = safe.threatLevel();
        Set<AdaptationTrait> traits = safe.decodeTraits();
        activeTraits = traits.isEmpty() ? EnumSet.noneOf(AdaptationTrait.class) : EnumSet.copyOf(traits);
        Set<AdaptationTrait> tier2 = safe.decodeTier2Traits();
        tier2Traits = tier2.isEmpty() ? EnumSet.noneOf(AdaptationTrait.class) : EnumSet.copyOf(tier2);
        Set<HiveSynergy> synergies = safe.decodeSynergies();
        activeSynergies = synergies.isEmpty() ? EnumSet.noneOf(HiveSynergy.class) : EnumSet.copyOf(synergies);
        inProtectedZone = safe.inProtectedZone();
        nearestNodePos = safe.hasNearestNode() ? safe.nearestNodePos() : null;
        activeNetworkLinks = safe.activeNetworkLinks();
        suppressionSecondsRemaining = safe.suppressionSecondsRemaining();
        stimulusScores.put(StimulusType.MELEE, safe.meleeScore());
        stimulusScores.put(StimulusType.PROJECTILE, safe.projectileScore());
        stimulusScores.put(StimulusType.FIRE, safe.fireScore());
        stimulusScores.put(StimulusType.EXPLOSION, safe.explosionScore());
        stimulusScores.put(StimulusType.MAGIC, safe.magicScore());
        totalNodes = safe.totalNodes();
        totalPylons = safe.totalPylons();
        pylonRadius = safe.pylonRadius();
        linkRadius = safe.linkRadius();
        playerAnchorPos = safe.playerAnchorPos() != null ? safe.playerAnchorPos() : BlockPos.ZERO;
        nearbyNodes = safe.nearbyNodes() != null ? List.copyOf(safe.nearbyNodes()) : List.of();
        nearbyPylons = safe.nearbyPylons() != null ? List.copyOf(safe.nearbyPylons()) : List.of();
        fungalTideSecondsRemaining = safe.fungalTideSecondsRemaining();
        habitScores.put(PlayerHabit.COMBAT_MEDIC, safe.medicHabitScore());
        habitScores.put(PlayerHabit.HIGH_MOBILITY, safe.mobilityHabitScore());
        habitScores.put(PlayerHabit.BASTION_BUILDER, safe.bastionHabitScore());
        habitScores.put(PlayerHabit.SHADOW_INFILTRATOR, safe.shadowHabitScore());
        habitScores.put(PlayerHabit.SHIELD_TURTLE, safe.shieldHabitScore());
        habitScores.put(PlayerHabit.AERIAL_KITER, safe.aerialHabitScore());
        habitScores.put(PlayerHabit.TRAP_ENGINEER, safe.trapHabitScore());
        falseStimulusOrdinal = safe.falseStimulusOrdinal();
        deceptionSecondsRemaining = safe.deceptionSecondsRemaining();
        deceptionCooldownSecondsRemaining = safe.deceptionCooldownSecondsRemaining();
        nearestVolatileBuffer = safe.nearestVolatileBuffer();
        squadTacticalStatus = safe.squadTacticalStatus();
        squadStatusSecondsRemaining = safe.squadStatusSecondsRemaining();
        homeostasisStress = safe.homeostasisStress();
        homeostasisStage = safe.homeostasisStage();
        acidRainExposed = safe.acidRainExposed();
        smotheredPylonCount = safe.smotheredPylonCount();
        double safeN1 = Double.isFinite(safe.traitActivationThreshold())
                ? Math.max(1.0, safe.traitActivationThreshold())
                : 70.0;
        double safeN2 = Double.isFinite(safe.tier2ActivationThreshold())
                ? Math.max(safeN1 + 1.0, safe.tier2ActivationThreshold())
                : Math.max(safeN1 + 1.0, 200.0);
        traitActivationThreshold = safeN1;
        tier2ActivationThreshold = safeN2;
        homeostasisSensitization = Math.max(0, Math.min(3, safe.homeostasisSensitization()));
        List<BlockPos> smotheredList = safe.smotheredPylons();
        smotheredPylons =
                smotheredList == null || smotheredList.isEmpty() ? Set.of() : Set.copyOf(new HashSet<>(smotheredList));
        List<HiveSyncPayload.InflamedChunkMarker> inflamedList = safe.inflamedChunks();
        inflamedChunks = inflamedList == null ? List.of() : List.copyOf(inflamedList);
        boolean prevDeepBreached = deepMyceliumBreached;
        boolean prevMatriarchDefeated = matriarchDefeated;
        deepMyceliumBreached = safe.deepMyceliumBreached();
        matriarchDefeated = safe.matriarchDefeated();
        matriarchRemissionSecondsRemaining = Math.max(0, safe.matriarchRemissionSecondsRemaining());
        ClientDiscoveryCache.onHiveGateTransition(prevDeepBreached, prevMatriarchDefeated);
        notifyUpdateListeners();
    }

    public static void addUpdateListener(Runnable listener) {
        if (listener != null && !UPDATE_LISTENERS.contains(listener)) {
            UPDATE_LISTENERS.add(listener);
        }
    }

    public static void removeUpdateListener(Runnable listener) {
        if (listener != null) {
            UPDATE_LISTENERS.remove(listener);
        }
    }

    private static void notifyUpdateListeners() {
        for (Runnable listener : UPDATE_LISTENERS) {
            try {
                listener.run();
            } catch (RuntimeException ignored) {
                // Keep cache updates resilient against optional integration listener failures.
            }
        }
    }

    public static double getThreatLevel() {
        return threatLevel;
    }

    public static Set<AdaptationTrait> getActiveTraits() {
        return Collections.unmodifiableSet(activeTraits);
    }

    public static Set<AdaptationTrait> getTier2Traits() {
        return Collections.unmodifiableSet(tier2Traits);
    }

    public static Set<HiveSynergy> getActiveSynergies() {
        return Collections.unmodifiableSet(activeSynergies);
    }

    public static double getStimulusScore(StimulusType type) {
        return stimulusScores.getOrDefault(type, 0.0);
    }

    public static Map<StimulusType, Double> getStimulusScores() {
        return Collections.unmodifiableMap(stimulusScores);
    }

    public static boolean isInProtectedZone() {
        return inProtectedZone;
    }

    @Nullable
    public static BlockPos getNearestNodePos() {
        return nearestNodePos;
    }

    public static int getActiveNetworkLinks() {
        return activeNetworkLinks;
    }

    public static int getSuppressionSecondsRemaining() {
        return suppressionSecondsRemaining;
    }

    public static int getTotalNodes() {
        return totalNodes;
    }

    public static int getTotalPylons() {
        return totalPylons;
    }

    public static int getPylonRadius() {
        return pylonRadius;
    }

    public static int getLinkRadius() {
        return linkRadius;
    }

    public static BlockPos getPlayerAnchorPos() {
        return playerAnchorPos;
    }

    public static List<HiveSyncPayload.NodeMarker> getNearbyNodes() {
        return nearbyNodes;
    }

    public static List<BlockPos> getNearbyPylons() {
        return nearbyPylons;
    }

    public static int getFungalTideSecondsRemaining() {
        return fungalTideSecondsRemaining;
    }

    public static double getHabitScore(PlayerHabit habit) {
        return habitScores.getOrDefault(habit, 0.0);
    }

    @Nullable
    public static StimulusType getFalseStimulus() {
        var vals = StimulusType.VALUES;
        return falseStimulusOrdinal >= 0 && falseStimulusOrdinal < vals.size() ? vals.get(falseStimulusOrdinal) : null;
    }

    public static int getDeceptionSecondsRemaining() {
        return deceptionSecondsRemaining;
    }

    public static int getDeceptionCooldownSecondsRemaining() {
        return deceptionCooldownSecondsRemaining;
    }

    public static double getNearestVolatileBuffer() {
        return nearestVolatileBuffer;
    }

    public static SynapticCommandSystem.SquadTacticalStatus getSquadTacticalStatus() {
        return SynapticCommandSystem.SquadTacticalStatus.byId(squadTacticalStatus);
    }

    public static int getSquadStatusSecondsRemaining() {
        return squadStatusSecondsRemaining;
    }

    public static double getHomeostasisStress() {
        return homeostasisStress;
    }

    public static HomeostasisStage getHomeostasisStage() {
        return HomeostasisStage.byId(homeostasisStage);
    }

    public static boolean isAcidRainExposed() {
        return acidRainExposed;
    }

    public static int getSmotheredPylonCount() {
        return smotheredPylonCount;
    }

    public static double getTraitActivationThreshold() {
        return traitActivationThreshold;
    }

    public static double getTier2ActivationThreshold() {
        return tier2ActivationThreshold;
    }

    public static int getHomeostasisSensitization() {
        return homeostasisSensitization;
    }

    public static Set<BlockPos> getSmotheredPylons() {
        return smotheredPylons;
    }

    public static boolean isPylonSmothered(BlockPos pos) {
        return pos != null && smotheredPylons.contains(pos);
    }

    public static List<HiveSyncPayload.InflamedChunkMarker> getInflamedChunks() {
        return inflamedChunks;
    }

    public static boolean isDeepMyceliumBreached() {
        return deepMyceliumBreached;
    }

    public static boolean isMatriarchDefeated() {
        return matriarchDefeated;
    }

    public static int getMatriarchRemissionSecondsRemaining() {
        return matriarchRemissionSecondsRemaining;
    }
}
