package com.alex.mycelialmind.entity.ai.colony;

import com.alex.mycelialmind.block.BioluminescentMycelialCapBlock;
import com.alex.mycelialmind.block.MycelialTendrilsBlock;
import com.alex.mycelialmind.block.ReclaimedBloomBlock;
import com.alex.mycelialmind.colony.ColonyOrder;
import com.alex.mycelialmind.colony.SovereignColonyData;
import com.alex.mycelialmind.colony.SovereignColonyEngine;
import com.alex.mycelialmind.colony.SovereignTrait;
import com.alex.mycelialmind.colony.SymbiontCaste;
import com.alex.mycelialmind.entity.ColonySymbiontEntity;
import com.alex.mycelialmind.registry.ModItems;
import com.alex.mycelialmind.registry.ModParticles;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Harvester caste goal: claims HARVEST orders from ColonyOrderBoard, harvests mature
 * vanilla crops or bioluminescent mycelial flora, replants crops, collects drops, and
 * deposits yields into marked INPUT chests or Nexus biomass buffer.
 */
public class SymbiontHarvesterGoal extends AbstractSymbiontPouchOrderGoal {
    public SymbiontHarvesterGoal(ColonySymbiontEntity worker) {
        super(worker, SymbiontCaste.HARVESTER, EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    protected String idleTaskState() {
        return "patrol_fields";
    }

    @Override
    protected double idleOrbitDistSq() {
        return 49.0D;
    }

    @Override
    protected BlockPos fallbackDepositPos(SovereignColonyData colony) {
        return colony.getNexusPos();
    }

    @Override
    protected void executeOrderTick(ServerLevel level, SovereignColonyData colony, ColonyOrder order) {
        BlockPos target = order.getTargetPos();
        if (!isHarvestable(level.getBlockState(target))) {
            colony.getOrderBoard().completeOrder(order.getOrderId(), worker.getUUID());
            activeOrder = null;
            return;
        }

        worker.setTaskState("harvesting");
        int navState = ColonyGoalSupport.stepNavigationToTarget(worker, colony, target, 5.0D, navTicks);
        if (navState >= 0) {
            navTicks = navState;
            return;
        }
        if (navState == -2) {
            activeOrder = null;
            return;
        }

        worker.getNavigation().stop();
        worker.getLookControl().setLookAt(target.getX() + 0.5D, target.getY() + 0.4D, target.getZ() + 0.5D);
        int interval = SovereignColonyEngine.computeWorkIntervalTicks(
                24,
                worker.getRank(),
                worker.getTemperament(),
                colony.getColonyMorale(),
                colony.hasTrait(SovereignTrait.SYMBIOTIC_HARVEST));
        workTimer++;
        if (workTimer < interval) {
            return;
        }

        executeHarvest(level, colony, target);
        colony.getOrderBoard().completeOrder(order.getOrderId(), worker.getUUID());
        activeOrder = null;
        workTimer = 0;
        if (!worker.isPouchEmpty()) {
            depositing = true;
        }
    }

    @Override
    protected void onArrivedAtDeposit(ServerLevel level, SovereignColonyData colony, BlockPos chestPos) {
        if (!chestPos.equals(colony.getNexusPos())) {
            worker.depositPouchToContainer(level, chestPos);
        } else {
            ColonyGoalSupport.depositBiomassFromPouch(worker, colony);
        }
    }

    private void harvestMatureBiomass(
            ServerLevel level, BlockPos target, BlockState state, BooleanProperty matureProp, boolean bonusTrait) {
        level.setBlockAndUpdate(target, state.setValue(matureProp, false));
        int yield = bonusTrait ? 2 : 1;
        ItemStack rem = worker.insertIntoPouch(new ItemStack(ModItems.MYCELIAL_BIOMASS.get(), yield));
        if (!rem.isEmpty()) {
            Block.popResource(level, target, rem);
        }
    }

    private void executeHarvest(ServerLevel level, SovereignColonyData colony, BlockPos target) {
        BlockState state = level.getBlockState(target);
        boolean bonusTrait = colony.hasTrait(SovereignTrait.SYMBIOTIC_HARVEST);
        if (state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state)) {
            List<ItemStack> drops = Block.getDrops(state, level, target, null, worker, ItemStack.EMPTY);
            for (ItemStack drop : drops) {
                if (drop.isEmpty()) continue;
                ItemStack rem = worker.insertIntoPouch(drop.copy());
                if (!rem.isEmpty()) {
                    Block.popResource(level, target, rem);
                }
            }
            if (bonusTrait) {
                worker.insertIntoPouch(new ItemStack(Items.WHEAT, 1));
            }
            level.setBlockAndUpdate(target, crop.getStateForAge(0));
        } else if (state.getBlock() instanceof BioluminescentMycelialCapBlock
                && state.getValue(BioluminescentMycelialCapBlock.MATURE)) {
            harvestMatureBiomass(level, target, state, BioluminescentMycelialCapBlock.MATURE, bonusTrait);
        } else if (state.getBlock() instanceof MycelialTendrilsBlock && state.getValue(MycelialTendrilsBlock.MATURE)) {
            harvestMatureBiomass(level, target, state, MycelialTendrilsBlock.MATURE, bonusTrait);
        } else if (state.getBlock() instanceof ReclaimedBloomBlock && state.getValue(ReclaimedBloomBlock.MATURE)) {
            int palette = state.getValue(ReclaimedBloomBlock.PALETTE);
            level.setBlockAndUpdate(target, state.setValue(ReclaimedBloomBlock.MATURE, false));
            level.updateNeighbourForOutputSignal(target, state.getBlock());
            level.scheduleTick(target, state.getBlock(), 1200);
            ItemStack drop = ReclaimedBloomBlock.itemForPalette(palette);
            drop.setCount(bonusTrait ? 2 : 1);
            ItemStack rem = worker.insertIntoPouch(drop);
            if (!rem.isEmpty()) {
                Block.popResource(level, target, rem);
            }
        }
        worker.pickupNearbyDrops(level, 2.5D);
        level.sendParticles(
                ModParticles.BIO_LUME.get(),
                target.getX() + 0.5,
                target.getY() + 0.5,
                target.getZ() + 0.5,
                6,
                0.25,
                0.25,
                0.25,
                0.02);
        worker.recordWorkCompleted(level, ColonyOrder.OrderType.HARVEST, 8);
    }

    public static boolean isHarvestable(BlockState state) {
        if (state.getBlock() instanceof CropBlock crop) {
            return crop.isMaxAge(state);
        }
        if (state.getBlock() instanceof BioluminescentMycelialCapBlock) {
            return state.getValue(BioluminescentMycelialCapBlock.MATURE);
        }
        if (state.getBlock() instanceof MycelialTendrilsBlock) {
            return state.getValue(MycelialTendrilsBlock.MATURE);
        }
        if (state.getBlock() instanceof ReclaimedBloomBlock) {
            return state.getValue(ReclaimedBloomBlock.MATURE);
        }
        return false;
    }
}
