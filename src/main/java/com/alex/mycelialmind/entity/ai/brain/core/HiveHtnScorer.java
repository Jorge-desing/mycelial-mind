package com.alex.mycelialmind.entity.ai.brain.core;

import java.util.List;
import java.util.function.Function;
import javax.annotation.Nullable;

/**
 * Utility-and-cost scorer evaluating candidate HTN decompositions using primitive utilities,
 * primitive/method costs, entity synaptic/method weights, campaign operation alignment,
 * squad tactical role, and spatial trauma risk.
 */
@FunctionalInterface
public interface HiveHtnScorer {
    HiveHtnScorer NEUTRAL = (primitives, methods, rootId, initialState) -> {
        float total = 0.0F;
        if (primitives != null) {
            for (HiveHtnTask.Primitive p : primitives) {
                total += p.evaluateUtility(initialState) - p.baseCost();
            }
        }
        if (methods != null) {
            for (HiveHtnTask.Method m : methods) {
                total -= m.cost();
            }
        }
        return total;
    };

    float score(
            List<HiveHtnTask.Primitive> primitives,
            List<HiveHtnTask.Method> methods,
            String rootId,
            HiveHtnWorldState initialState);

    record ScoreInputs(
            @Nullable HiveSynapticWeights synapticWeights,
            @Nullable HiveHtnMethodWeights methodWeights,
            String campaignOp,
            String squadRole,
            float traumaRisk) {
        public static final ScoreInputs EMPTY = new ScoreInputs(null, null, "", "", 0.0F);
    }

    static HiveHtnScorer weighted(
            @Nullable HiveSynapticWeights synapticWeights, @Nullable HiveHtnMethodWeights methodWeights) {
        return (primitives, methods, rootId, state) -> {
            String op = state != null ? state.getString(HiveHtnWorldState.KEY_CAMPAIGN_OP, "") : "";
            String role = state != null ? state.getString(HiveHtnWorldState.KEY_SQUAD_ROLE, "") : "";
            float trauma = state != null ? state.getFloat(HiveHtnWorldState.KEY_TRAUMA, 0.0F) : 0.0F;
            return scorePlan(
                    primitives,
                    methods,
                    rootId,
                    state,
                    new ScoreInputs(synapticWeights, methodWeights, op, role, trauma));
        };
    }

    static float scorePlan(
            @Nullable List<HiveHtnTask.Primitive> primitives,
            @Nullable List<HiveHtnTask.Method> methods,
            String rootId,
            @Nullable HiveHtnWorldState state,
            @Nullable ScoreInputs inputs) {
        ScoreInputs safeInputs = inputs != null ? inputs : ScoreInputs.EMPTY;
        float score = 0.0F;

        if (primitives != null) {
            for (HiveHtnTask.Primitive p : primitives) {
                score += p.evaluateUtility(state) - p.baseCost();
            }
        }
        if (methods != null) {
            Function<String, Float> weightLookup = safeInputs.methodWeights() != null
                    ? k -> safeInputs.methodWeights().getWeight(k)
                    : k -> 1.0F;
            for (HiveHtnTask.Method m : methods) {
                float learnedWeight = weightLookup.apply(HiveHtnMethodWeights.key(rootId, m.name()));
                score -= m.cost();
                score += (learnedWeight - 1.0F) * 0.45F;
                if (m.name().startsWith("dorsal_") || m.name().contains("flank")) {
                    if ("FLANKER".equals(safeInputs.squadRole())) {
                        score += 0.25F;
                    }
                    if (safeInputs.synapticWeights() != null) {
                        score += (safeInputs.synapticWeights().getWeight(HiveSynapticWeights.TacticalAxis.FLANK) - 1.0F)
                                * 0.25F;
                    }
                    if ("PINCER_ASSAULT".equals(safeInputs.campaignOp())
                            || "PROBE_FEINT".equals(safeInputs.campaignOp())) {
                        score += 0.20F;
                    }
                } else if (m.name().contains("breach")) {
                    if ("BREACHER".equals(safeInputs.squadRole())) {
                        score += 0.30F;
                    }
                    if (safeInputs.synapticWeights() != null) {
                        score += (safeInputs.synapticWeights().getWeight(HiveSynapticWeights.TacticalAxis.SIEGE) - 1.0F)
                                * 0.25F;
                    }
                    if ("PYLON_ATTRITION".equals(safeInputs.campaignOp())) {
                        score += 0.30F;
                    }
                } else if (m.name().contains("kite") || m.name().contains("spit")) {
                    if ("RANGED_SUPPORT".equals(safeInputs.squadRole())) {
                        score += 0.25F;
                    }
                    if (safeInputs.synapticWeights() != null) {
                        score +=
                                (safeInputs.synapticWeights().getWeight(HiveSynapticWeights.TacticalAxis.KITING) - 1.0F)
                                        * 0.25F;
                    }
                } else if (m.name().contains("shelter") || m.name().contains("support")) {
                    if (safeInputs.synapticWeights() != null) {
                        score += (safeInputs.synapticWeights().getWeight(HiveSynapticWeights.TacticalAxis.SHELTER)
                                        - 1.0F)
                                * 0.25F;
                    }
                    if ("SYNAPTIC_CONSOLIDATION".equals(safeInputs.campaignOp())) {
                        score += 0.25F;
                    }
                    score += Math.max(0.0F, safeInputs.traumaRisk()) * 0.30F;
                } else if (m.name().contains("direct") || m.name().contains("pressure")) {
                    if ("VANGUARD".equals(safeInputs.squadRole())) {
                        score += 0.20F;
                    }
                    if (safeInputs.synapticWeights() != null) {
                        score += (safeInputs.synapticWeights().getWeight(HiveSynapticWeights.TacticalAxis.PRESSURE)
                                        - 1.0F)
                                * 0.20F;
                    }
                    score -= Math.max(0.0F, safeInputs.traumaRisk()) * 0.20F;
                }
            }
        }
        return score;
    }
}
