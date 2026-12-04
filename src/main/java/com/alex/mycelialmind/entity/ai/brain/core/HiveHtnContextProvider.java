package com.alex.mycelialmind.entity.ai.brain.core;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

/**
 * Adapter supplying live HTN world state, archetype ID, and root task selection
 * for any {@link HiveBrainOwner} entity powered by {@link HiveHtnPlanModule}.
 */
public interface HiveHtnContextProvider<E extends LivingEntity & HiveBrainOwner<E>> {
    String archetypeId(ServerLevel level, E entity, HiveBrain<E> brain);

    boolean shouldPlan(ServerLevel level, E entity, HiveBrain<E> brain, long gameTime);

    HiveHtnWorldState buildWorldState(ServerLevel level, E entity, HiveBrain<E> brain, long gameTime);

    String resolveRootTaskId(ServerLevel level, E entity, HiveBrain<E> brain, HiveHtnWorldState state);

    default void afterPlanUpdated(
            ServerLevel level,
            E entity,
            HiveBrain<E> brain,
            HiveHtnPlanner.HtnPlan plan,
            HiveHtnWorldState state,
            long gameTime) {
    }
}
