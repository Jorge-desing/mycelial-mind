package com.alex.mycelialmind.test;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.block.entity.MonumentFocusBlockEntity;
import com.alex.mycelialmind.block.entity.PurificationTurretBlockEntity;
import com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity;
import com.alex.mycelialmind.colony.ColonySymbioticResonance;
import com.alex.mycelialmind.colony.SovereignColonyData;
import com.alex.mycelialmind.colony.SovereignColonyDirector;
import com.alex.mycelialmind.colony.SovereignColonySavedData;
import com.alex.mycelialmind.entity.HyphalVeinEntity;
import com.alex.mycelialmind.entity.PurifierDroneEntity;
import com.alex.mycelialmind.entity.SporelingEntity;
import com.alex.mycelialmind.hive.AdaptationCounterWindow;
import com.alex.mycelialmind.hive.AdaptationTrait;
import com.alex.mycelialmind.hive.EvolutionRank;
import com.alex.mycelialmind.hive.HiveMindSavedData;
import com.alex.mycelialmind.hive.HyphalSiegeDirector;
import com.alex.mycelialmind.hive.StimulusType;
import com.alex.mycelialmind.item.ChitinArmorItem;
import com.alex.mycelialmind.recipe.DataMapEntryIngredient;
import com.alex.mycelialmind.recipe.MycelialConfigCondition;
import com.alex.mycelialmind.registry.ModAttachments;
import com.alex.mycelialmind.registry.ModAttributes;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModEntities;
import com.alex.mycelialmind.registry.ModItems;
import com.alex.mycelialmind.symbiosis.PlayerSymbiosisData;
import com.alex.mycelialmind.symbiosis.SymbioticMutagen;
import com.alex.mycelialmind.world.ChunkEpigeneticsData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Isolated NeoForge GameTests for Wave 4 pillars:
 * LevelChunk epigenetic memory, Forge Energy station capabilities, custom ICustomIngredient/ICondition recipes,
 * ItemAttributeModifierEvent scaling, and AnvilUpdateEvent armor progression.
 */
@PrefixGameTestTemplate(false)
public final class NeoForgeWave4GameTests {
    private NeoForgeWave4GameTests() {}

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "neoforge_wave4_integration",
            timeoutTicks = 120)
    public static void chunkEpigeneticsFeCapabilitiesCustomRecipesAndArmorEventsWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(2, 1, 2));

        ChunkEpigeneticsData epigenetics = ChunkEpigeneticsData.get(level, origin);
        epigenetics.reset();
        float beforeTrauma = epigenetics.getPurificationTrauma();
        ChunkEpigeneticsData.recordSporeActivity(level, origin, 50.0F);
        helper.assertTrue(
                epigenetics.getSporeSaturation() >= 50.0F && epigenetics.computeSpreadMultiplier() > 1.2D,
                "Chunk spore saturation must accelerate local mycelial spread multiplier.");
        ChunkEpigeneticsData.recordPurificationTrauma(level, origin, 85.0F);
        helper.assertTrue(
                epigenetics.getPurificationTrauma() > beforeTrauma && epigenetics.computeSpreadMultiplier() < 0.70D,
                "Purification trauma must scar the chunk and dampen re-colonization speed.");

        BlockPos pylonRel = new BlockPos(1, 1, 1);
        helper.setBlock(pylonRel, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
        BlockPos pylonPos = helper.absolutePos(pylonRel);
        if (level.getBlockEntity(pylonPos) instanceof MonumentFocusBlockEntity focus) {
            focus.setPurificationCharge(10);
            IEnergyStorage pylonEnergy =
                    level.getCapability(Capabilities.EnergyStorage.BLOCK, pylonPos, Direction.NORTH);
            helper.assertTrue(
                    pylonEnergy != null && pylonEnergy.canReceive() && !pylonEnergy.canExtract(),
                    "Purification Pylon must expose input-only Capabilities.EnergyStorage.BLOCK.");
            int accepted = pylonEnergy.receiveEnergy(2000, false);
            helper.assertTrue(
                    accepted == 2000 && focus.getPurificationCharge() == 11 && focus.getFeBuffer() == 0,
                    "2000 FE must synthesize +1 purification charge cleanly.");
        } else {
            helper.fail("Missing MonumentFocusBlockEntity for FE capability test");
        }

        BlockPos turretRel = new BlockPos(3, 1, 1);
        helper.setBlock(turretRel, ModBlocks.PURIFICATION_TURRET.get().defaultBlockState());
        BlockPos turretPos = helper.absolutePos(turretRel);
        if (level.getBlockEntity(turretPos) instanceof PurificationTurretBlockEntity turret) {
            turret.setAmmo(5);
            IEnergyStorage turretEnergy =
                    level.getCapability(Capabilities.EnergyStorage.BLOCK, turretPos, Direction.SOUTH);
            helper.assertTrue(
                    turretEnergy != null && turretEnergy.canReceive() && !turretEnergy.canExtract(),
                    "Purification Turret must expose input-only Capabilities.EnergyStorage.BLOCK.");
            int accepted = turretEnergy.receiveEnergy(4000, false);
            helper.assertTrue(
                    accepted == 4000 && turret.getAmmo() == 6,
                    "4000 FE must synthesize +1 turret ammo while unjammed.");
            turret.applyCorrosiveJam(100);
            helper.assertTrue(
                    turretEnergy.receiveEnergy(4000, false) == 0 && !turretEnergy.canReceive(),
                    "Jammed Purification Turret must refuse FE energy until cleaned.");
        } else {
            helper.fail("Missing PurificationTurretBlockEntity for FE capability test");
        }

        DataMapEntryIngredient fuelIngredient = new DataMapEntryIngredient(DataMapEntryIngredient.MAP_PYLON_FUEL, 20);
        helper.assertTrue(
                fuelIngredient.test(new ItemStack(Items.AMETHYST_SHARD))
                        && fuelIngredient.getItems().anyMatch(s -> s.is(Items.AMETHYST_SHARD)),
                "DataMapEntryIngredient must match high-value pylon_fuel entries and enumerate stacks.");
        helper.assertTrue(
                new MycelialConfigCondition("fe_integration").test(ICondition.IContext.EMPTY),
                "MycelialConfigCondition('fe_integration') must evaluate true by default.");
        ResourceLocation customRecipeId =
                ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "concentrated_antidote_from_pylon_fuel");
        helper.assertTrue(
                level.getRecipeManager().byKey(customRecipeId).isPresent(),
                "Generated recipe using DataMapEntryIngredient + MycelialConfigCondition must load in RecipeManager.");

        ItemStack baseHelm = new ItemStack(ModItems.CHITIN_HELMET.get());
        AnvilUpdateEvent evolveEvent = new AnvilUpdateEvent(
                baseHelm,
                new ItemStack(ModItems.SYNAPTIC_CORE.get()),
                null,
                1L,
                helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL));
        NeoForge.EVENT_BUS.post(evolveEvent);
        ItemStack mutatedHelm = evolveEvent.getOutput();
        helper.assertTrue(
                !mutatedHelm.isEmpty()
                        && ChitinArmorItem.getArmorRank(mutatedHelm) == EvolutionRank.MUTATED
                        && evolveEvent.getCost() == 6L
                        && evolveEvent.getMaterialCost() == 1,
                "AnvilUpdateEvent must evolve BASE Chitin armor + Synaptic Core into MUTATED rank.");

        var modifiers = mutatedHelm.getAttributeModifiers();
        double mutatedInfectionRes = modifiers.modifiers().stream()
                .filter(entry -> entry.attribute().equals(ModAttributes.INFECTION_RESISTANCE)
                        && entry.slot().test(EquipmentSlot.HEAD))
                .mapToDouble(entry -> entry.modifier().amount())
                .sum();
        helper.assertTrue(
                mutatedInfectionRes >= 0.249D,
                "ItemAttributeModifierEvent must stack +0.05 dynamic infection resistance onto MUTATED Chitin armor (found "
                        + mutatedInfectionRes + ").");

        helper.succeed();
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "neoforge_wave4_integration",
            timeoutTicks = 120)
    public static void adaptationExposureTriggersCounterBreakAndBleedsStimulus(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        hive.resetAll();
        long now = level.getGameTime();
        hive.recordStimulus(StimulusType.FIRE, 90.0D, now);
        double scoreBefore = hive.getStimulusScore(StimulusType.FIRE);

        SporelingEntity mob = ModEntities.SPORELING.get().create(level);
        helper.assertTrue(mob != null, "Failed to spawn SporelingEntity for counter-adaptation test.");
        BlockPos pos = helper.absolutePos(new BlockPos(2, 1, 2));
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0F, 0.0F);
        mob.setTraitMask(1 << AdaptationTrait.FIRE_RESISTANT.ordinal());
        mob.setHealth(mob.getMaxHealth());
        level.addFreshEntity(mob);

        mob.hurt(level.damageSources().inFire(), 4.0F);
        helper.assertTrue(
                mob.isAdaptationExposed() && mob.getExposedStimulus() == StimulusType.FIRE,
                "Mitigated fire strike must open a Synaptic Counter-Adaptation Window for FIRE.");

        Player attacker = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        float hpBefore = mob.getHealth();
        mob.hurt(level.damageSources().playerAttack(attacker), 4.0F);
        float dealt = hpBefore - mob.getHealth();
        helper.assertTrue(
                dealt >= 5.3F,
                "Counter-Adaptation Break must amplify follow-up off-type damage by 1.35x (dealt=" + dealt + ").");
        helper.assertTrue(!mob.isAdaptationExposed(), "Counter-Adaptation Break must consume the exposure window.");
        helper.assertTrue(
                mob.getDesyncTicks() >= AdaptationCounterWindow.COUNTER_BREAK_DESYNC_TICKS - 2,
                "Counter-Adaptation Break must desync the exposed mob.");
        helper.assertTrue(
                hive.getStimulusScore(StimulusType.FIRE)
                        <= scoreBefore - AdaptationCounterWindow.COUNTER_BREAK_STIMULUS_BLEED + 0.01D,
                "Counter-Adaptation Break must bleed the exposed stimulus in HiveMindSavedData.");

        mob.discard();
        hive.resetAll();
        helper.succeed();
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "neoforge_wave4_integration",
            timeoutTicks = 120)
    public static void nodeDestructionAppliesEpigeneticScarAndBoostsTurretCadence(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos turretRel = new BlockPos(2, 1, 2);
        helper.setBlock(turretRel, ModBlocks.PURIFICATION_TURRET.get().defaultBlockState());
        BlockPos turretPos = helper.absolutePos(turretRel);

        if (!(level.getBlockEntity(turretPos) instanceof PurificationTurretBlockEntity turret)) {
            helper.fail("Missing PurificationTurretBlockEntity for epigenetic scar test.");
            return;
        }
        ChunkEpigeneticsData epigenetics = ChunkEpigeneticsData.get(level, turretPos);
        epigenetics.reset();
        epigenetics.recordSporeActivity(80.0F, level.getGameTime());
        int baselineInterval = turret.getFireInterval(level);

        // Cauterize chunk beyond scar threshold (purificationTrauma >= 50, sporeSaturation < 35)
        ChunkEpigeneticsData.recordPurificationTrauma(level, turretPos, 90.0F);
        helper.assertTrue(epigenetics.isCauterizedScar(), "Heavy purification trauma must cauterize the chunk.");
        int scarInterval = turret.getFireInterval(level);
        helper.assertTrue(
                scarInterval < baselineInterval && scarInterval >= 8,
                "Cauterized epigenetic scar must accelerate Purification Turret cadence (" + baselineInterval + " -> "
                        + scarInterval + ").");

        helper.succeed();
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "neoforge_wave4_integration",
            timeoutTicks = 120)
    public static void cauterizationEchoPropagatesBoundedAndBlocksRecursion(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        hive.resetAll();

        BlockPos origin = helper.absolutePos(new BlockPos(2, 1, 2));
        ChunkEpigeneticsData epigenetics = ChunkEpigeneticsData.get(level, origin);
        epigenetics.reset();
        ChunkEpigeneticsData.recordPurificationTrauma(level, origin, 95.0F);
        ChunkEpigeneticsData.recordSporeActivity(level, origin, 20.0F);
        float sporeBefore = epigenetics.getSporeSaturation();
        helper.assertTrue(
                epigenetics.isCauterizedScar() && sporeBefore >= 18.0F,
                "Setup must establish a cauterized scar with measurable spore saturation (" + sporeBefore + ").");

        SporelingEntity primary = ModEntities.SPORELING.get().create(level);
        helper.assertTrue(primary != null, "Failed to create primary SporelingEntity.");
        primary.moveTo(origin.getX() + 0.5D, origin.getY(), origin.getZ() + 0.5D, 0.0F, 0.0F);
        primary.setHealth(primary.getMaxHealth());
        level.addFreshEntity(primary);
        primary.setTraitMask(1 << AdaptationTrait.FIRE_RESISTANT.ordinal());

        List<SporelingEntity> neighbors = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            SporelingEntity n = ModEntities.SPORELING.get().create(level);
            helper.assertTrue(n != null, "Failed to create neighbor SporelingEntity " + i);
            n.moveTo(origin.getX() + 1.5D + (i * 0.6D), origin.getY(), origin.getZ() + 0.5D, 0.0F, 0.0F);
            n.setHealth(n.getMaxHealth());
            level.addFreshEntity(n);
            neighbors.add(n);
        }

        // Open direct Counter-Adaptation Window on primary via mitigated FIRE strike
        primary.hurt(level.damageSources().inFire(), 4.0F);
        helper.assertTrue(
                primary.isAdaptationExposed() && !primary.isExposureFromCauterizationEcho(),
                "Direct blocked strike must open a non-echo Counter-Adaptation Window.");

        // Break primary with MELEE -> triggers Cauterization Echo (max 3 neighbors + spore purge)
        Player attacker = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        primary.hurt(level.damageSources().playerAttack(attacker), 3.0F);

        int echoExposedCount = 0;
        SporelingEntity firstEchoExposed = null;
        for (SporelingEntity n : neighbors) {
            if (n.isAdaptationExposed()
                    && n.isExposureFromCauterizationEcho()
                    && n.getExposedStimulus() == StimulusType.FIRE) {
                echoExposedCount++;
                if (firstEchoExposed == null) {
                    firstEchoExposed = n;
                }
            }
        }
        helper.assertTrue(
                echoExposedCount == AdaptationCounterWindow.CAUTERIZATION_ECHO_MAX_TARGETS,
                "Cauterization Echo must expose at most 3 nearby hosts (got " + echoExposedCount + ").");
        float sporeAfterEcho = epigenetics.getSporeSaturation();
        helper.assertTrue(
                sporeAfterEcho <= sporeBefore - AdaptationCounterWindow.CAUTERIZATION_ECHO_SPORE_PURGE + 0.01F,
                "Cauterization Echo must purge 6.0 spore saturation (" + sporeBefore + " -> " + sporeAfterEcho + ").");

        // Anti-cheese check: breaking an echo-exposed neighbor must deal bonus damage without chaining a second echo
        float hpBefore = firstEchoExposed.getHealth();
        firstEchoExposed.hurt(level.damageSources().playerAttack(attacker), 3.0F);
        helper.assertTrue(
                hpBefore - firstEchoExposed.getHealth() >= 4.0F,
                "Echo-exposed neighbor must still take Counter-Adaptation Break bonus damage.");
        helper.assertTrue(
                Math.abs(epigenetics.getSporeSaturation() - sporeAfterEcho) < 0.01F,
                "Breaking an echo-exposed target must not trigger a recursive Cauterization Echo.");

        primary.discard();
        neighbors.forEach(SporelingEntity::discard);
        hive.resetAll();
        helper.succeed();
    }

    private static SovereignColonyData setupResonantColonyArena(
            GameTestHelper helper,
            ServerLevel level,
            SovereignColonySavedData colonyStore,
            String missingBeMsg,
            String inactiveColonyMsg) {
        ColonySymbioticResonance.clearLevel(level);
        colonyStore.resetAll();

        BlockPos nexusRel = new BlockPos(2, 1, 2);
        helper.setBlock(nexusRel, ModBlocks.SOVEREIGN_NEXUS.get().defaultBlockState());
        BlockPos nexusPos = helper.absolutePos(nexusRel);
        if (!(level.getBlockEntity(nexusPos) instanceof SovereignNexusBlockEntity nexus)) {
            helper.fail(missingBeMsg);
            return null;
        }
        nexus.enableAdministrativeOverride(level);
        SovereignColonyData colony = colonyStore.getByNexus(nexusPos);
        helper.assertTrue(
                colony != null && SovereignNexusBlockEntity.isColonyActive(level, nexusPos), inactiveColonyMsg);
        return colony;
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "neoforge_wave4_integration",
            timeoutTicks = 120)
    public static void colonySymbioticResonanceDampensThreatAndSuspendsOnCaution(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SovereignColonySavedData colonyStore = SovereignColonySavedData.get(level);
        SovereignColonyData colony = setupResonantColonyArena(
                helper,
                level,
                colonyStore,
                "Missing SovereignNexusBlockEntity for resonance test.",
                "Sovereign colony must be active inside test bounds.");
        if (colony == null) {
            return;
        }
        BlockPos nexusPos = colony.getNexusPos();

        Player player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.moveTo(nexusPos.getX() + 0.5D, nexusPos.getY() + 1.0D, nexusPos.getZ() + 0.5D, 0.0F, 0.0F);
        PlayerSymbiosisData symbiosis = player.getData(ModAttachments.SYMBIOSIS);
        symbiosis.clearMutagens();
        symbiosis.equipMutagen(SymbioticMutagen.CHITIN_THORNS);
        symbiosis.equipMutagen(SymbioticMutagen.ARCANE_SYNAPSE);

        double rawAmp = symbiosis.getThreatAmplifier();
        double resonantAmp = ColonySymbioticResonance.resolveEffectiveThreatAmplifier(level, player, nexusPos);
        helper.assertTrue(
                rawAmp > 1.25D && Math.abs(resonantAmp - (1.0D + (rawAmp - 1.0D) * 0.5D)) < 0.001D,
                "Active Sovereign Colony must halve Symbiosis excess threat amplifier (raw=" + rawAmp + ", resonant="
                        + resonantAmp + ").");

        ColonySymbioticResonance.recordAcousticCaution(level, colony, level.getGameTime());
        double cautiousAmp = ColonySymbioticResonance.resolveEffectiveThreatAmplifier(level, player, nexusPos);
        helper.assertTrue(
                Math.abs(cautiousAmp - rawAmp) < 0.001D,
                "Acoustic Caution must suspend Colony Symbiotic Resonance immediately (got=" + cautiousAmp + ").");

        symbiosis.clearMutagens();
        ColonySymbioticResonance.clearLevel(level);
        colonyStore.resetAll();
        helper.succeed();
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "neoforge_wave4_neuro_epigenetic",
            timeoutTicks = 120)
    public static void neuroEpigeneticColonyAssimilationAndTacticalEchoImprint(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SovereignColonySavedData colonyStore = SovereignColonySavedData.get(level);
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        hive.resetAll();
        SovereignColonyData colony = setupResonantColonyArena(
                helper,
                level,
                colonyStore,
                "Missing SovereignNexusBlockEntity for neuro-epigenetic assimilation test.",
                "Sovereign colony must be active inside test bounds.");
        if (colony == null) {
            return;
        }
        BlockPos nexusPos = colony.getNexusPos();

        ChunkEpigeneticsData epigenetics = ChunkEpigeneticsData.get(level, nexusPos);
        // GameTest arenas can share a chunk, including its echo cooldown.
        epigenetics.reset();
        epigenetics.recordSporeActivity(40.0F, level.getGameTime());
        float sporeBefore = epigenetics.getSporeSaturation();
        int biomassBefore = colony.getBiomassStored();
        double moraleBefore = colony.getColonyMorale();
        colony.setColonyMorale(60.0D);
        moraleBefore = 60.0D;

        boolean assimilated =
                SovereignColonyDirector.stepEpigeneticAssimilation(level, colony, colonyStore, level.getGameTime());
        helper.assertTrue(assimilated, "Resonant active colony must assimilate saturated chunk spores.");
        helper.assertTrue(
                epigenetics.getSporeSaturation() < sporeBefore,
                "Epigenetic assimilation must drain chunk spore saturation.");
        helper.assertTrue(
                colony.getBiomassStored() > biomassBefore, "Epigenetic assimilation must grant colony biomass.");
        helper.assertTrue(colony.getColonyMorale() > moraleBefore, "Epigenetic assimilation must raise colony morale.");

        // Acoustic Caution must suspend assimilation
        ColonySymbioticResonance.recordAcousticCaution(level, colony, level.getGameTime());
        helper.assertTrue(
                !SovereignColonyDirector.stepEpigeneticAssimilation(level, colony, colonyStore, level.getGameTime()),
                "Acoustic Caution must suspend colony epigenetic assimilation.");

        // Prepare cauterized scar + player Counter-Adaptation Break to imprint Tactical Echo on colony
        ColonySymbioticResonance.clearLevel(level);
        SporelingEntity target = ModEntities.SPORELING.get().create(level);
        if (target == null) {
            helper.fail("Failed to create SporelingEntity for Tactical Echo imprint test.");
            return;
        }
        target.moveTo(nexusPos.getX() + 1.5D, nexusPos.getY() + 1.0D, nexusPos.getZ() + 0.5D, 0.0F, 0.0F);
        ChunkEpigeneticsData.get(level, target.blockPosition()).reset();
        ChunkEpigeneticsData.recordPurificationTrauma(level, target.blockPosition(), 95.0F);
        helper.assertTrue(
                ChunkEpigeneticsData.get(level, target.blockPosition()).isCauterizedScar(),
                "Chunk must enter cauterized_scar state after heavy trauma.");
        level.addFreshEntity(target);
        target.setTraitMask(1 << AdaptationTrait.FIRE_RESISTANT.ordinal());
        target.triggerAdaptationExposure(StimulusType.FIRE, AdaptationCounterWindow.EXPOSURE_WINDOW_TICKS);

        Player attacker = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        target.hurt(level.damageSources().playerAttack(attacker), 3.0F);
        helper.assertTrue(
                ColonySymbioticResonance.isTacticalEchoImprintActive(level, colony, level.getGameTime()),
                "Cauterization Echo triggered inside a colony must imprint Tactical Echo.");

        // Allied PurifierDrone hitting an Adaptation-Exposed host receives 1.25x bonus during Tactical Echo
        SporelingEntity exposedTarget = ModEntities.SPORELING.get().create(level);
        SporelingEntity controlTarget = ModEntities.SPORELING.get().create(level);
        PurifierDroneEntity drone = ModEntities.PURIFIER_DRONE.get().create(level);
        if (exposedTarget == null || controlTarget == null || drone == null) {
            helper.fail("Failed to create entities for Tactical Echo ally damage check.");
            return;
        }
        exposedTarget.moveTo(nexusPos.getX() + 2.5D, nexusPos.getY() + 1.0D, nexusPos.getZ() + 0.5D, 0.0F, 0.0F);
        controlTarget.moveTo(nexusPos.getX() + 3.5D, nexusPos.getY() + 1.0D, nexusPos.getZ() + 0.5D, 0.0F, 0.0F);
        drone.moveTo(nexusPos.getX() + 2.0D, nexusPos.getY() + 1.0D, nexusPos.getZ() + 0.5D, 0.0F, 0.0F);
        exposedTarget.triggerAdaptationExposure(StimulusType.PROJECTILE, AdaptationCounterWindow.EXPOSURE_WINDOW_TICKS);
        level.addFreshEntity(exposedTarget);
        level.addFreshEntity(controlTarget);
        level.addFreshEntity(drone);

        float exposedHpBefore = exposedTarget.getHealth();
        float controlHpBefore = controlTarget.getHealth();
        exposedTarget.hurt(level.damageSources().mobAttack(drone), 4.0F);
        controlTarget.hurt(level.damageSources().mobAttack(drone), 4.0F);
        float exposedLoss = exposedHpBefore - exposedTarget.getHealth();
        float controlLoss = controlHpBefore - controlTarget.getHealth();
        helper.assertTrue(
                exposedLoss > controlLoss + 0.5F,
                "Allied drone must deal Tactical Echo bonus damage vs Exposed targets (" + exposedLoss + " vs "
                        + controlLoss + ").");

        BlockPos targetCleanupPos = target.blockPosition();
        target.discard();
        exposedTarget.discard();
        controlTarget.discard();
        drone.discard();
        ChunkEpigeneticsData.consumePurificationTrauma(level, targetCleanupPos, 100.0F);
        hive.resetAll();
        ColonySymbioticResonance.clearLevel(level);
        colonyStore.resetAll();
        helper.succeed();
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "neoforge_wave4_signal_warfare",
            timeoutTicks = 120)
    public static void hyphalSignalWarfareDialectDisruptionDeceptionAndColonyHarvest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SovereignColonySavedData colonyStore = SovereignColonySavedData.get(level);
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        hive.resetAll();
        SovereignColonyData colony = setupResonantColonyArena(
                helper,
                level,
                colonyStore,
                "Missing SovereignNexusBlockEntity for signal warfare test.",
                "Sovereign colony must be active inside signal warfare test bounds.");
        if (colony == null) {
            return;
        }
        BlockPos nexusPos = colony.getNexusPos();

        net.minecraft.world.phys.AABB disruptionIsolationBox = new net.minecraft.world.phys.AABB(nexusPos)
                .inflate(ColonySymbioticResonance.DIALECT_HYPHAL_DISRUPTION_RADIUS + 4.0D);
        try {
            BlockPos rootAnchor = helper.absolutePos(new BlockPos(1, 1, 2));
            BlockPos tipAnchor = helper.absolutePos(new BlockPos(3, 1, 2));
            helper.setBlock(new BlockPos(1, 0, 2), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            helper.setBlock(new BlockPos(3, 0, 2), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());

            for (HyphalVeinEntity preexisting :
                    level.getEntitiesOfClass(HyphalVeinEntity.class, disruptionIsolationBox)) {
                preexisting.discard();
            }

            HyphalVeinEntity strand = new HyphalVeinEntity(level, rootAnchor, tipAnchor, 5, true, 0.85F);
            strand.injectWave(0, 0.80F);
            level.addFreshEntity(strand);
            ChunkPos nexusChunk = new ChunkPos(nexusPos);
            for (int i = 0; i < 6; i++) {
                hive.recordRouteStep(nexusChunk, nexusPos, true, false, false, false, level.getGameTime() + i);
            }
            double densityBeforeDialect = hive.getHyphalDensityAt(nexusPos);
            int nutrientBefore = strand.getNutrient();
            float ampBefore = strand.getWaveAmp();

            int dampened = HyphalSiegeDirector.disruptHyphalSignalsByDialect(level, colony, nexusPos);
            helper.assertTrue(
                    dampened == 1, "Dialect call must disrupt 1 nearby HyphalVein strand (got=" + dampened + ").");
            helper.assertTrue(
                    strand.getWaveAmp() < ampBefore && strand.getNutrient() < nutrientBefore,
                    "Dialect disruption must dampen wave amplitude and drain nutrient.");
            helper.assertTrue(
                    hive.getHyphalDensityAt(nexusPos) < densityBeforeDialect,
                    "Dialect disruption must reduce local hyphal density.");
            int dampenedRepeat = HyphalSiegeDirector.disruptHyphalSignalsByDialect(level, colony, nexusPos);
            helper.assertTrue(
                    dampenedRepeat == 0,
                    "Anti-cheese cooldown and strand immunity must block immediate repeat Dialect disruption.");

            BlockPos ambushOrigin = nexusPos.offset(48, 0, 0);
            ChunkPos ambushChunk = new ChunkPos(ambushOrigin);
            for (int i = 0; i < 8; i++) {
                hive.recordRouteStep(ambushChunk, ambushOrigin, true, false, false, false, level.getGameTime() + i);
            }
            double densityBeforeDeception = hive.getHyphalDensityAt(ambushOrigin);
            hive.startDeception(StimulusType.FIRE, level.getGameTime());
            long deceptionWindow = hive.getDeceptionUntilGameTime();
            Player player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            boolean ambushed = HyphalSiegeDirector.spawnRouteTacticalAmbush(level, hive, player, ambushOrigin);
            helper.assertTrue(!ambushed, "Active Pavlovian Deception must hijack and suppress route ambush.");
            helper.assertTrue(
                    hive.getHyphalDensityAt(ambushOrigin) < densityBeforeDeception,
                    "Deception ambush hijack must reduce chunk hyphal density.");

            // Immediate follow-up stays on hijack cooldown; after 2nd spaced hijack, saturation exposes deception
            long now = level.getGameTime();
            helper.assertTrue(
                    ColonySymbioticResonance.tryConsumeDeceptionAmbushHijack(level, deceptionWindow, now + 10L)
                            == ColonySymbioticResonance.DeceptionHijackOutcome.COOLDOWN,
                    "Immediate repeat ambush must hit Deception hijack cooldown.");
            helper.assertTrue(
                    ColonySymbioticResonance.tryConsumeDeceptionAmbushHijack(
                                    level,
                                    deceptionWindow,
                                    now + ColonySymbioticResonance.DECEPTION_HIJACK_COOLDOWN_TICKS + 5L)
                            == ColonySymbioticResonance.DeceptionHijackOutcome.SUPPRESSED,
                    "Second spaced ambush hijack within same window must still suppress.");
            HyphalSiegeDirector.spawnRouteTacticalAmbush(level, hive, player, ambushOrigin);
            helper.assertTrue(
                    !hive.isDeceptionActive(now),
                    "Exceeding max ambush hijacks per Deception window must saturate and expose Pavlovian Deception.");

            ChunkEpigeneticsData epigenetics = ChunkEpigeneticsData.get(level, rootAnchor);
            ChunkEpigeneticsData.recordSporeActivity(level, rootAnchor, 30.0F);
            ItemStack shears = new ItemStack(Items.SHEARS);

            strand.discard();

            int biomassBeforeFake = colony.getBiomassStored();
            HyphalVeinEntity fakeStrand = new HyphalVeinEntity(level, rootAnchor, tipAnchor, 5, true, 0.85F);
            level.addFreshEntity(fakeStrand);
            Player fakePlayer = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
            int severedFake = HyphalSiegeDirector.trySeverHyphalVein(level, rootAnchor, fakePlayer, shears);
            helper.assertTrue(
                    severedFake > 0 && colony.getBiomassStored() == biomassBeforeFake,
                    "FakePlayer must not farm colony biomass from severed hyphae.");
            for (HyphalVeinEntity leftover : level.getEntitiesOfClass(
                    HyphalVeinEntity.class, new net.minecraft.world.phys.AABB(rootAnchor).inflate(4.0D))) {
                leftover.discard();
            }

            HyphalVeinEntity unrootedStrand = new HyphalVeinEntity(level, rootAnchor, tipAnchor, 5, false, 0.85F);
            level.addFreshEntity(unrootedStrand);
            int severedUnrooted = HyphalSiegeDirector.trySeverHyphalVein(level, rootAnchor, player, shears);
            helper.assertTrue(
                    severedUnrooted > 0 && colony.getBiomassStored() == biomassBeforeFake,
                    "Unrooted or nutrient-empty strands must not grant colony harvest biomass.");
            for (HyphalVeinEntity leftover : level.getEntitiesOfClass(
                    HyphalVeinEntity.class, new net.minecraft.world.phys.AABB(rootAnchor).inflate(4.0D))) {
                leftover.discard();
            }

            float sporeBeforeHarvest = epigenetics.getSporeSaturation();
            int biomassBeforeHarvest = colony.getBiomassStored();
            HyphalVeinEntity harvestableStrand = new HyphalVeinEntity(level, rootAnchor, tipAnchor, 5, true, 0.85F);
            level.addFreshEntity(harvestableStrand);
            int severed1 = HyphalSiegeDirector.trySeverHyphalVein(level, rootAnchor, player, shears);
            helper.assertTrue(severed1 > 0, "Severing rooted live hyphal strand with shears must succeed.");
            helper.assertTrue(
                    colony.getBiomassStored()
                            == biomassBeforeHarvest + ColonySymbioticResonance.HYPHAL_HARVEST_BIOMASS_GAIN,
                    "Resonant colony severing must grant harvest biomass.");
            helper.assertTrue(
                    epigenetics.getSporeSaturation()
                            <= sporeBeforeHarvest - ColonySymbioticResonance.HYPHAL_HARVEST_SPORE_DRAIN + 0.01F,
                    "Resonant colony severing must drain chunk spore saturation.");

            // Immediate second sever inside cooldown must NOT grant infinite biomass (anti-cheese)
            HyphalVeinEntity strand2 = new HyphalVeinEntity(level, rootAnchor, tipAnchor, 5, true, 0.85F);
            level.addFreshEntity(strand2);
            int biomassAfterFirst = colony.getBiomassStored();
            int severed2 = HyphalSiegeDirector.trySeverHyphalVein(level, rootAnchor, player, shears);
            helper.assertTrue(severed2 > 0, "Second hyphal strand sever must still remove strand.");
            helper.assertTrue(
                    colony.getBiomassStored() == biomassAfterFirst,
                    "Anti-cheese harvest cooldown must block immediate repeat biomass harvesting.");

            strand.discard();
            fakeStrand.discard();
            unrootedStrand.discard();
            harvestableStrand.discard();
            strand2.discard();
            helper.succeed();
        } finally {
            for (HyphalVeinEntity leftover : level.getEntitiesOfClass(HyphalVeinEntity.class, disruptionIsolationBox)) {
                leftover.discard();
            }
            hive.resetAll();
            ColonySymbioticResonance.clearLevel(level);
            colonyStore.resetAll();
        }
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "neoforge_wave4_structure_assimilation")
    public static void functionalStructureAssimilationAndPurificationCauterizationWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(2, 2, 2));
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        var chunk = level.getChunkAt(origin);
        ChunkEpigeneticsData epigenetics = ChunkEpigeneticsData.get(level, origin);
        var snapshot = epigenetics.serializeNBT(level.registryAccess());
        try {
            hive.resetAll();
            epigenetics.reset();
            level.setBlockAndUpdate(
                    origin.east(1), net.minecraft.world.level.block.Blocks.HAY_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(
                    origin.east(2), net.minecraft.world.level.block.Blocks.COMPOSTER.defaultBlockState());
            level.setBlockAndUpdate(
                    origin,
                    com.alex.mycelialmind.registry.ModBlocks.MYCELIAL_NODE.get().defaultBlockState());

            var detected = com.alex.mycelialmind.world.StructureAssimilationDirector.detectArchetype(level, origin);
            helper.assertTrue(
                    detected == com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.VILLAGE,
                    "Signature village blocks must classify chunk as VILLAGE (got=" + detected + ").");

            if (level.getBlockEntity(origin)
                    instanceof com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity node) {
                var tracker = com.alex.mycelialmind.world.PurificationZoneTracker.get(level);
                for (int i = 0; i < 8; i++) {
                    com.alex.mycelialmind.world.StructureAssimilationDirector.tickHostileNodeAssimilation(
                            level, origin, node, tracker, 2);
                }
            }
            helper.assertTrue(
                    epigenetics.getAssimilationProgress()
                            >= com.alex.mycelialmind.hive.StructureAssimilationEngine.PARASITIZED_THRESHOLD,
                    "Hostile node assimilation ticks must push chunk to at least PARASITIZED.");

            int analogSignal = level.getBlockState(origin).getAnalogOutputSignal(level, origin);
            helper.assertTrue(
                    analogSignal > 0,
                    "Assimilated hostile node must emit positive comparator telemetry (got=" + analogSignal + ").");

            var cmdSrc = level.getServer().createCommandSourceStack().withPosition(origin.getCenter());
            try {
                int queryAssim =
                        level.getServer().getCommands().getDispatcher().execute("mycelial query assimilation", cmdSrc);
                int queryComp =
                        level.getServer().getCommands().getDispatcher().execute("mycelial query comparator", cmdSrc);
                helper.assertTrue(
                        queryAssim >= 40 && queryComp > 0,
                        "mycelial query must return exact integer metrics for /execute store result.");
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException ex) {
                helper.fail("Unexpected command syntax error: " + ex.getMessage());
            }

            float decayed = epigenetics.applyAssimilationPassiveDecay(level.getGameTime() + 1201L, false);
            helper.assertTrue(decayed > 0.0F, "Passive decay must drain assimilation when no hostile node holds it.");
            epigenetics.advanceStructureAssimilation(
                    com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.VILLAGE,
                    5.0F,
                    level.getGameTime() + 1202L);

            hive.recordStimulus(com.alex.mycelialmind.hive.StimulusType.MELEE, 80.0D, level.getGameTime());
            double threatBefore = hive.getThreatLevel();
            var outcome = com.alex.mycelialmind.world.StructureAssimilationDirector.tryPurifyAssimilatedChunk(
                    level, origin, null);
            helper.assertTrue(outcome.collapsed(), "Purification must collapse parasitized structure assimilation.");
            helper.assertTrue(
                    epigenetics.getAssimilationProgress() == 0.0F
                            && epigenetics.isAssimilationCauterized(level.getGameTime()),
                    "Purification must reset progress and apply cauterization immunity.");
            helper.assertTrue(
                    hive.getThreatLevel() < threatBefore, "Collapsing village assimilation must reduce hive threat.");

            helper.succeed();
        } finally {
            epigenetics.deserializeNBT(level.registryAccess(), snapshot);
            chunk.setUnsaved(true);
            hive.resetAll();
        }
    }
}
