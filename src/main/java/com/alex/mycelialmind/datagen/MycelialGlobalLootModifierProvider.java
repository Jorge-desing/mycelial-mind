package com.alex.mycelialmind.datagen;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.world.loot.MycelialTraceLootModifier;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.data.GlobalLootModifierProvider;
import net.neoforged.neoforge.common.loot.LootTableIdCondition;

/** Generates NeoForge Global Loot Modifiers injecting mycelial traces into vanilla dungeon/city chests. */
public final class MycelialGlobalLootModifierProvider extends GlobalLootModifierProvider {
    public MycelialGlobalLootModifierProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries, MycelialMind.MODID);
    }

    @Override
    protected void start() {
        addTraceModifier("mineshaft_underground_traces", "chests/abandoned_mineshaft", "underground_traces", 0.20F);
        addTraceModifier("dungeon_underground_traces", "chests/simple_dungeon", "underground_traces", 0.20F);
        addTraceModifier("ancient_city_deep_traces", "chests/ancient_city", "deep_traces", 0.25F);
    }

    private void addTraceModifier(String name, String vanillaChestPath, String pool, float chance) {
        add(
                name,
                new MycelialTraceLootModifier(
                        new LootItemCondition[] {
                            LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace(vanillaChestPath))
                                    .build()
                        },
                        pool,
                        chance));
    }
}
