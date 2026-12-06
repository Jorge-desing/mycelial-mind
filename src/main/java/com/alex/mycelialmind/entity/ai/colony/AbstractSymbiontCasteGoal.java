package com.alex.mycelialmind.entity.ai.colony;

import com.alex.mycelialmind.colony.SymbiontCaste;
import com.alex.mycelialmind.entity.ColonySymbiontEntity;
import com.alex.mycelialmind.entity.ai.brain.core.HiveHtnGate;
import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;

/**
 * Shared base goal for Sovereign Colony symbiont caste behaviors.
 */
public abstract class AbstractSymbiontCasteGoal extends Goal {
    protected final ColonySymbiontEntity worker;
    private final SymbiontCaste requiredCaste;

    protected AbstractSymbiontCasteGoal(ColonySymbiontEntity worker, SymbiontCaste requiredCaste, EnumSet<Flag> flags) {
        this.worker = worker;
        this.requiredCaste = requiredCaste;
        this.setFlags(flags);
    }

    @Override
    public boolean canUse() {
        return worker.getCaste() == requiredCaste
                && !worker.isStandby()
                && !worker.isResting()
                && worker.level() instanceof ServerLevel serverLevel
                && isHtnAllowed(serverLevel);
    }

    protected boolean isHtnAllowed(ServerLevel level) {
        return HiveHtnGate.allows(worker, "WORK_ORDER", level.getGameTime());
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    protected final void releaseOrderReservationAndIdle(boolean hasActiveOrder) {
        ColonyGoalSupport.releaseOrderReservationAndReset(worker, hasActiveOrder);
    }

    @javax.annotation.Nullable
    protected final com.alex.mycelialmind.colony.SovereignColonyData resolveColony(ServerLevel level) {
        var colony = worker.getColonyData(level);
        if (colony == null) {
            worker.setTaskState("no_colony");
        }
        return colony;
    }
}
