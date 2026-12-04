package com.alex.mycelialmind.entity.ai.brain.core;

import com.mojang.datafixers.util.Pair;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Clean-room {@link HiveBehaviour} executor that consumes a queued HTN primitive plan stored
 * in {@link HiveBrainBlackboard} ({@link HiveHtnPlanner#HTN_QUEUE_KEY}) and delegates each
 * primitive 1:1 to a registered child {@link HiveBehaviour} handler without replanning per tick.
 */
public final class HiveHtnExecutorBehaviour<E extends LivingEntity & HiveBrainOwner<E>> extends HiveBehaviour<E> {
    private final Map<String, HiveBehaviour<? super E>> handlers = new LinkedHashMap<>();
    @Nullable
    private HiveBehaviour<? super E> activeHandler;
    @Nullable
    private HiveHtnTask.Primitive activePrimitive;

    public HiveHtnExecutorBehaviour<E> registerHandler(String key, HiveBehaviour<? super E> handler) {
        if (key != null && !key.isBlank() && handler != null) {
            this.handlers.put(key, handler);
        }
        return this;
    }

    @Override
    protected List<Pair<MemoryModuleType<?>, MemoryStatus>> getMemoryRequirements() {
        return List.of();
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, E entity) {
        ArrayDeque<HiveHtnTask.Primitive> queue = getQueue(entity);
        return queue != null && !queue.isEmpty();
    }

    @Override
    protected void start(ServerLevel level, E entity, long gameTime) {
        this.activeHandler = null;
        this.activePrimitive = null;
        advanceToNextRunnable(level, entity, gameTime);
    }

    @Override
    protected boolean shouldKeepRunning(E entity) {
        ArrayDeque<HiveHtnTask.Primitive> queue = getQueue(entity);
        return this.activeHandler != null || (queue != null && !queue.isEmpty());
    }

    @Override
    protected void tick(ServerLevel level, E entity, long gameTime) {
        if (this.activeHandler != null) {
            this.activeHandler.tickOrStop(level, entity, gameTime);
            if (this.activeHandler.getStatus() == Behavior.Status.STOPPED) {
                popCompletedPrimitive(entity);
                this.activeHandler = null;
                this.activePrimitive = null;
            }
        }
        if (this.activeHandler == null) {
            advanceToNextRunnable(level, entity, gameTime);
        }
    }

    @Override
    protected void stop(ServerLevel level, E entity, long gameTime) {
        if (this.activeHandler != null && this.activeHandler.getStatus() == Behavior.Status.RUNNING) {
            @SuppressWarnings("unchecked")
            HiveBehaviour<E> typed = (HiveBehaviour<E>) this.activeHandler;
            typed.doStop(level, entity, gameTime);
        }
        this.activeHandler = null;
        this.activePrimitive = null;
    }

    @Override
    public float getUtility(ServerLevel level, E entity) {
        ArrayDeque<HiveHtnTask.Primitive> queue = getQueue(entity);
        return (queue != null && !queue.isEmpty()) ? 0.65F : 0.0F;
    }

    @Nullable
    private ArrayDeque<HiveHtnTask.Primitive> getQueue(E entity) {
        HiveBrain<E> brain = entity.getHiveBrain();
        return brain != null ? brain.getBlackboard().get(HiveHtnPlanner.HTN_QUEUE_KEY) : null;
    }

    private void popCompletedPrimitive(E entity) {
        ArrayDeque<HiveHtnTask.Primitive> queue = getQueue(entity);
        if (queue != null && this.activePrimitive != null && queue.peekFirst() == this.activePrimitive) {
            queue.pollFirst();
        }
    }

    @SuppressWarnings("unchecked")
    private void advanceToNextRunnable(ServerLevel level, E entity, long gameTime) {
        ArrayDeque<HiveHtnTask.Primitive> queue = getQueue(entity);
        if (queue == null) {
            return;
        }
        while (!queue.isEmpty()) {
            HiveHtnTask.Primitive next = queue.peekFirst();
            if (next == null) {
                queue.pollFirst();
                continue;
            }
            HiveBehaviour<E> handler = (HiveBehaviour<E>) this.handlers.get(next.behaviourKey());
            if (handler != null && handler.tryStart(level, entity, gameTime)) {
                this.activePrimitive = next;
                this.activeHandler = handler;
                return;
            }
            queue.pollFirst();
        }
    }
}
