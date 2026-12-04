package com.alex.mycelialmind.entity.ai.brain.core;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Serializable runtime state of an entity's active HTN plan:
 * stores queued primitive IDs, active root task, chosen method trace, score, timestamps,
 * and squad barrier status inside {@code HiveBrainState} under {@code HtnPlanState}.
 */
public final class HiveHtnPlanState {
    public static final String NBT_TAG = "HtnPlanState";
    private static final String TAG_ROOT = "Root";
    private static final String TAG_PRIMITIVES = "Primitives";
    private static final String TAG_METHODS = "Methods";
    private static final String TAG_SCORE = "Score";
    private static final String TAG_PLANNED_TICK = "PlannedTick";
    private static final String TAG_STATUS = "Status";
    private static final String TAG_BARRIER = "Barrier";

    private String rootId = "";
    private final List<String> primitiveIds = new ArrayList<>();
    private final List<String> methodTrace = new ArrayList<>();
    private float score = 0.0F;
    private long plannedAtTick = 0L;
    private long currentPrimitiveStartTick = 0L;
    private String activePrimitiveKey = "";
    private String activeBarrierKey = "";
    private String status = "IDLE";
    private long replans = 0L;
    private long repairs = 0L;
    private boolean restoredNeedsQueueRebuild = false;

    public synchronized void setFromPlan(
            HiveHtnPlanner.HtnPlan plan, long gameTime, String statusLabel) {
        this.rootId = plan.rootId();
        this.primitiveIds.clear();
        for (HiveHtnTask.Primitive p : plan.primitives()) {
            this.primitiveIds.add(p.id());
        }
        this.methodTrace.clear();
        this.methodTrace.addAll(plan.methodTrace());
        this.score = plan.score();
        this.plannedAtTick = gameTime;
        this.currentPrimitiveStartTick = gameTime;
        HiveHtnTask.Primitive head = plan.primitives().peekFirst();
        this.activePrimitiveKey = head != null ? head.behaviourKey() : "";
        this.activeBarrierKey = "";
        this.status = statusLabel != null ? statusLabel : "PLANNED";
        this.restoredNeedsQueueRebuild = false;
    }

    public synchronized void syncFromQueue(
            @Nullable ArrayDeque<HiveHtnTask.Primitive> queue,
            @Nullable String rootTaskId,
            long gameTime) {
        this.primitiveIds.clear();
        if (queue != null) {
            for (HiveHtnTask.Primitive p : queue) {
                if (p != null) {
                    this.primitiveIds.add(p.id());
                }
            }
            HiveHtnTask.Primitive head = queue.peekFirst();
            String headKey = head != null ? head.behaviourKey() : "";
            if (!headKey.equals(this.activePrimitiveKey)) {
                this.activePrimitiveKey = headKey;
                this.currentPrimitiveStartTick = gameTime;
            }
        } else {
            this.activePrimitiveKey = "";
        }
        if (rootTaskId != null && !rootTaskId.isBlank()) {
            this.rootId = rootTaskId;
        }
        if (this.primitiveIds.isEmpty()) {
            this.status = "EMPTY";
            this.activeBarrierKey = "";
        } else if ("EMPTY".equals(this.status) || "IDLE".equals(this.status)) {
            this.status = "RUNNING";
        }
    }

    /**
     * Reconstructs an executable primitive queue after NBT load, silently dropping any
     * unknown or removed task IDs for full save compatibility.
     */
    public synchronized ArrayDeque<HiveHtnTask.Primitive> resolveAgainstDomain(HiveHtnTask.HiveHtnDomain domain) {
        ArrayDeque<HiveHtnTask.Primitive> resolved = new ArrayDeque<>(this.primitiveIds.size());
        if (domain != null) {
            List<String> validIds = new ArrayList<>(this.primitiveIds.size());
            for (String id : this.primitiveIds) {
                HiveHtnTask task = domain.getTask(id);
                if (task instanceof HiveHtnTask.Primitive p) {
                    resolved.addLast(p);
                    validIds.add(p.id());
                }
            }
            this.primitiveIds.clear();
            this.primitiveIds.addAll(validIds);
        }
        HiveHtnTask.Primitive head = resolved.peekFirst();
        this.activePrimitiveKey = head != null ? head.behaviourKey() : "";
        this.restoredNeedsQueueRebuild = false;
        return resolved;
    }

    public synchronized void clear(String reason) {
        this.rootId = "";
        this.primitiveIds.clear();
        this.methodTrace.clear();
        this.activePrimitiveKey = "";
        this.activeBarrierKey = "";
        this.status = reason != null ? reason : "CLEARED";
        this.restoredNeedsQueueRebuild = false;
    }

    public synchronized void recordReplan() {
        this.replans++;
    }

    public synchronized void recordRepair() {
        this.repairs++;
    }

    public synchronized void setStatus(String status) {
        this.status = status != null ? status : "IDLE";
    }

    public synchronized void setActiveBarrierKey(String key) {
        this.activeBarrierKey = key != null ? key : "";
    }

    public synchronized void setCurrentPrimitiveStartTick(long tick) {
        this.currentPrimitiveStartTick = tick;
    }

    public synchronized String getRootId() {
        return this.rootId;
    }

    public synchronized List<String> getPrimitiveIds() {
        return List.copyOf(this.primitiveIds);
    }

    public synchronized List<String> getMethodTrace() {
        return List.copyOf(this.methodTrace);
    }

    public synchronized float getScore() {
        return this.score;
    }

    public synchronized long getPlannedAtTick() {
        return this.plannedAtTick;
    }

    public synchronized long getCurrentPrimitiveStartTick() {
        return this.currentPrimitiveStartTick;
    }

    public synchronized String getActivePrimitiveKey() {
        return this.activePrimitiveKey;
    }

    public synchronized String getActiveBarrierKey() {
        return this.activeBarrierKey;
    }

    public synchronized String getStatus() {
        return this.status;
    }

    public synchronized long getReplans() {
        return this.replans;
    }

    public synchronized long getRepairs() {
        return this.repairs;
    }

    public synchronized boolean needsQueueRebuildFromNbt() {
        return this.restoredNeedsQueueRebuild && !this.primitiveIds.isEmpty();
    }

    public synchronized void saveToNbt(CompoundTag brainStateTag) {
        if (brainStateTag == null || (this.rootId.isEmpty() && this.primitiveIds.isEmpty())) {
            return;
        }
        CompoundTag tag = new CompoundTag();
        tag.putString(TAG_ROOT, this.rootId);
        ListTag primList = new ListTag();
        for (String id : this.primitiveIds) {
            primList.add(StringTag.valueOf(id));
        }
        tag.put(TAG_PRIMITIVES, primList);
        ListTag methodList = new ListTag();
        for (String m : this.methodTrace) {
            methodList.add(StringTag.valueOf(m));
        }
        tag.put(TAG_METHODS, methodList);
        tag.putFloat(TAG_SCORE, this.score);
        tag.putLong(TAG_PLANNED_TICK, this.plannedAtTick);
        tag.putString(TAG_STATUS, this.status);
        if (!this.activeBarrierKey.isEmpty()) {
            tag.putString(TAG_BARRIER, this.activeBarrierKey);
        }
        brainStateTag.put(NBT_TAG, tag);
    }

    public synchronized void loadFromNbt(@Nullable CompoundTag brainStateTag) {
        clear("IDLE");
        if (brainStateTag == null || !brainStateTag.contains(NBT_TAG, Tag.TAG_COMPOUND)) {
            return;
        }
        CompoundTag tag = brainStateTag.getCompound(NBT_TAG);
        this.rootId = tag.getString(TAG_ROOT);
        if (tag.contains(TAG_PRIMITIVES, Tag.TAG_LIST)) {
            ListTag primList = tag.getList(TAG_PRIMITIVES, Tag.TAG_STRING);
            for (int i = 0; i < primList.size(); i++) {
                this.primitiveIds.add(primList.getString(i));
            }
        }
        if (tag.contains(TAG_METHODS, Tag.TAG_LIST)) {
            ListTag methodList = tag.getList(TAG_METHODS, Tag.TAG_STRING);
            for (int i = 0; i < methodList.size(); i++) {
                this.methodTrace.add(methodList.getString(i));
            }
        }
        float loadedScore = tag.getFloat(TAG_SCORE);
        this.score = Float.isFinite(loadedScore) ? loadedScore : 0.0F;
        this.plannedAtTick = Math.max(0L, tag.getLong(TAG_PLANNED_TICK));
        this.currentPrimitiveStartTick = this.plannedAtTick;
        String loadedStatus = tag.getString(TAG_STATUS);
        this.status = loadedStatus.isBlank() ? "RESTORED" : loadedStatus;
        this.activeBarrierKey = tag.getString(TAG_BARRIER);
        this.restoredNeedsQueueRebuild = !this.primitiveIds.isEmpty();
    }

    public synchronized String formatCompact(long gameTime) {
        long age = gameTime >= this.currentPrimitiveStartTick ? (gameTime - this.currentPrimitiveStartTick) : 0L;
        return String.format(
                Locale.ROOT,
                "root=%s score=%.2f q=%s active=%s(age=%dt) methods=%s status=%s%s replans=%d repairs=%d",
                this.rootId.isEmpty() ? "-" : this.rootId,
                this.score,
                this.primitiveIds,
                this.activePrimitiveKey.isEmpty() ? "-" : this.activePrimitiveKey,
                age,
                this.methodTrace,
                this.status,
                this.activeBarrierKey.isEmpty() ? "" : " barrier=" + this.activeBarrierKey,
                this.replans,
                this.repairs);
    }
}
