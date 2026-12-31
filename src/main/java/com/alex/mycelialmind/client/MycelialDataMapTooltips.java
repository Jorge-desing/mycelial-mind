package com.alex.mycelialmind.client;

import com.alex.mycelialmind.registry.ModDataMaps;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Appends live synchronized NeoForge {@code DataMapType} values ({@code pylon_fuel},
 * {@code turret_ammo}, {@code symbiotic_nutrient}, and {@code outbreak_substrate}) to tooltips on Shift.
 */
public final class MycelialDataMapTooltips {
    private MycelialDataMapTooltips() {}

    @SuppressWarnings("deprecation")
    public static void onItemTooltip(ItemTooltipEvent event) {
        if (!Screen.hasShiftDown()) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) {
            return;
        }
        var holder = BuiltInRegistries.ITEM.wrapAsHolder(stack.getItem());
        ModDataMaps.PylonFuelData pylonFuel = holder.getData(ModDataMaps.PYLON_FUEL);
        ModDataMaps.TurretAmmoData turretAmmo = holder.getData(ModDataMaps.TURRET_AMMO);
        ModDataMaps.SymbioticNutrientData nutrient = holder.getData(ModDataMaps.SYMBIOTIC_NUTRIENT);

        if (pylonFuel != null && pylonFuel.chargeRestore() > 0) {
            event.getToolTip()
                    .add(Component.translatable("tooltip.mycelialmind.datamap.pylon_fuel", pylonFuel.chargeRestore())
                            .withStyle(ChatFormatting.AQUA));
        }
        if (turretAmmo != null && turretAmmo.ammoRestore() > 0) {
            event.getToolTip()
                    .add(Component.translatable("tooltip.mycelialmind.datamap.turret_ammo", turretAmmo.ammoRestore())
                            .withStyle(ChatFormatting.GOLD));
        }
        if (nutrient != null && nutrient.stabilityRestore() > 0) {
            event.getToolTip()
                    .add(Component.translatable(
                                    "tooltip.mycelialmind.datamap.symbiotic_nutrient", nutrient.stabilityRestore())
                            .withStyle(ChatFormatting.GREEN));
        }
        if (stack.getItem() instanceof BlockItem blockItem) {
            var blockHolder = BuiltInRegistries.BLOCK.wrapAsHolder(blockItem.getBlock());
            ModDataMaps.OutbreakSubstrateData substrate = blockHolder.getData(ModDataMaps.OUTBREAK_SUBSTRATE);
            if (substrate != null) {
                if (!substrate.replaceable() || substrate.growthMultiplier() <= 0.0F) {
                    event.getToolTip()
                            .add(Component.translatable("tooltip.mycelialmind.datamap.substrate_barrier")
                                    .withStyle(ChatFormatting.AQUA));
                } else {
                    event.getToolTip()
                            .add(Component.translatable(
                                            "tooltip.mycelialmind.datamap.substrate_profile",
                                            Math.round(substrate.porosity() * 100.0F),
                                            Math.round(substrate.moistureRetention() * 100.0F),
                                            String.format(java.util.Locale.ROOT, "%.1f", substrate.nutrientYield()))
                                    .withStyle(
                                            substrate.moistureRetention() >= 0.75F
                                                    ? ChatFormatting.DARK_AQUA
                                                    : (substrate.moistureRetention() <= 0.20F
                                                            ? ChatFormatting.GOLD
                                                            : ChatFormatting.GRAY)));
                }
            }
        }
    }
}
