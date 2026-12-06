package com.alex.mycelialmind.world.structure;

import com.alex.mycelialmind.registry.ModStructures;
import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.DimensionPadding;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;

/**
 * Multi-piece Jigsaw Nether breach structure anchored onto dry cavern rock above the
 * Y=32 lava sea ({@code Y >= 33}, zero chunk loads during placement).
 */
public class NetherBreachStructure extends AbstractMycelialJigsawStructure {
    public static final MapCodec<NetherBreachStructure> CODEC = simpleJigsawCodec(NetherBreachStructure::new);

    public NetherBreachStructure(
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
        return StructurePieceSupport.findCavernCenter(context, 34, 104, 15, 56, 8, 10, 33)
                .flatMap(anchor -> addJigsawPieces(context, anchor));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.NETHER_MYCELIAL_BREACH.get();
    }
}
