package com.alex.mycelialmind.datagen;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.registry.ModBlocks;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.CompletableFuture;

/**
 * Generates block tags (boss immunities, tool tier requirements, and mineable tools).
 */
public final class MycelialBlockTagsProvider extends BlockTagsProvider {
    private static final TagKey<Block> CARRYON_BLOCK_BLACKLIST =
            BlockTags.create(ResourceLocation.fromNamespaceAndPath("carryon", "block_blacklist"));
    private static final TagKey<Block> AE2_SPATIAL_BLACKLIST =
            BlockTags.create(ResourceLocation.fromNamespaceAndPath("ae2", "spatial_blacklist"));
    private static final TagKey<Block> AE2_GROWTH_ACCELERATABLE =
            BlockTags.create(ResourceLocation.fromNamespaceAndPath("ae2", "growth_acceleratable"));
    private static final TagKey<Block> MEKANISM_CARDBOARD_BLACKLIST =
            BlockTags.create(ResourceLocation.fromNamespaceAndPath("mekanism", "cardboard_blacklist"));
    private static final TagKey<Block> BUILDING_GADGETS_DENY =
            BlockTags.create(ResourceLocation.fromNamespaceAndPath("buildinggadgets2", "deny"));
    private static final TagKey<Block> FTB_ULTIMINE_EXCLUDED =
            BlockTags.create(ResourceLocation.fromNamespaceAndPath("ftbultimine", "excluded_blocks"));
    private static final TagKey<Block> JUST_DIRE_PARADOX_DENY =
            BlockTags.create(ResourceLocation.fromNamespaceAndPath("justdirethings", "paradox_deny"));
    private static final TagKey<Block> CREATE_NON_MOVABLE =
            BlockTags.create(ResourceLocation.fromNamespaceAndPath("create", "non_movable"));
    private static final TagKey<Block> SUPPLEMENTARIES_UN_ROTATABLE =
            BlockTags.create(ResourceLocation.fromNamespaceAndPath("supplementaries", "un_rotatable"));
    private static final TagKey<Block> SUPPLEMENTARIES_FLOWER_BOX_PLANTABLE =
            BlockTags.create(ResourceLocation.fromNamespaceAndPath("supplementaries", "flower_box_plantable"));
    private static final TagKey<Block> QUARK_NON_MOVEABLE =
            BlockTags.create(ResourceLocation.fromNamespaceAndPath("quark", "non_moveable"));
    private static final TagKey<Block> COMMON_BRICKS =
            BlockTags.create(ResourceLocation.fromNamespaceAndPath("c", "bricks"));
    private static final TagKey<Block> SERENE_SPRING_CROPS =
            BlockTags.create(ResourceLocation.fromNamespaceAndPath("sereneseasons", "spring_crops"));
    private static final TagKey<Block> SERENE_SUMMER_CROPS =
            BlockTags.create(ResourceLocation.fromNamespaceAndPath("sereneseasons", "summer_crops"));
    private static final TagKey<Block> SERENE_AUTUMN_CROPS =
            BlockTags.create(ResourceLocation.fromNamespaceAndPath("sereneseasons", "autumn_crops"));
    private static final TagKey<Block> SERENE_WINTER_CROPS =
            BlockTags.create(ResourceLocation.fromNamespaceAndPath("sereneseasons", "winter_crops"));

    public MycelialBlockTagsProvider(
            PackOutput output,
            CompletableFuture<HolderLookup.Provider> lookupProvider,
            @Nullable ExistingFileHelper existingFileHelper
    ) {
        super(output, lookupProvider, MycelialMind.MODID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        tag(BlockTags.DRAGON_IMMUNE).add(
                ModBlocks.REINFORCED_BIO_BARRIER.get(),
                ModBlocks.MATRIARCH_ALTAR.get(),
                ModBlocks.HIVE_ALTAR.get()
        );

        tag(BlockTags.WITHER_IMMUNE).add(
                ModBlocks.REINFORCED_BIO_BARRIER.get(),
                ModBlocks.MATRIARCH_ALTAR.get(),
                ModBlocks.HIVE_ALTAR.get()
        );

        tag(BlockTags.NEEDS_DIAMOND_TOOL).add(
                ModBlocks.REINFORCED_BIO_BARRIER.get(),
                ModBlocks.MATRIARCH_ALTAR.get(),
                ModBlocks.HIVE_ALTAR.get()
        );

        tag(BlockTags.NEEDS_IRON_TOOL).add(
                ModBlocks.PURIFICATION_PYLON.get(),
                ModBlocks.PURIFICATION_TURRET.get(),
                ModBlocks.SYNAPTIC_RESEARCH_BENCH.get(),
                ModBlocks.CHITIN_PILLAR.get(),
                ModBlocks.MYCELIAL_ARCH_BRICK.get(),
                ModBlocks.BIO_CHITIN_LATTICE.get(),
                ModBlocks.LUMINESCENT_AMBER_VEIN.get()
        );

        tag(BlockTags.MINEABLE_WITH_HOE).add(
                ModBlocks.SPORE_VENT.get(),
                ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.get(),
                ModBlocks.SPORE_BULB.get(),
                ModBlocks.MYCELIAL_TENDRILS.get(),
                ModBlocks.CREEPING_MYCELIUM.get(),
                ModBlocks.ANTIBODY_CYST.get(),
                ModBlocks.EPHEMERAL_CHITIN.get(),
                ModBlocks.ROOT_SAP_MOSS.get(),
                ModBlocks.ROOT_CAP_SHELF.get()
        );

        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(
                ModBlocks.PURIFICATION_PYLON.get(),
                ModBlocks.PURIFICATION_TURRET.get(),
                ModBlocks.REINFORCED_BIO_BARRIER.get(),
                ModBlocks.MYCELIAL_NODE.get(),
                ModBlocks.INCUBATOR_NODE.get(),
                ModBlocks.SENTINEL_NODE.get(),
                ModBlocks.SYMBIOTIC_NODE.get(),
                ModBlocks.SOVEREIGN_NEXUS.get(),
                ModBlocks.SYNAPTIC_RESEARCH_BENCH.get(),
                ModBlocks.MYCELIAL_STONE.get(),
                ModBlocks.HIVE_ALTAR.get(),
                ModBlocks.CHITIN_PILLAR.get(),
                ModBlocks.MYCELIAL_ARCH_BRICK.get(),
                ModBlocks.BIO_CHITIN_LATTICE.get(),
                ModBlocks.LUMINESCENT_AMBER_VEIN.get(),
                ModBlocks.MATRIARCH_ALTAR.get(),
                ModBlocks.EPHEMERAL_CHITIN.get(),
                ModBlocks.SPORE_UPDRAFT_VENT.get()
        );

        tag(BlockTags.MINEABLE_WITH_SHOVEL).add(
                ModBlocks.CREEPING_MYCELIUM.get()
        );

        Block[] immovableBlocks = {
                ModBlocks.MYCELIAL_NODE.get(),
                ModBlocks.INCUBATOR_NODE.get(),
                ModBlocks.SENTINEL_NODE.get(),
                ModBlocks.SYMBIOTIC_NODE.get(),
                ModBlocks.SOVEREIGN_NEXUS.get(),
                ModBlocks.PURIFICATION_PYLON.get(),
                ModBlocks.PURIFICATION_TURRET.get(),
                ModBlocks.SYNAPTIC_RESEARCH_BENCH.get(),
                ModBlocks.HIVE_ALTAR.get(),
                ModBlocks.MATRIARCH_ALTAR.get(),
                ModBlocks.MYCELIAL_RIFT.get()
        };
        tag(Tags.Blocks.RELOCATION_NOT_SUPPORTED).add(immovableBlocks);
        tag(CARRYON_BLOCK_BLACKLIST).add(immovableBlocks);
        tag(AE2_SPATIAL_BLACKLIST).add(immovableBlocks);
        tag(MEKANISM_CARDBOARD_BLACKLIST).add(immovableBlocks);
        tag(BUILDING_GADGETS_DENY).add(immovableBlocks);
        tag(FTB_ULTIMINE_EXCLUDED).add(immovableBlocks);
        tag(JUST_DIRE_PARADOX_DENY).add(immovableBlocks);
        tag(CREATE_NON_MOVABLE).add(immovableBlocks);
        tag(SUPPLEMENTARIES_UN_ROTATABLE).add(immovableBlocks);
        tag(QUARK_NON_MOVEABLE).add(immovableBlocks);

        tag(Tags.Blocks.STONES).add(ModBlocks.MYCELIAL_STONE.get());
        tag(Tags.Blocks.ORES).add(ModBlocks.LUMINESCENT_AMBER_VEIN.get());
        tag(COMMON_BRICKS).add(ModBlocks.MYCELIAL_ARCH_BRICK.get());

        Block[] fungalFlora = {
                ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.get(),
                ModBlocks.SPORE_BULB.get(),
                ModBlocks.MYCELIAL_TENDRILS.get(),
                ModBlocks.ROOT_SAP_MOSS.get(),
                ModBlocks.RECLAIMED_BLOOM.get()
        };
        tag(SERENE_SPRING_CROPS).add(fungalFlora);
        tag(SERENE_SUMMER_CROPS).add(fungalFlora);
        tag(SERENE_AUTUMN_CROPS).add(fungalFlora);
        tag(SERENE_WINTER_CROPS).add(fungalFlora);
        tag(AE2_GROWTH_ACCELERATABLE).add(fungalFlora);
        tag(SUPPLEMENTARIES_FLOWER_BOX_PLANTABLE).add(
                ModBlocks.RECLAIMED_BLOOM.get(),
                ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.get()
        );

        var protectedBlocks = tag(ModBlocks.HIVE_PROTECTED_BLOCKS)
                .addOptionalTag(ResourceLocation.fromNamespaceAndPath("waystones", "waystones"));
        for (String waystoneId : java.util.List.of(
                "waystone", "mossy_waystone", "sandy_waystone", "deepslate_waystone",
                "end_stone_waystone", "blackstone_waystone", "sharestone", "warp_plate", "portstone")) {
            protectedBlocks.addOptional(ResourceLocation.fromNamespaceAndPath("waystones", waystoneId));
        }
    }
}
