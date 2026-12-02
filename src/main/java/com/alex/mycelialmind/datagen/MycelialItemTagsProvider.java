package com.alex.mycelialmind.datagen;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Generates item tags (armor slots, swords, enchantability, and Curios belt slot).
 */
public final class MycelialItemTagsProvider extends ItemTagsProvider {
    private static final TagKey<Item> CURIOS_BELT = externalTag("curios", "belt");
    private static final TagKey<Item> CURIOS_HEAD = externalTag("curios", "head");
    private static final TagKey<Item> CURIOS_CHARM = externalTag("curios", "charm");
    private static final TagKey<Item> COMMON_DRINKS = externalTag("c", "drinks");
    private static final TagKey<Item> COMMON_RANGED_WEAPONS = externalTag("c", "tools/ranged_weapon");
    private static final TagKey<Item> COMMON_PLATES = externalTag("c", "plates");
    private static final TagKey<Item> COMMON_FLOWERS = externalTag("c", "flowers");
    private static final TagKey<Item> SERENE_SPRING_CROPS = externalTag("sereneseasons", "spring_crops");
    private static final TagKey<Item> SERENE_SUMMER_CROPS = externalTag("sereneseasons", "summer_crops");
    private static final TagKey<Item> SERENE_AUTUMN_CROPS = externalTag("sereneseasons", "autumn_crops");
    private static final TagKey<Item> SERENE_WINTER_CROPS = externalTag("sereneseasons", "winter_crops");
    private static final TagKey<Item> TAN_THIRST_2 = externalTag("toughasnails", "thirst/2_thirst_drinks");
    private static final TagKey<Item> TAN_THIRST_4 = externalTag("toughasnails", "thirst/4_thirst_drinks");

    private static TagKey<Item> externalTag(String namespace, String path) {
        return ItemTags.create(ResourceLocation.fromNamespaceAndPath(namespace, path));
    }

    public MycelialItemTagsProvider(
            PackOutput output,
            CompletableFuture<HolderLookup.Provider> lookupProvider,
            CompletableFuture<TagLookup<Block>> blockTags,
            @Nullable ExistingFileHelper existingFileHelper
    ) {
        super(output, lookupProvider, blockTags, MycelialMind.MODID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        tag(ItemTags.HEAD_ARMOR).add(ModItems.CHITIN_HELMET.get());
        tag(ItemTags.CHEST_ARMOR).add(ModItems.CHITIN_CHESTPLATE.get());
        tag(ItemTags.LEG_ARMOR).add(ModItems.CHITIN_LEGGINGS.get());
        tag(ItemTags.FOOT_ARMOR).add(ModItems.CHITIN_BOOTS.get());

        Item[] meleeWeapons = {
                ModItems.SYMBIOTIC_BLADE.get(),
                ModItems.ENZYME_LANCE.get()
        };
        Item[] chitinArmor = {
                ModItems.CHITIN_HELMET.get(),
                ModItems.CHITIN_CHESTPLATE.get(),
                ModItems.CHITIN_LEGGINGS.get(),
                ModItems.CHITIN_BOOTS.get()
        };

        tag(ItemTags.SWORDS).add(meleeWeapons);

        tag(ItemTags.DURABILITY_ENCHANTABLE)
                .add(meleeWeapons)
                .add(chitinArmor)
                .add(
                        ModItems.NEUTRALIZING_SPORE_LAUNCHER.get(),
                        ModItems.BIO_EXTRACTOR.get(),
                        ModItems.SYNAPTIC_SUPPRESSOR.get(),
                        ModItems.RIFT_CATALYST.get(),
                        ModItems.SCHISM_INJECTOR.get(),
                        ModItems.FALSE_ENGRAM_INJECTOR.get()
                );

        tag(CURIOS_BELT).add(ModItems.BIO_SCANNER.get());
        tag(CURIOS_HEAD).add(ModItems.OVERMIND_CROWN.get());
        tag(CURIOS_CHARM).add(ModItems.QUORUM_SEAL.get());

        tag(Tags.Items.MUSHROOMS).add(
                ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.asItem(),
                ModBlocks.SPORE_BULB.asItem()
        );

        tag(Tags.Items.STONES).add(ModBlocks.MYCELIAL_STONE.asItem());
        tag(Tags.Items.ORES).add(ModBlocks.LUMINESCENT_AMBER_VEIN.asItem());
        tag(Tags.Items.GEMS).add(ModItems.ROOT_HEART_RESIN.get());
        tag(COMMON_PLATES).add(ModItems.CHITIN_PLATE.get());

        tag(Tags.Items.MELEE_WEAPON_TOOLS).add(meleeWeapons);
        tag(COMMON_RANGED_WEAPONS).add(ModItems.NEUTRALIZING_SPORE_LAUNCHER.get());
        tag(Tags.Items.ARMORS).add(chitinArmor);

        tag(COMMON_DRINKS).add(
                ModItems.SPORE_ANTIDOTE.get(),
                ModItems.CONCENTRATED_ANTIDOTE.get(),
                ModItems.RESONANT_SAP_ELIXIR.get(),
                ModItems.ROOT_SAP_VIAL.get()
        );

        tag(TAN_THIRST_2).add(
                ModItems.SPORE_ANTIDOTE.get(),
                ModItems.ROOT_SAP_VIAL.get()
        );
        tag(TAN_THIRST_4).add(
                ModItems.CONCENTRATED_ANTIDOTE.get(),
                ModItems.RESONANT_SAP_ELIXIR.get()
        );

        Item[] fungalFloraItems = {
                ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.asItem(),
                ModBlocks.SPORE_BULB.asItem(),
                ModBlocks.MYCELIAL_TENDRILS.asItem(),
                ModBlocks.ROOT_SAP_MOSS.asItem()
        };
        for (TagKey<Item> seasonTag : List.of(
                SERENE_SPRING_CROPS,
                SERENE_SUMMER_CROPS,
                SERENE_AUTUMN_CROPS,
                SERENE_WINTER_CROPS
        )) {
            tag(seasonTag).add(fungalFloraItems);
        }

        tag(ModItems.BIO_EXTRACTOR_ENCHANTABLE).add(ModItems.BIO_EXTRACTOR.get());

        tag(COMMON_FLOWERS).add(
                ModBlocks.RECLAIMED_BLOOM.asItem(),
                ModItems.RECLAIMED_BLOOM_MELEE.get(),
                ModItems.RECLAIMED_BLOOM_PROJECTILE.get(),
                ModItems.RECLAIMED_BLOOM_FIRE.get(),
                ModItems.RECLAIMED_BLOOM_EXPLOSION.get(),
                ModItems.RECLAIMED_BLOOM_MAGIC.get()
        );
    }
}
