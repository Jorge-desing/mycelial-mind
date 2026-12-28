package com.alex.mycelialmind.world;

import com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity;
import com.alex.mycelialmind.config.MycelialConfig;
import com.alex.mycelialmind.hive.HiveMindSavedData;
import com.alex.mycelialmind.hive.HiveProgressionTier;
import com.alex.mycelialmind.hive.StimulusType;
import com.alex.mycelialmind.hive.StructureAssimilationEngine;
import com.alex.mycelialmind.hive.StructureAssimilationEngine.AssimilationStage;
import com.alex.mycelialmind.hive.StructureAssimilationEngine.PurificationOutcome;
import com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype;
import com.alex.mycelialmind.registry.ModEffects;
import com.alex.mycelialmind.registry.ModItems;
import com.alex.mycelialmind.registry.ModParticles;
import com.alex.mycelialmind.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayer;
import org.jetbrains.annotations.Nullable;

/**
 * Runtime coordinator for Functional Structure Assimilation and Purification/Cauterization counterplay.
 */
public final class StructureAssimilationDirector {
    private StructureAssimilationDirector() {}

    public static StructureArchetype detectArchetype(ServerLevel level, BlockPos pos) {
        StructureArchetype fromRegistry = detectArchetypeFromRegistry(level, pos);
        if (fromRegistry != StructureArchetype.NONE) {
            return fromRegistry;
        }
        return detectArchetypeFromBlocks(level, pos);
    }

    private static StructureArchetype detectArchetypeFromRegistry(ServerLevel level, BlockPos pos) {
        var structureRegistry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (Structure structure :
                level.structureManager().getAllStructuresAt(pos).keySet()) {
            ResourceLocation key = structureRegistry.getKey(structure);
            if (key == null) {
                continue;
            }
            StructureArchetype byId = StructureAssimilationEngine.classifyStructureId(key.getPath());
            if (byId != StructureArchetype.NONE) {
                return byId;
            }
        }
        return StructureArchetype.NONE;
    }

    private static StructureArchetype detectArchetypeFromBlocks(ServerLevel level, BlockPos pos) {
        int villageBlocks = 0;
        int mineshaftBlocks = 0;
        int sanctumBlocks = 0;
        for (BlockPos sample : BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, 1, 2))) {
            if (!level.hasChunkAt(sample)) {
                continue;
            }
            BlockState state = level.getBlockState(sample);
            if (isVillageSignature(state)) {
                villageBlocks++;
            } else if (isMineshaftSignature(state)) {
                mineshaftBlocks++;
            } else if (isSanctumSignature(state)) {
                sanctumBlocks++;
            }
        }
        return StructureAssimilationEngine.classifyBlockSignature(villageBlocks, mineshaftBlocks, sanctumBlocks);
    }

    public static void tickHostileNodeAssimilation(
            ServerLevel level, BlockPos pos, SynapticNodeBlockEntity node, PurificationZoneTracker tracker) {
        tickHostileNodeAssimilation(level, pos, node, tracker, 0);
    }

    public static void tickHostileNodeAssimilation(
            ServerLevel level,
            BlockPos pos,
            SynapticNodeBlockEntity node,
            PurificationZoneTracker tracker,
            int linkedHostileNodes) {
        if (!MycelialConfig.readBooleanSafe(MycelialConfig.CHUNK_EPIGENETICS_ENABLED)
                || !level.hasChunkAt(pos)
                || tracker.isProtected(pos)) {
            return;
        }
        LevelChunk chunk = level.getChunkAt(pos);
        ChunkEpigeneticsData data = ChunkEpigeneticsData.get(level, pos);
        long now = level.getGameTime();
        StructureArchetype archetype = data.getAssimilatedArchetype();
        if (archetype == StructureArchetype.NONE) {
            archetype = detectArchetype(level, pos);
        }
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        HiveProgressionTier effectiveTier =
                HiveProgressionTier.resolveEffectiveTier(hive.getThreatLevel(), hive.getHighestTierReached());
        boolean inRemission = hive.isMatriarchRemissionActive(now);
        float delta = StructureAssimilationEngine.computeAdvanceDelta(
                archetype,
                false,
                data.isAssimilationCauterized(now),
                data.getSporeSaturation(),
                data.getPurificationTrauma(),
                effectiveTier,
                inRemission,
                linkedHostileNodes);
        if (delta <= 0.0F) {
            return;
        }
        data.advanceStructureAssimilation(archetype, delta, now);
        chunk.setUnsaved(true);
        applyFunctionalHijackEffects(level, pos, node, data.getAssimilatedArchetype(), data.getAssimilationProgress());
    }

    private static void applyFunctionalHijackEffects(
            ServerLevel level,
            BlockPos pos,
            SynapticNodeBlockEntity node,
            StructureArchetype archetype,
            float progress) {
        switch (archetype) {
            case MINESHAFT -> {
                int bonus = StructureAssimilationEngine.computeNodeChargeBonus(archetype, progress);
                if (bonus > 0) {
                    node.addBiomassCharge(bonus);
                }
            }
            case ANCIENT_SANCTUM -> {
                double magicPulse = StructureAssimilationEngine.computeSanctumMagicPulse(archetype, progress);
                if (magicPulse > 0.0D) {
                    node.addVolatileStimulus(StimulusType.MAGIC, magicPulse);
                }
            }
            case VILLAGE -> {
                if (StructureAssimilationEngine.stageForProgress(progress) == AssimilationStage.HIJACKED) {
                    ChunkEpigeneticsData.recordSporeActivity(level, pos, 2.0F);
                }
            }
            case NONE -> {}
        }
    }

    public static PurificationOutcome tryPurifyAssimilatedChunk(
            ServerLevel level, BlockPos pos, @Nullable Player actor) {
        if (!MycelialConfig.readBooleanSafe(MycelialConfig.CHUNK_EPIGENETICS_ENABLED) || !level.hasChunkAt(pos)) {
            return PurificationOutcome.none(StructureArchetype.NONE);
        }
        LevelChunk chunk = level.getChunkAt(pos);
        ChunkEpigeneticsData data = ChunkEpigeneticsData.get(level, pos);
        PurificationOutcome outcome = StructureAssimilationEngine.evaluatePurification(
                data.getAssimilatedArchetype(), data.getAssimilationProgress());
        if (!outcome.collapsed()) {
            return outcome;
        }
        long now = level.getGameTime();
        data.cauterizeStructureAssimilation(outcome.traumaApplied(), outcome.cauterizeDurationTicks(), now);
        chunk.setUnsaved(true);

        HiveMindSavedData hive = HiveMindSavedData.get(level);
        if (outcome.threatReduction() > 0.0D) {
            hive.reduceThreat(outcome.threatReduction());
        }
        if (outcome.magicStimulusReduction() > 0.0D) {
            hive.bleedStimulusAmount(StimulusType.MAGIC, outcome.magicStimulusReduction(), now);
        }
        if (outcome.archetype() == StructureArchetype.VILLAGE) {
            for (Player nearby : level.getEntitiesOfClass(Player.class, new AABB(pos).inflate(16.0D))) {
                nearby.removeEffect(ModEffects.MYCELIAL_INFECTION);
            }
        }

        level.sendParticles(
                ModParticles.SYNAPSE_SPARK.get(),
                pos.getX() + 0.5,
                pos.getY() + 0.8,
                pos.getZ() + 0.5,
                16,
                0.5,
                0.4,
                0.5,
                0.04);
        level.playSound(null, pos, ModSounds.PURIFICATION_PYLON_PULSE.get(), SoundSource.BLOCKS, 0.85F, 1.10F);

        if (actor != null && !(actor instanceof FakePlayer)) {
            spawnBonusDrop(level, pos, new ItemStack(ModItems.MYCELIAL_BIOMASS.get(), outcome.bonusBiomassCount()));
            spawnBonusDrop(level, pos, new ItemStack(ModItems.CHITIN_PLATE.get(), outcome.bonusChitinCount()));
        }
        return outcome;
    }

    private static void spawnBonusDrop(ServerLevel level, BlockPos pos, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        ItemEntity drop = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, stack);
        level.addFreshEntity(drop);
    }

    private static boolean isVillageSignature(BlockState state) {
        return state.getBlock() instanceof BellBlock
                || state.getBlock() instanceof BedBlock
                || state.is(Blocks.DIRT_PATH)
                || state.is(Blocks.HAY_BLOCK)
                || state.is(Blocks.COMPOSTER)
                || state.is(Blocks.LECTERN);
    }

    private static boolean isMineshaftSignature(BlockState state) {
        return state.getBlock() instanceof BaseRailBlock
                || state.is(Blocks.OAK_FENCE)
                || state.is(Blocks.DARK_OAK_FENCE)
                || state.is(Blocks.COBWEB);
    }

    private static boolean isSanctumSignature(BlockState state) {
        return state.is(Blocks.SCULK)
                || state.is(Blocks.SCULK_SENSOR)
                || state.is(Blocks.SCULK_CATALYST)
                || state.is(Blocks.REINFORCED_DEEPSLATE)
                || state.is(Blocks.END_PORTAL_FRAME)
                || state.is(Blocks.CHISELED_STONE_BRICKS)
                || state.is(Blocks.PRISMARINE_BRICKS);
    }
}
