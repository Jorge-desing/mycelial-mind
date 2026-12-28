package com.alex.mycelialmind.entity.ai.brain.core;

import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;

/**
 * Lightweight key-value world state snapshot read and mutated during forward-decomposition
 * HTN planning without cloning Minecraft chunks or touching BuiltInRegistries.
 */
public final class HiveHtnWorldState {
    public static final String KEY_HAS_TARGET = "has_target";
    public static final String KEY_SENSORY_CONF = "sensory_conf";
    public static final String KEY_HP_RATIO = "hp_ratio";
    public static final String KEY_NEARBY_ALLIES = "nearby_allies";
    public static final String KEY_NEAR_PYLON = "near_pylon";
    public static final String KEY_HAS_NODE = "has_node";
    public static final String KEY_DESYNCED = "desynced";
    public static final String KEY_FRENZY = "frenzy";
    public static final String KEY_TRAUMA = "trauma";
    public static final String KEY_SQUAD_ROLE = "squad_role";
    public static final String KEY_CAMPAIGN_OP = "campaign_op";
    public static final String KEY_ARCHETYPE = "archetype";
    public static final String KEY_BANDWIDTH_TIER = "bandwidth_tier";
    public static final String KEY_FRACTURED = "fractured";
    public static final String KEY_THREAT_LEVEL = "threat_level";
    public static final String KEY_AT_FLANK = "at_flank";
    public static final String KEY_IN_COVER = "in_cover";
    public static final String KEY_PYLON_BREACHED = "pylon_breached";
    public static final String KEY_TARGET_PINNED = "target_pinned";
    public static final String KEY_RAID_ACTIVE = "raid_active";
    public static final String KEY_NEEDS_REST = "needs_rest";
    public static final String KEY_HAS_COLONY_ORDER = "has_colony_order";
    public static final String KEY_STANDBY = "standby";
    public static final String KEY_CHIMERA_MODE = "chimera_mode";
    public static final String KEY_HAS_OWNER = "has_owner";
    public static final String KEY_HAS_PROJECTILE = "has_projectile";
    public static final String KEY_PREDICTED_STIMULUS = "predicted_stimulus";
    public static final String KEY_PREDICTION_ORDER = "prediction_order";
    public static final String KEY_COGNITIVE_SHOCK = "cognitive_shock";
    public static final String KEY_DOMINANT_HABIT = "dominant_habit";
    public static final String KEY_HABIT_SHIELD = "habit_shield";
    public static final String KEY_HABIT_AERIAL = "habit_aerial";
    public static final String KEY_HABIT_TRAP = "habit_trap";
    public static final String KEY_HABIT_MEDIC = "habit_medic";
    public static final String KEY_HABIT_MOBILITY = "habit_mobility";
    public static final String KEY_HABIT_BASTION = "habit_bastion";
    public static final String KEY_HABIT_SHADOW = "habit_shadow";

    private final Map<String, Object> facts;

    public HiveHtnWorldState() {
        this.facts = new HashMap<>(16);
    }

    private HiveHtnWorldState(Map<String, Object> source) {
        this.facts = new HashMap<>(source);
    }

    public HiveHtnWorldState set(String key, @Nullable Object value) {
        if (key != null && !key.isBlank()) {
            if (value == null) {
                this.facts.remove(key);
            } else {
                this.facts.put(key, value);
            }
        }
        return this;
    }

    @Nullable
    public Object get(String key) {
        return key != null ? this.facts.get(key) : null;
    }

    public boolean getBool(String key) {
        Object val = get(key);
        return val instanceof Boolean b && b;
    }

    public float getFloat(String key, float fallback) {
        Object val = get(key);
        return val instanceof Number n ? n.floatValue() : fallback;
    }

    public int getInt(String key, int fallback) {
        Object val = get(key);
        return val instanceof Number n ? n.intValue() : fallback;
    }

    public String getString(String key, String fallback) {
        Object val = get(key);
        return val instanceof String s ? s : fallback;
    }

    public HiveHtnWorldState copy() {
        return new HiveHtnWorldState(this.facts);
    }

    public int size() {
        return this.facts.size();
    }

    public boolean isEmpty() {
        return this.facts.isEmpty();
    }
}
