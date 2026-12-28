package com.alex.mycelialmind.hive;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;

/**
 * Reinforcement-learning macro campaign planner for the Hive Mind.
 * Selects dimension-level strategic operations based on doctrine, physical cognitive bandwidth,
 * AI Director pacing, and learned historical effectiveness, then feeds macro directives downward
 * into wave composition, {@link HiveBlackboard}, and {@code HiveBrain 4.5} HTN planners.
 */
public final class HiveCampaignDirector {
    public static final float DEFAULT_WEIGHT = 1.0F;
    public static final float MIN_WEIGHT = 0.35F;
    public static final float MAX_WEIGHT = 2.00F;
    public static final float HYSTERESIS_BONUS = 0.15F;
    public static final long HTN_FEEDBACK_COOLDOWN_TICKS = 40L;

    private static final String TAG_WEIGHTS = "Weights";
    private static final String TAG_ACTIVE_OP = "ActiveOp";
    private static final String TAG_LAST_TICK = "LastDecisionTick";
    private static final String TAG_COMPLETED = "CompletedOps";
    private static final String TAG_FAILED = "FailedOps";
    private static final String TAG_HTN_FEEDBACK = "HtnFeedbackAccepted";

    public enum HiveCampaignOperation {
        PROBE_FEINT(HiveOrder.FLANK_PERIMETER, "PREPARE_AMBUSH"),
        PINCER_ASSAULT(HiveOrder.FLANK_PERIMETER, "PREPARE_AMBUSH"),
        PYLON_ATTRITION(HiveOrder.PRESSURE_TARGET, "ASSAULT_REFUGE"),
        SYNAPTIC_CONSOLIDATION(HiveOrder.RALLY_NODE, "REGROUP_RECOVERY");

        private final HiveOrder defaultOrder;
        private final String htnDirectiveHint;

        HiveCampaignOperation(HiveOrder defaultOrder, String htnDirectiveHint) {
            this.defaultOrder = defaultOrder;
            this.htnDirectiveHint = htnDirectiveHint;
        }

        public HiveOrder defaultOrder() {
            return this.defaultOrder;
        }

        public String htnDirectiveHint() {
            return this.htnDirectiveHint;
        }
    }

    public record CampaignContext(
            HiveDoctrine doctrine,
            HiveCognitiveBandwidth.CognitiveTier tier,
            HiveBlackboard.PacingPhase pacing,
            double threatLevel,
            @Nullable PlayerHabit dominantHabit,
            boolean hasEnemyNodes,
            boolean nearPylonPressure,
            boolean fungalTideActive,
            @Nullable HiveHabitProfile habitProfile) {
        public CampaignContext(
                HiveDoctrine doctrine,
                HiveCognitiveBandwidth.CognitiveTier tier,
                HiveBlackboard.PacingPhase pacing,
                double threatLevel,
                @Nullable PlayerHabit dominantHabit,
                boolean hasEnemyNodes,
                boolean nearPylonPressure,
                boolean fungalTideActive) {
            this(
                    doctrine,
                    tier,
                    pacing,
                    threatLevel,
                    dominantHabit,
                    hasEnemyNodes,
                    nearPylonPressure,
                    fungalTideActive,
                    null);
        }
    }

    private final EnumMap<HiveCampaignOperation, Float> operationWeights = new EnumMap<>(HiveCampaignOperation.class);
    private HiveCampaignOperation activeOperation = HiveCampaignOperation.PROBE_FEINT;
    private long lastDecisionTick = -1L;
    private int completedOps = 0;
    private int failedOps = 0;
    private long lastHtnFeedbackTick = Long.MIN_VALUE;
    private int htnFeedbackAccepted = 0;

    public HiveCampaignDirector() {
        resetWeights();
    }

    private void resetWeights() {
        for (HiveCampaignOperation op : HiveCampaignOperation.values()) {
            this.operationWeights.put(op, DEFAULT_WEIGHT);
        }
    }

    public synchronized HiveCampaignOperation selectOperation(@Nullable CampaignContext ctx, long gameTime) {
        if (ctx == null) {
            return this.activeOperation;
        }
        HiveCampaignOperation bestOp = this.activeOperation;
        float bestScore = -Float.MAX_VALUE;

        for (HiveCampaignOperation op : HiveCampaignOperation.values()) {
            float baseFit = computeBaseFit(op, ctx);
            float learned = this.operationWeights.getOrDefault(op, DEFAULT_WEIGHT);
            float score = baseFit * learned;
            if (op == this.activeOperation) {
                score += HYSTERESIS_BONUS;
            }
            if (score > bestScore) {
                bestScore = score;
                bestOp = op;
            }
        }

        this.activeOperation = bestOp;
        this.lastDecisionTick = gameTime;
        return bestOp;
    }

    private static float computeBaseFit(HiveCampaignOperation op, CampaignContext ctx) {
        HiveHabitProfile hp = ctx.habitProfile();
        float shieldW = hp != null
                ? hp.weight(PlayerHabit.SHIELD_TURTLE)
                : (ctx.dominantHabit() == PlayerHabit.SHIELD_TURTLE ? 0.65F : 0.0F);
        float aerialW = hp != null
                ? hp.weight(PlayerHabit.AERIAL_KITER)
                : (ctx.dominantHabit() == PlayerHabit.AERIAL_KITER ? 0.65F : 0.0F);
        float trapW = hp != null
                ? hp.weight(PlayerHabit.TRAP_ENGINEER)
                : (ctx.dominantHabit() == PlayerHabit.TRAP_ENGINEER ? 0.65F : 0.0F);
        float bastionW = hp != null
                ? hp.weight(PlayerHabit.BASTION_BUILDER)
                : (ctx.dominantHabit() == PlayerHabit.BASTION_BUILDER ? 0.65F : 0.0F);
        float medicW = hp != null
                ? hp.weight(PlayerHabit.COMBAT_MEDIC)
                : (ctx.dominantHabit() == PlayerHabit.COMBAT_MEDIC ? 0.65F : 0.0F);
        float shadowW = hp != null
                ? hp.weight(PlayerHabit.SHADOW_INFILTRATOR)
                : (ctx.dominantHabit() == PlayerHabit.SHADOW_INFILTRATOR ? 0.65F : 0.0F);

        return switch (op) {
            case SYNAPTIC_CONSOLIDATION -> {
                float score = 0.25F;
                if (ctx.doctrine() == HiveDoctrine.RECOVERY) {
                    score += 1.40F;
                }
                if (!ctx.hasEnemyNodes() && ctx.threatLevel() >= 30.0D) {
                    score += 1.00F;
                }
                if (ctx.tier() == HiveCognitiveBandwidth.CognitiveTier.FRAGMENTED) {
                    score += 0.35F;
                }
                score += 0.20F * medicW;
                yield score;
            }
            case PYLON_ATTRITION -> {
                float score = 0.30F;
                if (ctx.nearPylonPressure()) {
                    score += 0.65F;
                }
                score += 0.55F * bastionW + 0.45F * trapW + 0.30F * shieldW;
                if (ctx.doctrine() == HiveDoctrine.SIEGE_ASSAULT || ctx.fungalTideActive()) {
                    score += 0.55F;
                }
                yield score;
            }
            case PINCER_ASSAULT -> {
                float score = 0.45F;
                if (ctx.tier() == HiveCognitiveBandwidth.CognitiveTier.PREDICTIVE) {
                    score += 0.65F;
                } else if (ctx.tier() == HiveCognitiveBandwidth.CognitiveTier.REACTIVE) {
                    score += 0.30F;
                }
                score += 0.45F * shieldW + 0.35F * aerialW + 0.25F * shadowW;
                if (ctx.threatLevel() >= 40.0D) {
                    score += 0.35F;
                }
                if (ctx.pacing() == HiveBlackboard.PacingPhase.PEAK) {
                    score += 0.25F;
                }
                yield score;
            }
            case PROBE_FEINT -> {
                float score = 0.55F;
                if (ctx.doctrine() == HiveDoctrine.FORAGING || ctx.doctrine() == HiveDoctrine.DORMANT) {
                    score += 0.55F;
                }
                score += 0.45F * aerialW + 0.35F * trapW + 0.25F * shadowW;
                if (ctx.pacing() == HiveBlackboard.PacingPhase.RELAXATION) {
                    score += 0.50F;
                }
                if (ctx.tier() == HiveCognitiveBandwidth.CognitiveTier.FRAGMENTED) {
                    score += 0.30F;
                }
                yield score;
            }
        };
    }

    public synchronized void recordOutcome(@Nullable HiveCampaignOperation op, boolean succeeded) {
        if (op == null) {
            return;
        }
        float current = this.operationWeights.getOrDefault(op, DEFAULT_WEIGHT);
        float updated = succeeded ? Math.min(MAX_WEIGHT, current + 0.18F) : Math.max(MIN_WEIGHT, current - 0.22F);
        this.operationWeights.put(op, updated);
        if (succeeded) {
            this.completedOps++;
        } else {
            this.failedOps++;
        }
    }

    public synchronized boolean recordHtnFieldFeedback(
            @Nullable HiveCampaignOperation op, boolean succeeded, long gameTime) {
        if (op == null) {
            return false;
        }
        if (this.lastHtnFeedbackTick != Long.MIN_VALUE
                && (gameTime - this.lastHtnFeedbackTick) < HTN_FEEDBACK_COOLDOWN_TICKS) {
            return false;
        }
        this.lastHtnFeedbackTick = gameTime;
        float current = this.operationWeights.getOrDefault(op, DEFAULT_WEIGHT);
        float updated = succeeded ? Math.min(MAX_WEIGHT, current + 0.035F) : Math.max(MIN_WEIGHT, current - 0.045F);
        this.operationWeights.put(op, updated);
        this.htnFeedbackAccepted++;
        return true;
    }

    public synchronized int getHtnFeedbackAccepted() {
        return this.htnFeedbackAccepted;
    }

    public synchronized void applyHomeostaticDecay() {
        for (HiveCampaignOperation op : HiveCampaignOperation.values()) {
            float cur = this.operationWeights.getOrDefault(op, DEFAULT_WEIGHT);
            float blended = cur + (DEFAULT_WEIGHT - cur) * 0.05F;
            this.operationWeights.put(op, Math.max(MIN_WEIGHT, Math.min(MAX_WEIGHT, blended)));
        }
    }

    public synchronized void reset() {
        resetWeights();
        this.activeOperation = HiveCampaignOperation.PROBE_FEINT;
        this.lastDecisionTick = -1L;
        this.completedOps = 0;
        this.failedOps = 0;
        this.lastHtnFeedbackTick = Long.MIN_VALUE;
        this.htnFeedbackAccepted = 0;
    }

    public synchronized HiveCampaignOperation getActiveOperation() {
        return this.activeOperation;
    }

    public synchronized float getOperationWeight(HiveCampaignOperation op) {
        return op != null ? this.operationWeights.getOrDefault(op, DEFAULT_WEIGHT) : DEFAULT_WEIGHT;
    }

    public synchronized int getCompletedOps() {
        return this.completedOps;
    }

    public synchronized int getFailedOps() {
        return this.failedOps;
    }

    public synchronized String formatCompact() {
        StringBuilder sb = new StringBuilder();
        sb.append("op=")
                .append(this.activeOperation.name())
                .append(" (ok=")
                .append(this.completedOps)
                .append("/fail=")
                .append(this.failedOps)
                .append("/htnFb=")
                .append(this.htnFeedbackAccepted)
                .append(") weights={");
        boolean first = true;
        for (Map.Entry<HiveCampaignOperation, Float> entry : this.operationWeights.entrySet()) {
            if (!first) {
                sb.append(", ");
            }
            sb.append(entry.getKey().name()).append('=').append(String.format(Locale.ROOT, "%.2f", entry.getValue()));
            first = false;
        }
        sb.append('}');
        return sb.toString();
    }

    public synchronized CompoundTag saveToTag() {
        CompoundTag tag = new CompoundTag();
        CompoundTag weightsTag = new CompoundTag();
        for (HiveCampaignOperation op : HiveCampaignOperation.values()) {
            weightsTag.putFloat(op.name(), this.operationWeights.getOrDefault(op, DEFAULT_WEIGHT));
        }
        tag.put(TAG_WEIGHTS, weightsTag);
        tag.putString(TAG_ACTIVE_OP, this.activeOperation.name());
        tag.putLong(TAG_LAST_TICK, this.lastDecisionTick);
        tag.putInt(TAG_COMPLETED, this.completedOps);
        tag.putInt(TAG_FAILED, this.failedOps);
        tag.putInt(TAG_HTN_FEEDBACK, this.htnFeedbackAccepted);
        return tag;
    }

    public synchronized void loadFromTag(@Nullable CompoundTag tag) {
        reset();
        if (tag == null) {
            return;
        }
        if (tag.contains(TAG_WEIGHTS)) {
            CompoundTag wTag = tag.getCompound(TAG_WEIGHTS);
            for (HiveCampaignOperation op : HiveCampaignOperation.values()) {
                if (wTag.contains(op.name())) {
                    float val = wTag.getFloat(op.name());
                    if (Float.isFinite(val)) {
                        this.operationWeights.put(op, Math.max(MIN_WEIGHT, Math.min(MAX_WEIGHT, val)));
                    }
                }
            }
        }
        if (tag.contains(TAG_ACTIVE_OP)) {
            String raw = tag.getString(TAG_ACTIVE_OP);
            for (HiveCampaignOperation op : HiveCampaignOperation.values()) {
                if (op.name().equals(raw)) {
                    this.activeOperation = op;
                    break;
                }
            }
        }
        this.lastDecisionTick = tag.getLong(TAG_LAST_TICK);
        this.completedOps = Math.max(0, tag.getInt(TAG_COMPLETED));
        this.failedOps = Math.max(0, tag.getInt(TAG_FAILED));
        this.htnFeedbackAccepted = Math.max(0, tag.getInt(TAG_HTN_FEEDBACK));
    }
}
