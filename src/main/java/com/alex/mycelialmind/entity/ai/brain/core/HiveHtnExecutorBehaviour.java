package com.alex.mycelialmind.entity.ai.brain.core;

import com.mojang.datafixers.util.Pair;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;

/**
 * Clean-room {@link HiveBehaviour} executor consuming {@link HiveHtnPlanner#HTN_QUEUE_KEY}
 * with 1:1 handler dispatch, runtime precondition revalidation, timeouts,
 * {@link HiveHtnTask.SyncKind#BARRIER} squad synchronization, partial suffix repair,
 * and automatic reinforcement/penalization of {@link HiveHtnMethodWeights} and
 * {@link HiveTacticalPlanner}.
 */
public final class HiveHtnExecutorBehaviour<E extends LivingEntity & HiveBrainOwner<E>> extends HiveBehaviour<E> {
    private static final int REVALIDATE_INTERVAL_TICKS = 5;

    private final Map<String, HiveBehaviour<? super E>> handlers = new LinkedHashMap<>();

    @Nullable
    private BiFunction<ServerLevel, E, HiveHtnWorldState> worldStateSupplier;

    @Nullable
    private String archetypeId = HiveHtnDomains.ID_DEFAULT_HOSTILE;

    @Nullable
    private OutcomeFeedback outcomeFeedback;

    @FunctionalInterface
    public interface OutcomeFeedback {
        void onPlanOutcome(ServerLevel level, String rootId, boolean success, long gameTime);
    }

    @Nullable
    private HiveBehaviour<? super E> activeHandler;

    @Nullable
    private HiveHtnTask.Primitive activePrimitive;

    private long activePrimitiveStartTick = 0L;
    private long nextRevalidateTick = 0L;
    private long repairCooldownUntilTick = 0L;

    public HiveHtnExecutorBehaviour() {
        noTimeout();
    }

    public HiveHtnExecutorBehaviour<E> registerHandler(String key, HiveBehaviour<? super E> handler) {
        if (key != null && !key.isBlank() && handler != null) {
            this.handlers.put(key, handler);
        }
        return this;
    }

    public HiveHtnExecutorBehaviour<E> withWorldStateSupplier(BiFunction<ServerLevel, E, HiveHtnWorldState> supplier) {
        this.worldStateSupplier = supplier;
        return this;
    }

    public HiveHtnExecutorBehaviour<E> withArchetypeId(String archetypeId) {
        this.archetypeId = archetypeId;
        return this;
    }

    public HiveHtnExecutorBehaviour<E> withOutcomeFeedback(@Nullable OutcomeFeedback outcomeFeedback) {
        this.outcomeFeedback = outcomeFeedback;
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
        this.activePrimitiveStartTick = gameTime;
        this.nextRevalidateTick = gameTime + REVALIDATE_INTERVAL_TICKS;
        advanceToNextRunnable(level, entity, gameTime);
    }

    @Override
    protected boolean shouldKeepRunning(E entity) {
        ArrayDeque<HiveHtnTask.Primitive> queue = getQueue(entity);
        return this.activeHandler != null || this.activePrimitive != null || (queue != null && !queue.isEmpty());
    }

    @Override
    protected void tick(ServerLevel level, E entity, long gameTime) {
        HiveBrain<E> brain = entity.getHiveBrain();
        HiveHtnPlanState planState = brain != null ? brain.getHtnPlanState() : null;

        if (this.activePrimitive == null) {
            advanceToNextRunnable(level, entity, gameTime);
            return;
        }

        // Barrier synchronization & Quorum Fracture detection
        if (this.activePrimitive.sync() == HiveHtnTask.SyncKind.BARRIER) {
            String barrierKey = this.activePrimitive.id();
            if (HiveSquadBlackboard.isBarrierBroken(level, entity.getUUID(), barrierKey, gameTime)) {
                handleFailureAndRepair(level, entity, brain, "BARRIER_BROKEN", gameTime);
                return;
            }
            HiveSquadBlackboard.arriveAtBarrier(level, entity.getUUID(), barrierKey, gameTime);
            boolean released = HiveSquadBlackboard.isBarrierReleased(
                    level, entity.getUUID(), barrierKey, this.activePrimitive.timeoutTicks(), gameTime);
            if (!released) {
                if (planState != null) {
                    planState.setStatus("BARRIER_WAIT");
                    planState.setActiveBarrierKey(barrierKey);
                }
                return;
            }
            if (planState != null) {
                planState.setActiveBarrierKey("");
                planState.setStatus("RUNNING");
            }
        }

        // Runtime precondition revalidation & early success check every 5 ticks
        if (this.worldStateSupplier != null && gameTime >= this.nextRevalidateTick) {
            this.nextRevalidateTick = gameTime + REVALIDATE_INTERVAL_TICKS;
            HiveHtnWorldState liveState = this.worldStateSupplier.apply(level, entity);
            if (liveState != null) {
                if (this.activePrimitive.successWhen().test(liveState)) {
                    completeActivePrimitive(level, entity, brain, gameTime, true);
                    advanceToNextRunnable(level, entity, gameTime);
                    return;
                }
                if (!this.activePrimitive.stillValid().test(liveState)) {
                    handleFailureAndRepair(level, entity, brain, "INVALID", gameTime);
                    return;
                }
            }
        }

        // Per-primitive timeout guard
        if ((gameTime - this.activePrimitiveStartTick) >= this.activePrimitive.timeoutTicks()) {
            handleFailureAndRepair(level, entity, brain, "TIMEOUT", gameTime);
            return;
        }

        // Step registered handler
        if (this.activeHandler != null) {
            this.activeHandler.tickOrStop(level, entity, gameTime);
            if (this.activeHandler.getStatus() == Behavior.Status.STOPPED) {
                completeActivePrimitive(level, entity, brain, gameTime, false);
                advanceToNextRunnable(level, entity, gameTime);
            }
        } else {
            advanceToNextRunnable(level, entity, gameTime);
        }
    }

    @Override
    protected void stop(ServerLevel level, E entity, long gameTime) {
        stopActiveHandler(level, entity, gameTime);
        this.activePrimitive = null;
    }

    @Override
    public float getUtility(ServerLevel level, E entity) {
        ArrayDeque<HiveHtnTask.Primitive> queue = getQueue(entity);
        return queue != null && !queue.isEmpty() ? 0.65F : 0.0F;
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

    private void stopActiveHandler(ServerLevel level, E entity, long gameTime) {
        if (this.activeHandler != null && this.activeHandler.getStatus() == Behavior.Status.RUNNING) {
            @SuppressWarnings("unchecked")
            HiveBehaviour<E> typed = (HiveBehaviour<E>) this.activeHandler;
            typed.doStop(level, entity, gameTime);
        }
        this.activeHandler = null;
    }

    private void completeActivePrimitive(
            ServerLevel level, E entity, @Nullable HiveBrain<E> brain, long gameTime, boolean stopHandler) {
        if (stopHandler) {
            stopActiveHandler(level, entity, gameTime);
        } else {
            this.activeHandler = null;
        }
        popCompletedPrimitive(entity);
        this.activePrimitive = null;
        if (brain == null) {
            return;
        }
        ArrayDeque<HiveHtnTask.Primitive> q = getQueue(entity);
        String rootId = brain.getHtnPlanState().getRootId();
        brain.getHtnPlanState().syncFromQueue(q, rootId, gameTime);
        if (q == null || q.isEmpty()) {
            reinforceMethods(brain, true);
            brain.getTacticalPlanner().recordHtnOutcome(true, brain.getSynapticWeights(), 0.50F);
            brain.getTrace().record(gameTime, HiveBrainTrace.EventKind.PLAN, "HTN_OK:" + rootId);
            brain.getHtnPlanState().setStatus("COMPLETE");
            if (this.outcomeFeedback != null) {
                this.outcomeFeedback.onPlanOutcome(level, rootId, true, gameTime);
            }
        } else {
            HiveHtnTask.Primitive nextHead = q.peekFirst();
            brain.getTacticalPlanner()
                    .adoptFromHtn(
                            rootId,
                            nextHead != null ? nextHead.behaviourKey() : null,
                            brain.getHtnPlanState().getScore(),
                            gameTime);
        }
    }

    private void handleFailureAndRepair(
            ServerLevel level, E entity, @Nullable HiveBrain<E> brain, String reason, long gameTime) {
        stopActiveHandler(level, entity, gameTime);
        HiveHtnTask.Primitive failedPrim = this.activePrimitive;
        popCompletedPrimitive(entity);
        this.activePrimitive = null;

        if (brain == null) {
            return;
        }
        reinforceMethods(brain, false);
        brain.getTacticalPlanner().recordHtnOutcome(false, brain.getSynapticWeights(), 0.35F);
        HiveHtnPlanState planState = brain.getHtnPlanState();
        planState.setStatus(reason);
        planState.setActiveBarrierKey("");
        brain.getTrace()
                .record(
                        gameTime,
                        HiveBrainTrace.EventKind.PLAN,
                        "HTN_" + reason + ":" + (failedPrim != null ? failedPrim.id() : "-"));
        if (this.outcomeFeedback != null) {
            this.outcomeFeedback.onPlanOutcome(level, planState.getRootId(), false, gameTime);
        }

        if (gameTime < this.repairCooldownUntilTick) {
            return;
        }
        this.repairCooldownUntilTick = gameTime + 10L;

        HiveHtnWorldState state = this.worldStateSupplier != null
                ? this.worldStateSupplier.apply(level, entity)
                : new HiveHtnWorldState();
        if (failedPrim != null && "BARRIER_BROKEN".equals(reason)) {
            state.set(HiveHtnWorldState.KEY_FRACTURED, true);
        }
        String arch = state.getString(
                HiveHtnWorldState.KEY_ARCHETYPE,
                this.archetypeId != null ? this.archetypeId : HiveHtnDomains.ID_DEFAULT_HOSTILE);
        HiveHtnTask.HiveHtnDomain domain = HiveHtnDomains.forArchetype(arch);
        HiveHtnScorer scorer = HiveHtnScorer.weighted(brain.getSynapticWeights(), brain.getHtnMethodWeights());
        HiveHtnPlanner.HtnPlan curPlan = new HiveHtnPlanner.HtnPlan(
                new ArrayDeque<>(), planState.getRootId(), planState.getMethodTrace(), planState.getScore(), 0);
        HiveHtnPlanner.HtnPlan repaired =
                HiveHtnPlanner.repair(curPlan, 0, domain, state, scorer, HiveHtnPlanner.MAX_EXPANSIONS);
        if (!repaired.primitives().isEmpty()) {
            ArrayDeque<HiveHtnTask.Primitive> nextQ = new ArrayDeque<>(repaired.primitives());
            brain.getBlackboard().set(HiveHtnPlanner.HTN_QUEUE_KEY, nextQ);
            brain.getBlackboard().set(HiveHtnPlanner.HTN_ROOT_TASK_KEY, repaired.rootId());
            planState.setFromPlan(repaired, gameTime, "REPAIRED:" + reason);
            planState.recordRepair();
            HiveHtnTask.Primitive head = nextQ.peekFirst();
            brain.getTacticalPlanner()
                    .adoptFromHtn(
                            repaired.rootId(), head != null ? head.behaviourKey() : null, repaired.score(), gameTime);
            advanceToNextRunnable(level, entity, gameTime);
        }
    }

    private static void reinforceMethods(HiveBrain<?> brain, boolean success) {
        String rootId = brain.getHtnPlanState().getRootId();
        HiveHtnMethodWeights weights = brain.getHtnMethodWeights();
        for (String method : brain.getHtnPlanState().getMethodTrace()) {
            String key = HiveHtnMethodWeights.key(rootId, method);
            if (success) {
                weights.reinforce(key, 0.16F);
            } else {
                weights.penalize(key, 0.20F);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void advanceToNextRunnable(ServerLevel level, E entity, long gameTime) {
        ArrayDeque<HiveHtnTask.Primitive> queue = getQueue(entity);
        if (queue == null) {
            return;
        }
        HiveBrain<E> brain = entity.getHiveBrain();
        while (!queue.isEmpty()) {
            HiveHtnTask.Primitive next = queue.peekFirst();
            if (next == null) {
                queue.pollFirst();
                continue;
            }
            if (next.sync() == HiveHtnTask.SyncKind.BARRIER) {
                if (HiveSquadBlackboard.isBarrierBroken(level, entity.getUUID(), next.id(), gameTime)) {
                    this.activePrimitive = next;
                    this.activePrimitiveStartTick = gameTime;
                    handleFailureAndRepair(level, entity, brain, "BARRIER_BROKEN", gameTime);
                    return;
                }
                HiveSquadBlackboard.arriveAtBarrier(level, entity.getUUID(), next.id(), gameTime);
                boolean released = HiveSquadBlackboard.isBarrierReleased(
                        level, entity.getUUID(), next.id(), next.timeoutTicks(), gameTime);
                if (!released) {
                    this.activePrimitive = next;
                    this.activeHandler = null;
                    this.activePrimitiveStartTick = gameTime;
                    this.nextRevalidateTick = gameTime + REVALIDATE_INTERVAL_TICKS;
                    if (brain != null) {
                        brain.getHtnPlanState().setStatus("BARRIER_WAIT");
                        brain.getHtnPlanState().setActiveBarrierKey(next.id());
                    }
                    return;
                }
            }

            HiveBehaviour<E> handler = (HiveBehaviour<E>) this.handlers.get(next.behaviourKey());
            if (handler != null && handler.tryStart(level, entity, gameTime)) {
                this.activePrimitive = next;
                this.activeHandler = handler;
                this.activePrimitiveStartTick = gameTime;
                this.nextRevalidateTick = gameTime + REVALIDATE_INTERVAL_TICKS;
                if (brain != null) {
                    brain.getHtnPlanState()
                            .syncFromQueue(queue, brain.getHtnPlanState().getRootId(), gameTime);
                    brain.getHtnPlanState().setStatus("RUNNING");
                    brain.getTacticalPlanner()
                            .adoptFromHtn(
                                    brain.getHtnPlanState().getRootId(),
                                    next.behaviourKey(),
                                    brain.getHtnPlanState().getScore(),
                                    gameTime);
                }
                return;
            }
            queue.pollFirst();
        }
    }
}
