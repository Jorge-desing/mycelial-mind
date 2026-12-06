package com.alex.mycelialmind.hive;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Shared evidence collected by players throughout a world. */
public final class HiveCampaignProgressData extends SavedData {
    private static final String DATA_NAME = "mycelialmind_campaign_progress";
    private static final String TAG_EVIDENCE = "Evidence";
    private static final String TAG_OPEN_GATES = "OpenGates";

    public enum Gate {
        HIVE_CORE(1),
        RIFT(2),
        MATRIARCH(4),
        CYCLE(8);

        private final int bit;

        Gate(int bit) {
            this.bit = bit;
        }
    }

    public enum Evidence {
        ADAPTATION_SCANNED(1),
        ADAPTED_CREATURE_SAMPLED(2),
        SIGNAL_INTERRUPTED(4),
        COGNITIVE_COUNTERPLAY(8),
        EXPEDITION_COMPLETED(16),
        HIVE_CORE_DEFEATED(32);

        private final int bit;

        Evidence(int bit) {
            this.bit = bit;
        }
    }

    private int evidence;
    private int openGates;
    private transient ServerLevel owner;

    public static HiveCampaignProgressData get(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        HiveCampaignProgressData data = overworld
                .getDataStorage()
                .computeIfAbsent(
                        new Factory<>(HiveCampaignProgressData::new, HiveCampaignProgressData::load), DATA_NAME);
        data.owner = overworld;
        return data;
    }

    public int evidenceMask() {
        return evidence;
    }

    public int openGatesMask() {
        return openGates;
    }

    public void restore(CompoundTag tag) {
        evidence = tag.getInt(TAG_EVIDENCE);
        openGates = tag.getInt(TAG_OPEN_GATES);
        setDirty();
        sync();
    }

    private void sync() {
        if (owner != null) {
            com.alex.mycelialmind.network.ModNetworking.sendToAllReady(
                    owner, new com.alex.mycelialmind.network.CampaignProgressPayload(evidence, openGates));
        }
    }

    public boolean has(Evidence item) {
        return (evidence & item.bit) != 0;
    }

    public boolean record(Evidence item) {
        if (has(item)) {
            return false;
        }
        evidence |= item.bit;
        setDirty();
        sync();
        return true;
    }

    public boolean isOpen(Gate gate) {
        return (openGates & gate.bit) != 0;
    }

    public void open(Gate gate) {
        if (!isOpen(gate)) {
            openGates |= gate.bit;
            setDirty();
            sync();
        }
    }

    /** Preserve gates that were already crossed before campaign evidence existed. */
    public void migrateWorld(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        HiveCycleSavedData cycles = HiveCycleSavedData.get(overworld);
        for (ServerLevel dimension : level.getServer().getAllLevels()) {
            HiveMindSavedData hive = HiveMindSavedData.get(dimension);
            if (hive.isDeepMyceliumBreached() || hive.isMatriarchDefeated()) {
                open(Gate.HIVE_CORE);
                open(Gate.RIFT);
            }
            if (hive.isMatriarchDefeated()) {
                open(Gate.MATRIARCH);
                record(Evidence.HIVE_CORE_DEFEATED);
            }
            if (!PostMatriarchExpeditionData.get(dimension).getEnclaves().isEmpty()) {
                record(Evidence.EXPEDITION_COMPLETED);
            }
        }
        if (cycles.isCycleActive() || cycles.getCompletedCycles() > 0) {
            open(Gate.CYCLE);
        }
    }

    public void migratePlayer(PlayerDiscoveryData discovery) {
        if (discovery.hasResearchBit(ProgressionGoalEngine.RESEARCH_BIT_ADAPTATION_IDENTIFIED)) {
            record(Evidence.ADAPTATION_SCANNED);
        }
        if (discovery.hasMilestone(ProgressionGoalEngine.MILESTONE_HIVE_CORE_DEFEATED)) {
            record(Evidence.HIVE_CORE_DEFEATED);
            open(Gate.HIVE_CORE);
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt(TAG_EVIDENCE, evidence);
        tag.putInt(TAG_OPEN_GATES, openGates);
        return tag;
    }

    public static HiveCampaignProgressData load(CompoundTag tag, HolderLookup.Provider registries) {
        HiveCampaignProgressData data = new HiveCampaignProgressData();
        data.evidence = tag.getInt(TAG_EVIDENCE);
        data.openGates = tag.getInt(TAG_OPEN_GATES);
        return data;
    }
}
