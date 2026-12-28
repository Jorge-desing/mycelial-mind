package com.alex.mycelialmind.entity.ai.brain.core;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pure string-keyed HTN 2.0 domain catalog defining {@code BASE_HOSTILE},
 * archetype overlays ({@code STALKER}, {@code BRUTE}, {@code SPITTER}, {@code BURROWER},
 * {@code PYRO}, {@code WEAVER}, {@code ARCHITECT}, {@code WARDEN}, {@code SPORELING}),
 * plus subordinate domains for {@code COLONY_SYMBIONT} and {@code CHIMERA}.
 */
public final class HiveHtnDomains {
    public static final String ID_DEFAULT_HOSTILE = "DEFAULT";
    public static final String ID_STALKER = "STALKER";
    public static final String ID_BRUTE = "BRUTE";
    public static final String ID_SPITTER = "SPITTER";
    public static final String ID_BURROWER = "BURROWER";
    public static final String ID_PYRO = "PYRO";
    public static final String ID_WEAVER = "WEAVER";
    public static final String ID_ARCHITECT = "ARCHITECT";
    public static final String ID_WARDEN = "WARDEN";
    public static final String ID_SPORELING = "SPORELING";
    public static final String ID_RAPTOR = "RAPTOR";
    public static final String ID_COLONY_SYMBIONT = "COLONY_SYMBIONT";
    public static final String ID_CHIMERA = "CHIMERA";

    // Additional root tasks for allies & colony
    public static final String TASK_COLONY_RESPOND_RAID = "RESPOND_RAID";
    public static final String TASK_COLONY_REST_FEED = "REST_AND_FEED";
    public static final String TASK_COLONY_WORK_ORDER = "WORK_ORDER";
    public static final String TASK_COLONY_WITNESS_LESSON = "WITNESS_OR_LESSON";
    public static final String TASK_CHIMERA_ESCORT_OWNER = "ESCORT_OWNER";
    public static final String TASK_CHIMERA_PATROL_HOME = "PATROL_HOME";

    private static final HiveHtnTask.HiveHtnDomain BASE_HOSTILE = buildBaseHostileDomain();
    private static final Map<String, HiveHtnTask.HiveHtnDomain> DOMAINS = buildAllDomains();

    private HiveHtnDomains() {}

    public static HiveHtnTask.HiveHtnDomain forArchetype(String archetypeId) {
        if (archetypeId == null || archetypeId.isBlank()) {
            return BASE_HOSTILE;
        }
        return DOMAINS.getOrDefault(archetypeId.toUpperCase(Locale.ROOT), BASE_HOSTILE);
    }

    public static String resolveRootForColony(HiveHtnWorldState state) {
        if (state == null || state.getBool(HiveHtnWorldState.KEY_STANDBY)) {
            return TASK_COLONY_REST_FEED;
        }
        if (state.getBool(HiveHtnWorldState.KEY_RAID_ACTIVE)) {
            return TASK_COLONY_RESPOND_RAID;
        }
        if (state.getBool(HiveHtnWorldState.KEY_NEEDS_REST)) {
            return TASK_COLONY_REST_FEED;
        }
        if (state.getBool(HiveHtnWorldState.KEY_HAS_COLONY_ORDER)) {
            return TASK_COLONY_WORK_ORDER;
        }
        return TASK_COLONY_WITNESS_LESSON;
    }

    public static String resolveRootForChimera(HiveHtnWorldState state) {
        if (state == null) {
            return TASK_CHIMERA_ESCORT_OWNER;
        }
        String mode = state.getString(HiveHtnWorldState.KEY_CHIMERA_MODE, "FOLLOW");
        return "PATROL".equals(mode) ? TASK_CHIMERA_PATROL_HOME : TASK_CHIMERA_ESCORT_OWNER;
    }

    private static HiveHtnTask.HiveHtnDomain buildBaseHostileDomain() {
        HiveHtnTask.HiveHtnDomain domain = new HiveHtnTask.HiveHtnDomain();
        for (HiveHtnTask task :
                HiveHtnTask.createDefaultHiveDomain().tasksView().values()) {
            domain.register(task);
        }

        // Upgrade synchronized primitives and rich specialized primitives
        domain.register(new HiveHtnTask.Primitive(
                "HOLD_AMBUSH_COVER",
                s -> s.getBool(HiveHtnWorldState.KEY_AT_FLANK) && !s.getBool(HiveHtnWorldState.KEY_FRENZY),
                s -> s.set(HiveHtnWorldState.KEY_IN_COVER, true),
                "SIGNAL_DISTRACTION",
                0.15F,
                50,
                HiveHtnTask.SyncKind.BARRIER,
                s -> s.getBool(HiveHtnWorldState.KEY_FRACTURED),
                s -> !s.getBool(HiveHtnWorldState.KEY_DESYNCED),
                s -> 0.70D));
        domain.register(new HiveHtnTask.Primitive(
                "FLANK_STRIKE",
                s -> s.getBool(HiveHtnWorldState.KEY_AT_FLANK),
                s -> s.set(HiveHtnWorldState.KEY_TARGET_PINNED, true),
                "CONVERGE_STRIKE",
                0.20F,
                70,
                HiveHtnTask.SyncKind.BARRIER,
                s -> !s.getBool(HiveHtnWorldState.KEY_HAS_TARGET),
                s -> s.getBool(HiveHtnWorldState.KEY_HAS_TARGET),
                s -> 0.80D));
        domain.register(new HiveHtnTask.Primitive(
                "SOLO_FLANK_STRIKE",
                s -> s.getBool(HiveHtnWorldState.KEY_AT_FLANK),
                s -> s.set(HiveHtnWorldState.KEY_TARGET_PINNED, true),
                "CONVERGE_STRIKE",
                0.35F,
                60,
                HiveHtnTask.SyncKind.NONE,
                s -> !s.getBool(HiveHtnWorldState.KEY_HAS_TARGET),
                s -> true,
                s -> 0.55D));
        domain.register(new HiveHtnTask.Primitive(
                "BREACH_OR_JAM",
                s -> s.getBool(HiveHtnWorldState.KEY_NEAR_PYLON) && !s.getBool(HiveHtnWorldState.KEY_DESYNCED),
                s -> s.set(HiveHtnWorldState.KEY_PYLON_BREACHED, true),
                "JAM_OR_BREACH",
                0.25F,
                80,
                HiveHtnTask.SyncKind.BARRIER,
                s -> !s.getBool(HiveHtnWorldState.KEY_NEAR_PYLON),
                s -> !s.getBool(HiveHtnWorldState.KEY_DESYNCED),
                s -> 0.85D));
        domain.register(new HiveHtnTask.Primitive(
                "KEEP_RANGE",
                s -> s.getBool(HiveHtnWorldState.KEY_HAS_TARGET),
                s -> s.set(HiveHtnWorldState.KEY_AT_FLANK, true),
                "KEEP_RANGE",
                0.15F,
                60,
                HiveHtnTask.SyncKind.NONE,
                s -> s.getFloat(HiveHtnWorldState.KEY_HP_RATIO, 1.0F) >= 0.70F,
                s -> s.getBool(HiveHtnWorldState.KEY_HAS_TARGET),
                s -> 0.75D));
        domain.register(new HiveHtnTask.Primitive(
                "SUPPORT_ALLY",
                s -> s.getInt(HiveHtnWorldState.KEY_NEARBY_ALLIES, 0) >= 1,
                s -> s.set(HiveHtnWorldState.KEY_IN_COVER, true),
                "SUPPORT_ALLY",
                0.15F,
                70,
                HiveHtnTask.SyncKind.NONE,
                s -> false,
                s -> !s.getBool(HiveHtnWorldState.KEY_DESYNCED),
                s -> 0.75D));
        domain.register(new HiveHtnTask.Primitive(
                "SURFACE_BEHIND_TARGET",
                s -> s.getBool(HiveHtnWorldState.KEY_HAS_TARGET),
                s -> s.set(HiveHtnWorldState.KEY_AT_FLANK, true),
                "SURFACE_BEHIND_TARGET",
                0.20F,
                60,
                HiveHtnTask.SyncKind.NONE,
                s -> !s.getBool(HiveHtnWorldState.KEY_HAS_TARGET),
                s -> !s.getBool(HiveHtnWorldState.KEY_DESYNCED),
                s -> 0.80D));

        // Ensure PREPARE_AMBUSH includes solo fallback method after quorum/barrier fracture
        domain.register(new HiveHtnTask.Compound(
                HiveHtnTask.TASK_PREPARE_AMBUSH,
                List.of(
                        new HiveHtnTask.Method(
                                "stealth_flank_ambush",
                                s -> s.getBool(HiveHtnWorldState.KEY_HAS_TARGET)
                                        && !s.getBool(HiveHtnWorldState.KEY_FRENZY)
                                        && !s.getBool(HiveHtnWorldState.KEY_FRACTURED),
                                List.of("MOVE_FLANK_SLOT", "HOLD_AMBUSH_COVER", "FLANK_STRIKE"),
                                0.15F,
                                ""),
                        new HiveHtnTask.Method(
                                "solo_flank_improvise",
                                s -> s.getBool(HiveHtnWorldState.KEY_HAS_TARGET),
                                List.of("MOVE_FLANK_SLOT", "SOLO_FLANK_STRIKE"),
                                0.40F,
                                ""),
                        new HiveHtnTask.Method(
                                "sensory_flank",
                                s -> s.getFloat(HiveHtnWorldState.KEY_SENSORY_CONF, 0.0F) >= 0.20F,
                                List.of("INVESTIGATE_CONTACT", "MOVE_FLANK_SLOT", "SOLO_FLANK_STRIKE"),
                                0.30F,
                                ""))));

        return domain;
    }

    private static Map<String, HiveHtnTask.HiveHtnDomain> buildAllDomains() {
        Map<String, HiveHtnTask.HiveHtnDomain> map = new LinkedHashMap<>();
        map.put(ID_DEFAULT_HOSTILE, BASE_HOSTILE);

        map.put(
                ID_STALKER,
                new HiveHtnTask.HiveHtnDomain()
                        .register(new HiveHtnTask.Compound(
                                HiveHtnTask.TASK_PREPARE_AMBUSH,
                                List.of(
                                        new HiveHtnTask.Method(
                                                "dorsal_ambush",
                                                s -> s.getBool(HiveHtnWorldState.KEY_HAS_TARGET)
                                                        && !s.getBool(HiveHtnWorldState.KEY_FRACTURED)
                                                        && !s.getBool(HiveHtnWorldState.KEY_FRENZY),
                                                List.of("MOVE_FLANK_SLOT", "HOLD_AMBUSH_COVER", "FLANK_STRIKE"),
                                                0.05F,
                                                ID_STALKER),
                                        new HiveHtnTask.Method(
                                                "solo_dorsal_pounce",
                                                s -> s.getBool(HiveHtnWorldState.KEY_HAS_TARGET),
                                                List.of("MOVE_FLANK_SLOT", "SOLO_FLANK_STRIKE"),
                                                0.30F,
                                                ID_STALKER))))
                        .overlay(BASE_HOSTILE));

        map.put(
                ID_BRUTE,
                new HiveHtnTask.HiveHtnDomain()
                        .register(new HiveHtnTask.Compound(
                                HiveHtnTask.TASK_ASSAULT_REFUGE,
                                List.of(
                                        new HiveHtnTask.Method(
                                                "shield_breach",
                                                s -> s.getBool(HiveHtnWorldState.KEY_NEAR_PYLON)
                                                        && !s.getBool(HiveHtnWorldState.KEY_FRACTURED)
                                                        && !s.getBool(HiveHtnWorldState.KEY_DESYNCED),
                                                List.of("PROBE_DEFENSE", "BREACH_OR_JAM", "PRESSURE_STRIKE"),
                                                0.05F,
                                                ID_BRUTE),
                                        new HiveHtnTask.Method(
                                                "solo_battering_ram",
                                                s -> s.getBool(HiveHtnWorldState.KEY_HAS_TARGET),
                                                List.of("PIN_TARGET", "PRESSURE_STRIKE"),
                                                0.25F,
                                                ID_BRUTE))))
                        .overlay(BASE_HOSTILE));

        map.put(
                ID_SPITTER,
                new HiveHtnTask.HiveHtnDomain()
                        .register(new HiveHtnTask.Compound(
                                HiveHtnTask.TASK_HUNT_PLAYER,
                                List.of(
                                        new HiveHtnTask.Method(
                                                "kite_and_spit",
                                                s -> s.getBool(HiveHtnWorldState.KEY_HAS_TARGET),
                                                List.of("KEEP_RANGE", "PRESSURE_STRIKE"),
                                                0.05F,
                                                ID_SPITTER),
                                        new HiveHtnTask.Method(
                                                "retreat_and_spit",
                                                s -> s.getBool(HiveHtnWorldState.KEY_HAS_TARGET)
                                                        && s.getFloat(HiveHtnWorldState.KEY_HP_RATIO, 1.0F) < 0.45F,
                                                List.of("SEEK_SHELTER_COVER", "KEEP_RANGE", "PRESSURE_STRIKE"),
                                                0.15F,
                                                ID_SPITTER))))
                        .overlay(BASE_HOSTILE));

        map.put(
                ID_BURROWER,
                new HiveHtnTask.HiveHtnDomain()
                        .register(new HiveHtnTask.Compound(
                                HiveHtnTask.TASK_PREPARE_AMBUSH,
                                List.of(
                                        new HiveHtnTask.Method(
                                                "tunnel_ambush",
                                                s -> s.getBool(HiveHtnWorldState.KEY_HAS_TARGET),
                                                List.of("SURFACE_BEHIND_TARGET", "FLANK_STRIKE"),
                                                0.05F,
                                                ID_BURROWER),
                                        new HiveHtnTask.Method(
                                                "solo_tunnel_rush",
                                                s -> s.getBool(HiveHtnWorldState.KEY_HAS_TARGET),
                                                List.of("SURFACE_BEHIND_TARGET", "PRESSURE_STRIKE"),
                                                0.25F,
                                                ID_BURROWER))))
                        .overlay(BASE_HOSTILE));

        map.put(ID_PYRO, BASE_HOSTILE);
        map.put(ID_WARDEN, map.get(ID_BRUTE));
        map.put(ID_SPORELING, BASE_HOSTILE);

        HiveHtnTask.HiveHtnDomain supportOverlay = new HiveHtnTask.HiveHtnDomain()
                .register(new HiveHtnTask.Compound(
                        HiveHtnTask.TASK_REGROUP_RECOVERY,
                        List.of(
                                new HiveHtnTask.Method(
                                        "support_anchor",
                                        s -> s.getInt(HiveHtnWorldState.KEY_NEARBY_ALLIES, 0) >= 1
                                                && !s.getBool(HiveHtnWorldState.KEY_DESYNCED),
                                        List.of("SEEK_SHELTER_COVER", "SUPPORT_ALLY"),
                                        0.05F,
                                        ID_WEAVER),
                                new HiveHtnTask.Method(
                                        "shelter_and_node",
                                        s -> s.getBool(HiveHtnWorldState.KEY_HAS_NODE),
                                        List.of("SEEK_SHELTER_COVER", "REGROUP_NODE"),
                                        0.20F,
                                        ID_WEAVER),
                                new HiveHtnTask.Method(
                                        "solo_evade", s -> true, List.of("SEEK_SHELTER_COVER"), 0.45F, ID_WEAVER))))
                .overlay(BASE_HOSTILE);
        map.put(ID_WEAVER, supportOverlay);
        map.put(ID_ARCHITECT, supportOverlay);

        HiveHtnTask.HiveHtnDomain raptorDomain = new HiveHtnTask.HiveHtnDomain()
                .register(new HiveHtnTask.Primitive(
                        "ORBIT_ELEVATED",
                        s -> s.getBool(HiveHtnWorldState.KEY_HAS_TARGET)
                                && !s.getBool(HiveHtnWorldState.KEY_NEAR_PYLON)
                                && !s.getBool(HiveHtnWorldState.KEY_DESYNCED),
                        s -> {},
                        "ORBIT_ELEVATED",
                        0.10F,
                        60,
                        HiveHtnTask.SyncKind.NONE,
                        s -> false,
                        s -> !s.getBool(HiveHtnWorldState.KEY_NEAR_PYLON) && !s.getBool(HiveHtnWorldState.KEY_DESYNCED),
                        s -> 0.85D))
                .register(new HiveHtnTask.Primitive(
                        "DIVE_BALLAST_STRIKE",
                        s -> s.getBool(HiveHtnWorldState.KEY_HAS_TARGET)
                                && !s.getBool(HiveHtnWorldState.KEY_NEAR_PYLON)
                                && !s.getBool(HiveHtnWorldState.KEY_DESYNCED),
                        s -> s.set(HiveHtnWorldState.KEY_TARGET_PINNED, true),
                        "DIVE_BALLAST_STRIKE",
                        0.15F,
                        45,
                        HiveHtnTask.SyncKind.NONE,
                        s -> s.getBool(HiveHtnWorldState.KEY_TARGET_PINNED),
                        s -> !s.getBool(HiveHtnWorldState.KEY_NEAR_PYLON) && !s.getBool(HiveHtnWorldState.KEY_DESYNCED),
                        s -> 0.90D))
                .register(new HiveHtnTask.Compound(
                        HiveHtnTask.TASK_HUNT_PLAYER,
                        List.of(
                                new HiveHtnTask.Method(
                                        "aerial_intercept",
                                        s -> s.getBool(HiveHtnWorldState.KEY_HAS_TARGET)
                                                && !s.getBool(HiveHtnWorldState.KEY_NEAR_PYLON)
                                                && !s.getBool(HiveHtnWorldState.KEY_DESYNCED),
                                        List.of("ORBIT_ELEVATED", "DIVE_BALLAST_STRIKE"),
                                        0.05F,
                                        ID_RAPTOR),
                                new HiveHtnTask.Method(
                                        "solo_aerial_harass",
                                        s -> s.getBool(HiveHtnWorldState.KEY_HAS_TARGET)
                                                && !s.getBool(HiveHtnWorldState.KEY_NEAR_PYLON),
                                        List.of("PRESSURE_STRIKE"),
                                        0.25F,
                                        ID_RAPTOR))))
                .register(new HiveHtnTask.Compound(
                        HiveHtnTask.TASK_REGROUP_RECOVERY,
                        List.of(new HiveHtnTask.Method(
                                "evade_pylon_aloft",
                                s -> true,
                                List.of("SEEK_SHELTER_COVER", "REGROUP_NODE"),
                                0.10F,
                                ID_RAPTOR))))
                .overlay(BASE_HOSTILE);
        map.put(ID_RAPTOR, raptorDomain);

        map.put(ID_COLONY_SYMBIONT, buildColonyDomain());
        map.put(ID_CHIMERA, buildChimeraDomain());
        return map;
    }

    private static HiveHtnTask.HiveHtnDomain buildColonyDomain() {
        HiveHtnTask.HiveHtnDomain domain = new HiveHtnTask.HiveHtnDomain();
        domain.register(new HiveHtnTask.Primitive(
                "EXEC_RESPOND_RAID",
                s -> s.getBool(HiveHtnWorldState.KEY_RAID_ACTIVE),
                s -> s.set(HiveHtnWorldState.KEY_RAID_ACTIVE, false),
                "RESPOND_RAID",
                0.1F,
                100,
                HiveHtnTask.SyncKind.NONE,
                s -> !s.getBool(HiveHtnWorldState.KEY_RAID_ACTIVE),
                s -> s.getBool(HiveHtnWorldState.KEY_RAID_ACTIVE),
                s -> 0.95D));
        domain.register(new HiveHtnTask.Primitive(
                "EXEC_REST_AND_FEED",
                s -> true,
                s -> s.set(HiveHtnWorldState.KEY_NEEDS_REST, false),
                "REST_AND_FEED",
                0.1F,
                100,
                HiveHtnTask.SyncKind.NONE,
                s -> !s.getBool(HiveHtnWorldState.KEY_NEEDS_REST),
                s -> !s.getBool(HiveHtnWorldState.KEY_RAID_ACTIVE),
                s -> 0.85D));
        domain.register(new HiveHtnTask.Primitive(
                "EXEC_WORK_ORDER",
                s -> s.getBool(HiveHtnWorldState.KEY_HAS_COLONY_ORDER) && !s.getBool(HiveHtnWorldState.KEY_STANDBY),
                s -> {},
                "WORK_ORDER",
                0.1F,
                120,
                HiveHtnTask.SyncKind.NONE,
                s -> !s.getBool(HiveHtnWorldState.KEY_HAS_COLONY_ORDER),
                s -> !s.getBool(HiveHtnWorldState.KEY_RAID_ACTIVE) && !s.getBool(HiveHtnWorldState.KEY_NEEDS_REST),
                s -> 0.80D));
        domain.register(new HiveHtnTask.Primitive(
                "WITNESS_MEMORY",
                s -> !s.getBool(HiveHtnWorldState.KEY_STANDBY),
                s -> {},
                "WITNESS_MEMORY",
                0.2F,
                80,
                HiveHtnTask.SyncKind.NONE,
                s -> false,
                s -> !s.getBool(HiveHtnWorldState.KEY_RAID_ACTIVE),
                s -> 0.55D));
        domain.register(new HiveHtnTask.Primitive(
                "DIALECT_LESSON",
                s -> !s.getBool(HiveHtnWorldState.KEY_STANDBY),
                s -> {},
                "DIALECT_LESSON",
                0.2F,
                80,
                HiveHtnTask.SyncKind.NONE,
                s -> false,
                s -> !s.getBool(HiveHtnWorldState.KEY_RAID_ACTIVE),
                s -> 0.50D));

        domain.register(new HiveHtnTask.Compound(
                TASK_COLONY_RESPOND_RAID,
                List.of(new HiveHtnTask.Method(
                        "colony_defend_raid",
                        s -> s.getBool(HiveHtnWorldState.KEY_RAID_ACTIVE),
                        List.of("EXEC_RESPOND_RAID"),
                        0.05F,
                        ID_COLONY_SYMBIONT))));
        domain.register(new HiveHtnTask.Compound(
                TASK_COLONY_REST_FEED,
                List.of(new HiveHtnTask.Method(
                        "colony_rest_recover", s -> true, List.of("EXEC_REST_AND_FEED"), 0.05F, ID_COLONY_SYMBIONT))));
        domain.register(new HiveHtnTask.Compound(
                TASK_COLONY_WORK_ORDER,
                List.of(new HiveHtnTask.Method(
                        "colony_execute_caste_order",
                        s -> s.getBool(HiveHtnWorldState.KEY_HAS_COLONY_ORDER),
                        List.of("EXEC_WORK_ORDER"),
                        0.05F,
                        ID_COLONY_SYMBIONT))));
        domain.register(new HiveHtnTask.Compound(
                TASK_COLONY_WITNESS_LESSON,
                List.of(new HiveHtnTask.Method(
                        "colony_witness_and_dialect",
                        s -> true,
                        List.of("WITNESS_MEMORY", "DIALECT_LESSON"),
                        0.10F,
                        ID_COLONY_SYMBIONT))));
        return domain;
    }

    private static HiveHtnTask.HiveHtnDomain buildChimeraDomain() {
        HiveHtnTask.HiveHtnDomain domain = new HiveHtnTask.HiveHtnDomain();
        domain.register(new HiveHtnTask.Primitive(
                "EVADE_PROJECTILE",
                s -> s.getBool(HiveHtnWorldState.KEY_HAS_PROJECTILE),
                s -> s.set(HiveHtnWorldState.KEY_HAS_PROJECTILE, false),
                "EVADE_PROJECTILE",
                0.05F,
                40,
                HiveHtnTask.SyncKind.NONE,
                s -> !s.getBool(HiveHtnWorldState.KEY_HAS_PROJECTILE),
                s -> s.getBool(HiveHtnWorldState.KEY_HAS_PROJECTILE),
                s -> 0.95D));
        domain.register(new HiveHtnTask.Primitive(
                "ENGAGE_THREAT_NEAR_OWNER",
                s -> s.getBool(HiveHtnWorldState.KEY_HAS_TARGET),
                s -> s.set(HiveHtnWorldState.KEY_TARGET_PINNED, true),
                "ENGAGE_THREAT_NEAR_OWNER",
                0.15F,
                80,
                HiveHtnTask.SyncKind.NONE,
                s -> !s.getBool(HiveHtnWorldState.KEY_HAS_TARGET),
                s -> s.getBool(HiveHtnWorldState.KEY_HAS_TARGET),
                s -> 0.80D));
        domain.register(new HiveHtnTask.Primitive(
                "RETURN_TO_OWNER",
                s -> true,
                s -> s.set(HiveHtnWorldState.KEY_IN_COVER, true),
                "RETURN_TO_OWNER",
                0.10F,
                80,
                HiveHtnTask.SyncKind.NONE,
                s -> false,
                s -> true,
                s -> 0.70D));

        domain.register(new HiveHtnTask.Compound(
                TASK_CHIMERA_ESCORT_OWNER,
                List.of(
                        new HiveHtnTask.Method(
                                "chimera_evade_and_escort",
                                s -> s.getBool(HiveHtnWorldState.KEY_HAS_PROJECTILE),
                                List.of("EVADE_PROJECTILE", "RETURN_TO_OWNER"),
                                0.05F,
                                ID_CHIMERA),
                        new HiveHtnTask.Method(
                                "chimera_guard_owner",
                                s -> s.getBool(HiveHtnWorldState.KEY_HAS_TARGET),
                                List.of("ENGAGE_THREAT_NEAR_OWNER", "RETURN_TO_OWNER"),
                                0.10F,
                                ID_CHIMERA),
                        new HiveHtnTask.Method(
                                "chimera_heel_follow", s -> true, List.of("RETURN_TO_OWNER"), 0.15F, ID_CHIMERA))));

        domain.register(new HiveHtnTask.Compound(
                TASK_CHIMERA_PATROL_HOME,
                List.of(
                        new HiveHtnTask.Method(
                                "chimera_patrol_engage",
                                s -> s.getBool(HiveHtnWorldState.KEY_HAS_TARGET),
                                List.of("ENGAGE_THREAT_NEAR_OWNER", "RETURN_TO_OWNER"),
                                0.10F,
                                ID_CHIMERA),
                        new HiveHtnTask.Method(
                                "chimera_patrol_anchor", s -> true, List.of("RETURN_TO_OWNER"), 0.15F, ID_CHIMERA))));
        return domain;
    }
}
