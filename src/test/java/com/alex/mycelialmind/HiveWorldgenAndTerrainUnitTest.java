package com.alex.mycelialmind;

import static org.junit.jupiter.api.Assertions.*;

import com.alex.mycelialmind.entity.ai.HiveUtilityEvaluator;
import com.alex.mycelialmind.world.MycelialFastNoise;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class HiveWorldgenAndTerrainUnitTest {
    @Test
    void fastNoiseLiteProducesDeterministicBoundedCellularSamples() {
        var s1 = MycelialFastNoise.domainWarpedCellular2D(14.5D, -9.25D, 98765L, 0.35D);
        var s2 = MycelialFastNoise.domainWarpedCellular2D(14.5D, -9.25D, 98765L, 0.35D);
        assertEquals(s1.f1(), s2.f1(), 1.0E-9D);
        assertEquals(s1.edge(), s2.edge(), 1.0E-9D);
        assertTrue(s1.f1() >= 0.0D && s1.f1() <= 1.0D);
        assertTrue(s1.edge() >= 0.0D && s1.edge() <= 1.0D);
    }

    @Test
    void wfcCavernLayoutGeneratesDeterministicValidTiles() {
        var g1 = com.alex.mycelialmind.world.WfcCavernLayout.generate(6, 6, 42L);
        var g2 = com.alex.mycelialmind.world.WfcCavernLayout.generate(6, 6, 42L);
        assertEquals(6, g1.length);
        assertEquals(6, g1[0].length);
        for (int y = 0; y < 6; y++) {
            for (int x = 0; x < 6; x++) {
                assertNotNull(g1[y][x]);
                assertEquals(g1[y][x], g2[y][x]);
            }
        }
    }

    @Test
    void fastNoiseOrganicFlowIsDeterministicAndBounded() {
        var f1 = MycelialFastNoise.organicFlow2D(18.5D, -12.25D, 4242L, 3.5D);
        var f2 = MycelialFastNoise.organicFlow2D(18.5D, -12.25D, 4242L, 3.5D);
        assertEquals(f1.x, f2.x, 1.0E-9D);
        assertEquals(f1.z, f2.z, 1.0E-9D);
        assertTrue(Math.abs(f1.x) <= 1.0D && Math.abs(f1.z) <= 1.0D);

        double affinity = MycelialFastNoise.foragingAffinity(18.5D, -12.25D, 4242L);
        assertTrue(affinity >= 0.0D && affinity <= 1.0D);
    }

    @Test
    void fastNoiseOrganicFlowVariesAcrossSpaceAndTime() {
        var f0 = MycelialFastNoise.organicFlow2D(0.0D, 0.0D, 777L, 0.0D);
        var fSpace = MycelialFastNoise.organicFlow2D(42.5D, -31.25D, 777L, 0.0D);
        var fTime = MycelialFastNoise.organicFlow2D(0.0D, 0.0D, 777L, 12.0D);
        assertTrue(Math.abs(f0.x - fSpace.x) > 1.0E-4D || Math.abs(f0.z - fSpace.z) > 1.0E-4D);
        assertTrue(Math.abs(f0.x - fTime.x) > 1.0E-4D || Math.abs(f0.z - fTime.z) > 1.0E-4D);
    }

    @Test
    void structureProgressionPolicyScalesRaritySpacingAndLootAcrossTiers() {
        var dormant = com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT;
        var awakened = com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED;
        var adaptive = com.alex.mycelialmind.hive.HiveProgressionTier.ADAPTIVE;
        var overmind = com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND;

        // Lower 1-in-N denominator = higher spawn density as Hive awakens
        assertTrue(com.alex.mycelialmind.world.structure.StructureProgressionPolicy.outbreakRarityChance(dormant)
                > com.alex.mycelialmind.world.structure.StructureProgressionPolicy.outbreakRarityChance(awakened));
        assertTrue(com.alex.mycelialmind.world.structure.StructureProgressionPolicy.outbreakRarityChance(awakened)
                > com.alex.mycelialmind.world.structure.StructureProgressionPolicy.outbreakRarityChance(adaptive));
        assertTrue(com.alex.mycelialmind.world.structure.StructureProgressionPolicy.outbreakRarityChance(adaptive)
                > com.alex.mycelialmind.world.structure.StructureProgressionPolicy.outbreakRarityChance(overmind));

        assertTrue(com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceHiveRarityChance(dormant)
                > com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceHiveRarityChance(overmind));
        assertTrue(com.alex.mycelialmind.world.structure.StructureProgressionPolicy.outbreakMinSpacing(dormant)
                > com.alex.mycelialmind.world.structure.StructureProgressionPolicy.outbreakMinSpacing(overmind));
        assertTrue(com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceHiveMinSpacing(dormant)
                > com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceHiveMinSpacing(overmind));
        assertTrue(com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceHiveNodeClearance(dormant)
                > com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceHiveNodeClearance(overmind));

        assertEquals(
                com.alex.mycelialmind.world.SynapticNodeType.RELAY,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.pickOutbreakNodeType(dormant, 0.30F));
        assertEquals(
                com.alex.mycelialmind.world.SynapticNodeType.SENTINEL,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.pickOutbreakNodeType(overmind, 0.30F));

        assertTrue(com.alex.mycelialmind.world.structure.StructureProgressionPolicy.chestBonusCount(overmind)
                > com.alex.mycelialmind.world.structure.StructureProgressionPolicy.chestBonusCount(dormant));
        assertEquals(
                com.alex.mycelialmind.hive.EvolutionRank.BASE,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.citadelGuardianRank(dormant));
        assertEquals(
                com.alex.mycelialmind.hive.EvolutionRank.MUTATED,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.citadelGuardianRank(adaptive));
        assertEquals(
                com.alex.mycelialmind.hive.EvolutionRank.ELITE,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.citadelGuardianRank(overmind));
    }

    @Test
    void utilityEvaluatorAndFastNoiseEdgeBranchesAreDeterministic() {
        assertEquals(0.0F, HiveUtilityEvaluator.compensate(0.0F, 3), 1.0E-5F);
        assertEquals(0.0F, HiveUtilityEvaluator.compensate(-0.5F, 3), 1.0E-5F);
        assertEquals(0.5F, HiveUtilityEvaluator.compensate(0.5F, 1), 1.0E-5F);
        assertEquals(1.0F, HiveUtilityEvaluator.compensate(1.5F, 1), 1.0E-5F);
        assertEquals(0.6875F, HiveUtilityEvaluator.compensate(0.5F, 4), 1.0E-4F);

        assertEquals(0.0F, HiveUtilityEvaluator.inverseLerp01(5.0F, 10.0F, 10.0F), 1.0E-5F);
        assertEquals(0.0F, HiveUtilityEvaluator.inverseLerp01(2.0F, 10.0F, 20.0F), 1.0E-5F);
        assertEquals(1.0F, HiveUtilityEvaluator.inverseLerp01(25.0F, 10.0F, 20.0F), 1.0E-5F);

        assertTrue(HiveUtilityEvaluator.responseExponential(0.25F, 0.01F) > 0.85F);
        assertEquals(0.0F, HiveUtilityEvaluator.applyHysteresis(0.0F, true, 0.4F), 1.0E-5F);
        assertEquals(0.4F, HiveUtilityEvaluator.applyHysteresis(0.4F, false, 0.3F), 1.0E-5F);
        assertEquals(0.4F, HiveUtilityEvaluator.applyHysteresis(0.4F, true, -0.3F), 1.0E-5F);
        assertEquals(1.0F, HiveUtilityEvaluator.applyHysteresis(0.9F, true, 0.5F), 1.0E-5F);

        var cBase = MycelialFastNoise.cellular2D(12.5D, -8.25D, 12345L);
        var cZeroWarp = MycelialFastNoise.domainWarpedCellular2D(12.5D, -8.25D, 12345L, 0.0D);
        var cWarped = MycelialFastNoise.domainWarpedCellular2D(12.5D, -8.25D, 12345L, 2.5D);
        var cOtherSeed = MycelialFastNoise.cellular2D(12.5D, -8.25D, 67890L);
        assertEquals(cBase, cZeroWarp);
        assertNotEquals(cBase, cWarped);
        assertNotEquals(cBase, cOtherSeed);

        double f1 = MycelialFastNoise.foragingAffinity(10.0D, 20.0D, 42L);
        double f2 = MycelialFastNoise.foragingAffinity(26.0D, 44.0D, 42L);
        assertTrue(f1 >= 0.0D && f1 <= 1.0D && f2 >= 0.0D && f2 <= 1.0D);
        assertNotEquals(f1, f2);
    }

    @Test
    void livingBattlefieldDetourBarricadesAndFastNoiseDeterminism() {
        Vec3 detourZero = com.alex.mycelialmind.hive.LivingBattlefieldSystem.computeTraumaDetourVector(
                new Vec3(1.0D, 0.0D, 0.0D), new Vec3(0.0D, 0.0D, 1.0D), 0.54F);
        assertEquals(Vec3.ZERO, detourZero);

        Vec3 detourBoundary = com.alex.mycelialmind.hive.LivingBattlefieldSystem.computeTraumaDetourVector(
                new Vec3(1.0D, 0.0D, 0.0D), new Vec3(0.0D, 0.0D, 1.0D), 0.55F);
        assertEquals(0.0D, detourBoundary.x, 1.0E-4D);
        assertEquals(1.925D, detourBoundary.z, 1.0E-4D);

        assertTrue(com.alex.mycelialmind.hive.LivingBattlefieldSystem.computeAntiPillarStepPositions(
                        new BlockPos(0, 64, 0), new BlockPos(0, 65, 0))
                .isEmpty());
        var steps = com.alex.mycelialmind.hive.LivingBattlefieldSystem.computeAntiPillarStepPositions(
                new BlockPos(0, 64, 0), new BlockPos(0, 66, 0));
        assertEquals(List.of(new BlockPos(1, 64, 0), new BlockPos(2, 65, 0)), steps);

        var bar = com.alex.mycelialmind.hive.LivingBattlefieldSystem.computeBarricadePositions(
                new BlockPos(5, 64, 5), new Vec3(8.0D, 64.0D, 3.0D));
        assertEquals(List.of(new BlockPos(6, 64, 4), new BlockPos(6, 65, 4)), bar);

        Vec3 f0 = MycelialFastNoise.organicFlow2D(10.0D, 20.0D, 42L, 0.0D);
        Vec3 f1 = MycelialFastNoise.organicFlow2D(10.0D, 20.0D, 42L, 3.5D);
        Vec3 f2 = MycelialFastNoise.organicFlow2D(10.0D, 20.0D, 99L, 0.0D);
        assertTrue(Math.abs(f0.x) <= 1.0D && Math.abs(f0.z) <= 1.0D);
        assertEquals(0.0D, f0.y, 1.0E-6D);
        assertNotEquals(f0, f1);
        assertNotEquals(f0, f2);
    }

    @Test
    void architecturalAccentClassifiesProportionsLightStylesAndCompanionBlocks() {
        assertEquals(
                "tower_spire",
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion.TOWER_SPIRE.id());
        assertEquals(
                "hall_gallery",
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion.HALL_GALLERY.id());
        assertEquals(
                "bunker_vault",
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion.BUNKER_VAULT.id());
        assertEquals(
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion.TOWER_SPIRE,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion.fromId(
                        "tower_spire"));
        assertEquals(
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion.BUNKER_VAULT,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion.fromId(
                        "BUNKER_VAULT"));
        assertEquals(
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion.HALL_GALLERY,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion.fromId("unknown"));
        assertEquals(
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion.HALL_GALLERY,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion.fromId(null));

        assertEquals(
                "shadow_crypt",
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalLightStyle.SHADOW_CRYPT.id());
        assertEquals(
                "balanced_glow",
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalLightStyle.BALANCED_GLOW.id());
        assertEquals(
                "radiant_canopy",
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalLightStyle.RADIANT_CANOPY
                        .id());

        assertEquals(
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion.TOWER_SPIRE,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.classifyProportion(1.35));
        assertEquals(
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion.HALL_GALLERY,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.classifyProportion(1.34));
        assertEquals(
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion.BUNKER_VAULT,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.classifyProportion(0.75));
        assertEquals(
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion.HALL_GALLERY,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.classifyProportion(0.76));
        assertEquals(
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion.HALL_GALLERY,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.classifyProportion(Double.NaN));

        assertEquals(
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalLightStyle.SHADOW_CRYPT,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.classifyLightStyle(0.29));
        assertEquals(
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalLightStyle.BALANCED_GLOW,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.classifyLightStyle(0.30));
        assertEquals(
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalLightStyle.RADIANT_CANOPY,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.classifyLightStyle(0.68));
        assertEquals(
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalLightStyle.BALANCED_GLOW,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.classifyLightStyle(0.67));
        assertEquals(
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalLightStyle.BALANCED_GLOW,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.classifyLightStyle(Double.NaN));

        assertEquals(
                "minecraft:polished_basalt",
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.resolveCompanionPillarBlockId(null));
        assertEquals(
                "minecraft:polished_basalt",
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.resolveCompanionPillarBlockId("   "));
        assertEquals(
                "minecraft:dark_oak_log",
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.resolveCompanionPillarBlockId(
                        "minecraft:dark_oak_planks"));
        assertEquals(
                "minecraft:oak_log",
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.resolveCompanionPillarBlockId(
                        "oak_planks"));
        assertEquals(
                "minecraft:_planks",
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.resolveCompanionPillarBlockId(
                        "minecraft:_planks"));
        assertEquals(
                "minecraft:crimson_stem",
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.resolveCompanionPillarBlockId(
                        "minecraft:crimson_planks"));
        assertEquals(
                "minecraft:warped_stem",
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.resolveCompanionPillarBlockId(
                        "minecraft:warped_planks"));
        assertEquals(
                "minecraft:chiseled_stone_bricks",
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.resolveCompanionPillarBlockId(
                        "minecraft:stone_bricks"));
        assertEquals(
                "minecraft:deepslate_tiles",
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.resolveCompanionPillarBlockId(
                        "minecraft:deepslate_bricks"));
        assertEquals(
                "minecraft:mossy_cobblestone",
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.resolveCompanionPillarBlockId(
                        "minecraft:cobblestone"));
        assertEquals(
                "minecraft:quartz_pillar",
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.resolveCompanionPillarBlockId(
                        "minecraft:quartz_block"));
        assertEquals(
                "minecraft:cut_copper",
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.resolveCompanionPillarBlockId(
                        "minecraft:copper_block"));
        assertEquals(
                "custom:slate",
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.resolveCompanionPillarBlockId(
                        "custom:slate"));

        int[] towerDims = com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeScaledDimensions(4.0, 2.0);
        int[] bunkerDims =
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeScaledDimensions(10.0, 0.5);
        int[] nanDims = com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeScaledDimensions(
                Double.NaN, Double.NaN);
        int[] maxDims = com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeScaledDimensions(20.0, 3.0);
        assertArrayEquals(new int[] {2, 10}, towerDims);
        assertArrayEquals(new int[] {5, 6}, bunkerDims);
        assertArrayEquals(new int[] {2, 5}, nanDims);
        assertArrayEquals(new int[] {6, 16}, maxDims);

        assertEquals(
                12.0,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.updateRunningMetric(
                        5.0, 12.0, 1, 2.0, 16.0),
                1.0E-6);
        assertEquals(
                8.0,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.updateRunningMetric(
                        5.0, 11.0, 2, 2.0, 16.0),
                1.0E-6);
        assertEquals(
                5.0,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.updateRunningMetric(
                        4.0, 8.0, 10, 2.0, 16.0),
                1.0E-6);
        assertEquals(
                2.0,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.updateRunningMetric(
                        Double.NaN, Double.NaN, 1, 16.0, 2.0),
                1.0E-6);

        assertFalse(
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalAccentSnapshot.EMPTY
                        .hasCustomAccent());
        assertFalse(new com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalAccentSnapshot(
                        "minecraft:oak_planks", "minecraft:oak_log", 4.0, 1.5, 0.2, 0)
                .hasCustomAccent());
        assertFalse(new com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalAccentSnapshot(
                        " ", "minecraft:oak_log", 4.0, 1.5, 0.2, 3)
                .hasCustomAccent());
        assertFalse(new com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalAccentSnapshot(
                        null, "minecraft:oak_log", 4.0, 1.5, 0.2, 3)
                .hasCustomAccent());
        var validAccent = new com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalAccentSnapshot(
                "minecraft:oak_planks", "minecraft:oak_log", 4.0, 1.5, 0.2, 3);
        assertTrue(validAccent.hasCustomAccent());
        assertEquals(
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion.TOWER_SPIRE,
                validAccent.proportion());
        assertEquals(
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalLightStyle.SHADOW_CRYPT,
                validAccent.lightStyle());
    }

    @Test
    void blindSpotSuitabilityGrowthDelaysPhotophobicStallAndBlueprintConnectivityWork() {
        assertEquals(
                0.92,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.evaluateBlindSpotSuitability(
                        80.0, 0, false, true, true, 16.0),
                1.0E-6);
        assertEquals(
                0.22,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.evaluateBlindSpotSuitability(
                        25.0, 4, false, true, true, 16.0),
                1.0E-6);
        assertEquals(
                0.0,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.evaluateBlindSpotSuitability(
                        24.99, 4, false, true, true, 16.0),
                1.0E-6);
        assertEquals(
                0.0,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.evaluateBlindSpotSuitability(
                        80.0, 5, false, true, true, 16.0),
                1.0E-6);
        assertEquals(
                0.0,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.evaluateBlindSpotSuitability(
                        80.0, 0, true, true, true, 16.0),
                1.0E-6);
        assertEquals(
                0.0,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.evaluateBlindSpotSuitability(
                        80.0, 0, false, false, true, 16.0),
                1.0E-6);
        assertEquals(
                0.0,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.evaluateBlindSpotSuitability(
                        80.0, 0, false, true, false, 16.0),
                1.0E-6);
        assertEquals(
                0.0,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.evaluateBlindSpotSuitability(
                        80.0, 0, false, true, true, 15.99),
                1.0E-6);
        assertEquals(
                0.0,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.evaluateBlindSpotSuitability(
                        Double.NaN, 0, false, true, true, 16.0),
                1.0E-6);
        assertEquals(
                0.0,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.evaluateBlindSpotSuitability(
                        80.0, 0, false, true, true, Double.NaN),
                1.0E-6);

        assertEquals(
                -1L,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeGrowthStepDelayTicks(
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, false, 9));
        assertEquals(
                2700L,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeGrowthStepDelayTicks(
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, false, 5));
        assertEquals(
                2700L,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeGrowthStepDelayTicks(
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, false, 8));
        assertEquals(
                1800L,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeGrowthStepDelayTicks(
                        null, false, 4));
        assertEquals(
                1500L,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeGrowthStepDelayTicks(
                        com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED, false, 0));
        assertEquals(
                1200L,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeGrowthStepDelayTicks(
                        com.alex.mycelialmind.hive.HiveProgressionTier.ADAPTIVE, false, 0));
        assertEquals(
                900L,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeGrowthStepDelayTicks(
                        com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND, false, 0));
        assertEquals(
                450L,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeGrowthStepDelayTicks(
                        com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND, true, 0));
        assertEquals(
                675L,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeGrowthStepDelayTicks(
                        com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND, true, 5));
        assertEquals(
                900L,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeGrowthStepDelayTicks(
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, true, 0));

        assertEquals(
                1.0,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.evaluateBlindSpotSuitability(
                        80.0, 0, false, true, true, 16.0, true),
                1.0E-6);
        assertTrue(com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.evaluateBlindSpotSuitability(
                        30.0, 4, false, true, true, 16.0, true)
                > com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.evaluateBlindSpotSuitability(
                        30.0, 4, false, true, true, 16.0, false));

        BlockPos core = new BlockPos(10, 65, 10);
        var towerBp = com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.generateBlindSpotBlueprint(
                core,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion.TOWER_SPIRE,
                4.5,
                1.9,
                0.80);
        var wideTowerBp = com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.generateBlindSpotBlueprint(
                core,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion.TOWER_SPIRE,
                6.5,
                1.35,
                0.50);
        var hallBp = com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.generateBlindSpotBlueprint(
                core, null, Double.NaN, Double.NaN, Double.NaN);
        var bunkerBp = com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.generateBlindSpotBlueprint(
                core,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion.BUNKER_VAULT,
                8.0,
                0.6,
                0.15);

        int maxTowerY = towerBp.stream().mapToInt(v -> v.pos().getY()).max().orElse(0);
        int maxBunkerY = bunkerBp.stream().mapToInt(v -> v.pos().getY()).max().orElse(0);
        assertEquals(65 + 7 + 1, maxTowerY);
        assertEquals(65 + 3 + 1, maxBunkerY);
        assertTrue(wideTowerBp.size() > towerBp.size());
        assertFalse(hallBp.isEmpty());

        long towerLumCount = towerBp.stream()
                .filter(v -> v.role()
                        == com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.BlueprintVoxelRole
                                .LUMINESCENT_VEIN)
                .count();
        long wideBalancedLumCount = wideTowerBp.stream()
                .filter(v -> v.role()
                        == com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.BlueprintVoxelRole
                                .LUMINESCENT_VEIN)
                .count();
        long bunkerLumCount = bunkerBp.stream()
                .filter(v -> v.role()
                        == com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.BlueprintVoxelRole
                                .LUMINESCENT_VEIN)
                .count();
        assertEquals(6L, towerLumCount);
        assertEquals(2L, wideBalancedLumCount);
        assertEquals(0L, bunkerLumCount);
        assertTrue(towerBp.stream().noneMatch(v -> v.pos().equals(core)));

        for (var bp : List.of(towerBp, wideTowerBp, hallBp, bunkerBp)) {
            java.util.Set<BlockPos> placedSet = new java.util.HashSet<>();
            for (var v : bp) {
                placedSet.add(v.pos());
            }
            for (var v : bp) {
                if (v.role()
                        == com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.BlueprintVoxelRole
                                .HANGING_TENDRIL) {
                    assertTrue(placedSet.contains(v.pos().above()));
                }
            }
            java.util.Set<BlockPos> visited = new java.util.HashSet<>();
            java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
            visited.add(core.below());
            queue.add(core.below());
            while (!queue.isEmpty()) {
                BlockPos cur = queue.poll();
                for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
                    BlockPos next = cur.relative(dir);
                    if (placedSet.contains(next) && visited.add(next)) {
                        queue.add(next);
                    }
                }
            }
            assertEquals(placedSet.size(), visited.size());
        }
    }

    @Test
    void overworldNetworkGatingAndCombinedLightingPoliciesWork() {
        assertEquals(
                0.08,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeOverworldActivityMultiplier(
                        0.0, false, false),
                1.0E-6);
        assertEquals(
                0.08,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeOverworldActivityMultiplier(
                        19.99, false, false),
                1.0E-6);
        assertEquals(
                0.08,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeOverworldActivityMultiplier(
                        Double.NaN, false, false),
                1.0E-6);
        assertEquals(
                0.45,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeOverworldActivityMultiplier(
                        20.0, false, false),
                1.0E-6);
        assertEquals(
                1.0,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeOverworldActivityMultiplier(
                        35.0, false, false),
                1.0E-6);
        assertEquals(
                1.35,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeOverworldActivityMultiplier(
                        60.0, false, false),
                1.0E-6);
        assertEquals(
                1.0,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeOverworldActivityMultiplier(
                        0.0, true, false),
                1.0E-6);
        assertEquals(
                1.0,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeOverworldActivityMultiplier(
                        0.0, false, true),
                1.0E-6);

        assertTrue(com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.shouldAllowOverworldNaturalSpawn(
                0.0, true, false, false, 0.99));
        assertTrue(com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.shouldAllowOverworldNaturalSpawn(
                0.0, false, true, false, 0.99));
        assertTrue(com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.shouldAllowOverworldNaturalSpawn(
                0.0, false, false, true, 0.99));
        assertTrue(com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.shouldAllowOverworldNaturalSpawn(
                35.0, false, false, false, 0.99));
        assertTrue(com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.shouldAllowOverworldNaturalSpawn(
                0.0, false, false, false, 0.079));
        assertFalse(com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.shouldAllowOverworldNaturalSpawn(
                0.0, false, false, false, 0.08));
        assertFalse(com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.shouldAllowOverworldNaturalSpawn(
                0.0, false, false, false, -0.01));
        assertFalse(com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.shouldAllowOverworldNaturalSpawn(
                0.0, false, false, false, Double.NaN));

        assertTrue(com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.shouldDeferOverworldRaidOutsideNetwork(
                0.0, false, false, true));
        assertFalse(com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.shouldDeferOverworldRaidOutsideNetwork(
                20.0, false, false, true));
        assertFalse(com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.shouldDeferOverworldRaidOutsideNetwork(
                0.0, true, false, true));
        assertFalse(com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.shouldDeferOverworldRaidOutsideNetwork(
                0.0, false, true, true));
        assertFalse(com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.shouldDeferOverworldRaidOutsideNetwork(
                0.0, false, false, false));

        assertEquals(
                0.4,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeCombinedLightDensity(0, 0, 0.4),
                1.0E-6);
        assertEquals(
                0.5,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeCombinedLightDensity(
                        0, 0, Double.NaN),
                1.0E-6);
        assertEquals(
                1.0,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeCombinedLightDensity(0, 0, 2.0),
                1.0E-6);
        assertEquals(
                0.0,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeCombinedLightDensity(0, 0, -1.0),
                1.0E-6);
        assertEquals(
                0.79,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeCombinedLightDensity(5, 30, 0.4),
                1.0E-6);
        assertEquals(
                0.07,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeCombinedLightDensity(0, 20, 0.2),
                1.0E-6);

        assertEquals(0, com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeVeinStrength(Double.NaN));
        assertEquals(0, com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeVeinStrength(0.0));
        assertEquals(0, com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeVeinStrength(49.99));
        assertEquals(1, com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeVeinStrength(50.0));
        assertEquals(1, com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeVeinStrength(64.99));
        assertEquals(2, com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeVeinStrength(65.0));
        assertEquals(2, com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeVeinStrength(84.99));
        assertEquals(3, com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeVeinStrength(85.0));
        assertEquals(3, com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeVeinStrength(100.0));
    }

    @Test
    void sinkholeEcosystemEngineCoversUpdraftAggroThreatAndPolicy() {
        assertEquals(
                14,
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.computeUpdraftHeight(
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, false));
        assertEquals(
                26,
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.computeUpdraftHeight(
                        com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND, false));
        assertEquals(
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.PURIFIED_UPDRAFT_HEIGHT,
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.computeUpdraftHeight(
                        com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND, true));

        double liftBase =
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.computeUpdraftVerticalBoost(0.0D, 20, false);
        double liftTop =
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.computeUpdraftVerticalBoost(20.0D, 20, false);
        double sneakDescent =
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.computeUpdraftVerticalBoost(5.0D, 20, true);
        assertTrue(liftBase > liftTop && liftTop > 0.0D);
        assertEquals(-0.06D, sneakDescent, 1e-6D);
        assertEquals(
                0.0D,
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.computeUpdraftVerticalBoost(-1.0D, 20, false));

        assertTrue(com.alex.mycelialmind.world.SinkholeEcosystemEngine.computePassiveThreatPulse(
                        com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND, false, true)
                > com.alex.mycelialmind.world.SinkholeEcosystemEngine.computePassiveThreatPulse(
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, false, true));
        assertEquals(
                0.0D,
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.computePassiveThreatPulse(
                        com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND, true, true));
        assertEquals(
                0.0D,
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.computePassiveThreatPulse(
                        com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND, false, false));

        assertEquals(
                28.0D,
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.computeRootKeeperAggroRange(
                        com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND, false));
        assertEquals(
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.PURIFIED_AGGRO_RANGE,
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.computeRootKeeperAggroRange(
                        com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND, true));

        assertTrue(com.alex.mycelialmind.world.SinkholeEcosystemEngine.computeSapRegrowthChance(
                        com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND)
                > com.alex.mycelialmind.world.SinkholeEcosystemEngine.computeSapRegrowthChance(
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT));

        assertFalse(com.alex.mycelialmind.world.SinkholeEcosystemEngine.isBreachSealed(true, false));
        assertTrue(com.alex.mycelialmind.world.SinkholeEcosystemEngine.isBreachSealed(false, false));
        assertTrue(com.alex.mycelialmind.world.SinkholeEcosystemEngine.isBreachSealed(true, true));

        assertTrue(com.alex.mycelialmind.world.structure.StructureProgressionPolicy.sinkholeRarityChance(
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT)
                > com.alex.mycelialmind.world.structure.StructureProgressionPolicy.sinkholeRarityChance(
                        com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND));
        assertEquals(
                320,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.sinkholeMinSpacing(
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT));
        assertEquals(
                160,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.sinkholeMinSpawnDistance(
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT));
        assertEquals(
                80,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.sinkholeMinSpawnDistance(
                        com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND));
        assertEquals(
                64,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.sinkholeNodeClearance(
                        com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND));
    }

    @Test
    void terrainPlacementPolicyEvaluatesSpawnSafetySlopesFluidsAndFoundations() {
        assertTrue(com.alex.mycelialmind.world.TerrainPlacementPolicy.isWithinSpawnSafeZone(10, 10, 0, 0, 64));
        assertFalse(com.alex.mycelialmind.world.TerrainPlacementPolicy.isWithinSpawnSafeZone(64, 0, 0, 0, 64));
        assertFalse(com.alex.mycelialmind.world.TerrainPlacementPolicy.isWithinSpawnSafeZone(0, 0, 0, 0, 0));

        var flatSlope =
                com.alex.mycelialmind.world.TerrainPlacementPolicy.evaluateSlopeMetrics(new int[] {64, 65, 67, 64}, 3);
        assertTrue(flatSlope.valid());
        assertEquals(64, flatSlope.minY());
        assertEquals(67, flatSlope.maxY());
        assertEquals(3, flatSlope.deltaY());

        var cliffSlope =
                com.alex.mycelialmind.world.TerrainPlacementPolicy.evaluateSlopeMetrics(new int[] {64, 68, 64}, 3);
        assertFalse(cliffSlope.valid());
        assertEquals(4, cliffSlope.deltaY());
        assertFalse(com.alex.mycelialmind.world.TerrainPlacementPolicy.evaluateSlopeMetrics(null, 3)
                .valid());
        assertFalse(com.alex.mycelialmind.world.TerrainPlacementPolicy.evaluateSlopeMetrics(new int[] {}, 3)
                .valid());

        assertTrue(com.alex.mycelialmind.world.TerrainPlacementPolicy.isSubterraneanFluidSafe(0, 0, 100));
        assertTrue(com.alex.mycelialmind.world.TerrainPlacementPolicy.isSubterraneanFluidSafe(4, 0, 100));
        assertFalse(com.alex.mycelialmind.world.TerrainPlacementPolicy.isSubterraneanFluidSafe(0, 1, 100));
        assertFalse(com.alex.mycelialmind.world.TerrainPlacementPolicy.isSubterraneanFluidSafe(13, 0, 200));
        assertFalse(com.alex.mycelialmind.world.TerrainPlacementPolicy.isSubterraneanFluidSafe(8, 0, 20));

        assertEquals(0, com.alex.mycelialmind.world.TerrainPlacementPolicy.computeAdaptiveFoundationDepth(64, 66, 8));
        assertEquals(3, com.alex.mycelialmind.world.TerrainPlacementPolicy.computeAdaptiveFoundationDepth(64, 61, 8));
        assertEquals(8, com.alex.mycelialmind.world.TerrainPlacementPolicy.computeAdaptiveFoundationDepth(64, 50, 8));

        assertEquals(
                64,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceOutbreakMinSpawnDistance(
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT));
        assertEquals(
                56,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceOutbreakMinSpawnDistance(
                        com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED));
        assertEquals(
                48,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceOutbreakMinSpawnDistance(
                        com.alex.mycelialmind.hive.HiveProgressionTier.ADAPTIVE));
        assertEquals(
                48,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceOutbreakMinSpawnDistance(
                        com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND));
        assertEquals(
                72,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceHiveMinSpawnDistance(
                        com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND));
    }

    @Test
    void cavernColumnProbingSelectsDryFloorWithHeadroomClosestToPreferred() {
        int baseY = 20;
        boolean[] solid = new boolean[100];
        boolean[] fluid = new boolean[100];
        for (int i = 0; i <= 10; i++) {
            solid[i] = true; // lower floor at offset 10 (Y=30), headroom 12
        }
        for (int i = 23; i <= 40; i++) {
            if (i >= 25 && i <= 35) {
                fluid[i] = true; // flooded aquifer pocket
            } else {
                solid[i] = true; // main floor at offset 40 (Y=60), headroom 32
            }
        }
        for (int i = 73; i <= 75; i++) {
            solid[i] = true; // upper balcony at offset 75 (Y=95), headroom 22
        }
        solid[98] = true;
        solid[99] = true;

        var mainRes =
                com.alex.mycelialmind.world.TerrainPlacementPolicy.findCavernFloorInColumn(solid, fluid, baseY, 20, 64);
        assertTrue(mainRes.valid());
        assertEquals(60, mainRes.floorY());
        assertEquals(32, mainRes.headroom());

        var upperRes =
                com.alex.mycelialmind.world.TerrainPlacementPolicy.findCavernFloorInColumn(solid, fluid, baseY, 20, 92);
        assertTrue(upperRes.valid());
        assertEquals(95, upperRes.floorY());
        assertEquals(22, upperRes.headroom());

        var crampedRes =
                com.alex.mycelialmind.world.TerrainPlacementPolicy.findCavernFloorInColumn(solid, fluid, baseY, 40, 64);
        assertFalse(crampedRes.valid());

        assertEquals(
                52,
                com.alex.mycelialmind.world.TerrainPlacementPolicy.selectBestCavernAnchorY(
                        new int[] {32, 60, 48, 70, 52}, 40, 28, 128));
        assertEquals(
                50,
                com.alex.mycelialmind.world.TerrainPlacementPolicy.selectBestCavernAnchorY(
                        new int[] {60, 70, 52}, 40, 28, 50));
        assertEquals(
                44,
                com.alex.mycelialmind.world.TerrainPlacementPolicy.selectBestCavernAnchorY(new int[] {}, 44, 28, 128));
    }

    @Test
    void cavernFloorSpreadRejectsSteepVarianceAndAcceptsLevelChamber() {
        var flat = com.alex.mycelialmind.world.TerrainPlacementPolicy.evaluateCavernFloorSpread(
                new int[] {46, 48, 50, 47, 52}, 12);
        assertTrue(flat.valid());
        assertEquals(6, flat.deltaY());

        var cliff = com.alex.mycelialmind.world.TerrainPlacementPolicy.evaluateCavernFloorSpread(
                new int[] {34, 48, 62, 50, 44}, 12);
        assertFalse(cliff.valid());
        assertEquals(28, cliff.deltaY());

        int[] withShelfOutlier = {48, 49, 50, 47, 84};
        int[] clusterOk = com.alex.mycelialmind.world.TerrainPlacementPolicy.selectConsistentFloorCluster(
                withShelfOutlier, 49, 14);
        assertEquals(4, clusterOk.length);
        assertTrue(com.alex.mycelialmind.world.TerrainPlacementPolicy.evaluateCavernFloorSpread(clusterOk, 14)
                .valid());

        int[] scatteredSlope = {30, 40, 50, 65, 80};
        int[] clusterRejected =
                com.alex.mycelialmind.world.TerrainPlacementPolicy.selectConsistentFloorCluster(scatteredSlope, 50, 14);
        assertTrue(clusterRejected.length < 4);
    }

    @Test
    void subterraneanChamberVolumeSafetyRejectsLavaAndVoid() {
        assertTrue(com.alex.mycelialmind.world.TerrainPlacementPolicy.isSubterraneanChamberVolumeSafe(60, 4, 0, 100));
        assertFalse(com.alex.mycelialmind.world.TerrainPlacementPolicy.isSubterraneanChamberVolumeSafe(60, 4, 1, 100));
        assertFalse(com.alex.mycelialmind.world.TerrainPlacementPolicy.isSubterraneanChamberVolumeSafe(60, 16, 0, 100));
        assertFalse(com.alex.mycelialmind.world.TerrainPlacementPolicy.isSubterraneanChamberVolumeSafe(20, 0, 0, 100));
    }

    @Test
    void surfaceBiomeStyleClassifierMapsAllClimates() {
        assertEquals(
                com.alex.mycelialmind.world.TerrainPlacementPolicy.SurfaceBiomeStyle.COLD_SNOW,
                com.alex.mycelialmind.world.TerrainPlacementPolicy.classifySurfaceBiomeStyle(
                        true, false, false, false));
        assertEquals(
                com.alex.mycelialmind.world.TerrainPlacementPolicy.SurfaceBiomeStyle.ARID_SAND,
                com.alex.mycelialmind.world.TerrainPlacementPolicy.classifySurfaceBiomeStyle(
                        false, true, false, false));
        assertEquals(
                com.alex.mycelialmind.world.TerrainPlacementPolicy.SurfaceBiomeStyle.SWAMP_MUD,
                com.alex.mycelialmind.world.TerrainPlacementPolicy.classifySurfaceBiomeStyle(
                        false, false, true, false));
        assertEquals(
                com.alex.mycelialmind.world.TerrainPlacementPolicy.SurfaceBiomeStyle.TAIGA_PODZOL,
                com.alex.mycelialmind.world.TerrainPlacementPolicy.classifySurfaceBiomeStyle(
                        false, false, false, true));
        assertEquals(
                com.alex.mycelialmind.world.TerrainPlacementPolicy.SurfaceBiomeStyle.TEMPERATE,
                com.alex.mycelialmind.world.TerrainPlacementPolicy.classifySurfaceBiomeStyle(
                        false, false, false, false));
    }

    @Test
    void endIslandFootprintRejectsMainArenaAndAcceptsOuterRing() {
        assertFalse(com.alex.mycelialmind.world.TerrainPlacementPolicy.isEndIslandFootprintSafe(0, 0));
        assertFalse(com.alex.mycelialmind.world.TerrainPlacementPolicy.isEndIslandFootprintSafe(700, 700));
        assertTrue(com.alex.mycelialmind.world.TerrainPlacementPolicy.isEndIslandFootprintSafe(1000, 0));
        assertTrue(com.alex.mycelialmind.world.TerrainPlacementPolicy.isEndIslandFootprintSafe(-900, 500));
    }

    @Test
    void caveBiomeDegradeSelectsDistinctBlocksForAllArchetypes() {
        String base = "minecraft:deepslate_bricks";
        assertEquals(
                "minecraft:moss_block",
                com.alex.mycelialmind.world.structure.MycelialBiomeDegradeProcessor.selectAdaptedBlockId(
                        com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.LUSH, base, 0, 0));
        assertEquals(
                "minecraft:dripstone_block",
                com.alex.mycelialmind.world.structure.MycelialBiomeDegradeProcessor.selectAdaptedBlockId(
                        com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.DRIPSTONE,
                        base,
                        1,
                        0));
        assertEquals(
                "minecraft:sculk",
                com.alex.mycelialmind.world.structure.MycelialBiomeDegradeProcessor.selectAdaptedBlockId(
                        com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.DEEP_DARK,
                        base,
                        0,
                        0));
        assertEquals(
                "mycelialmind:creeping_mycelium",
                com.alex.mycelialmind.world.structure.MycelialBiomeDegradeProcessor.selectAdaptedBlockId(
                        com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.DEEP_MYCELIUM,
                        base,
                        0,
                        0));
        assertEquals(
                base,
                com.alex.mycelialmind.world.structure.MycelialBiomeDegradeProcessor.selectAdaptedBlockId(
                        com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.TEMPERATE,
                        base,
                        0,
                        0));
        assertEquals(
                base,
                com.alex.mycelialmind.world.structure.MycelialBiomeDegradeProcessor.selectAdaptedBlockId(
                        com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.LUSH, base, 0, 5));
    }

    @Test
    void wfcCavernLayoutEnforcesStrictAdjacencyAndHandlesInvalidDimensions() {
        assertEquals(0, com.alex.mycelialmind.world.WfcCavernLayout.generate(0, 5, 1L).length);
        assertEquals(0, com.alex.mycelialmind.world.WfcCavernLayout.generate(5, 0, 1L).length);
        assertEquals(0, com.alex.mycelialmind.world.WfcCavernLayout.generate(-3, 4, 1L).length);

        long[] seeds = {42L, 1337L, 99999L, -7L};
        int[][] sizes = {{4, 4}, {8, 8}, {12, 10}};
        for (int[] size : sizes) {
            for (long seed : seeds) {
                var grid = com.alex.mycelialmind.world.WfcCavernLayout.generate(size[0], size[1], seed);
                assertEquals(size[1], grid.length);
                assertEquals(size[0], grid[0].length);
                assertTrue(com.alex.mycelialmind.world.WfcCavernLayout.verifyAdjacency(grid));
            }
        }

        assertFalse(com.alex.mycelialmind.world.WfcCavernLayout.verifyAdjacency(null));
        assertFalse(com.alex.mycelialmind.world.WfcCavernLayout.verifyAdjacency(
                new com.alex.mycelialmind.world.WfcCavernLayout.Tile[0][0]));
        assertFalse(com.alex.mycelialmind.world.WfcCavernLayout.verifyAdjacency(
                new com.alex.mycelialmind.world.WfcCavernLayout.Tile[][] {
                    {
                        com.alex.mycelialmind.world.WfcCavernLayout.Tile.STONE,
                        com.alex.mycelialmind.world.WfcCavernLayout.Tile.MYCELIUM_CORE
                    }
                }));
        assertFalse(com.alex.mycelialmind.world.WfcCavernLayout.Tile.STONE.isMycelial());
        assertTrue(com.alex.mycelialmind.world.WfcCavernLayout.Tile.MYCELIUM_BORDER_N.isMycelial());
    }

    @Test
    void sinkholeEcosystemEngineHandlesNullTiersNaNInfinityAndBoundaryHeights() {
        assertEquals(14, com.alex.mycelialmind.world.SinkholeEcosystemEngine.computeUpdraftHeight(null, false));
        assertEquals(
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.PURIFIED_UPDRAFT_HEIGHT,
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.computeUpdraftHeight(null, true));
        assertEquals(
                0.05D,
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.computePassiveThreatPulse(null, false, true),
                1.0E-9D);
        assertEquals(
                10.0D,
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.computeRootKeeperAggroRange(null, false),
                1.0E-9D);
        assertEquals(
                0.12F, com.alex.mycelialmind.world.SinkholeEcosystemEngine.computeSapRegrowthChance(null), 1.0E-6F);

        assertEquals(
                0.0D,
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.computeUpdraftVerticalBoost(Double.NaN, 14, false),
                1.0E-9D);
        assertEquals(
                0.0D,
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.computeUpdraftVerticalBoost(
                        Double.POSITIVE_INFINITY, 14, false),
                1.0E-9D);
        assertEquals(
                0.0D,
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.computeUpdraftVerticalBoost(-0.1D, 14, false),
                1.0E-9D);
        assertEquals(
                0.0D,
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.computeUpdraftVerticalBoost(14.1D, 14, false),
                1.0E-9D);
        assertEquals(
                0.0D,
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.computeUpdraftVerticalBoost(2.0D, 0, false),
                1.0E-9D);
        assertEquals(
                0.16D,
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.computeUpdraftVerticalBoost(0.0D, 14, false),
                1.0E-9D);
        assertEquals(
                0.08D,
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.computeUpdraftVerticalBoost(14.0D, 14, false),
                1.0E-9D);
        assertEquals(
                -0.06D,
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.computeUpdraftVerticalBoost(5.0D, 14, true),
                1.0E-9D);
    }

    @Test
    void worldgenAuditEpigeneticAndSinkholeRecordsSerializeCleanly() {
        var epi = new com.alex.mycelialmind.world.WorldgenAuditEngine.EpigeneticAuditStats(4, 1, 2, 1, 42.34D, 19.67D);
        var epiJson = epi.toJson();
        assertEquals(4, epiJson.get("chunks_sampled").getAsInt());
        assertEquals(1, epiJson.get("cauterized_scar_chunks").getAsInt());
        assertEquals(2, epiJson.get("hyper_saturated_chunks").getAsInt());
        assertEquals(1, epiJson.get("hijacked_chunks").getAsInt());
        assertEquals(42.3D, epiJson.get("mean_spore_saturation").getAsDouble(), 1.0E-9D);
        assertEquals(19.7D, epiJson.get("mean_purification_trauma").getAsDouble(), 1.0E-9D);

        var sink = new com.alex.mycelialmind.world.WorldgenAuditEngine.SinkholeAuditStats(3, 2, 1, 7);
        var sinkJson = sink.toJson();
        assertEquals(3, sinkJson.get("updraft_vents_total").getAsInt());
        assertEquals(2, sinkJson.get("active_updraft_vents").getAsInt());
        assertEquals(1, sinkJson.get("purified_updraft_vents").getAsInt());
        assertEquals(7, sinkJson.get("root_sap_moss_blocks").getAsInt());
    }

    @Test
    void doctrineFortificationProcessorDeterministicStrideAndCodecExist() {
        assertNotNull(com.alex.mycelialmind.world.structure.DoctrineFortificationProcessor.CODEC);
        assertFalse(com.alex.mycelialmind.world.structure.DoctrineFortificationProcessor.shouldMutate(
                new BlockPos(0, 64, 0), 0L));
        BlockPos origin = new BlockPos(0, 0, 0);
        assertTrue(com.alex.mycelialmind.world.structure.DoctrineFortificationProcessor.shouldMutate(origin, 5L));
        boolean same = com.alex.mycelialmind.world.structure.DoctrineFortificationProcessor.shouldMutate(
                        new BlockPos(7, 13, 19), 5L)
                == com.alex.mycelialmind.world.structure.DoctrineFortificationProcessor.shouldMutate(
                        new BlockPos(7, 13, 19), 5L);
        assertTrue(same);
    }

    @Test
    void wfcArena41x41GridSatisfiesStrictAdjacency() {
        var grid = com.alex.mycelialmind.world.WfcCavernLayout.generate(41, 41, 12345L);
        assertEquals(41, grid.length);
        assertEquals(41, grid[0].length);
        assertTrue(com.alex.mycelialmind.world.WfcCavernLayout.verifyAdjacency(grid));
    }

    @Test
    void netherBiomeDegradeSelectsDistinctBlocksForAllNetherArchetypes() {
        String base = "minecraft:polished_blackstone_bricks";
        assertEquals(
                "minecraft:soul_soil",
                com.alex.mycelialmind.world.structure.MycelialBiomeDegradeProcessor.selectAdaptedBlockId(
                        com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.SOUL_SAND_VALLEY,
                        base,
                        0,
                        0));
        assertEquals(
                "minecraft:bone_block",
                com.alex.mycelialmind.world.structure.MycelialBiomeDegradeProcessor.selectAdaptedBlockId(
                        com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.SOUL_SAND_VALLEY,
                        base,
                        2,
                        0));
        assertEquals(
                "minecraft:crimson_nylium",
                com.alex.mycelialmind.world.structure.MycelialBiomeDegradeProcessor.selectAdaptedBlockId(
                        com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.CRIMSON_FOREST,
                        base,
                        0,
                        0));
        assertEquals(
                "minecraft:warped_wart_block",
                com.alex.mycelialmind.world.structure.MycelialBiomeDegradeProcessor.selectAdaptedBlockId(
                        com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.WARPED_FOREST,
                        base,
                        2,
                        1));
        assertEquals(
                "minecraft:basalt",
                com.alex.mycelialmind.world.structure.MycelialBiomeDegradeProcessor.selectAdaptedBlockId(
                        com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.BASALT_DELTAS,
                        base,
                        1,
                        0));
    }

    @Test
    void sinkholeFeatureAdaptsThroatAndCavernFloraByBiomeAndDoctrine() {
        assertEquals(
                "minecraft:moss_block",
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.selectThroatAccentBlockId(
                        com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.LUSH,
                        com.alex.mycelialmind.hive.HiveDoctrine.DORMANT));
        assertEquals(
                "minecraft:dripstone_block",
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.selectThroatAccentBlockId(
                        com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.DRIPSTONE,
                        com.alex.mycelialmind.hive.HiveDoctrine.DORMANT));
        assertEquals(
                "minecraft:sculk",
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.selectThroatAccentBlockId(
                        com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.DEEP_DARK,
                        com.alex.mycelialmind.hive.HiveDoctrine.DORMANT));
        assertEquals(
                "mycelialmind:mycelial_arch_brick",
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.selectThroatAccentBlockId(
                        com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.DEEP_MYCELIUM,
                        com.alex.mycelialmind.hive.HiveDoctrine.DORMANT));
        assertEquals(
                "mycelialmind:chitin_pillar",
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.selectThroatAccentBlockId(
                        com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.TEMPERATE,
                        com.alex.mycelialmind.hive.HiveDoctrine.SIEGE_ASSAULT));
        assertEquals(
                "mycelialmind:root_sap_moss",
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.selectThroatAccentBlockId(
                        com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.TEMPERATE,
                        com.alex.mycelialmind.hive.HiveDoctrine.RECOVERY));
        assertEquals(
                "mycelialmind:creeping_mycelium",
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.selectThroatAccentBlockId(
                        com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.TEMPERATE,
                        com.alex.mycelialmind.hive.HiveDoctrine.ADAPTIVE_HUNT));
        assertEquals(
                "mycelialmind:mycelial_stone",
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.selectThroatAccentBlockId(
                        com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.TEMPERATE,
                        com.alex.mycelialmind.hive.HiveDoctrine.DORMANT));

        assertEquals(
                "mycelialmind:spore_vent",
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.selectCavernFloraBlockId(
                        com.alex.mycelialmind.hive.HiveDoctrine.SIEGE_ASSAULT));
        assertEquals(
                "mycelialmind:root_sap_moss",
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.selectCavernFloraBlockId(
                        com.alex.mycelialmind.hive.HiveDoctrine.RECOVERY));
        assertEquals(
                "mycelialmind:spore_bulb",
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.selectCavernFloraBlockId(
                        com.alex.mycelialmind.hive.HiveDoctrine.ADAPTIVE_HUNT));
        assertEquals(
                "mycelialmind:bioluminescent_mycelial_cap",
                com.alex.mycelialmind.world.SinkholeEcosystemEngine.selectCavernFloraBlockId(
                        com.alex.mycelialmind.hive.HiveDoctrine.DORMANT));
    }

    @Test
    void outbreakFeatureAdaptsRimAndFloraByBiomeEpigeneticsAndDoctrine() {
        assertEquals(
                "mycelialmind:chitin_pillar",
                com.alex.mycelialmind.world.TerrainPlacementPolicy.selectOutbreakRimBlockId(
                        com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.LUSH,
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.CAUTERIZED_SCAR,
                        com.alex.mycelialmind.hive.HiveDoctrine.DORMANT));
        assertEquals(
                "mycelialmind:luminescent_amber_vein",
                com.alex.mycelialmind.world.TerrainPlacementPolicy.selectOutbreakRimBlockId(
                        com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.TEMPERATE,
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.HYPER_SATURATED,
                        com.alex.mycelialmind.hive.HiveDoctrine.DORMANT));
        assertEquals(
                "minecraft:moss_block",
                com.alex.mycelialmind.world.TerrainPlacementPolicy.selectOutbreakRimBlockId(
                        com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.LUSH,
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                        com.alex.mycelialmind.hive.HiveDoctrine.DORMANT));
        assertEquals(
                "minecraft:sculk",
                com.alex.mycelialmind.world.TerrainPlacementPolicy.selectOutbreakRimBlockId(
                        com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.DEEP_DARK,
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                        com.alex.mycelialmind.hive.HiveDoctrine.DORMANT));
        assertEquals(
                "mycelialmind:root_sap_moss",
                com.alex.mycelialmind.world.TerrainPlacementPolicy.selectOutbreakRimBlockId(
                        com.alex.mycelialmind.world.TerrainPlacementPolicy.CaveBiomeDegradeStyle.TEMPERATE,
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                        com.alex.mycelialmind.hive.HiveDoctrine.RECOVERY));

        assertEquals(
                "mycelialmind:mycelial_arch_brick",
                com.alex.mycelialmind.world.TerrainPlacementPolicy.selectOutbreakFloraBlockId(
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.CAUTERIZED_SCAR,
                        com.alex.mycelialmind.hive.HiveDoctrine.SIEGE_ASSAULT,
                        2));
        assertEquals(
                "mycelialmind:spore_bulb",
                com.alex.mycelialmind.world.TerrainPlacementPolicy.selectOutbreakFloraBlockId(
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.HYPER_SATURATED,
                        com.alex.mycelialmind.hive.HiveDoctrine.DORMANT,
                        4));
        assertEquals(
                "mycelialmind:spore_vent",
                com.alex.mycelialmind.world.TerrainPlacementPolicy.selectOutbreakFloraBlockId(
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                        com.alex.mycelialmind.hive.HiveDoctrine.DORMANT,
                        2));
        assertEquals(
                "mycelialmind:bioluminescent_mycelial_cap",
                com.alex.mycelialmind.world.TerrainPlacementPolicy.selectOutbreakFloraBlockId(
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                        com.alex.mycelialmind.hive.HiveDoctrine.DORMANT,
                        4));
    }

    @Test
    void outbreakNaturalGrowthScalesAdvanceChanceAndStepsByEpigeneticsAndDoctrine() {
        assertEquals(
                0.25F,
                com.alex.mycelialmind.world.OutbreakNaturalGrowth.computeGrowthAdvanceChance(
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.CAUTERIZED_SCAR,
                        com.alex.mycelialmind.hive.HiveDoctrine.DORMANT),
                1.0E-6F);
        assertEquals(
                1.0F,
                com.alex.mycelialmind.world.OutbreakNaturalGrowth.computeGrowthAdvanceChance(
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                        com.alex.mycelialmind.hive.HiveDoctrine.DORMANT),
                1.0E-6F);
        assertEquals(
                1.0F,
                com.alex.mycelialmind.world.OutbreakNaturalGrowth.computeGrowthAdvanceChance(
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.HYPER_SATURATED,
                        com.alex.mycelialmind.hive.HiveDoctrine.SIEGE_ASSAULT),
                1.0E-6F);

        assertEquals(
                1,
                com.alex.mycelialmind.world.OutbreakNaturalGrowth.computeMaxGrowthSteps(
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.CAUTERIZED_SCAR,
                        com.alex.mycelialmind.hive.HiveDoctrine.SIEGE_ASSAULT));
        assertEquals(
                2,
                com.alex.mycelialmind.world.OutbreakNaturalGrowth.computeMaxGrowthSteps(
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.HYPER_SATURATED,
                        com.alex.mycelialmind.hive.HiveDoctrine.DORMANT));
        assertEquals(
                2,
                com.alex.mycelialmind.world.OutbreakNaturalGrowth.computeMaxGrowthSteps(
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                        com.alex.mycelialmind.hive.HiveDoctrine.SIEGE_ASSAULT));
        assertEquals(
                1,
                com.alex.mycelialmind.world.OutbreakNaturalGrowth.computeMaxGrowthSteps(
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                        com.alex.mycelialmind.hive.HiveDoctrine.DORMANT));
    }

    @Test
    void outbreakEmergenceAndSurfaceFissureScaleByEpigeneticsAndDoctrine() {
        assertEquals(
                250,
                com.alex.mycelialmind.world.OutbreakSurfaceEmergence.computeEmergenceRollBound(
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.CAUTERIZED_SCAR,
                        com.alex.mycelialmind.hive.HiveDoctrine.DORMANT));
        assertEquals(
                50,
                com.alex.mycelialmind.world.OutbreakSurfaceEmergence.computeEmergenceRollBound(
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.HYPER_SATURATED,
                        com.alex.mycelialmind.hive.HiveDoctrine.DORMANT));
        assertEquals(
                60,
                com.alex.mycelialmind.world.OutbreakSurfaceEmergence.computeEmergenceRollBound(
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                        com.alex.mycelialmind.hive.HiveDoctrine.SIEGE_ASSAULT));
        assertEquals(
                80,
                com.alex.mycelialmind.world.OutbreakSurfaceEmergence.computeEmergenceRollBound(
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                        com.alex.mycelialmind.hive.HiveDoctrine.ADAPTIVE_HUNT));
        assertEquals(
                100,
                com.alex.mycelialmind.world.OutbreakSurfaceEmergence.computeEmergenceRollBound(
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                        com.alex.mycelialmind.hive.HiveDoctrine.DORMANT));

        assertEquals(
                0,
                com.alex.mycelialmind.world.OutbreakSurfaceEmergence.computeSinkholeRollBound(
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.CAUTERIZED_SCAR,
                        com.alex.mycelialmind.hive.HiveDoctrine.SIEGE_ASSAULT));
        assertEquals(
                2,
                com.alex.mycelialmind.world.OutbreakSurfaceEmergence.computeSinkholeRollBound(
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.HYPER_SATURATED,
                        com.alex.mycelialmind.hive.HiveDoctrine.DORMANT));
        assertEquals(
                2,
                com.alex.mycelialmind.world.OutbreakSurfaceEmergence.computeSinkholeRollBound(
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                        com.alex.mycelialmind.hive.HiveDoctrine.SIEGE_ASSAULT));
        assertEquals(
                3,
                com.alex.mycelialmind.world.OutbreakSurfaceEmergence.computeSinkholeRollBound(
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                        com.alex.mycelialmind.hive.HiveDoctrine.DORMANT));

        assertTrue(com.alex.mycelialmind.world.SurfaceOutbreakFissure.isBlockedByEpigenetics(
                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.CAUTERIZED_SCAR));
        assertFalse(com.alex.mycelialmind.world.SurfaceOutbreakFissure.isBlockedByEpigenetics(
                com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED));
        assertEquals(
                "mycelialmind:spore_vent",
                com.alex.mycelialmind.world.SurfaceOutbreakFissure.selectSurfaceMarkerBlockId(
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                        com.alex.mycelialmind.hive.HiveDoctrine.SIEGE_ASSAULT));
        assertEquals(
                "mycelialmind:root_sap_moss",
                com.alex.mycelialmind.world.SurfaceOutbreakFissure.selectSurfaceMarkerBlockId(
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                        com.alex.mycelialmind.hive.HiveDoctrine.RECOVERY));
        assertEquals(
                "mycelialmind:spore_bulb",
                com.alex.mycelialmind.world.SurfaceOutbreakFissure.selectSurfaceMarkerBlockId(
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED,
                        com.alex.mycelialmind.hive.HiveDoctrine.ADAPTIVE_HUNT));
        assertEquals(
                "mycelialmind:luminescent_amber_vein",
                com.alex.mycelialmind.world.SurfaceOutbreakFissure.selectSurfaceMarkerBlockId(
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.HYPER_SATURATED,
                        com.alex.mycelialmind.hive.HiveDoctrine.SIEGE_ASSAULT));
    }

    @Test
    void edaphicPropagationEngineModelsHydrologyPorosityThermalTrenchesAndPedogenesis() {
        var mud = new com.alex.mycelialmind.world.EdaphicPropagationEngine.EdaphicProfile(
                true,
                1.65F,
                0.92F,
                0.95F,
                1.75F,
                com.alex.mycelialmind.world.EdaphicPropagationEngine.WeatheringKind.CREEPING_MYCELIUM);
        var sand = new com.alex.mycelialmind.world.EdaphicPropagationEngine.EdaphicProfile(
                true,
                0.30F,
                0.22F,
                0.08F,
                0.15F,
                com.alex.mycelialmind.world.EdaphicPropagationEngine.WeatheringKind.AUTO);
        var stone = new com.alex.mycelialmind.world.EdaphicPropagationEngine.EdaphicProfile(
                true,
                0.85F,
                0.36F,
                0.35F,
                0.35F,
                com.alex.mycelialmind.world.EdaphicPropagationEngine.WeatheringKind.MYCELIAL_STONE);
        var deepslate = new com.alex.mycelialmind.world.EdaphicPropagationEngine.EdaphicProfile(
                true,
                0.65F,
                0.22F,
                0.30F,
                0.30F,
                com.alex.mycelialmind.world.EdaphicPropagationEngine.WeatheringKind.MYCELIAL_STONE);

        var buriedWet = new com.alex.mycelialmind.world.EdaphicPropagationEngine.LocalEnvironment(
                false, false, 2, 0, false, 16, 2, 60.0F, 0.0F, false);
        var buriedDryHot = new com.alex.mycelialmind.world.EdaphicPropagationEngine.LocalEnvironment(
                false, false, 0, 2, false, 12, 0, 0.0F, 0.0F, false);
        var buriedDry = new com.alex.mycelialmind.world.EdaphicPropagationEngine.LocalEnvironment(
                false, false, 0, 0, false, 12, 0, 0.0F, 0.0F, false);
        var scarEnv = new com.alex.mycelialmind.world.EdaphicPropagationEngine.LocalEnvironment(
                true, true, 0, 0, false, 12, 0, 10.0F, 80.0F, true);

        assertTrue(com.alex.mycelialmind.world.EdaphicPropagationEngine.canPenetrateSubsoil(mud, buriedWet));
        assertFalse(com.alex.mycelialmind.world.EdaphicPropagationEngine.canPenetrateSubsoil(sand, buriedDryHot));
        assertFalse(com.alex.mycelialmind.world.EdaphicPropagationEngine.canPenetrateSubsoil(deepslate, buriedDry));
        assertTrue(com.alex.mycelialmind.world.EdaphicPropagationEngine.canPenetrateSubsoil(deepslate, buriedWet));
        assertFalse(com.alex.mycelialmind.world.EdaphicPropagationEngine.canPenetrateSubsoil(stone, scarEnv));

        float mudScore = com.alex.mycelialmind.world.EdaphicPropagationEngine.scoreEdaphicCandidate(
                mud, buriedWet, com.alex.mycelialmind.hive.HiveDoctrine.FORAGING);
        float stoneScore = com.alex.mycelialmind.world.EdaphicPropagationEngine.scoreEdaphicCandidate(
                stone, buriedDry, com.alex.mycelialmind.hive.HiveDoctrine.FORAGING);
        assertTrue(mudScore > stoneScore && stoneScore > 0.0F);

        assertEquals(
                com.alex.mycelialmind.world.EdaphicPropagationEngine.PedogenesisOutcome.ROOT_SAP_MOSS,
                com.alex.mycelialmind.world.EdaphicPropagationEngine.resolvePedogenesisOutcome(
                        mud, buriedWet, com.alex.mycelialmind.hive.HiveDoctrine.RECOVERY));
        assertEquals(
                com.alex.mycelialmind.world.EdaphicPropagationEngine.PedogenesisOutcome.MYCELIAL_STONE,
                com.alex.mycelialmind.world.EdaphicPropagationEngine.resolvePedogenesisOutcome(
                        stone, buriedDry, com.alex.mycelialmind.hive.HiveDoctrine.FORAGING));
        assertTrue(com.alex.mycelialmind.world.EdaphicPropagationEngine.computeNodeNutrientGain(mud, 1.0F)
                > com.alex.mycelialmind.world.EdaphicPropagationEngine.computeNodeNutrientGain(stone, 0.3F));
        assertTrue(com.alex.mycelialmind.world.EdaphicPropagationEngine.computeEmergenceRollBound(100, 0.9F, 1.5F)
                < com.alex.mycelialmind.world.EdaphicPropagationEngine.computeEmergenceRollBound(100, 0.0F, 0.0F));
        assertTrue(com.alex.mycelialmind.world.EdaphicPropagationEngine.canWeatherDownwardToMycelialStone(
                stone, buriedWet, false));
        assertFalse(com.alex.mycelialmind.world.EdaphicPropagationEngine.canWeatherDownwardToMycelialStone(
                stone, buriedWet, true));
    }

    @Test
    void edaphicEngineSupportsThermotoleranceAndExploratoryHyphalSprouting() {
        var crimson = new com.alex.mycelialmind.world.EdaphicPropagationEngine.EdaphicProfile(
                true,
                1.25F,
                0.78F,
                0.38F,
                1.10F,
                com.alex.mycelialmind.world.EdaphicPropagationEngine.WeatheringKind.CREEPING_MYCELIUM);
        var mud = new com.alex.mycelialmind.world.EdaphicPropagationEngine.EdaphicProfile(
                true,
                1.65F,
                0.92F,
                0.95F,
                1.75F,
                com.alex.mycelialmind.world.EdaphicPropagationEngine.WeatheringKind.CREEPING_MYCELIUM);

        var hotNoTrait = new com.alex.mycelialmind.world.EdaphicPropagationEngine.LocalEnvironment(
                false, false, 0, 1, false, 10, 0, 0.0F, 0.0F, false, false);
        var hotThermo = new com.alex.mycelialmind.world.EdaphicPropagationEngine.LocalEnvironment(
                false, false, 0, 1, false, 10, 0, 0.0F, 0.0F, false, true);
        var extremeHeatThermo = new com.alex.mycelialmind.world.EdaphicPropagationEngine.LocalEnvironment(
                false, false, 0, 3, false, 10, 0, 0.0F, 0.0F, false, true);

        assertFalse(com.alex.mycelialmind.world.EdaphicPropagationEngine.canPenetrateSubsoil(crimson, hotNoTrait));
        assertTrue(com.alex.mycelialmind.world.EdaphicPropagationEngine.canPenetrateSubsoil(crimson, hotThermo));
        assertFalse(
                com.alex.mycelialmind.world.EdaphicPropagationEngine.canPenetrateSubsoil(crimson, extremeHeatThermo));
        assertTrue(com.alex.mycelialmind.world.EdaphicPropagationEngine.computeEffectiveMoisture(crimson, hotThermo)
                > com.alex.mycelialmind.world.EdaphicPropagationEngine.computeEffectiveMoisture(crimson, hotNoTrait));

        var humidDarkAir = new com.alex.mycelialmind.world.EdaphicPropagationEngine.LocalEnvironment(
                true, true, 1, 0, false, 14, 0, 30.0F, 0.0F, false, false);
        var humidScar = new com.alex.mycelialmind.world.EdaphicPropagationEngine.LocalEnvironment(
                true, true, 1, 0, false, 14, 0, 30.0F, 70.0F, true, false);
        assertTrue(com.alex.mycelialmind.world.EdaphicPropagationEngine.canSproutExploratoryHyphalVein(
                mud, humidDarkAir, 4, false));
        assertFalse(com.alex.mycelialmind.world.EdaphicPropagationEngine.canSproutExploratoryHyphalVein(
                mud, humidDarkAir, 10, false));
        assertFalse(com.alex.mycelialmind.world.EdaphicPropagationEngine.canSproutExploratoryHyphalVein(
                mud, humidDarkAir, 4, true));
        assertFalse(com.alex.mycelialmind.world.EdaphicPropagationEngine.canSproutExploratoryHyphalVein(
                mud, humidScar, 4, false));
        assertFalse(com.alex.mycelialmind.world.EdaphicPropagationEngine.canSproutExploratoryHyphalVein(
                crimson, hotThermo, 4, false));
    }
}
