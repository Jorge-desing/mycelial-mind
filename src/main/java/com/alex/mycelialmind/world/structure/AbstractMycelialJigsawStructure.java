package com.alex.mycelialmind.world.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pools.DimensionPadding;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasLookup;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;

/** Shared base for mycelial Jigsaw structures sharing standard pool and padding codecs. */
public abstract class AbstractMycelialJigsawStructure extends Structure {
    @FunctionalInterface
    protected interface JigsawFactory<S extends AbstractMycelialJigsawStructure> {
        S create(
                StructureSettings settings,
                Holder<StructureTemplatePool> startPool,
                int maxDepth,
                int maxDistanceFromCenter,
                DimensionPadding dimensionPadding,
                LiquidSettings liquidSettings);
    }

    protected final Holder<StructureTemplatePool> startPool;
    protected final int maxDepth;
    protected final int maxDistanceFromCenter;
    protected final DimensionPadding dimensionPadding;
    protected final LiquidSettings liquidSettings;

    protected AbstractMycelialJigsawStructure(
            StructureSettings settings,
            Holder<StructureTemplatePool> startPool,
            int maxDepth,
            int maxDistanceFromCenter,
            DimensionPadding dimensionPadding,
            LiquidSettings liquidSettings) {
        super(settings);
        this.startPool = startPool;
        this.maxDepth = maxDepth;
        this.maxDistanceFromCenter = maxDistanceFromCenter;
        this.dimensionPadding = dimensionPadding;
        this.liquidSettings = liquidSettings;
    }

    protected static <S extends AbstractMycelialJigsawStructure> RecordCodecBuilder<S, Integer> maxDistanceField() {
        return Codec.intRange(1, 128).fieldOf("max_distance_from_center").forGetter(s -> s.maxDistanceFromCenter);
    }

    protected static <S extends AbstractMycelialJigsawStructure>
            RecordCodecBuilder<S, DimensionPadding> dimensionPaddingField() {
        return DimensionPadding.CODEC
                .optionalFieldOf("dimension_padding", JigsawStructure.DEFAULT_DIMENSION_PADDING)
                .forGetter(s -> s.dimensionPadding);
    }

    protected static <S extends AbstractMycelialJigsawStructure>
            RecordCodecBuilder<S, LiquidSettings> liquidSettingsField() {
        return LiquidSettings.CODEC
                .optionalFieldOf("liquid_settings", LiquidSettings.IGNORE_WATERLOGGING)
                .forGetter(s -> s.liquidSettings);
    }

    protected static <S extends AbstractMycelialJigsawStructure> MapCodec<S> simpleJigsawCodec(
            JigsawFactory<S> factory) {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                        settingsCodec(instance),
                        StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s -> s.startPool),
                        Codec.intRange(1, 20).fieldOf("size").forGetter(s -> s.maxDepth),
                        maxDistanceField(),
                        dimensionPaddingField(),
                        liquidSettingsField())
                .apply(instance, factory::create));
    }

    protected final Optional<GenerationStub> addJigsawPieces(GenerationContext context, BlockPos anchor) {
        return JigsawPlacement.addPieces(
                context,
                startPool,
                Optional.empty(),
                maxDepth,
                anchor,
                false,
                Optional.empty(),
                maxDistanceFromCenter,
                PoolAliasLookup.EMPTY,
                dimensionPadding,
                liquidSettings);
    }
}
