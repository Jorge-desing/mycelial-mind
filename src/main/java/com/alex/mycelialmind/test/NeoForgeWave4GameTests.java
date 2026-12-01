package com.alex.mycelialmind.test;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.block.entity.MonumentFocusBlockEntity;
import com.alex.mycelialmind.block.entity.PurificationTurretBlockEntity;
import com.alex.mycelialmind.hive.EvolutionRank;
import com.alex.mycelialmind.item.ChitinArmorItem;
import com.alex.mycelialmind.recipe.DataMapEntryIngredient;
import com.alex.mycelialmind.recipe.MycelialConfigCondition;
import com.alex.mycelialmind.registry.ModAttributes;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModItems;
import com.alex.mycelialmind.world.ChunkEpigeneticsData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Isolated NeoForge GameTests for Wave 4 pillars:
 * LevelChunk epigenetic memory, Forge Energy station capabilities, custom ICustomIngredient/ICondition recipes,
 * ItemAttributeModifierEvent scaling, and AnvilUpdateEvent armor progression.
 */
@GameTestHolder(MycelialMind.MODID)
@PrefixGameTestTemplate(false)
public final class NeoForgeWave4GameTests {
    private NeoForgeWave4GameTests() {
    }

    @GameTest(template = "empty", batch = "neoforge_wave4_integration:0", timeoutTicks = 120)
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
}
