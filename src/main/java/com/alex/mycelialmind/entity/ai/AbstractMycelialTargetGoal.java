package com.alex.mycelialmind.entity.ai;

import com.alex.mycelialmind.entity.MycelialMob;
import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

/** Shared base for movement goals that require a live combat target on a {@link MycelialMob}. */
abstract class AbstractMycelialTargetGoal extends Goal {
    protected final MycelialMob mob;
    protected final double speedModifier;

    protected AbstractMycelialTargetGoal(MycelialMob mob, double speedModifier) {
        this.mob = mob;
        this.speedModifier = speedModifier;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    protected final LivingEntity getAliveTarget() {
        LivingEntity target = mob.getTarget();
        return target != null && target.isAlive() ? target : null;
    }
}
