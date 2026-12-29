package com.alex.mycelialmind.datagen;

import com.alex.mycelialmind.hive.StimulusType;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModDamageTypes;
import com.alex.mycelialmind.registry.ModDataMaps;
import com.alex.mycelialmind.registry.ModItems;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.data.DataMapProvider;
import net.neoforged.neoforge.registries.datamaps.builtin.Compostable;
import net.neoforged.neoforge.registries.datamaps.builtin.FurnaceFuel;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;
import net.neoforged.neoforge.registries.datamaps.builtin.RaidHeroGift;

/** Generates NeoForge built-in and custom {@link com.alex.mycelialmind.registry.ModDataMaps} entries. */
public final class MycelialDataMapProvider extends DataMapProvider {
    public MycelialDataMapProvider(PackOutput packOutput, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        super(packOutput, lookupProvider);
    }

    @Override
    protected void gather(HolderLookup.Provider provider) {
        addCompostables();
        addFurnaceFuels();
        addRaidHeroGifts();
        addDamageStimuli();
        addSymbioticNutrients();
        addPylonFuel();
        addTurretAmmo();
        addOutbreakSubstrates();
    }

    private void addCompostables() {
        var compostables = builder(NeoForgeDataMaps.COMPOSTABLES);
        addCompostableBatch(
                compostables,
                0.65F,
                List.of(
                        ModItems.MYCELIAL_BIOMASS.getId(),
                        ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.getId(),
                        ModBlocks.SPORE_BULB.getId(),
                        ModBlocks.ROOT_SAP_MOSS.getId(),
                        ModItems.CANOPY_MEMBRANE.getId(),
                        ModBlocks.RECLAIMED_BLOOM.getId(),
                        ModItems.RECLAIMED_BLOOM_MELEE.getId(),
                        ModItems.RECLAIMED_BLOOM_PROJECTILE.getId(),
                        ModItems.RECLAIMED_BLOOM_FIRE.getId(),
                        ModItems.RECLAIMED_BLOOM_EXPLOSION.getId(),
                        ModItems.RECLAIMED_BLOOM_MAGIC.getId()));
        addCompostableBatch(
                compostables,
                0.50F,
                List.of(
                        ModItems.LATENT_SPORE.getId(),
                        ModBlocks.MYCELIAL_TENDRILS.getId(),
                        ModBlocks.ANTIBODY_CYST.getId(),
                        ModBlocks.ROOT_CAP_SHELF.getId()));
        compostables.add(ModItems.HYPHAL_VEIN.getId(), new Compostable(0.30F), false);
    }

    private static void addCompostableBatch(
            Builder<Compostable, net.minecraft.world.item.Item> builder, float chance, List<ResourceLocation> itemIds) {
        for (ResourceLocation itemId : itemIds) {
            builder.add(itemId, new Compostable(chance), false);
        }
    }

    private void addFurnaceFuels() {
        builder(NeoForgeDataMaps.FURNACE_FUELS)
                .add(ModItems.MYCELIAL_BIOMASS.getId(), new FurnaceFuel(400), false)
                .add(ModBlocks.LUMINESCENT_AMBER_VEIN.getId(), new FurnaceFuel(1200), false)
                .add(ModItems.VOLATILE_ENGRAM.getId(), new FurnaceFuel(1600), false)
                .add(ModItems.ROOT_HEART_RESIN.getId(), new FurnaceFuel(1600), false);
    }

    private void addRaidHeroGifts() {
        builder(NeoForgeDataMaps.RAID_HERO_GIFTS)
                .add(
                        ResourceLocation.withDefaultNamespace("cleric"),
                        new RaidHeroGift(MycelialGameplayLootSubProvider.CLERIC_MYCELIAL_GIFT),
                        false);
    }

    private void addDamageStimuli() {
        var stimulusBuilder = builder(ModDataMaps.DAMAGE_STIMULUS);
        for (ResourceKey<DamageType> damageType : ModDamageTypes.ALL) {
            stimulusBuilder.add(damageType, new ModDataMaps.DamageStimulusData(StimulusType.MAGIC, 1.0F), false);
        }
    }

    private void addSymbioticNutrients() {
        builder(ModDataMaps.SYMBIOTIC_NUTRIENT)
                .add(ModItems.MYCELIAL_BIOMASS.getId(), new ModDataMaps.SymbioticNutrientData(15), false)
                .add(ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.getId(), new ModDataMaps.SymbioticNutrientData(12), false)
                .add(ModBlocks.ROOT_SAP_MOSS.getId(), new ModDataMaps.SymbioticNutrientData(12), false)
                .add(ModBlocks.SPORE_BULB.getId(), new ModDataMaps.SymbioticNutrientData(10), false)
                .add(ModItems.LATENT_SPORE.getId(), new ModDataMaps.SymbioticNutrientData(8), false);
    }

    private void addPylonFuel() {
        builder(ModDataMaps.PYLON_FUEL)
                .add(BuiltInRegistries.ITEM.getKey(Items.AMETHYST_SHARD), new ModDataMaps.PylonFuelData(25), false)
                .add(ModItems.LATENT_SPORE.getId(), new ModDataMaps.PylonFuelData(15), false)
                .add(ModItems.MYCELIAL_BIOMASS.getId(), new ModDataMaps.PylonFuelData(10), false)
                .add(ModItems.SYNAPTIC_CORE.getId(), new ModDataMaps.PylonFuelData(100), false);
    }

    private void addTurretAmmo() {
        builder(ModDataMaps.TURRET_AMMO)
                .add(ModItems.LATENT_SPORE.getId(), new ModDataMaps.TurretAmmoData(16), false)
                .add(BuiltInRegistries.ITEM.getKey(Items.AMETHYST_SHARD), new ModDataMaps.TurretAmmoData(24), false)
                .add(ModItems.SPORE_ANTIDOTE.getId(), new ModDataMaps.TurretAmmoData(32), false)
                .add(ModItems.CONCENTRATED_ANTIDOTE.getId(), new ModDataMaps.TurretAmmoData(64), false);
    }

    private void addOutbreakSubstrates() {
        var substrates = builder(ModDataMaps.OUTBREAK_SUBSTRATE);
        addSubstrateBatch(
                substrates, List.of(Blocks.OBSIDIAN, Blocks.CRYING_OBSIDIAN, Blocks.REINFORCED_DEEPSLATE), false, 0.0F);
        addSubstrateBatch(
                substrates, List.of(Blocks.MOSS_BLOCK, Blocks.MUD, ModBlocks.MYCELIAL_STONE.get()), true, 1.5F);
        addSubstrateBatch(substrates, List.of(Blocks.DEEPSLATE, Blocks.TUFF), true, 0.75F);
    }

    private static void addSubstrateBatch(
            Builder<ModDataMaps.OutbreakSubstrateData, Block> builder,
            List<Block> blocks,
            boolean replaceable,
            float growthMultiplier) {
        ModDataMaps.OutbreakSubstrateData data = new ModDataMaps.OutbreakSubstrateData(replaceable, growthMultiplier);
        for (Block block : blocks) {
            builder.add(BuiltInRegistries.BLOCK.getKey(block), data, false);
        }
    }
}
