package com.alex.mycelialmind.hive;

import com.alex.mycelialmind.util.EnumBitmask;
import java.util.EnumSet;
import java.util.List;

/**
 * Adaptive mutations that the Hive Mind can express across its organisms.
 */
public enum AdaptationTrait {
    MELEE_THORNS("melee_thorns", "flanking_swarm", StimulusType.MELEE),
    PROJECTILE_DEFLECT("projectile_deflect", "evasive_strafe", StimulusType.PROJECTILE),
    FIRE_RESISTANT("fire_resistant", "pyro_surge", StimulusType.FIRE),
    BLAST_SHIELDED("blast_shielded", "phalanx_breach", StimulusType.EXPLOSION),
    MAGIC_CARAPACE("magic_carapace", "psychic_disrupt", StimulusType.MAGIC);

    /** Precomputed immutable view avoiding repeated {@code values()} array allocations in hot loops. */
    public static final List<AdaptationTrait> VALUES = List.of(values());

    private final String id;
    private final String tier2BehaviorId;
    private final StimulusType trigger;

    AdaptationTrait(String id, String tier2BehaviorId, StimulusType trigger) {
        this.id = id;
        this.tier2BehaviorId = tier2BehaviorId;
        this.trigger = trigger;
    }

    public String id() {
        return id;
    }

    public String tier2BehaviorId() {
        return tier2BehaviorId;
    }

    public StimulusType trigger() {
        return trigger;
    }

    public static EnumSet<AdaptationTrait> decodeMask(int mask) {
        return EnumBitmask.decode(AdaptationTrait.class, mask);
    }
}
