package com.alex.mycelialmind;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.alex.mycelialmind.client.DeepMyceliumSpecialEffects;
import com.alex.mycelialmind.client.MycelialItemDecorators;
import com.alex.mycelialmind.compat.vanilla.MycelialVanillaIntegration;
import com.alex.mycelialmind.hive.AdaptationTrait;
import com.alex.mycelialmind.hive.FieldEngramId;
import com.alex.mycelialmind.hive.StimulusType;
import com.alex.mycelialmind.item.tooltip.MycelialTooltipData;
import com.alex.mycelialmind.registry.ModDataMaps;
import com.alex.mycelialmind.registry.ModEnchantments;
import com.alex.mycelialmind.registry.MycelialBuiltInPacks;
import com.alex.mycelialmind.symbiosis.SymbioticMutagen;
import com.alex.mycelialmind.world.DimensionalHomeostasisEngine;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/**
 * Headless JUnit 5 coverage for NeoForge 21.1.267 native codecs, custom dimension visual
 * transforms, and diegetic item decorator helpers.
 */
class NeoForgeNativeIntegrationTest {
    @Test
    void customDataMapCodecsRoundTripAndRejectInvalidValues() {
        for (StimulusType stimulus : StimulusType.values()) {
            ModDataMaps.DamageStimulusData data = new ModDataMaps.DamageStimulusData(stimulus, 2.25F);
            JsonElement encoded = ModDataMaps.DamageStimulusData.CODEC
                    .encodeStart(JsonOps.INSTANCE, data)
                    .getOrThrow();
            ModDataMaps.DamageStimulusData decoded = ModDataMaps.DamageStimulusData.CODEC
                    .parse(JsonOps.INSTANCE, encoded)
                    .getOrThrow();
            assertEquals(data, decoded);
        }

        JsonObject stimulusOnly = new JsonObject();
        stimulusOnly.addProperty("stimulus", "fire");
        ModDataMaps.DamageStimulusData defaulted = ModDataMaps.DamageStimulusData.CODEC
                .parse(JsonOps.INSTANCE, stimulusOnly)
                .getOrThrow();
        assertEquals(StimulusType.FIRE, defaulted.stimulus());
        assertEquals(1.0F, defaulted.weightMultiplier(), 1.0e-5F);

        JsonObject badStimulus = new JsonObject();
        badStimulus.addProperty("stimulus", "unknown_kind");
        assertTrue(ModDataMaps.DamageStimulusData.CODEC
                .parse(JsonOps.INSTANCE, badStimulus)
                .error()
                .isPresent());

        JsonObject badWeight = new JsonObject();
        badWeight.addProperty("stimulus", "magic");
        badWeight.addProperty("weight_multiplier", 25.0F);
        assertTrue(ModDataMaps.DamageStimulusData.CODEC
                .parse(JsonOps.INSTANCE, badWeight)
                .error()
                .isPresent());

        ModDataMaps.SymbioticNutrientData nutrient = new ModDataMaps.SymbioticNutrientData(18);
        JsonElement encodedNutrient = ModDataMaps.SymbioticNutrientData.CODEC
                .encodeStart(JsonOps.INSTANCE, nutrient)
                .getOrThrow();
        assertEquals(
                nutrient,
                ModDataMaps.SymbioticNutrientData.CODEC
                        .parse(JsonOps.INSTANCE, encodedNutrient)
                        .getOrThrow());

        JsonObject badNutrient = new JsonObject();
        badNutrient.addProperty("stability_restore", 0);
        assertTrue(ModDataMaps.SymbioticNutrientData.CODEC
                .parse(JsonOps.INSTANCE, badNutrient)
                .error()
                .isPresent());

        ModDataMaps.PylonFuelData pylonFuel = new ModDataMaps.PylonFuelData(40);
        JsonElement encodedFuel = ModDataMaps.PylonFuelData.CODEC
                .encodeStart(JsonOps.INSTANCE, pylonFuel)
                .getOrThrow();
        assertEquals(
                pylonFuel,
                ModDataMaps.PylonFuelData.CODEC
                        .parse(JsonOps.INSTANCE, encodedFuel)
                        .getOrThrow());

        JsonObject badFuel = new JsonObject();
        badFuel.addProperty("charge_restore", 150);
        assertTrue(ModDataMaps.PylonFuelData.CODEC
                .parse(JsonOps.INSTANCE, badFuel)
                .error()
                .isPresent());

        ModDataMaps.TurretAmmoData turretAmmo = new ModDataMaps.TurretAmmoData(32);
        JsonElement encodedAmmo = ModDataMaps.TurretAmmoData.CODEC
                .encodeStart(JsonOps.INSTANCE, turretAmmo)
                .getOrThrow();
        assertEquals(
                turretAmmo,
                ModDataMaps.TurretAmmoData.CODEC
                        .parse(JsonOps.INSTANCE, encodedAmmo)
                        .getOrThrow());

        JsonObject badAmmo = new JsonObject();
        badAmmo.addProperty("ammo_restore", 100);
        assertTrue(ModDataMaps.TurretAmmoData.CODEC
                .parse(JsonOps.INSTANCE, badAmmo)
                .error()
                .isPresent());
    }

    @Test
    void deepMyceliumSpecialEffectsFogAndLightmapStayBounded() {
        DeepMyceliumSpecialEffects effects = new DeepMyceliumSpecialEffects();
        assertTrue(effects.isFoggyAt(0, 0));
        assertEquals(DimensionSpecialEffects.SkyType.NONE, effects.skyType());

        Vec3 brightFog = DeepMyceliumSpecialEffects.computeFogColor(new Vec3(0.4D, 0.2D, 0.5D), 1.0F);
        Vec3 darkFog = DeepMyceliumSpecialEffects.computeFogColor(new Vec3(0.4D, 0.2D, 0.5D), 0.0F);
        assertTrue(brightFog.x > darkFog.x && brightFog.z > darkFog.z);
        assertTrue(brightFog.x >= 0.0D && brightFog.x <= 1.0D);
        assertTrue(brightFog.y >= 0.0D && brightFog.y <= 1.0D);
        assertTrue(brightFog.z >= 0.0D && brightFog.z <= 1.0D);

        Vector3f darkLight = new Vector3f(0.02F, 0.02F, 0.02F);
        DeepMyceliumSpecialEffects.applyBioluminescentLightmapTint(darkLight, 0.0F);
        assertTrue(darkLight.z > darkLight.x && darkLight.z > 0.05F);

        Vector3f maxLight = new Vector3f(0.99F, 0.99F, 0.99F);
        DeepMyceliumSpecialEffects.applyBioluminescentLightmapTint(maxLight, 1.0F);
        assertEquals(0.99F, maxLight.x, 1.0e-5F);
        assertEquals(0.99F, maxLight.z, 1.0e-5F);
    }

    @Test
    void itemDecoratorHelpersMapAllEnumsAndClampThreatBars() {
        assertEquals(0, MycelialItemDecorators.colorForStimulus(null));
        assertEquals(0, MycelialItemDecorators.colorForTrait(null));
        assertEquals(0, MycelialItemDecorators.colorForMutagen(null));
        assertEquals(0, MycelialItemDecorators.colorForEngram(null));

        Set<Integer> stimulusColors = new HashSet<>();
        for (StimulusType stimulus : StimulusType.values()) {
            int color = MycelialItemDecorators.colorForStimulus(stimulus);
            assertNotEquals(0, color);
            stimulusColors.add(color);
        }
        assertEquals(StimulusType.values().length, stimulusColors.size());

        for (AdaptationTrait trait : AdaptationTrait.values()) {
            assertEquals(
                    MycelialItemDecorators.colorForStimulus(trait.trigger()),
                    MycelialItemDecorators.colorForTrait(trait));
        }
        for (SymbioticMutagen mutagen : SymbioticMutagen.values()) {
            assertEquals(
                    MycelialItemDecorators.colorForTrait(mutagen.sourceTrait()),
                    MycelialItemDecorators.colorForMutagen(mutagen));
        }
        for (FieldEngramId engram : FieldEngramId.values()) {
            assertNotEquals(0, MycelialItemDecorators.colorForEngram(engram));
        }

        assertEquals(0, MycelialItemDecorators.threatBarWidth(-5.0D));
        assertEquals(13, MycelialItemDecorators.threatBarWidth(150.0D));
        assertTrue(
                MycelialItemDecorators.threatBarWidth(50.0D) >= 6 && MycelialItemDecorators.threatBarWidth(50.0D) <= 7);

        int lowColor = MycelialItemDecorators.threatBarColor(10.0D);
        int midColor = MycelialItemDecorators.threatBarColor(35.0D);
        int warnColor = MycelialItemDecorators.threatBarColor(60.0D);
        int critColor = MycelialItemDecorators.threatBarColor(90.0D);
        assertFalse(lowColor == midColor || midColor == warnColor || warnColor == critColor);
    }

    @Test
    void nativeAttributesTooltipDataAndMilestoneTriggerValidateSafely() {
        assertEquals(60.0D, DimensionalHomeostasisEngine.computeAttributeMitigatedValue(100.0D, 0.40D, 20.0D), 1.0e-5D);
        assertEquals(20.0D, DimensionalHomeostasisEngine.computeAttributeMitigatedValue(100.0D, 0.90D, 20.0D), 1.0e-5D);
        assertEquals(20.0D, DimensionalHomeostasisEngine.computeAttributeMitigatedValue(100.0D, 2.50D, 20.0D), 1.0e-5D);
        assertEquals(
                100.0D, DimensionalHomeostasisEngine.computeAttributeMitigatedValue(100.0D, -0.50D, 20.0D), 1.0e-5D);

        MycelialTooltipData.ThreatBarTooltip threatTooltip = new MycelialTooltipData.ThreatBarTooltip(125.0F, true, -2);
        assertEquals(100.0F, threatTooltip.clampedThreat(), 1.0e-5F);
        assertEquals(0, threatTooltip.clampedTraitCount());

        MycelialTooltipData.TraitBadgeTooltip badge = new MycelialTooltipData.TraitBadgeTooltip(
                MycelialTooltipData.colorForTrait(AdaptationTrait.FIRE_RESISTANT),
                Component.literal("Pyro Surge"),
                null);
        assertNotEquals(0, badge.accentRgb());
    }

    @Test
    void wave3EnchantmentsBuiltInPacksAndLogoAssetsAreValid() throws Exception {
        assertEquals(3, ModEnchantments.ALL.size());
        assertEquals(0.50F, ModEnchantments.computeSynapticHarvestMaxHealthRatio(0.50F, 0), 1.0e-5F);
        assertEquals(0.62F, ModEnchantments.computeSynapticHarvestMaxHealthRatio(0.50F, 1), 1.0e-5F);
        assertEquals(0.74F, ModEnchantments.computeSynapticHarvestMaxHealthRatio(0.50F, 2), 1.0e-5F);
        assertEquals(0.95F, ModEnchantments.computeSynapticHarvestMaxHealthRatio(0.90F, 5), 1.0e-5F);

        assertEquals(40, ModEnchantments.computeSynapticHarvestCooldown(40, 0));
        assertEquals(32, ModEnchantments.computeSynapticHarvestCooldown(40, 1));
        assertEquals(24, ModEnchantments.computeSynapticHarvestCooldown(40, 2));
        assertEquals(16, ModEnchantments.computeSynapticHarvestCooldown(40, 5));

        assertEquals(0.0F, ModEnchantments.computeSynapticHarvestBonusChance(0), 1.0e-5F);
        assertEquals(0.35F, ModEnchantments.computeSynapticHarvestBonusChance(1), 1.0e-5F);
        assertEquals(0.70F, ModEnchantments.computeSynapticHarvestBonusChance(2), 1.0e-5F);
        assertFalse(MycelialVanillaIntegration.isNativelyImmuneToMycelialDebuffs(null));

        assertEquals(
                MycelialBuiltInPacks.ActivePreset.DEFAULT, MycelialBuiltInPacks.detectPresetFromValues(25, 64, 15));
        assertEquals(
                MycelialBuiltInPacks.ActivePreset.HARDCORE_OVERMIND,
                MycelialBuiltInPacks.detectPresetFromValues(16, 42, 10));
        assertEquals(
                MycelialBuiltInPacks.ActivePreset.RELAXED_RESEARCH,
                MycelialBuiltInPacks.detectPresetFromValues(38, 64, 24));
        assertEquals(MycelialBuiltInPacks.ActivePreset.CUSTOM, MycelialBuiltInPacks.detectPresetFromValues(99, 64, 15));

        Path repoRoot = TestRepoPaths.resolveRepoRoot();
        Path logo = repoRoot.resolve("src/main/resources/mycelialmind_logo.png");
        assertTrue(Files.isRegularFile(logo) && Files.size(logo) > 1000, "Missing or empty mycelialmind_logo.png");

        for (String bossLoot : List.of("spore_behemoth.json", "hive_core.json", "apex_matriarch.json")) {
            String json = Files.readString(
                    repoRoot.resolve("src/generated/resources/data/mycelialmind/loot_table/entities")
                            .resolve(bossLoot),
                    StandardCharsets.UTF_8);
            assertTrue(
                    json.contains("minecraft:enchant_randomly")
                            && json.contains("mycelialmind:antimycotic")
                            && json.contains("mycelialmind:bio_ward")
                            && json.contains("mycelialmind:synaptic_harvest"),
                    "Boss loot table missing treasure enchantment pool: " + bossLoot);
        }

        for (String packName : List.of("hardcore_overmind", "relaxed_research")) {
            Path packRoot = repoRoot.resolve("src/main/resources/packs").resolve(packName);
            JsonObject packMeta = JsonParser.parseString(
                            Files.readString(packRoot.resolve("pack.mcmeta"), StandardCharsets.UTF_8))
                    .getAsJsonObject();
            assertEquals(48, packMeta.getAsJsonObject("pack").get("pack_format").getAsInt());

            for (String relMap : List.of(
                    "data/mycelialmind/data_maps/damage_type/damage_stimulus.json",
                    "data/mycelialmind/data_maps/item/pylon_fuel.json",
                    "data/mycelialmind/data_maps/item/turret_ammo.json",
                    "data/mycelialmind/data_maps/item/symbiotic_nutrient.json")) {
                JsonObject mapObj = JsonParser.parseString(
                                Files.readString(packRoot.resolve(relMap), StandardCharsets.UTF_8))
                        .getAsJsonObject();
                assertTrue(
                        mapObj.has("values")
                                && !mapObj.getAsJsonObject("values").isEmpty(),
                        "Built-in pack " + packName + " missing values in " + relMap);
            }
        }
    }

    @Test
    void chunkEpigeneticsConfigFlagsPermissionsAndGeneratedCustomRecipeWork() throws Exception {
        var epigenetics = new com.alex.mycelialmind.world.ChunkEpigeneticsData();
        assertEquals(1.0D, epigenetics.computeSpreadMultiplier(), 1.0e-6);
        assertEquals(0.0F, epigenetics.computeMobRegenBonusPerPulse(), 1.0e-6F);

        epigenetics.recordSporeActivity(60.0F, 100L);
        assertTrue(epigenetics.computeSpreadMultiplier() > 1.2D);
        assertTrue(epigenetics.computeMobRegenBonusPerPulse() > 0.25F);

        epigenetics.recordPurificationTrauma(80.0F, 200L);
        assertTrue(epigenetics.getSporeSaturation() < 20.0F);
        assertTrue(epigenetics.computeSpreadMultiplier() < 0.60D);
        assertEquals(0.0F, epigenetics.computeMobRegenBonusPerPulse(), 1.0e-6F);

        epigenetics.applyPassiveDecay(200L + com.alex.mycelialmind.world.ChunkEpigeneticsData.DECAY_INTERVAL_TICKS * 5);
        assertEquals(75.0F, epigenetics.getPurificationTrauma(), 1.0e-4F);
        assertTrue(epigenetics.isCauterizedScar());
        assertFalse(epigenetics.isHyperSaturated());
        assertEquals(0.85F, epigenetics.computeTurretCadenceMultiplier(), 1.0e-5F);
        assertEquals(0.90F, epigenetics.computeMobScarSpeedMultiplier(), 1.0e-5F);

        var hotChunk = new com.alex.mycelialmind.world.ChunkEpigeneticsData();
        hotChunk.recordSporeActivity(70.0F, 100L);
        assertTrue(hotChunk.isHyperSaturated());
        assertFalse(hotChunk.isCauterizedScar());
        assertEquals(1.0F, hotChunk.computeTurretCadenceMultiplier(), 1.0e-5F);
        assertEquals(1.0F, hotChunk.computeMobScarSpeedMultiplier(), 1.0e-5F);

        // Counter-Adaptation Window & Cauterization Echo pure rules
        assertFalse(com.alex.mycelialmind.hive.AdaptationCounterWindow.isCounterBreak(null, 60, StimulusType.MELEE));
        assertFalse(com.alex.mycelialmind.hive.AdaptationCounterWindow.isCounterBreak(
                StimulusType.PROJECTILE, 0, StimulusType.MELEE));
        assertFalse(com.alex.mycelialmind.hive.AdaptationCounterWindow.isCounterBreak(
                StimulusType.PROJECTILE, 40, StimulusType.PROJECTILE));
        assertFalse(
                com.alex.mycelialmind.hive.AdaptationCounterWindow.isCounterBreak(StimulusType.PROJECTILE, 40, null));
        assertTrue(com.alex.mycelialmind.hive.AdaptationCounterWindow.isCounterBreak(
                StimulusType.PROJECTILE, 40, StimulusType.MELEE));
        assertEquals(1.35F, com.alex.mycelialmind.hive.AdaptationCounterWindow.computeBreakMultiplier(false), 1.0e-5F);
        assertEquals(1.20F, com.alex.mycelialmind.hive.AdaptationCounterWindow.computeBreakMultiplier(true), 1.0e-5F);
        assertFalse(com.alex.mycelialmind.hive.AdaptationCounterWindow.canTriggerCauterizationEcho(
                false, false, 200L, -1L));
        assertFalse(
                com.alex.mycelialmind.hive.AdaptationCounterWindow.canTriggerCauterizationEcho(true, true, 200L, -1L));
        assertFalse(com.alex.mycelialmind.hive.AdaptationCounterWindow.canTriggerCauterizationEcho(
                true, false, 200L, 120L));
        assertTrue(
                com.alex.mycelialmind.hive.AdaptationCounterWindow.canTriggerCauterizationEcho(true, false, 200L, -1L));
        assertTrue(com.alex.mycelialmind.hive.AdaptationCounterWindow.canTriggerCauterizationEcho(
                true, false, 240L, 120L));

        assertFalse(hotChunk.tryConsumeCauterizationEcho(300L));
        assertTrue(epigenetics.tryConsumeCauterizationEcho(500L));
        assertFalse(epigenetics.tryConsumeCauterizationEcho(550L));
        assertTrue(epigenetics.tryConsumeCauterizationEcho(620L));

        // Colony Symbiotic Resonance pure math (>= 1.0 floor always)
        assertEquals(
                1.15D,
                com.alex.mycelialmind.colony.ColonySymbioticResonance.computeResonantThreatAmplifier(
                        1.30D, true, false),
                1.0e-6D);
        assertEquals(
                1.30D,
                com.alex.mycelialmind.colony.ColonySymbioticResonance.computeResonantThreatAmplifier(
                        1.30D, false, false),
                1.0e-6D);
        assertEquals(
                1.30D,
                com.alex.mycelialmind.colony.ColonySymbioticResonance.computeResonantThreatAmplifier(1.30D, true, true),
                1.0e-6D);
        assertEquals(
                1.0D,
                com.alex.mycelialmind.colony.ColonySymbioticResonance.computeResonantThreatAmplifier(
                        0.75D, true, false),
                1.0e-6D);

        var restored = new com.alex.mycelialmind.world.ChunkEpigeneticsData();
        restored.deserializeNBT(null, epigenetics.serializeNBT(null));
        assertEquals(epigenetics.getSporeSaturation(), restored.getSporeSaturation(), 1.0e-4F);
        assertEquals(epigenetics.getPurificationTrauma(), restored.getPurificationTrauma(), 1.0e-4F);

        assertTrue(com.alex.mycelialmind.config.MycelialConfig.evaluateConfigFlag("fe_integration"));
        assertTrue(com.alex.mycelialmind.config.MycelialConfig.evaluateConfigFlag("chunk_epigenetics"));
        assertFalse(com.alex.mycelialmind.config.MycelialConfig.evaluateConfigFlag("nonexistent_flag"));
        assertTrue(new com.alex.mycelialmind.recipe.MycelialConfigCondition("fe_integration").test(null));

        assertEquals(
                "mycelialmind.command.status",
                com.alex.mycelialmind.command.MycelialPermissions.COMMAND_STATUS.getNodeName());
        assertEquals(
                "mycelialmind.command.admin",
                com.alex.mycelialmind.command.MycelialPermissions.COMMAND_ADMIN.getNodeName());
        assertEquals(
                "mycelialmind.command.debug",
                com.alex.mycelialmind.command.MycelialPermissions.COMMAND_DEBUG.getNodeName());

        Path repoRoot = TestRepoPaths.resolveRepoRoot();
        Path recipePath = repoRoot.resolve(
                "src/generated/resources/data/mycelialmind/recipe/concentrated_antidote_from_pylon_fuel.json");
        assertTrue(Files.isRegularFile(recipePath), "Missing generated custom-ingredient recipe: " + recipePath);
        String recipeJson = Files.readString(recipePath, StandardCharsets.UTF_8);
        assertTrue(recipeJson.contains("mycelialmind:data_map_entry"));
        assertTrue(recipeJson.contains("mycelialmind:config_flag"));
        assertTrue(recipeJson.contains("fe_integration"));
    }

    @Test
    void neuroEpigeneticCircuitPureCalculationsWorkEndToEnd() {
        var chunk = new com.alex.mycelialmind.world.ChunkEpigeneticsData();
        assertEquals("balanced", chunk.getEpigeneticStateId());
        assertEquals(0.0F, chunk.assimilateSporeSaturation(10.0F, 10L), 1.0e-5F);

        chunk.recordSporeActivity(70.0F, 100L);
        assertEquals("hyper_saturated", chunk.getEpigeneticStateId());
        float drained = chunk.assimilateSporeSaturation(12.0F, 120L);
        assertEquals(12.0F, drained, 1.0e-5F);
        assertEquals(58.0F, chunk.getSporeSaturation(), 1.0e-4F);
        assertEquals(0.0F, chunk.getPurificationTrauma(), 1.0e-5F);

        var scar = new com.alex.mycelialmind.world.ChunkEpigeneticsData();
        scar.recordPurificationTrauma(80.0F, 50L);
        assertEquals("cauterized_scar", scar.getEpigeneticStateId());

        assertEquals(
                0, com.alex.mycelialmind.colony.ColonySymbioticResonance.computeEpigeneticAssimilationBiomass(0.0F, 2));
        assertEquals(
                12,
                com.alex.mycelialmind.colony.ColonySymbioticResonance.computeEpigeneticAssimilationBiomass(12.0F, 2));
        assertEquals(
                1.25F,
                com.alex.mycelialmind.colony.ColonySymbioticResonance.computeAllyCounterStrikeMultiplier(true, true),
                1.0e-5F);
        assertEquals(
                1.0F,
                com.alex.mycelialmind.colony.ColonySymbioticResonance.computeAllyCounterStrikeMultiplier(true, false),
                1.0e-5F);
        assertEquals(
                1.0F,
                com.alex.mycelialmind.colony.ColonySymbioticResonance.computeAllyCounterStrikeMultiplier(false, true),
                1.0e-5F);

        double scarStress = com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeEpigeneticHomeostasisDelta(
                10.0F, 100.0F, false);
        assertEquals(1.8D, scarStress, 1.0e-6D);
        double scarBuffered =
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeEpigeneticHomeostasisDelta(
                        10.0F, 100.0F, true);
        assertEquals(1.0D, scarBuffered, 1.0e-6D);
        double hyperResonant =
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeEpigeneticHomeostasisDelta(
                        75.0F, 0.0F, true);
        assertEquals(-1.2D, hyperResonant, 1.0e-6D);
    }

    @Test
    void hyphalSignalWarfarePureRulesWorkEndToEnd() {
        assertEquals(
                0.0D,
                com.alex.mycelialmind.colony.ColonySymbioticResonance.computeDialectHyphalDisruptionDrop(0, 2),
                1.0e-6D);
        assertEquals(
                11.5D,
                com.alex.mycelialmind.colony.ColonySymbioticResonance.computeDialectHyphalDisruptionDrop(2, 3),
                1.0e-6D);
        assertEquals(
                24.0D,
                com.alex.mycelialmind.colony.ColonySymbioticResonance.computeDialectHyphalDisruptionDrop(12, 3),
                1.0e-6D);
        assertTrue(
                com.alex.mycelialmind.colony.ColonySymbioticResonance.shouldSuppressHyphalAmbushUnderDeception(true));
        assertFalse(
                com.alex.mycelialmind.colony.ColonySymbioticResonance.shouldSuppressHyphalAmbushUnderDeception(false));
        assertTrue(com.alex.mycelialmind.colony.ColonySymbioticResonance.shouldSuppressHyphalAmbushUnderDeception(
                true, 1, true));
        assertFalse(com.alex.mycelialmind.colony.ColonySymbioticResonance.shouldSuppressHyphalAmbushUnderDeception(
                true, 2, true));
        assertFalse(com.alex.mycelialmind.colony.ColonySymbioticResonance.shouldSuppressHyphalAmbushUnderDeception(
                true, 0, false));
        assertTrue(
                com.alex.mycelialmind.colony.ColonySymbioticResonance.canHarvestSeveredHypha(true, true, true, 5.0F));
        assertFalse(
                com.alex.mycelialmind.colony.ColonySymbioticResonance.canHarvestSeveredHypha(false, true, true, 5.0F));
        assertFalse(
                com.alex.mycelialmind.colony.ColonySymbioticResonance.canHarvestSeveredHypha(true, false, true, 5.0F));
        assertFalse(
                com.alex.mycelialmind.colony.ColonySymbioticResonance.canHarvestSeveredHypha(true, true, false, 5.0F));
        assertFalse(
                com.alex.mycelialmind.colony.ColonySymbioticResonance.canHarvestSeveredHypha(true, true, true, 0.5F));
    }

    @Test
    void chunkEpigeneticsSpreadTurretCadenceAndResetBoundariesWork() {
        var data = new com.alex.mycelialmind.world.ChunkEpigeneticsData();
        assertEquals(1.0D, data.computeSpreadMultiplier(), 1.0e-6D);
        assertEquals(1.0F, data.computeTurretCadenceMultiplier(), 1.0e-6F);
        assertEquals(0.0F, data.computeMobRegenBonusPerPulse(), 1.0e-6F);

        data.recordSporeActivity(90.0F, 100L);
        assertTrue(data.isHyperSaturated());
        assertTrue(data.computeSpreadMultiplier() > 1.3D);
        assertTrue(data.computeMobRegenBonusPerPulse() > 0.5F);
        assertEquals(1.0F, data.computeTurretCadenceMultiplier(), 1.0e-6F);

        data.recordPurificationTrauma(95.0F, 150L);
        data.assimilateSporeSaturation(60.0F, 160L);
        assertTrue(data.isCauterizedScar());
        assertEquals(0.85F, data.computeTurretCadenceMultiplier(), 1.0e-6F);
        assertTrue(data.computeSpreadMultiplier() <= 0.70D);

        float drainedTrauma = data.consumePurificationTrauma(20.0F, 180L);
        assertEquals(20.0F, drainedTrauma, 1.0e-4F);

        data.applyPassiveDecay(180L + com.alex.mycelialmind.world.ChunkEpigeneticsData.DECAY_INTERVAL_TICKS * 2);
        assertTrue(data.getPurificationTrauma() < 75.0F);

        data.reset();
        assertEquals(0.0F, data.getSporeSaturation(), 1.0e-6F);
        assertEquals(0.0F, data.getPurificationTrauma(), 1.0e-6F);
        assertEquals("balanced", data.getEpigeneticStateId());
    }

    @Test
    void structureAssimilationEngineAndChunkPersistenceWork() {
        var village =
                com.alex.mycelialmind.hive.StructureAssimilationEngine.classifyStructureId("minecraft:village_plains");
        assertEquals(com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.VILLAGE, village);
        assertEquals(
                com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.MINESHAFT,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.classifyStructureId("minecraft:mineshaft_mesa"));
        assertEquals(
                com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.ANCIENT_SANCTUM,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.classifyStructureId("minecraft:ancient_city"));
        assertEquals(
                com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.MINESHAFT,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.classifyBlockSignature(1, 3, 0));

        assertEquals(
                com.alex.mycelialmind.hive.StructureAssimilationEngine.AssimilationStage.HIJACKED,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.stageForProgress(75.0F));
        assertTrue(
                com.alex.mycelialmind.hive.StructureAssimilationEngine.computeThreatMultiplier(village, 75.0F) > 1.15D);
        assertEquals(
                0.0F,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.computeAdvanceDelta(village, true, false, 80.0F),
                1.0e-6F);

        var data = new com.alex.mycelialmind.world.ChunkEpigeneticsData();
        data.setStructureAssimilation(
                com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.ANCIENT_SANCTUM, 45.0F, 100L);
        data.advanceStructureAssimilation(
                com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.ANCIENT_SANCTUM, 30.0F, 120L);
        assertEquals(75.0F, data.getAssimilationProgress(), 1.0e-4F);

        var outcome = com.alex.mycelialmind.hive.StructureAssimilationEngine.evaluatePurification(
                data.getAssimilatedArchetype(), data.getAssimilationProgress());
        assertTrue(outcome.collapsed());
        assertTrue(outcome.magicStimulusReduction() > 10.0D);

        data.cauterizeStructureAssimilation(outcome.traumaApplied(), outcome.cauterizeDurationTicks(), 200L);
        assertEquals(0.0F, data.getAssimilationProgress(), 1.0e-6F);
        assertTrue(data.isAssimilationCauterized(300L));
        assertTrue(data.isCauterizedScar());
    }

    @Test
    void structureAssimilationClassificationAndSanitizationBoundariesWork() {
        assertEquals(
                com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.NONE,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.fromId(null));
        assertEquals(
                com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.NONE,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.fromId("   "));
        assertEquals(
                com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.VILLAGE,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.fromId(" VILLAGE "));
        assertEquals(
                com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.NONE,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.fromId("unknown_id"));

        assertEquals(
                com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.NONE,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.classifyStructureId(null));
        assertEquals(
                com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.NONE,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.classifyStructureId(""));
        assertEquals(
                com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.VILLAGE,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.classifyStructureId(
                        "minecraft:pillager_outpost"));
        assertEquals(
                com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.VILLAGE,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.classifyStructureId("igloo"));
        assertEquals(
                com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.MINESHAFT,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.classifyStructureId("minecraft:trail_ruins"));
        for (String id : java.util.List.of(
                "minecraft:stronghold",
                "minecraft:trial_chambers",
                "minecraft:desert_pyramid",
                "minecraft:jungle_pyramid",
                "minecraft:monument",
                "minecraft:mansion",
                "minecraft:swamp_hut",
                "minecraft:ruined_portal",
                "minecraft:fortress",
                "minecraft:bastion_remnant",
                "minecraft:end_city")) {
            assertEquals(
                    com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.ANCIENT_SANCTUM,
                    com.alex.mycelialmind.hive.StructureAssimilationEngine.classifyStructureId(id));
        }

        assertEquals(
                com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.NONE,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.classifyBlockSignature(-5, 1, 1));
        assertEquals(
                com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.ANCIENT_SANCTUM,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.classifyBlockSignature(2, 2, 2));
        assertEquals(
                com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.VILLAGE,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.classifyBlockSignature(2, 2, 1));

        assertEquals(0.0F, com.alex.mycelialmind.hive.StructureAssimilationEngine.clampProgress(Float.NaN), 1.0e-6F);
        assertEquals(
                0.0F,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.clampProgress(Float.NEGATIVE_INFINITY),
                1.0e-6F);
        assertEquals(0.0F, com.alex.mycelialmind.hive.StructureAssimilationEngine.clampProgress(-5.0F), 1.0e-6F);
        assertEquals(100.0F, com.alex.mycelialmind.hive.StructureAssimilationEngine.clampProgress(120.0F), 1.0e-6F);
        assertEquals(
                com.alex.mycelialmind.hive.StructureAssimilationEngine.AssimilationStage.DORMANT,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.stageForProgress(39.99F));
        assertEquals(
                com.alex.mycelialmind.hive.StructureAssimilationEngine.AssimilationStage.PARASITIZED,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.stageForProgress(40.0F));
        assertEquals(
                com.alex.mycelialmind.hive.StructureAssimilationEngine.AssimilationStage.PARASITIZED,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.stageForProgress(69.99F));
        assertEquals(
                com.alex.mycelialmind.hive.StructureAssimilationEngine.AssimilationStage.HIJACKED,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.stageForProgress(70.0F));
    }

    @Test
    void structureAssimilationAdvanceDecayComparatorAndTieredPurificationWork() {
        var village = com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.VILLAGE;
        var mineshaft = com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.MINESHAFT;
        var sanctum = com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.ANCIENT_SANCTUM;

        assertEquals(
                0.0F,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.computeAdvanceDelta(null, false, false, 80.0F),
                1.0e-6F);
        assertEquals(
                0.0F,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.computeAdvanceDelta(village, false, true, 80.0F),
                1.0e-6F);
        assertEquals(
                0.0F,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.computeAdvanceDelta(
                        village,
                        false,
                        false,
                        80.0F,
                        0.0F,
                        com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND,
                        true,
                        4),
                1.0e-6F);

        float dormantDelta = com.alex.mycelialmind.hive.StructureAssimilationEngine.computeAdvanceDelta(
                village,
                false,
                false,
                Float.NaN,
                Float.NaN,
                com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT,
                false,
                0);
        float awakenedDelta = com.alex.mycelialmind.hive.StructureAssimilationEngine.computeAdvanceDelta(
                village, false, false, 0.0F, 0.0F, null, false, 0);
        float overmindLinkedDelta = com.alex.mycelialmind.hive.StructureAssimilationEngine.computeAdvanceDelta(
                village,
                false,
                false,
                100.0F,
                0.0F,
                com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND,
                false,
                10);
        float traumatizedDelta = com.alex.mycelialmind.hive.StructureAssimilationEngine.computeAdvanceDelta(
                village,
                false,
                false,
                50.0F,
                200.0F,
                com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED,
                false,
                0);
        assertTrue(dormantDelta < awakenedDelta);
        assertEquals(
                com.alex.mycelialmind.hive.StructureAssimilationEngine.MAX_ADVANCE_DELTA, overmindLinkedDelta, 1.0e-4F);
        assertTrue(traumatizedDelta > 0.0F && traumatizedDelta < awakenedDelta);

        assertEquals(
                1.0D,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.computeThreatMultiplier(village, 20.0F),
                1.0e-6D);
        assertEquals(
                1.10D,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.computeThreatMultiplier(village, 50.0F),
                1.0e-6D);
        assertEquals(
                1.20D,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.computeThreatMultiplier(village, 80.0F),
                1.0e-6D);
        assertEquals(0, com.alex.mycelialmind.hive.StructureAssimilationEngine.computeNodeChargeBonus(village, 80.0F));
        assertEquals(
                1, com.alex.mycelialmind.hive.StructureAssimilationEngine.computeNodeChargeBonus(mineshaft, 45.0F));
        assertEquals(
                3, com.alex.mycelialmind.hive.StructureAssimilationEngine.computeNodeChargeBonus(mineshaft, 85.0F));
        assertEquals(
                0.0D,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.computeSanctumMagicPulse(mineshaft, 80.0F),
                1.0e-6D);
        assertEquals(
                1.5D,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.computeSanctumMagicPulse(sanctum, 50.0F),
                1.0e-6D);
        assertEquals(
                4.0D,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.computeSanctumMagicPulse(sanctum, 85.0F),
                1.0e-6D);

        assertEquals(
                0.0F,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.computePassiveDecay(0.0F, 5000L, false, false),
                1.0e-6F);
        assertEquals(
                0.0F,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.computePassiveDecay(50.0F, 1199L, false, false),
                1.0e-6F);
        assertEquals(
                0.0F,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.computePassiveDecay(50.0F, 3600L, true, false),
                1.0e-6F);
        assertEquals(
                50.0F,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.computePassiveDecay(50.0F, 100L, true, true),
                1.0e-6F);
        assertEquals(
                4.0F,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.computePassiveDecay(50.0F, 2500L, false, false),
                1.0e-6F);

        assertEquals(
                0, com.alex.mycelialmind.hive.StructureAssimilationEngine.computeComparatorSignal(null, 50.0F, false));
        assertEquals(
                0,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.computeComparatorSignal(village, 50.0F, true));
        assertEquals(
                0,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.computeComparatorSignal(village, 0.0F, false));
        assertEquals(
                1,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.computeComparatorSignal(village, 0.5F, false));
        assertEquals(
                6,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.computeComparatorSignal(village, 40.0F, false));
        assertEquals(
                11,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.computeComparatorSignal(village, 70.0F, false));
        assertEquals(
                15,
                com.alex.mycelialmind.hive.StructureAssimilationEngine.computeComparatorSignal(village, 100.0F, false));
        assertEquals(11, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.hostileNodeSignal(0.0D, 0, 11));
        assertEquals(15, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.hostileNodeSignal(100.0D, 0, 6));

        var chunkData = new com.alex.mycelialmind.world.ChunkEpigeneticsData();
        chunkData.setStructureAssimilation(village, 50.0F, 100L);
        assertEquals(0.0F, chunkData.applyAssimilationPassiveDecay(1500L, true), 1.0e-6F);
        float drained = chunkData.applyAssimilationPassiveDecay(2500L, false);
        assertEquals(4.0F, drained, 1.0e-4F);
        assertEquals(46.0F, chunkData.getAssimilationProgress(), 1.0e-4F);

        assertFalse(com.alex.mycelialmind.hive.StructureAssimilationEngine.evaluatePurification(village, 39.99F)
                .collapsed());
        for (var arch : java.util.List.of(village, mineshaft, sanctum)) {
            var parasitized = com.alex.mycelialmind.hive.StructureAssimilationEngine.evaluatePurification(arch, 45.0F);
            var hijacked = com.alex.mycelialmind.hive.StructureAssimilationEngine.evaluatePurification(arch, 85.0F);
            assertTrue(parasitized.collapsed() && hijacked.collapsed());
            assertTrue(parasitized.traumaApplied() >= 50.0F && hijacked.traumaApplied() >= 50.0F);
            assertTrue(hijacked.threatReduction() > parasitized.threatReduction());
            assertTrue(hijacked.cauterizeDurationTicks() > parasitized.cauterizeDurationTicks());
        }
    }

    @Test
    void mycelialCommandSuggestionListsAndQueryMetricsWork() {
        var lists = java.util.List.of(
                com.alex.mycelialmind.command.MycelialCommandSupport.stimulusIds(),
                com.alex.mycelialmind.command.MycelialCommandSupport.archetypeIds(),
                com.alex.mycelialmind.command.MycelialCommandSupport.mutagenIds(),
                com.alex.mycelialmind.command.MycelialCommandSupport.strainIds(),
                com.alex.mycelialmind.command.MycelialCommandSupport.casteIds(),
                com.alex.mycelialmind.command.MycelialCommandSupport.cycleMutatorIds(),
                com.alex.mycelialmind.command.MycelialCommandSupport.queryMetricIds());
        for (var list : lists) {
            assertFalse(list.isEmpty());
            assertEquals(list.size(), new java.util.HashSet<>(list).size());
            for (String item : list) {
                assertFalse(item.isBlank());
                assertEquals(item, item.toLowerCase(java.util.Locale.ROOT));
            }
        }
        assertEquals(
                6,
                com.alex.mycelialmind.command.MycelialCommandSupport.queryMetricIds()
                        .size());
        assertEquals(
                com.alex.mycelialmind.hive.StimulusType.VALUES.size(),
                com.alex.mycelialmind.command.MycelialCommandSupport.stimulusIds()
                        .size());
    }

    @Test
    void outbreakSubstrateDataMapCodecSupportsLegacyAndEdaphicProfiles() {
        JsonObject legacy = new JsonObject();
        legacy.addProperty("replaceable", true);
        legacy.addProperty("growth_multiplier", 1.5F);
        var legacyDecoded = com.alex.mycelialmind.registry.ModDataMaps.OutbreakSubstrateData.CODEC
                .parse(JsonOps.INSTANCE, legacy)
                .getOrThrow();
        assertTrue(legacyDecoded.replaceable());
        assertEquals(1.5F, legacyDecoded.growthMultiplier(), 1.0e-5F);
        assertEquals(
                com.alex.mycelialmind.world.EdaphicPropagationEngine.DEFAULT_POROSITY,
                legacyDecoded.porosity(),
                1.0e-5F);
        assertEquals(
                com.alex.mycelialmind.world.EdaphicPropagationEngine.WeatheringKind.AUTO,
                legacyDecoded.weatheringTarget());

        var full = new com.alex.mycelialmind.registry.ModDataMaps.OutbreakSubstrateData(
                true,
                1.65F,
                0.92F,
                0.95F,
                1.75F,
                com.alex.mycelialmind.world.EdaphicPropagationEngine.WeatheringKind.CREEPING_MYCELIUM);
        JsonElement encoded = com.alex.mycelialmind.registry.ModDataMaps.OutbreakSubstrateData.CODEC
                .encodeStart(JsonOps.INSTANCE, full)
                .getOrThrow();
        var roundTrip = com.alex.mycelialmind.registry.ModDataMaps.OutbreakSubstrateData.CODEC
                .parse(JsonOps.INSTANCE, encoded)
                .getOrThrow();
        assertEquals(full, roundTrip);
    }

    @Test
    void epigeneticStratumProcessorModeResolutionAndDeterminismWork() {
        assertEquals(
                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.resolveStratumMode(null, 100L));

        var data = new com.alex.mycelialmind.world.ChunkEpigeneticsData();
        assertEquals(
                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.resolveStratumMode(data, 100L));

        data.recordPurificationTrauma(80.0F, 100L);
        assertEquals(
                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.CAUTERIZED_SCAR,
                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.resolveStratumMode(data, 100L));

        data.reset();
        data.cauterizeStructureAssimilation(10.0F, 6000L, 200L);
        assertEquals(
                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.CAUTERIZED_SCAR,
                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.resolveStratumMode(data, 500L));

        data.reset();
        data.recordSporeActivity(80.0F, 100L);
        assertEquals(
                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.HYPER_SATURATED,
                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.resolveStratumMode(data, 100L));

        data.reset();
        data.setStructureAssimilation(
                com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.ANCIENT_SANCTUM, 75.0F, 100L);
        assertEquals(
                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.HYPER_SATURATED,
                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.resolveStratumMode(data, 100L));

        int amberHits = 0;
        int bulbHits = 0;
        for (int i = 0; i < 8; i++) {
            var pos = new net.minecraft.core.BlockPos(i, 64, 0);
            if (com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.shouldOverExpressAmber(pos)) {
                amberHits++;
            }
            if (com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.shouldOverExpressBulb(pos)) {
                bulbHits++;
            }
        }
        assertTrue(amberHits > 0 && amberHits < 8);
        assertTrue(bulbHits > 0 && bulbHits < 8);
    }
}
