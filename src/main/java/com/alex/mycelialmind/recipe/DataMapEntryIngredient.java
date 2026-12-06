package com.alex.mycelialmind.recipe;

import com.alex.mycelialmind.hive.AcquisitionDifficultyEngine;
import com.alex.mycelialmind.registry.ModDataMaps;
import com.alex.mycelialmind.registry.ModRecipes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.ICustomIngredient;
import net.neoforged.neoforge.common.crafting.IngredientType;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

/**
 * Custom NeoForge {@link ICustomIngredient} matching any {@link Item} registered in one of Mycelial Mind's
 * synced {@link ModDataMaps} ({@code pylon_fuel}, {@code turret_ammo}, or {@code symbiotic_nutrient}) whose
 * potency meets {@code minValue}. Automatically enumerates matching stacks for JEI/EMI and datapacks.
 */
public final class DataMapEntryIngredient implements ICustomIngredient {
    public static final String MAP_PYLON_FUEL = "pylon_fuel";
    public static final String MAP_TURRET_AMMO = "turret_ammo";
    public static final String MAP_SYMBIOTIC_NUTRIENT = "symbiotic_nutrient";
    private static final Set<String> VALID_MAPS = Set.of(MAP_PYLON_FUEL, MAP_TURRET_AMMO, MAP_SYMBIOTIC_NUTRIENT);

    public static final Codec<String> MAP_KIND_CODEC = Codec.STRING.comapFlatMap(
            raw -> {
                String norm = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
                return VALID_MAPS.contains(norm)
                        ? DataResult.success(norm)
                        : DataResult.error(() -> "Unknown Mycelial DataMap kind: " + raw);
            },
            s -> s);

    public static final MapCodec<DataMapEntryIngredient> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                    MAP_KIND_CODEC.fieldOf("map").forGetter(DataMapEntryIngredient::mapKind),
                    Codec.intRange(1, 1000).optionalFieldOf("min_value", 1).forGetter(DataMapEntryIngredient::minValue))
            .apply(instance, DataMapEntryIngredient::new));

    private final String mapKind;
    private final int minValue;

    public DataMapEntryIngredient(String mapKind, int minValue) {
        String normalized = mapKind == null ? MAP_PYLON_FUEL : mapKind.trim().toLowerCase(Locale.ROOT);
        if (!VALID_MAPS.contains(normalized)) {
            throw new IllegalArgumentException("Unknown DataMapEntryIngredient map kind: " + mapKind);
        }
        this.mapKind = normalized;
        this.minValue = Math.max(1, minValue);
    }

    public String mapKind() {
        return mapKind;
    }

    public int minValue() {
        return minValue;
    }

    @Override
    public boolean test(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return resolveValue(stack.getItem()) >= this.minValue;
    }

    @Override
    public Stream<ItemStack> getItems() {
        return BuiltInRegistries.ITEM
                .holders()
                .filter(holder -> resolveValue(holder) >= this.minValue)
                .map(holder -> new ItemStack(holder.value()));
    }

    @Override
    public boolean isSimple() {
        return true;
    }

    @Override
    public IngredientType<?> getType() {
        return ModRecipes.DATA_MAP_ENTRY_INGREDIENT.get();
    }

    private int resolveValue(Item item) {
        @SuppressWarnings("deprecation")
        Holder<Item> holder = BuiltInRegistries.ITEM.wrapAsHolder(item);
        return resolveValue(holder);
    }

    private int resolveValue(Holder<Item> holder) {
        return switch (this.mapKind) {
            case MAP_PYLON_FUEL -> {
                ModDataMaps.PylonFuelData data = holder.getData(ModDataMaps.PYLON_FUEL);
                if (data != null) {
                    yield data.chargeRestore();
                }
                if (hasAnyLoadedEntry(ModDataMaps.PYLON_FUEL)) {
                    yield 0;
                }
                yield AcquisitionDifficultyEngine.pylonRechargeAmount(
                        BuiltInRegistries.ITEM.getKey(holder.value()).getPath());
            }
            case MAP_TURRET_AMMO -> {
                ModDataMaps.TurretAmmoData data = holder.getData(ModDataMaps.TURRET_AMMO);
                if (data != null) {
                    yield data.ammoRestore();
                }
                if (hasAnyLoadedEntry(ModDataMaps.TURRET_AMMO)) {
                    yield 0;
                }
                yield AcquisitionDifficultyEngine.turretAmmoGain(
                        BuiltInRegistries.ITEM.getKey(holder.value()).getPath());
            }
            case MAP_SYMBIOTIC_NUTRIENT -> {
                ModDataMaps.SymbioticNutrientData data = holder.getData(ModDataMaps.SYMBIOTIC_NUTRIENT);
                if (data != null) {
                    yield data.stabilityRestore();
                }
                yield 0;
            }
            default -> 0;
        };
    }

    private static boolean hasAnyLoadedEntry(DataMapType<Item, ?> type) {
        return BuiltInRegistries.ITEM.holders().anyMatch(h -> h.getData(type) != null);
    }
}
