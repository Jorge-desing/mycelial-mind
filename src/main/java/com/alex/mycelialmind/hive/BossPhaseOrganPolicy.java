package com.alex.mycelialmind.hive;

/**
 * Pure deterministic policy turning boss phase ornaments into reactive biomechanical organs.
 *
 * <p>Each boss gains a signature phase-gated organ advantage while its carapace is intact and
 * the boss is not staggered. Breaking the carapace or staggering the boss disrupts the organ
 * and flips it into a diegetic punish window with zero opaque HUD text.</p>
 */
public final class BossPhaseOrganPolicy {
    public static final float BEHEMOTH_INTACT_DAMAGE_SCALE = 0.90F;
    public static final float BEHEMOTH_OVERHEAT_DAMAGE_SCALE = 1.18F;
    public static final int HIVE_CORE_RESONANCE_INTERVAL_TICKS = 3;
    public static final float MATRIARCH_CHOIR_ACTIVE_DAMAGE_SCALE = 1.15F;
    public static final float MATRIARCH_CHOIR_SILENCED_DAMAGE_SCALE = 0.85F;

    private BossPhaseOrganPolicy() {}

    /**
     * Spore Behemoth Phase 2 dorsal volcanic towers and sternum reactor.
     */
    public static boolean isBehemothThermalOrganActive(int phase, boolean carapaceBroken, boolean staggered) {
        return phase >= 2 && !carapaceBroken && !staggered;
    }

    /**
     * Incoming damage scale on the Spore Behemoth:
     * intact Phase 2 vents cushion thermal pressure ({@code 0.90x}), whereas a broken carapace
     * triggers Exposed Reactor Overheat ({@code 1.18x}).
     */
    public static float behemothIncomingDamageScale(int phase, boolean carapaceBroken, boolean staggered) {
        if (phase < 2) {
            return 1.0F;
        }
        if (carapaceBroken) {
            return BEHEMOTH_OVERHEAT_DAMAGE_SCALE;
        }
        return staggered ? 1.0F : BEHEMOTH_INTACT_DAMAGE_SCALE;
    }

    /**
     * Hive Core Phase 3 cathedral crown, prism wings, and nadir spear.
     */
    public static boolean isHiveCoreResonanceOrganActive(int phase, boolean carapaceBroken, boolean staggered) {
        return phase >= 3 && !carapaceBroken && !staggered;
    }

    /**
     * Extra attack cooldown ticks shed during Hive Core Phase 3 Synaptic Resonance.
     * Drops to {@code 0} while decoupled by carapace break or stagger.
     */
    public static int hiveCoreExtraCooldownDecay(int phase, boolean carapaceBroken, boolean staggered, long tickCount) {
        if (!isHiveCoreResonanceOrganActive(phase, carapaceBroken, staggered)) {
            return 0;
        }
        return Math.floorMod(tickCount, HIVE_CORE_RESONANCE_INTERVAL_TICKS) == 0 ? 1 : 0;
    }

    /**
     * Apex Matriarch Phase 3 imperial aureole, seraph plumes, and reliquary bloom.
     */
    public static boolean isMatriarchChoirOrganActive(int phase, boolean carapaceBroken, boolean staggered) {
        return phase >= 3 && !carapaceBroken && !staggered;
    }

    /**
     * Psychic burst damage scale for Apex Matriarch Phase 3:
     * intact Ascension Choir empowers bursts ({@code 1.15x}), while Choir Silence reduces them ({@code 0.85x}).
     */
    public static float matriarchPsychicDamageScale(int phase, boolean carapaceBroken, boolean staggered) {
        if (phase < 3) {
            return 1.0F;
        }
        if (carapaceBroken) {
            return MATRIARCH_CHOIR_SILENCED_DAMAGE_SCALE;
        }
        return staggered ? 1.0F : MATRIARCH_CHOIR_ACTIVE_DAMAGE_SCALE;
    }
}
