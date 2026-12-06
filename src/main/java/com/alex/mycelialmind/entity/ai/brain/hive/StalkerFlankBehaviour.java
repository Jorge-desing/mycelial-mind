package com.alex.mycelialmind.entity.ai.brain.hive;

import com.alex.mycelialmind.entity.MycelialMob;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBehaviour;
import com.alex.mycelialmind.hive.HiveBlackboard;
import com.alex.mycelialmind.hive.HiveOrder;
import com.alex.mycelialmind.hive.HiveSwarmCoordinator;
import com.alex.mycelialmind.registry.ModMemoryTypes;
import com.mojang.datafixers.util.Pair;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;

/** Publishes a coordinated flank destination while the current hive order is valid. */
public final class StalkerFlankBehaviour extends HiveBehaviour<MycelialMob> {
    private UUID lastTarget;

    public StalkerFlankBehaviour() {
        noTimeout();
    }

    @Override
    protected List<Pair<MemoryModuleType<?>, MemoryStatus>> getMemoryRequirements() {
        return List.of(Pair.of(ModMemoryTypes.STALKER_FLANK_POS.get(), MemoryStatus.REGISTERED));
    }

    @Override
    protected boolean shouldKeepRunning(MycelialMob mob) {
        return true;
    }

    @Override
    protected void tick(ServerLevel level, MycelialMob mob, long gameTime) {
        LivingEntity target = mob.getTarget();
        if (mob.isDesynced()
                || target == null
                || !target.isAlive()
                || !mob.canAttack(target)
                || HiveBrainBridge.getHiveOrder(mob) != HiveOrder.FLANK_PERIMETER
                || HiveBlackboard.getOrder(level) != HiveOrder.FLANK_PERIMETER) {
            mob.getBrain().eraseMemory(ModMemoryTypes.STALKER_FLANK_POS.get());
            lastTarget = null;
            return;
        }
        if (!target.getUUID().equals(lastTarget) || (mob.tickCount + mob.getId()) % 10 == 0) {
            BlockPos destination = BlockPos.containing(HiveSwarmCoordinator.computeSwarmApproachPos(mob, target));
            mob.getBrain().setMemory(ModMemoryTypes.STALKER_FLANK_POS.get(), destination);
            lastTarget = target.getUUID();
        }
    }

    @Override
    protected void stop(ServerLevel level, MycelialMob mob, long gameTime) {
        mob.getBrain().eraseMemory(ModMemoryTypes.STALKER_FLANK_POS.get());
        lastTarget = null;
    }
}
