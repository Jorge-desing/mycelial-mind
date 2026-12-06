package com.alex.mycelialmind.entity.ai.brain.core;

import java.util.ArrayDeque;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

/**
 * Reusable {@link HiveBrainModule} unifying HTN 2.0 planning across hostiles,
 * {@code ColonySymbiontEntity}, and {@code MycelialChimeraEntity} with {@code % 10}
 * time-slicing, {@link HiveHtnBudget} TPS cap, {@link HiveHtnPlanCache}, and NBT restoration.
 */
public final class HiveHtnPlanModule<E extends LivingEntity & HiveBrainOwner<E>> implements HiveBrainModule<E> {
    public static final String MODULE_ID = "cortex_htn_planner";

    private static final HiveHtnPlanCache SHARED_CACHE = new HiveHtnPlanCache();

    private final HiveHtnContextProvider<E> contextProvider;
    private boolean initializedFirstPlan = false;
    private boolean forceReplan = false;
    private long lastPlanTick = Long.MIN_VALUE;

    public HiveHtnPlanModule(HiveHtnContextProvider<E> contextProvider) {
        this.contextProvider = Objects.requireNonNull(contextProvider, "contextProvider");
    }

    public static HiveHtnPlanCache getSharedCache() {
        return SHARED_CACHE;
    }

    public static void invalidate(@Nullable HiveBrain<?> brain) {
        if (brain == null) {
            return;
        }
        brain.getBlackboard().remove(HiveHtnPlanner.HTN_QUEUE_KEY);
        brain.getBlackboard().remove(HiveHtnPlanner.HTN_ROOT_TASK_KEY);
        brain.getHtnPlanState().clear("INVALIDATED");
        HiveBrainModule<?> mod = brain.getModule(MODULE_ID);
        if (mod instanceof HiveHtnPlanModule<?> htnMod) {
            htnMod.forceReplan = true;
        }
    }

    @Override
    public String id() {
        return MODULE_ID;
    }

    @Override
    public void tick(ServerLevel level, E entity, HiveBrain<E> brain, long gameTime) {
        String archetype = this.contextProvider.archetypeId(level, entity, brain);
        HiveHtnTask.HiveHtnDomain domain = HiveHtnDomains.forArchetype(archetype);

        // Restore persisted NBT plan queue cleanly on first live tick
        HiveHtnPlanState planState = brain.getHtnPlanState();
        if (planState.needsQueueRebuildFromNbt()) {
            ArrayDeque<HiveHtnTask.Primitive> rebuilt = planState.resolveAgainstDomain(domain);
            if (!rebuilt.isEmpty()) {
                brain.getBlackboard().set(HiveHtnPlanner.HTN_QUEUE_KEY, rebuilt);
                brain.getBlackboard().set(HiveHtnPlanner.HTN_ROOT_TASK_KEY, planState.getRootId());
                brain.getTacticalPlanner()
                        .adoptFromHtn(
                                planState.getRootId(),
                                planState.getActivePrimitiveKey(),
                                planState.getScore(),
                                gameTime);
                this.initializedFirstPlan = true;
            }
        }

        if (!this.contextProvider.shouldPlan(level, entity, brain, gameTime)) {
            if (!planState.getPrimitiveIds().isEmpty()) {
                invalidate(brain);
            }
            return;
        }

        boolean shouldSlice = ((Math.abs(entity.getId()) + gameTime) % 10L) == 0L;
        if (this.initializedFirstPlan && !this.forceReplan && (!shouldSlice || gameTime == this.lastPlanTick)) {
            return;
        }

        HiveHtnWorldState state = this.contextProvider.buildWorldState(level, entity, brain, gameTime);
        state.set(HiveHtnWorldState.KEY_ARCHETYPE, archetype);
        String rootId = this.contextProvider.resolveRootTaskId(level, entity, brain, state);
        String prevRoot = brain.getBlackboard().get(HiveHtnPlanner.HTN_ROOT_TASK_KEY);
        ArrayDeque<HiveHtnTask.Primitive> existingQueue = brain.getBlackboard().get(HiveHtnPlanner.HTN_QUEUE_KEY);

        boolean needsPlan =
                this.forceReplan || existingQueue == null || existingQueue.isEmpty() || !rootId.equals(prevRoot);

        if (!needsPlan) {
            this.initializedFirstPlan = true;
            this.lastPlanTick = gameTime;
            planState.syncFromQueue(existingQueue, rootId, gameTime);
            return;
        }

        HiveHtnPlanCache.Signature sig = HiveHtnPlanCache.Signature.fromState(archetype, rootId, state);
        HiveHtnPlanner.HtnPlan chosen = SHARED_CACHE.get(sig);
        if (chosen == null) {
            if (!HiveHtnBudget.tryAcquire(level, gameTime)) {
                return;
            }
            HiveHtnScorer scorer = HiveHtnScorer.weighted(brain.getSynapticWeights(), brain.getHtnMethodWeights());
            chosen = HiveHtnPlanner.planScored(
                    domain, rootId, state, scorer, HiveHtnPlanner.MAX_EXPANSIONS, HiveHtnPlanner.MAX_DEPTH);
            if (!chosen.primitives().isEmpty()) {
                SHARED_CACHE.put(sig, chosen);
            }
        }

        this.initializedFirstPlan = true;
        this.forceReplan = false;
        this.lastPlanTick = gameTime;

        ArrayDeque<HiveHtnTask.Primitive> queueCopy = new ArrayDeque<>(chosen.primitives());
        brain.getBlackboard().set(HiveHtnPlanner.HTN_QUEUE_KEY, queueCopy);
        brain.getBlackboard().set(HiveHtnPlanner.HTN_ROOT_TASK_KEY, rootId);
        planState.setFromPlan(chosen, gameTime, "PLANNED");
        planState.recordReplan();

        HiveHtnTask.Primitive head = queueCopy.peekFirst();
        brain.getTacticalPlanner()
                .adoptFromHtn(rootId, head != null ? head.behaviourKey() : null, chosen.score(), gameTime);
        if (!queueCopy.isEmpty() && (!rootId.equals(prevRoot) || existingQueue == null || existingQueue.isEmpty())) {
            brain.getTrace()
                    .record(
                            gameTime,
                            HiveBrainTrace.EventKind.PLAN,
                            (prevRoot != null ? prevRoot : "NONE") + " -> " + rootId + chosen.methodTrace());
        }
        this.contextProvider.afterPlanUpdated(level, entity, brain, chosen, state, gameTime);
    }

    @Override
    public void onSignal(ServerLevel level, E entity, HiveBrain<E> brain, HiveBrainSignal signal) {
        ArrayDeque<HiveHtnTask.Primitive> queue = brain.getBlackboard().get(HiveHtnPlanner.HTN_QUEUE_KEY);
        boolean queueEmpty = queue == null || queue.isEmpty();
        if (signal.urgent() || HiveHtnPlanner.shouldReplanOnSignal(signal.type(), queueEmpty)) {
            this.forceReplan = true;
        }
    }
}
