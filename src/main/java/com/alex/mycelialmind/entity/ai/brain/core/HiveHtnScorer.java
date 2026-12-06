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
                score += scoreMethod(m, rootId, safeInputs, weightLookup);
            }
        }
        return score;
    }

    private static float scoreMethod(
            HiveHtnTask.Method m, String rootId, ScoreInputs inputs, Function<String, Float> weightLookup) {
        float learnedWeight = weightLookup.apply(HiveHtnMethodWeights.key(rootId, m.name()));
        float delta = -m.cost() + (learnedWeight - 1.0F) * 0.45F;
        return delta + scoreMethodAxisBonus(m.name(), inputs);
    }

    private static float scoreMethodAxisBonus(String methodName, ScoreInputs inputs) {
        if (methodName.startsWith("dorsal_") || methodName.contains("flank")) {
            return scoreFlankMethod(inputs);
        }
        if (methodName.contains("breach")) {
            return scoreBreachMethod(inputs);
        }
        if (methodName.contains("kite") || methodName.contains("spit")) {
            return scoreKiteMethod(inputs);
        }
        if (methodName.contains("shelter") || methodName.contains("support")) {
            return scoreShelterMethod(inputs);
        }
        if (methodName.contains("direct") || methodName.contains("pressure")) {
            return scorePressureMethod(inputs);
        }
        return 0.0F;
    }

    private static float scoreFlankMethod(ScoreInputs inputs) {
        float delta = "FLANKER".equals(inputs.squadRole()) ? 0.25F : 0.0F;
        delta += axisWeightDelta(inputs.synapticWeights(), HiveSynapticWeights.TacticalAxis.FLANK, 0.25F);
        if ("PINCER_ASSAULT".equals(inputs.campaignOp()) || "PROBE_FEINT".equals(inputs.campaignOp())) {
            delta += 0.20F;
        }
        return delta;
    }

    private static float scoreBreachMethod(ScoreInputs inputs) {
        float delta = "BREACHER".equals(inputs.squadRole()) ? 0.30F : 0.0F;
        delta += axisWeightDelta(inputs.synapticWeights(), HiveSynapticWeights.TacticalAxis.SIEGE, 0.25F);
        if ("PYLON_ATTRITION".equals(inputs.campaignOp())) {
            delta += 0.30F;
        }
        return delta;
    }

    private static float scoreKiteMethod(ScoreInputs inputs) {
        float delta = "RANGED_SUPPORT".equals(inputs.squadRole()) ? 0.25F : 0.0F;
        return delta + axisWeightDelta(inputs.synapticWeights(), HiveSynapticWeights.TacticalAxis.KITING, 0.25F);
    }

    private static float scoreShelterMethod(ScoreInputs inputs) {
        float delta = axisWeightDelta(inputs.synapticWeights(), HiveSynapticWeights.TacticalAxis.SHELTER, 0.25F);
        if ("SYNAPTIC_CONSOLIDATION".equals(inputs.campaignOp())) {
            delta += 0.25F;
        }
        return delta + Math.max(0.0F, inputs.traumaRisk()) * 0.30F;
    }

    private static float scorePressureMethod(ScoreInputs inputs) {
        float delta = "VANGUARD".equals(inputs.squadRole()) ? 0.20F : 0.0F;
        delta += axisWeightDelta(inputs.synapticWeights(), HiveSynapticWeights.TacticalAxis.PRESSURE, 0.20F);
        return delta - Math.max(0.0F, inputs.traumaRisk()) * 0.20F;
    }

    private static float axisWeightDelta(
            @Nullable HiveSynapticWeights weights, HiveSynapticWeights.TacticalAxis axis, float scale) {
        return weights != null ? (weights.getWeight(axis) - 1.0F) * scale : 0.0F;
    }
}
