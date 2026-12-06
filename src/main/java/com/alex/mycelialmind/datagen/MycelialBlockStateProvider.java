package com.alex.mycelialmind.datagen;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.block.AntibodyCystBlock;
import com.alex.mycelialmind.block.BioluminescentMycelialCapBlock;
import com.alex.mycelialmind.block.MycelialTendrilsBlock;
import com.alex.mycelialmind.block.ReclaimedBloomBlock;
import com.alex.mycelialmind.block.RootCapShelfBlock;
import com.alex.mycelialmind.block.RootSapMossBlock;
import com.alex.mycelialmind.block.SporeUpdraftVentBlock;
import com.alex.mycelialmind.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.data.PackOutput;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.client.model.generators.VariantBlockStateBuilder;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * Generates all 28 blockstates under {@code assets/mycelialmind/blockstates/*.json}, referencing
 * the curated static/3D block models preserved in {@code src/main/resources/assets/mycelialmind/models/block/}.
 */
public final class MycelialBlockStateProvider extends BlockStateProvider {
    private static final List<DeferredBlock<?>> SIMPLE_EXISTING_BLOCKS = List.of(
            ModBlocks.BIO_CHITIN_LATTICE,
            ModBlocks.CREEPING_MYCELIUM,
            ModBlocks.EPHEMERAL_CHITIN,
            ModBlocks.HIVE_ALTAR,
            ModBlocks.INCUBATOR_NODE,
            ModBlocks.LUMINESCENT_AMBER_VEIN,
            ModBlocks.MATRIARCH_ALTAR,
            ModBlocks.MYCELIAL_ARCH_BRICK,
            ModBlocks.MYCELIAL_NODE,
            ModBlocks.MYCELIAL_RIFT,
            ModBlocks.MYCELIAL_STONE,
            ModBlocks.PURIFICATION_PYLON,
            ModBlocks.PURIFICATION_TURRET,
            ModBlocks.REINFORCED_BIO_BARRIER,
            ModBlocks.SENTINEL_NODE,
            ModBlocks.SOVEREIGN_NEXUS,
            ModBlocks.SPORE_BULB,
            ModBlocks.SPORE_VENT,
            ModBlocks.SYMBIOTIC_NODE,
            ModBlocks.SYNAPTIC_RESEARCH_BENCH);

    private static final List<String> RECLAIMED_BLOOM_MODELS = List.of(
            "reclaimed_bloom",
            "reclaimed_bloom_melee",
            "reclaimed_bloom_projectile",
            "reclaimed_bloom_fire",
            "reclaimed_bloom_explosion",
            "reclaimed_bloom_magic");

    public MycelialBlockStateProvider(PackOutput output, ExistingFileHelper existingFileHelper) {
        super(output, MycelialMind.MODID, existingFileHelper);
    }

    @Override
    protected void registerStatesAndModels() {
        SIMPLE_EXISTING_BLOCKS.forEach(this::registerSimpleExistingBlock);

        registerBooleanVariant(ModBlocks.ANTIBODY_CYST, AntibodyCystBlock.ACTIVE, "_withered");
        registerBooleanVariant(ModBlocks.ROOT_SAP_MOSS, RootSapMossBlock.SAP_READY, "_depleted");
        registerBooleanVariant(ModBlocks.SPORE_UPDRAFT_VENT, SporeUpdraftVentBlock.ACTIVE, "_inactive");

        registerUniformBooleanStates(ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP, BioluminescentMycelialCapBlock.MATURE);
        registerUniformBooleanStates(ModBlocks.MYCELIAL_TENDRILS, MycelialTendrilsBlock.MATURE);

        registerChitinPillar();
        registerRootCapShelf();
        registerReclaimedBloom();
    }

    private void registerSimpleExistingBlock(DeferredBlock<?> block) {
        simpleBlock(block.get(), existingBlockModel(block.getId().getPath()));
    }

    private void registerBooleanVariant(DeferredBlock<?> block, BooleanProperty property, String falseModelSuffix) {
        String baseName = block.getId().getPath();
        ModelFile trueModel = existingBlockModel(baseName);
        ModelFile falseModel = existingBlockModel(baseName + falseModelSuffix);
        VariantBlockStateBuilder builder = getVariantBuilder(block.get());
        builder.partialState()
                .with(property, true)
                .modelForState()
                .modelFile(trueModel)
                .addModel();
        builder.partialState()
                .with(property, false)
                .modelForState()
                .modelFile(falseModel)
                .addModel();
    }

    private void registerUniformBooleanStates(DeferredBlock<?> block, BooleanProperty property) {
        ModelFile model = existingBlockModel(block.getId().getPath());
        VariantBlockStateBuilder builder = getVariantBuilder(block.get());
        builder.partialState()
                .with(property, true)
                .modelForState()
                .modelFile(model)
                .addModel();
        builder.partialState()
                .with(property, false)
                .modelForState()
                .modelFile(model)
                .addModel();
    }

    private void registerChitinPillar() {
        ModelFile vertical = existingBlockModel("chitin_pillar");
        ModelFile horizontal = existingBlockModel("chitin_pillar_horizontal");
        VariantBlockStateBuilder builder = getVariantBuilder(ModBlocks.CHITIN_PILLAR.get());
        builder.partialState()
                .with(RotatedPillarBlock.AXIS, Direction.Axis.Y)
                .modelForState()
                .modelFile(vertical)
                .addModel();
        builder.partialState()
                .with(RotatedPillarBlock.AXIS, Direction.Axis.Z)
                .modelForState()
                .modelFile(horizontal)
                .rotationX(90)
                .addModel();
        builder.partialState()
                .with(RotatedPillarBlock.AXIS, Direction.Axis.X)
                .modelForState()
                .modelFile(horizontal)
                .rotationX(90)
                .rotationY(90)
                .addModel();
    }

    private void registerRootCapShelf() {
        ModelFile shelf = existingBlockModel("root_cap_shelf");
        VariantBlockStateBuilder builder = getVariantBuilder(ModBlocks.ROOT_CAP_SHELF.get());
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            int rotationY = Math.floorMod((int) facing.toYRot() + 180, 360);
            addHorizontalFacing(builder, facing, shelf, rotationY);
        }
    }

    private static void addHorizontalFacing(
            VariantBlockStateBuilder builder, Direction facing, ModelFile model, int rotationY) {
        var modelBuilder = builder.partialState()
                .with(RootCapShelfBlock.FACING, facing)
                .modelForState()
                .modelFile(model);
        if (rotationY != 0) {
            modelBuilder.rotationY(rotationY);
        }
        modelBuilder.addModel();
    }

    private void registerReclaimedBloom() {
        VariantBlockStateBuilder builder = getVariantBuilder(ModBlocks.RECLAIMED_BLOOM.get());
        for (int palette = 0; palette < RECLAIMED_BLOOM_MODELS.size(); palette++) {
            ModelFile model = existingBlockModel(RECLAIMED_BLOOM_MODELS.get(palette));
            for (boolean mature : new boolean[] {true, false}) {
                builder.partialState()
                        .with(ReclaimedBloomBlock.MATURE, mature)
                        .with(ReclaimedBloomBlock.PALETTE, palette)
                        .modelForState()
                        .modelFile(model)
                        .addModel();
            }
        }
    }

    private ModelFile existingBlockModel(String name) {
        return models().getExistingFile(modLoc("block/" + name));
    }
}
