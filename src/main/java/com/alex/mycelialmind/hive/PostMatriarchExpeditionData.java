package com.alex.mycelialmind.hive;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Persistent, shared post-Matriarch expedition state for one dimension. */
public final class PostMatriarchExpeditionData extends SavedData {
    private static final String DATA_NAME = "mycelialmind_post_matriarch_expeditions";
    private static final String ACTIVE = "Active";
    private static final String ACTIVE_POS = "ActivePos";
    private static final String OUTCOME = "Outcome";
    private static final String PALETTE = "Palette";
    private static final String PULSES = "Pulses";
    private static final String LAST_PULSE = "LastPulse";
    private static final String LINKED_FLORA = "LinkedFlora";
    private static final String ENCLAVES = "Enclaves";

    private static final SavedData.Factory<PostMatriarchExpeditionData> FACTORY =
            new SavedData.Factory<>(PostMatriarchExpeditionData::new, PostMatriarchExpeditionData::load, null);

    public enum Outcome {
        NONE(0),
        ROUTE(1),
        GARDEN(2),
        SYNAPSE(3);

        private final int id;

        Outcome(int id) {
            this.id = id;
        }

        public int id() {
            return id;
        }

        public static Outcome byId(int id) {
            for (Outcome outcome : values()) {
                if (outcome.id == id) {
                    return outcome;
                }
            }
            return NONE;
        }
    }

    public record Enclave(
            BlockPos pos,
            Outcome outcome,
            int palette,
            List<BlockPos> floraPositions,
            String name,
            BlockPos pylon,
            int stability) {
        public Enclave {
            pos = pos.immutable();
            floraPositions = List.copyOf(floraPositions);
            name = name == null ? "" : name;
            pylon = pylon == null ? null : pylon.immutable();
            stability = Math.max(0, Math.min(PostMatriarchExpeditionRules.ENCLAVE_MAX_STABILITY, stability));
        }

        public Enclave(
                BlockPos pos,
                Outcome outcome,
                int palette,
                List<BlockPos> floraPositions,
                String name,
                BlockPos pylon) {
            this(
                    pos,
                    outcome,
                    palette,
                    floraPositions,
                    name,
                    pylon,
                    PostMatriarchExpeditionRules.ENCLAVE_MAX_STABILITY);
        }

        public Enclave(BlockPos pos, Outcome outcome, int palette, List<BlockPos> floraPositions) {
            this(pos, outcome, palette, floraPositions, "", null, PostMatriarchExpeditionRules.ENCLAVE_MAX_STABILITY);
        }
    }

    private boolean active;
    private long activePos;
    private Outcome activeOutcome = Outcome.NONE;
    private int activePalette;
    private int pulsesCompleted;
    private long lastPulseGameTime;
    private BlockPos defensePylon;
    private boolean pulseInProgress;
    private boolean pulsePaused;
    private final List<UUID> pulseAttackers = new ArrayList<>();
    private final Set<UUID> retiredAttackers = new HashSet<>();
    private final List<BlockPos> linkedFlora = new ArrayList<>();
    private final List<Enclave> enclaves = new ArrayList<>();
    private int synapseSamples;
    private int synapseStageMask;
    private PostMatriarchExpeditionRules.ExpeditionCounterMeasure activeCounterMeasure =
            PostMatriarchExpeditionRules.ExpeditionCounterMeasure.NONE;
    private int counterMeasuresTriggered;
    private int counterMeasuresResolved;
    private int totalCounterMeasuresResolved;
    private long lastCounterMeasureGameTime;
    private PostMatriarchExpeditionRules.ExpeditionDirective activeDirective =
            PostMatriarchExpeditionRules.ExpeditionDirective.NONE;
    private long expeditionStartedGameTime;
    private boolean directiveFailed;
    private int totalDirectivesCompleted;
    private boolean siegeActive;
    private BlockPos siegeTargetPos;
    private long siegeStartedGameTime;
    private long lastSiegeEndGameTime;
    private long siegeImmunityUntilGameTime;
    private final List<UUID> siegeAttackers = new ArrayList<>();
    private int totalSiegesRepelled;

    public static PostMatriarchExpeditionData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    public synchronized boolean hasActiveExpedition() {
        return active;
    }

    /** Resets the active objective only when it still refers to the supplied position. */
    public synchronized boolean abandon(BlockPos expectedPos) {
        if (!active || expectedPos == null || activePos != expectedPos.asLong()) return false;
        retiredAttackers.addAll(pulseAttackers);
        active = false;
        activePos = 0L;
        activeOutcome = Outcome.NONE;
        activePalette = PostMatriarchExpeditionRules.BASE_PALETTE;
        pulsesCompleted = 0;
        lastPulseGameTime = 0L;
        defensePylon = null;
        pulseInProgress = false;
        pulsePaused = false;
        pulseAttackers.clear();
        linkedFlora.clear();
        synapseSamples = 0;
        synapseStageMask = 0;
        activeCounterMeasure = PostMatriarchExpeditionRules.ExpeditionCounterMeasure.NONE;
        counterMeasuresTriggered = 0;
        counterMeasuresResolved = 0;
        lastCounterMeasureGameTime = 0L;
        activeDirective = PostMatriarchExpeditionRules.ExpeditionDirective.NONE;
        expeditionStartedGameTime = 0L;
        directiveFailed = false;
        setDirty();
        return true;
    }

    public synchronized boolean removeEnclave(BlockPos pos) {
        if (pos == null) {
            return false;
        }
        boolean removed = enclaves.removeIf(e -> pos.equals(e.pos()));
        if (removed) {
            setDirty();
        }
        return removed;
    }

    public synchronized BlockPos getActivePos() {
        return active ? BlockPos.of(activePos) : null;
    }

    public synchronized Outcome getActiveOutcome() {
        return activeOutcome;
    }

    public synchronized int getActivePalette() {
        return activePalette;
    }

    public synchronized int getPulsesCompleted() {
        return pulsesCompleted;
    }

    public synchronized long getLastPulseGameTime() {
        return lastPulseGameTime;
    }

    public synchronized BlockPos getDefensePylon() {
        return defensePylon;
    }

    public synchronized boolean isPulseInProgress() {
        return pulseInProgress;
    }

    public synchronized boolean isPulsePaused() {
        return pulseInProgress && pulsePaused;
    }

    public synchronized boolean setPulsePaused(boolean paused) {
        if (!pulseInProgress || pulsePaused == paused) return false;
        pulsePaused = paused;
        setDirty();
        return true;
    }

    public synchronized List<UUID> getPulseAttackers() {
        return List.copyOf(pulseAttackers);
    }

    public synchronized boolean beginPulse(BlockPos pylon, List<UUID> attackers, long gameTime) {
        if (!active
                || activeOutcome != Outcome.ROUTE
                || pulseInProgress
                || pylon == null
                || attackers.isEmpty()
                || pulsesCompleted >= PostMatriarchExpeditionRules.REQUIRED_ROUTE_PULSES) {
            return false;
        }
        defensePylon = pylon.immutable();
        pulseAttackers.clear();
        pulseAttackers.addAll(attackers);
        pulseInProgress = true;
        pulsePaused = false;
        lastPulseGameTime = Math.max(0L, gameTime);
        setDirty();
        return true;
    }

    public synchronized boolean finishPulse(long gameTime) {
        if (!pulseInProgress || !pulseAttackers.isEmpty() || !active || activeOutcome != Outcome.ROUTE) {
            return false;
        }
        pulseInProgress = false;
        pulsePaused = false;
        pulseAttackers.clear();
        pulsesCompleted++;
        lastPulseGameTime = Math.max(0L, gameTime);
        setDirty();
        return true;
    }

    public synchronized boolean resolveAttacker(UUID attacker) {
        if (!pulseInProgress || !pulseAttackers.remove(attacker)) {
            return false;
        }
        setDirty();
        return true;
    }

    public synchronized List<UUID> interruptPulse() {
        if (!pulseInProgress) return List.of();
        List<UUID> attackers = List.copyOf(pulseAttackers);
        retiredAttackers.addAll(pulseAttackers);
        pulseInProgress = false;
        pulsePaused = false;
        pulseAttackers.clear();
        setDirty();
        return attackers;
    }

    public synchronized boolean consumeRetiredAttacker(UUID id) {
        if (!retiredAttackers.remove(id)) return false;
        setDirty();
        return true;
    }

    public synchronized boolean bindDefensePylon(BlockPos pylon) {
        if (!active || activeOutcome != Outcome.ROUTE || pulseInProgress || pylon == null) return false;
        defensePylon = pylon == null ? null : pylon.immutable();
        setDirty();
        return true;
    }

    public synchronized List<BlockPos> getLinkedFlora() {
        return List.copyOf(linkedFlora);
    }

    public synchronized List<Enclave> getEnclaves() {
        return List.copyOf(enclaves);
    }

    public synchronized boolean hasCompletedEnclave(BlockPos pos) {
        return enclaves.stream().anyMatch(enclave -> enclave.pos().equals(pos));
    }

    public synchronized boolean renameEnclave(BlockPos pos, String name) {
        if (name == null || name.length() > 32 || name.chars().anyMatch(Character::isISOControl)) {
            return false;
        }
        for (int i = 0; i < enclaves.size(); i++) {
            Enclave enclave = enclaves.get(i);
            if (enclave.pos().equals(pos)) {
                enclaves.set(
                        i,
                        new Enclave(
                                enclave.pos(),
                                enclave.outcome(),
                                enclave.palette(),
                                enclave.floraPositions(),
                                name.strip(),
                                enclave.pylon(),
                                enclave.stability()));
                setDirty();
                return true;
            }
        }
        return false;
    }

    public synchronized boolean adjustEnclaveStability(BlockPos pos, int delta) {
        if (pos == null || delta == 0) {
            return false;
        }
        for (int i = 0; i < enclaves.size(); i++) {
            Enclave enclave = enclaves.get(i);
            if (enclave.pos().equals(pos)) {
                int next = Math.max(
                        0, Math.min(PostMatriarchExpeditionRules.ENCLAVE_MAX_STABILITY, enclave.stability() + delta));
                if (next == enclave.stability()) {
                    return false;
                }
                enclaves.set(
                        i,
                        new Enclave(
                                enclave.pos(),
                                enclave.outcome(),
                                enclave.palette(),
                                enclave.floraPositions(),
                                enclave.name(),
                                enclave.pylon(),
                                next));
                setDirty();
                return true;
            }
        }
        return false;
    }

    public synchronized List<PostMatriarchExpeditionRules.EnclaveSnapshot> getEnclaveSnapshots() {
        List<PostMatriarchExpeditionRules.EnclaveSnapshot> snapshots = new ArrayList<>(enclaves.size());
        for (Enclave enclave : enclaves) {
            snapshots.add(new PostMatriarchExpeditionRules.EnclaveSnapshot(
                    enclave.outcome().id(), enclave.pos().getX(), enclave.pos().getZ(), enclave.stability()));
        }
        return snapshots;
    }

    public synchronized boolean hasResonantTriad() {
        return PostMatriarchExpeditionRules.hasResonantTriad(getEnclaveSnapshots());
    }

    public synchronized List<PostMatriarchExpeditionRules.CorridorLink> getActiveCorridors() {
        return PostMatriarchExpeditionRules.computeActiveCorridors(getEnclaveSnapshots());
    }

    public synchronized int getActiveCorridorCount() {
        return getActiveCorridors().size();
    }

    public synchronized int countCorridorsForEnclave(BlockPos pos) {
        if (pos == null) {
            return 0;
        }
        int idx = -1;
        for (int i = 0; i < enclaves.size(); i++) {
            if (enclaves.get(i).pos().equals(pos)) {
                idx = i;
                break;
            }
        }
        return idx >= 0 ? PostMatriarchExpeditionRules.countCorridorsForIndex(getEnclaveSnapshots(), idx) : 0;
    }

    public synchronized List<BlockPos> getConnectedEnclavePositions(BlockPos pos) {
        if (pos == null) {
            return List.of();
        }
        int idx = -1;
        for (int i = 0; i < enclaves.size(); i++) {
            if (enclaves.get(i).pos().equals(pos)) {
                idx = i;
                break;
            }
        }
        if (idx < 0) {
            return List.of();
        }
        List<BlockPos> connected = new ArrayList<>();
        for (PostMatriarchExpeditionRules.CorridorLink link : getActiveCorridors()) {
            if (link.indexA() == idx) {
                connected.add(enclaves.get(link.indexB()).pos());
            } else if (link.indexB() == idx) {
                connected.add(enclaves.get(link.indexA()).pos());
            }
        }
        return List.copyOf(connected);
    }

    public synchronized int countStableSynapseEnclaves() {
        int count = 0;
        for (Enclave enclave : enclaves) {
            if (enclave.outcome() == Outcome.SYNAPSE
                    && enclave.stability() >= PostMatriarchExpeditionRules.MIN_TRIAD_ENCLAVE_STABILITY) {
                count++;
            }
        }
        return count;
    }

    public synchronized boolean hasStableAnchorEnclave() {
        for (Enclave enclave : enclaves) {
            if (enclave.stability() >= PostMatriarchExpeditionRules.ANCHOR_MIN_ENCLAVE_STABILITY) {
                return true;
            }
        }
        return false;
    }

    public synchronized boolean isGardenFloraPosition(BlockPos pos) {
        return (active && activeOutcome == Outcome.GARDEN && linkedFlora.contains(pos))
                || enclaves.stream()
                        .anyMatch(enclave -> enclave.outcome() == Outcome.GARDEN
                                && enclave.floraPositions().contains(pos));
    }

    public synchronized boolean start(BlockPos pos, Outcome outcome, int palette) {
        return start(pos, outcome, palette, 0L);
    }

    public synchronized boolean start(BlockPos pos, Outcome outcome, int palette, long gameTime) {
        if (active || outcome == null || outcome == Outcome.NONE || hasCompletedEnclave(pos)) {
            return false;
        }
        active = true;
        activePos = pos.asLong();
        activeOutcome = outcome;
        activePalette = Math.max(
                PostMatriarchExpeditionRules.BASE_PALETTE,
                Math.min(PostMatriarchExpeditionRules.MAGIC_PALETTE, palette));
        pulsesCompleted = 0;
        lastPulseGameTime = 0L;
        defensePylon = null;
        pulseInProgress = false;
        pulsePaused = false;
        pulseAttackers.clear();
        linkedFlora.clear();
        synapseSamples = 0;
        synapseStageMask = 0;
        activeCounterMeasure = PostMatriarchExpeditionRules.ExpeditionCounterMeasure.NONE;
        counterMeasuresTriggered = 0;
        counterMeasuresResolved = 0;
        lastCounterMeasureGameTime = 0L;
        activeDirective = PostMatriarchExpeditionRules.ExpeditionDirective.NONE;
        expeditionStartedGameTime = Math.max(0L, gameTime);
        directiveFailed = false;
        setDirty();
        return true;
    }

    public synchronized PostMatriarchExpeditionRules.ExpeditionDirective getActiveDirective() {
        return activeDirective;
    }

    public synchronized long getExpeditionStartedGameTime() {
        return expeditionStartedGameTime;
    }

    public synchronized boolean isDirectiveFailed() {
        return directiveFailed;
    }

    public synchronized int getTotalDirectivesCompleted() {
        return totalDirectivesCompleted;
    }

    public synchronized boolean setActiveDirective(
            PostMatriarchExpeditionRules.ExpeditionDirective directive, long now) {
        if (directive == null
                || !PostMatriarchExpeditionRules.canSelectDirective(
                        active, pulsesCompleted, pulseInProgress, linkedFlora.size(), synapseSamples)) {
            return false;
        }
        if (activeDirective == directive && !directiveFailed) {
            return false;
        }
        activeDirective = directive;
        expeditionStartedGameTime = Math.max(0L, now);
        directiveFailed = false;
        setDirty();
        return true;
    }

    public synchronized boolean markDirectiveFailed() {
        if (!active || activeDirective == PostMatriarchExpeditionRules.ExpeditionDirective.NONE || directiveFailed) {
            return false;
        }
        directiveFailed = true;
        setDirty();
        return true;
    }

    public synchronized void recordDirectiveCompleted() {
        totalDirectivesCompleted++;
        setDirty();
    }

    public synchronized void addCounterMeasuresResolvedCredit(int bonus) {
        if (bonus > 0) {
            totalCounterMeasuresResolved += bonus;
            setDirty();
        }
    }

    public synchronized boolean isSiegeActive() {
        return siegeActive;
    }

    public synchronized BlockPos getSiegeTargetPos() {
        return siegeTargetPos;
    }

    public synchronized long getSiegeStartedGameTime() {
        return siegeStartedGameTime;
    }

    public synchronized long getLastSiegeEndGameTime() {
        return lastSiegeEndGameTime;
    }

    public synchronized long getSiegeImmunityUntilGameTime() {
        return siegeImmunityUntilGameTime;
    }

    public synchronized List<UUID> getSiegeAttackers() {
        return List.copyOf(siegeAttackers);
    }

    public synchronized int getTotalSiegesRepelled() {
        return totalSiegesRepelled;
    }

    public synchronized boolean beginSiege(BlockPos enclavePos, List<UUID> attackers, long now) {
        if (siegeActive
                || enclavePos == null
                || !hasCompletedEnclave(enclavePos)
                || attackers == null
                || attackers.isEmpty()) {
            return false;
        }
        siegeActive = true;
        siegeTargetPos = enclavePos.immutable();
        siegeStartedGameTime = Math.max(0L, now);
        siegeAttackers.clear();
        siegeAttackers.addAll(attackers);
        setDirty();
        return true;
    }

    public synchronized boolean resolveSiegeAttacker(UUID attacker) {
        if (!siegeActive || attacker == null || !siegeAttackers.remove(attacker)) {
            return false;
        }
        setDirty();
        return true;
    }

    public synchronized BlockPos finishSiegeRepelled(long now) {
        if (!siegeActive || !siegeAttackers.isEmpty()) {
            return null;
        }
        BlockPos defended = siegeTargetPos;
        siegeActive = false;
        siegeTargetPos = null;
        siegeStartedGameTime = 0L;
        lastSiegeEndGameTime = Math.max(0L, now);
        siegeImmunityUntilGameTime = lastSiegeEndGameTime + PostMatriarchExpeditionRules.SIEGE_IMMUNITY_TICKS;
        totalSiegesRepelled++;
        setDirty();
        return defended;
    }

    public synchronized List<UUID> abortOrExpireSiege(long now) {
        if (!siegeActive) {
            return List.of();
        }
        List<UUID> remaining = List.copyOf(siegeAttackers);
        retiredAttackers.addAll(siegeAttackers);
        siegeAttackers.clear();
        siegeActive = false;
        siegeTargetPos = null;
        siegeStartedGameTime = 0L;
        lastSiegeEndGameTime = Math.max(0L, now);
        setDirty();
        return remaining;
    }

    public synchronized boolean switchOutcome(Outcome outcome) {
        if (!active
                || outcome == null
                || outcome == Outcome.NONE
                || pulsesCompleted > 0
                || pulseInProgress
                || !linkedFlora.isEmpty()
                || synapseSamples > 0) {
            return false;
        }
        if (activeOutcome == outcome) {
            return false;
        }
        activeOutcome = outcome;
        setDirty();
        return true;
    }

    public synchronized int getSynapseSamples() {
        return synapseSamples;
    }

    public synchronized int getSynapseStageMask() {
        return synapseStageMask;
    }

    public synchronized boolean hasSynapseStage(int stageBit) {
        return stageBit >= 0 && stageBit < 3 && (synapseStageMask & (1 << stageBit)) != 0;
    }

    public synchronized boolean recordSynapseSample(int stageBit) {
        if (!active
                || activeOutcome != Outcome.SYNAPSE
                || stageBit < 0
                || stageBit >= PostMatriarchExpeditionRules.REQUIRED_SYNAPSE_SAMPLES
                || hasSynapseStage(stageBit)
                || synapseSamples >= PostMatriarchExpeditionRules.REQUIRED_SYNAPSE_SAMPLES) {
            return false;
        }
        synapseStageMask |= (1 << stageBit);
        synapseSamples = Math.min(
                PostMatriarchExpeditionRules.REQUIRED_SYNAPSE_SAMPLES, Integer.bitCount(synapseStageMask & 0b111));
        setDirty();
        return true;
    }

    public synchronized boolean beginSynapseGuardians(List<UUID> guardians) {
        if (!active || activeOutcome != Outcome.SYNAPSE || guardians == null || guardians.isEmpty()) {
            return false;
        }
        pulseAttackers.clear();
        pulseAttackers.addAll(guardians);
        pulseInProgress = true;
        pulsePaused = false;
        setDirty();
        return true;
    }

    public synchronized void clearFinishedSynapseGuardiansIfEmpty() {
        if (active && activeOutcome == Outcome.SYNAPSE && pulseInProgress && pulseAttackers.isEmpty()) {
            pulseInProgress = false;
            pulsePaused = false;
            setDirty();
        }
    }

    public synchronized PostMatriarchExpeditionRules.ExpeditionCounterMeasure getActiveCounterMeasure() {
        return activeCounterMeasure;
    }

    public synchronized int getCounterMeasuresTriggered() {
        return counterMeasuresTriggered;
    }

    public synchronized int getCounterMeasuresResolved() {
        return counterMeasuresResolved;
    }

    public synchronized int getTotalCounterMeasuresResolved() {
        return totalCounterMeasuresResolved;
    }

    public synchronized long getLastCounterMeasureGameTime() {
        return lastCounterMeasureGameTime;
    }

    public synchronized boolean triggerCounterMeasure(
            PostMatriarchExpeditionRules.ExpeditionCounterMeasure measure, long gameTime) {
        return triggerCounterMeasure(
                measure, gameTime, PostMatriarchExpeditionRules.ExpeditionDimensionHazard.CORE_HOMEOSTASIS);
    }

    public synchronized boolean triggerCounterMeasure(
            PostMatriarchExpeditionRules.ExpeditionCounterMeasure measure,
            long gameTime,
            PostMatriarchExpeditionRules.ExpeditionDimensionHazard hazard) {
        if (!active
                || measure == null
                || measure == PostMatriarchExpeditionRules.ExpeditionCounterMeasure.NONE
                || activeCounterMeasure != PostMatriarchExpeditionRules.ExpeditionCounterMeasure.NONE
                || !PostMatriarchExpeditionRules.canTriggerCounterMeasure(
                        counterMeasuresTriggered, gameTime, lastCounterMeasureGameTime, activeDirective, hazard)) {
            return false;
        }
        activeCounterMeasure = measure;
        counterMeasuresTriggered++;
        lastCounterMeasureGameTime = Math.max(0L, gameTime);
        setDirty();
        return true;
    }

    public synchronized PostMatriarchExpeditionRules.ExpeditionCounterMeasure resolveCounterMeasure() {
        PostMatriarchExpeditionRules.ExpeditionCounterMeasure current = activeCounterMeasure;
        if (current == PostMatriarchExpeditionRules.ExpeditionCounterMeasure.NONE) {
            return current;
        }
        activeCounterMeasure = PostMatriarchExpeditionRules.ExpeditionCounterMeasure.NONE;
        counterMeasuresResolved++;
        totalCounterMeasuresResolved++;
        setDirty();
        return current;
    }

    public synchronized boolean recordPulse(long gameTime) {
        if (!active
                || activeOutcome != Outcome.ROUTE
                || pulsesCompleted >= PostMatriarchExpeditionRules.REQUIRED_ROUTE_PULSES) {
            return false;
        }
        pulsesCompleted++;
        lastPulseGameTime = Math.max(0L, gameTime);
        setDirty();
        return true;
    }

    public synchronized boolean addFlora(BlockPos pos) {
        if (!active
                || activeOutcome != Outcome.GARDEN
                || linkedFlora.size() >= PostMatriarchExpeditionRules.REQUIRED_GARDEN_FOCI
                || linkedFlora.contains(pos)) {
            return false;
        }
        linkedFlora.add(pos.immutable());
        setDirty();
        return true;
    }

    public synchronized Enclave complete() {
        if (!active
                || activeOutcome == Outcome.NONE
                || (activeOutcome == Outcome.ROUTE
                        && pulsesCompleted < PostMatriarchExpeditionRules.REQUIRED_ROUTE_PULSES)
                || (activeOutcome == Outcome.GARDEN
                        && !PostMatriarchExpeditionRules.gardenIsComplete(linkedFlora.size()))
                || (activeOutcome == Outcome.SYNAPSE
                        && !PostMatriarchExpeditionRules.synapseIsComplete(synapseSamples, pulseAttackers.size()))) {
            return null;
        }
        Enclave enclave = new Enclave(
                BlockPos.of(activePos),
                activeOutcome,
                activePalette,
                linkedFlora,
                "",
                defensePylon,
                PostMatriarchExpeditionRules.ENCLAVE_MAX_STABILITY);
        enclaves.add(enclave);
        active = false;
        activePos = 0L;
        activeOutcome = Outcome.NONE;
        activePalette = PostMatriarchExpeditionRules.BASE_PALETTE;
        pulsesCompleted = 0;
        lastPulseGameTime = 0L;
        defensePylon = null;
        pulseInProgress = false;
        pulsePaused = false;
        pulseAttackers.clear();
        linkedFlora.clear();
        synapseSamples = 0;
        synapseStageMask = 0;
        activeCounterMeasure = PostMatriarchExpeditionRules.ExpeditionCounterMeasure.NONE;
        counterMeasuresTriggered = 0;
        counterMeasuresResolved = 0;
        lastCounterMeasureGameTime = 0L;
        activeDirective = PostMatriarchExpeditionRules.ExpeditionDirective.NONE;
        expeditionStartedGameTime = 0L;
        directiveFailed = false;
        setDirty();
        return enclave;
    }

    public synchronized CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean(ACTIVE, active);
        tag.putInt("TotalCounterMeasuresResolved", totalCounterMeasuresResolved);
        tag.putInt("TotalDirectivesCompleted", totalDirectivesCompleted);
        tag.putInt("TotalSiegesRepelled", totalSiegesRepelled);
        tag.putLong("LastSiegeEndGameTime", lastSiegeEndGameTime);
        tag.putLong("SiegeImmunityUntilGameTime", siegeImmunityUntilGameTime);
        tag.putBoolean("SiegeActive", siegeActive);
        if (siegeActive) {
            if (siegeTargetPos != null) {
                tag.putLong("SiegeTargetPos", siegeTargetPos.asLong());
            }
            tag.putLong("SiegeStartedGameTime", siegeStartedGameTime);
            ListTag siegeList = new ListTag();
            for (UUID id : siegeAttackers) {
                CompoundTag entry = new CompoundTag();
                entry.putUUID("Id", id);
                siegeList.add(entry);
            }
            tag.put("SiegeAttackers", siegeList);
        }
        if (active) {
            tag.putLong(ACTIVE_POS, activePos);
            tag.putInt(OUTCOME, activeOutcome.id());
            tag.putInt(PALETTE, activePalette);
            tag.putInt(PULSES, pulsesCompleted);
            tag.putLong(LAST_PULSE, lastPulseGameTime);
            tag.putInt("SynapseSamples", synapseSamples);
            tag.putInt("SynapseStageMask", synapseStageMask);
            tag.putInt("CounterMeasureId", activeCounterMeasure.id());
            tag.putInt("CounterMeasuresTriggered", counterMeasuresTriggered);
            tag.putInt("CounterMeasuresResolved", counterMeasuresResolved);
            tag.putLong("LastCounterMeasureGameTime", lastCounterMeasureGameTime);
            tag.putInt("DirectiveId", activeDirective.id());
            tag.putLong("ExpeditionStartedGameTime", expeditionStartedGameTime);
            tag.putBoolean("DirectiveFailed", directiveFailed);
            if (defensePylon != null) {
                tag.putLong("DefensePylon", defensePylon.asLong());
            }
            tag.putBoolean("PulseInProgress", pulseInProgress);
            tag.putBoolean("PulsePaused", pulsePaused);
            ListTag attackers = new ListTag();
            for (UUID attacker : pulseAttackers) {
                CompoundTag entry = new CompoundTag();
                entry.putUUID("Id", attacker);
                attackers.add(entry);
            }
            tag.put("PulseAttackers", attackers);
            ListTag flora = new ListTag();
            for (BlockPos pos : linkedFlora) {
                flora.add(LongTag.valueOf(pos.asLong()));
            }
            tag.put(LINKED_FLORA, flora);
        }
        ListTag savedEnclaves = new ListTag();
        for (Enclave enclave : enclaves) {
            CompoundTag entry = new CompoundTag();
            entry.putLong(ACTIVE_POS, enclave.pos().asLong());
            entry.putInt(OUTCOME, enclave.outcome().id());
            entry.putInt(PALETTE, enclave.palette());
            entry.putString("Name", enclave.name());
            entry.putInt("Stability", enclave.stability());
            if (enclave.pylon() != null)
                entry.putLong("DefensePylon", enclave.pylon().asLong());
            ListTag flora = new ListTag();
            for (BlockPos pos : enclave.floraPositions()) {
                flora.add(LongTag.valueOf(pos.asLong()));
            }
            entry.put(LINKED_FLORA, flora);
            savedEnclaves.add(entry);
        }
        tag.put(ENCLAVES, savedEnclaves);
        ListTag retired = new ListTag();
        for (UUID id : retiredAttackers) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Id", id);
            retired.add(entry);
        }
        tag.put("RetiredAttackers", retired);
        return tag;
    }

    public static PostMatriarchExpeditionData load(CompoundTag tag, HolderLookup.Provider registries) {
        PostMatriarchExpeditionData data = new PostMatriarchExpeditionData();
        data.totalCounterMeasuresResolved = Math.max(0, tag.getInt("TotalCounterMeasuresResolved"));
        data.totalDirectivesCompleted = Math.max(0, tag.getInt("TotalDirectivesCompleted"));
        data.totalSiegesRepelled = Math.max(0, tag.getInt("TotalSiegesRepelled"));
        data.lastSiegeEndGameTime = Math.max(0L, tag.getLong("LastSiegeEndGameTime"));
        data.siegeImmunityUntilGameTime = Math.max(0L, tag.getLong("SiegeImmunityUntilGameTime"));
        data.siegeActive = tag.getBoolean("SiegeActive");
        if (data.siegeActive) {
            if (tag.contains("SiegeTargetPos", Tag.TAG_LONG)) {
                data.siegeTargetPos = BlockPos.of(tag.getLong("SiegeTargetPos"));
            }
            data.siegeStartedGameTime = Math.max(0L, tag.getLong("SiegeStartedGameTime"));
            ListTag siegeList = tag.getList("SiegeAttackers", Tag.TAG_COMPOUND);
            for (int i = 0; i < siegeList.size(); i++) {
                CompoundTag entry = siegeList.getCompound(i);
                if (entry.hasUUID("Id")) {
                    data.siegeAttackers.add(entry.getUUID("Id"));
                }
            }
            if (data.siegeTargetPos == null) {
                data.siegeActive = false;
            }
        }
        ListTag retired = tag.getList("RetiredAttackers", Tag.TAG_COMPOUND);
        for (int i = 0; i < retired.size(); i++) {
            CompoundTag entry = retired.getCompound(i);
            if (entry.hasUUID("Id")) data.retiredAttackers.add(entry.getUUID("Id"));
        }
        data.active = tag.getBoolean(ACTIVE);
        if (data.active) {
            data.activePos = tag.getLong(ACTIVE_POS);
            data.activeOutcome = Outcome.byId(tag.getInt(OUTCOME));
            data.activePalette = Math.max(0, Math.min(PostMatriarchExpeditionRules.MAGIC_PALETTE, tag.getInt(PALETTE)));
            data.pulsesCompleted =
                    Math.max(0, Math.min(PostMatriarchExpeditionRules.REQUIRED_ROUTE_PULSES, tag.getInt(PULSES)));
            data.lastPulseGameTime = Math.max(0L, tag.getLong(LAST_PULSE));
            data.synapseStageMask = tag.getInt("SynapseStageMask") & 0b111;
            data.synapseSamples = Math.max(
                    0,
                    Math.min(
                            PostMatriarchExpeditionRules.REQUIRED_SYNAPSE_SAMPLES,
                            Math.max(tag.getInt("SynapseSamples"), Integer.bitCount(data.synapseStageMask))));
            data.activeCounterMeasure =
                    PostMatriarchExpeditionRules.ExpeditionCounterMeasure.byId(tag.getInt("CounterMeasureId"));
            data.counterMeasuresTriggered = Math.max(
                    0,
                    Math.min(
                            PostMatriarchExpeditionRules.MAX_COUNTER_MEASURES_PER_EXPEDITION,
                            tag.getInt("CounterMeasuresTriggered")));
            data.counterMeasuresResolved = Math.max(0, tag.getInt("CounterMeasuresResolved"));
            data.lastCounterMeasureGameTime = Math.max(0L, tag.getLong("LastCounterMeasureGameTime"));
            data.activeDirective = PostMatriarchExpeditionRules.ExpeditionDirective.byId(tag.getInt("DirectiveId"));
            data.expeditionStartedGameTime = Math.max(0L, tag.getLong("ExpeditionStartedGameTime"));
            data.directiveFailed = tag.getBoolean("DirectiveFailed");
            if (tag.contains("DefensePylon", Tag.TAG_LONG)) {
                data.defensePylon = BlockPos.of(tag.getLong("DefensePylon"));
            }
            data.pulseInProgress = tag.getBoolean("PulseInProgress");
            data.pulsePaused = data.pulseInProgress && tag.getBoolean("PulsePaused");
            ListTag attackers = tag.getList("PulseAttackers", Tag.TAG_COMPOUND);
            for (int i = 0; i < attackers.size(); i++) {
                CompoundTag entry = attackers.getCompound(i);
                if (entry.hasUUID("Id")) {
                    data.pulseAttackers.add(entry.getUUID("Id"));
                }
            }
            readPositions(
                    tag.getList(LINKED_FLORA, Tag.TAG_LONG),
                    data.linkedFlora,
                    PostMatriarchExpeditionRules.REQUIRED_GARDEN_FOCI);
            if (data.activeOutcome == Outcome.NONE) {
                data.active = false;
            }
        }
        ListTag savedEnclaves = tag.getList(ENCLAVES, Tag.TAG_COMPOUND);
        for (int i = 0; i < savedEnclaves.size(); i++) {
            CompoundTag entry = savedEnclaves.getCompound(i);
            Outcome outcome = Outcome.byId(entry.getInt(OUTCOME));
            if (outcome == Outcome.NONE) {
                continue;
            }
            List<BlockPos> flora = new ArrayList<>();
            readPositions(
                    entry.getList(LINKED_FLORA, Tag.TAG_LONG),
                    flora,
                    PostMatriarchExpeditionRules.REQUIRED_GARDEN_FOCI);
            int palette = Math.max(0, Math.min(PostMatriarchExpeditionRules.MAGIC_PALETTE, entry.getInt(PALETTE)));
            String name = entry.getString("Name");
            if (name.length() > 32 || name.chars().anyMatch(Character::isISOControl)) name = "";
            BlockPos pylon =
                    entry.contains("DefensePylon", Tag.TAG_LONG) ? BlockPos.of(entry.getLong("DefensePylon")) : null;
            int stability = entry.contains("Stability", Tag.TAG_INT)
                    ? entry.getInt("Stability")
                    : PostMatriarchExpeditionRules.ENCLAVE_MAX_STABILITY;
            data.enclaves.add(new Enclave(
                    BlockPos.of(entry.getLong(ACTIVE_POS)), outcome, palette, flora, name, pylon, stability));
        }
        return data;
    }

    private static void readPositions(ListTag tag, List<BlockPos> target, int limit) {
        for (int i = 0; i < tag.size() && target.size() < limit; i++) {
            target.add(BlockPos.of(((LongTag) tag.get(i)).getAsLong()).immutable());
        }
    }
}
