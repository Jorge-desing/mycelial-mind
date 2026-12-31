package com.alex.mycelialmind.datagen;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.registry.ModBlocks;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import org.jetbrains.annotations.Nullable;

/**
 * Generates block tags (boss immunities, tool tier requirements, and mineable tools).
 */
public final class MycelialBlockTagsProvider extends BlockTagsProvider {
    private static final TagKey<Block> CARRYON_BLOCK_BLACKLIST = externalTag("carryon", "block_blacklist");
    private static final TagKey<Block> AE2_SPATIAL_BLACKLIST = externalTag("ae2", "spatial_blacklist");
    private static final TagKey<Block> AE2_GROWTH_ACCELERATABLE = externalTag("ae2", "growth_acceleratable");
    private static final TagKey<Block> MEKANISM_CARDBOARD_BLACKLIST = externalTag("mekanism", "cardboard_blacklist");
    private static final TagKey<Block> BUILDING_GADGETS_DENY = externalTag("buildinggadgets2", "deny");
    private static final TagKey<Block> FTB_ULTIMINE_EXCLUDED = externalTag("ftbultimine", "excluded_blocks");
    private static final TagKey<Block> JUST_DIRE_PARADOX_DENY = externalTag("justdirethings", "paradox_deny");
    private static final TagKey<Block> CREATE_NON_MOVABLE = externalTag("create", "non_movable");
    private static final TagKey<Block> SUPPLEMENTARIES_UN_ROTATABLE = externalTag("supplementaries", "un_rotatable");
    private static final TagKey<Block> SUPPLEMENTARIES_FLOWER_BOX_PLANTABLE =
            externalTag("supplementaries", "flower_box_plantable");
    private static final TagKey<Block> QUARK_NON_MOVEABLE = externalTag("quark", "non_moveable");
    private static final TagKey<Block> COMMON_BRICKS = externalTag("c", "bricks");

    static final List<String> SERENE_SEASON_CROPS =
            List.of("spring_crops", "summer_crops", "autumn_crops", "winter_crops");

    private static TagKey<Block> externalTag(String namespace, String path) {
        return BlockTags.create(ResourceLocation.fromNamespaceAndPath(namespace, path));
    }

    public MycelialBlockTagsProvider(
            PackOutput output,
            CompletableFuture<HolderLookup.Provider> lookupProvider,
            @Nullable ExistingFileHelper existingFileHelper) {
        super(output, lookupProvider, MycelialMind.MODID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        Block[] bossImmuneAndDiamond = {
            ModBlocks.REINFORCED_BIO_BARRIER.get(), ModBlocks.MATRIARCH_ALTAR.get(), ModBlocks.HIVE_ALTAR.get()
        };
        for (TagKey<Block> tagKey :
                List.of(BlockTags.DRAGON_IMMUNE, BlockTags.WITHER_IMMUNE, BlockTags.NEEDS_DIAMOND_TOOL)) {
            tag(tagKey).add(bossImmuneAndDiamond);
        }

        tag(ModBlocks.OUTBREAK_REPLACEABLE_SUBSTRATES)
                .addTag(BlockTags.BASE_STONE_OVERWORLD)
                .addTag(BlockTags.BASE_STONE_NETHER)
                .addTag(BlockTags.DIRT)
                .addTag(BlockTags.SAND)
                .addTag(BlockTags.TERRACOTTA)
                .add(
                        Blocks.GRASS_BLOCK,
                        Blocks.GRAVEL,
                        Blocks.MUD,
                        Blocks.MUDDY_MANGROVE_ROOTS,
                        Blocks.ROOTED_DIRT,
                        Blocks.CLAY,
                        Blocks.SNOW_BLOCK,
                        Blocks.DRIPSTONE_BLOCK,
                        Blocks.CALCITE,
                        Blocks.SOUL_SOIL,
                        Blocks.SOUL_SAND,
                        Blocks.CRIMSON_NYLIUM,
                        Blocks.WARPED_NYLIUM,
                        Blocks.NETHER_WART_BLOCK,
                        Blocks.WARPED_WART_BLOCK,
                        Blocks.BASALT,
                        Blocks.SMOOTH_BASALT,
                        Blocks.BLACKSTONE,
                        Blocks.END_STONE,
                        ModBlocks.MYCELIAL_STONE.get(),
                        ModBlocks.ROOT_SAP_MOSS.get(),
                        ModBlocks.CREEPING_MYCELIUM.get());

        tag(BlockTags.NEEDS_IRON_TOOL)
                .add(
                        ModBlocks.PURIFICATION_PYLON.get(),
                        ModBlocks.PURIFICATION_TURRET.get(),
                        ModBlocks.SYNAPTIC_RESEARCH_BENCH.get(),
                        ModBlocks.CHITIN_PILLAR.get(),
                        ModBlocks.MYCELIAL_ARCH_BRICK.get(),
                        ModBlocks.BIO_CHITIN_LATTICE.get(),
                        ModBlocks.LUMINESCENT_AMBER_VEIN.get());

        tag(BlockTags.MINEABLE_WITH_HOE)
                .add(
                        ModBlocks.SPORE_VENT.get(),
                        ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.get(),
                        ModBlocks.SPORE_BULB.get(),
                        ModBlocks.MYCELIAL_TENDRILS.get(),
                        ModBlocks.CREEPING_MYCELIUM.get(),
                        ModBlocks.ANTIBODY_CYST.get(),
                        ModBlocks.EPHEMERAL_CHITIN.get(),
                        ModBlocks.ROOT_SAP_MOSS.get(),
                        ModBlocks.ROOT_CAP_SHELF.get());

        tag(BlockTags.MINEABLE_WITH_PICKAXE)
                .add(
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
                        ModBlocks.SPORE_UPDRAFT_VENT.get());

        tag(BlockTags.MINEABLE_WITH_SHOVEL).add(ModBlocks.CREEPING_MYCELIUM.get());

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
        for (TagKey<Block> tagKey : List.of(
                Tags.Blocks.RELOCATION_NOT_SUPPORTED,
                CARRYON_BLOCK_BLACKLIST,
                AE2_SPATIAL_BLACKLIST,
                MEKANISM_CARDBOARD_BLACKLIST,
                BUILDING_GADGETS_DENY,
                FTB_ULTIMINE_EXCLUDED,
                JUST_DIRE_PARADOX_DENY,
                CREATE_NON_MOVABLE,
                SUPPLEMENTARIES_UN_ROTATABLE,
                QUARK_NON_MOVEABLE)) {
            tag(tagKey).add(immovableBlocks);
        }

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
        for (String season : SERENE_SEASON_CROPS) {
            tag(externalTag("sereneseasons", season)).add(fungalFlora);
        }
        tag(AE2_GROWTH_ACCELERATABLE).add(fungalFlora);
        tag(SUPPLEMENTARIES_FLOWER_BOX_PLANTABLE)
                .add(ModBlocks.RECLAIMED_BLOOM.get(), ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.get());

        var protectedBlocks = tag(ModBlocks.HIVE_PROTECTED_BLOCKS)
                .addOptionalTag(ResourceLocation.fromNamespaceAndPath("waystones", "waystones"));
        for (String waystoneId : java.util.List.of(
                "waystone",
                "mossy_waystone",
                "sandy_waystone",
                "deepslate_waystone",
                "end_stone_waystone",
                "blackstone_waystone",
                "sharestone",
                "warp_plate",
                "portstone")) {
            protectedBlocks.addOptional(ResourceLocation.fromNamespaceAndPath("waystones", waystoneId));
        }
    }
}
