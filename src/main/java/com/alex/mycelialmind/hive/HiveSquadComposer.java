package com.alex.mycelialmind.hive;

import com.alex.mycelialmind.entity.MycelialMob;
import com.alex.mycelialmind.registry.ModEntities;
import java.util.ArrayList;
import java.util.List;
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
        PlayerHabit dominantHabit = hive.getDominantHabit();
        EntityType<? extends MycelialMob> habitCounter =
                (dominantHabit != null && hive.hasHabitAdaptation(dominantHabit))
                        ? habitCounterFor(dominantHabit)
                        : null;
        List<EntityType<? extends MycelialMob>> squad = new ArrayList<>(count);
        boolean addedDominantCounter = false;
        boolean addedHabitCounter = habitCounter == null;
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
        StimulusType dominant = findDominantStimulus(hive);
        List<EntityType<? extends MycelialMob>> pool = counterPoolFor(dominant);
        EntityType<? extends MycelialMob> lead = doctrine == HiveDoctrine.RECOVERY
                ? ModEntities.SPORE_ARCHITECT.get()
                : (hive.getThreatLevel() >= 50.0 && hasLinks ? ModEntities.SYNAPTIC_MIMIC.get() : pool.get(0));
        EntityType<? extends MycelialMob> escort = hasLinks && doctrine == HiveDoctrine.SIEGE_ASSAULT
                ? ModEntities.SYNAPSE_WEAVER.get()
                : pool.get(Math.min(1, pool.size() - 1));
        return List.of(lead, escort);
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
            case AERIAL_KITER -> ModEntities.ACID_SPITTER.get();
            case TRAP_ENGINEER -> ModEntities.PYRO_SHROOM.get();
            case HIGH_MOBILITY -> ModEntities.MYCELIAL_STALKER.get();
            case BASTION_BUILDER -> ModEntities.BURROWER.get();
            case COMBAT_MEDIC -> ModEntities.SPORE_ARCHITECT.get();
            case SHADOW_INFILTRATOR -> ModEntities.SYNAPSE_WEAVER.get();
        };
    }
}
