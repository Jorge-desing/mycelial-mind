package com.alex.mycelialmind.registry;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.recipe.DataMapEntryIngredient;
import com.alex.mycelialmind.recipe.MycelialConfigCondition;
import com.alex.mycelialmind.recipe.SynapticSynthesisRecipe;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.common.crafting.IngredientType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Registers custom NeoForge RecipeTypes, RecipeSerializers, IngredientTypes, and ConditionSerializers.
 */
public final class ModRecipes {
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
            DeferredRegister.create(Registries.RECIPE_TYPE, MycelialMind.MODID);

    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, MycelialMind.MODID);

    public static final DeferredRegister<IngredientType<?>> INGREDIENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.INGREDIENT_TYPES, MycelialMind.MODID);

    public static final DeferredRegister<MapCodec<? extends ICondition>> CONDITION_CODECS =
            DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, MycelialMind.MODID);

    public static final DeferredHolder<RecipeType<?>, RecipeType<SynapticSynthesisRecipe>> SYNAPTIC_SYNTHESIS_TYPE =
            RECIPE_TYPES.register(
                    "synaptic_synthesis",
                    () -> RecipeType.simple(
                            ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "synaptic_synthesis")));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<SynapticSynthesisRecipe>>
            SYNAPTIC_SYNTHESIS_SERIALIZER =
                    RECIPE_SERIALIZERS.register("synaptic_synthesis", SynapticSynthesisRecipe.Serializer::new);

    public static final DeferredHolder<IngredientType<?>, IngredientType<DataMapEntryIngredient>>
            DATA_MAP_ENTRY_INGREDIENT = INGREDIENT_TYPES.register(
                    "data_map_entry", () -> new IngredientType<>(DataMapEntryIngredient.CODEC));

    public static final DeferredHolder<MapCodec<? extends ICondition>, MapCodec<MycelialConfigCondition>>
            CONFIG_FLAG_CONDITION = CONDITION_CODECS.register("config_flag", () -> MycelialConfigCondition.CODEC);

    private ModRecipes() {}

    public static void register(IEventBus modEventBus) {
        RECIPE_TYPES.register(modEventBus);
        RECIPE_SERIALIZERS.register(modEventBus);
        INGREDIENT_TYPES.register(modEventBus);
        CONDITION_CODECS.register(modEventBus);
    }
}
