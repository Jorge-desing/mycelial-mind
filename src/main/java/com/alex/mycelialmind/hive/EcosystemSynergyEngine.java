package com.alex.mycelialmind.hive;

import com.alex.mycelialmind.diplomacy.PlayerDiplomacyData;
import com.alex.mycelialmind.hive.PostMatriarchExpeditionRules.ExpeditionDimensionHazard;
import com.alex.mycelialmind.symbiosis.SymbioticMutagen;

/**
 * Pure common-safe rules for cross-subsystem ecological synergies:
 * <ul>
 *   <li>Sinkhole Sap / Resonant Elixir infusion into reclaimed enclaves and Sovereign Nexuses (cooldown-bounded).</li>
 *   <li>Chemical Strain Diplomacy mediation &amp; high-risk hostility multipliers on Living Enclave Sieges.</li>
 *   <li>Asymmetric Symbiotic Mutagen trade-offs across interdimensional expedition hazards.</li>
 *   <li>Contextual dimensional expedition/siege loot tiers and Act 1 early-wave pacing calibration.</li>
 * </ul>
 */
public final class EcosystemSynergyEngine {
    public static final long SAP_INFUSION_COOLDOWN_TICKS = 1200L;
    public static final int ROOT_SAP_ENCLAVE_STABILITY = 12;
    public static final int RESONANT_ELIXIR_ENCLAVE_STABILITY = 20;
    public static final double ROOT_SAP_HOMEOSTASIS_CALM = 6.0D;
    public static final double RESONANT_ELIXIR_HOMEOSTASIS_CALM = 12.0D;

    public static final int ROOT_SAP_NEXUS_BIOMASS = 6;
    public static final int RESONANT_ELIXIR_NEXUS_BIOMASS = 14;
    public static final float ROOT_SAP_WORKER_NUTRITION = 20.0F;
    public static final float RESONANT_ELIXIR_WORKER_NUTRITION = 35.0F;
    public static final float ROOT_SAP_WORKER_FATIGUE_RELIEF = 18.0F;
    public static final float RESONANT_ELIXIR_WORKER_FATIGUE_RELIEF = 35.0F;
    public static final float ROOT_SAP_WORKER_MORALE = 8.0F;
    public static final float RESONANT_ELIXIR_WORKER_MORALE = 15.0F;

    public static final long TRUCE_NEXUS_COOLDOWN_TICKS = 2400L;
    public static final double TRUCE_NEXUS_THREAT_CALM = 4.0D;
    public static final float TRUCE_NEXUS_MORALE_BOOST = 10.0F;

    public static final double DIPLOMACY_ALLIED_PROMO_DELTA = -0.08D;
    public static final double DIPLOMACY_HOSTILE_PROMO_DELTA = 0.08D;
    public static final int DIPLOMACY_ALLIED_REPEL_BONUS = 4;

    public static final double ACT1_FIRST_WAVE_PROMO_CAP = 0.15D;
    public static final double ACT2_SECOND_WAVE_PROMO_CAP = 0.35D;

    public static final double DECEPTION_SIEGE_PROMO_REDUCTION = -0.08D;
    public static final int DECEPTION_INITIAL_DESYNC_TICKS = 60;
    public static final double DECEPTION_HOMEOSTASIS_BACKLASH_THRESHOLD = 60.0D;
    public static final double DECEPTION_BACKLASH_HOMEOSTASIS_STRESS = 6.0D;
    public static final float DECEPTION_BACKLASH_SPORE_SURGE = 4.0F;

    public static final double CHIMERA_FIELD_RADIUS = 24.0D;
    public static final int CHIMERA_SIEGE_REPEL_STABILITY_BONUS = 6;
    public static final double CHIMERA_EXPEDITION_HOMEOSTASIS_CALM = 4.0D;
    public static final float CHIMERA_COMPLETION_HEAL = 6.0F;
    public static final int CHIMERA_COMPLETION_REGEN_TICKS = 120;
    public static final float CHIMERA_SIGNATURE_SPORE_SURGE = 4.0F;

    public static final long DIALECT_SIEGE_DISRUPTION_COOLDOWN_TICKS = 600L;
    public static final double DIALECT_SIEGE_DISRUPTION_RADIUS = 24.0D;
    public static final int DIALECT_SIEGE_DESYNC_TICKS = 80;

    public record DeceptionSiegeModifiers(
            double elitePromotionDelta,
            int initialDesyncTicks,
            boolean triggersCognitiveBacklash
    ) {
        public static final DeceptionSiegeModifiers NONE = new DeceptionSiegeModifiers(0.0D, 0, false);
    }

    public record DiplomacySiegeModifiers(
            double elitePromotionDelta,
            int repelStabilityBonus,
            boolean hostileLootBonus
    ) {
        public static final DiplomacySiegeModifiers NEUTRAL = new DiplomacySiegeModifiers(0.0D, 0, false);
    }

    public record MutagenExpeditionModifiers(
            double elitePromotionDelta,
            int repelStabilityBonus,
            double completionThreatCalm
    ) {
        public static final MutagenExpeditionModifiers NONE = new MutagenExpeditionModifiers(0.0D, 0, 0.0D);
    }

    public enum DimensionalRewardTier {
        CORE_SAMPLE,
        OVERWORLD_SAP,
        NETHER_RESIN,
        END_SYNAPSE
    }

    private EcosystemSynergyEngine() {
    }

    public static boolean canApplyInfusion(long lastInfusedTick, long now, long cooldownTicks) {
        if (cooldownTicks <= 0L || lastInfusedTick <= 0L) {
            return true;
        }
        return (now - lastInfusedTick) >= cooldownTicks;
    }

    public static int computeMutagenBit(SymbioticMutagen mutagen) {
        return mutagen == null ? 0 : (1 << mutagen.ordinal());
    }

    public static DiplomacySiegeModifiers computeDiplomacySiegeModifiers(int amberRep, int crimsonRep) {
        double promoDelta = 0.0D;
        int repelBonus = 0;

        if (amberRep >= PlayerDiplomacyData.ALLIED_THRESHOLD) {
            promoDelta += DIPLOMACY_ALLIED_PROMO_DELTA;
            repelBonus += DIPLOMACY_ALLIED_REPEL_BONUS;
        } else if (amberRep <= PlayerDiplomacyData.HOSTILE_THRESHOLD) {
            promoDelta += DIPLOMACY_HOSTILE_PROMO_DELTA;
        }

        if (crimsonRep >= PlayerDiplomacyData.ALLIED_THRESHOLD) {
            promoDelta += DIPLOMACY_ALLIED_PROMO_DELTA;
            repelBonus += DIPLOMACY_ALLIED_REPEL_BONUS;
        } else if (crimsonRep <= PlayerDiplomacyData.HOSTILE_THRESHOLD) {
            promoDelta += DIPLOMACY_HOSTILE_PROMO_DELTA;
        }

        boolean hostileLootBonus = amberRep <= PlayerDiplomacyData.HOSTILE_THRESHOLD
                && crimsonRep <= PlayerDiplomacyData.HOSTILE_THRESHOLD;
        double clampedPromo = clamp(promoDelta, -0.16D, 0.16D);
        return new DiplomacySiegeModifiers(clampedPromo, repelBonus, hostileLootBonus);
    }

    public static MutagenExpeditionModifiers computeMutagenExpeditionModifiers(
            int equippedMutagenMask,
            ExpeditionDimensionHazard hazard
    ) {
        if (equippedMutagenMask == 0 || hazard == null) {
            return MutagenExpeditionModifiers.NONE;
        }
        boolean hasThorns = (equippedMutagenMask & computeMutagenBit(SymbioticMutagen.CHITIN_THORNS)) != 0;
        boolean hasKinetic = (equippedMutagenMask & computeMutagenBit(SymbioticMutagen.KINETIC_STRAFE)) != 0;
        boolean hasPyro = (equippedMutagenMask & computeMutagenBit(SymbioticMutagen.PYRO_GLAND)) != 0;
        boolean hasBlast = (equippedMutagenMask & computeMutagenBit(SymbioticMutagen.BLAST_CARAPACE)) != 0;
        boolean hasArcane = (equippedMutagenMask & computeMutagenBit(SymbioticMutagen.ARCANE_SYNAPSE)) != 0;

        double promoDelta = 0.0D;
        int repelBonus = 0;
        double threatCalm = 0.0D;

        switch (hazard) {
            case CORE_HOMEOSTASIS -> {
                if (hasThorns || hasBlast) {
                    promoDelta -= 0.05D;
                    repelBonus += 4;
                }
                if (hasKinetic) {
                    promoDelta += 0.04D;
                }
            }
            case BREACH_CONTAGION -> {
                if (hasKinetic) {
                    promoDelta -= 0.05D;
                    threatCalm += 2.0D;
                }
                if (hasThorns || hasBlast) {
                    promoDelta += 0.04D;
                }
            }
            case THERMAL_CORROSION -> {
                if (hasPyro) {
                    promoDelta -= 0.06D;
                    repelBonus += 4;
                }
                if (hasArcane) {
                    promoDelta += 0.06D;
                }
            }
            case VOID_DESYNC -> {
                if (hasArcane) {
                    promoDelta -= 0.06D;
                    threatCalm += 3.0D;
                }
                if (hasPyro) {
                    promoDelta += 0.06D;
                }
            }
        }

        return new MutagenExpeditionModifiers(
                clamp(promoDelta, -0.15D, 0.15D),
                Math.max(0, Math.min(8, repelBonus)),
                clamp(threatCalm, 0.0D, 6.0D)
        );
    }

    public static DimensionalRewardTier rewardTierForHazard(ExpeditionDimensionHazard hazard) {
        if (hazard == null) {
            return DimensionalRewardTier.CORE_SAMPLE;
        }
        return switch (hazard) {
            case CORE_HOMEOSTASIS -> DimensionalRewardTier.CORE_SAMPLE;
            case BREACH_CONTAGION -> DimensionalRewardTier.OVERWORLD_SAP;
            case THERMAL_CORROSION -> DimensionalRewardTier.NETHER_RESIN;
            case VOID_DESYNC -> DimensionalRewardTier.END_SYNAPSE;
        };
    }

    public static int computeContextualLootCount(boolean isSiege, boolean directiveOrHostileBonus) {
        return directiveOrHostileBonus ? 2 : 1;
    }

    public static double calibrateWavePromotionChance(double rawPromoChance, int milestone, boolean cycleActive) {
        return calibrateWavePromotionChance(rawPromoChance, milestone, cycleActive, false);
    }

    public static double calibrateWavePromotionChance(
            double rawPromoChance,
            int milestone,
            boolean cycleActive,
            boolean fungalTideActive
    ) {
        if (!Double.isFinite(rawPromoChance) || rawPromoChance <= 0.0D) {
            return 0.0D;
        }
        double clamped = Math.min(0.95D, rawPromoChance);
        if (!cycleActive) {
            if (milestone == 25) {
                return Math.min(ACT1_FIRST_WAVE_PROMO_CAP, clamped);
            }
            if (milestone == 50 && !fungalTideActive) {
                return Math.min(ACT2_SECOND_WAVE_PROMO_CAP, clamped);
            }
        }
        return clamped;
    }

    public static DeceptionSiegeModifiers computeDeceptionSiegeModifiers(
            boolean deceptionActive,
            double localHomeostasisStress
    ) {
        if (!deceptionActive) {
            return DeceptionSiegeModifiers.NONE;
        }
        boolean backlash = Double.isFinite(localHomeostasisStress)
                && localHomeostasisStress >= DECEPTION_HOMEOSTASIS_BACKLASH_THRESHOLD;
        return new DeceptionSiegeModifiers(DECEPTION_SIEGE_PROMO_REDUCTION, DECEPTION_INITIAL_DESYNC_TICKS, backlash);
    }

    public static boolean canDisruptSiegeByDialect(
            boolean acousticCautionActive,
            long lastDisruptionTick,
            long now
    ) {
        if (acousticCautionActive) {
            return false;
        }
        return canApplyInfusion(lastDisruptionTick, now, DIALECT_SIEGE_DISRUPTION_COOLDOWN_TICKS);
    }

    public static boolean shouldGrantBehemothTacticalBonus(
            boolean recentlyHitByRealPlayer,
            boolean peaceful,
            boolean deceptionActive,
            boolean cauterizedScar
    ) {
        return recentlyHitByRealPlayer && !peaceful && (deceptionActive || cauterizedScar);
    }

    public static boolean shouldGrantRootKeeperPurifiedBonus(
            boolean recentlyHitByRealPlayer,
            boolean peaceful,
            boolean inPurifiedZone,
            boolean cauterizedScar
    ) {
        return recentlyHitByRealPlayer && !peaceful && (inPurifiedZone || cauterizedScar);
    }

    private static double clamp(double value, double min, double max) {
        if (!Double.isFinite(value)) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }
}
