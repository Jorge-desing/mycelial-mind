package com.alex.mycelialmind.world.structure;

import com.alex.mycelialmind.registry.ModStructures;
import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * Legendary Deep Mycelium mega-structure: the Cathedral-Citadel of the Apex Matriarch.
 */
public class MatriarchCitadelStructure extends Structure {
    public static final MapCodec<MatriarchCitadelStructure> CODEC = simpleCodec(MatriarchCitadelStructure::new);

    public MatriarchCitadelStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        return StructurePieceSupport.findCavernCenter(context, 28, 128, 28, 48, 12, 16, Integer.MIN_VALUE)
                .map(center ->
                        new GenerationStub(center, builder -> builder.addPiece(new MatriarchCitadelPiece(center))));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.MATRIARCH_CITADEL.get();
    }
}
