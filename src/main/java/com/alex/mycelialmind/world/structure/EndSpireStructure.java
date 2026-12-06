package com.alex.mycelialmind.world.structure;

import com.alex.mycelialmind.registry.ModStructures;
import com.alex.mycelialmind.world.TerrainPlacementPolicy;
import com.mojang.serialization.MapCodec;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.DimensionPadding;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;

/**
 * Multi-piece Jigsaw Outer End fungal spire anchored on dry solid end-stone islands
 * ({@code r >= 1000m}, {@code Y >= 50}, slope {@code <= 4} across {@code >= 7/9} columns).
 */
public class EndSpireStructure extends AbstractMycelialJigsawStructure {
    public static final MapCodec<EndSpireStructure> CODEC = simpleJigsawCodec(EndSpireStructure::new);

    public EndSpireStructure(
            StructureSettings settings,
            Holder<StructureTemplatePool> startPool,
            int maxDepth,
            int maxDistanceFromCenter,
            DimensionPadding dimensionPadding,
            LiquidSettings liquidSettings) {
        super(settings, startPool, maxDepth, maxDistanceFromCenter, dimensionPadding, liquidSettings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMiddleBlockX();
        int z = context.chunkPos().getMiddleBlockZ();
        OptionalInt floorY = TerrainPlacementPolicy.findEndIslandPlacementY(
                context.chunkGenerator(), context.heightAccessor(), context.randomState(), x, z, 50, 7, 4);
        if (floorY.isEmpty()) {
            return Optional.empty();
        }
        return addJigsawPieces(context, new BlockPos(x, floorY.getAsInt(), z));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.END_SPORE_SPIRE.get();
    }
}
