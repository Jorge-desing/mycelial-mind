package com.alex.mycelialmind.datagen;

import com.alex.mycelialmind.MycelialMind;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.data.metadata.PackMetadataGenerator;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.data.AdvancementProvider;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.data.event.GatherDataEvent;

/**
 * Registers NeoForge DataGen entrypoint and emits server datapack entries (Worldgen, Dimensions,
 * Structures, Biome Modifiers, Tags, Recipes, Progression Advancements, Loot Tables, NeoForge
 * Data Maps, and Global Loot Modifiers) as well as client assets (Blockstates, Boilerplate Item
 * Models, and Blocks Atlas). Python studios remain the source of truth for lang, particles, and sounds.
 */
@EventBusSubscriber(modid = MycelialMind.MODID)
public final class ModDataGenerators {
    private ModDataGenerators() {}

    @SubscribeEvent
    public static void gatherData(GatherDataEvent event) {
        DataGenerator generator = event.getGenerator();
        PackOutput output = generator.getPackOutput();
        CompletableFuture<HolderLookup.Provider> lookupProvider = event.getLookupProvider();
        ExistingFileHelper existingFileHelper = event.getExistingFileHelper();

        generator.addProvider(
                true,
                PackMetadataGenerator.forFeaturePack(output, Component.literal("Mycelial Mind generated resources")));

        registerServerProviders(generator, output, lookupProvider, existingFileHelper, event.includeServer());
        registerClientProviders(generator, output, lookupProvider, existingFileHelper, event.includeClient());
    }

    private static void registerServerProviders(
            DataGenerator generator,
            PackOutput output,
            CompletableFuture<HolderLookup.Provider> lookupProvider,
            ExistingFileHelper existingFileHelper,
            boolean includeServer) {
        MycelialDatapackProvider datapackProvider =
                generator.addProvider(includeServer, new MycelialDatapackProvider(output, lookupProvider));
        CompletableFuture<HolderLookup.Provider> datapackLookup = datapackProvider.getRegistryProvider();

        BlockTagsProvider blockTagsProvider = generator.addProvider(
                includeServer, new MycelialBlockTagsProvider(output, lookupProvider, existingFileHelper));
        generator.addProvider(
                includeServer,
                new MycelialItemTagsProvider(
                        output, lookupProvider, blockTagsProvider.contentsGetter(), existingFileHelper));
        generator.addProvider(
                includeServer, new MycelialEntityTypeTagsProvider(output, lookupProvider, existingFileHelper));
        generator.addProvider(includeServer, new MycelialBiomeTagsProvider(output, datapackLookup, existingFileHelper));
        generator.addProvider(
                includeServer, new MycelialStructureTagsProvider(output, datapackLookup, existingFileHelper));
        generator.addProvider(
                includeServer, new MycelialDamageTypeTagsProvider(output, datapackLookup, existingFileHelper));
        generator.addProvider(
                includeServer, new MycelialEnchantmentTagsProvider(output, datapackLookup, existingFileHelper));

        generator.addProvider(includeServer, new MycelialRecipeProvider(output, lookupProvider));
        generator.addProvider(
                includeServer,
                new AdvancementProvider(
                        output, lookupProvider, existingFileHelper, List.of(new MycelialAdvancementProvider())));

        generator.addProvider(
                includeServer,
                new LootTableProvider(
                        output,
                        Set.of(),
                        List.of(
                                new LootTableProvider.SubProviderEntry(
                                        MycelialBlockLootSubProvider::new, LootContextParamSets.BLOCK),
                                new LootTableProvider.SubProviderEntry(
                                        unused -> MycelialBlockLootSubProvider.reclaimedBloomSubProvider(),
                                        LootContextParamSets.BLOCK),
                                new LootTableProvider.SubProviderEntry(
                                        MycelialEntityLootSubProvider::new, LootContextParamSets.ENTITY),
                                new LootTableProvider.SubProviderEntry(
                                        MycelialChestLootSubProvider::new, LootContextParamSets.CHEST),
                                new LootTableProvider.SubProviderEntry(
                                        MycelialGameplayLootSubProvider::new, LootContextParamSets.GIFT)),
                        datapackLookup));

        generator.addProvider(includeServer, new MycelialDataMapProvider(output, datapackLookup));
        generator.addProvider(includeServer, new MycelialGlobalLootModifierProvider(output, lookupProvider));
    }

    private static void registerClientProviders(
            DataGenerator generator,
            PackOutput output,
            CompletableFuture<HolderLookup.Provider> lookupProvider,
            ExistingFileHelper existingFileHelper,
            boolean includeClient) {
        generator.addProvider(
                includeClient, new MycelialSpriteSourceProvider(output, lookupProvider, existingFileHelper));
        generator.addProvider(includeClient, new MycelialBlockStateProvider(output, existingFileHelper));
        generator.addProvider(includeClient, new MycelialItemModelProvider(output, existingFileHelper));
    }
}
