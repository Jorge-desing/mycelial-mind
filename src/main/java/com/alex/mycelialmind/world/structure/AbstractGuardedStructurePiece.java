package com.alex.mycelialmind.world.structure;

import com.alex.mycelialmind.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** Shared base for structure pieces that track a center BlockPos and guardian spawn flag. */
abstract class AbstractGuardedStructurePiece extends StructurePiece {
    protected record PieceBasePalette(
            BlockState archBrick, BlockState chitinPillar, BlockState amberVein, BlockState air) {
        static PieceBasePalette create() {
            return new PieceBasePalette(
                    ModBlocks.MYCELIAL_ARCH_BRICK.get().defaultBlockState(),
                    ModBlocks.CHITIN_PILLAR.get().defaultBlockState(),
                    ModBlocks.LUMINESCENT_AMBER_VEIN.get().defaultBlockState(),
                    Blocks.AIR.defaultBlockState());
        }
    }

    protected final BlockPos center;
    protected boolean spawnedGuardians;

    protected AbstractGuardedStructurePiece(
            StructurePieceType type, int genDepth, BoundingBox boundingBox, BlockPos center) {
        super(type, genDepth, boundingBox);
        this.center = center;
        this.spawnedGuardians = false;
    }

    protected AbstractGuardedStructurePiece(StructurePieceType type, CompoundTag tag) {
        super(type, tag);
        this.center = StructurePieceSupport.loadCenter(tag);
        this.spawnedGuardians = StructurePieceSupport.loadGuardians(tag);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        StructurePieceSupport.saveCenterAndGuardians(tag, center, spawnedGuardians);
    }
}
