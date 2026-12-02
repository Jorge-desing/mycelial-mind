package com.alex.mycelialmind.colony;

import com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity;
import com.alex.mycelialmind.registry.ModAttachments;
import com.alex.mycelialmind.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Coordinates Symbiosis and Sovereign Colony territory without allowing negative-threat farming:
 * while standing inside an active, non-cautious Sovereign Colony, biological pheromone overlap
 * halves the Hive threat multiplier excess caused by equipped Symbiosis mutagens (>= 1.0x always).
 * Violent Counter-Adaptation breaks or hostile node destruction within the colony trigger temporary
 * Acoustic Caution (240 ticks), suspending the dampening bonus.
 */
public final class ColonySymbioticResonance {
    public static final double SYMBIOTIC_DAMPEN_FACTOR = 0.50D;
    public static final int ACOUSTIC_CAUTION_TICKS = 240;
    public static final int RESONANCE_CUE_COOLDOWN_TICKS = 100;

    private static final Map<ResourceKey<Level>, Map<UUID, Long>> CAUTION_UNTIL = new ConcurrentHashMap<>();
    private static final Map<ResourceKey<Level>, Map<UUID, Long>> LAST_CUE_TICK = new ConcurrentHashMap<>();

    private ColonySymbioticResonance() {
    }

    /**
     * Pure calculation returning the effective Hive threat multiplier (>= 1.0).
     */
    public static double computeResonantThreatAmplifier(
            double baseAmplifier,
            boolean inActiveColony,
            boolean acousticCautionActive
    ) {
        double clampedBase = Math.max(1.0D, baseAmplifier);
        if (!inActiveColony || acousticCautionActive || clampedBase <= 1.0D) {
            return clampedBase;
        }
        return 1.0D + (clampedBase - 1.0D) * SYMBIOTIC_DAMPEN_FACTOR;
    }

    public static void recordAcousticCaution(ServerLevel level, SovereignColonyData colony, long nowTick) {
        if (level == null || colony == null) {
            return;
        }
        CAUTION_UNTIL
                .computeIfAbsent(level.dimension(), ignored -> new ConcurrentHashMap<>())
                .put(colony.getColonyId(), nowTick + ACOUSTIC_CAUTION_TICKS);
    }

    public static boolean isAcousticCautionActive(ServerLevel level, SovereignColonyData colony, long nowTick) {
        if (level == null || colony == null) {
            return false;
        }
        Map<UUID, Long> perDim = CAUTION_UNTIL.get(level.dimension());
        if (perDim == null) {
            return false;
        }
        Long until = perDim.get(colony.getColonyId());
        if (until == null) {
            return false;
        }
        if (nowTick >= until) {
            perDim.remove(colony.getColonyId(), until);
            return false;
        }
        return true;
    }

    public static int getCautionRemainingSeconds(ServerLevel level, SovereignColonyData colony, long nowTick) {
        if (level == null || colony == null) {
            return 0;
        }
        Map<UUID, Long> perDim = CAUTION_UNTIL.get(level.dimension());
        if (perDim == null) {
            return 0;
        }
        Long until = perDim.get(colony.getColonyId());
        if (until == null || nowTick >= until) {
            return 0;
        }
        return (int) Math.max(1L, (until - nowTick + 19L) / 20L);
    }

    /**
     * Resolves the effective Symbiosis threat multiplier for a player acting at {@code actionPos}.
     */
    public static double resolveEffectiveThreatAmplifier(ServerLevel level, Player player, BlockPos actionPos) {
        if (player == null) {
            return 1.0D;
        }
        double base = player.getData(ModAttachments.SYMBIOSIS).getThreatAmplifier();
        if (base <= 1.0D || level == null) {
            return Math.max(1.0D, base);
        }
        SovereignColonyData colony = SovereignColonySavedData.get(level).findContainingColony(player.blockPosition());
        if (colony == null || !SovereignNexusBlockEntity.isColonyActive(level, colony.getNexusPos())) {
            return base;
        }
        long now = level.getGameTime();
        boolean caution = isAcousticCautionActive(level, colony, now);
        double effective = computeResonantThreatAmplifier(base, true, caution);
        if (!caution && effective < base) {
            Map<UUID, Long> cues = LAST_CUE_TICK.computeIfAbsent(level.dimension(), ignored -> new ConcurrentHashMap<>());
            Long lastCue = cues.get(player.getUUID());
            if (lastCue == null || now - lastCue >= RESONANCE_CUE_COOLDOWN_TICKS) {
                cues.put(player.getUUID(), now);
                level.sendParticles(ModParticles.BIO_LUME.get(),
                        player.getX(), player.getY(0.9D), player.getZ(),
                        5, 0.35D, 0.25D, 0.35D, 0.02D);
            }
        }
        return effective;
    }

    public static void clearLevel(ServerLevel level) {
        if (level == null) {
            return;
        }
        CAUTION_UNTIL.remove(level.dimension());
        LAST_CUE_TICK.remove(level.dimension());
    }
}
