package com.alex.mycelialmind.entity.ai.brain.core;

import java.util.Objects;
import javax.annotation.Nullable;

/**
 * Pure zero-allocation HTN-lite multi-step tactical planner combining sensory confidence,
 * synaptic weights, and local battlefield hazards into coherent 2-3 step execution plans.
 */
public final class HiveTacticalPlanner {
    public static final int OUTCOME_IN_PROGRESS = 0;
    public static final int OUTCOME_SUCCESS = 1;
    public static final int OUTCOME_FAILURE = -1;
    private static final float HYSTERESIS_BONUS = 0.14F;
    private static final long MIN_REPLAN_INTERVAL_TICKS = 15L;

    public enum PlanId {
        NONE(null),
        SENSORY_SEARCH(HiveSynapticWeights.TacticalAxis.SHELTER),
        PINCER_CONVERGENCE(HiveSynapticWeights.TacticalAxis.FLANK),
        BASTION_BREACH(HiveSynapticWeights.TacticalAxis.SIEGE),
        TACTICAL_REGROUP(HiveSynapticWeights.TacticalAxis.KITING),
        PRESSURE_ASSAULT(HiveSynapticWeights.TacticalAxis.PRESSURE);

        @Nullable
        private final HiveSynapticWeights.TacticalAxis associatedAxis;

        PlanId(@Nullable HiveSynapticWeights.TacticalAxis associatedAxis) {
            this.associatedAxis = associatedAxis;
        }

        @Nullable
        public HiveSynapticWeights.TacticalAxis associatedAxis() {
            return this.associatedAxis;
        }
    }

    public enum StepKind {
        INVESTIGATE_CONTACT,
        FLANK_RING,
        SIGNAL_DISTRACTION,
        CONVERGE_STRIKE,
        PROBE_DEFENSE,
        JAM_OR_BREACH,
        BREAK_LOS,
        REGROUP_NODE,
        COUNTER_PRESSURE
    }

    public record PlanContext(
            boolean hasDirectTarget,
            float sensoryConfidence,
            float healthRatio,
            int nearbyAllies,
            boolean hasNearestNode,
            boolean nearPylon,
            boolean desynced,
            boolean frenzy,
            float traumaAtPos,
            @Nullable HiveSynapticWeights weights) {
        public PlanContext {
            sensoryConfidence =
                    Float.isFinite(sensoryConfidence) ? Math.max(0.0F, Math.min(1.0F, sensoryConfidence)) : 0.0F;
            healthRatio = Float.isFinite(healthRatio) ? Math.max(0.0F, Math.min(1.0F, healthRatio)) : 1.0F;
            nearbyAllies = Math.max(0, nearbyAllies);
            traumaAtPos = Float.isFinite(traumaAtPos) ? Math.max(0.0F, Math.min(1.0F, traumaAtPos)) : 0.0F;
        }
    }

    private PlanId activePlanId = PlanId.NONE;
    private final StepKind[] steps = new StepKind[3];
    private int stepCount = 0;
    private int stepIndex = 0;
    private float activePlanScore = 0.0F;
    private long lastPlanStartGameTime = HiveBrainScheduler.INITIAL_TICK_SENTINEL;
    private long completedPlans = 0L;
    private long abortedPlans = 0L;

    public boolean selectPlan(PlanContext ctx, long gameTime) {
        Objects.requireNonNull(ctx, "ctx");
        if (ctx.desynced()) {
            return interruptAndClear(gameTime, "desync");
        }
        if (this.activePlanId != PlanId.NONE
                && this.lastPlanStartGameTime != HiveBrainScheduler.INITIAL_TICK_SENTINEL
                && (gameTime - this.lastPlanStartGameTime) < MIN_REPLAN_INTERVAL_TICKS) {
            return false;
        }

        PlanId bestPlan = PlanId.NONE;
        float bestScore = 0.15F;
        for (PlanId candidate : PlanId.values()) {
            if (candidate == PlanId.NONE) {
                continue;
            }
            float score = scoreCandidate(candidate, ctx);
            if (score <= 0.0F) {
                continue;
            }
            if (candidate == this.activePlanId) {
                score += HYSTERESIS_BONUS;
            }
            if (score > bestScore) {
                bestScore = score;
                bestPlan = candidate;
            }
        }

        if (bestPlan == this.activePlanId) {
            this.activePlanScore = bestScore;
            return false;
        }

        assignPlan(bestPlan, bestScore, gameTime);
        return true;
    }

    public int advanceStep(long gameTime, boolean stepSatisfied, boolean stepFailed) {
        if (this.activePlanId == PlanId.NONE || this.stepCount == 0) {
            return OUTCOME_IN_PROGRESS;
        }
        if (stepFailed) {
            this.abortedPlans++;
            clearPlan();
            return OUTCOME_FAILURE;
        }
        if (!stepSatisfied) {
            return OUTCOME_IN_PROGRESS;
        }
        this.stepIndex++;
        if (this.stepIndex >= this.stepCount) {
            this.completedPlans++;
            clearPlan();
            return OUTCOME_SUCCESS;
        }
        return OUTCOME_IN_PROGRESS;
    }

    public boolean interruptAndClear(long gameTime, @Nullable String reason) {
        if (this.activePlanId == PlanId.NONE) {
            return false;
        }
        this.abortedPlans++;
        clearPlan();
        this.lastPlanStartGameTime = gameTime;
        return true;
    }

    public PlanId getActivePlanId() {
        return this.activePlanId;
    }

    @Nullable
    public StepKind getCurrentStep() {
        if (this.activePlanId == PlanId.NONE || this.stepIndex >= this.stepCount) {
            return null;
        }
        return this.steps[this.stepIndex];
    }

    public int getStepIndex() {
        return this.stepIndex;
    }

    public int getStepCount() {
        return this.stepCount;
    }

    public float getActivePlanScore() {
        return this.activePlanScore;
    }

    public long getCompletedPlans() {
        return this.completedPlans;
    }

    public long getAbortedPlans() {
        return this.abortedPlans;
    }

    public String formatCompact() {
        if (this.activePlanId == PlanId.NONE) {
            return "NONE";
        }
        StepKind step = getCurrentStep();
        return this.activePlanId.name() + "[" + (this.stepIndex + 1) + "/" + this.stepCount + ":"
                + (step != null ? step.name() : "-") + "]";
    }

    /**
     * Synchronizes this compatibility telemetry facade from an active recursive HTN plan.
     */
    public void adoptFromHtn(@Nullable String rootId, @Nullable String activePrimitiveKey, float score, long gameTime) {
        PlanId mapped = mapHtnRootToPlanId(rootId, activePrimitiveKey);
        if (mapped == PlanId.NONE) {
            clearPlan();
            return;
        }
        if (mapped != this.activePlanId) {
            assignPlan(mapped, score, gameTime);
        } else {
            this.activePlanScore = score;
        }
        if (activePrimitiveKey != null && !activePrimitiveKey.isBlank()) {
            for (int i = 0; i < this.stepCount; i++) {
                if (this.steps[i] != null && this.steps[i].name().equals(activePrimitiveKey)) {
                    this.stepIndex = i;
                    break;
                }
            }
        }
    }

    /**
     * Applies Hebbian synaptic reinforcement or penalty driven by real HTN execution outcomes.
     */
    public void recordHtnOutcome(boolean success, @Nullable HiveSynapticWeights weights, float rewardOrPenalty) {
        HiveSynapticWeights.TacticalAxis axis = this.activePlanId.associatedAxis();
        if (success) {
            this.completedPlans++;
            if (weights != null && axis != null && rewardOrPenalty > 0.0F) {
                weights.reinforce(axis, rewardOrPenalty);
            }
        } else {
            this.abortedPlans++;
            if (weights != null && axis != null && rewardOrPenalty > 0.0F) {
                weights.penalize(axis, rewardOrPenalty);
            }
        }
    }

    public static PlanId mapHtnRootToPlanId(@Nullable String rootId, @Nullable String activePrimitiveKey) {
        if ("INVESTIGATE_CONTACT".equals(activePrimitiveKey)) {
            return PlanId.SENSORY_SEARCH;
        }
        if (rootId == null || rootId.isBlank()) {
            return PlanId.NONE;
        }
        return switch (rootId) {
            case HiveHtnTask.TASK_ASSAULT_REFUGE -> PlanId.BASTION_BREACH;
            case HiveHtnTask.TASK_PREPARE_AMBUSH -> PlanId.PINCER_CONVERGENCE;
            case HiveHtnTask.TASK_REGROUP_RECOVERY -> PlanId.TACTICAL_REGROUP;
            case HiveHtnTask.TASK_HUNT_PLAYER -> PlanId.PRESSURE_ASSAULT;
            default -> PlanId.NONE;
        };
    }

    private void clearPlan() {
        this.activePlanId = PlanId.NONE;
        this.stepCount = 0;
        this.stepIndex = 0;
        this.activePlanScore = 0.0F;
    }

    private void assignPlan(PlanId plan, float score, long gameTime) {
        this.activePlanId = plan;
        this.activePlanScore = score;
        this.stepIndex = 0;
        this.lastPlanStartGameTime = gameTime;
        switch (plan) {
            case SENSORY_SEARCH -> {
                this.steps[0] = StepKind.INVESTIGATE_CONTACT;
                this.steps[1] = StepKind.SIGNAL_DISTRACTION;
                this.stepCount = 2;
            }
            case PINCER_CONVERGENCE -> {
                this.steps[0] = StepKind.FLANK_RING;
                this.steps[1] = StepKind.SIGNAL_DISTRACTION;
                this.steps[2] = StepKind.CONVERGE_STRIKE;
                this.stepCount = 3;
            }
            case BASTION_BREACH -> {
                this.steps[0] = StepKind.PROBE_DEFENSE;
                this.steps[1] = StepKind.JAM_OR_BREACH;
                this.steps[2] = StepKind.CONVERGE_STRIKE;
                this.stepCount = 3;
            }
            case TACTICAL_REGROUP -> {
                this.steps[0] = StepKind.BREAK_LOS;
                this.steps[1] = StepKind.REGROUP_NODE;
                this.stepCount = 2;
            }
            case PRESSURE_ASSAULT -> {
                this.steps[0] = StepKind.COUNTER_PRESSURE;
                this.steps[1] = StepKind.CONVERGE_STRIKE;
                this.stepCount = 2;
            }
            case NONE -> clearPlan();
        }
    }

    private static float scoreCandidate(PlanId plan, PlanContext ctx) {
        HiveSynapticWeights w = ctx.weights();
        float raw =
                switch (plan) {
                    case SENSORY_SEARCH -> (!ctx.hasDirectTarget() && ctx.sensoryConfidence() >= 0.12F)
                            ? 0.60F + 0.35F * ctx.sensoryConfidence()
                            : 0.0F;
                    case TACTICAL_REGROUP -> (ctx.healthRatio() <= 0.42F && !ctx.frenzy() && ctx.hasNearestNode())
                            ? (0.55F + (0.45F * (1.0F - ctx.healthRatio())) + 0.25F * ctx.traumaAtPos())
                                    * weightOrNeutral(w, HiveSynapticWeights.TacticalAxis.KITING)
                            : 0.0F;
                    case BASTION_BREACH -> (ctx.nearPylon()
                                    && (ctx.hasDirectTarget() || ctx.sensoryConfidence() >= 0.30F))
                            ? (0.62F + 0.10F * Math.min(3, ctx.nearbyAllies()))
                                    * weightOrNeutral(w, HiveSynapticWeights.TacticalAxis.SIEGE)
                            : 0.0F;
                    case PINCER_CONVERGENCE -> (ctx.hasDirectTarget() && ctx.nearbyAllies() >= 1 && !ctx.frenzy())
                            ? (0.52F + 0.08F * Math.min(4, ctx.nearbyAllies()))
                                    * weightOrNeutral(w, HiveSynapticWeights.TacticalAxis.FLANK)
                            : 0.0F;
                    case PRESSURE_ASSAULT -> (ctx.hasDirectTarget() || ctx.frenzy())
                            ? (ctx.frenzy() ? 0.90F : 0.48F + 0.20F * ctx.healthRatio())
                                    * weightOrNeutral(w, HiveSynapticWeights.TacticalAxis.PRESSURE)
                            : 0.0F;
                    case NONE -> 0.0F;
                };
        return Float.isFinite(raw) ? Math.max(0.0F, raw) : 0.0F;
    }

    private static float weightOrNeutral(@Nullable HiveSynapticWeights weights, HiveSynapticWeights.TacticalAxis axis) {
        return weights != null ? weights.getWeight(axis) : HiveSynapticWeights.NEUTRAL_WEIGHT;
    }
}
