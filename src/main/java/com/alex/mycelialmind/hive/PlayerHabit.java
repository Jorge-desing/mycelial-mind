package com.alex.mycelialmind.hive;

import java.util.List;

/**
 * Non-lethal player tactical habits observed by the Hive Mind,
 * unlocking targeted Vanilla+ counter-adaptations above threshold.
 */
public enum PlayerHabit {
    COMBAT_MEDIC("combat_medic"),
    HIGH_MOBILITY("high_mobility"),
    BASTION_BUILDER("bastion_builder"),
    SHADOW_INFILTRATOR("shadow_infiltrator"),
    SHIELD_TURTLE("shield_turtle"),
    AERIAL_KITER("aerial_kiter"),
    TRAP_ENGINEER("trap_engineer");

    /** Precomputed immutable view avoiding repeated {@code values()} array allocations in hot loops. */
    public static final List<PlayerHabit> VALUES = List.of(values());

    private final String id;

    PlayerHabit(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public static PlayerHabit fromId(String id) {
        for (PlayerHabit habit : VALUES) {
            if (habit.id.equals(id)) {
                return habit;
            }
        }
        return COMBAT_MEDIC;
    }
}
