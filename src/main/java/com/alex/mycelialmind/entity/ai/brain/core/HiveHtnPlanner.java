package com.alex.mycelialmind.entity.ai.brain.core;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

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
    public static final HiveBrainKey<ArrayDeque<HiveHtnTask.Primitive>> HTN_QUEUE_KEY =
            HiveBrainKey.of(
                    "htn_primitive_queue",
                    (Class<ArrayDeque<HiveHtnTask.Primitive>>) (Class<?>) ArrayDeque.class);
    public static final HiveBrainKey<String> HTN_ROOT_TASK_KEY =
            HiveBrainKey.of("htn_root_task", String.class);

    private HiveHtnPlanner() {
    }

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
        int[] expansions = new int[]{0};
        if (decomposeRecursive(domain, rootTaskId, initialState.copy(), buffer, 0, expansions)) {
            result.addAll(buffer);
        }
        return result;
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
