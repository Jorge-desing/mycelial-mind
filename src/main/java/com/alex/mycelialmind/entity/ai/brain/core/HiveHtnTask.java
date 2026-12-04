package com.alex.mycelialmind.entity.ai.brain.core;

import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Clean-room Hierarchical Task Network (HTN) task definitions (Compound, Method, Primitive)
 * and domain registry decomposing mid-term tactical strategies into 1:1 executable primitives.
 */
public sealed interface HiveHtnTask permits HiveHtnTask.Primitive, HiveHtnTask.Compound {
    String TASK_ASSAULT_REFUGE = "ASSAULT_REFUGE";
    String TASK_PREPARE_AMBUSH = "PREPARE_AMBUSH";
    String TASK_HUNT_PLAYER = "HUNT_PLAYER";
    String TASK_REGROUP_RECOVERY = "REGROUP_RECOVERY";

    String id();

    record Primitive(
            String id,
            Predicate<HiveHtnWorldState> precondition,
            Consumer<HiveHtnWorldState> effect,
            String behaviourKey) implements HiveHtnTask {
        public Primitive {
            Objects.requireNonNull(id, "id");
            precondition = precondition != null ? precondition : state -> true;
            effect = effect != null ? effect : state -> {};
            behaviourKey = behaviourKey != null ? behaviourKey : id;
        }
    }

    record Method(
            String name,
            Predicate<HiveHtnWorldState> precondition,
            List<String> subtaskIds) {
        public Method {
            Objects.requireNonNull(name, "name");
            precondition = precondition != null ? precondition : state -> true;
            subtaskIds = subtaskIds != null ? List.copyOf(subtaskIds) : List.of();
        }
    }

    record Compound(
            String id,
            List<Method> methods) implements HiveHtnTask {
        public Compound {
            Objects.requireNonNull(id, "id");
            methods = methods != null ? List.copyOf(methods) : List.of();
        }
    }

    final class HiveHtnDomain {
        private final Map<String, HiveHtnTask> tasks = new LinkedHashMap<>();

        public HiveHtnDomain register(HiveHtnTask task) {
            if (task != null) {
                this.tasks.put(task.id(), task);
            }
            return this;
        }

        @Nullable
        public HiveHtnTask getTask(@Nullable String id) {
            return id != null ? this.tasks.get(id) : null;
        }

        public boolean contains(String id) {
            return id != null && this.tasks.containsKey(id);
        }

        public int size() {
            return this.tasks.size();
        }
    }

    static String resolveRootTaskId(HiveHtnWorldState state) {
        if (state == null || state.getBool(HiveHtnWorldState.KEY_DESYNCED)) {
            return TASK_REGROUP_RECOVERY;
        }
        float hp = state.getFloat(HiveHtnWorldState.KEY_HP_RATIO, 1.0F);
        boolean frenzy = state.getBool(HiveHtnWorldState.KEY_FRENZY);
        boolean nearPylon = state.getBool(HiveHtnWorldState.KEY_NEAR_PYLON);
        boolean hasNode = state.getBool(HiveHtnWorldState.KEY_HAS_NODE);
        float trauma = state.getFloat(HiveHtnWorldState.KEY_TRAUMA, 0.0F);
        String role = state.getString(HiveHtnWorldState.KEY_SQUAD_ROLE, "");
        String campaignOp = state.getString(HiveHtnWorldState.KEY_CAMPAIGN_OP, "");

        if (!frenzy && ((hp <= 0.40F && hasNode) || (hp <= 0.35F && trauma >= 0.55F))) {
            return TASK_REGROUP_RECOVERY;
        }
        if ("PYLON_ATTRITION".equals(campaignOp) && nearPylon) {
            return TASK_ASSAULT_REFUGE;
        }
        if ("SYNAPTIC_CONSOLIDATION".equals(campaignOp) && !frenzy && hasNode && hp < 0.70F) {
            return TASK_REGROUP_RECOVERY;
        }
        if (nearPylon && ("BREACHER".equals(role) || state.getInt(HiveHtnWorldState.KEY_NEARBY_ALLIES, 0) >= 1)) {
            return TASK_ASSAULT_REFUGE;
        }
        if ("PINCER_ASSAULT".equals(campaignOp) && !frenzy && state.getBool(HiveHtnWorldState.KEY_HAS_TARGET)) {
            return TASK_PREPARE_AMBUSH;
        }
        if ("FLANKER".equals(role) || (!frenzy && state.getBool(HiveHtnWorldState.KEY_HAS_TARGET)
                && state.getInt(HiveHtnWorldState.KEY_NEARBY_ALLIES, 0) >= 1)) {
            return TASK_PREPARE_AMBUSH;
        }
        return TASK_HUNT_PLAYER;
    }

    static HiveHtnDomain createDefaultHiveDomain() {
        HiveHtnDomain domain = new HiveHtnDomain();

        // Primitives mapping 1:1 to tactical behaviours
        domain.register(new Primitive(
                "PROBE_DEFENSE",
                state -> state.getBool(HiveHtnWorldState.KEY_NEAR_PYLON),
                state -> state.set(HiveHtnWorldState.KEY_AT_FLANK, true),
                "PROBE_DEFENSE"));
        domain.register(new Primitive(
                "BREACH_OR_JAM",
                state -> state.getBool(HiveHtnWorldState.KEY_NEAR_PYLON) && !state.getBool(HiveHtnWorldState.KEY_DESYNCED),
                state -> state.set(HiveHtnWorldState.KEY_PYLON_BREACHED, true),
                "JAM_OR_BREACH"));
        domain.register(new Primitive(
                "MOVE_FLANK_SLOT",
                state -> state.getBool(HiveHtnWorldState.KEY_HAS_TARGET)
                        || state.getFloat(HiveHtnWorldState.KEY_SENSORY_CONF, 0.0F) >= 0.20F,
                state -> state.set(HiveHtnWorldState.KEY_AT_FLANK, true),
                "FLANK_RING"));
        domain.register(new Primitive(
                "HOLD_AMBUSH_COVER",
                state -> state.getBool(HiveHtnWorldState.KEY_AT_FLANK) && !state.getBool(HiveHtnWorldState.KEY_FRENZY),
                state -> state.set(HiveHtnWorldState.KEY_IN_COVER, true),
                "SIGNAL_DISTRACTION"));
        domain.register(new Primitive(
                "FLANK_STRIKE",
                state -> state.getBool(HiveHtnWorldState.KEY_AT_FLANK),
                state -> state.set(HiveHtnWorldState.KEY_TARGET_PINNED, true),
                "CONVERGE_STRIKE"));
        domain.register(new Primitive(
                "INVESTIGATE_CONTACT",
                state -> !state.getBool(HiveHtnWorldState.KEY_HAS_TARGET)
                        && state.getFloat(HiveHtnWorldState.KEY_SENSORY_CONF, 0.0F) >= 0.12F,
                state -> state.set(HiveHtnWorldState.KEY_HAS_TARGET, true),
                "INVESTIGATE_CONTACT"));
        domain.register(new Primitive(
                "PIN_TARGET",
                state -> state.getBool(HiveHtnWorldState.KEY_HAS_TARGET),
                state -> state.set(HiveHtnWorldState.KEY_TARGET_PINNED, true),
                "COUNTER_PRESSURE"));
        domain.register(new Primitive(
                "PRESSURE_STRIKE",
                state -> state.getBool(HiveHtnWorldState.KEY_HAS_TARGET)
                        || state.getFloat(HiveHtnWorldState.KEY_SENSORY_CONF, 0.0F) >= 0.12F,
                state -> state.set(HiveHtnWorldState.KEY_TARGET_PINNED, true),
                "CONVERGE_STRIKE"));
        domain.register(new Primitive(
                "SEEK_SHELTER_COVER",
                state -> true,
                state -> state.set(HiveHtnWorldState.KEY_IN_COVER, true),
                "BREAK_LOS"));
        domain.register(new Primitive(
                "REGROUP_NODE",
                state -> state.getBool(HiveHtnWorldState.KEY_HAS_NODE),
                state -> state.set(HiveHtnWorldState.KEY_HP_RATIO,
                        Math.min(1.0F, state.getFloat(HiveHtnWorldState.KEY_HP_RATIO, 0.4F) + 0.25F)),
                "REGROUP_NODE"));

        // Compound tactical tasks
        domain.register(new Compound(TASK_ASSAULT_REFUGE, List.of(
                new Method(
                        "coordinated_breach",
                        state -> state.getBool(HiveHtnWorldState.KEY_NEAR_PYLON)
                                && !state.getBool(HiveHtnWorldState.KEY_DESYNCED)
                                && state.getInt(HiveHtnWorldState.KEY_NEARBY_ALLIES, 0) >= 1,
                        List.of("PROBE_DEFENSE", "BREACH_OR_JAM", "PRESSURE_STRIKE")),
                new Method(
                        "solo_probe_press",
                        state -> state.getBool(HiveHtnWorldState.KEY_NEAR_PYLON),
                        List.of("PROBE_DEFENSE", "PRESSURE_STRIKE")))));

        domain.register(new Compound(TASK_PREPARE_AMBUSH, List.of(
                new Method(
                        "stealth_flank_ambush",
                        state -> state.getBool(HiveHtnWorldState.KEY_HAS_TARGET)
                                && !state.getBool(HiveHtnWorldState.KEY_FRENZY),
                        List.of("MOVE_FLANK_SLOT", "HOLD_AMBUSH_COVER", "FLANK_STRIKE")),
                new Method(
                        "sensory_flank",
                        state -> state.getFloat(HiveHtnWorldState.KEY_SENSORY_CONF, 0.0F) >= 0.20F,
                        List.of("INVESTIGATE_CONTACT", "MOVE_FLANK_SLOT", "FLANK_STRIKE")))));

        domain.register(new Compound(TASK_HUNT_PLAYER, List.of(
                new Method(
                        "direct_pursuit",
                        state -> state.getBool(HiveHtnWorldState.KEY_HAS_TARGET),
                        List.of("PIN_TARGET", "PRESSURE_STRIKE")),
                new Method(
                        "sensory_hunt",
                        state -> state.getFloat(HiveHtnWorldState.KEY_SENSORY_CONF, 0.0F) >= 0.12F,
                        List.of("INVESTIGATE_CONTACT", "PRESSURE_STRIKE")))));

        domain.register(new Compound(TASK_REGROUP_RECOVERY, List.of(
                new Method(
                        "shelter_and_node",
                        state -> state.getBool(HiveHtnWorldState.KEY_HAS_NODE)
                                && !state.getBool(HiveHtnWorldState.KEY_DESYNCED),
                        List.of("SEEK_SHELTER_COVER", "REGROUP_NODE")),
                new Method(
                        "cover_fallback",
                        state -> true,
                        List.of("SEEK_SHELTER_COVER")))));

        return domain;
    }
}
