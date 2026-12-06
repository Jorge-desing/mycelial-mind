package com.alex.mycelialmind.hive;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.block.entity.MonumentFocusBlockEntity;
import com.alex.mycelialmind.block.entity.PurificationTurretBlockEntity;
import com.alex.mycelialmind.block.entity.SynapticBenchBlockEntity;
import com.alex.mycelialmind.entity.MycelialChimeraEntity;
import com.alex.mycelialmind.entity.PurifierDroneEntity;
import com.alex.mycelialmind.network.DiscoverySyncPayload;
import com.alex.mycelialmind.registry.ModAttachments;
import com.alex.mycelialmind.world.PurificationZoneTracker;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.INBTSerializable;

/**
 * Persistent per-player attachment tracking genetic bestiary completion (17 species),
 * discovered traits/strains, experimental secrets (8), early crafting/upgrade milestones,
 * rare primordial encounters, Perfect Bastion defense score, and Ongoing Research state.
 */
public class PlayerDiscoveryData implements INBTSerializable<CompoundTag> {
    private static final String TAG_SPECIES = "SpeciesMask";
    private static final String TAG_TRAITS = "TraitsMask";
    private static final String TAG_STRAINS = "StrainsMask";
    private static final String TAG_SECRETS = "SecretsMask";
    private static final String TAG_MILESTONES = "MilestonesMask";
    private static final String TAG_ENGRAMS = "EngramsMask";
    private static final String TAG_RARE_VARIANTS = "RareVariantsFound";
    private static final String TAG_BASTION_SCORE = "BastionScore";
    private static final String TAG_LAST_OBSERVATION = "LastObservationCode";
    private static final String TAG_LAST_OBS_DIM = "LastObservationDimension";
    private static final String TAG_PINNED_GOAL = "PinnedExpeditionGoal";
    private static final String TAG_RESEARCH_STAGE = "ResearchStageMask";
    private static final String TAG_RECORDED_THREAT = "RecordedThreatPermille";
    private static final String TAG_LAST_THREAT_DROP = "LastThreatDropPermille";

    private int scannedSpeciesMask = 0;
    private int discoveredTraitsMask = 0;
    private int discoveredStrainsMask = 0;
    private int discoveredSecretsMask = 0;
    private int craftedMilestonesMask = 0;
    private int discoveredEngramsMask = 0;
    private int rareVariantsFound = 0;
    private int bastionScore = 0;
    private int lastObservationCode = 0;
    private String lastObservationDimension = "";
    private int pinnedExpeditionGoal = 0;
    private BlockPos pinnedEnclave;

    public BlockPos getPinnedEnclave() {
        return pinnedEnclave;
    }

    public void setPinnedEnclave(BlockPos pos) {
        pinnedEnclave = pos == null ? null : pos.immutable();
    }

    private int researchStageMask = 0;
    private int recordedThreatPermille = 0;
    private int lastThreatDropPermille = 0;

    public int getScannedSpeciesMask() {
        return scannedSpeciesMask;
    }

    public int getDiscoveredTraitsMask() {
        return discoveredTraitsMask;
    }

    public int getDiscoveredStrainsMask() {
        return discoveredStrainsMask;
    }

    public int getDiscoveredSecretsMask() {
        return discoveredSecretsMask;
    }

    public int getCraftedMilestonesMask() {
        return craftedMilestonesMask;
    }

    public boolean hasMilestone(int milestoneBit) {
        return milestoneBit >= 0 && milestoneBit < 16 && (craftedMilestonesMask & (1 << milestoneBit)) != 0;
    }

    public int getDiscoveredEngramsMask() {
        return discoveredEngramsMask & FieldEngramId.ALL_MASK;
    }

    public int countDiscoveredEngrams() {
        return FieldEngramId.countUnlocked(discoveredEngramsMask);
    }

    public boolean hasEngram(@javax.annotation.Nullable FieldEngramId engram) {
        return engram != null && engram.isUnlocked(discoveredEngramsMask);
    }

    public boolean markEngramDiscovered(@javax.annotation.Nullable FieldEngramId engram) {
        if (engram == null || engram.isUnlocked(discoveredEngramsMask)) {
            return false;
        }
        discoveredEngramsMask = (discoveredEngramsMask | engram.bitMask()) & FieldEngramId.ALL_MASK;
        return true;
    }

    public int getRareVariantsFound() {
        return rareVariantsFound;
    }

    public int getBastionScore() {
        return bastionScore;
    }

    public int getLastObservationCode() {
        return lastObservationCode;
    }

    public ProgressionGoalEngine.CreatureObservation getLastObservation() {
        return ProgressionGoalEngine.CreatureObservation.byId(lastObservationCode);
    }

    public String getLastObservationDimension() {
        return lastObservationDimension;
    }

    public int getPinnedExpeditionGoalId() {
        return pinnedExpeditionGoal;
    }

    public ProgressionGoalEngine.ExpeditionGoal getPinnedExpeditionGoal() {
        return ProgressionGoalEngine.ExpeditionGoal.byId(pinnedExpeditionGoal);
    }

    public int getResearchStageMask() {
        return researchStageMask;
    }

    public boolean hasResearchBit(int bit) {
        return (researchStageMask & bit) != 0;
    }

    public int getRecordedThreatPermille() {
        return recordedThreatPermille;
    }

    public double getRecordedThreat() {
        return recordedThreatPermille / 1000.0D;
    }

    public int getLastThreatDropPermille() {
        return lastThreatDropPermille;
    }

    public double getLastThreatDrop() {
        return lastThreatDropPermille / 1000.0D;
    }

    public static int toPermille(double threat) {
        if (!Double.isFinite(threat)) {
            return 0;
        }
        return (int) Math.round(Math.max(0.0D, Math.min(100.0D, threat)) * 1000.0D);
    }

    public boolean markResearchBit(int bit) {
        if (bit == 0 || (researchStageMask & bit) != 0) {
            return false;
        }
        researchStageMask |= bit;
        return true;
    }

    public boolean setPinnedExpeditionGoal(int goalId) {
        int clamped = ProgressionGoalEngine.ExpeditionGoal.byId(goalId).id();
        if (clamped == this.pinnedExpeditionGoal) {
            return false;
        }
        this.pinnedExpeditionGoal = clamped;
        return true;
    }

    public boolean recordCreatureObservation(ProgressionGoalEngine.CreatureObservation obs, String dimensionId) {
        if (obs == null) {
            return false;
        }
        String safeDim = dimensionId != null ? dimensionId : "";
        boolean changed = (this.lastObservationCode != obs.id()) || !safeDim.equals(this.lastObservationDimension);
        this.lastObservationCode = obs.id();
        this.lastObservationDimension = safeDim;
        if (obs == ProgressionGoalEngine.CreatureObservation.CONFIRMED_PROJECTILE_ADAPTATION) {
            changed |= markResearchBit(ProgressionGoalEngine.RESEARCH_BIT_ADAPTATION_IDENTIFIED);
            changed |= recordTrait(AdaptationTrait.PROJECTILE_DEFLECT);
        }
        return changed;
    }

    public boolean recordDeflectionWitnessed() {
        return markResearchBit(ProgressionGoalEngine.RESEARCH_BIT_DEFLECTION_WITNESSED);
    }

    public boolean recordNodeThreatBaseline(double threat, String dimensionId) {
        int permille = toPermille(threat);
        boolean changed = markResearchBit(ProgressionGoalEngine.RESEARCH_BIT_NODE_THREAT_RECORDED);
        if (this.recordedThreatPermille != permille) {
            this.recordedThreatPermille = permille;
            changed = true;
        }
        if (this.lastObservationDimension.isEmpty() && dimensionId != null && !dimensionId.isEmpty()) {
            this.lastObservationDimension = dimensionId;
            changed = true;
        }
        return changed;
    }

    public boolean recordNodeDestroyedThreatDrop(double threatDrop) {
        int permille = toPermille(threatDrop);
        boolean changed = markResearchBit(ProgressionGoalEngine.RESEARCH_BIT_NODE_DESTROYED);
        if (this.lastThreatDropPermille != permille) {
            this.lastThreatDropPermille = permille;
            changed = true;
        }
        return changed;
    }

    public int countScannedSpecies() {
        return Integer.bitCount(scannedSpeciesMask & ((1 << ProgressionGoalEngine.TOTAL_SPECIES) - 1));
    }

    public int countDiscoveredTraits() {
        return Integer.bitCount(discoveredTraitsMask & 0x1F);
    }

    public int countDiscoveredStrains() {
        return Integer.bitCount(discoveredStrainsMask & 0x7);
    }

    public int countDiscoveredSecrets() {
        return Integer.bitCount(discoveredSecretsMask & 0xFF);
    }

    public boolean hasSecret(int secretBit) {
        return secretBit >= 0
                && secretBit < ProgressionGoalEngine.TOTAL_SECRETS
                && (discoveredSecretsMask & (1 << secretBit)) != 0;
    }

    public boolean recordSpecies(EntityType<?> type) {
        ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        if (key == null) {
            return false;
        }
        int idx = ProgressionGoalEngine.speciesIndex(key.getPath());
        if (idx < 0) {
            return false;
        }
        int bit = 1 << idx;
        if ((scannedSpeciesMask & bit) != 0) {
            return false;
        }
        scannedSpeciesMask |= bit;
        return true;
    }

    public boolean recordTrait(AdaptationTrait trait) {
        if (trait == null) {
            return false;
        }
        int bit = 1 << trait.ordinal();
        if ((discoveredTraitsMask & bit) != 0) {
            return false;
        }
        discoveredTraitsMask |= bit;
        return true;
    }

    public boolean recordStrain(HiveStrain strain) {
        if (strain == null) {
            return false;
        }
        int bit = 1 << strain.ordinal();
        if ((discoveredStrainsMask & bit) != 0) {
            return false;
        }
        discoveredStrainsMask |= bit;
        return true;
    }

    public boolean recordMilestone(int milestoneBit) {
        if (milestoneBit < 0 || milestoneBit >= 16) {
            return false;
        }
        int bit = 1 << milestoneBit;
        if ((craftedMilestonesMask & bit) != 0) {
            return false;
        }
        craftedMilestonesMask |= bit;
        return true;
    }

    public boolean recordSecret(int secretBit) {
        if (secretBit < 0 || secretBit >= ProgressionGoalEngine.TOTAL_SECRETS) {
            return false;
        }
        int bit = 1 << secretBit;
        if ((discoveredSecretsMask & bit) != 0) {
            return false;
        }
        discoveredSecretsMask |= bit;
        return true;
    }

    public void incrementRareVariantsFound() {
        rareVariantsFound = Math.min(999, rareVariantsFound + 1);
    }

    public boolean setBastionScore(int score) {
        int clamped = Math.max(0, Math.min(100, score));
        if (clamped == this.bastionScore) {
            return false;
        }
        this.bastionScore = clamped;
        return true;
    }

    public static boolean unlockSecret(ServerPlayer player, int secretBit) {
        PlayerDiscoveryData data = player.getData(ModAttachments.DISCOVERY);
        if (!data.recordSecret(secretBit)) {
            return false;
        }
        player.sendSystemMessage(Component.translatable(
                        "message.mycelialmind.secret_discovered",
                        Component.translatable("codex.mycelialmind.secret.name." + (secretBit + 1)))
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        DiscoverySyncPayload.syncToPlayer(player);
        return true;
    }

    public static void unlockMilestone(ServerPlayer player, int milestoneBit) {
        PlayerDiscoveryData data = player.getData(ModAttachments.DISCOVERY);
        if (data.recordMilestone(milestoneBit)) {
            DiscoverySyncPayload.syncToPlayer(player);
        }
    }

    public static void onLatentSporeAcquired(ServerPlayer player) {
        if (player == null) {
            return;
        }
        ResourceLocation scannerRecipe = ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "bio_scanner");
        if (player.connection != null) {
            player.awardRecipesByKey(List.of(scannerRecipe));
        } else {
            player.serverLevel().getRecipeManager().byKey(scannerRecipe).ifPresent(holder -> player.getRecipeBook()
                    .add(holder));
        }
        PlayerDiscoveryData data = player.getData(ModAttachments.DISCOVERY);
        if (data.markResearchBit(ProgressionGoalEngine.RESEARCH_BIT_SPORE_FOUND)) {
            player.sendSystemMessage(Component.translatable("message.mycelialmind.latent_spore_compass_hint")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
            DiscoverySyncPayload.syncToPlayer(player);
        }
    }

    public static int computeBastionScoreForPlayer(ServerLevel level, ServerPlayer player) {
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        BlockPos anchor = player.blockPosition();
        var nearbyPylons = tracker.getPylonsWithin(anchor, 96, 16);
        int pylonCount = nearbyPylons.size();
        int maxPylonTier = 1;
        for (BlockPos pylonPos : nearbyPylons) {
            if (level.isLoaded(pylonPos) && level.getBlockEntity(pylonPos) instanceof MonumentFocusBlockEntity focus) {
                maxPylonTier = Math.max(maxPylonTier, focus.getTier());
            }
        }

        int turretCount = 0;
        int maxTurretTier = 1;
        int benchTier = 0;
        int minChunkX = (anchor.getX() - 64) >> 4;
        int maxChunkX = (anchor.getX() + 64) >> 4;
        int minChunkZ = (anchor.getZ() - 64) >> 4;
        int maxChunkZ = (anchor.getZ() + 64) >> 4;
        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                if (!level.hasChunk(cx, cz)) {
                    continue;
                }
                for (BlockEntity be : level.getChunk(cx, cz).getBlockEntities().values()) {
                    if (be instanceof PurificationTurretBlockEntity turret
                            && turret.getBlockPos().distSqr(anchor) <= 96.0D * 96.0D) {
                        turretCount++;
                        maxTurretTier = Math.max(maxTurretTier, turret.getTier());
                    } else if (be instanceof SynapticBenchBlockEntity bench
                            && bench.getBlockPos().distSqr(anchor) <= 96.0D * 96.0D) {
                        benchTier = Math.max(benchTier, bench.getLabTier());
                    }
                }
            }
        }

        int symbioticNodes = tracker.countSymbioticNodes();
        AABB companionBox = new AABB(anchor).inflate(64.0D);
        boolean hasCompanion = !level.getEntitiesOfClass(
                                PurifierDroneEntity.class,
                                companionBox,
                                d -> d.isAlive() && player.getUUID().equals(d.getOwnerUuid()))
                        .isEmpty()
                || !level.getEntitiesOfClass(
                                MycelialChimeraEntity.class,
                                companionBox,
                                c -> c.isAlive() && player.getUUID().equals(c.getOwnerUUID()))
                        .isEmpty();

        return ProgressionGoalEngine.computeBastionScore(
                pylonCount, maxPylonTier, turretCount, maxTurretTier, symbioticNodes, benchTier, hasCompanion);
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putInt(TAG_SPECIES, scannedSpeciesMask);
        tag.putInt(TAG_TRAITS, discoveredTraitsMask);
        tag.putInt(TAG_STRAINS, discoveredStrainsMask);
        tag.putInt(TAG_SECRETS, discoveredSecretsMask);
        tag.putInt(TAG_MILESTONES, craftedMilestonesMask);
        tag.putInt(TAG_ENGRAMS, discoveredEngramsMask & FieldEngramId.ALL_MASK);
        tag.putInt(TAG_RARE_VARIANTS, rareVariantsFound);
        tag.putInt(TAG_BASTION_SCORE, bastionScore);
        tag.putInt(TAG_LAST_OBSERVATION, lastObservationCode);
        if (lastObservationDimension != null && !lastObservationDimension.isEmpty()) {
            tag.putString(TAG_LAST_OBS_DIM, lastObservationDimension);
        }
        tag.putInt(TAG_PINNED_GOAL, pinnedExpeditionGoal);
        if (pinnedEnclave != null) tag.putLong("PinnedEnclave", pinnedEnclave.asLong());
        tag.putInt(TAG_RESEARCH_STAGE, researchStageMask);
        tag.putInt(TAG_RECORDED_THREAT, recordedThreatPermille);
        tag.putInt(TAG_LAST_THREAT_DROP, lastThreatDropPermille);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag nbt) {
        scannedSpeciesMask = nbt.getInt(TAG_SPECIES);
        discoveredTraitsMask = nbt.getInt(TAG_TRAITS);
        discoveredStrainsMask = nbt.getInt(TAG_STRAINS);
        discoveredSecretsMask = nbt.getInt(TAG_SECRETS);
        craftedMilestonesMask = nbt.getInt(TAG_MILESTONES);
        discoveredEngramsMask = nbt.getInt(TAG_ENGRAMS) & FieldEngramId.ALL_MASK;
        rareVariantsFound = Math.max(0, nbt.getInt(TAG_RARE_VARIANTS));
        bastionScore = Math.max(0, Math.min(100, nbt.getInt(TAG_BASTION_SCORE)));
        lastObservationCode = ProgressionGoalEngine.CreatureObservation.byId(nbt.getInt(TAG_LAST_OBSERVATION))
                .id();
        lastObservationDimension = nbt.contains(TAG_LAST_OBS_DIM) ? nbt.getString(TAG_LAST_OBS_DIM) : "";
        pinnedExpeditionGoal = ProgressionGoalEngine.ExpeditionGoal.byId(nbt.getInt(TAG_PINNED_GOAL))
                .id();
        pinnedEnclave = nbt.contains("PinnedEnclave", net.minecraft.nbt.Tag.TAG_LONG)
                ? BlockPos.of(nbt.getLong("PinnedEnclave"))
                : null;
        researchStageMask = Math.max(0, nbt.getInt(TAG_RESEARCH_STAGE));
        recordedThreatPermille = Math.max(0, Math.min(100_000, nbt.getInt(TAG_RECORDED_THREAT)));
        lastThreatDropPermille = Math.max(0, Math.min(100_000, nbt.getInt(TAG_LAST_THREAT_DROP)));
    }
}
