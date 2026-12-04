package com.alex.mycelialmind.entity.ai.brain.core;

import javax.annotation.Nullable;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Pure synchronization barrier coordinating squad HTN primitives (e.g. hold flank,
 * synchronized converge/breach) until {@code required} members arrive, a timeout elapses,
 * or Quorum Fracture shatters the barrier.
 */
public final class HiveSquadBarrier {
    public static final int DEFAULT_BARRIER_TIMEOUT_TICKS = 40;

    private final String barrierKey;
    private final long createdAtTick;
    private final Set<UUID> arrivedMembers = new LinkedHashSet<>();
    private boolean released = false;
    private boolean broken = false;
    private String breakReason = "";

    public HiveSquadBarrier(String barrierKey, long createdAtTick) {
        this.barrierKey = barrierKey != null ? barrierKey : "sync";
        this.createdAtTick = createdAtTick;
    }

    public synchronized void arrive(@Nullable UUID memberId, long gameTime) {
        if (this.broken || memberId == null) {
            return;
        }
        this.arrivedMembers.add(memberId);
    }

    public synchronized boolean isReleased(int requiredMembers, int timeoutTicks, long gameTime) {
        if (this.broken) {
            return false;
        }
        if (this.released) {
            return true;
        }
        int safeReq = Math.max(1, requiredMembers);
        int safeTimeout = Math.max(10, timeoutTicks);
        if (this.arrivedMembers.size() >= safeReq || (gameTime - this.createdAtTick) >= safeTimeout) {
            this.released = true;
            return true;
        }
        return false;
    }

    public synchronized void breakBarrier(@Nullable String reason) {
        this.broken = true;
        this.released = false;
        this.breakReason = (reason != null && !reason.isBlank()) ? reason : "quorum_fracture";
    }

    public synchronized boolean isBroken() {
        return this.broken;
    }

    public synchronized boolean isReleasedFlag() {
        return this.released;
    }

    public synchronized String getBarrierKey() {
        return this.barrierKey;
    }

    public synchronized String getBreakReason() {
        return this.breakReason;
    }

    public synchronized int arrivedCount() {
        return this.arrivedMembers.size();
    }
}
