package com.alex.mycelialmind.world.structure;

import com.alex.mycelialmind.config.MycelialConfig;
import com.alex.mycelialmind.hive.StructureAssimilationEngine;
import com.alex.mycelialmind.hive.StructureAssimilationEngine.AssimilationStage;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModStructures;
import com.alex.mycelialmind.world.ChunkEpigeneticsData;
import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Living worldgen {@link StructureProcessor} that vitrifies organic tissue in
 * {@code cauterized_scar} chunks and over-expresses bioluminescent veins/bulbs in
 * {@code hyper_saturated} or {@code HIJACKED} chunks.
 */
public class EpigeneticStratumProcessor extends StructureProcessor {
    public static final MapCodec<EpigeneticStratumProcessor> CODEC = MapCodec.unit(EpigeneticStratumProcessor::new);

    public enum StratumMode {
        BALANCED,
        CAUTERIZED_SCAR,
        HYPER_SATURATED
    }

    @Nullable
    private final StratumMode explicitMode;

    public EpigeneticStratumProcessor() {
        this.explicitMode = null;
    }

    public EpigeneticStratumProcessor(@Nullable StratumMode explicitMode) {
        this.explicitMode = explicitMode;
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return ModStructures.EPIGENETIC_STRATUM_PROCESSOR.get();
    }

    public static StratumMode resolveStratumMode(@Nullable ChunkEpigeneticsData data, long gameTick) {
        if (data == null) {
            return StratumMode.BALANCED;
        }
        if (data.isCauterizedScar() || data.isAssimilationCauterized(gameTick)) {
            return StratumMode.CAUTERIZED_SCAR;
        }
        if (data.isHyperSaturated()
                || StructureAssimilationEngine.stageForProgress(data.getAssimilationProgress())
                        == AssimilationStage.HIJACKED) {
            return StratumMode.HYPER_SATURATED;
        }
        return StratumMode.BALANCED;
    }

    public static boolean shouldOverExpressAmber(BlockPos pos) {
        long hash = pos.getX() * 31L + pos.getY() * 17L + pos.getZ() * 13L;
        return Math.floorMod(hash, 4L) == 0L;
    }

    public static boolean shouldOverExpressBulb(BlockPos pos) {
        long hash = pos.getX() * 31L + pos.getY() * 17L + pos.getZ() * 13L;
        return Math.floorMod(hash, 8L) == 0L;
    }

    @Override
    @Nullable
    public StructureTemplate.StructureBlockInfo processBlock(
            LevelReader level,
            BlockPos offset,
            BlockPos pos,
            StructureTemplate.StructureBlockInfo blockInfo,
            StructureTemplate.StructureBlockInfo relativeBlockInfo,
            StructurePlaceSettings settings) {
        StratumMode mode = resolveModeForLevel(level, relativeBlockInfo.pos());
        if (mode == StratumMode.BALANCED) {
            return relativeBlockInfo;
        }
        Block block = relativeBlockInfo.state().getBlock();
        BlockState replacement = selectReplacement(mode, block, relativeBlockInfo.pos());
        if (replacement == null) {
            return relativeBlockInfo;
        }
        return new StructureTemplate.StructureBlockInfo(relativeBlockInfo.pos(), replacement, relativeBlockInfo.nbt());
    }

    private StratumMode resolveModeForLevel(LevelReader level, BlockPos targetPos) {
        if (explicitMode != null) {
            return explicitMode;
        }
        if (level instanceof WorldGenLevel wgl
                && wgl.getLevel() instanceof ServerLevel serverLevel
                && MycelialConfig.readBooleanSafe(MycelialConfig.CHUNK_EPIGENETICS_ENABLED)
                && serverLevel.hasChunkAt(targetPos)) {
            return resolveStratumMode(ChunkEpigeneticsData.get(serverLevel, targetPos), serverLevel.getGameTime());
        }
        return StratumMode.BALANCED;
    }

    @Nullable
    private static BlockState selectReplacement(StratumMode mode, Block block, BlockPos pos) {
        if (mode == StratumMode.CAUTERIZED_SCAR) {
            if (block == ModBlocks.CREEPING_MYCELIUM.get()) {
                return ModBlocks.MYCELIAL_STONE.get().defaultBlockState();
            }
            if (block == ModBlocks.SPORE_VENT.get()) {
                return ModBlocks.CHITIN_PILLAR.get().defaultBlockState();
            }
            if (block == ModBlocks.SPORE_BULB.get()) {
                return ModBlocks.MYCELIAL_ARCH_BRICK.get().defaultBlockState();
            }
            return null;
        }
        if (mode == StratumMode.HYPER_SATURATED) {
            if (block == ModBlocks.MYCELIAL_STONE.get() && shouldOverExpressAmber(pos)) {
                return ModBlocks.LUMINESCENT_AMBER_VEIN.get().defaultBlockState();
            }
            if (block == ModBlocks.MYCELIAL_ARCH_BRICK.get() && shouldOverExpressBulb(pos)) {
                return ModBlocks.SPORE_BULB.get().defaultBlockState();
            }
        }
        return null;
    }
}
