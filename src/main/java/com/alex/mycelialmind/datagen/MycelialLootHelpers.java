package com.alex.mycelialmind.datagen;

import com.alex.mycelialmind.registry.ModEnchantments;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer;
import net.minecraft.world.level.storage.loot.functions.EnchantRandomlyFunction;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemKilledByPlayerCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;

import java.util.List;

/**
 * Shared loot-table builder helpers for entity and chest loot sub-providers.
 */
final class MycelialLootHelpers {
    private static final List<ResourceKey<Enchantment>> TREASURE_ENCHANTMENTS = List.of(
            ModEnchantments.ANTIMYCOTIC,
            ModEnchantments.BIO_WARD,
            ModEnchantments.SYNAPTIC_HARVEST
    );

    private MycelialLootHelpers() {
    }

    static LootPoolSingletonContainer.Builder<?> entry(ItemLike item, int weight) {
        return LootItem.lootTableItem(item).setWeight(weight);
    }

    static LootPoolSingletonContainer.Builder<?> entry(ItemLike item, int weight, float min, float max) {
        return LootItem.lootTableItem(item)
                .setWeight(weight)
                .apply(SetItemCountFunction.setCount(UniformGenerator.between(min, max)));
    }

    static LootPool.Builder treasureBookPool(
            HolderLookup.Provider registries,
            float chance,
            boolean killedByPlayer
    ) {
        var enchLookup = registries.lookupOrThrow(Registries.ENCHANTMENT);
        LootPool.Builder pool = LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1.0F));
        if (killedByPlayer) {
            pool.when(LootItemKilledByPlayerCondition.killedByPlayer());
        }
        pool.when(LootItemRandomChanceCondition.randomChance(chance));
        for (ResourceKey<Enchantment> enchantment : TREASURE_ENCHANTMENTS) {
            pool.add(LootItem.lootTableItem(Items.BOOK)
                    .apply(EnchantRandomlyFunction.randomEnchantment()
                            .withEnchantment(enchLookup.getOrThrow(enchantment))));
        }
        return pool;
    }
}
