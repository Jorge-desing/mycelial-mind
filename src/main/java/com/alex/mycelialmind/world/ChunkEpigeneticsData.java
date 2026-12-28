package com.alex.mycelialmind.world;

import com.alex.mycelialmind.config.MycelialConfig;
import com.alex.mycelialmind.hive.AdaptationCounterWindow;
import com.alex.mycelialmind.hive.StructureAssimilationEngine;
import com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype;
import com.alex.mycelialmind.registry.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.util.INBTSerializable;

/**
 * Chunk-level bidirectional epigenetic memory persisted as a NeoForge {@code AttachmentType}
 * on {@link LevelChunk}.
 * <ul>
 *   <li>High {@code sporeSaturation} (0..100) accelerates local {@code creeping_mycelium} spread and grants
 *       subtle tissue regeneration to nearby {@code MycelialMob}s.</li>
 *   <li>High {@code purificationTrauma} (0..100) scars cleared terrain, slowing local re-colonization
 *       while dampening local spore saturation.</li>
 * </ul>
 */
public class ChunkEpigeneticsData implements INBTSerializable<CompoundTag> {
    public static final float MAX_LEVEL = 100.0F;
    public static final long DECAY_INTERVAL_TICKS = 1200L;
    public static final float CAUTERIZED_SCAR_TRAUMA_THRESHOLD = 50.0F;
    public static final float CAUTERIZED_SCAR_MAX_SPORE = 35.0F;
    public static final float HYPER_SATURATED_SPORE_THRESHOLD = 65.0F;
    public static final float HYPER_SATURATED_MAX_TRAUMA = 25.0F;
    private static final String TAG_SPORE_SATURATION = "SporeSaturation";
    private static final String TAG_PURIFICATION_TRAUMA = "PurificationTrauma";
    private static final String TAG_LAST_UPDATED_TICK = "LastUpdatedTick";
    private static final String TAG_ASSIMILATED_ARCHETYPE = "AssimilatedArchetype";
    private static final String TAG_ASSIMILATION_PROGRESS = "AssimilationProgress";
    private static final String TAG_ASSIMILATION_CAUTERIZED_UNTIL = "AssimilationCauterizedUntil";

    private float sporeSaturation = 0.0F;
    private float purificationTrauma = 0.0F;
    private long lastUpdatedTick = 0L;
    private long lastCauterizationEchoTick = -1L;
    private StructureArchetype assimilatedArchetype = StructureArchetype.NONE;
    private float assimilationProgress = 0.0F;
    private long assimilationCauterizedUntilTick = 0L;

    public float getSporeSaturation() {
        return sporeSaturation;
    }

    public float getPurificationTrauma() {
        return purificationTrauma;
    }

    public long getLastUpdatedTick() {
        return lastUpdatedTick;
    }

    public long getLastCauterizationEchoTick() {
        return lastCauterizationEchoTick;
    }

    public StructureArchetype getAssimilatedArchetype() {
        return assimilatedArchetype;
    }

    public float getAssimilationProgress() {
        return assimilationProgress;
    }

    public long getAssimilationCauterizedUntilTick() {
        return assimilationCauterizedUntilTick;
    }

    public boolean isAssimilationCauterized(long gameTick) {
        return this.assimilationCauterizedUntilTick > gameTick;
    }

    public void setStructureAssimilation(StructureArchetype archetype, float progress, long gameTick) {
        this.assimilatedArchetype = archetype == null ? StructureArchetype.NONE : archetype;
        this.assimilationProgress = this.assimilatedArchetype == StructureArchetype.NONE ? 0.0F : clamp(progress);
        this.lastUpdatedTick = Math.max(this.lastUpdatedTick, gameTick);
    }

    public void advanceStructureAssimilation(StructureArchetype archetype, float delta, long gameTick) {
        if (archetype == null
                || archetype == StructureArchetype.NONE
                || delta <= 0.0F
                || isAssimilationCauterized(gameTick)) {
            return;
        }
        if (this.assimilatedArchetype == StructureArchetype.NONE) {
            this.assimilatedArchetype = archetype;
        }
        this.assimilationProgress =
                Math.min(StructureAssimilationEngine.MAX_PROGRESS, this.assimilationProgress + delta);
        this.lastUpdatedTick = Math.max(this.lastUpdatedTick, gameTick);
    }

    public void cauterizeStructureAssimilation(float traumaDelta, long cauterizeDurationTicks, long gameTick) {
        this.assimilationProgress = 0.0F;
        if (cauterizeDurationTicks > 0L) {
            this.assimilationCauterizedUntilTick =
                    Math.max(this.assimilationCauterizedUntilTick, gameTick + cauterizeDurationTicks);
        }
        recordPurificationTrauma(traumaDelta, gameTick);
    }

    public void reset() {
        this.sporeSaturation = 0.0F;
        this.purificationTrauma = 0.0F;
        this.lastUpdatedTick = 0L;
        this.lastCauterizationEchoTick = -1L;
        this.assimilatedArchetype = StructureArchetype.NONE;
        this.assimilationProgress = 0.0F;
        this.assimilationCauterizedUntilTick = 0L;
    }

    /**
     * Attempts to consume this chunk's Cauterization Echo cooldown when a Counter-Adaptation Break occurs inside a cauterized scar.
     * Purges residual spore saturation by {@link AdaptationCounterWindow#CAUTERIZATION_ECHO_SPORE_PURGE} when triggered.
     */
    public boolean tryConsumeCauterizationEcho(long gameTick) {
        if (!AdaptationCounterWindow.canTriggerCauterizationEcho(
                isCauterizedScar(), false, gameTick, this.lastCauterizationEchoTick)) {
            return false;
        }
        this.lastCauterizationEchoTick = gameTick;
        this.sporeSaturation = clamp(this.sporeSaturation - AdaptationCounterWindow.CAUTERIZATION_ECHO_SPORE_PURGE);
        this.lastUpdatedTick = Math.max(this.lastUpdatedTick, gameTick);
        return true;
    }

    /**
     * Metabolizes ambient spore saturation into usable colony biomass without adding purification trauma.
     *
     * @return actual spore saturation drained (0.0F when unavailable)
     */
    public float assimilateSporeSaturation(float maxDrain, long gameTick) {
        if (maxDrain <= 0.0F) {
            return 0.0F;
        }
        applyPassiveDecay(gameTick);
        if (this.sporeSaturation <= 0.0F) {
            return 0.0F;
        }
        float drained = Math.min(this.sporeSaturation, maxDrain);
        this.sporeSaturation = clamp(this.sporeSaturation - drained);
        this.lastUpdatedTick = Math.max(this.lastUpdatedTick, gameTick);
        return drained;
    }

    /**
     * Consumes local purification trauma (e.g. when discharging an Epigenetic Counter-Pulse)
     * and returns the actual trauma drained.
     */
    public float consumePurificationTrauma(float amount, long gameTick) {
        if (amount <= 0.0F) {
            return 0.0F;
        }
        applyPassiveDecay(gameTick);
        if (this.purificationTrauma <= 0.0F) {
            return 0.0F;
        }
        float consumed = Math.min(this.purificationTrauma, amount);
        this.purificationTrauma = clamp(this.purificationTrauma - consumed);
        this.lastUpdatedTick = Math.max(this.lastUpdatedTick, gameTick);
        return consumed;
    }

    public void recordSporeActivity(float delta, long gameTick) {
        if (delta <= 0.0F) {
            return;
        }
        applyPassiveDecay(gameTick);
        this.sporeSaturation = clamp(this.sporeSaturation + delta);
        this.purificationTrauma = clamp(this.purificationTrauma - delta * 0.25F);
        this.lastUpdatedTick = Math.max(this.lastUpdatedTick, gameTick);
    }

    public void recordPurificationTrauma(float delta, long gameTick) {
        if (delta <= 0.0F) {
            return;
        }
        applyPassiveDecay(gameTick);
        this.purificationTrauma = clamp(this.purificationTrauma + delta);
        this.sporeSaturation = clamp(this.sporeSaturation - delta * 0.60F);
        this.lastUpdatedTick = Math.max(this.lastUpdatedTick, gameTick);
    }

    public float applyAssimilationPassiveDecay(long currentTick, boolean hasActiveHostileNode) {
        if (this.lastUpdatedTick <= 0L) {
            this.lastUpdatedTick = Math.max(0L, currentTick);
            return 0.0F;
        }
        long elapsed = Math.max(0L, currentTick - this.lastUpdatedTick);
        float decay = StructureAssimilationEngine.computePassiveDecay(
                this.assimilationProgress, elapsed, hasActiveHostileNode, isAssimilationCauterized(currentTick));
        if (decay <= 0.0F) {
            return 0.0F;
        }
        this.assimilationProgress = Math.max(0.0F, this.assimilationProgress - decay);
        this.lastUpdatedTick = Math.max(this.lastUpdatedTick, currentTick);
        return decay;
    }

    public void applyPassiveDecay(long currentTick) {
        if (this.lastUpdatedTick <= 0L) {
            this.lastUpdatedTick = Math.max(0L, currentTick);
            return;
        }
        long elapsed = currentTick - this.lastUpdatedTick;
        if (elapsed < DECAY_INTERVAL_TICKS) {
            return;
        }
        float assimilationDecay = StructureAssimilationEngine.computePassiveDecay(
                this.assimilationProgress, elapsed, false, isAssimilationCauterized(currentTick));
        if (assimilationDecay > 0.0F) {
            this.assimilationProgress = Math.max(0.0F, this.assimilationProgress - assimilationDecay);
        }
        long intervals = elapsed / DECAY_INTERVAL_TICKS;
        float decay = intervals * 1.0F;
        this.sporeSaturation = Math.max(0.0F, this.sporeSaturation - decay);
        this.purificationTrauma = Math.max(0.0F, this.purificationTrauma - decay);
        this.lastUpdatedTick += intervals * DECAY_INTERVAL_TICKS;
    }

    /**
     * Computes the local {@code creeping_mycelium} spread multiplier for this chunk.
     * High purification trauma scars terrain down to 0.25x, while heavy spore saturation boosts up to 1.60x.
     */
    public double computeSpreadMultiplier() {
        double raw = 1.0D + (this.sporeSaturation * 0.006D) - (this.purificationTrauma * 0.008D);
        if (this.purificationTrauma >= 50.0F) {
            raw = Math.min(raw, Math.max(0.25D, 0.70D - (this.purificationTrauma - 50.0F) * 0.009D));
        }
        return Math.max(0.25D, Math.min(1.60D, raw));
    }

    /**
     * Computes periodic healing bonus (HP per 100-tick pulse) for {@code MycelialMob}s inside saturated chunks.
     */
    public float computeMobRegenBonusPerPulse() {
        if (this.sporeSaturation < 40.0F || this.purificationTrauma >= 25.0F) {
            return 0.0F;
        }
        float normalized = Math.min(1.0F, (this.sporeSaturation - 40.0F) / 60.0F);
        return 0.25F + normalized * 0.75F;
    }

    /**
     * Returns true when purification trauma dominates this chunk, creating a cauterized epigenetic scar.
     */
    public boolean isCauterizedScar() {
        return this.purificationTrauma >= CAUTERIZED_SCAR_TRAUMA_THRESHOLD
                && this.sporeSaturation < CAUTERIZED_SCAR_MAX_SPORE;
    }

    /**
     * Returns true when spore saturation dominates this chunk without recent purification trauma.
     */
    public boolean isHyperSaturated() {
        return this.sporeSaturation >= HYPER_SATURATED_SPORE_THRESHOLD
                && this.purificationTrauma < HYPER_SATURATED_MAX_TRAUMA;
    }

    /**
     * Turret fire-interval multiplier: cauterized scars resonate with residual enzymes (+15% cadence).
     */
    public float computeTurretCadenceMultiplier() {
        return isCauterizedScar() ? 0.85F : 1.0F;
    }

    /**
     * Transient movement speed multiplier for non-boss mobs traversing a cauterized scar.
     */
    public float computeMobScarSpeedMultiplier() {
        return isCauterizedScar() ? 0.90F : 1.0F;
    }

    /**
     * Canonical epigenetic state identifier for telemetry, Jade, Bio-Scanner, and diagnostics.
     */
    public String getEpigeneticStateId() {
        if (isCauterizedScar()) {
            return "cauterized_scar";
        }
        if (isHyperSaturated()) {
            return "hyper_saturated";
        }
        return "balanced";
    }

    private static float clamp(float value) {
        return Math.max(0.0F, Math.min(MAX_LEVEL, value));
    }

    public static ChunkEpigeneticsData get(ServerLevel level, BlockPos pos) {
        LevelChunk chunk = level.getChunkAt(pos);
        return chunk.getData(ModAttachments.CHUNK_EPIGENETICS);
    }

    public static void recordSporeActivity(ServerLevel level, BlockPos pos, float delta) {
        if (!MycelialConfig.readBooleanSafe(MycelialConfig.CHUNK_EPIGENETICS_ENABLED) || !level.hasChunkAt(pos)) {
            return;
        }
        LevelChunk chunk = level.getChunkAt(pos);
        ChunkEpigeneticsData data = chunk.getData(ModAttachments.CHUNK_EPIGENETICS);
        data.recordSporeActivity(delta, level.getGameTime());
        chunk.setUnsaved(true);
    }

    public static void recordPurificationTrauma(ServerLevel level, BlockPos pos, float delta) {
        if (!MycelialConfig.readBooleanSafe(MycelialConfig.CHUNK_EPIGENETICS_ENABLED) || !level.hasChunkAt(pos)) {
            return;
        }
        LevelChunk chunk = level.getChunkAt(pos);
        ChunkEpigeneticsData data = chunk.getData(ModAttachments.CHUNK_EPIGENETICS);
        data.recordPurificationTrauma(delta, level.getGameTime());
        chunk.setUnsaved(true);
    }

    public static boolean tryTriggerCauterizationEcho(ServerLevel level, BlockPos pos) {
        if (!MycelialConfig.readBooleanSafe(MycelialConfig.CHUNK_EPIGENETICS_ENABLED) || !level.hasChunkAt(pos)) {
            return false;
        }
        LevelChunk chunk = level.getChunkAt(pos);
        ChunkEpigeneticsData data = chunk.getData(ModAttachments.CHUNK_EPIGENETICS);
        if (!data.tryConsumeCauterizationEcho(level.getGameTime())) {
            return false;
        }
        chunk.setUnsaved(true);
        return true;
    }

    public static float assimilateSporeSaturation(ServerLevel level, BlockPos pos, float maxDrain) {
        if (!MycelialConfig.readBooleanSafe(MycelialConfig.CHUNK_EPIGENETICS_ENABLED)
                || maxDrain <= 0.0F
                || !level.hasChunkAt(pos)) {
            return 0.0F;
        }
        LevelChunk chunk = level.getChunkAt(pos);
        ChunkEpigeneticsData data = chunk.getData(ModAttachments.CHUNK_EPIGENETICS);
        float drained = data.assimilateSporeSaturation(maxDrain, level.getGameTime());
        if (drained > 0.0F) {
            chunk.setUnsaved(true);
        }
        return drained;
    }

    public static float consumePurificationTrauma(ServerLevel level, BlockPos pos, float amount) {
        if (!MycelialConfig.readBooleanSafe(MycelialConfig.CHUNK_EPIGENETICS_ENABLED)
                || amount <= 0.0F
                || !level.hasChunkAt(pos)) {
            return 0.0F;
        }
        LevelChunk chunk = level.getChunkAt(pos);
        ChunkEpigeneticsData data = chunk.getData(ModAttachments.CHUNK_EPIGENETICS);
        float consumed = data.consumePurificationTrauma(amount, level.getGameTime());
        if (consumed > 0.0F) {
            chunk.setUnsaved(true);
        }
        return consumed;
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putFloat(TAG_SPORE_SATURATION, this.sporeSaturation);
        tag.putFloat(TAG_PURIFICATION_TRAUMA, this.purificationTrauma);
        tag.putLong(TAG_LAST_UPDATED_TICK, this.lastUpdatedTick);
        if (this.assimilatedArchetype != StructureArchetype.NONE) {
            tag.putString(TAG_ASSIMILATED_ARCHETYPE, this.assimilatedArchetype.id());
        }
        if (this.assimilationProgress > 0.0F) {
            tag.putFloat(TAG_ASSIMILATION_PROGRESS, this.assimilationProgress);
        }
        if (this.assimilationCauterizedUntilTick > 0L) {
            tag.putLong(TAG_ASSIMILATION_CAUTERIZED_UNTIL, this.assimilationCauterizedUntilTick);
        }
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag nbt) {
        this.sporeSaturation = clamp(nbt.getFloat(TAG_SPORE_SATURATION));
        this.purificationTrauma = clamp(nbt.getFloat(TAG_PURIFICATION_TRAUMA));
        this.lastUpdatedTick = Math.max(0L, nbt.getLong(TAG_LAST_UPDATED_TICK));
        this.assimilatedArchetype = nbt.contains(TAG_ASSIMILATED_ARCHETYPE)
                ? StructureArchetype.fromId(nbt.getString(TAG_ASSIMILATED_ARCHETYPE))
                : StructureArchetype.NONE;
        this.assimilationProgress = this.assimilatedArchetype == StructureArchetype.NONE
                ? 0.0F
                : clamp(nbt.getFloat(TAG_ASSIMILATION_PROGRESS));
        this.assimilationCauterizedUntilTick = Math.max(0L, nbt.getLong(TAG_ASSIMILATION_CAUTERIZED_UNTIL));
    }
}
