package com.alex.mycelialmind.world.structure;

import com.alex.mycelialmind.registry.ModStructures;
import com.alex.mycelialmind.world.TerrainPlacementPolicy;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.heightproviders.HeightProvider;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.DimensionPadding;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;

/**
 * Custom subterranean Jigsaw structure for {@code hive_sanctum} that enforces spawn-safe
 * distance and probes {@code NoiseColumn} rock/fluid envelopes before committing Jigsaw layout.
 */
public class HiveSanctumStructure extends AbstractMycelialJigsawStructure {
    public static final MapCodec<HiveSanctumStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                    settingsCodec(instance),
                    StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s -> s.startPool),
                    Codec.intRange(1, 20).fieldOf("size").forGetter(s -> s.maxDepth),
                    HeightProvider.CODEC.fieldOf("start_height").forGetter(s -> s.startHeight),
                    maxDistanceField(),
                    dimensionPaddingField(),
                    liquidSettingsField())
            .apply(instance, HiveSanctumStructure::new));

    private final HeightProvider startHeight;

    public HiveSanctumStructure(
            StructureSettings settings,
            Holder<StructureTemplatePool> startPool,
            int maxDepth,
            HeightProvider startHeight,
            int maxDistanceFromCenter,
            DimensionPadding dimensionPadding,
            LiquidSettings liquidSettings) {
        super(settings, startPool, maxDepth, maxDistanceFromCenter, dimensionPadding, liquidSettings);
        this.startHeight = startHeight;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMiddleBlockX();
        int z = context.chunkPos().getMiddleBlockZ();
        if (TerrainPlacementPolicy.isWithinSpawnSafeZone(x, z, 0, 0, 160)) {
            return Optional.empty();
        }

        WorldGenerationContext worldContext =
                new WorldGenerationContext(context.chunkGenerator(), context.heightAccessor());
        int sampledY = startHeight.sample(context.random(), worldContext);
        int minAllowedY = context.heightAccessor().getMinBuildHeight() + 12;
        int maxAllowedY = Math.min(context.heightAccessor().getMaxBuildHeight() - 16, 12);
        int clampedBaseY = Math.max(minAllowedY, Math.min(maxAllowedY, sampledY));

        int[] candidateYs = {
            clampedBaseY,
            Math.max(minAllowedY, Math.min(maxAllowedY, clampedBaseY + 10)),
            Math.max(minAllowedY, Math.min(maxAllowedY, clampedBaseY - 10))
        };
        Integer chosenY = null;
        for (int candidateY : candidateYs) {
            if (TerrainPlacementPolicy.hasDrySolidSubterraneanEnvelope(
                    context.chunkGenerator(), context.heightAccessor(), context.randomState(), x, z, candidateY, 12)) {
                chosenY = candidateY;
                break;
            }
        }
        if (chosenY == null) {
            return Optional.empty();
        }

        return addJigsawPieces(context, new BlockPos(x, chosenY, z));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.HIVE_SANCTUM.get();
    }
}
