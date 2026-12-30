package com.alex.mycelialmind.hive;

import com.alex.mycelialmind.entity.MycelialMob;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrain;
import com.alex.mycelialmind.entity.ai.brain.core.HiveHtnMethodWeights;
import com.alex.mycelialmind.entity.ai.brain.core.HiveSynapticWeights;
import com.alex.mycelialmind.registry.ModEntities;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;

/**
 * Counter-tactical squad composer: picks MycelialMob types that counter the player's
 * dominant StimulusType, modulated by the active HiveDoctrine.
 */
public final class HiveSquadComposer {
    private HiveSquadComposer() {}

    public static StimulusType findDominantStimulus(HiveMindSavedData hive) {
        StimulusType best = StimulusType.MELEE;
        double bestScore = -1.0;
        for (StimulusType type : StimulusType.VALUES) {
            double score = hive.getEffectiveThreatScore(type);
            if (score > bestScore) {
                bestScore = score;
                best = type;
            }
        }
        return best;
    }

    public static List<EntityType<? extends MycelialMob>> composeWaveSquad(
            HiveMindSavedData hive, HiveDoctrine doctrine, int milestone, RandomSource random) {
        return composeWaveSquad(hive, doctrine, milestone, random, HiveBlackboard.PacingPhase.BUILD_UP, 0, false);
    }

    public static List<EntityType<? extends MycelialMob>> composeWaveSquad(
            HiveMindSavedData hive,
            HiveDoctrine doctrine,
            int milestone,
            RandomSource random,
            HiveBlackboard.PacingPhase pacingPhase,
            int symbioticCount,
            boolean fungalTideActive) {
        return composeWaveSquad(
                hive, doctrine, milestone, random, pacingPhase, symbioticCount, fungalTideActive, null, null);
    }

    public static List<EntityType<? extends MycelialMob>> composeWaveSquad(
            HiveMindSavedData hive,
            HiveDoctrine doctrine,
            int milestone,
            RandomSource random,
            HiveBlackboard.PacingPhase pacingPhase,
            int symbioticCount,
            boolean fungalTideActive,
            @javax.annotation.Nullable HiveCampaignDirector.HiveCampaignOperation operation,
            @javax.annotation.Nullable StimulusType predictedStimulus) {
        StimulusType dominant = findDominantStimulus(hive);
        int count =
                switch (milestone) {
                    case 25 -> 3;
                    case 50 -> 4;
                    case 75 -> 5;
                    default -> 6;
                };
        if (doctrine == HiveDoctrine.SIEGE_ASSAULT) {
            count++;
        }
        if (fungalTideActive) {
            count++;
        }
        if (pacingPhase == HiveBlackboard.PacingPhase.RELAXATION && count > 2) {
            count--;
        }

        List<EntityType<? extends MycelialMob>> pool = counterPoolFor(dominant);
        HiveHabitProfile habitProfile = hive.getHabitProfile();
        PlayerHabit dominantHabit = hive.getDominantHabit();
        EntityType<? extends MycelialMob> habitCounter =
                (dominantHabit != null && hive.hasHabitAdaptation(dominantHabit))
                        ? habitCounterFor(dominantHabit)
                        : null;
        PlayerHabit secondaryHabit = dominantHabit != null ? habitProfile.secondaryActiveHabit(dominantHabit) : null;
        EntityType<? extends MycelialMob> secondaryHabitCounter =
                (count >= 4 && secondaryHabit != null && hive.hasHabitAdaptation(secondaryHabit))
                        ? habitCounterFor(secondaryHabit)
                        : null;
        List<EntityType<? extends MycelialMob>> squad = new ArrayList<>(count);
        boolean addedDominantCounter = false;
        boolean addedHabitCounter = habitCounter == null;
        boolean addedSecondaryHabitCounter = secondaryHabitCounter == null || secondaryHabitCounter == habitCounter;
        boolean addedPredictiveCounter = predictedStimulus == null || predictedStimulus == dominant;
        boolean appliedOpSpecialty = operation == null;
        for (int i = 0; i < count; i++) {
            if (i == 0
                    && (doctrine == HiveDoctrine.RECOVERY
                            || operation == HiveCampaignDirector.HiveCampaignOperation.SYNAPTIC_CONSOLIDATION
                            || (symbioticCount > 0 && doctrine != HiveDoctrine.DORMANT))) {
                squad.add(ModEntities.SPORE_ARCHITECT.get());
                if (operation == HiveCampaignDirector.HiveCampaignOperation.SYNAPTIC_CONSOLIDATION) {
                    appliedOpSpecialty = true;
                }
            } else if (i == count - 1 && (doctrine == HiveDoctrine.SIEGE_ASSAULT || fungalTideActive)) {
                squad.add(milestone >= 75 ? ModEntities.COLONY_WARDEN.get() : ModEntities.GOLIATH_CARRIER.get());
            } else if (!appliedOpSpecialty) {
                appliedOpSpecialty = true;
                switch (operation) {
                    case PYLON_ATTRITION -> squad.add(
                            milestone >= 75 ? ModEntities.COLONY_WARDEN.get() : ModEntities.CHITIN_BRUTE.get());
                    case PROBE_FEINT -> squad.add(ModEntities.MYCELIAL_STALKER.get());
                    case PINCER_ASSAULT -> squad.add(ModEntities.BURROWER.get());
                    case SYNAPTIC_CONSOLIDATION -> squad.add(ModEntities.SPORE_ARCHITECT.get());
                }
            } else if (!addedPredictiveCounter) {
                addedPredictiveCounter = true;
                squad.add(counterPoolFor(predictedStimulus).get(0));
            } else if (!addedHabitCounter) {
                addedHabitCounter = true;
                squad.add(habitCounter);
            } else if (!addedSecondaryHabitCounter) {
                addedSecondaryHabitCounter = true;
                squad.add(secondaryHabitCounter);
            } else if (i == 1 && hive.getThreatLevel() >= 50.0 && random.nextFloat() < 0.35F) {
                squad.add(ModEntities.SYNAPTIC_MIMIC.get());
            } else if (!addedDominantCounter) {
                // Keep at least one direct counter in each wave; random pool sampling alone
                // could omit the counter completely, especially in small early waves.
                squad.add(pool.get(0));
                addedDominantCounter = true;
            } else {
                squad.add(pool.get(random.nextInt(pool.size())));
            }
        }
        return squad;
    }

    public static List<EntityType<? extends MycelialMob>> composeIncubatorPair(
            HiveMindSavedData hive, HiveDoctrine doctrine, boolean hasLinks) {
        return composeIncubatorPair(hive, doctrine, hasLinks, null, null);
    }

    public static List<EntityType<? extends MycelialMob>> composeIncubatorPair(
            HiveMindSavedData hive,
            HiveDoctrine doctrine,
            boolean hasLinks,
            @Nullable HiveCampaignDirector.HiveCampaignOperation operation,
            @Nullable StimulusType predictedStimulus) {
        StimulusType dominant = findDominantStimulus(hive);
        List<EntityType<? extends MycelialMob>> pool = counterPoolFor(dominant);
        EntityType<? extends MycelialMob> lead;
        if (doctrine == HiveDoctrine.RECOVERY
                || (hasLinks && operation == HiveCampaignDirector.HiveCampaignOperation.SYNAPTIC_CONSOLIDATION)) {
            lead = ModEntities.SPORE_ARCHITECT.get();
        } else if (hasLinks && operation != null) {
            lead = switch (operation) {
                case PYLON_ATTRITION -> hive.getThreatLevel() >= 75.0
                        ? ModEntities.COLONY_WARDEN.get()
                        : ModEntities.CHITIN_BRUTE.get();
                case PINCER_ASSAULT -> ModEntities.BURROWER.get();
                case PROBE_FEINT -> ModEntities.MYCELIAL_STALKER.get();
                case SYNAPTIC_CONSOLIDATION -> ModEntities.SPORE_ARCHITECT.get();
            };
        } else {
            lead = hive.getThreatLevel() >= 50.0 && hasLinks ? ModEntities.SYNAPTIC_MIMIC.get() : pool.get(0);
        }

        PlayerHabit dominantHabit = hive.getDominantHabit();
        EntityType<? extends MycelialMob> habitCounter =
                (dominantHabit != null && hive.hasHabitAdaptation(dominantHabit))
                        ? habitCounterFor(dominantHabit)
                        : null;
        EntityType<? extends MycelialMob> escort;
        if (predictedStimulus != null) {
            escort = counterPoolFor(predictedStimulus).get(0);
        } else if (habitCounter != null) {
            escort = habitCounter;
        } else if (hasLinks && doctrine == HiveDoctrine.SIEGE_ASSAULT) {
            escort = ModEntities.SYNAPSE_WEAVER.get();
        } else {
            escort = pool.get(Math.min(1, pool.size() - 1));
        }
        return List.of(lead, escort);
    }

    public static boolean applyDeploymentSynapticPriming(
            @Nullable MycelialMob mob,
            boolean networkConnected,
            @Nullable HiveCampaignDirector.HiveCampaignOperation operation,
            @Nullable StimulusType predictedStimulus,
            int predictionOrder,
            @Nullable PlayerHabit dominantHabit,
            boolean poisonedByDeception) {
        return applyDeploymentSynapticPriming(
                mob,
                networkConnected,
                operation,
                predictedStimulus,
                predictionOrder,
                dominantHabit,
                null,
                poisonedByDeception);
    }

    public static boolean applyDeploymentSynapticPriming(
            @Nullable MycelialMob mob,
            boolean networkConnected,
            @Nullable HiveCampaignDirector.HiveCampaignOperation operation,
            @Nullable StimulusType predictedStimulus,
            int predictionOrder,
            @Nullable PlayerHabit dominantHabit,
            @Nullable HiveHabitProfile habitProfile,
            boolean poisonedByDeception) {
        if (mob == null || mob.isBossMob() || mob.isAlliedEscort()) {
            return false;
        }
        HiveBrain<MycelialMob> brain = mob.getHiveBrain();
        return brain != null
                && primeSynapticAndHtnWeights(
                        brain.getSynapticWeights(),
                        brain.getHtnMethodWeights(),
                        networkConnected,
                        operation,
                        predictedStimulus,
                        predictionOrder,
                        dominantHabit,
                        habitProfile,
                        poisonedByDeception);
    }

    /**
     * Pure deterministic priming of initial synaptic and HTN method weights for units deployed
     * from a connected Synaptic Node. Inverted below neutral when Pavlovian FalseEngram
     * deception is active, or skipped when the node is network-isolated.
     */
    public static boolean primeSynapticAndHtnWeights(
            @Nullable HiveSynapticWeights synapticWeights,
            @Nullable HiveHtnMethodWeights methodWeights,
            boolean networkConnected,
            @Nullable HiveCampaignDirector.HiveCampaignOperation operation,
            @Nullable StimulusType predictedStimulus,
            int predictionOrder,
            @Nullable PlayerHabit dominantHabit,
            boolean poisonedByDeception) {
        return primeSynapticAndHtnWeights(
                synapticWeights,
                methodWeights,
                networkConnected,
                operation,
                predictedStimulus,
                predictionOrder,
                dominantHabit,
                null,
                poisonedByDeception);
    }

    public static boolean primeSynapticAndHtnWeights(
            @Nullable HiveSynapticWeights synapticWeights,
            @Nullable HiveHtnMethodWeights methodWeights,
            boolean networkConnected,
            @Nullable HiveCampaignDirector.HiveCampaignOperation operation,
            @Nullable StimulusType predictedStimulus,
            int predictionOrder,
            @Nullable PlayerHabit dominantHabit,
            @Nullable HiveHabitProfile habitProfile,
            boolean poisonedByDeception) {
        if (!networkConnected || synapticWeights == null || methodWeights == null) {
            return false;
        }
        float axisDelta = predictionOrder >= 2 ? 0.34F : 0.22F;
        float htnDelta = predictionOrder >= 2 ? 0.28F : 0.18F;
        if (poisonedByDeception) {
            axisDelta = -axisDelta;
            htnDelta = -htnDelta;
        }

        if (operation != null) {
            switch (operation) {
                case PINCER_ASSAULT -> {
                    shiftSynapticAxis(synapticWeights, HiveSynapticWeights.TacticalAxis.FLANK, axisDelta);
                    shiftHtnMethod(methodWeights, "PREPARE_AMBUSH:dorsal_pincer", htnDelta);
                }
                case PYLON_ATTRITION -> {
                    shiftSynapticAxis(synapticWeights, HiveSynapticWeights.TacticalAxis.SIEGE, axisDelta);
                    shiftHtnMethod(methodWeights, "ASSAULT_REFUGE:shield_breach", htnDelta);
                }
                case SYNAPTIC_CONSOLIDATION -> {
                    shiftSynapticAxis(synapticWeights, HiveSynapticWeights.TacticalAxis.SHELTER, axisDelta);
                    shiftHtnMethod(methodWeights, "REGROUP_RECOVERY:node_anchor", htnDelta);
                }
                case PROBE_FEINT -> {
                    shiftSynapticAxis(synapticWeights, HiveSynapticWeights.TacticalAxis.PRESSURE, axisDelta);
                    shiftHtnMethod(methodWeights, "HUNT_PLAYER:flank_strike", htnDelta);
                }
            }
        }
        if (predictedStimulus == StimulusType.PROJECTILE || predictedStimulus == StimulusType.MAGIC) {
            shiftSynapticAxis(synapticWeights, HiveSynapticWeights.TacticalAxis.FLANK, axisDelta * 0.75F);
        } else if (predictedStimulus == StimulusType.MELEE) {
            shiftSynapticAxis(synapticWeights, HiveSynapticWeights.TacticalAxis.KITING, axisDelta * 0.75F);
        }
        float shieldW = habitProfile != null
                ? habitProfile.weight(PlayerHabit.SHIELD_TURTLE)
                : (dominantHabit == PlayerHabit.SHIELD_TURTLE ? 0.65F : 0.0F);
        float aerialW = habitProfile != null
                ? habitProfile.weight(PlayerHabit.AERIAL_KITER)
                : (dominantHabit == PlayerHabit.AERIAL_KITER ? 0.65F : 0.0F);
        float trapW = habitProfile != null
                ? habitProfile.weight(PlayerHabit.TRAP_ENGINEER)
                : (dominantHabit == PlayerHabit.TRAP_ENGINEER ? 0.65F : 0.0F);
        if (shieldW >= HiveHabitProfile.ACTIVE_WEIGHT_THRESHOLD) {
            shiftSynapticAxis(
                    synapticWeights,
                    HiveSynapticWeights.TacticalAxis.FLANK,
                    axisDelta * 0.60F * Math.max(0.5F, shieldW));
            shiftHtnMethod(methodWeights, "ASSAULT_REFUGE:shield_breach", htnDelta * 0.60F * shieldW);
        }
        if (trapW >= HiveHabitProfile.ACTIVE_WEIGHT_THRESHOLD) {
            shiftSynapticAxis(
                    synapticWeights, HiveSynapticWeights.TacticalAxis.FLANK, axisDelta * 0.55F * Math.max(0.5F, trapW));
            shiftHtnMethod(methodWeights, "PREPARE_AMBUSH:stealth_flank_ambush", htnDelta * 0.60F * trapW);
        }
        if (aerialW >= HiveHabitProfile.ACTIVE_WEIGHT_THRESHOLD) {
            shiftSynapticAxis(
                    synapticWeights,
                    HiveSynapticWeights.TacticalAxis.KITING,
                    axisDelta * 0.65F * Math.max(0.5F, aerialW));
            shiftHtnMethod(methodWeights, "HUNT_PLAYER:aerial_intercept", htnDelta * 0.70F * aerialW);
        }
        return true;
    }

    private static void shiftSynapticAxis(
            HiveSynapticWeights weights, HiveSynapticWeights.TacticalAxis axis, float delta) {
        weights.setWeight(axis, weights.getWeight(axis) + delta);
    }

    private static void shiftHtnMethod(HiveHtnMethodWeights weights, String key, float delta) {
        if (delta >= 0.0F) {
            weights.reinforce(key, delta);
        } else {
            weights.penalize(key, -delta);
        }
    }

    private static List<EntityType<? extends MycelialMob>> counterPoolFor(StimulusType dominant) {
        return switch (dominant) {
            case MELEE -> List.of(
                    ModEntities.ACID_SPITTER.get(), ModEntities.MYCELIAL_STALKER.get(), ModEntities.PYRO_SHROOM.get());
            case PROJECTILE -> List.of(
                    ModEntities.CHITIN_BRUTE.get(), ModEntities.BURROWER.get(), ModEntities.MYCELIAL_STALKER.get());
            case FIRE -> List.of(
                    ModEntities.PYRO_SHROOM.get(), ModEntities.COLONY_WARDEN.get(), ModEntities.ACID_SPITTER.get());
            case EXPLOSION -> List.of(
                    ModEntities.GOLIATH_CARRIER.get(), ModEntities.SPORELING.get(), ModEntities.BURROWER.get());
            case MAGIC -> List.of(
                    ModEntities.SYNAPSE_WEAVER.get(), ModEntities.LEECH_PARASITE.get(), ModEntities.ACID_SPITTER.get());
        };
    }

    @javax.annotation.Nullable
    private static EntityType<? extends MycelialMob> habitCounterFor(PlayerHabit habit) {
        return switch (habit) {
            case SHIELD_TURTLE -> ModEntities.CHITIN_BRUTE.get();
            case AERIAL_KITER -> ModEntities.SPORE_RAPTOR.get();
            case TRAP_ENGINEER -> ModEntities.PYRO_SHROOM.get();
            case HIGH_MOBILITY -> ModEntities.MYCELIAL_STALKER.get();
            case BASTION_BUILDER -> ModEntities.BURROWER.get();
            case COMBAT_MEDIC -> ModEntities.SPORE_ARCHITECT.get();
            case SHADOW_INFILTRATOR -> ModEntities.SYNAPSE_WEAVER.get();
        };
    }
}
