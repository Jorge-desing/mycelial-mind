package com.alex.mycelialmind.datagen;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.hive.ProgressionGoalEngine;
import com.alex.mycelialmind.recipe.DataMapEntryIngredient;
import com.alex.mycelialmind.recipe.MycelialConfigCondition;
import com.alex.mycelialmind.recipe.SynapticSynthesisRecipe;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModItems;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.data.recipes.SimpleCookingRecipeBuilder;
import net.minecraft.data.recipes.SingleItemRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.conditions.IConditionBuilder;

/**
 * Generates all 59 Mycelial Mind recipes (44 crafting, smelting, smoking, blasting, and
 * stonecutting recipes plus 15 synaptic synthesis recipes) along with standard recipe-book
 * unlock advancements.
 * <p>
 * Note: optional Farmer's Delight integration ({@code compat/farmersdelight/cutting_tendrils.json})
 * remains in static resources because its third-party {@code farmersdelight:cutting} serializer
 * is not on the compile classpath.
 */
public final class MycelialRecipeProvider extends RecipeProvider implements IConditionBuilder {
    public MycelialRecipeProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    private static ResourceLocation modId(String path) {
        return ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, path);
    }

    @Override
    protected void buildRecipes(RecipeOutput output, HolderLookup.Provider holderLookup) {
        buildEarlyProgressionRecipes(output);
        buildArmorAndArsenalRecipes(output);
        buildEndgameAndDiplomacyRecipes(output);
        buildSinkholeAndConstructionRecipes(output);
        buildCookingAndStonecuttingRecipes(output);
        buildSynapticSynthesisRecipes(output);
    }

    private static void buildEarlyProgressionRecipes(RecipeOutput output) {
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.BIO_SCANNER.get())
                .pattern(" R ")
                .pattern("ICI")
                .pattern(" S ")
                .define('R', Items.REDSTONE)
                .define('I', Items.COPPER_INGOT)
                .define('C', Items.COMPASS)
                .define('S', ModItems.LATENT_SPORE.get())
                .unlockedBy(getHasName(ModItems.LATENT_SPORE.get()), has(ModItems.LATENT_SPORE.get()))
                .save(output, modId("bio_scanner"));

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.MYCELIAL_CODEX.get())
                .requires(Items.BOOK)
                .requires(ModItems.LATENT_SPORE.get())
                .requires(ModItems.MYCELIAL_BIOMASS.get())
                .unlockedBy(getHasName(ModItems.MYCELIAL_BIOMASS.get()), has(ModItems.MYCELIAL_BIOMASS.get()))
                .save(output, modId("mycelial_codex"));

        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.BIO_EXTRACTOR.get())
                .pattern(" A ")
                .pattern("IBI")
                .pattern(" S ")
                .define('A', Items.AMETHYST_SHARD)
                .define('I', Items.IRON_INGOT)
                .define('B', ModItems.MYCELIAL_BIOMASS.get())
                .define('S', Items.STICK)
                .unlockedBy(getHasName(ModItems.MYCELIAL_BIOMASS.get()), has(ModItems.MYCELIAL_BIOMASS.get()))
                .save(output, modId("bio_extractor"));

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModBlocks.SYNAPTIC_RESEARCH_BENCH.get())
                .pattern("ASA")
                .pattern("ICI")
                .pattern("BBB")
                .define('A', Items.AMETHYST_SHARD)
                .define('S', ModItems.MYCELIAL_BIOMASS.get())
                .define('I', Items.IRON_INGOT)
                .define('C', Items.CRAFTING_TABLE)
                .define('B', ModItems.CHITIN_PLATE.get())
                .unlockedBy(getHasName(ModItems.MYCELIAL_BIOMASS.get()), has(ModItems.MYCELIAL_BIOMASS.get()))
                .save(output, modId("synaptic_research_bench"));

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.SPORE_ANTIDOTE.get())
                .requires(Items.GLASS_BOTTLE)
                .requires(ModItems.LATENT_SPORE.get())
                .requires(Items.SUGAR)
                .unlockedBy(getHasName(ModItems.MYCELIAL_BIOMASS.get()), has(ModItems.MYCELIAL_BIOMASS.get()))
                .save(output, modId("spore_antidote"));

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.CONCENTRATED_ANTIDOTE.get())
                .requires(ModItems.SPORE_ANTIDOTE.get())
                .requires(ModItems.LATENT_SPORE.get())
                .requires(Items.AMETHYST_SHARD)
                .requires(ModItems.MYCELIAL_BIOMASS.get())
                .requires(Items.GLOWSTONE_DUST)
                .unlockedBy(getHasName(ModItems.LATENT_SPORE.get()), has(ModItems.LATENT_SPORE.get()))
                .save(output, modId("concentrated_antidote"));

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.CONCENTRATED_ANTIDOTE.get())
                .requires(ModItems.ROOT_SAP_VIAL.get())
                .requires(ModItems.LATENT_SPORE.get())
                .requires(ModItems.MYCELIAL_BIOMASS.get())
                .unlockedBy(getHasName(ModItems.ROOT_SAP_VIAL.get()), has(ModItems.ROOT_SAP_VIAL.get()))
                .save(output, modId("spore_antidote_from_root_sap"));

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.CONCENTRATED_ANTIDOTE.get())
                .requires(ModItems.SPORE_ANTIDOTE.get())
                .requires(new DataMapEntryIngredient(DataMapEntryIngredient.MAP_PYLON_FUEL, 20).toVanilla())
                .unlockedBy(getHasName(ModItems.SPORE_ANTIDOTE.get()), has(ModItems.SPORE_ANTIDOTE.get()))
                .save(
                        output.withConditions(new MycelialConfigCondition("fe_integration")),
                        modId("concentrated_antidote_from_pylon_fuel"));

        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.PURIFIER_GRENADE.get())
                .pattern(" A ")
                .pattern("LGL")
                .pattern("GBG")
                .define('A', Items.AMETHYST_SHARD)
                .define('L', ModItems.LATENT_SPORE.get())
                .define('G', Items.GUNPOWDER)
                .define('B', ModItems.MYCELIAL_BIOMASS.get())
                .unlockedBy(getHasName(ModItems.MYCELIAL_BIOMASS.get()), has(ModItems.MYCELIAL_BIOMASS.get()))
                .save(output, modId("purifier_grenade"));

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModBlocks.PURIFICATION_PYLON.get())
                .pattern(" A ")
                .pattern("CSC")
                .pattern("BBB")
                .define('A', Items.AMETHYST_SHARD)
                .define('C', ModItems.CHITIN_PLATE.get())
                .define('S', ModItems.SYNAPTIC_CORE.get())
                .define('B', Items.POLISHED_DEEPSLATE)
                .unlockedBy(getHasName(ModItems.CHITIN_PLATE.get()), has(ModItems.CHITIN_PLATE.get()))
                .save(output, modId("purification_pylon"));

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModBlocks.PURIFICATION_TURRET.get())
                .pattern(" A ")
                .pattern("ILI")
                .pattern(" P ")
                .define('A', Items.AMETHYST_SHARD)
                .define('I', Items.IRON_INGOT)
                .define('L', ModItems.NEUTRALIZING_SPORE_LAUNCHER.get())
                .define('P', ModBlocks.PURIFICATION_PYLON.get())
                .unlockedBy(getHasName(ModItems.SYNAPTIC_CORE.get()), has(ModItems.SYNAPTIC_CORE.get()))
                .save(output, modId("purification_turret"));
    }

    private static void buildArmorAndArsenalRecipes(RecipeOutput output) {
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.CHITIN_HELMET.get())
                .pattern("CCC")
                .pattern("CAC")
                .define('C', ModItems.CHITIN_PLATE.get())
                .define('A', Items.AMETHYST_SHARD)
                .unlockedBy(getHasName(ModItems.CHITIN_PLATE.get()), has(ModItems.CHITIN_PLATE.get()))
                .save(output, modId("chitin_helmet"));

        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.CHITIN_CHESTPLATE.get())
                .pattern("C C")
                .pattern("CSC")
                .pattern("CCC")
                .define('C', ModItems.CHITIN_PLATE.get())
                .define('S', ModItems.SYNAPTIC_CORE.get())
                .unlockedBy(getHasName(ModItems.CHITIN_PLATE.get()), has(ModItems.CHITIN_PLATE.get()))
                .save(output, modId("chitin_chestplate"));

        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.CHITIN_LEGGINGS.get())
                .pattern("CCC")
                .pattern("CIC")
                .pattern("C C")
                .define('C', ModItems.CHITIN_PLATE.get())
                .define('I', Items.IRON_INGOT)
                .unlockedBy(getHasName(ModItems.CHITIN_PLATE.get()), has(ModItems.CHITIN_PLATE.get()))
                .save(output, modId("chitin_leggings"));

        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.CHITIN_BOOTS.get())
                .pattern("C C")
                .pattern("CLC")
                .define('C', ModItems.CHITIN_PLATE.get())
                .define('L', Items.LEATHER)
                .unlockedBy(getHasName(ModItems.CHITIN_PLATE.get()), has(ModItems.CHITIN_PLATE.get()))
                .save(output, modId("chitin_boots"));

        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.ENZYME_LANCE.get())
                .pattern(" CS")
                .pattern("CSC")
                .pattern("II ")
                .define('C', ModItems.CHITIN_PLATE.get())
                .define('S', ModItems.LATENT_SPORE.get())
                .define('I', Items.IRON_INGOT)
                .unlockedBy(getHasName(ModItems.CHITIN_PLATE.get()), has(ModItems.CHITIN_PLATE.get()))
                .save(output, modId("enzyme_lance"));

        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.NEUTRALIZING_SPORE_LAUNCHER.get())
                .pattern("LSL")
                .pattern(" C ")
                .pattern(" B ")
                .define('L', ModItems.LATENT_SPORE.get())
                .define('S', ModItems.SYNAPTIC_CORE.get())
                .define('C', ModItems.CHITIN_PLATE.get())
                .define('B', Items.AMETHYST_SHARD)
                .unlockedBy(getHasName(ModItems.CHITIN_PLATE.get()), has(ModItems.CHITIN_PLATE.get()))
                .save(output, modId("neutralizing_spore_launcher"));

        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.SYMBIOTIC_BLADE.get())
                .pattern(" H ")
                .pattern(" C ")
                .pattern(" D ")
                .define('H', ModItems.HIVE_HEART.get())
                .define('C', ModItems.CHITIN_PLATE.get())
                .define('D', Items.DIAMOND_SWORD)
                .unlockedBy(getHasName(ModItems.HIVE_HEART.get()), has(ModItems.HIVE_HEART.get()))
                .save(output, modId("symbiotic_blade"));
    }

    private static void buildEndgameAndDiplomacyRecipes(RecipeOutput output) {
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.SYNAPTIC_SUPPRESSOR.get())
                .pattern(" S ")
                .pattern("PHP")
                .pattern(" D ")
                .define('S', ModItems.SYNAPTIC_CORE.get())
                .define('P', ModBlocks.PURIFICATION_PYLON.get())
                .define('H', ModItems.HIVE_HEART.get())
                .define('D', Items.DIAMOND)
                .unlockedBy(getHasName(ModItems.HIVE_HEART.get()), has(ModItems.HIVE_HEART.get()))
                .save(output, modId("synaptic_suppressor"));

        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.RIFT_CATALYST.get())
                .pattern(" E ")
                .pattern("SHS")
                .pattern(" C ")
                .define('E', Items.ENDER_PEARL)
                .define('C', ModItems.CHITIN_PLATE.get())
                .define('H', ModItems.HIVE_HEART.get())
                .define('S', ModItems.SYNAPTIC_CORE.get())
                .unlockedBy(getHasName(ModItems.HIVE_HEART.get()), has(ModItems.HIVE_HEART.get()))
                .save(output, modId("rift_catalyst"));

        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.OVERMIND_CROWN.get())
                .pattern(" O ")
                .pattern("DHD")
                .pattern(" S ")
                .define('O', ModItems.OVERMIND_ESSENCE.get())
                .define('D', Items.DIAMOND)
                .define('H', ModItems.HIVE_HEART.get())
                .define('S', ModItems.SYNAPTIC_CORE.get())
                .unlockedBy(getHasName(ModItems.HIVE_HEART.get()), has(ModItems.HIVE_HEART.get()))
                .save(output, modId("overmind_crown"));

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.PURIFIER_DRONE_CORE.get())
                .pattern(" G ")
                .pattern("CPC")
                .pattern(" S ")
                .define('G', Items.GOLD_INGOT)
                .define('C', ModItems.CHITIN_PLATE.get())
                .define('P', ModBlocks.PURIFICATION_PYLON.get())
                .define('S', ModItems.SYNAPTIC_CORE.get())
                .unlockedBy(getHasName(ModItems.SYNAPTIC_CORE.get()), has(ModItems.SYNAPTIC_CORE.get()))
                .save(output, modId("purifier_drone_core"));

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.TIDE_BEACON.get())
                .requires(ModItems.TIDE_BEACON.get())
                .requires(ModItems.SYNAPTIC_CORE.get())
                .requires(ModItems.CHITIN_PLATE.get())
                .requires(ModItems.CHITIN_PLATE.get())
                .requires(Items.AMETHYST_SHARD)
                .unlockedBy(getHasName(ModItems.SYNAPTIC_CORE.get()), has(ModItems.SYNAPTIC_CORE.get()))
                .save(output, modId("tide_beacon_recharge"));

        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.SYNAPTIC_GRAFT.get())
                .pattern(" E ")
                .pattern("CSC")
                .pattern(" L ")
                .define('E', ModItems.NEURAL_ECHO_CORE.get())
                .define('S', ModItems.SYNAPTIC_CORE.get())
                .define('C', Items.COPPER_INGOT)
                .define('L', ModItems.LATENT_SPORE.get())
                .unlockedBy(getHasName(ModItems.SYNAPTIC_CORE.get()), has(ModItems.SYNAPTIC_CORE.get()))
                .save(output, modId("synaptic_graft"));

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.NEURAL_ECHO_DECOY.get(), 2)
                .pattern(" L ")
                .pattern("CEC")
                .pattern(" L ")
                .define('E', ModItems.NEURAL_ECHO_CORE.get())
                .define('C', Items.COPPER_INGOT)
                .define('L', ModItems.LATENT_SPORE.get())
                .unlockedBy(getHasName(ModItems.MYCELIAL_BIOMASS.get()), has(ModItems.MYCELIAL_BIOMASS.get()))
                .save(output, modId("neural_echo_decoy"));

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.TRUCE_PHEROMONE.get())
                .requires(ModItems.MYCELIAL_BIOMASS.get())
                .requires(ModItems.LATENT_SPORE.get())
                .requires(Items.GLASS_BOTTLE)
                .requires(Items.FERMENTED_SPIDER_EYE)
                .requires(Items.AMETHYST_SHARD)
                .unlockedBy(getHasName(ModItems.MYCELIAL_BIOMASS.get()), has(ModItems.MYCELIAL_BIOMASS.get()))
                .save(output, modId("truce_pheromone"));

        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.SCHISM_INJECTOR.get())
                .pattern(" L ")
                .pattern("CEC")
                .pattern(" B ")
                .define('L', ModItems.LATENT_SPORE.get())
                .define('C', ModItems.CHITIN_PLATE.get())
                .define('E', ModItems.NEURAL_ECHO_CORE.get())
                .define('B', Items.BLAZE_POWDER)
                .unlockedBy(getHasName(ModItems.LATENT_SPORE.get()), has(ModItems.LATENT_SPORE.get()))
                .save(output, modId("schism_injector"));

        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.QUORUM_SEAL.get())
                .pattern(" C ")
                .pattern("ESA")
                .pattern(" C ")
                .define('C', ModItems.CHITIN_PLATE.get())
                .define('E', ModItems.NEURAL_ECHO_CORE.get())
                .define('S', ModItems.SYNAPTIC_CORE.get())
                .define('A', Items.AMETHYST_SHARD)
                .unlockedBy(getHasName(ModItems.SYNAPTIC_CORE.get()), has(ModItems.SYNAPTIC_CORE.get()))
                .save(output, modId("quorum_seal"));

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.CHIMERA_OVUM.get())
                .pattern(" B ")
                .pattern("GEG")
                .pattern(" S ")
                .define('B', ModItems.MYCELIAL_BIOMASS.get())
                .define('G', ModItems.GENETIC_SAMPLE.get())
                .define('E', ModItems.NEURAL_ECHO_CORE.get())
                .define('S', ModItems.SYNAPTIC_CORE.get())
                .unlockedBy(getHasName(ModItems.SYNAPTIC_CORE.get()), has(ModItems.SYNAPTIC_CORE.get()))
                .save(output, modId("chimera_ovum"));

        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.FALSE_ENGRAM_INJECTOR.get())
                .pattern(" V ")
                .pattern("CVC")
                .pattern(" L ")
                .define('V', ModItems.VOLATILE_ENGRAM.get())
                .define('C', Items.COPPER_INGOT)
                .define('L', ModItems.LATENT_SPORE.get())
                .unlockedBy(getHasName(ModItems.LATENT_SPORE.get()), has(ModItems.LATENT_SPORE.get()))
                .save(output, modId("false_engram_injector"));

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModBlocks.SOVEREIGN_NEXUS.get())
                .pattern("OCO")
                .pattern("HSN")
                .pattern("CPC")
                .define('O', ModItems.OVERMIND_ESSENCE.get())
                .define('C', ModItems.CHITIN_PLATE.get())
                .define('H', ModItems.HIVE_HEART.get())
                .define('S', ModBlocks.SYMBIOTIC_NODE.get())
                .define('N', ModItems.NEURAL_ECHO_CORE.get())
                .define('P', ModBlocks.PURIFICATION_PYLON.get())
                .unlockedBy(getHasName(ModItems.HIVE_HEART.get()), has(ModItems.HIVE_HEART.get()))
                .save(output, modId("sovereign_nexus"));

        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.SOVEREIGN_COMMAND_STAFF.get())
                .pattern(" OG")
                .pattern(" NO")
                .pattern("C  ")
                .define('O', ModItems.OVERMIND_ESSENCE.get())
                .define('G', ModItems.SYNAPTIC_GRAFT.get())
                .define('N', ModItems.NEURAL_ECHO_CORE.get())
                .define('C', ModItems.CHITIN_PLATE.get())
                .unlockedBy(getHasName(ModItems.OVERMIND_ESSENCE.get()), has(ModItems.OVERMIND_ESSENCE.get()))
                .save(output, modId("sovereign_command_staff"));
    }

    private static void buildSinkholeAndConstructionRecipes(RecipeOutput output) {
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.REINFORCED_BIO_BARRIER.get(), 2)
                .pattern("CPC")
                .pattern("PDP")
                .pattern("CPC")
                .define('C', ModItems.CHITIN_PLATE.get())
                .define('P', Items.OBSIDIAN)
                .define('D', ModItems.MYCELIAL_BIOMASS.get())
                .unlockedBy(getHasName(ModItems.CHITIN_PLATE.get()), has(ModItems.CHITIN_PLATE.get()))
                .save(output, modId("reinforced_bio_barrier"));

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.LUMINESCENT_AMBER_VEIN.get())
                .pattern("MLM")
                .pattern("GSG")
                .pattern("MLM")
                .define('M', ModBlocks.MYCELIAL_STONE.get())
                .define('L', ModItems.LATENT_SPORE.get())
                .define('G', Items.GLOWSTONE_DUST)
                .define('S', ModItems.SYNAPTIC_CORE.get())
                .unlockedBy(getHasName(ModItems.SYNAPTIC_CORE.get()), has(ModItems.SYNAPTIC_CORE.get()))
                .save(output, modId("luminescent_amber_vein"));

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.ROOT_CAP_SHELF.get(), 2)
                .pattern("CMC")
                .pattern(" B ")
                .define('C', ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.get())
                .define('M', ModItems.CANOPY_MEMBRANE.get())
                .define('B', ModItems.MYCELIAL_BIOMASS.get())
                .unlockedBy(getHasName(ModItems.CANOPY_MEMBRANE.get()), has(ModItems.CANOPY_MEMBRANE.get()))
                .save(output, modId("root_cap_shelf"));

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModBlocks.SPORE_UPDRAFT_VENT.get())
                .pattern(" M ")
                .pattern("RVR")
                .pattern("SMS")
                .define('M', ModItems.CANOPY_MEMBRANE.get())
                .define('R', ModItems.ROOT_HEART_RESIN.get())
                .define('V', ModBlocks.SPORE_VENT.get())
                .define('S', ModBlocks.MYCELIAL_STONE.get())
                .unlockedBy(getHasName(ModItems.ROOT_HEART_RESIN.get()), has(ModItems.ROOT_HEART_RESIN.get()))
                .save(output, modId("spore_updraft_vent"));
    }

    private static void buildCookingAndStonecuttingRecipes(RecipeOutput output) {
        saveCooking(
                output,
                SimpleCookingRecipeBuilder.smelting(
                        Ingredient.of(ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.get()),
                        RecipeCategory.MISC,
                        ModItems.LATENT_SPORE.get(),
                        0.15F,
                        200),
                ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.get(),
                "smelt_cap_to_latent_spore");

        saveCooking(
                output,
                SimpleCookingRecipeBuilder.smoking(
                        Ingredient.of(ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.get()),
                        RecipeCategory.MISC,
                        ModItems.LATENT_SPORE.get(),
                        0.15F,
                        100),
                ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.get(),
                "smoke_cap_to_latent_spore");

        saveCooking(
                output,
                SimpleCookingRecipeBuilder.smelting(
                        Ingredient.of(ModBlocks.CREEPING_MYCELIUM.get()),
                        RecipeCategory.BUILDING_BLOCKS,
                        ModBlocks.MYCELIAL_STONE.get(),
                        0.10F,
                        200),
                ModBlocks.CREEPING_MYCELIUM.get(),
                "smelt_creeping_mycelium_to_stone");

        saveCooking(
                output,
                SimpleCookingRecipeBuilder.smelting(
                        Ingredient.of(ModBlocks.ANTIBODY_CYST.get()),
                        RecipeCategory.MISC,
                        ModItems.CHITIN_PLATE.get(),
                        0.20F,
                        200),
                ModBlocks.ANTIBODY_CYST.get(),
                "smelt_cyst_to_chitin_plate");

        saveCooking(
                output,
                SimpleCookingRecipeBuilder.blasting(
                        Ingredient.of(ModBlocks.ANTIBODY_CYST.get()),
                        RecipeCategory.MISC,
                        ModItems.CHITIN_PLATE.get(),
                        0.20F,
                        100),
                ModBlocks.ANTIBODY_CYST.get(),
                "blast_cyst_to_chitin_plate");

        saveStonecutting(
                output,
                ModBlocks.MYCELIAL_STONE.get(),
                ModBlocks.MYCELIAL_ARCH_BRICK.get(),
                "stonecut_mycelial_stone_to_arch_brick");
        saveStonecutting(
                output,
                ModBlocks.REINFORCED_BIO_BARRIER.get(),
                ModBlocks.CHITIN_PILLAR.get(),
                "stonecut_arch_brick_to_chitin_pillar");
        saveStonecutting(
                output,
                ModItems.CHITIN_PLATE.get(),
                ModBlocks.BIO_CHITIN_LATTICE.get(),
                "stonecut_chitin_plate_to_lattice");
    }

    private static void saveCooking(
            RecipeOutput output, SimpleCookingRecipeBuilder builder, ItemLike unlockItem, String id) {
        builder.unlockedBy(getHasName(unlockItem), has(unlockItem)).save(output, modId(id));
    }

    private static void saveStonecutting(RecipeOutput output, ItemLike input, ItemLike result, String id) {
        SingleItemRecipeBuilder.stonecutting(Ingredient.of(input), RecipeCategory.BUILDING_BLOCKS, result)
                .unlockedBy(getHasName(input), has(input))
                .save(output, modId(id));
    }

    private static void buildSynapticSynthesisRecipes(RecipeOutput output) {
        saveSynaptic(
                output,
                "symbiotic_mutagen",
                Ingredient.of(ModItems.GENETIC_SAMPLE.get()),
                Ingredient.of(ModItems.MYCELIAL_BIOMASS.get()),
                Ingredient.of(ModItems.SYNAPTIC_CORE.get()),
                new ItemStack(ModItems.SYMBIOTIC_MUTAGEN.get(), 1),
                true,
                true,
                0,
                SynapticSynthesisRecipe.GATING_MUTAGEN_OR_SERUM,
                "awakened",
                2,
                -1);

        saveSynaptic(
                output,
                "counter_serum",
                Ingredient.of(ModItems.GENETIC_SAMPLE.get()),
                Ingredient.of(ModItems.LATENT_SPORE.get()),
                Ingredient.of(ModItems.PURIFIER_GRENADE.get(), Items.AMETHYST_SHARD),
                new ItemStack(ModItems.COUNTER_SERUM.get(), 1),
                true,
                true,
                1,
                SynapticSynthesisRecipe.GATING_MUTAGEN_OR_SERUM,
                "awakened",
                2,
                -1);

        saveSynaptic(
                output,
                "concentrated_antidote",
                Ingredient.of(ModItems.SPORE_ANTIDOTE.get()),
                Ingredient.of(ModItems.LATENT_SPORE.get()),
                Ingredient.of(Items.AMETHYST_SHARD),
                new ItemStack(ModItems.CONCENTRATED_ANTIDOTE.get(), 1),
                false,
                false,
                1,
                SynapticSynthesisRecipe.GATING_NONE,
                "dormant",
                1,
                -1);

        saveSynaptic(
                output,
                "chimera_ovum",
                Ingredient.of(ModItems.GENETIC_SAMPLE.get()),
                Ingredient.of(ModItems.MYCELIAL_BIOMASS.get()),
                Ingredient.of(ModItems.NEURAL_ECHO_CORE.get()),
                new ItemStack(ModItems.CHIMERA_OVUM.get(), 1),
                true,
                false,
                0,
                SynapticSynthesisRecipe.GATING_CHIMERA_OVUM,
                "adaptive",
                3,
                -1);

        saveSynaptic(
                output,
                "resonant_sap_elixir",
                Ingredient.of(ModItems.ROOT_SAP_VIAL.get()),
                Ingredient.of(ModItems.MYCELIAL_BIOMASS.get()),
                Ingredient.of(ModItems.ROOT_HEART_RESIN.get()),
                new ItemStack(ModItems.RESONANT_SAP_ELIXIR.get(), 1),
                false,
                false,
                1,
                SynapticSynthesisRecipe.GATING_NONE,
                "dormant",
                1,
                -1);

        saveSynaptic(
                output,
                "secret_synaptic_core",
                Ingredient.of(ModItems.GENETIC_SAMPLE.get()),
                Ingredient.of(ModItems.MYCELIAL_BIOMASS.get()),
                Ingredient.of(Items.AMETHYST_SHARD),
                new ItemStack(ModItems.SYNAPTIC_CORE.get(), 1),
                true,
                false,
                0,
                SynapticSynthesisRecipe.GATING_ACT_OR_LAB,
                "awakened",
                2,
                ProgressionGoalEngine.SECRET_EXP_SYNAPTIC_CORE);

        saveSynaptic(
                output,
                "secret_truce_pheromone",
                Ingredient.of(ModItems.SPORE_ANTIDOTE.get()),
                Ingredient.of(ModItems.MYCELIAL_BIOMASS.get()),
                Ingredient.of(Items.AMETHYST_SHARD),
                new ItemStack(ModItems.TRUCE_PHEROMONE.get(), 2),
                false,
                false,
                1,
                SynapticSynthesisRecipe.GATING_NONE,
                "dormant",
                1,
                ProgressionGoalEngine.SECRET_EXP_TRUCE_PHEROMONE);

        saveSynaptic(
                output,
                "secret_volatile_engram",
                Ingredient.of(ModItems.GENETIC_SAMPLE.get()),
                Ingredient.of(ModItems.LATENT_SPORE.get()),
                Ingredient.of(ModItems.SYNAPTIC_CORE.get()),
                new ItemStack(ModItems.VOLATILE_ENGRAM.get(), 1),
                true,
                false,
                0,
                SynapticSynthesisRecipe.GATING_ACT_OR_LAB,
                "awakened",
                2,
                ProgressionGoalEngine.SECRET_EXP_VOLATILE_ENGRAM);

        saveSynaptic(
                output,
                "secret_neural_echo_core",
                Ingredient.of(ModItems.SPORE_ANTIDOTE.get()),
                Ingredient.of(ModItems.LATENT_SPORE.get()),
                Ingredient.of(ModItems.SYNAPTIC_CORE.get()),
                new ItemStack(ModItems.NEURAL_ECHO_CORE.get(), 1),
                false,
                false,
                0,
                SynapticSynthesisRecipe.GATING_ACT_OR_LAB,
                "adaptive",
                3,
                ProgressionGoalEngine.SECRET_EXP_NEURAL_ECHO);

        for (Map.Entry<String, ? extends ItemLike> bloom : List.of(
                Map.entry("bloom_duplication_base", ModBlocks.RECLAIMED_BLOOM.get()),
                Map.entry("bloom_duplication_melee", ModItems.RECLAIMED_BLOOM_MELEE.get()),
                Map.entry("bloom_duplication_projectile", ModItems.RECLAIMED_BLOOM_PROJECTILE.get()),
                Map.entry("bloom_duplication_fire", ModItems.RECLAIMED_BLOOM_FIRE.get()),
                Map.entry("bloom_duplication_explosion", ModItems.RECLAIMED_BLOOM_EXPLOSION.get()),
                Map.entry("bloom_duplication_magic", ModItems.RECLAIMED_BLOOM_MAGIC.get()))) {
            saveBloomDuplication(output, bloom.getKey(), bloom.getValue());
        }
    }

    private static void saveBloomDuplication(RecipeOutput output, String name, ItemLike bloomItem) {
        saveSynaptic(
                output,
                name,
                Ingredient.of(bloomItem),
                Ingredient.of(ModItems.MYCELIAL_BIOMASS.get()),
                Ingredient.EMPTY,
                new ItemStack(bloomItem, 2),
                false,
                false,
                0,
                SynapticSynthesisRecipe.GATING_BLOOM_DUPLICATION,
                "adaptive",
                2,
                -1);
    }

    private static void saveSynaptic(
            RecipeOutput output,
            String name,
            Ingredient sample,
            Ingredient biomass,
            Ingredient catalyst,
            ItemStack result,
            boolean requiresTypedSample,
            boolean copyTraitFromSample,
            int t3BonusCount,
            String gatingMode,
            String minAct,
            int minLabTier,
            int secretIndex) {
        SynapticSynthesisRecipe recipe = new SynapticSynthesisRecipe(
                sample,
                biomass,
                catalyst,
                result,
                requiresTypedSample,
                copyTraitFromSample,
                t3BonusCount,
                gatingMode,
                minAct,
                minLabTier,
                secretIndex);
        output.accept(modId("synaptic_synthesis/" + name), recipe, null);
    }
}
