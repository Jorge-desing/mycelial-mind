package com.alex.mycelialmind.entity.ai.brain.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;

/**
 * Recursive clean-room forward-decomposition HTN planner that simulates preconditions
 * and effects over a shallow-copied {@link HiveHtnWorldState}, supports backtracking across
 * methods, and produces a ready-to-consume queue of {@link HiveHtnTask.Primitive} tasks.
 */
public final class HiveHtnPlanner {
    public static final int MAX_DEPTH = 8;
    public static final int MAX_PLAN_LENGTH = 6;
    public static final int MAX_EXPANSIONS = 32;

    @SuppressWarnings("unchecked")
    public static final HiveBrainKey<ArrayDeque<HiveHtnTask.Primitive>> HTN_QUEUE_KEY = HiveBrainKey.of(
            "htn_primitive_queue", (Class<ArrayDeque<HiveHtnTask.Primitive>>) (Class<?>) ArrayDeque.class);

    public static final HiveBrainKey<String> HTN_ROOT_TASK_KEY = HiveBrainKey.of("htn_root_task", String.class);

    public record HtnPlan(
            ArrayDeque<HiveHtnTask.Primitive> primitives,
            String rootId,
            List<String> methodTrace,
            float score,
            int expansionsUsed) {
        public static final HtnPlan EMPTY = new HtnPlan(new ArrayDeque<>(), "", List.of(), 0.0F, 0);
    }

    private HiveHtnPlanner() {}

    public static ArrayDeque<HiveHtnTask.Primitive> planBest(
            HiveHtnTask.HiveHtnDomain domain, HiveHtnWorldState initialState) {
        if (domain == null || initialState == null) {
            return new ArrayDeque<>();
        }
        String rootTaskId = HiveHtnTask.resolveRootTaskId(initialState);
        return plan(domain, rootTaskId, initialState);
    }

    public static ArrayDeque<HiveHtnTask.Primitive> plan(
            HiveHtnTask.HiveHtnDomain domain, String rootTaskId, HiveHtnWorldState initialState) {
        ArrayDeque<HiveHtnTask.Primitive> result = new ArrayDeque<>(MAX_PLAN_LENGTH);
        if (domain == null || rootTaskId == null || initialState == null) {
            return result;
        }
        List<HiveHtnTask.Primitive> buffer = new ArrayList<>(MAX_PLAN_LENGTH);
        int[] expansions = new int[] {0};
        if (decomposeRecursive(domain, rootTaskId, initialState.copy(), buffer, 0, expansions)) {
            result.addAll(buffer);
        }
        return result;
    }

    /**
     * Explores candidate methods up to cognitive-bandwidth bounds ({@code maxMethodsPerCompound},
     * {@code maxDepth}, {@code budgetExpansions}) and selects the plan maximizing
     * {@link HiveHtnScorer#score}. Falls back to best valid partial decomposition if budget exhausts.
     */
    public static HtnPlan planScored(
            HiveHtnTask.HiveHtnDomain domain,
            String rootTaskId,
            HiveHtnWorldState initialState,
            @Nullable HiveHtnScorer scorer,
            int budgetExpansions,
            int maxDepth) {
        if (domain == null || rootTaskId == null || rootTaskId.isBlank() || initialState == null) {
            return HtnPlan.EMPTY;
        }
        HiveHtnScorer safeScorer = scorer != null ? scorer : HiveHtnScorer.NEUTRAL;
        int bwTier = initialState.getInt(HiveHtnWorldState.KEY_BANDWIDTH_TIER, 2);
        int effectiveMaxDepth =
                Math.min(maxDepth > 0 ? maxDepth : MAX_DEPTH, bwTier <= 0 ? 2 : (bwTier == 1 ? 4 : MAX_DEPTH));
        int effectiveMethodCap = bwTier <= 0 ? 1 : (bwTier == 1 ? 3 : Integer.MAX_VALUE);
        int effectiveBudget = Math.max(4, budgetExpansions > 0 ? budgetExpansions : MAX_EXPANSIONS);

        BestSearchState search = new BestSearchState();
        List<HiveHtnTask.Primitive> curPrims = new ArrayList<>(MAX_PLAN_LENGTH);
        List<HiveHtnTask.Method> curMethods = new ArrayList<>(MAX_PLAN_LENGTH);
        exploreAllRecursive(
                domain,
                rootTaskId,
                initialState,
                initialState.copy(),
                safeScorer,
                effectiveMaxDepth,
                effectiveMethodCap,
                effectiveBudget,
                0,
                curPrims,
                curMethods,
                search);

        if (search.bestCompletePrims != null && !search.bestCompletePrims.isEmpty()) {
            return new HtnPlan(
                    new ArrayDeque<>(search.bestCompletePrims),
                    rootTaskId,
                    List.copyOf(search.bestCompleteMethods),
                    search.bestCompleteScore,
                    search.expansions);
        }
        if (search.bestPartialPrims != null && !search.bestPartialPrims.isEmpty()) {
            return new HtnPlan(
                    new ArrayDeque<>(search.bestPartialPrims),
                    rootTaskId,
                    List.copyOf(search.bestPartialMethods),
                    search.bestPartialScore,
                    search.expansions);
        }
        return HtnPlan.EMPTY;
    }

    /**
     * Repairs an active plan after a runtime primitive failure or broken squad barrier,
     * attempting alternative decomposition from {@code rootId} under current world state
     * and preserving a valid fallback if found.
     */
    public static HtnPlan repair(
            @Nullable HtnPlan current,
            int failedIndex,
            HiveHtnTask.HiveHtnDomain domain,
            HiveHtnWorldState currentState,
            @Nullable HiveHtnScorer scorer,
            int budgetExpansions) {
        if (domain == null || currentState == null) {
            return HtnPlan.EMPTY;
        }
        String rootId = (current != null
                        && current.rootId() != null
                        && !current.rootId().isBlank())
                ? current.rootId()
                : HiveHtnTask.resolveRootTaskId(currentState);
        return planScored(domain, rootId, currentState, scorer, budgetExpansions, MAX_DEPTH);
    }

    private static final class BestSearchState {
        int expansions = 0;

        @Nullable
        List<HiveHtnTask.Primitive> bestCompletePrims;

        List<String> bestCompleteMethods = List.of();
        float bestCompleteScore = -Float.MAX_VALUE;

        @Nullable
        List<HiveHtnTask.Primitive> bestPartialPrims;

        List<String> bestPartialMethods = List.of();
        float bestPartialScore = -Float.MAX_VALUE;
    }

    private static void exploreAllRecursive(
            HiveHtnTask.HiveHtnDomain domain,
            String taskId,
            HiveHtnWorldState initialState,
            HiveHtnWorldState workingState,
            HiveHtnScorer scorer,
            int maxDepth,
            int methodCap,
            int budgetExpansions,
            int depth,
            List<HiveHtnTask.Primitive> curPrims,
            List<HiveHtnTask.Method> curMethods,
            BestSearchState search) {
        if (search.expansions >= budgetExpansions || depth > maxDepth || curPrims.size() >= MAX_PLAN_LENGTH) {
            recordPartial(curPrims, curMethods, taskId, initialState, scorer, search);
            return;
        }
        search.expansions++;
        HiveHtnTask task = domain.getTask(taskId);
        if (task == null) {
            recordPartial(curPrims, curMethods, taskId, initialState, scorer, search);
            return;
        }
        if (task instanceof HiveHtnTask.Primitive primitive) {
            if (!primitive.precondition().test(workingState)) {
                recordPartial(curPrims, curMethods, taskId, initialState, scorer, search);
                return;
            }
            primitive.effect().accept(workingState);
            curPrims.add(primitive);
            if (depth == 0) {
                float s = scorer.score(curPrims, curMethods, taskId, initialState);
                if (s > search.bestCompleteScore) {
                    search.bestCompleteScore = s;
                    search.bestCompletePrims = new ArrayList<>(curPrims);
                    search.bestCompleteMethods = extractMethodNames(curMethods);
                }
            }
            return;
        }

        HiveHtnTask.Compound compound = (HiveHtnTask.Compound) task;
        int tried = 0;
        for (HiveHtnTask.Method method : compound.methods()) {
            if (tried >= methodCap || search.expansions >= budgetExpansions) {
                break;
            }
            if (!method.precondition().test(workingState)) {
                continue;
            }
            tried++;
            int checkpointPrims = curPrims.size();
            int checkpointMethods = curMethods.size();
            HiveHtnWorldState branchState = workingState.copy();
            curMethods.add(method);

            boolean allSubtasksOk = true;
            for (String subId : method.subtaskIds()) {
                int beforeCount = curPrims.size();
                exploreSubtaskChain(
                        domain,
                        subId,
                        initialState,
                        branchState,
                        scorer,
                        maxDepth,
                        methodCap,
                        budgetExpansions,
                        depth + 1,
                        curPrims,
                        curMethods,
                        search);
                if (curPrims.size() == beforeCount && domain.getTask(subId) instanceof HiveHtnTask.Primitive) {
                    allSubtasksOk = false;
                    break;
                }
            }

            if (allSubtasksOk && curPrims.size() > checkpointPrims) {
                if (depth == 0) {
                    float s = scorer.score(curPrims, curMethods, taskId, initialState);
                    if (s > search.bestCompleteScore) {
                        search.bestCompleteScore = s;
                        search.bestCompletePrims = new ArrayList<>(curPrims);
                        search.bestCompleteMethods = extractMethodNames(curMethods);
                    }
                } else {
                    recordPartial(curPrims, curMethods, taskId, initialState, scorer, search);
                }
            }
            if (depth > 0 && allSubtasksOk) {
                return;
            }
            while (curPrims.size() > checkpointPrims) {
                curPrims.remove(curPrims.size() - 1);
            }
            while (curMethods.size() > checkpointMethods) {
                curMethods.remove(curMethods.size() - 1);
            }
        }
    }

    private static void exploreSubtaskChain(
            HiveHtnTask.HiveHtnDomain domain,
            String subId,
            HiveHtnWorldState initialState,
            HiveHtnWorldState branchState,
            HiveHtnScorer scorer,
            int maxDepth,
            int methodCap,
            int budgetExpansions,
            int depth,
            List<HiveHtnTask.Primitive> curPrims,
            List<HiveHtnTask.Method> curMethods,
            BestSearchState search) {
        if (search.expansions >= budgetExpansions || depth > maxDepth || curPrims.size() >= MAX_PLAN_LENGTH) {
            return;
        }
        search.expansions++;
        HiveHtnTask task = domain.getTask(subId);
        if (task instanceof HiveHtnTask.Primitive primitive) {
            if (primitive.precondition().test(branchState)) {
                primitive.effect().accept(branchState);
                curPrims.add(primitive);
            }
            return;
        }
        if (task instanceof HiveHtnTask.Compound subCompound) {
            for (HiveHtnTask.Method m : subCompound.methods()) {
                if (!m.precondition().test(branchState)) {
                    continue;
                }
                int cpP = curPrims.size();
                int cpM = curMethods.size();
                HiveHtnWorldState subState = branchState.copy();
                curMethods.add(m);
                boolean ok = true;
                for (String nestedId : m.subtaskIds()) {
                    int b = curPrims.size();
                    exploreSubtaskChain(
                            domain,
                            nestedId,
                            initialState,
                            subState,
                            scorer,
                            maxDepth,
                            methodCap,
                            budgetExpansions,
                            depth + 1,
                            curPrims,
                            curMethods,
                            search);
                    if (curPrims.size() == b) {
                        ok = false;
                        break;
                    }
                }
                if (ok) {
                    return;
                }
                while (curPrims.size() > cpP) curPrims.remove(curPrims.size() - 1);
                while (curMethods.size() > cpM) curMethods.remove(curMethods.size() - 1);
            }
        }
    }

    private static void recordPartial(
            List<HiveHtnTask.Primitive> prims,
            List<HiveHtnTask.Method> methods,
            String rootId,
            HiveHtnWorldState initialState,
            HiveHtnScorer scorer,
            BestSearchState search) {
        if (prims.isEmpty()) {
            return;
        }
        float s = scorer.score(prims, methods, rootId, initialState);
        if (s > search.bestPartialScore) {
            search.bestPartialScore = s;
            search.bestPartialPrims = new ArrayList<>(prims);
            search.bestPartialMethods = extractMethodNames(methods);
        }
    }

    private static List<String> extractMethodNames(List<HiveHtnTask.Method> methods) {
        List<String> names = new ArrayList<>(methods.size());
        for (HiveHtnTask.Method m : methods) {
            names.add(m.name());
        }
        return names;
    }

    public static boolean shouldReplanOnSignal(HiveBrainSignal.SignalType type, boolean queueEmpty) {
        if (type == null) {
            return queueEmpty;
        }
        return switch (type) {
            case DESYNC_TRIGGERED, ALLY_ALERT, LEADER_ORDER, PHASE_SHIFT, PROJECTILE_INCOMING -> true;
            case DAMAGE_TAKEN, SENSORY_CONTACT, SYNAPTIC_INHERITANCE -> queueEmpty;
            case ACOUSTIC_PULSE, CUSTOM -> queueEmpty;
        };
    }

    public static String formatQueueCompact(@Nullable ArrayDeque<HiveHtnTask.Primitive> queue) {
        if (queue == null || queue.isEmpty()) {
            return "EMPTY";
        }
        HiveHtnTask.Primitive head = queue.peekFirst();
        return (head != null ? head.id() : "-") + " (rem=" + queue.size() + ")";
    }

    private static boolean decomposeRecursive(
            HiveHtnTask.HiveHtnDomain domain,
            String taskId,
            HiveHtnWorldState state,
            List<HiveHtnTask.Primitive> outPlan,
            int depth,
            int[] expansions) {
        if (depth > MAX_DEPTH || outPlan.size() >= MAX_PLAN_LENGTH || expansions[0] >= MAX_EXPANSIONS) {
            return false;
        }
        expansions[0]++;
        HiveHtnTask task = domain.getTask(taskId);
        if (task == null) {
            return false;
        }
        if (task instanceof HiveHtnTask.Primitive primitive) {
            if (!primitive.precondition().test(state)) {
                return false;
            }
            primitive.effect().accept(state);
            outPlan.add(primitive);
            return true;
        }
        HiveHtnTask.Compound compound = (HiveHtnTask.Compound) task;
        for (HiveHtnTask.Method method : compound.methods()) {
            if (!method.precondition().test(state)) {
                continue;
            }
            int checkpointPlanSize = outPlan.size();
            HiveHtnWorldState checkpointState = state.copy();
            boolean methodOk = true;
            for (String subtaskId : method.subtaskIds()) {
                if (!decomposeRecursive(domain, subtaskId, checkpointState, outPlan, depth + 1, expansions)) {
                    methodOk = false;
                    break;
                }
            }
            if (methodOk) {
                return true;
            }
            while (outPlan.size() > checkpointPlanSize) {
                outPlan.remove(outPlan.size() - 1);
            }
        }
        return false;
    }
}
