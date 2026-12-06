package com.alex.mycelialmind.entity.ai.colony;

import com.alex.mycelialmind.colony.ColonyOrder;
import com.alex.mycelialmind.colony.ColonyOrderBoard;
import com.alex.mycelialmind.colony.SovereignColonyData;
import com.alex.mycelialmind.colony.SymbiontCaste;
import com.alex.mycelialmind.entity.ColonySymbiontEntity;
import com.alex.mycelialmind.registry.ModItems;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/**
 * Shared colony worker goal cleanup and order-navigation utilities.
 */
final class ColonyGoalSupport {
    private ColonyGoalSupport() {}

    static void releaseOrderReservationAndReset(ColonySymbiontEntity worker, boolean hasActiveOrder) {
        if (hasActiveOrder && worker.level() instanceof ServerLevel level) {
            SovereignColonyData colony = worker.getColonyData(level);
            if (colony != null) {
                colony.getOrderBoard().releaseWorkerReservations(worker.getUUID());
            }
        }
        worker.setTaskState("idle");
    }

    @Nullable
    static ColonyOrder ensureClaimedOrder(
            ColonySymbiontEntity worker,
            SovereignColonyData colony,
            @Nullable ColonyOrder activeOrder,
            SymbiontCaste caste,
            long now) {
        if (activeOrder != null && activeOrder.isReservedBy(worker.getUUID(), now)) {
            return activeOrder;
        }
        return colony.getOrderBoard()
                .claimBestOrder(
                        worker.getUUID(), caste, worker.blockPosition(), now, ColonyOrderBoard.DEFAULT_LEASE_TICKS);
    }

    static int stepNavigationToTarget(
            ColonySymbiontEntity worker, SovereignColonyData colony, BlockPos target, double maxDistSq, int navTicks) {
        if (worker.blockPosition().distSqr(target) <= maxDistSq) {
            return -1;
        }
        int nextTicks = navTicks + 1;
        if (nextTicks % 15 == 1 || worker.getNavigation().isDone()) {
            worker.getNavigation().moveTo(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D, 1.05D);
        }
        if (nextTicks > 200) {
            colony.getOrderBoard().releaseWorkerReservations(worker.getUUID());
            return -2;
        }
        return nextTicks;
    }

    static void orbitAnchorIfFar(ColonySymbiontEntity worker, BlockPos anchor, double distSqThreshold, double speed) {
        if (worker.blockPosition().distSqr(anchor) > distSqThreshold
                && worker.getNavigation().isDone()) {
            worker.getNavigation().moveTo(anchor.getX() + 0.5D, anchor.getY(), anchor.getZ() + 0.5D, speed);
        }
    }

    static boolean depositBiomassFromPouch(ColonySymbiontEntity worker, SovereignColonyData colony) {
        boolean moved = false;
        for (int i = 0; i < worker.getPouch().getSlots(); i++) {
            ItemStack st = worker.getPouch().getStackInSlot(i);
            if (!st.isEmpty() && st.is(ModItems.MYCELIAL_BIOMASS.get())) {
                int accepted = colony.addBiomass(st.getCount());
                if (accepted > 0) {
                    st.shrink(accepted);
                    worker.getPouch().setStackInSlot(i, st);
                    moved = true;
                }
            }
        }
        return moved;
    }
}
