package com.alex.mycelialmind;

import static org.junit.jupiter.api.Assertions.*;

import com.alex.mycelialmind.block.MyceliumSpreadPolicy;
import com.alex.mycelialmind.client.particle.ParticleSpec;
import com.alex.mycelialmind.hive.EvolutionRank;
import com.alex.mycelialmind.hive.SynapticCommandSystem;
import com.alex.mycelialmind.util.ParticleEmissionBudget;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class HiveProgressionAndTelemetryUnitTest {
    @Test
    void particleQuadSizeStaysWithinRequestedBounds() {
        assertEquals(0.09F, ParticleSpec.limitQuadSize(0.01F));
        assertEquals(0.09F, ParticleSpec.limitQuadSize(0.065F * 0.35F));
        assertEquals(0.09F, ParticleSpec.limitQuadSize(0.065F));
        assertEquals(0.12F, ParticleSpec.limitQuadSize(0.12F));
        assertEquals(0.19F, ParticleSpec.limitQuadSize(0.19F));
        assertEquals(0.19F, ParticleSpec.limitQuadSize(1.04F));
        assertEquals(0.19F, ParticleSpec.limitQuadSize(2.16F));
        assertEquals(1.0F, ParticleSpec.proximityScale(2.25D));
        assertEquals(0.04F, ParticleSpec.proximityScale(0.09D), 0.0001F);
        assertTrue(ParticleSpec.limitQuadSize(1.04F) * ParticleSpec.proximityScale(0.09D) < 0.01F);
    }

    @Test
    void particleEmissionBudgetsClampAndScaleMonotonically() {
        assertEquals(0, ParticleEmissionBudget.clamp(-8));
        assertEquals(0, ParticleEmissionBudget.clamp(0));
        assertEquals(12, ParticleEmissionBudget.clamp(12));
        assertEquals(24, ParticleEmissionBudget.clamp(99));
        assertEquals(1.0, ParticleEmissionBudget.ambientDensity(1.0, 47, 2000.0));
        assertEquals(1.0, ParticleEmissionBudget.ambientDensity(1.0, 48, 256.0));
        assertEquals(0.5, ParticleEmissionBudget.ambientDensity(1.0, 48, 1024.0));
        assertEquals(0.25, ParticleEmissionBudget.ambientDensity(1.0, 48, 1025.0));
        assertEquals(0.375, ParticleEmissionBudget.ambientDensity(1.5, 48, 1025.0));
        assertEquals(12, ParticleEmissionBudget.scaled(12, 1.0));
        assertEquals(6, ParticleEmissionBudget.scaled(12, 0.5));
        assertEquals(18, ParticleEmissionBudget.scaled(12, 1.5));
        assertEquals(24, ParticleEmissionBudget.scaled(24, 10.0));
        assertEquals(12, ParticleEmissionBudget.scaled(12, Double.NaN));
        assertEquals(0, ParticleEmissionBudget.composition(-4, 0, 0));
        assertEquals(48, ParticleEmissionBudget.composition(24, 24, 24));
        assertEquals(30, ParticleEmissionBudget.composition(10, 20, 0));
    }

    @Test
    void myceliumSpreadChanceTriplesAttemptsForTheSameTickRolls() {
        int attemptsAtPreviousChance = 0;
        int attemptsAtNewDefault = 0;
        for (int i = 0; i < 10_000; i++) {
            double roll = i / 10_000.0;
            if (MyceliumSpreadPolicy.shouldAttempt(roll, 0.12)) {
                attemptsAtPreviousChance++;
            }
            if (MyceliumSpreadPolicy.shouldAttempt(roll, MyceliumSpreadPolicy.DEFAULT_CHANCE)) {
                attemptsAtNewDefault++;
            }
        }

        assertEquals(1_200, attemptsAtPreviousChance);
        assertEquals(3_600, attemptsAtNewDefault);
        assertEquals(3.0, (double) attemptsAtNewDefault / attemptsAtPreviousChance, 1.0E-9);
    }

    @Test
    void hiveProgressionTierScalesMonotonicallyWithThreat() {
        var dormant = com.alex.mycelialmind.hive.HiveProgressionTier.fromThreat(0.0);
        var awakened = com.alex.mycelialmind.hive.HiveProgressionTier.fromThreat(25.0);
        var adaptive = com.alex.mycelialmind.hive.HiveProgressionTier.fromThreat(50.0);
        var overmind = com.alex.mycelialmind.hive.HiveProgressionTier.fromThreat(85.0);

        assertEquals(com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, dormant);
        assertEquals(com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED, awakened);
        assertEquals(com.alex.mycelialmind.hive.HiveProgressionTier.ADAPTIVE, adaptive);
        assertEquals(com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND, overmind);

        assertTrue(awakened.healthMultiplier() > dormant.healthMultiplier());
        assertTrue(adaptive.healthMultiplier() > awakened.healthMultiplier());
        assertTrue(overmind.healthMultiplier() > adaptive.healthMultiplier());
        assertTrue(overmind.damageMultiplier() > adaptive.damageMultiplier());
        assertTrue(overmind.armorBonus() > adaptive.armorBonus());
        assertTrue(overmind.wavePromotionBonus() > adaptive.wavePromotionBonus());
    }

    @Test
    void livingBattlefieldAntiPillarAndCarrionRules() {
        var steps = com.alex.mycelialmind.hive.LivingBattlefieldSystem.computeAntiPillarStepPositions(
                new BlockPos(0, 64, 0), new BlockPos(2, 67, 0));
        assertEquals(2, steps.size());
        assertEquals(64, steps.get(0).getY());
        assertEquals(65, steps.get(1).getY());

        assertTrue(com.alex.mycelialmind.hive.LivingBattlefieldSystem.computeAntiPillarStepPositions(
                        new BlockPos(0, 64, 0), new BlockPos(2, 65, 0))
                .isEmpty());

        assertTrue(com.alex.mycelialmind.hive.LivingBattlefieldSystem.shouldDropCarrion(false, false, false));
        assertFalse(com.alex.mycelialmind.hive.LivingBattlefieldSystem.shouldDropCarrion(true, false, false));
        assertFalse(com.alex.mycelialmind.hive.LivingBattlefieldSystem.shouldDropCarrion(false, true, false));
        assertFalse(com.alex.mycelialmind.hive.LivingBattlefieldSystem.shouldDropCarrion(false, false, true));
    }

    @Test
    void adaptiveMobLootScalesWithRankStrainTraitsAndLooting() {
        var baseDrops = new java.util.ArrayList<com.alex.mycelialmind.world.MycelialLootSystem.AdaptiveDropSpec>();
        var eliteDrops = new java.util.ArrayList<com.alex.mycelialmind.world.MycelialLootSystem.AdaptiveDropSpec>();
        var crimsonDrops = new java.util.ArrayList<com.alex.mycelialmind.world.MycelialLootSystem.AdaptiveDropSpec>();

        var baseRng = net.minecraft.util.RandomSource.create(42L);
        var eliteRng = net.minecraft.util.RandomSource.create(42L);
        var crimsonRng = net.minecraft.util.RandomSource.create(42L);

        for (int i = 0; i < 120; i++) {
            baseDrops.addAll(com.alex.mycelialmind.world.MycelialLootSystem.computeAdaptiveMobDropSpecs(
                    EvolutionRank.BASE,
                    com.alex.mycelialmind.hive.HiveStrain.ORTHODOX,
                    com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT,
                    java.util.Set.of(),
                    false,
                    0,
                    baseRng));
            eliteDrops.addAll(com.alex.mycelialmind.world.MycelialLootSystem.computeAdaptiveMobDropSpecs(
                    EvolutionRank.ELITE,
                    com.alex.mycelialmind.hive.HiveStrain.AMBER,
                    com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND,
                    java.util.Set.of(com.alex.mycelialmind.hive.AdaptationTrait.FIRE_RESISTANT),
                    true,
                    3,
                    eliteRng));
            crimsonDrops.addAll(com.alex.mycelialmind.world.MycelialLootSystem.computeAdaptiveMobDropSpecs(
                    EvolutionRank.MUTATED,
                    com.alex.mycelialmind.hive.HiveStrain.CRIMSON,
                    com.alex.mycelialmind.hive.HiveProgressionTier.ADAPTIVE,
                    java.util.Set.of(com.alex.mycelialmind.hive.AdaptationTrait.MELEE_THORNS),
                    false,
                    2,
                    crimsonRng));
        }

        assertTrue(eliteDrops.size() > baseDrops.size());
        assertTrue(eliteDrops.stream()
                .anyMatch(s -> "mycelialmind:genetic_sample".equals(s.itemId())
                        && s.sampleTrait() == com.alex.mycelialmind.hive.AdaptationTrait.FIRE_RESISTANT));
        assertTrue(eliteDrops.stream()
                .anyMatch(s -> "mycelialmind:luminescent_amber_vein".equals(s.itemId())
                        || "mycelialmind:truce_pheromone".equals(s.itemId())));
        assertTrue(crimsonDrops.stream()
                .anyMatch(s -> "mycelialmind:spore_antidote".equals(s.itemId())
                        || "mycelialmind:volatile_engram".equals(s.itemId())));
        assertTrue(eliteDrops.stream().anyMatch(s -> s.armorRank() == EvolutionRank.MUTATED));

        // Same seed produces identical deterministic result
        var det1 = com.alex.mycelialmind.world.MycelialLootSystem.computeAdaptiveMobDropSpecs(
                EvolutionRank.ELITE,
                com.alex.mycelialmind.hive.HiveStrain.AMBER,
                com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND,
                java.util.Set.of(com.alex.mycelialmind.hive.AdaptationTrait.FIRE_RESISTANT),
                true,
                3,
                net.minecraft.util.RandomSource.create(77L));
        var det2 = com.alex.mycelialmind.world.MycelialLootSystem.computeAdaptiveMobDropSpecs(
                EvolutionRank.ELITE,
                com.alex.mycelialmind.hive.HiveStrain.AMBER,
                com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND,
                java.util.Set.of(com.alex.mycelialmind.hive.AdaptationTrait.FIRE_RESISTANT),
                true,
                3,
                net.minecraft.util.RandomSource.create(77L));
        assertEquals(det1, det2);
    }

    @Test
    void dimensionalHomeostasisStressDecayAcidAndFogMath() {
        assertEquals(
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage.STABLE,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.stageForStress(15.0));
        assertEquals(
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage.IRRITATED,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.stageForStress(40.0));
        assertEquals(
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage.IMMUNE_RESPONSE,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.stageForStress(70.0));

        double expStress =
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeExplosionStress(24, 4.0F, 1.0);
        assertTrue(expStress >= 35.0 && expStress <= 55.0);

        double excessPylonDelta =
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computePeriodicStressDelta(2, 0, 0);
        double calmDecay = com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computePeriodicStressDelta(1, 2, 0);
        double t2CalmDecay =
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computePeriodicStressDelta(1, 2, 2, 0);
        double t3CalmDecay =
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computePeriodicStressDelta(1, 3, 2, 0);
        double t3ExcessDelta =
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computePeriodicStressDelta(2, 3, 0, 0);
        double symbioticDecay =
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computePeriodicStressDelta(1, 2, 2);
        assertTrue(excessPylonDelta > 0.0);
        assertTrue(t3ExcessDelta > 0.0 && t3ExcessDelta < excessPylonDelta);
        assertTrue(calmDecay < 0.0);
        assertTrue(t3CalmDecay < t2CalmDecay && t2CalmDecay < calmDecay);
        assertTrue(symbioticDecay < calmDecay);

        assertFalse(com.alex.mycelialmind.world.DimensionalHomeostasisEngine.isForeignBlockId(
                "mycelialmind", "symbiotic_node", false, false, false));
        assertFalse(com.alex.mycelialmind.world.DimensionalHomeostasisEngine.isForeignBlockId(
                "mycelialmind", "mycelial_stone", false, false, false));
        assertTrue(com.alex.mycelialmind.world.DimensionalHomeostasisEngine.isForeignBlockId(
                "mycelialmind", "purification_pylon", false, false, false));
        assertTrue(com.alex.mycelialmind.world.DimensionalHomeostasisEngine.isForeignBlockId(
                "minecraft", "cobblestone", false, false, false));

        assertTrue(com.alex.mycelialmind.world.DimensionalHomeostasisEngine.isNaturalCavernCeilingId(
                "mycelialmind", "mycelial_stone"));
        assertFalse(com.alex.mycelialmind.world.DimensionalHomeostasisEngine.isNaturalCavernCeilingId(
                "mycelialmind", "reinforced_bio_barrier"));
        assertFalse(com.alex.mycelialmind.world.DimensionalHomeostasisEngine.isNaturalCavernCeilingId(
                "minecraft", "cobblestone"));

        float unarmoredAcid =
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeAcidRainDamage(2.0F, 0, false);
        float partialAcid =
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeAcidRainDamage(2.0F, 2, false);
        float fullChitinAcid =
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeAcidRainDamage(2.0F, 4, true);
        assertTrue(unarmoredAcid > partialAcid && partialAcid > fullChitinAcid);

        assertNull(com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeSporeFogRange(
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage.STABLE, 10.0, false, false));
        var immuneFog = com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeSporeFogRange(
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage.IMMUNE_RESPONSE,
                85.0,
                false,
                false);
        var thermalFog = com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeSporeFogRange(
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage.IMMUNE_RESPONSE,
                85.0,
                true,
                false);
        assertNotNull(immuneFog);
        assertNotNull(thermalFog);
        assertTrue(immuneFog.farPlane() <= 8.0F);
        assertTrue(thermalFog.farPlane() >= 30.0F);
    }

    @Test
    void clientHudPositionAndSporeFogScalingRespectBounds() {
        var topLeft = com.alex.mycelialmind.config.MycelialClientConfig.computeHudPosition(
                com.alex.mycelialmind.config.MycelialClientConfig.HudAnchor.TOP_LEFT, 480, 270, 204, 100, 0, 0);
        assertArrayEquals(new int[] {10, 10}, topLeft);

        var topRight = com.alex.mycelialmind.config.MycelialClientConfig.computeHudPosition(
                com.alex.mycelialmind.config.MycelialClientConfig.HudAnchor.TOP_RIGHT, 480, 270, 204, 100, 0, 0);
        assertArrayEquals(new int[] {480 - 204 - 10, 10}, topRight);

        var bottomLeft = com.alex.mycelialmind.config.MycelialClientConfig.computeHudPosition(
                com.alex.mycelialmind.config.MycelialClientConfig.HudAnchor.BOTTOM_LEFT, 480, 270, 204, 100, -50, 50);
        assertArrayEquals(new int[] {2, 270 - 100 - 2}, bottomLeft);

        var bottomRight = com.alex.mycelialmind.config.MycelialClientConfig.computeHudPosition(
                com.alex.mycelialmind.config.MycelialClientConfig.HudAnchor.BOTTOM_RIGHT, 480, 270, 204, 100, 50, -20);
        assertArrayEquals(new int[] {480 - 204 - 2, 270 - 100 - 30}, bottomRight);

        assertArrayEquals(
                new int[] {10, 82},
                com.alex.mycelialmind.config.MycelialClientConfig.avoidHudOverlap(
                        new int[] {10, 10}, 204, 100, 480, 270, 160, 40, 228, 38));
        assertArrayEquals(
                new int[] {10, 10},
                com.alex.mycelialmind.config.MycelialClientConfig.avoidHudOverlap(
                        new int[] {10, 10}, 100, 50, 480, 270, 160, 40, 228, 38));
        assertArrayEquals(
                new int[] {10, 66},
                com.alex.mycelialmind.config.MycelialClientConfig.avoidHudOverlap(
                        new int[] {10, 100}, 204, 100, 480, 270, 160, 170, 228, 38));

        // When neither vertical direction fits, use a side only if the whole panel fits.
        assertArrayEquals(
                new int[] {184, 20},
                com.alex.mycelialmind.config.MycelialClientConfig.avoidHudOverlap(
                        new int[] {120, 20}, 80, 150, 320, 180, 100, 10, 80, 160));
        assertArrayEquals(
                new int[] {16, 20},
                com.alex.mycelialmind.config.MycelialClientConfig.avoidHudOverlap(
                        new int[] {120, 20}, 80, 150, 220, 180, 100, 10, 100, 160));
        assertArrayEquals(
                new int[] {10, 20},
                com.alex.mycelialmind.config.MycelialClientConfig.avoidHudOverlap(
                        new int[] {10, 20}, 180, 150, 200, 180, 10, 10, 180, 160));

        assertEquals(
                72.0F,
                com.alex.mycelialmind.config.MycelialClientConfig.computeScaledFogFarPlane(72.0F, 8.0F, 1.0D),
                1.0E-4F);
        assertEquals(
                180.0F,
                com.alex.mycelialmind.config.MycelialClientConfig.computeScaledFogFarPlane(72.0F, 8.0F, 0.25D),
                1.0E-4F);
        assertEquals(
                180.0F,
                com.alex.mycelialmind.config.MycelialClientConfig.computeScaledFogFarPlane(72.0F, 8.0F, 0.05D),
                1.0E-4F);
        assertEquals(
                9.0F,
                com.alex.mycelialmind.config.MycelialClientConfig.computeScaledFogFarPlane(2.0F, 8.0F, 0.5D),
                1.0E-4F);
    }

    @Test
    void homeostasisLivingBattlefieldAndProgressionBoundariesHold() {
        assertEquals(0.0, com.alex.mycelialmind.world.DimensionalHomeostasisEngine.clampStress(Double.NaN));
        assertEquals(0.0, com.alex.mycelialmind.world.DimensionalHomeostasisEngine.clampStress(-5.0));
        assertEquals(100.0, com.alex.mycelialmind.world.DimensionalHomeostasisEngine.clampStress(150.0));
        assertEquals(
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage.STABLE,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.stageForStress(39.9));
        assertEquals(
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage.IRRITATED,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.stageForStress(40.0));
        assertEquals(
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage.IRRITATED,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.stageForStress(69.9));
        assertEquals(
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage.IMMUNE_RESPONSE,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.stageForStress(70.0));
        assertEquals(
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage.STABLE,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage.byId(-1));
        assertEquals(
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage.STABLE,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage.byId(99));

        assertFalse(com.alex.mycelialmind.world.DimensionalHomeostasisEngine.isForeignBlockId(
                "minecraft", "stone", true, false, false));
        assertFalse(com.alex.mycelialmind.world.DimensionalHomeostasisEngine.isForeignBlockId(
                "minecraft", "water", false, true, false));
        assertFalse(com.alex.mycelialmind.world.DimensionalHomeostasisEngine.isForeignBlockId(
                "minecraft", "bedrock", false, false, true));
        assertFalse(com.alex.mycelialmind.world.DimensionalHomeostasisEngine.isForeignBlockId(
                null, "stone", false, false, false));
        assertTrue(com.alex.mycelialmind.world.DimensionalHomeostasisEngine.isNaturalCavernCeilingId(
                "minecraft", "bedrock"));
        assertFalse(com.alex.mycelialmind.world.DimensionalHomeostasisEngine.isNaturalCavernCeilingId(
                "mycelialmind", null));

        assertEquals(
                0.25F,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeAcidRainDamage(0.1F, 4, true),
                1.0E-5F);
        assertEquals(
                1.0F,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeAcidRainDamage(1.0F, 0, false),
                1.0E-5F);
        assertNotNull(com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeSporeFogRange(
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage.IRRITATED,
                55.0,
                false,
                true));
        assertNull(com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeSporeFogRange(
                null, 50.0, false, false));

        assertTrue(com.alex.mycelialmind.hive.LivingBattlefieldSystem.isSapperUnit(
                true, false, EvolutionRank.BASE, false));
        assertTrue(com.alex.mycelialmind.hive.LivingBattlefieldSystem.isSapperUnit(
                false, false, EvolutionRank.ELITE, false));
        assertFalse(com.alex.mycelialmind.hive.LivingBattlefieldSystem.isSapperUnit(
                false, false, EvolutionRank.BASE, false));
        assertEquals(
                Vec3.ZERO,
                com.alex.mycelialmind.hive.LivingBattlefieldSystem.computeTraumaDetourVector(
                        new Vec3(1, 0, 0), Vec3.ZERO, 0.40F));
        assertTrue(com.alex.mycelialmind.hive.LivingBattlefieldSystem.computeTraumaDetourVector(
                                Vec3.ZERO, Vec3.ZERO, 0.80F)
                        .lengthSqr()
                > 0.1D);
        assertEquals(
                2,
                com.alex.mycelialmind.hive.LivingBattlefieldSystem.computeBarricadePositions(
                                new BlockPos(5, 64, 5), new Vec3(5.0, 64.0, 5.0))
                        .size());
        assertFalse(com.alex.mycelialmind.hive.LivingBattlefieldSystem.shouldDropCarrion(false, true, false));

        assertEquals(
                com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT,
                com.alex.mycelialmind.hive.HiveProgressionTier.fromThreat(Double.NaN));
        assertEquals(
                com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT,
                com.alex.mycelialmind.hive.HiveProgressionTier.fromThreat(-5.0));
        assertEquals(
                com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.resolveTier(
                        (net.minecraft.server.level.ServerLevel) null));
        assertEquals(
                com.alex.mycelialmind.world.SynapticNodeType.SENTINEL,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.pickOutbreakNodeType(
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, 0.01F));
        assertEquals(
                com.alex.mycelialmind.world.SynapticNodeType.INCUBATOR,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.pickOutbreakNodeType(
                        com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED, 0.25F));
        assertEquals(
                com.alex.mycelialmind.hive.EvolutionRank.BASE,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.citadelGuardianRank(
                        com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED));
    }

    @Test
    void redstoneTelemetryComparatorSignalsCoverAllBoundsAndModes() {
        assertEquals(0, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.benchSignal(false, -1));
        assertEquals(0, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.benchSignal(false, 0));
        assertEquals(3, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.benchSignal(false, 1));
        assertEquals(6, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.benchSignal(false, 2));
        assertEquals(9, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.benchSignal(false, 3));
        assertEquals(9, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.benchSignal(false, 5));
        assertEquals(15, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.benchSignal(true, 0));

        assertEquals(5, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.turretSignal(1, false));
        assertEquals(10, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.turretSignal(2, false));
        assertEquals(15, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.turretSignal(3, false));
        assertEquals(0, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.turretSignal(3, true));
        assertEquals(0, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.turretSignal(1, true));

        assertEquals(15, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.pylonSignal(false));
        assertEquals(0, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.pylonSignal(true));
        assertEquals(5, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.pylonSignal(false, 1));
        assertEquals(10, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.pylonSignal(false, 2));
        assertEquals(15, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.pylonSignal(false, 3));
        assertEquals(0, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.pylonSignal(true, 3));
        assertEquals(15, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.regenerativeFloraSignal(true));
        assertEquals(5, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.regenerativeFloraSignal(false));

        assertEquals(0, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.symbioticNodeSignal(-10));
        assertEquals(0, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.symbioticNodeSignal(0));
        assertEquals(8, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.symbioticNodeSignal(50));
        assertEquals(15, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.symbioticNodeSignal(100));
        assertEquals(15, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.symbioticNodeSignal(140));

        assertEquals(0, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.hostileNodeSignal(Double.NaN, -5));
        assertEquals(0, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.hostileNodeSignal(0.0D, 0));
        assertEquals(8, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.hostileNodeSignal(50.0D, 0));
        assertEquals(9, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.hostileNodeSignal(0.0D, 60));
        assertEquals(15, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.hostileNodeSignal(150.0D, 20));
    }

    @Test
    void homeostasisMathFogCurvesAndProgressionTierGettersAreExact() {
        assertEquals(
                36.5D,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeExplosionStress(10, 4.0F, 1.0D),
                1.0E-4D);
        assertEquals(
                55.0D,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeExplosionStress(100, 10.0F, 1.0D),
                1.0E-4D);
        assertEquals(
                2.2D,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeExplosionStress(0, 0.0F, 0.0D),
                1.0E-4D);

        assertEquals(
                -4.0D,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computePeriodicStressDelta(1, 2, 1),
                1.0E-4D);
        assertEquals(
                8.5D,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computePeriodicStressDelta(3, 4, 1),
                1.0E-4D);
        assertEquals(
                0.5D,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computePeriodicStressDelta(2, 2, 10),
                1.0E-4D);

        assertEquals(
                4.0F,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeAcidRainDamage(4.0F, 0, false),
                1.0E-4F);
        assertEquals(
                3.28F,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeAcidRainDamage(4.0F, 1, false),
                1.0E-4F);
        assertEquals(
                2.56F,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeAcidRainDamage(4.0F, 2, false),
                1.0E-4F);
        assertEquals(
                0.5F,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeAcidRainDamage(0.5F, 3, false),
                1.0E-4F);
        assertEquals(
                1.0F,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeAcidRainDamage(4.0F, 0, true),
                1.0E-4F);

        var irrNoIris = com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeSporeFogRange(
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage.IRRITATED,
                55.0D,
                false,
                false);
        assertEquals(3.5F, irrNoIris.nearPlane(), 1.0E-4F);
        assertEquals(19.0F, irrNoIris.farPlane(), 1.0E-4F);
        var irrIris = com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeSporeFogRange(
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage.IRRITATED,
                55.0D,
                false,
                true);
        assertEquals(5.0F, irrIris.nearPlane(), 1.0E-4F);
        assertEquals(25.0F, irrIris.farPlane(), 1.0E-4F);

        var immNoIris = com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeSporeFogRange(
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage.IMMUNE_RESPONSE,
                85.0D,
                false,
                false);
        assertEquals(1.2F, immNoIris.nearPlane(), 1.0E-4F);
        assertEquals(6.5F, immNoIris.farPlane(), 1.0E-4F);
        var immIris = com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeSporeFogRange(
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage.IMMUNE_RESPONSE,
                85.0D,
                false,
                true);
        assertEquals(2.0F, immIris.nearPlane(), 1.0E-4F);
        assertEquals(9.5F, immIris.farPlane(), 1.0E-4F);

        var thermalNoIris = com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeSporeFogRange(
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage.IMMUNE_RESPONSE,
                85.0D,
                true,
                false);
        assertEquals(6.0F, thermalNoIris.nearPlane(), 1.0E-4F);
        assertEquals(32.0F, thermalNoIris.farPlane(), 1.0E-4F);

        assertEquals(
                "IMMUNE RESPONSE",
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage.IMMUNE_RESPONSE
                        .displayLabel());
        assertEquals(
                0xFFFF3366,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage.IMMUNE_RESPONSE.argbColor());
        assertEquals(
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage.IRRITATED,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage.byId(1));

        for (var tier : com.alex.mycelialmind.hive.HiveProgressionTier.values()) {
            assertEquals(tier, com.alex.mycelialmind.hive.HiveProgressionTier.fromThreat(tier.minThreat()));
            assertFalse(tier.displayTag().isEmpty());
            assertTrue(tier.healthMultiplier() >= 1.0D && tier.damageMultiplier() >= 1.0D);
            assertTrue(tier.armorBonus() >= 0.0D && tier.speedMultiplier() >= 1.0D);
            assertTrue(tier.wavePromotionBonus() >= 0.0D);
            assertTrue(com.alex.mycelialmind.world.structure.StructureProgressionPolicy.outbreakRarityChance(tier) > 0);
            assertTrue(
                    com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceOutbreakRarityChance(tier)
                            > 0);
            assertTrue(
                    com.alex.mycelialmind.world.structure.StructureProgressionPolicy.deepMyceliumOutbreakRarityChance(
                                    tier)
                            > 0);
            assertTrue(com.alex.mycelialmind.world.structure.StructureProgressionPolicy.outbreakMinSpacing(tier) > 0);
            assertTrue(
                    com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceHiveRarityChance(tier) > 0);
            assertTrue(
                    com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceHiveMinSpacing(tier) > 0);
            assertTrue(com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceHiveNodeClearance(tier)
                    > 0);
            assertTrue(com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceOutbreakMinSpawnDistance(
                            tier)
                    >= 48);
            assertTrue(
                    com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceHiveMinSpawnDistance(tier)
                            >= 72);
            assertTrue(com.alex.mycelialmind.world.structure.StructureProgressionPolicy.sinkholeMinSpawnDistance(tier)
                    >= 80);
            assertEquals(
                    tier.level(),
                    com.alex.mycelialmind.world.structure.StructureProgressionPolicy.chestBonusCount(tier));
        }
        assertEquals(
                28,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.outbreakRarityChance(
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT));
        assertEquals(
                192,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceOutbreakRarityChance(
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT));
        assertEquals(
                32,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.deepMyceliumOutbreakRarityChance(
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT));
        var tiers = com.alex.mycelialmind.hive.HiveProgressionTier.values();
        int[][] expectedOutbreakRarities = {
            {28, 192, 32},
            {20, 128, 24},
            {14, 88, 18},
            {10, 56, 12}
        };
        for (int i = 0; i < tiers.length; i++) {
            assertEquals(
                    expectedOutbreakRarities[i][0],
                    com.alex.mycelialmind.world.structure.StructureProgressionPolicy.outbreakRarityChance(tiers[i]));
            assertEquals(
                    expectedOutbreakRarities[i][1],
                    com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceOutbreakRarityChance(
                            tiers[i]));
            assertEquals(
                    expectedOutbreakRarities[i][2],
                    com.alex.mycelialmind.world.structure.StructureProgressionPolicy.deepMyceliumOutbreakRarityChance(
                            tiers[i]));
        }
        assertEquals(
                220,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceHiveRarityChance(
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT));
        assertEquals(
                64,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceOutbreakMinSpawnDistance(
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT));
        assertEquals(
                128,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceHiveMinSpawnDistance(
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT));
        assertEquals(28, com.alex.mycelialmind.world.structure.StructureProgressionPolicy.outbreakRarityChance(null));
        assertEquals(
                192,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceOutbreakRarityChance(null));
        assertEquals(
                32,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.deepMyceliumOutbreakRarityChance(
                        null));
        assertEquals(
                64,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceOutbreakMinSpawnDistance(null));
        assertEquals(
                128,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceHiveMinSpawnDistance(null));
        for (int i = 1; i < tiers.length; i++) {
            assertTrue(com.alex.mycelialmind.world.structure.StructureProgressionPolicy.outbreakRarityChance(tiers[i])
                    <= com.alex.mycelialmind.world.structure.StructureProgressionPolicy.outbreakRarityChance(
                            tiers[i - 1]));
            assertTrue(com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceOutbreakRarityChance(
                            tiers[i])
                    <= com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceOutbreakRarityChance(
                            tiers[i - 1]));
            assertTrue(
                    com.alex.mycelialmind.world.structure.StructureProgressionPolicy.deepMyceliumOutbreakRarityChance(
                                    tiers[i])
                            <= com.alex.mycelialmind.world.structure.StructureProgressionPolicy
                                    .deepMyceliumOutbreakRarityChance(tiers[i - 1]));
            assertTrue(
                    com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceHiveRarityChance(tiers[i])
                            <= com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceHiveRarityChance(
                                    tiers[i - 1]));
            assertTrue(com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceOutbreakMinSpawnDistance(
                            tiers[i])
                    <= com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceOutbreakMinSpawnDistance(
                            tiers[i - 1]));
            assertTrue(com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceHiveMinSpawnDistance(
                            tiers[i])
                    <= com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceHiveMinSpawnDistance(
                            tiers[i - 1]));
            assertTrue(com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceBreachChance(tiers[i])
                    >= com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceBreachChance(
                            tiers[i - 1]));
        }
        assertEquals(
                0.35F,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.surfaceBreachChance(null),
                1.0E-5F);
        assertTrue(com.alex.mycelialmind.world.PurificationZoneTracker.isWithinLinkRange(
                new BlockPos(0, 20, 0), new BlockPos(28, 20, 0), 28));
        assertFalse(com.alex.mycelialmind.world.PurificationZoneTracker.isWithinLinkRange(
                new BlockPos(0, 20, 0), new BlockPos(29, 20, 0), 28));
        assertTrue(com.alex.mycelialmind.world.PurificationZoneTracker.isWithinLinkRange(
                new BlockPos(0, 20, 0), new BlockPos(4, 68, 4), 28));
        assertFalse(com.alex.mycelialmind.world.PurificationZoneTracker.isWithinLinkRange(
                new BlockPos(0, 20, 0), new BlockPos(4, 104, 4), 28));
        assertFalse(com.alex.mycelialmind.world.PurificationZoneTracker.isWithinLinkRange(
                new BlockPos(0, 20, 0), new BlockPos(15, 68, 0), 28));
        assertEquals(
                com.alex.mycelialmind.world.SynapticNodeType.SENTINEL,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.pickOutbreakNodeType(
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, 0.049F));
        assertEquals(
                com.alex.mycelialmind.world.SynapticNodeType.INCUBATOR,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.pickOutbreakNodeType(
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, 0.05F));
        assertEquals(
                com.alex.mycelialmind.world.SynapticNodeType.RELAY,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.pickOutbreakNodeType(
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, 0.20F));
    }

    @Test
    void homeostasisV2SensitizationTraumaDiffusionAndCystSignalAreExact() {
        assertEquals(0, com.alex.mycelialmind.world.DimensionalHomeostasisEngine.clampSensitization(-2));
        assertEquals(3, com.alex.mycelialmind.world.DimensionalHomeostasisEngine.clampSensitization(9));
        assertFalse(com.alex.mycelialmind.world.DimensionalHomeostasisEngine.isCytokineStorm(84.9));
        assertTrue(com.alex.mycelialmind.world.DimensionalHomeostasisEngine.isCytokineStorm(85.0));

        assertEquals(
                0.0,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeSensitizedStressDelta(0.0, 2),
                1.0E-6);
        assertEquals(
                14.5,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeSensitizedStressDelta(10.0, 3),
                1.0E-6);
        assertEquals(
                -6.4,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeSensitizedStressDelta(-10.0, 3),
                1.0E-6);

        assertEquals(
                4.0,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeNativeTissueTraumaStress(
                        "mycelialmind", "mycelial_node", false),
                1.0E-6);
        assertEquals(
                2.8,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeNativeTissueTraumaStress(
                        "mycelialmind", "luminescent_amber_vein", false),
                1.0E-6);
        assertEquals(
                1.2,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeNativeTissueTraumaStress(
                        "mycelialmind", "mycelial_stone", false),
                1.0E-6);
        assertEquals(
                0.0,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeNativeTissueTraumaStress(
                        "mycelialmind", "mycelial_node", true),
                1.0E-6);
        assertEquals(
                0.0,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeNativeTissueTraumaStress(
                        "minecraft", "stone", false),
                1.0E-6);

        assertEquals(
                0.0,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeInflammatoryNeighborDiffusion(
                        69.9, 10.0, false),
                1.0E-6);
        assertEquals(
                1.8,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeInflammatoryNeighborDiffusion(
                        90.0, 10.0, false),
                1.0E-6);
        assertEquals(
                0.5,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeInflammatoryNeighborDiffusion(
                        90.0, 44.5, false),
                1.0E-6);
        assertEquals(
                0.0,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeInflammatoryNeighborDiffusion(
                        90.0, 45.0, false),
                1.0E-6);
        assertEquals(
                1.8,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeInflammatoryNeighborDiffusion(
                        90.0, 50.0, true),
                1.0E-6);

        assertEquals(0, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.antibodyCystSignal(false, 95.0, 6));
        assertEquals(3, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.antibodyCystSignal(true, 0.0, 0));
        assertEquals(15, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.antibodyCystSignal(true, 100.0, 6));
    }

    @Test
    void progressionTierDimensionalSyncMultiplierAndPostMatriarchMathWork() {
        var dormant = com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT;
        var awakened = com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED;
        var adaptive = com.alex.mycelialmind.hive.HiveProgressionTier.ADAPTIVE;
        var overmind = com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND;

        assertEquals(0.85, dormant.deepMyceliumStressMultiplier(), 1.0E-6);
        assertEquals(1.00, awakened.deepMyceliumStressMultiplier(), 1.0E-6);
        assertEquals(1.15, adaptive.deepMyceliumStressMultiplier(), 1.0E-6);
        assertEquals(1.30, overmind.deepMyceliumStressMultiplier(), 1.0E-6);

        assertFalse(com.alex.mycelialmind.hive.HiveProgressionTier.isRiftResonantTier(null));
        assertFalse(com.alex.mycelialmind.hive.HiveProgressionTier.isRiftResonantTier(dormant));
        assertFalse(com.alex.mycelialmind.hive.HiveProgressionTier.isRiftResonantTier(awakened));
        assertTrue(com.alex.mycelialmind.hive.HiveProgressionTier.isRiftResonantTier(adaptive));
        assertTrue(com.alex.mycelialmind.hive.HiveProgressionTier.isRiftResonantTier(overmind));

        assertEquals(0.0, com.alex.mycelialmind.hive.HiveProgressionTier.clampThreat(Double.NaN), 1.0E-6);
        assertEquals(0.0, com.alex.mycelialmind.hive.HiveProgressionTier.clampThreat(-10.0), 1.0E-6);
        assertEquals(100.0, com.alex.mycelialmind.hive.HiveProgressionTier.clampThreat(150.0), 1.0E-6);

        assertEquals(51.0, com.alex.mycelialmind.hive.HiveProgressionTier.computeSyncedDeepThreat(60.0, 0.0), 1.0E-6);
        assertEquals(70.0, com.alex.mycelialmind.hive.HiveProgressionTier.computeSyncedDeepThreat(60.0, 70.0), 1.0E-6);
        assertEquals(52.0, com.alex.mycelialmind.hive.HiveProgressionTier.computePostMatriarchThreat(80.0), 1.0E-6);
    }

    @Test
    void chimeraAcidRainGeneMitigationRulesHold() {
        assertEquals(
                -0.75F,
                com.alex.mycelialmind.hive.LivingBattlefieldSystem.computeChimeraAcidRainDelta(false, false),
                1.0E-6F);
        assertEquals(
                0.0F,
                com.alex.mycelialmind.hive.LivingBattlefieldSystem.computeChimeraAcidRainDelta(true, false),
                1.0E-6F);
        assertEquals(
                0.0F,
                com.alex.mycelialmind.hive.LivingBattlefieldSystem.computeChimeraAcidRainDelta(false, true),
                1.0E-6F);
        assertEquals(
                0.8F,
                com.alex.mycelialmind.hive.LivingBattlefieldSystem.computeChimeraAcidRainDelta(true, true),
                1.0E-6F);
    }

    @Test
    void homeostasisSensitizationDiffusionAndProgressionThresholdsHold() {
        assertEquals(0.0, com.alex.mycelialmind.world.DimensionalHomeostasisEngine.clampStress(Double.NaN), 1.0E-6);
        assertEquals(0.0, com.alex.mycelialmind.world.DimensionalHomeostasisEngine.clampStress(-5.0), 1.0E-6);
        assertEquals(100.0, com.alex.mycelialmind.world.DimensionalHomeostasisEngine.clampStress(140.0), 1.0E-6);

        assertEquals(
                0.0,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeInflammatoryNeighborDiffusion(
                        70.0, 45.0, false),
                1.0E-6);
        assertEquals(
                0.6,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeInflammatoryNeighborDiffusion(
                        70.0, 20.0, false),
                1.0E-6);
        assertEquals(
                2.4,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeInflammatoryNeighborDiffusion(
                        100.0, 95.0, true),
                1.0E-6);
        assertEquals(
                0.0,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeInflammatoryNeighborDiffusion(
                        100.0, 100.0, true),
                1.0E-6);

        assertEquals(
                2.8,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeNativeTissueTraumaStress(
                        "mycelialmind", "spore_vent", false),
                1.0E-6);
        assertEquals(
                1.8,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeNativeTissueTraumaStress(
                        "mycelialmind", "creeping_mycelium", false),
                1.0E-6);
        assertEquals(
                0.0,
                com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computeNativeTissueTraumaStress(
                        "mycelialmind", "creeping_mycelium", true),
                1.0E-6);

        assertEquals(3, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.antibodyCystSignal(true, -10.0, -2));
        assertEquals(11, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.antibodyCystSignal(true, 60.0, 6));
        assertEquals(6, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.antibodyCystSignal(true, Double.NaN, 10));

        assertEquals(
                20.0F,
                com.alex.mycelialmind.config.MycelialClientConfig.computeScaledFogFarPlane(20.0F, 5.0F, Double.NaN),
                1.0E-5F);
        assertEquals(
                20.0F,
                com.alex.mycelialmind.config.MycelialClientConfig.computeScaledFogFarPlane(20.0F, 5.0F, 1.0D),
                1.0E-5F);
        assertEquals(
                50.0F,
                com.alex.mycelialmind.config.MycelialClientConfig.computeScaledFogFarPlane(20.0F, 5.0F, 0.25D),
                1.0E-5F);
        assertEquals(
                11.0F,
                com.alex.mycelialmind.config.MycelialClientConfig.computeScaledFogFarPlane(2.0F, 10.0F, 0.50D),
                1.0E-5F);
    }

    @Test
    void evolutionRankAudioDynamicsScaleMonotonically() {
        float basePitch = com.alex.mycelialmind.hive.EvolutionRank.BASE.voicePitchMultiplier();
        float mutPitch = com.alex.mycelialmind.hive.EvolutionRank.MUTATED.voicePitchMultiplier();
        float elitePitch = com.alex.mycelialmind.hive.EvolutionRank.ELITE.voicePitchMultiplier();
        assertEquals(1.0F, basePitch, 1.0E-6F);
        assertEquals(
                com.alex.mycelialmind.hive.EvolutionRank.BASE, com.alex.mycelialmind.hive.EvolutionRank.fromId(-1));
        assertTrue(elitePitch < mutPitch && mutPitch < basePitch);

        float baseVol = com.alex.mycelialmind.hive.EvolutionRank.BASE.soundVolumeMultiplier();
        float mutVol = com.alex.mycelialmind.hive.EvolutionRank.MUTATED.soundVolumeMultiplier();
        float eliteVol = com.alex.mycelialmind.hive.EvolutionRank.ELITE.soundVolumeMultiplier();
        assertEquals(1.0F, baseVol, 1.0E-6F);
        assertTrue(eliteVol > mutVol && mutVol > baseVol);

        float amberFrenzyPitch = com.alex.mycelialmind.hive.EvolutionRank.computeTacticalVoicePitchMultiplier(
                com.alex.mycelialmind.hive.EvolutionRank.BASE,
                com.alex.mycelialmind.hive.HiveStrain.AMBER,
                true,
                false,
                com.alex.mycelialmind.hive.SynapticCommandSystem.CommandRole.NONE,
                false);
        float crimsonLeaderOccludedPitch = com.alex.mycelialmind.hive.EvolutionRank.computeTacticalVoicePitchMultiplier(
                com.alex.mycelialmind.hive.EvolutionRank.BASE,
                com.alex.mycelialmind.hive.HiveStrain.CRIMSON,
                false,
                false,
                com.alex.mycelialmind.hive.SynapticCommandSystem.CommandRole.LEADER,
                true);
        assertTrue(amberFrenzyPitch > 1.10F && crimsonLeaderOccludedPitch < 0.85F);

        float leaderUnoccludedVol = com.alex.mycelialmind.hive.EvolutionRank.computeTacticalSoundVolumeMultiplier(
                com.alex.mycelialmind.hive.EvolutionRank.MUTATED,
                true,
                com.alex.mycelialmind.hive.SynapticCommandSystem.CommandRole.LEADER,
                false);
        float occludedVol = com.alex.mycelialmind.hive.EvolutionRank.computeTacticalSoundVolumeMultiplier(
                com.alex.mycelialmind.hive.EvolutionRank.MUTATED,
                false,
                com.alex.mycelialmind.hive.SynapticCommandSystem.CommandRole.NONE,
                true);
        assertTrue(leaderUnoccludedVol > mutVol && occludedVol < mutVol);
        assertEquals(0, com.alex.mycelialmind.hive.EvolutionRank.computeThreatMilestone(15.0));
        assertEquals(50, com.alex.mycelialmind.hive.EvolutionRank.computeThreatMilestone(64.0));
        assertEquals(100, com.alex.mycelialmind.hive.EvolutionRank.computeThreatMilestone(100.0));

        assertTrue(com.alex.mycelialmind.hive.EvolutionRank.shouldTriggerImmuneSurgeAlert(true, 1, 2, 2));
        assertFalse(com.alex.mycelialmind.hive.EvolutionRank.shouldTriggerImmuneSurgeAlert(false, 1, 2, 2));
        assertFalse(com.alex.mycelialmind.hive.EvolutionRank.shouldTriggerImmuneSurgeAlert(true, 2, 2, 2));
        assertEquals(
                0.0F, com.alex.mycelialmind.hive.EvolutionRank.computeAcidRainSizzleVolume(85.0, true, 1.0), 1.0E-5F);
        assertEquals(
                0.0F, com.alex.mycelialmind.hive.EvolutionRank.computeAcidRainSizzleVolume(85.0, false, 0.0), 1.0E-5F);
        float sizzleHigh = com.alex.mycelialmind.hive.EvolutionRank.computeAcidRainSizzleVolume(100.0, false, 1.0);
        float sizzleLow = com.alex.mycelialmind.hive.EvolutionRank.computeAcidRainSizzleVolume(25.0, false, 1.0);
        assertTrue(sizzleHigh > sizzleLow && sizzleHigh <= 0.5001F);

        assertEquals(1.00F, com.alex.mycelialmind.hive.EvolutionRank.computePylonHumPitch(1), 1.0E-5F);
        assertEquals(1.12F, com.alex.mycelialmind.hive.EvolutionRank.computePylonHumPitch(2), 1.0E-5F);
        assertEquals(1.24F, com.alex.mycelialmind.hive.EvolutionRank.computePylonHumPitch(3), 1.0E-5F);
        assertEquals(15.0D, com.alex.mycelialmind.hive.EvolutionRank.computePylonHumRadius(1), 1.0E-5D);
        assertEquals(19.0D, com.alex.mycelialmind.hive.EvolutionRank.computePylonHumRadius(2), 1.0E-5D);
        assertEquals(24.0D, com.alex.mycelialmind.hive.EvolutionRank.computePylonHumRadius(3), 1.0E-5D);
    }

    @Test
    void progressionGoalEngineScalesBastionAndBestiaryDeterministically() {
        var engineShort = com.alex.mycelialmind.hive.ProgressionGoalEngine.ShortTermGoal.CRAFT_SCANNER;
        assertEquals("craft_scanner", engineShort.id());
        assertEquals(0, engineShort.stepIndex());
        assertEquals("codex.mycelialmind.goal.short.craft_scanner", engineShort.translationKey());
        assertEquals(
                "maintain_dominion",
                com.alex.mycelialmind.hive.ProgressionGoalEngine.MidTermGoal.MAINTAIN_DOMINION.id());
        assertEquals(4, com.alex.mycelialmind.hive.ProgressionGoalEngine.MidTermGoal.MAINTAIN_DOMINION.stepIndex());
        assertEquals(
                "codex.mycelialmind.goal.mid.maintain_dominion",
                com.alex.mycelialmind.hive.ProgressionGoalEngine.MidTermGoal.MAINTAIN_DOMINION.translationKey());

        assertEquals(17, com.alex.mycelialmind.hive.ProgressionGoalEngine.BESTIARY_SPECIES_IDS.size());
        assertEquals(0, com.alex.mycelialmind.hive.ProgressionGoalEngine.speciesIndex("sporeling"));
        assertEquals(16, com.alex.mycelialmind.hive.ProgressionGoalEngine.speciesIndex("mycelial_chimera"));
        assertEquals(-1, com.alex.mycelialmind.hive.ProgressionGoalEngine.speciesIndex(null));
        assertEquals(-1, com.alex.mycelialmind.hive.ProgressionGoalEngine.speciesIndex(""));
        assertEquals(-1, com.alex.mycelialmind.hive.ProgressionGoalEngine.speciesIndex("unknown_mob"));

        int m0 = 0;
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ShortTermGoal.CRAFT_SCANNER,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveShortTermGoal(m0, 0, 0));
        assertEquals(
                0,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.computeShortTermProgressPercent(
                        com.alex.mycelialmind.hive.ProgressionGoalEngine.ShortTermGoal.CRAFT_SCANNER, m0, 0, 0));

        int m1 = 1 << com.alex.mycelialmind.hive.ProgressionGoalEngine.MILESTONE_BIO_SCANNER;
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ShortTermGoal.BUILD_RESEARCH_BENCH,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveShortTermGoal(m1, 0, 0));
        assertEquals(
                20,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.computeShortTermProgressPercent(
                        com.alex.mycelialmind.hive.ProgressionGoalEngine.ShortTermGoal.BUILD_RESEARCH_BENCH, m1, 0, 0));

        int m2 = m1 | (1 << com.alex.mycelialmind.hive.ProgressionGoalEngine.MILESTONE_SYNAPTIC_BENCH);
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ShortTermGoal.EXTRACT_GENETIC_SAMPLE,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveShortTermGoal(m2, 0, 0));
        assertEquals(
                40,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.computeShortTermProgressPercent(
                        com.alex.mycelialmind.hive.ProgressionGoalEngine.ShortTermGoal.EXTRACT_GENETIC_SAMPLE,
                        m2,
                        0,
                        0));
        // Discovering a trait directly advances past EXTRACT_GENETIC_SAMPLE even without extractor milestone
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ShortTermGoal.SYNTHESIZE_BIOTECH,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveShortTermGoal(m2, 1, 0));

        int m3 = m2 | (1 << com.alex.mycelialmind.hive.ProgressionGoalEngine.MILESTONE_BIO_EXTRACTOR);
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ShortTermGoal.SYNTHESIZE_BIOTECH,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveShortTermGoal(m3, 0, 0));
        assertEquals(
                60,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.computeShortTermProgressPercent(
                        com.alex.mycelialmind.hive.ProgressionGoalEngine.ShortTermGoal.SYNTHESIZE_BIOTECH, m3, 0, 0));

        int m4 = m3 | (1 << com.alex.mycelialmind.hive.ProgressionGoalEngine.MILESTONE_SYNTHESIZED_BIOTECH);
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ShortTermGoal.UPGRADE_GEAR_OR_STATION,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveShortTermGoal(m4, 0, 0));
        assertEquals(
                80,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.computeShortTermProgressPercent(
                        com.alex.mycelialmind.hive.ProgressionGoalEngine.ShortTermGoal.UPGRADE_GEAR_OR_STATION,
                        m4,
                        0,
                        0));

        int m5 = m4 | (1 << com.alex.mycelialmind.hive.ProgressionGoalEngine.MILESTONE_CHITIN_EVOLVED);
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ShortTermGoal.MASTER_EXPERIMENTS,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveShortTermGoal(m5, 0, 0));
        assertEquals(
                80,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.computeShortTermProgressPercent(
                        com.alex.mycelialmind.hive.ProgressionGoalEngine.ShortTermGoal.MASTER_EXPERIMENTS, m5, 0, 0));
        assertEquals(
                100,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.computeShortTermProgressPercent(
                        com.alex.mycelialmind.hive.ProgressionGoalEngine.ShortTermGoal.MASTER_EXPERIMENTS,
                        m5,
                        0x1F,
                        0xFF));
        assertEquals(
                0,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.computeShortTermProgressPercent(null, m5, 0x1F, 0xFF));

        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.MidTermGoal.ESTABLISH_PERIMETER,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveMidTermGoal(
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, 0, false, false));
        assertEquals(
                10,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.computeMidTermProgressPercent(
                        com.alex.mycelialmind.hive.ProgressionGoalEngine.MidTermGoal.ESTABLISH_PERIMETER,
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT,
                        0,
                        false,
                        false));
        assertEquals(
                20,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.computeMidTermProgressPercent(
                        com.alex.mycelialmind.hive.ProgressionGoalEngine.MidTermGoal.ESTABLISH_PERIMETER,
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT,
                        1,
                        false,
                        false));

        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.MidTermGoal.CONQUER_HIVE_SANCTUM,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveMidTermGoal(
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, 1, false, false));
        assertEquals(
                30,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.computeMidTermProgressPercent(
                        com.alex.mycelialmind.hive.ProgressionGoalEngine.MidTermGoal.CONQUER_HIVE_SANCTUM,
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT,
                        1,
                        false,
                        false));
        assertEquals(
                45,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.computeMidTermProgressPercent(
                        com.alex.mycelialmind.hive.ProgressionGoalEngine.MidTermGoal.CONQUER_HIVE_SANCTUM,
                        com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED,
                        1,
                        false,
                        false));

        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.MidTermGoal.BREACH_DEEP_MYCELIUM,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveMidTermGoal(
                        com.alex.mycelialmind.hive.HiveProgressionTier.ADAPTIVE, 2, false, false));
        assertEquals(
                55,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.computeMidTermProgressPercent(
                        com.alex.mycelialmind.hive.ProgressionGoalEngine.MidTermGoal.BREACH_DEEP_MYCELIUM,
                        com.alex.mycelialmind.hive.HiveProgressionTier.ADAPTIVE,
                        2,
                        false,
                        false));
        assertEquals(
                65,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.computeMidTermProgressPercent(
                        com.alex.mycelialmind.hive.ProgressionGoalEngine.MidTermGoal.BREACH_DEEP_MYCELIUM,
                        com.alex.mycelialmind.hive.HiveProgressionTier.ADAPTIVE,
                        2,
                        true,
                        false,
                        false));
        assertEquals(
                75,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.computeMidTermProgressPercent(
                        com.alex.mycelialmind.hive.ProgressionGoalEngine.MidTermGoal.BREACH_DEEP_MYCELIUM,
                        com.alex.mycelialmind.hive.HiveProgressionTier.ADAPTIVE,
                        2,
                        true,
                        false));
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.MidTermGoal.BREACH_DEEP_MYCELIUM,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveMidTermGoal(
                        com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED, 1, true, false, false));
        assertEquals(
                50,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.computeMidTermProgressPercent(
                        com.alex.mycelialmind.hive.ProgressionGoalEngine.MidTermGoal.CONQUER_HIVE_SANCTUM,
                        com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED,
                        1,
                        true,
                        false,
                        false));

        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.MidTermGoal.OVERCOME_TIDE_AND_MATRIARCH,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveMidTermGoal(
                        com.alex.mycelialmind.hive.HiveProgressionTier.ADAPTIVE, 2, true, false));
        assertEquals(
                85,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.computeMidTermProgressPercent(
                        com.alex.mycelialmind.hive.ProgressionGoalEngine.MidTermGoal.OVERCOME_TIDE_AND_MATRIARCH,
                        com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND,
                        2,
                        true,
                        false));
        assertEquals(
                75,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.computeMidTermProgressPercent(
                        com.alex.mycelialmind.hive.ProgressionGoalEngine.MidTermGoal.OVERCOME_TIDE_AND_MATRIARCH,
                        com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND,
                        2,
                        false,
                        false));

        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.MidTermGoal.MAINTAIN_DOMINION,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveMidTermGoal(
                        com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND, 2, true, true));
        assertEquals(
                100,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.computeMidTermProgressPercent(
                        com.alex.mycelialmind.hive.ProgressionGoalEngine.MidTermGoal.MAINTAIN_DOMINION,
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT,
                        0,
                        false,
                        false));
        assertEquals(
                0,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.computeMidTermProgressPercent(
                        null, com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, 0, false, false));

        assertEquals(0, com.alex.mycelialmind.hive.ProgressionGoalEngine.computeBastionScore(0, 3, 0, 3, 0, 0, false));
        assertEquals(
                5, com.alex.mycelialmind.hive.ProgressionGoalEngine.computeBastionScore(-2, 0, -1, 0, -5, 1, false));
        assertEquals(30, com.alex.mycelialmind.hive.ProgressionGoalEngine.computeBastionScore(1, 2, 1, 1, 0, 1, false));
        assertEquals(65, com.alex.mycelialmind.hive.ProgressionGoalEngine.computeBastionScore(2, 2, 1, 2, 1, 2, true));
        assertEquals(100, com.alex.mycelialmind.hive.ProgressionGoalEngine.computeBastionScore(5, 9, 4, 9, 5, 3, true));

        assertEquals(
                0, com.alex.mycelialmind.hive.ProgressionGoalEngine.computeLongTermMasteryPercent(-1, -1, -1, -10));
        assertEquals(
                100, com.alex.mycelialmind.hive.ProgressionGoalEngine.computeLongTermMasteryPercent(99, 99, 99, 500));
        int midLong = com.alex.mycelialmind.hive.ProgressionGoalEngine.computeLongTermMasteryPercent(17, 0, 0, 0);
        assertEquals(35, midLong);

        // 4-Act progression policy & campaign completion tests
        assertTrue(com.alex.mycelialmind.hive.ProgressionGoalEngine.hasMilestone(
                1 << com.alex.mycelialmind.hive.ProgressionGoalEngine.MILESTONE_HIVE_CORE_DEFEATED,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.MILESTONE_HIVE_CORE_DEFEATED));
        assertFalse(com.alex.mycelialmind.hive.ProgressionGoalEngine.hasMilestone(0, -1));
        assertFalse(com.alex.mycelialmind.hive.ProgressionGoalEngine.hasMilestone(0xFFFF, 16));

        assertEquals(
                10,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.computeActCampaignCompletionPercent(
                        null, false, false, false));
        assertEquals(
                25,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.computeActCampaignCompletionPercent(
                        com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED, false, false, false));
        assertEquals(
                65,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.computeActCampaignCompletionPercent(
                        com.alex.mycelialmind.hive.HiveProgressionTier.ADAPTIVE, true, false, false));
        assertEquals(
                95,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.computeActCampaignCompletionPercent(
                        com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND, true, true, false));
        assertEquals(
                100,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.computeActCampaignCompletionPercent(
                        com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, false, false, true));

        var act1 = com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT;
        var act2 = com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED;
        var act3 = com.alex.mycelialmind.hive.HiveProgressionTier.ADAPTIVE;
        var act4 = com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND;
        assertEquals(1, act1.actNumber());
        assertEquals(4, act4.actNumber());
        assertTrue(act2.meetsRequiredAct(null));
        assertTrue(act2.meetsRequiredAct(act2));
        assertFalse(act1.meetsRequiredAct(act2));
        assertEquals(act4, com.alex.mycelialmind.hive.HiveProgressionTier.resolveEffectiveTier(10.0, 99));
        assertEquals(act3, com.alex.mycelialmind.hive.HiveProgressionTier.resolveEffectiveTier(55.0, 0));
        assertEquals(act1, com.alex.mycelialmind.hive.HiveProgressionTier.resolveEffectiveTier(5.0, -5));

        assertTrue(act4.primordialSpawnChance(true, true, false) > act1.primordialSpawnChance(false, false, false));
        assertEquals(0.0075F, act1.primordialSpawnChance(false, false, true), 1.0E-5F);
        assertEquals(0.110F, act4.primordialSpawnChance(true, false, false), 1.0E-5F);
        assertEquals(0.75F, act1.primordialAllyHealAmount(false), 1.0E-5F);
        assertEquals(1.0F, act4.primordialAllyHealAmount(true), 1.0E-5F);
        assertTrue(act4.floraRegrowthMultiplier(true) > act4.floraRegrowthMultiplier(false));
        assertEquals(0.0F, act1.floraBonusYieldChance(), 1.0E-5F);
        assertEquals(0.35F, act4.floraBonusYieldChance(), 1.0E-5F);
        assertEquals(1.0F, act2.pylonTier3PurgeDamage(), 1.0E-5F);
        assertEquals(2.0F, act4.pylonTier3PurgeDamage(), 1.0E-5F);
        assertEquals(act2, com.alex.mycelialmind.hive.HiveProgressionTier.requiredActForSecret(0));
        assertEquals(act2, com.alex.mycelialmind.hive.HiveProgressionTier.requiredActForSecret(2));
        assertEquals(act3, com.alex.mycelialmind.hive.HiveProgressionTier.requiredActForSecret(3));
        assertEquals(act1, com.alex.mycelialmind.hive.HiveProgressionTier.requiredActForSecret(1));

        assertEquals(
                0.20F,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.sealedBioVaultChance(null),
                1.0E-5F);
        assertEquals(
                0.20F,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.sealedBioVaultChance(act1),
                1.0E-5F);
        assertEquals(
                0.35F,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.sealedBioVaultChance(act2),
                1.0E-5F);
        assertEquals(
                0.45F,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.sealedBioVaultChance(act3),
                1.0E-5F);
        assertEquals(
                0.55F,
                com.alex.mycelialmind.world.structure.StructureProgressionPolicy.sealedBioVaultChance(act4),
                1.0E-5F);
    }

    @Test
    void hyphalRouteDensityAccumulatesDecaysThresholdsAndVeinInterpolationWork() {
        double gainNormal = com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeRouteDensityDelta(
                10.0, 4, false, false, false);
        double gainCrouch = com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeRouteDensityDelta(
                10.0, 0, false, false, true);
        double gainUncappedRep = com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeRouteDensityDelta(
                10.0, 10, false, false, false);
        double gainBeforeDamp = com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeRouteDensityDelta(
                84.9, 0, false, false, false);
        double gainAtDamp = com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeRouteDensityDelta(
                85.0, 0, false, false, false);
        double gainNearCap = com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeRouteDensityDelta(
                99.0, 0, false, false, false);
        double gainNan = com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeRouteDensityDelta(
                Double.NaN, -3, false, false, false);
        double protectedPenalty = com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeRouteDensityDelta(
                50.0, 4, true, false, false);
        double symbioticPenalty = com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeRouteDensityDelta(
                50.0, 4, false, true, false);
        assertEquals(3.0, gainNormal, 1.0E-6);
        assertEquals(0.5, gainCrouch, 1.0E-6);
        assertEquals(3.75, gainUncappedRep, 1.0E-6);
        assertEquals(1.5, gainBeforeDamp, 1.0E-6);
        assertEquals(0.75, gainAtDamp, 1.0E-6);
        assertEquals(0.75, gainNearCap, 1.0E-6);
        assertEquals(1.5, gainNan, 1.0E-6);
        assertEquals(-4.0, protectedPenalty, 1.0E-6);
        assertEquals(-4.0, symbioticPenalty, 1.0E-6);

        double recentDecay = com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeDecayedRouteDensity(
                50.0, 1199L, 2.0);
        double negativeTickDecay =
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeDecayedRouteDensity(50.0, -5L, 2.0);
        double boundaryDecay = com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeDecayedRouteDensity(
                50.0, 1200L, 2.0);
        double midDecay = com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeDecayedRouteDensity(
                50.0, 3600L, 2.0);
        double maxStaleDecay = com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeDecayedRouteDensity(
                150.0, 10000L, 2.0);
        assertEquals(49.0, recentDecay, 1.0E-6);
        assertEquals(49.0, negativeTickDecay, 1.0E-6);
        assertEquals(48.0, boundaryDecay, 1.0E-6);
        assertEquals(46.0, midDecay, 1.0E-6);
        assertEquals(94.0, maxStaleDecay, 1.0E-6);
        assertEquals(
                0.0,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeDecayedRouteDensity(
                        -1.0, 2400L, 1.0),
                1.0E-6);
        assertEquals(
                0.0,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeDecayedRouteDensity(
                        Double.NaN, 2400L, 1.0),
                1.0E-6);
        assertEquals(
                20.0,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeDecayedRouteDensity(
                        20.0, 2400L, 0.0),
                1.0E-6);
        assertEquals(
                20.0,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeDecayedRouteDensity(
                        20.0, 2400L, Double.NaN),
                1.0E-6);
        assertEquals(
                0.5,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeDecayedRouteDensity(1.0, 1200L, 0.5),
                1.0E-6);
        assertEquals(
                0.0,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeDecayedRouteDensity(
                        1.0, 1200L, 0.51),
                1.0E-6);

        assertTrue(com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.isOutsideHyphalNetwork(Double.NaN));
        assertTrue(com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.isOutsideHyphalNetwork(29.99));
        assertFalse(com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.isOutsideHyphalNetwork(30.0));
        assertTrue(com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.shouldSproutRouteVein(55.0, false));
        assertFalse(com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.shouldSproutRouteVein(54.99, false));
        assertFalse(
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.shouldSproutRouteVein(Double.NaN, false));
        assertFalse(com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.shouldSproutRouteVein(55.0, true));
        assertTrue(com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.shouldTriggerTacticalAmbush(
                75.0, true, false, 1200L));
        assertFalse(com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.shouldTriggerTacticalAmbush(
                74.99, true, false, 1200L));
        assertFalse(com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.shouldTriggerTacticalAmbush(
                Double.NaN, true, false, 1200L));
        assertFalse(com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.shouldTriggerTacticalAmbush(
                75.0, false, false, 1200L));
        assertFalse(com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.shouldTriggerTacticalAmbush(
                75.0, true, true, 1200L));
        assertFalse(com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.shouldTriggerTacticalAmbush(
                75.0, true, false, 1199L));

        assertEquals(
                22.5,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeVeinSeverDensityDrop(true, false, 0),
                1.0E-6);
        assertEquals(
                31.5,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeVeinSeverDensityDrop(true, true, 3),
                1.0E-6);
        assertEquals(
                54.0,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeVeinSeverDensityDrop(true, true, 12),
                1.0E-6);
        assertEquals(
                21.0,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeVeinSeverDensityDrop(false, true, 3),
                1.0E-6);
        assertEquals(
                7.5,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeVeinSeverDensityDrop(
                        false, false, 0),
                1.0E-6);
        assertEquals(
                10.5,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.computeVeinSeverDensityDrop(
                        false, false, 3),
                1.0E-6);

        BlockPos from = new BlockPos(0, 64, 0);
        BlockPos to = new BlockPos(3, 64, 2);
        List<BlockPos> path =
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.interpolateRouteVeinPositions(from, to, 16);
        assertEquals(6, path.size());
        assertEquals(from, path.get(0));
        assertEquals(to, path.get(path.size() - 1));
        for (int i = 1; i < path.size(); i++) {
            assertEquals(1, path.get(i).distManhattan(path.get(i - 1)));
        }
        assertTrue(
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.interpolateRouteVeinPositions(null, to, 8)
                        .isEmpty());
        assertEquals(
                List.of(from),
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.interpolateRouteVeinPositions(
                        from, null, 8));
        assertEquals(
                17,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.interpolateRouteVeinPositions(
                                from, new BlockPos(16, 64, 0), 20)
                        .size());
        assertEquals(
                List.of(from),
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.interpolateRouteVeinPositions(
                        from, new BlockPos(16, 64, 1), 20));
        assertEquals(
                4,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.interpolateRouteVeinPositions(
                                from, new BlockPos(0, 67, 0), 10)
                        .size());
        assertEquals(
                2,
                com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.interpolateRouteVeinPositions(
                                from, new BlockPos(3, 64, 0), 0)
                        .size());
    }

    @Test
    void hyphalVeinRedstoneAndCodexGateUnlockRespectEffectiveActAndBounds() {
        assertEquals(0, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.hyphalVeinSignal(-2, false));
        assertEquals(0, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.hyphalVeinSignal(0, false));
        assertEquals(3, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.hyphalVeinSignal(0, true));
        assertEquals(4, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.hyphalVeinSignal(1, false));
        assertEquals(8, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.hyphalVeinSignal(2, false));
        assertEquals(11, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.hyphalVeinSignal(2, true));
        assertEquals(12, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.hyphalVeinSignal(3, false));
        assertEquals(15, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.hyphalVeinSignal(3, true));
        assertEquals(15, com.alex.mycelialmind.util.MycelialRedstoneTelemetry.hyphalVeinSignal(9, true));

        assertTrue(com.alex.mycelialmind.hive.ProgressionGoalEngine.isCodexGateUnlocked(null, 1, false, false, false));
        assertTrue(com.alex.mycelialmind.hive.ProgressionGoalEngine.isCodexGateUnlocked("", 1, false, false, false));
        assertTrue(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.isCodexGateUnlocked("act_4", 1, false, false, true));
        assertFalse(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.isCodexGateUnlocked("act_2", 1, false, false, false));
        assertTrue(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.isCodexGateUnlocked("act_2", 2, false, false, false));
        assertFalse(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.isCodexGateUnlocked("act_3", 2, false, false, false));
        assertTrue(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.isCodexGateUnlocked("act_3", 3, false, false, false));
        assertFalse(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.isCodexGateUnlocked("act_4", 3, false, false, false));
        assertTrue(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.isCodexGateUnlocked("act_4", 4, false, false, false));
        assertFalse(com.alex.mycelialmind.hive.ProgressionGoalEngine.isCodexGateUnlocked(
                "deep_mycelium", 4, false, false, false));
        assertTrue(com.alex.mycelialmind.hive.ProgressionGoalEngine.isCodexGateUnlocked(
                "deep_mycelium", 1, true, false, false));
        assertFalse(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.isCodexGateUnlocked("admin", 4, true, false, false));
        assertTrue(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.isCodexGateUnlocked("admin", 1, false, true, false));
        assertTrue(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.isCodexGateUnlocked("always", 1, false, false, false));
        assertFalse(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.isCodexGateUnlocked("custom", 1, false, false, false));
    }

    @Test
    void hyphalPhysicsSupercoverAndRootNutrientRulesHold() {
        var line = com.alex.mycelialmind.hive.HyphalPhysics.supercoverLine(
                new BlockPos(0, 64, 0), new BlockPos(3, 64, 2), 16);
        assertFalse(line.isEmpty());
        assertEquals(new BlockPos(0, 64, 0), line.get(0));
        assertEquals(new BlockPos(3, 64, 2), line.get(line.size() - 1));
        boolean sawDiagonal = false;
        for (int i = 1; i < line.size(); i++) {
            BlockPos prev = line.get(i - 1);
            BlockPos cur = line.get(i);
            int dx = Math.abs(cur.getX() - prev.getX());
            int dy = Math.abs(cur.getY() - prev.getY());
            int dz = Math.abs(cur.getZ() - prev.getZ());
            assertTrue(Math.max(dx, Math.max(dy, dz)) <= 1, "Supercover line must have no gaps");
            if (dx == 1 && dz == 1) {
                sawDiagonal = true;
            }
        }
        assertTrue(sawDiagonal, "Supercover line (0,0)->(3,2) should include diagonal steps");

        // Teleport distance (>16) should not interpolate
        var teleportLine = com.alex.mycelialmind.hive.HyphalPhysics.supercoverLine(
                new BlockPos(0, 64, 0), new BlockPos(25, 64, 0), 16);
        assertEquals(1, teleportLine.size());

        // Root threshold & nutrient attenuation
        assertFalse(com.alex.mycelialmind.hive.HyphalPhysics.isRootCandidate(4, 5));
        assertTrue(com.alex.mycelialmind.hive.HyphalPhysics.isRootCandidate(5, 5));
        assertEquals(15, com.alex.mycelialmind.hive.HyphalPhysics.nextNutrient(0, true));
        assertEquals(14, com.alex.mycelialmind.hive.HyphalPhysics.nextNutrient(15, false));
        assertEquals(0, com.alex.mycelialmind.hive.HyphalPhysics.nextNutrient(1, false));
        assertEquals(0, com.alex.mycelialmind.hive.HyphalPhysics.nextNutrient(0, false));

        // Traversal thickening, charge threshold & traffic-fed nourishment
        assertEquals(0, com.alex.mycelialmind.hive.HyphalPhysics.strengthForTraversals(9));
        assertEquals(1, com.alex.mycelialmind.hive.HyphalPhysics.strengthForTraversals(10));
        assertEquals(2, com.alex.mycelialmind.hive.HyphalPhysics.strengthForTraversals(18));
        assertEquals(3, com.alex.mycelialmind.hive.HyphalPhysics.strengthForTraversals(30));
        assertEquals(5, com.alex.mycelialmind.hive.HyphalPhysics.computeTrafficFedNutrient(3, false));
        assertEquals(4, com.alex.mycelialmind.hive.HyphalPhysics.computeTrafficFedNutrient(3, true));
        assertEquals(15, com.alex.mycelialmind.hive.HyphalPhysics.computeTrafficFedNutrient(14, false));
        assertEquals(6, com.alex.mycelialmind.hive.HyphalPhysics.computeDecayedTrafficNutrient(6, 599L));
        assertEquals(5, com.alex.mycelialmind.hive.HyphalPhysics.computeDecayedTrafficNutrient(6, 600L));
        assertEquals(1, com.alex.mycelialmind.hive.HyphalPhysics.computeDecayedTrafficNutrient(1, 2000L));
        assertFalse(com.alex.mycelialmind.hive.HyphalPhysics.shouldWitherFromAbandonment(5999L, false, false));
        assertTrue(com.alex.mycelialmind.hive.HyphalPhysics.shouldWitherFromAbandonment(6000L, false, false));
        assertFalse(com.alex.mycelialmind.hive.HyphalPhysics.shouldWitherFromAbandonment(6000L, true, false));
        assertFalse(com.alex.mycelialmind.hive.HyphalPhysics.shouldWitherFromAbandonment(6000L, false, true));
        assertTrue(com.alex.mycelialmind.hive.HyphalPhysics.shouldWitherFromAbandonment(12000L, false, true));
        assertFalse(com.alex.mycelialmind.hive.HyphalPhysics.chargedForNutrient(7));
        assertTrue(com.alex.mycelialmind.hive.HyphalPhysics.chargedForNutrient(8));

        // Diagonal & face masks
        assertEquals(
                com.alex.mycelialmind.hive.HyphalPhysics.DIAG_SE,
                com.alex.mycelialmind.hive.HyphalPhysics.diagonalBit(1, 1));
        assertEquals(
                com.alex.mycelialmind.hive.HyphalPhysics.DIAG_NW,
                com.alex.mycelialmind.hive.HyphalPhysics.oppositeDiagonalBit(1, 1));
        assertEquals(
                com.alex.mycelialmind.hive.HyphalPhysics.FACE_DOWN,
                com.alex.mycelialmind.hive.HyphalPhysics.effectiveFaces((byte) 0));
    }

    @Test
    void neoforgeTraceLootSpecsAndBossPartDamageMathHold() {
        var rng = net.minecraft.util.RandomSource.create(12345L);
        java.util.Set<String> undergroundItems = new java.util.HashSet<>();
        java.util.Set<String> deepItems = new java.util.HashSet<>();
        for (int i = 0; i < 200; i++) {
            var u = com.alex.mycelialmind.world.MycelialLootSystem.rollTraceDropSpec("underground_traces", rng);
            assertNotNull(u);
            assertTrue(u.count() >= 1 && u.count() <= 4);
            undergroundItems.add(u.itemId());

            var d = com.alex.mycelialmind.world.MycelialLootSystem.rollTraceDropSpec("deep_traces", rng);
            assertNotNull(d);
            assertTrue(d.count() >= 1 && d.count() <= 4);
            deepItems.add(d.itemId());
        }
        assertEquals(4, undergroundItems.size());
        assertEquals(5, deepItems.size());
        assertNull(com.alex.mycelialmind.world.MycelialLootSystem.rollTraceDropSpec("unknown", rng));
        assertNull(com.alex.mycelialmind.world.MycelialLootSystem.rollTraceDropSpec("underground_traces", null));

        assertEquals(13.5F, SynapticCommandSystem.computeBossPartDamage(true, false, false, false, 10.0F), 1.0E-4F);
        assertEquals(7.5F, SynapticCommandSystem.computeBossPartDamage(false, true, false, false, 10.0F), 1.0E-4F);
        assertEquals(10.0F, SynapticCommandSystem.computeBossPartDamage(false, true, true, false, 10.0F), 1.0E-4F);
        assertEquals(10.0F, SynapticCommandSystem.computeBossPartDamage(false, true, false, true, 10.0F), 1.0E-4F);
        assertEquals(0.0F, SynapticCommandSystem.computeBossPartDamage(true, false, false, false, -5.0F), 1.0E-4F);
        assertEquals(0.0F, SynapticCommandSystem.computeBossPartDamage(true, false, false, false, Float.NaN), 1.0E-4F);
    }

    @Test
    void ongoingResearchObservationAndNextStepEvaluationHoldAllBranches() {
        // CreatureObservation & ExpeditionGoal id mapping
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.CreatureObservation.NONE,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.CreatureObservation.byId(-99));
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.CreatureObservation.CONFIRMED_PROJECTILE_ADAPTATION,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.CreatureObservation.byId(3));
        assertEquals(
                "message.mycelialmind.scanner_obs.confirmed_projectile",
                com.alex.mycelialmind.hive.ProgressionGoalEngine.CreatureObservation.CONFIRMED_PROJECTILE_ADAPTATION
                        .translationKey());
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ExpeditionGoal.NONE,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ExpeditionGoal.byId(99));
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ExpeditionGoal.USE_TO_ADVANTAGE,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ExpeditionGoal.byId(1));
        assertEquals(
                "use_to_advantage",
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ExpeditionGoal.USE_TO_ADVANTAGE.key());
        assertEquals(
                "codex.mycelialmind.research.goal.reclaim_cave",
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ExpeditionGoal.RECLAIM_CAVE.translationKey());

        // Observations across pre-combat, learning, confirmed, and other dominant stimulus
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.CreatureObservation.INSUFFICIENT_EVIDENCE,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveCreatureObservation(
                        false, false, false, 0.0D, null, 0.0D, 70.0D));
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.CreatureObservation.INSUFFICIENT_EVIDENCE,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveCreatureObservation(
                        false, false, false, 5.0D, com.alex.mycelialmind.hive.StimulusType.PROJECTILE, 9.9D, 70.0D));
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.CreatureObservation.LEARNING_PROJECTILE,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveCreatureObservation(
                        false, false, false, 10.0D, com.alex.mycelialmind.hive.StimulusType.PROJECTILE, 10.0D, 70.0D));
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.CreatureObservation.LEARNING_PROJECTILE,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveCreatureObservation(
                        false, true, false, 75.0D, com.alex.mycelialmind.hive.StimulusType.PROJECTILE, 75.0D, 70.0D));
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.CreatureObservation.LEARNING_PROJECTILE,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveCreatureObservation(
                        false, false, true, 12.0D, com.alex.mycelialmind.hive.StimulusType.MELEE, 25.0D, 70.0D));
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.CreatureObservation.OTHER_DOMINANT_RESPONSE,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveCreatureObservation(
                        false, false, false, 0.0D, com.alex.mycelialmind.hive.StimulusType.MELEE, 25.0D, 70.0D));
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.CreatureObservation.OTHER_DOMINANT_RESPONSE,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveCreatureObservation(
                        false,
                        false,
                        false,
                        Double.NaN,
                        com.alex.mycelialmind.hive.StimulusType.FIRE,
                        75.0D,
                        Double.NaN));
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.CreatureObservation.CONFIRMED_PROJECTILE_ADAPTATION,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveCreatureObservation(
                        true, false, false, 70.0D, com.alex.mycelialmind.hive.StimulusType.PROJECTILE, 70.0D, 70.0D));
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.CreatureObservation.CONFIRMED_PROJECTILE_ADAPTATION,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveCreatureObservation(
                        false, true, true, 75.0D, com.alex.mycelialmind.hive.StimulusType.PROJECTILE, 75.0D, 70.0D));

        // Next steps: pre-adaptation and unpinned
        int identified = com.alex.mycelialmind.hive.ProgressionGoalEngine.RESEARCH_BIT_ADAPTATION_IDENTIFIED;
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ResearchNextStep.AWAITING_FIRST_ADAPTATION,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveResearchNextStep(
                        com.alex.mycelialmind.hive.ProgressionGoalEngine.ExpeditionGoal.USE_TO_ADVANTAGE,
                        0,
                        true,
                        true,
                        true,
                        true,
                        true,
                        true,
                        true,
                        20.0D));
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ResearchNextStep.CHOOSE_EXPEDITION_GOAL,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveResearchNextStep(
                        null, identified, true, true, false, false, false, false, false, 20.0D));
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ResearchNextStep.CHOOSE_EXPEDITION_GOAL,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveResearchNextStep(
                        com.alex.mycelialmind.hive.ProgressionGoalEngine.ExpeditionGoal.NONE,
                        identified,
                        true,
                        true,
                        false,
                        false,
                        false,
                        false,
                        false,
                        20.0D));

        // USE_TO_ADVANTAGE branch
        var goalAdv = com.alex.mycelialmind.hive.ProgressionGoalEngine.ExpeditionGoal.USE_TO_ADVANTAGE;
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ResearchNextStep.MISSING_BIO_EXTRACTOR,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveResearchNextStep(
                        goalAdv, identified, false, true, false, false, false, false, false, 20.0D));
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ResearchNextStep.WEAKEN_AND_EXTRACT_SAMPLE,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveResearchNextStep(
                        goalAdv, identified, true, true, false, false, false, false, false, 20.0D));
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ResearchNextStep.SAMPLE_READY_MISSING_BIOMASS,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveResearchNextStep(
                        goalAdv, identified, true, true, true, false, true, true, true, 20.0D));
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ResearchNextStep.SAMPLE_READY_MISSING_CATALYST,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveResearchNextStep(
                        goalAdv,
                        identified | com.alex.mycelialmind.hive.ProgressionGoalEngine.RESEARCH_BIT_SAMPLE_EXTRACTED,
                        true,
                        true,
                        false,
                        true,
                        false,
                        false,
                        true,
                        20.0D));
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ResearchNextStep.SAMPLE_READY_MISSING_BENCH,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveResearchNextStep(
                        goalAdv, identified, true, true, true, true, false, true, false, 20.0D));
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ResearchNextStep.SAMPLE_READY_TO_SYNTHESIZE,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveResearchNextStep(
                        goalAdv, identified, true, true, true, true, false, true, true, 20.0D));
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ResearchNextStep.COMPLETED_BIOTECH_SYNTHESIS,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveResearchNextStep(
                        goalAdv,
                        identified | com.alex.mycelialmind.hive.ProgressionGoalEngine.RESEARCH_BIT_BIOTECH_SYNTHESIZED,
                        false,
                        false,
                        false,
                        false,
                        false,
                        false,
                        false,
                        20.0D));

        // RECLAIM_CAVE branch
        var goalCave = com.alex.mycelialmind.hive.ProgressionGoalEngine.ExpeditionGoal.RECLAIM_CAVE;
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ResearchNextStep.MISSING_BIO_SCANNER,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveResearchNextStep(
                        goalCave, identified, true, false, false, false, false, false, false, 20.0D));
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ResearchNextStep.THREAT_ALREADY_ZERO,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveResearchNextStep(
                        goalCave, identified, true, true, false, false, false, false, false, 0.0D));
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ResearchNextStep.THREAT_ALREADY_ZERO,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveResearchNextStep(
                        goalCave, identified, true, true, false, false, false, false, false, Double.NaN));
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ResearchNextStep.LOCATE_NODE_AND_RECORD_THREAT,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveResearchNextStep(
                        goalCave, identified, true, true, false, false, false, false, false, 15.0D));
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ResearchNextStep.DESTROY_LOCATED_NODE,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveResearchNextStep(
                        goalCave,
                        identified | com.alex.mycelialmind.hive.ProgressionGoalEngine.RESEARCH_BIT_NODE_THREAT_RECORDED,
                        true,
                        true,
                        false,
                        false,
                        false,
                        false,
                        false,
                        15.0D));
        assertEquals(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ResearchNextStep.COMPLETED_NODE_DESTRUCTION,
                com.alex.mycelialmind.hive.ProgressionGoalEngine.resolveResearchNextStep(
                        goalCave,
                        identified | com.alex.mycelialmind.hive.ProgressionGoalEngine.RESEARCH_BIT_NODE_DESTROYED,
                        true,
                        false,
                        false,
                        false,
                        false,
                        false,
                        false,
                        0.0D));

        assertTrue(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ResearchNextStep.SAMPLE_READY_MISSING_BIOMASS
                        .isWarning());
        assertFalse(
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ResearchNextStep.WEAKEN_AND_EXTRACT_SAMPLE
                        .isWarning());
        assertEquals(
                "sample_ready_missing_biomass",
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ResearchNextStep.SAMPLE_READY_MISSING_BIOMASS.id());
        assertEquals(
                "codex.mycelialmind.research.step.sample_ready_missing_biomass",
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ResearchNextStep.SAMPLE_READY_MISSING_BIOMASS
                        .translationKey());
        assertEquals(
                "hud.mycelialmind.research.step.sample_ready_missing_biomass",
                com.alex.mycelialmind.hive.ProgressionGoalEngine.ResearchNextStep.SAMPLE_READY_MISSING_BIOMASS
                        .hudTranslationKey());
    }

    @Test
    void reactiveLoopFadingDuckingBossTensionAndNexusHumMathHold() {
        assertEquals(1.0F, EvolutionRank.computeAudioDuckingMultiplier(0, 40, 0.55F), 1.0E-5F);
        assertEquals(0.45F, EvolutionRank.computeAudioDuckingMultiplier(40, 40, 0.55F), 1.0E-5F);
        assertEquals(0.725F, EvolutionRank.computeAudioDuckingMultiplier(20, 40, 0.55F), 1.0E-5F);
        assertEquals(0.15F, EvolutionRank.computeAudioDuckingMultiplier(40, 40, 2.0F), 1.0E-5F);

        assertEquals(0.04F, EvolutionRank.computeSmoothFadeVolume(0.0F, 0.50F, 0.04F), 1.0E-5F);
        assertEquals(0.50F, EvolutionRank.computeSmoothFadeVolume(0.48F, 0.50F, 0.04F), 1.0E-5F);
        assertEquals(0.26F, EvolutionRank.computeSmoothFadeVolume(0.30F, 0.0F, 0.04F), 1.0E-5F);

        assertEquals(0.0F, EvolutionRank.computeBossTensionBedVolume(false, 0.5F, 1.0F, 1.0F), 1.0E-5F);
        float bossFullHp = EvolutionRank.computeBossTensionBedVolume(true, 1.0F, 1.0F, 1.0F);
        float bossLowHp = EvolutionRank.computeBossTensionBedVolume(true, 0.1F, 1.0F, 1.0F);
        float bossDucked = EvolutionRank.computeBossTensionBedVolume(true, 0.1F, 1.0F, 0.5F);
        assertTrue(bossLowHp > bossFullHp && bossFullHp > 0.25F);
        assertEquals(bossLowHp * 0.5F, bossDucked, 1.0E-4F);

        assertEquals(0.0F, EvolutionRank.computeSovereignNexusHumVolume(700.0D, 24.0D, 1.0F, 1.0F), 1.0E-5F);
        float nexusNear = EvolutionRank.computeSovereignNexusHumVolume(4.0D, 24.0D, 1.0F, 1.0F);
        float nexusFar = EvolutionRank.computeSovereignNexusHumVolume(400.0D, 24.0D, 1.0F, 1.0F);
        assertTrue(nexusNear > nexusFar && nexusFar > 0.05F);
    }

    @Test
    void ecosystemPurposeEngineMapsBlocksBloomsItemsAndCounterplayCleanly() {
        assertTrue(com.alex.mycelialmind.hive.EcosystemPurposeEngine.isAntiAssimilationBlockPath(
                "mycelialmind", "mycelial_arch_brick"));
        assertTrue(com.alex.mycelialmind.hive.EcosystemPurposeEngine.isAntiAssimilationBlockPath(
                "mycelialmind", "reinforced_bio_barrier"));
        assertFalse(
                com.alex.mycelialmind.hive.EcosystemPurposeEngine.isAntiAssimilationBlockPath("minecraft", "stone"));
        assertFalse(com.alex.mycelialmind.hive.EcosystemPurposeEngine.isAntiAssimilationBlockPath(
                "mycelialmind", "mycelial_stone"));

        assertTrue(com.alex.mycelialmind.hive.EcosystemPurposeEngine.isSeismicDamperBlockPath(
                "mycelialmind", "chitin_pillar"));
        assertFalse(com.alex.mycelialmind.hive.EcosystemPurposeEngine.isSeismicDamperBlockPath(
                "mycelialmind", "mycelial_arch_brick"));

        assertTrue(com.alex.mycelialmind.hive.EcosystemPurposeEngine.isFertileSubstrateBlockPath(
                "mycelialmind", "mycelial_stone"));
        assertTrue(com.alex.mycelialmind.hive.EcosystemPurposeEngine.isFertileSubstrateBlockPath(
                "mycelialmind", "luminescent_amber_vein"));
        assertFalse(com.alex.mycelialmind.hive.EcosystemPurposeEngine.isFertileSubstrateBlockPath(
                "mycelialmind", "chitin_pillar"));

        assertTrue(com.alex.mycelialmind.hive.EcosystemPurposeEngine.isBruteStunBarrierPath(
                "mycelialmind", "chitin_pillar"));
        assertTrue(com.alex.mycelialmind.hive.EcosystemPurposeEngine.isBruteStunBarrierPath(
                "mycelialmind", "reinforced_bio_barrier"));
        assertTrue(com.alex.mycelialmind.hive.EcosystemPurposeEngine.isPermeableEmbrasurePath(
                "mycelialmind", "bio_chitin_lattice"));
        assertTrue(com.alex.mycelialmind.hive.EcosystemPurposeEngine.isAmberConduitPath(
                "mycelialmind", "luminescent_amber_vein"));

        assertEquals(24, com.alex.mycelialmind.hive.EcosystemPurposeEngine.computePylonEffectiveRadius(24, false, 1));
        assertEquals(28, com.alex.mycelialmind.hive.EcosystemPurposeEngine.computePylonEffectiveRadius(24, true, 0));
        assertEquals(27, com.alex.mycelialmind.hive.EcosystemPurposeEngine.computePylonEffectiveRadius(24, false, 2));
        assertEquals(31, com.alex.mycelialmind.hive.EcosystemPurposeEngine.computePylonEffectiveRadius(24, true, 3));

        assertEquals(1, com.alex.mycelialmind.hive.EcosystemPurposeEngine.computeBenchEffectiveLabTier(1, false));
        assertEquals(2, com.alex.mycelialmind.hive.EcosystemPurposeEngine.computeBenchEffectiveLabTier(1, true));
        assertEquals(3, com.alex.mycelialmind.hive.EcosystemPurposeEngine.computeBenchEffectiveLabTier(2, true));
        assertEquals(3, com.alex.mycelialmind.hive.EcosystemPurposeEngine.computeBenchEffectiveLabTier(3, true));

        assertEquals(
                com.alex.mycelialmind.hive.EcosystemPurposeEngine.BloomAuraKind.SANCTUARY_REGEN,
                com.alex.mycelialmind.hive.EcosystemPurposeEngine.bloomAuraForPalette(0));
        assertEquals(
                com.alex.mycelialmind.hive.EcosystemPurposeEngine.BloomAuraKind.STRENGTH,
                com.alex.mycelialmind.hive.EcosystemPurposeEngine.bloomAuraForPalette(1));
        assertEquals(
                com.alex.mycelialmind.hive.EcosystemPurposeEngine.BloomAuraKind.SPEED,
                com.alex.mycelialmind.hive.EcosystemPurposeEngine.bloomAuraForPalette(2));
        assertEquals(
                com.alex.mycelialmind.hive.EcosystemPurposeEngine.BloomAuraKind.FIRE_RESISTANCE,
                com.alex.mycelialmind.hive.EcosystemPurposeEngine.bloomAuraForPalette(3));
        assertEquals(
                com.alex.mycelialmind.hive.EcosystemPurposeEngine.BloomAuraKind.RESISTANCE,
                com.alex.mycelialmind.hive.EcosystemPurposeEngine.bloomAuraForPalette(4));
        assertEquals(
                com.alex.mycelialmind.hive.EcosystemPurposeEngine.BloomAuraKind.INSIGHT,
                com.alex.mycelialmind.hive.EcosystemPurposeEngine.bloomAuraForPalette(5));

        assertTrue(com.alex.mycelialmind.hive.EcosystemPurposeEngine.shouldProjectilePassThroughLattice(true, true));
        assertTrue(com.alex.mycelialmind.hive.EcosystemPurposeEngine.shouldProjectilePassThroughLattice(false, false));
        assertFalse(com.alex.mycelialmind.hive.EcosystemPurposeEngine.shouldProjectilePassThroughLattice(false, true));

        assertFalse(com.alex.mycelialmind.hive.EcosystemPurposeEngine.shouldDefusePyroShroom(0, true, true));
        assertFalse(com.alex.mycelialmind.hive.EcosystemPurposeEngine.shouldDefusePyroShroom(15, false, false));
        assertTrue(com.alex.mycelialmind.hive.EcosystemPurposeEngine.shouldDefusePyroShroom(15, true, false));
        assertTrue(com.alex.mycelialmind.hive.EcosystemPurposeEngine.shouldDefusePyroShroom(15, false, true));

        assertEquals(-1, com.alex.mycelialmind.hive.EcosystemPurposeEngine.computeDowngradedInfectionAmplifier(0));
        assertEquals(0, com.alex.mycelialmind.hive.EcosystemPurposeEngine.computeDowngradedInfectionAmplifier(1));
        assertEquals(1, com.alex.mycelialmind.hive.EcosystemPurposeEngine.computeDowngradedInfectionAmplifier(2));

        assertTrue(com.alex.mycelialmind.hive.EcosystemPurposeEngine.shouldProjectWardenAura(true, false, false));
        assertFalse(com.alex.mycelialmind.hive.EcosystemPurposeEngine.shouldProjectWardenAura(false, false, false));
        assertFalse(com.alex.mycelialmind.hive.EcosystemPurposeEngine.shouldProjectWardenAura(true, true, false));
        assertFalse(com.alex.mycelialmind.hive.EcosystemPurposeEngine.shouldProjectWardenAura(true, false, true));
    }

    @Test
    void acquisitionDifficultyEngineGatingMaintenanceAndUpkeepHold() {
        assertTrue(com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.canUpgradeToTier(
                1, com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, false, false));
        assertFalse(com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.canUpgradeToTier(
                2, com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, false, false));
        assertTrue(com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.canUpgradeToTier(
                2, com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED, false, false));
        assertTrue(com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.canUpgradeToTier(
                2, com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, true, false));
        assertFalse(com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.canUpgradeToTier(
                3, com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED, false, false));
        assertTrue(com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.canUpgradeToTier(
                3, com.alex.mycelialmind.hive.HiveProgressionTier.ADAPTIVE, false, false));
        assertTrue(com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.canUpgradeToTier(
                3, com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, true, false));
        assertTrue(com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.canUpgradeToTier(
                3, com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, false, true));

        assertEquals(
                com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED,
                com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.requiredActForTier(2));
        assertEquals(
                com.alex.mycelialmind.hive.HiveProgressionTier.ADAPTIVE,
                com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.requiredActForTier(3));

        assertFalse(com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.canCrystallizeAmber(
                com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, false, false));
        assertTrue(com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.canCrystallizeAmber(
                com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED, false, false));
        assertTrue(com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.canCrystallizeAmber(
                com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, true, false));

        assertFalse(com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.canOpenRift(
                com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED, false, false));
        assertTrue(com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.canOpenRift(
                com.alex.mycelialmind.hive.HiveProgressionTier.ADAPTIVE, false, false));
        assertTrue(com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.canOpenRift(
                com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, true, false));

        assertFalse(com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.canSynthesizeMutagenOrSerum(
                com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, 1));
        assertTrue(com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.canSynthesizeMutagenOrSerum(
                com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED, 1));
        assertTrue(com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.canSynthesizeMutagenOrSerum(
                com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, 2));

        assertFalse(com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.canSynthesizeBloomDuplication(
                com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED, 1, false));
        assertTrue(com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.canSynthesizeBloomDuplication(
                com.alex.mycelialmind.hive.HiveProgressionTier.ADAPTIVE, 1, false));
        assertTrue(com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.canSynthesizeBloomDuplication(
                com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, 2, false));

        assertFalse(com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.canSynthesizeChimeraOvum(
                com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED, 2, false));
        assertTrue(com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.canSynthesizeChimeraOvum(
                com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED, 3, false));
        assertTrue(com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.canSynthesizeChimeraOvum(
                com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, 1, true));

        assertEquals(
                0, com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.computePylonDrain(1, false, false, false));
        assertEquals(
                1, com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.computePylonDrain(2, false, false, false));
        assertEquals(0, com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.computePylonDrain(2, false, true, true));
        assertEquals(
                2, com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.computePylonDrain(1, true, false, false));
        assertEquals(1, com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.computePylonDrain(1, true, true, true));

        assertEquals(25, com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.pylonRechargeAmount("amethyst_shard"));
        assertEquals(15, com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.pylonRechargeAmount("latent_spore"));
        assertEquals(
                10, com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.pylonRechargeAmount("mycelial_biomass"));
        assertEquals(100, com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.pylonRechargeAmount("synaptic_core"));
        assertEquals(0, com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.pylonRechargeAmount("dirt"));

        assertEquals(16, com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.turretAmmoGain("latent_spore"));
        assertEquals(24, com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.turretAmmoGain("amethyst_shard"));
        assertEquals(32, com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.turretAmmoGain("spore_antidote"));
        assertEquals(
                64, com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.turretAmmoGain("concentrated_antidote"));
        assertEquals(0, com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.turretAmmoGain("stone"));

        assertFalse(
                com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.shouldBloomConsumeMaturation(5, false, false));
        assertTrue(
                com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.shouldBloomConsumeMaturation(6, false, false));
        assertFalse(
                com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.shouldBloomConsumeMaturation(12, true, false));
        assertFalse(
                com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.shouldBloomConsumeMaturation(12, false, true));
    }

    @Test
    void uxJuiceEngineCoversShakeVignetteLerpAndStationVisuals() {
        assertEquals(0.0F, com.alex.mycelialmind.hive.UxJuiceEngine.computeShakeDecay(0.05F, 0.10F));
        float[] zeroAngles = com.alex.mycelialmind.hive.UxJuiceEngine.computeShakeAngles(0.0F, 12.0F, 1.0F);
        assertEquals(0.0F, zeroAngles[0]);
        assertEquals(0.0F, zeroAngles[1]);
        assertEquals(0.0F, zeroAngles[2]);

        float[] clampedAngles = com.alex.mycelialmind.hive.UxJuiceEngine.computeShakeAngles(5.0F, 7.0F, 2.0F);
        for (float ang : clampedAngles) {
            assertTrue(Math.abs(ang) <= com.alex.mycelialmind.hive.UxJuiceEngine.MAX_SHAKE_DEGREES + 1e-4F);
        }

        var rotVignette =
                com.alex.mycelialmind.hive.UxJuiceEngine.computeVignetteState(true, true, true, true, 0.0F, 1.0F);
        var rotVignetteOtherPhase =
                com.alex.mycelialmind.hive.UxJuiceEngine.computeVignetteState(true, true, true, true, 1.7F, 1.0F);
        assertEquals(0x9D4EDD, rotVignette.argb() & 0x00FFFFFF);
        assertTrue(rotVignette.alpha() > 0.0F
                && rotVignette.alpha() <= com.alex.mycelialmind.hive.UxJuiceEngine.MAX_VIGNETTE_ALPHA);
        assertEquals(rotVignette.alpha(), rotVignetteOtherPhase.alpha(), 1e-6F);
        assertTrue(com.alex.mycelialmind.hive.UxJuiceEngine.MAX_VIGNETTE_ALPHA <= 0.20F + 1e-6F);

        var clearVignette =
                com.alex.mycelialmind.hive.UxJuiceEngine.computeVignetteState(false, false, false, false, 0.5F, 1.0F);
        assertEquals(0.0F, clearVignette.alpha());

        float lerped = com.alex.mycelialmind.hive.UxJuiceEngine.lerpBarValue(10.0F, 50.0F, 0.25F);
        assertEquals(20.0F, lerped, 1e-4F);
        assertEquals(50.0F, com.alex.mycelialmind.hive.UxJuiceEngine.lerpBarValue(49.998F, 50.0F, 0.25F), 1e-4F);
        assertTrue(com.alex.mycelialmind.hive.UxJuiceEngine.computeBarPulseAlpha(5.0F) > 0.0F);

        var pylonDepleted = com.alex.mycelialmind.hive.UxJuiceEngine.computePylonVisualState(0, 100);
        assertEquals(0.0F, pylonDepleted.speedMultiplier());
        var pylonLow = com.alex.mycelialmind.hive.UxJuiceEngine.computePylonVisualState(15, 100);
        assertEquals(0x00FFB703, pylonLow.tintArgb() & 0x00FFFFFF);
        var pylonHealthy = com.alex.mycelialmind.hive.UxJuiceEngine.computePylonVisualState(80, 100);
        assertTrue(pylonHealthy.speedMultiplier() > pylonLow.speedMultiplier());

        var turretEmpty = com.alex.mycelialmind.hive.UxJuiceEngine.computeTurretVisualState(0, 64, false, 3);
        assertEquals(0x00E63946, turretEmpty.tintArgb() & 0x00FFFFFF);
        var turretLow = com.alex.mycelialmind.hive.UxJuiceEngine.computeTurretVisualState(5, 64, false, 2);
        assertEquals(0x00FFB703, turretLow.tintArgb() & 0x00FFFFFF);

        var benchReady = com.alex.mycelialmind.hive.UxJuiceEngine.computeBenchVisualState(2, true, false);
        assertTrue(benchReady.speedMultiplier() >= 2.5F);
    }

    @Test
    void uxJuiceEngineV2CoversQuadraticTraumaFovPulseBearingAndReticle() {
        float[] restTrauma = com.alex.mycelialmind.hive.UxJuiceEngine.computeTraumaShake(0.0F, 10.0F, 1.0F);
        assertEquals(0.0F, restTrauma[0]);
        assertEquals(0.0F, restTrauma[1]);
        assertEquals(0.0F, restTrauma[2]);

        // Quadratic scaling: half trauma yields <= 1/4 max possible amplitude relative to full trauma
        float[] fullTrauma = com.alex.mycelialmind.hive.UxJuiceEngine.computeTraumaShake(1.0F, 5.0F, 1.0F);
        float[] halfTrauma = com.alex.mycelialmind.hive.UxJuiceEngine.computeTraumaShake(0.5F, 5.0F, 1.0F);
        for (int i = 0; i < 3; i++) {
            assertEquals(fullTrauma[i] * 0.25F, halfTrauma[i], 1e-4F);
            assertTrue(Math.abs(fullTrauma[i]) <= com.alex.mycelialmind.hive.UxJuiceEngine.MAX_SHAKE_DEGREES + 1e-4F);
        }

        // Directional roll preserves lateral sign and clamps
        float rightRoll = com.alex.mycelialmind.hive.UxJuiceEngine.computeDirectionalDamageRoll(1.0F, 1.0F, 1.0F);
        float leftRoll = com.alex.mycelialmind.hive.UxJuiceEngine.computeDirectionalDamageRoll(1.0F, -1.0F, 1.0F);
        assertTrue(rightRoll > 0.0F && leftRoll < 0.0F);
        assertEquals(com.alex.mycelialmind.hive.UxJuiceEngine.MAX_DAMAGE_ROLL_DEGREES, rightRoll, 1e-4F);

        // Punctual spring FOV pulse: kicks from velocity and settles cleanly to ZERO with no continuous oscillation
        var pulse = new com.alex.mycelialmind.hive.UxJuiceEngine.FovPulseState(0.0F, 2.2F);
        for (int t = 0; t < 80; t++) {
            pulse = com.alex.mycelialmind.hive.UxJuiceEngine.stepFovPulse(pulse, 0.28F, 0.68F);
        }
        assertEquals(com.alex.mycelialmind.hive.UxJuiceEngine.FovPulseState.ZERO, pulse);
        assertEquals(
                com.alex.mycelialmind.hive.UxJuiceEngine.MAX_FOV_PULSE_DEGREES,
                com.alex.mycelialmind.hive.UxJuiceEngine.computeClampedFovDelta(25.0F, 1.0F),
                1e-4F);

        // Relative threat bearing in Minecraft yaw convention (yaw=0 looks toward +Z, right is -X)
        assertEquals(
                0.0F,
                com.alex.mycelialmind.hive.UxJuiceEngine.computeRelativeThreatBearingRad(0.0D, 0.0D, 10.0D),
                1e-4F);
        assertEquals(
                (float) (Math.PI / 2.0D),
                com.alex.mycelialmind.hive.UxJuiceEngine.computeRelativeThreatBearingRad(0.0D, -10.0D, 0.0D),
                1e-4F);
        assertEquals(
                (float) (-Math.PI / 2.0D),
                com.alex.mycelialmind.hive.UxJuiceEngine.computeRelativeThreatBearingRad(0.0D, 10.0D, 0.0D),
                1e-4F);
        assertEquals(
                (float) Math.PI,
                Math.abs(com.alex.mycelialmind.hive.UxJuiceEngine.computeRelativeThreatBearingRad(0.0D, 0.0D, -10.0D)),
                1e-4F);

        // Reticle flash alpha: 0 at rest, quadratic decay
        assertEquals(0.0F, com.alex.mycelialmind.hive.UxJuiceEngine.computeReticleFlashAlpha(0.0F, 6.0F));
        assertEquals(0.25F, com.alex.mycelialmind.hive.UxJuiceEngine.computeReticleFlashAlpha(3.0F, 6.0F), 1e-4F);

        // Station recoil pulse: peaks at t=0, settles cleanly at 0
        assertEquals(
                0.14F, com.alex.mycelialmind.hive.UxJuiceEngine.computeStationRecoilOffset(0.0F, 7.0F, 0.14F), 1e-4F);
        assertEquals(
                0.0F, com.alex.mycelialmind.hive.UxJuiceEngine.computeStationRecoilOffset(7.0F, 7.0F, 0.14F), 1e-4F);

        // JuiceCueType round-trip, bounds, & config defaults
        for (var cue : com.alex.mycelialmind.hive.UxJuiceEngine.JuiceCueType.values()) {
            assertEquals(cue.ordinal(), cue.id() & 0xFF);
            assertEquals(cue, com.alex.mycelialmind.hive.UxJuiceEngine.JuiceCueType.fromId(cue.id()));
            assertTrue(
                    Float.isFinite(cue.defaultTrauma()) && cue.defaultTrauma() >= 0.0F && cue.defaultTrauma() <= 1.0F);
            assertTrue(Float.isFinite(cue.defaultFovKickDeg()));
            assertTrue(cue.flashDurationTicks() >= 0 && cue.arcDurationTicks() >= 0);
            assertNotEquals(0, cue.reticleArgb());
        }
        assertEquals(
                com.alex.mycelialmind.hive.UxJuiceEngine.JuiceCueType.RELIC_PULSE,
                com.alex.mycelialmind.hive.UxJuiceEngine.JuiceCueType.fromId((byte) 99));
        assertEquals(0.55D, com.alex.mycelialmind.config.MycelialClientConfig.fovPulseScale(), 1e-6D);
        assertTrue(com.alex.mycelialmind.config.MycelialClientConfig.reticleCuesEnabled());
    }
}
