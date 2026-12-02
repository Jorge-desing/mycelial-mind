package com.alex.mycelialmind.datagen;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.registry.ModEnchantments;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.EnchantmentTagsProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Generates {@link EnchantmentTags} classifying Mycelial Mind enchantments as treasure/tradeable/loot
 * (excluded from the enchanting table) and marking {@code antimycotic} under {@code DAMAGE_EXCLUSIVE}.
 */
public final class MycelialEnchantmentTagsProvider extends EnchantmentTagsProvider {
    private static final List<ResourceKey<Enchantment>> TREASURE_ENCHANTMENTS = List.of(
            ModEnchantments.ANTIMYCOTIC,
            ModEnchantments.BIO_WARD,
            ModEnchantments.SYNAPTIC_HARVEST
    );

    public MycelialEnchantmentTagsProvider(
            PackOutput output,
            CompletableFuture<HolderLookup.Provider> lookupProvider,
            @Nullable ExistingFileHelper existingFileHelper
    ) {
        super(output, lookupProvider, MycelialMind.MODID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        for (TagKey<Enchantment> tagKey : List.of(
                EnchantmentTags.TREASURE,
                EnchantmentTags.TRADEABLE,
                EnchantmentTags.ON_RANDOM_LOOT
        )) {
            var builder = tag(tagKey);
            TREASURE_ENCHANTMENTS.forEach(builder::add);
        }
        tag(EnchantmentTags.DAMAGE_EXCLUSIVE).add(ModEnchantments.ANTIMYCOTIC);
    }
}
