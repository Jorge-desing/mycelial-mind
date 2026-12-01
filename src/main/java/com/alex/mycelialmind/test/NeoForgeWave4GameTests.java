package com.alex.mycelialmind.test;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.block.entity.MonumentFocusBlockEntity;
import com.alex.mycelialmind.block.entity.PurificationTurretBlockEntity;
import com.alex.mycelialmind.entity.SporelingEntity;
import com.alex.mycelialmind.hive.AdaptationCounterWindow;
import com.alex.mycelialmind.hive.AdaptationTrait;
import com.alex.mycelialmind.hive.EvolutionRank;
import com.alex.mycelialmind.hive.HiveMindSavedData;
import com.alex.mycelialmind.hive.StimulusType;
import com.alex.mycelialmind.item.ChitinArmorItem;
import com.alex.mycelialmind.recipe.DataMapEntryIngredient;
import com.alex.mycelialmind.recipe.MycelialConfigCondition;
import com.alex.mycelialmind.registry.ModAttributes;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModEntities;
import com.alex.mycelialmind.registry.ModItems;
import com.alex.mycelialmind.world.ChunkEpigeneticsData;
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
    private NeoForgeWave4GameTests() {
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "neoforge_wave4_integration", timeoutTicks = 120)
    public static void chunkEpigeneticsFeCapabilitiesCustomRecipesAndArmorEventsWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(2, 1, 2));

        // 1. Chunk Epigenetic Memory (LevelChunk AttachmentType)
        ChunkEpigeneticsData epigenetics = ChunkEpigeneticsData.get(level, origin);
        float beforeTrauma = epigenetics.getPurificationTrauma();
        ChunkEpigeneticsData.recordSporeActivity(level, origin, 50.0F);
        helper.assertTrue(epigenetics.getSporeSaturation() >= 50.0F && epigenetics.computeSpreadMultiplier() > 1.2D,
                "Chunk spore saturation must accelerate local mycelial spread multiplier.");
        ChunkEpigeneticsData.recordPurificationTrauma(level, origin, 85.0F);
        helper.assertTrue(epigenetics.getPurificationTrauma() > beforeTrauma && epigenetics.computeSpreadMultiplier() < 0.70D,
                "Purification trauma must scar the chunk and dampen re-colonization speed.");

        // 2. Capabilities.EnergyStorage.BLOCK (Pylon + Turret conservative FE conversion)
        BlockPos pylonRel = new BlockPos(1, 1, 1);
        helper.setBlock(pylonRel, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
        BlockPos pylonPos = helper.absolutePos(pylonRel);
        if (level.getBlockEntity(pylonPos) instanceof MonumentFocusBlockEntity focus) {
            focus.setPurificationCharge(10);
            IEnergyStorage pylonEnergy = level.getCapability(Capabilities.EnergyStorage.BLOCK, pylonPos, Direction.NORTH);
            helper.assertTrue(pylonEnergy != null && pylonEnergy.canReceive() && !pylonEnergy.canExtract(),
                    "Purification Pylon must expose input-only Capabilities.EnergyStorage.BLOCK.");
            int accepted = pylonEnergy.receiveEnergy(2000, false);
            helper.assertTrue(accepted == 2000 && focus.getPurificationCharge() == 11 && focus.getFeBuffer() == 0,
                    "2000 FE must synthesize +1 purification charge cleanly.");
        } else {
            helper.fail("Missing MonumentFocusBlockEntity for FE capability test");
        }

        BlockPos turretRel = new BlockPos(3, 1, 1);
        helper.setBlock(turretRel, ModBlocks.PURIFICATION_TURRET.get().defaultBlockState());
        BlockPos turretPos = helper.absolutePos(turretRel);
        if (level.getBlockEntity(turretPos) instanceof PurificationTurretBlockEntity turret) {
            turret.setAmmo(5);
            IEnergyStorage turretEnergy = level.getCapability(Capabilities.EnergyStorage.BLOCK, turretPos, Direction.SOUTH);
            helper.assertTrue(turretEnergy != null && turretEnergy.canReceive() && !turretEnergy.canExtract(),
                    "Purification Turret must expose input-only Capabilities.EnergyStorage.BLOCK.");
            int accepted = turretEnergy.receiveEnergy(4000, false);
            helper.assertTrue(accepted == 4000 && turret.getAmmo() == 6,
                    "4000 FE must synthesize +1 turret ammo while unjammed.");
            turret.applyCorrosiveJam(100);
            helper.assertTrue(turretEnergy.receiveEnergy(4000, false) == 0 && !turretEnergy.canReceive(),
                    "Jammed Purification Turret must refuse FE energy until cleaned.");
        } else {
            helper.fail("Missing PurificationTurretBlockEntity for FE capability test");
        }

        // 3. Custom ICustomIngredient + ICondition + DataGen recipe loaded in RecipeManager
        DataMapEntryIngredient fuelIngredient = new DataMapEntryIngredient(DataMapEntryIngredient.MAP_PYLON_FUEL, 20);
        helper.assertTrue(fuelIngredient.test(new ItemStack(Items.AMETHYST_SHARD))
                        && fuelIngredient.getItems().anyMatch(s -> s.is(Items.AMETHYST_SHARD)),
                "DataMapEntryIngredient must match high-value pylon_fuel entries and enumerate stacks.");
        helper.assertTrue(new MycelialConfigCondition("fe_integration").test(ICondition.IContext.EMPTY),
                "MycelialConfigCondition('fe_integration') must evaluate true by default.");
        ResourceLocation customRecipeId = ResourceLocation.fromNamespaceAndPath(
                MycelialMind.MODID, "concentrated_antidote_from_pylon_fuel");
        helper.assertTrue(level.getRecipeManager().byKey(customRecipeId).isPresent(),
                "Generated recipe using DataMapEntryIngredient + MycelialConfigCondition must load in RecipeManager.");

        // 4. AnvilUpdateEvent + ItemAttributeModifierEvent dynamic Chitin Armor progression
        ItemStack baseHelm = new ItemStack(ModItems.CHITIN_HELMET.get());
        AnvilUpdateEvent evolveEvent = new AnvilUpdateEvent(
                baseHelm,
                new ItemStack(ModItems.SYNAPTIC_CORE.get()),
                null,
                1L,
                helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL)
        );
        NeoForge.EVENT_BUS.post(evolveEvent);
        ItemStack mutatedHelm = evolveEvent.getOutput();
        helper.assertTrue(!mutatedHelm.isEmpty()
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
        helper.assertTrue(mutatedInfectionRes >= 0.249D,
                "ItemAttributeModifierEvent must stack +0.05 dynamic infection resistance onto MUTATED Chitin armor (found "
                        + mutatedInfectionRes + ").");

        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "neoforge_wave4_integration", timeoutTicks = 120)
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

        // 1. Fire damage is negated by FIRE_RESISTANT and opens a 60-tick Counter-Adaptation Window
        mob.hurt(level.damageSources().inFire(), 4.0F);
        helper.assertTrue(mob.isAdaptationExposed() && mob.getExposedStimulus() == StimulusType.FIRE,
                "Mitigated fire strike must open a Synaptic Counter-Adaptation Window for FIRE.");

        // 2. Follow-up MELEE strike triggers Counter-Adaptation Break (+35% dmg, desync, -2.5 FIRE bleed)
        Player attacker = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        float hpBefore = mob.getHealth();
        mob.hurt(level.damageSources().playerAttack(attacker), 4.0F);
        float dealt = hpBefore - mob.getHealth();
        helper.assertTrue(dealt >= 5.3F,
                "Counter-Adaptation Break must amplify follow-up off-type damage by 1.35x (dealt=" + dealt + ").");
        helper.assertTrue(!mob.isAdaptationExposed(),
                "Counter-Adaptation Break must consume the exposure window.");
        helper.assertTrue(mob.getDesyncTicks() >= AdaptationCounterWindow.COUNTER_BREAK_DESYNC_TICKS - 2,
                "Counter-Adaptation Break must desync the exposed mob.");
        helper.assertTrue(hive.getStimulusScore(StimulusType.FIRE) <= scoreBefore - AdaptationCounterWindow.COUNTER_BREAK_STIMULUS_BLEED + 0.01D,
                "Counter-Adaptation Break must bleed the exposed stimulus in HiveMindSavedData.");

        mob.discard();
        hive.resetAll();
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "neoforge_wave4_integration", timeoutTicks = 120)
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
        epigenetics.recordSporeActivity(80.0F, level.getGameTime());
        int baselineInterval = turret.getFireInterval(level);

        // Cauterize chunk beyond scar threshold (purificationTrauma >= 50, sporeSaturation < 35)
        ChunkEpigeneticsData.recordPurificationTrauma(level, turretPos, 90.0F);
        helper.assertTrue(epigenetics.isCauterizedScar(),
                "Heavy purification trauma must cauterize the chunk.");
        int scarInterval = turret.getFireInterval(level);
        helper.assertTrue(scarInterval < baselineInterval && scarInterval >= 8,
                "Cauterized epigenetic scar must accelerate Purification Turret cadence ("
                        + baselineInterval + " -> " + scarInterval + ").");

        helper.succeed();
    }
}
