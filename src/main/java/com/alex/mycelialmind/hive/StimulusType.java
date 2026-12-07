package com.alex.mycelialmind.hive;

import java.util.List;

/**
 * Categories of player tactics observed by the Mycelial Hive Mind.
 */
public enum StimulusType {
    MELEE("melee"),
    PROJECTILE("projectile"),
    FIRE("fire"),
    EXPLOSION("explosion"),
    MAGIC("magic");

    /** Precomputed immutable view avoiding repeated {@code values()} array allocations in hot loops. */
    public static final List<StimulusType> VALUES = List.of(values());

    private final String id;

    StimulusType(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }
}
