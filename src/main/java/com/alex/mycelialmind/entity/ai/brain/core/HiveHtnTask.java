package com.alex.mycelialmind.entity.ai.brain.core;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import javax.annotation.Nullable;

/**
 * Clean-room Hierarchical Task Network (HTN 2.0) task definitions (Compound, Method, Primitive,
 * SyncKind barriers, costs, dynamic utility, runtime validity guards, and overlay domains).
 */
public sealed interface HiveHtnTask permits HiveHtnTask.Primitive, HiveHtnTask.Compound {
    String TASK_ASSAULT_REFUGE = "ASSAULT_REFUGE";
    String TASK_PREPARE_AMBUSH = "PREPARE_AMBUSH";
    String TASK_HUNT_PLAYER = "HUNT_PLAYER";
    String TASK_REGROUP_RECOVERY = "REGROUP_RECOVERY";

    enum SyncKind {
        NONE,
        BARRIER
    }

    String id();

    record Primitive(
            String id,
            Predicate<HiveHtnWorldState> precondition,
            Consumer<HiveHtnWorldState> effect,
            String behaviourKey,
            float baseCost,
            int timeoutTicks,
            SyncKind sync,
            Predicate<HiveHtnWorldState> successWhen,
            Predicate<HiveHtnWorldState> stillValid,
            ToDoubleFunction<HiveHtnWorldState> utility)
            implements HiveHtnTask {
        public Primitive {
            Objects.requireNonNull(id, "id");
            precondition = precondition != null ? precondition : state -> true;
            effect = effect != null ? effect : state -> {};
            behaviourKey = behaviourKey != null ? behaviourKey : id;
            baseCost = Float.isFinite(baseCost) ? Math.max(0.0F, baseCost) : 0.2F;
            timeoutTicks = timeoutTicks > 0 ? timeoutTicks : 80;
            sync = sync != null ? sync : SyncKind.NONE;
            successWhen = successWhen != null ? successWhen : state -> false;
            stillValid = stillValid != null ? stillValid : precondition;
            utility = utility != null ? utility : state -> 0.60D;
        }

        public Primitive(
                String id,
                Predicate<HiveHtnWorldState> precondition,
                Consumer<HiveHtnWorldState> effect,
                String behaviourKey) {
            this(
                    id,
                    precondition,
                    effect,
                    behaviourKey,
                    0.20F,
                    80,
                    SyncKind.NONE,
                    state -> false,
                    precondition,
                    state -> 0.60D);
        }

        public float evaluateUtility(HiveHtnWorldState state) {
            double val = state != null ? this.utility.applyAsDouble(state) : 0.60D;
            return Double.isFinite(val) ? (float) val : 0.60F;
        }
    }

    record Method(
            String name,
            Predicate<HiveHtnWorldState> precondition,
            List<String> subtaskIds,
            float cost,
            String archetypeTag) {
        public Method {
            Objects.requireNonNull(name, "name");
            precondition = precondition != null ? precondition : state -> true;
            subtaskIds = subtaskIds != null ? List.copyOf(subtaskIds) : List.of();
            cost = Float.isFinite(cost) ? Math.max(0.0F, cost) : 0.0F;
            archetypeTag = archetypeTag != null ? archetypeTag : "";
        }

        public Method(String name, Predicate<HiveHtnWorldState> precondition, List<String> subtaskIds) {
            this(name, precondition, subtaskIds, 0.0F, "");
        }
    }

    record Compound(String id, List<Method> methods) implements HiveHtnTask {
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

        public Map<String, HiveHtnTask> tasksView() {
            return Collections.unmodifiableMap(this.tasks);
        }

        /**
         * Creates a merged domain containing {@code base} tasks overridden/extended by {@code this} overlay.
         */
        public HiveHtnDomain overlay(@Nullable HiveHtnDomain base) {
            HiveHtnDomain merged = new HiveHtnDomain();
            if (base != null) {
                for (HiveHtnTask task : base.tasks.values()) {
                    merged.register(task);
                }
            }
            for (HiveHtnTask task : this.tasks.values()) {
                merged.register(task);
            }
            return merged;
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
        String arch = state.getString(HiveHtnWorldState.KEY_ARCHETYPE, "");
        float shieldW = state.getFloat(HiveHtnWorldState.KEY_HABIT_SHIELD, 0.0F);
        float aerialW = state.getFloat(HiveHtnWorldState.KEY_HABIT_AERIAL, 0.0F);
        float trapW = state.getFloat(HiveHtnWorldState.KEY_HABIT_TRAP, 0.0F);

        if (!frenzy && ((hp <= 0.40F && hasNode) || (hp <= 0.35F && trauma >= 0.55F))) {
            return TASK_REGROUP_RECOVERY;
        }
        if (HiveHtnDomains.ID_RAPTOR.equals(arch)) {
            return nearPylon ? TASK_REGROUP_RECOVERY : TASK_HUNT_PLAYER;
        }
        if ("PYLON_ATTRITION".equals(campaignOp) && nearPylon) {
            return TASK_ASSAULT_REFUGE;
        }
        if (trapW >= 0.45F && (nearPylon || trauma >= 0.30F)) {
            return TASK_ASSAULT_REFUGE;
        }
        if ("SYNAPTIC_CONSOLIDATION".equals(campaignOp) && !frenzy && hasNode && hp < 0.70F) {
            return TASK_REGROUP_RECOVERY;
        }
        if (nearPylon && ("BREACHER".equals(role) || state.getInt(HiveHtnWorldState.KEY_NEARBY_ALLIES, 0) >= 1)) {
            return TASK_ASSAULT_REFUGE;
        }
        if (shieldW >= 0.45F && !frenzy && state.getBool(HiveHtnWorldState.KEY_HAS_TARGET)) {
            return TASK_PREPARE_AMBUSH;
        }
        if ("PINCER_ASSAULT".equals(campaignOp) && !frenzy && state.getBool(HiveHtnWorldState.KEY_HAS_TARGET)) {
            return TASK_PREPARE_AMBUSH;
        }
        if (aerialW >= 0.45F
                && state.getBool(HiveHtnWorldState.KEY_HAS_TARGET)
                && HiveHtnDomains.ID_SPITTER.equals(arch)) {
            return TASK_HUNT_PLAYER;
        }
        if ("FLANKER".equals(role)
                || (!frenzy
                        && state.getBool(HiveHtnWorldState.KEY_HAS_TARGET)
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
                state -> state.getBool(HiveHtnWorldState.KEY_NEAR_PYLON)
                        && !state.getBool(HiveHtnWorldState.KEY_DESYNCED),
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
                state -> state.set(
                        HiveHtnWorldState.KEY_HP_RATIO,
                        Math.min(1.0F, state.getFloat(HiveHtnWorldState.KEY_HP_RATIO, 0.4F) + 0.25F)),
                "REGROUP_NODE"));

        // Compound tactical tasks
        domain.register(new Compound(
                TASK_ASSAULT_REFUGE,
                List.of(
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

        domain.register(new Compound(
                TASK_PREPARE_AMBUSH,
                List.of(
                        new Method(
                                "stealth_flank_ambush",
                                state -> state.getBool(HiveHtnWorldState.KEY_HAS_TARGET)
                                        && !state.getBool(HiveHtnWorldState.KEY_FRENZY),
                                List.of("MOVE_FLANK_SLOT", "HOLD_AMBUSH_COVER", "FLANK_STRIKE")),
                        new Method(
                                "sensory_flank",
                                state -> state.getFloat(HiveHtnWorldState.KEY_SENSORY_CONF, 0.0F) >= 0.20F,
                                List.of("INVESTIGATE_CONTACT", "MOVE_FLANK_SLOT", "FLANK_STRIKE")))));

        domain.register(new Compound(
                TASK_HUNT_PLAYER,
                List.of(
                        new Method(
                                "direct_pursuit",
                                state -> state.getBool(HiveHtnWorldState.KEY_HAS_TARGET),
                                List.of("PIN_TARGET", "PRESSURE_STRIKE")),
                        new Method(
                                "sensory_hunt",
                                state -> state.getFloat(HiveHtnWorldState.KEY_SENSORY_CONF, 0.0F) >= 0.12F,
                                List.of("INVESTIGATE_CONTACT", "PRESSURE_STRIKE")))));

        domain.register(new Compound(
                TASK_REGROUP_RECOVERY,
                List.of(
                        new Method(
                                "shelter_and_node",
                                state -> state.getBool(HiveHtnWorldState.KEY_HAS_NODE)
                                        && !state.getBool(HiveHtnWorldState.KEY_DESYNCED),
                                List.of("SEEK_SHELTER_COVER", "REGROUP_NODE")),
                        new Method("cover_fallback", state -> true, List.of("SEEK_SHELTER_COVER")))));

        return domain;
    }
}
