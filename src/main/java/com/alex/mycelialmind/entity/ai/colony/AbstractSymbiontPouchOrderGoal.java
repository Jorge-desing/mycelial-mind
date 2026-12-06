package com.alex.mycelialmind.entity.ai.colony;

import com.alex.mycelialmind.colony.ColonyOrder;
import com.alex.mycelialmind.colony.SovereignColonyData;
import com.alex.mycelialmind.colony.SymbiontCaste;
import com.alex.mycelialmind.entity.ColonySymbiontEntity;
import java.util.Comparator;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Shared order-claiming, target-navigation, and pouch-depositing lifecycle for pouch-bearing caste goals.
 */
abstract class AbstractSymbiontPouchOrderGoal extends AbstractSymbiontCasteGoal {
    private final SymbiontCaste caste;

    @Nullable
    protected ColonyOrder activeOrder;

    protected int navTicks = 0;
    protected int workTimer = 0;
    protected boolean depositing = false;

    protected AbstractSymbiontPouchOrderGoal(ColonySymbiontEntity worker, SymbiontCaste caste, EnumSet<Flag> flags) {
        super(worker, caste, flags);
        this.caste = caste;
    }

    @Override
    public void stop() {
        releaseOrderReservationAndIdle(activeOrder != null);
        activeOrder = null;
        depositing = false;
    }

    @Override
    public void tick() {
        if (!(worker.level() instanceof ServerLevel level)) {
            return;
        }
        SovereignColonyData colony = worker.getColonyData(level);
        if (colony == null) {
            worker.setTaskState("no_colony");
            return;
        }

        if (worker.isPouchFull()) {
            depositing = true;
        }
        if (depositing) {
            tickDeposit(level, colony);
            return;
        }

        long now = level.getGameTime();
        ColonyOrder claimed = ColonyGoalSupport.ensureClaimedOrder(worker, colony, activeOrder, caste, now);
        if (claimed != activeOrder) {
            activeOrder = claimed;
            navTicks = 0;
            workTimer = 0;
        }

        if (activeOrder == null) {
            if (!worker.isPouchEmpty()) {
                depositing = true;
                return;
            }
            worker.setTaskState(idleTaskState());
            ColonyGoalSupport.orbitAnchorIfFar(worker, colony.getNexusPos(), idleOrbitDistSq(), 1.0D);
            return;
        }

        executeOrderTick(level, colony, activeOrder);
    }

    private void tickDeposit(ServerLevel level, SovereignColonyData colony) {
        worker.setTaskState("depositing");
        BlockPos chestPos = colony.getInputChests().stream()
                .min(Comparator.comparingDouble(p -> p.distSqr(worker.blockPosition())))
                .orElse(fallbackDepositPos(colony));
        if (chestPos == null) {
            depositing = false;
            return;
        }
        if (worker.blockPosition().distSqr(chestPos) > 6.5D) {
            navTicks++;
            if (navTicks % 15 == 1 || worker.getNavigation().isDone()) {
                worker.getNavigation().moveTo(chestPos.getX() + 0.5D, chestPos.getY(), chestPos.getZ() + 0.5D, 1.1D);
            }
            if (navTicks > 200) {
                depositing = false;
                navTicks = 0;
            }
            return;
        }
        worker.getNavigation().stop();
        onArrivedAtDeposit(level, colony, chestPos);
        depositing = false;
        navTicks = 0;
    }

    @Nullable
    protected BlockPos fallbackDepositPos(SovereignColonyData colony) {
        return null;
    }

    protected abstract String idleTaskState();

    protected abstract double idleOrbitDistSq();

    protected abstract void executeOrderTick(ServerLevel level, SovereignColonyData colony, ColonyOrder order);

    protected abstract void onArrivedAtDeposit(ServerLevel level, SovereignColonyData colony, BlockPos depositPos);
}
