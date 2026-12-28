package com.alex.mycelialmind.world.structure;

import com.alex.mycelialmind.hive.HiveBlackboard;
import com.alex.mycelialmind.hive.HiveDoctrine;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModStructures;
import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Adaptive {@link StructureProcessor} that mutates Jigsaw structure masonry according to the
 * active {@link HiveDoctrine}: fortifying walls in {@code SIEGE_ASSAULT}, seeding ambush tissue
 * in {@code ADAPTIVE_HUNT}, and embedding regeneration veins in {@code RECOVERY}.
 */
public class DoctrineFortificationProcessor extends StructureProcessor {
    public static final MapCodec<DoctrineFortificationProcessor> CODEC =
            MapCodec.unit(DoctrineFortificationProcessor::new);

    @Nullable
    private final HiveDoctrine explicitDoctrine;

    public DoctrineFortificationProcessor() {
        this.explicitDoctrine = null;
    }

    public DoctrineFortificationProcessor(@Nullable HiveDoctrine explicitDoctrine) {
        this.explicitDoctrine = explicitDoctrine;
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return ModStructures.DOCTRINE_FORTIFICATION_PROCESSOR.get();
    }

    public static boolean shouldMutate(BlockPos pos, long modulus) {
        if (modulus <= 0L) {
            return false;
        }
        long hash = pos.getX() * 29L + pos.getY() * 19L + pos.getZ() * 11L;
        return Math.floorMod(hash, modulus) == 0L;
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
        HiveDoctrine doctrine = resolveDoctrineForLevel(level);
        if (doctrine == HiveDoctrine.DORMANT || doctrine == HiveDoctrine.FORAGING) {
            return relativeBlockInfo;
        }
        BlockState replacement =
                selectReplacement(doctrine, relativeBlockInfo.state().getBlock(), relativeBlockInfo.pos());
        if (replacement == null) {
            return relativeBlockInfo;
        }
        return new StructureTemplate.StructureBlockInfo(relativeBlockInfo.pos(), replacement, relativeBlockInfo.nbt());
    }

    private HiveDoctrine resolveDoctrineForLevel(LevelReader level) {
        if (explicitDoctrine != null) {
            return explicitDoctrine;
        }
        if (level instanceof WorldGenLevel wgl && wgl.getLevel() instanceof ServerLevel serverLevel) {
            return HiveBlackboard.getDoctrine(serverLevel);
        }
        return HiveDoctrine.DORMANT;
    }

    @Nullable
    private static BlockState selectReplacement(HiveDoctrine doctrine, Block block, BlockPos pos) {
        return switch (doctrine) {
            case SIEGE_ASSAULT -> selectSiegeReplacement(block, pos);
            case ADAPTIVE_HUNT -> selectHuntReplacement(block, pos);
            case RECOVERY -> selectRecoveryReplacement(block, pos);
            case DORMANT, FORAGING -> null;
        };
    }

    @Nullable
    private static BlockState selectSiegeReplacement(Block block, BlockPos pos) {
        if (block == Blocks.POLISHED_BLACKSTONE_BRICKS
                || block == Blocks.END_STONE_BRICKS
                || block == Blocks.DEEPSLATE_BRICKS) {
            if (shouldMutate(pos, 10L)) {
                return ModBlocks.CHITIN_PILLAR.get().defaultBlockState();
            }
            if (shouldMutate(pos, 5L)) {
                return ModBlocks.MYCELIAL_ARCH_BRICK.get().defaultBlockState();
            }
        }
        if (block == ModBlocks.CREEPING_MYCELIUM.get() && shouldMutate(pos, 4L)) {
            return ModBlocks.SPORE_VENT.get().defaultBlockState();
        }
        return null;
    }

    @Nullable
    private static BlockState selectHuntReplacement(Block block, BlockPos pos) {
        if ((block == Blocks.NETHER_BRICKS || block == Blocks.PURPUR_BLOCK || block == Blocks.DEEPSLATE_TILES)
                && shouldMutate(pos, 5L)) {
            return ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState();
        }
        if (block == ModBlocks.MYCELIAL_ARCH_BRICK.get() && shouldMutate(pos, 6L)) {
            return ModBlocks.SPORE_BULB.get().defaultBlockState();
        }
        return null;
    }

    @Nullable
    private static BlockState selectRecoveryReplacement(Block block, BlockPos pos) {
        if ((block == Blocks.POLISHED_BASALT
                        || block == Blocks.PURPUR_PILLAR
                        || block == ModBlocks.MYCELIAL_STONE.get())
                && shouldMutate(pos, 4L)) {
            return ModBlocks.LUMINESCENT_AMBER_VEIN.get().defaultBlockState();
        }
        if (block == ModBlocks.CREEPING_MYCELIUM.get() && shouldMutate(pos, 3L)) {
            return ModBlocks.ROOT_SAP_MOSS.get().defaultBlockState();
        }
        return null;
    }
}
