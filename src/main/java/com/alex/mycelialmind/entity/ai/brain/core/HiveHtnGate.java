package com.alex.mycelialmind.entity.ai.brain.core;

import javax.annotation.Nullable;
import java.util.ArrayDeque;

/**
 * Clean-room execution gate allowing existing legacy {@code Goal}s (e.g. Sovereign Colony castes
 * or Hostile flank/shelter goals) to synchronize with active HTN primitives while gracefully
 * falling back to legacy autonomy whenever no active fresh plan exists.
 */
public final class HiveHtnGate {
    public static final long DEFAULT_STALE_TICKS = 100L;

    private HiveHtnGate() {
    }

    /**
     * Returns {@code true} when legacy goals/tasks may run for {@code expectedPrimitiveKey}:
     * either there is no active HTN plan or it is stale (> {@value #DEFAULT_STALE_TICKS} ticks),
     * OR the active head primitive's behaviourKey matches {@code expectedPrimitiveKey}.
     */
    public static boolean allows(
            @Nullable HiveBrainOwner<?> owner, String expectedPrimitiveKey, long gameTime) {
        if (owner == null || expectedPrimitiveKey == null || expectedPrimitiveKey.isBlank()) {
            return true;
        }
        HiveBrain<?> brain = owner.getHiveBrain();
        if (brain == null) {
            return true;
        }
        ArrayDeque<HiveHtnTask.Primitive> queue = brain.getBlackboard().get(HiveHtnPlanner.HTN_QUEUE_KEY);
        if (queue == null || queue.isEmpty()) {
            return true;
        }
        HiveHtnPlanState state = brain.getHtnPlanState();
        long age = gameTime - state.getPlannedAtTick();
        if (state.getPlannedAtTick() > 0L && age > DEFAULT_STALE_TICKS) {
            return true;
        }
        HiveHtnTask.Primitive head = queue.peekFirst();
        return head == null || expectedPrimitiveKey.equals(head.behaviourKey());
    }

    /**
     * Returns {@code true} specifically when an active fresh HTN head matches {@code primitiveKey}.
     */
    public static boolean hasActivePrimitive(
            @Nullable HiveBrainOwner<?> owner, String primitiveKey, long gameTime) {
        if (owner == null || primitiveKey == null || primitiveKey.isBlank()) {
            return false;
        }
        HiveBrain<?> brain = owner.getHiveBrain();
        if (brain == null) {
            return false;
        }
        ArrayDeque<HiveHtnTask.Primitive> queue = brain.getBlackboard().get(HiveHtnPlanner.HTN_QUEUE_KEY);
        if (queue == null || queue.isEmpty()) {
            return false;
        }
        HiveHtnPlanState state = brain.getHtnPlanState();
        if (state.getPlannedAtTick() > 0L && (gameTime - state.getPlannedAtTick()) > DEFAULT_STALE_TICKS) {
            return false;
        }
        HiveHtnTask.Primitive head = queue.peekFirst();
        return head != null && primitiveKey.equals(head.behaviourKey());
    }
}
