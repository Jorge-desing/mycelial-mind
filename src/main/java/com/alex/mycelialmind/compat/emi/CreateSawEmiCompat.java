package com.alex.mycelialmind.compat.emi;

import com.alex.mycelialmind.MycelialMind;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.neoforged.fml.ModList;

/** Shows our stonecutting recipes on Create's saw when no Create-EMI bridge is present. */
final class CreateSawEmiCompat {
    private static final List<String> RECIPE_IDS = List.of(
            "stonecut_mycelial_stone_to_arch_brick",
            "stonecut_chitin_plate_to_lattice",
            "stonecut_arch_brick_to_chitin_pillar");

    private CreateSawEmiCompat() {}

    static void register(EmiRegistry registry) {
        ModList mods = ModList.get();
        if (!mods.isLoaded("create") || mods.isLoaded("jei") || mods.isLoaded("emicreatecompat")) {
            return;
        }
        if (!stonecuttingEnabled()) {
            return;
        }
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        var saw = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("create", "mechanical_saw"));
        var category = new EmiRecipeCategory(
                ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "create_saw"), EmiStack.of(saw));
        registry.addCategory(category);
        registry.addWorkstation(category, EmiStack.of(saw));
        for (String path : RECIPE_IDS) {
            var id = ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, path);
            registry.getRecipeManager().byKey(id).ifPresent(holder -> {
                if (holder.value() instanceof StonecutterRecipe recipe) {
                    registry.addRecipe(new SawRecipe(category, id, recipe, level.registryAccess()));
                }
            });
        }
    }

    private static boolean stonecuttingEnabled() {
        try {
            Class<?> configs = Class.forName("com.simibubi.create.infrastructure.config.AllConfigs");
            Object server = configs.getMethod("server").invoke(null);
            Object recipes = server.getClass().getField("recipes").get(server);
            Object option =
                    recipes.getClass().getField("allowStonecuttingOnSaw").get(recipes);
            return Boolean.TRUE.equals(option.getClass().getMethod("get").invoke(option));
        } catch (ReflectiveOperationException | LinkageError exception) {
            MycelialMind.LOGGER.warn("Unable to read Create's saw recipe setting", exception);
            return false;
        }
    }

    private static final class SawRecipe extends BasicEmiRecipe {
        private SawRecipe(
                EmiRecipeCategory category,
                ResourceLocation sourceId,
                StonecutterRecipe recipe,
                net.minecraft.core.HolderLookup.Provider registries) {
            super(
                    category,
                    ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "/create_saw/" + sourceId.getPath()),
                    90,
                    30);
            inputs = List.of(EmiIngredient.of(recipe.getIngredients().getFirst()));
            outputs = List.of(EmiStack.of(recipe.getResultItem(registries)));
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addSlot(inputs.getFirst(), 4, 5);
            widgets.addTexture(EmiTexture.EMPTY_ARROW, 31, 6);
            widgets.addSlot(outputs.getFirst(), 63, 1).large(true).recipeContext(this);
        }
    }
}
