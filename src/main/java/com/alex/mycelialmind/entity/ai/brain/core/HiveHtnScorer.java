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
            float traumaRisk,
            boolean cognitiveShock,
            String dominantHabit,
            int predictionOrder,
            String predictedStimulus,
            float shieldWeight,
            float aerialWeight,
            float trapWeight) {
        public static final ScoreInputs EMPTY =
                new ScoreInputs(null, null, "", "", 0.0F, false, "", 0, "", 0.0F, 0.0F, 0.0F);

        public ScoreInputs(
                @Nullable HiveSynapticWeights synapticWeights,
                @Nullable HiveHtnMethodWeights methodWeights,
                String campaignOp,
                String squadRole,
                float traumaRisk) {
            this(synapticWeights, methodWeights, campaignOp, squadRole, traumaRisk, false, "", 0, "", 0.0F, 0.0F, 0.0F);
        }

        public ScoreInputs(
                @Nullable HiveSynapticWeights synapticWeights,
                @Nullable HiveHtnMethodWeights methodWeights,
                String campaignOp,
                String squadRole,
                float traumaRisk,
                boolean cognitiveShock,
                String dominantHabit,
                int predictionOrder,
                String predictedStimulus) {
            this(
                    synapticWeights,
                    methodWeights,
                    campaignOp,
                    squadRole,
                    traumaRisk,
                    cognitiveShock,
                    dominantHabit,
                    predictionOrder,
                    predictedStimulus,
                    0.0F,
                    0.0F,
                    0.0F);
        }
    }

    static HiveHtnScorer weighted(
            @Nullable HiveSynapticWeights synapticWeights, @Nullable HiveHtnMethodWeights methodWeights) {
        return (primitives, methods, rootId, state) -> {
            String op = state != null ? state.getString(HiveHtnWorldState.KEY_CAMPAIGN_OP, "") : "";
            String role = state != null ? state.getString(HiveHtnWorldState.KEY_SQUAD_ROLE, "") : "";
            float trauma = state != null ? state.getFloat(HiveHtnWorldState.KEY_TRAUMA, 0.0F) : 0.0F;
            boolean shock = state != null && state.getBool(HiveHtnWorldState.KEY_COGNITIVE_SHOCK);
            String habit = state != null ? state.getString(HiveHtnWorldState.KEY_DOMINANT_HABIT, "") : "";
            int predOrder = state != null ? state.getInt(HiveHtnWorldState.KEY_PREDICTION_ORDER, 0) : 0;
            String predStim = state != null ? state.getString(HiveHtnWorldState.KEY_PREDICTED_STIMULUS, "") : "";
            float shieldW = state != null ? state.getFloat(HiveHtnWorldState.KEY_HABIT_SHIELD, 0.0F) : 0.0F;
            float aerialW = state != null ? state.getFloat(HiveHtnWorldState.KEY_HABIT_AERIAL, 0.0F) : 0.0F;
            float trapW = state != null ? state.getFloat(HiveHtnWorldState.KEY_HABIT_TRAP, 0.0F) : 0.0F;
            return scorePlan(
                    primitives,
                    methods,
                    rootId,
                    state,
                    new ScoreInputs(
                            synapticWeights,
                            methodWeights,
                            op,
                            role,
                            trauma,
                            shock,
                            habit,
                            predOrder,
                            predStim,
                            shieldW,
                            aerialW,
                            trapW));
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
        delta += scoreCognitiveAndHabitBias(m.name(), inputs);
        return delta + scoreMethodAxisBonus(m.name(), inputs);
    }

    private static float scoreCognitiveAndHabitBias(String methodName, ScoreInputs inputs) {
        float delta = 0.0F;
        if (inputs.cognitiveShock()) {
            if (methodName.contains("solo_") || methodName.contains("cover_fallback")) {
                delta += 0.20F;
            } else if (methodName.contains("coordinated")
                    || methodName.contains("ambush")
                    || methodName.contains("shield_breach")) {
                delta -= 0.25F;
            }
        }
        String habit = inputs.dominantHabit();
        float shieldW =
                inputs.shieldWeight() > 0.0F ? inputs.shieldWeight() : ("SHIELD_TURTLE".equals(habit) ? 0.65F : 0.0F);
        float aerialW =
                inputs.aerialWeight() > 0.0F ? inputs.aerialWeight() : ("AERIAL_KITER".equals(habit) ? 0.65F : 0.0F);
        float trapW = inputs.trapWeight() > 0.0F ? inputs.trapWeight() : ("TRAP_ENGINEER".equals(habit) ? 0.65F : 0.0F);

        if (shieldW > 0.0F) {
            if (methodName.contains("flank") || methodName.contains("breach") || methodName.startsWith("dorsal_")) {
                delta += 0.32F * shieldW;
            } else if (methodName.contains("direct") || methodName.contains("pressure")) {
                delta -= 0.18F * shieldW;
            }
        }
        if (aerialW > 0.0F
                && (methodName.contains("aerial_intercept")
                        || methodName.contains("kite")
                        || methodName.contains("spit")
                        || methodName.contains("tunnel")
                        || methodName.contains("shelter"))) {
            delta += 0.35F * aerialW;
        }
        if (trapW > 0.0F) {
            if (methodName.contains("flank")
                    || methodName.contains("probe")
                    || methodName.contains("tunnel")
                    || methodName.contains("breach")) {
                delta += 0.30F * trapW;
            } else if (methodName.contains("direct") || methodName.contains("pressure")) {
                delta -= 0.25F * trapW * inputs.traumaRisk();
            }
        }
        if (inputs.predictionOrder() >= 2
                && ("projectile".equals(inputs.predictedStimulus()) || "magic".equals(inputs.predictedStimulus()))
                && (methodName.contains("flank")
                        || methodName.contains("cover")
                        || methodName.startsWith("dorsal_")
                        || methodName.contains("tunnel"))) {
            delta += 0.18F;
        }
        return delta;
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
