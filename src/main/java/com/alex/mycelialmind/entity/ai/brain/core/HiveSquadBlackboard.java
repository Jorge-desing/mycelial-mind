package com.alex.mycelialmind.entity.ai.brain.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Dynamic per-{@link ServerLevel} collective Squad Blackboard implementing:
 * <ul>
 *   <li>Spatial dynamic squad clustering (up to {@value #MAX_SQUAD_MEMBERS} allies within {@value #SQUAD_JOIN_RADIUS}m)</li>
 *   <li>Dynamic role leasing ({@link SquadTacticalRole#VANGUARD}, {@link SquadTacticalRole#FLANKER},
 *       {@link SquadTacticalRole#RANGED_SUPPORT}, {@link SquadTacticalRole#BREACHER})</li>
 *   <li>Zero-raytrace shared sensory propagation across squadmates</li>
 *   <li>Diegetic Quorum Fracture on anchor death/desync and whole-squad Decoy/FalseEngram poisoning</li>
 * </ul>
 */
public final class HiveSquadBlackboard {
    public static final double SQUAD_JOIN_RADIUS = 22.0D;
    public static final int MAX_SQUAD_MEMBERS = 8;
    public static final long SHARED_TARGET_TTL_TICKS = 120L;
    public static final long MEMBER_STALE_TICKS = 200L;
    public static final int DEFAULT_FRACTURE_TICKS = 80;

    public enum SquadTacticalRole {
        VANGUARD,
        FLANKER,
        RANGED_SUPPORT,
        BREACHER
    }

    public record MemberCandidate(UUID id, int priority, boolean rangedCapable, boolean breacherCapable) {}

    public record SquadHabitDirective(float shieldWeight, float aerialWeight, float trapWeight) {
        public static final SquadHabitDirective NONE = new SquadHabitDirective(0.0F, 0.0F, 0.0F);
    }

    public record SharedTargetSnapshot(
            @Nullable UUID targetId,
            BlockPos targetPos,
            double vx,
            double vy,
            double vz,
            long publishedTick,
            boolean poisonedByDecoy) {}

    public record MemberRegistration(
            int squadId, SquadTacticalRole role, boolean anchor, boolean fractured, boolean poisoned) {}

    public static final class SquadMember {
        private final UUID id;
        private BlockPos lastPos;
        private int priority;
        private boolean rangedCapable;
        private boolean breacherCapable;
        private SquadTacticalRole role = SquadTacticalRole.VANGUARD;
        private long lastHeartbeatTick;

        private SquadMember(
                UUID id, BlockPos pos, int priority, boolean rangedCapable, boolean breacherCapable, long gameTime) {
            this.id = id;
            this.lastPos = pos.immutable();
            this.priority = priority;
            this.rangedCapable = rangedCapable;
            this.breacherCapable = breacherCapable;
            this.lastHeartbeatTick = gameTime;
        }

        public UUID id() {
            return this.id;
        }

        public SquadTacticalRole role() {
            return this.role;
        }
    }

    public static final class Squad {
        private final int squadId;
        private final int strainOrdinal;

        @Nullable
        private UUID anchorId;

        private final Map<UUID, SquadMember> members = new LinkedHashMap<>();
        private final Map<String, HiveSquadBarrier> barriers = new LinkedHashMap<>();

        @Nullable
        private SharedTargetSnapshot sharedTarget;

        private long fracturedUntilTick = 0L;

        private Squad(int squadId, int strainOrdinal) {
            this.squadId = squadId;
            this.strainOrdinal = strainOrdinal;
        }

        public int squadId() {
            return this.squadId;
        }

        @Nullable
        public UUID anchorId() {
            return this.anchorId;
        }

        public int size() {
            return this.members.size();
        }

        public boolean isFractured(long gameTime) {
            return gameTime < this.fracturedUntilTick;
        }

        @Nullable
        public SharedTargetSnapshot sharedTarget(long gameTime) {
            if (isFractured(gameTime) || this.sharedTarget == null) {
                return null;
            }
            if ((gameTime - this.sharedTarget.publishedTick()) > SHARED_TARGET_TTL_TICKS) {
                this.sharedTarget = null;
                return null;
            }
            return this.sharedTarget;
        }

        private BlockPos centroid() {
            if (this.members.isEmpty()) {
                return BlockPos.ZERO;
            }
            long sx = 0L;
            long sy = 0L;
            long sz = 0L;
            int n = 0;
            for (SquadMember m : this.members.values()) {
                sx += m.lastPos.getX();
                sy += m.lastPos.getY();
                sz += m.lastPos.getZ();
                n++;
            }
            return new BlockPos((int) (sx / n), (int) (sy / n), (int) (sz / n));
        }

        private void rebalanceRoles() {
            rebalanceRoles(null);
        }

        private void rebalanceRoles(@Nullable SquadHabitDirective directive) {
            if (this.members.isEmpty()) {
                this.anchorId = null;
                return;
            }
            List<MemberCandidate> list = new ArrayList<>(this.members.size());
            for (SquadMember m : this.members.values()) {
                list.add(new MemberCandidate(m.id, m.priority, m.rangedCapable, m.breacherCapable));
            }
            Map<UUID, SquadTacticalRole> roles = assignRolesForMembers(list, directive);
            UUID bestAnchor = null;
            int bestPriority = Integer.MIN_VALUE;
            for (SquadMember m : this.members.values()) {
                SquadTacticalRole assigned = roles.get(m.id);
                if (assigned != null) {
                    m.role = assigned;
                }
                if (m.priority > bestPriority
                        || (m.priority == bestPriority && bestAnchor != null && m.id.compareTo(bestAnchor) < 0)) {
                    bestPriority = m.priority;
                    bestAnchor = m.id;
                }
            }
            this.anchorId = bestAnchor;
        }
    }

    private static final class LevelSquads {
        private int nextSquadId = 1;
        private final Map<Integer, Squad> squads = new LinkedHashMap<>();
        private final Map<UUID, Integer> memberToSquad = new LinkedHashMap<>();
    }

    private static final Map<ServerLevel, LevelSquads> LEVEL_SQUADS = new IdentityHashMap<>();

    private HiveSquadBlackboard() {}

    /**
     * Pure deterministic role allocator tested directly in headless JUnit 6.
     */
    public static Map<UUID, SquadTacticalRole> assignRolesForMembers(List<MemberCandidate> members) {
        return assignRolesForMembers(members, SquadHabitDirective.NONE);
    }

    /**
     * Habit-weighted deterministic role allocator: shifts squad quotas when
     * shield-turtle, aerial-kiter, or trap-engineer habits are active.
     */
    public static Map<UUID, SquadTacticalRole> assignRolesForMembers(
            List<MemberCandidate> members, @Nullable SquadHabitDirective directive) {
        Map<UUID, SquadTacticalRole> out = new LinkedHashMap<>();
        if (members == null || members.isEmpty()) {
            return out;
        }
        SquadHabitDirective dir = directive != null ? directive : SquadHabitDirective.NONE;
        int maxBreachers = dir.shieldWeight() >= 0.45F ? 2 : 1;
        int maxFlankers = dir.trapWeight() >= 0.45F ? 1 : 2;
        boolean prioritizeRanged = dir.aerialWeight() >= 0.45F;

        List<MemberCandidate> sorted = new ArrayList<>(members);
        sorted.sort(
                Comparator.comparingInt(MemberCandidate::priority).reversed().thenComparing(MemberCandidate::id));

        boolean vanguardAssigned = false;
        int breachersAssigned = 0;
        int flankersAssigned = 0;

        for (MemberCandidate m : sorted) {
            if (m.rangedCapable() && (vanguardAssigned || prioritizeRanged)) {
                out.put(m.id(), SquadTacticalRole.RANGED_SUPPORT);
            } else if (!vanguardAssigned && !m.rangedCapable()) {
                out.put(m.id(), SquadTacticalRole.VANGUARD);
                vanguardAssigned = true;
            } else if (m.breacherCapable() && breachersAssigned < maxBreachers) {
                out.put(m.id(), SquadTacticalRole.BREACHER);
                breachersAssigned++;
            } else if (m.rangedCapable()) {
                out.put(m.id(), SquadTacticalRole.RANGED_SUPPORT);
            } else if (flankersAssigned < maxFlankers || !vanguardAssigned) {
                if (!vanguardAssigned) {
                    out.put(m.id(), SquadTacticalRole.VANGUARD);
                    vanguardAssigned = true;
                } else {
                    out.put(m.id(), SquadTacticalRole.FLANKER);
                    flankersAssigned++;
                }
            } else {
                out.put(m.id(), SquadTacticalRole.VANGUARD);
            }
        }
        return out;
    }

    public static MemberRegistration registerOrUpdateMember(
            ServerLevel level,
            UUID entityId,
            BlockPos pos,
            int strainOrdinal,
            int priority,
            boolean rangedCapable,
            boolean breacherCapable,
            long gameTime) {
        return registerOrUpdateMember(
                level, entityId, pos, strainOrdinal, priority, rangedCapable, breacherCapable, gameTime, null);
    }

    public static MemberRegistration registerOrUpdateMember(
            ServerLevel level,
            UUID entityId,
            BlockPos pos,
            int strainOrdinal,
            int priority,
            boolean rangedCapable,
            boolean breacherCapable,
            long gameTime,
            @Nullable SquadHabitDirective directive) {
        LevelSquads state = getOrCreateState(level);
        pruneStale(state, gameTime);

        Squad current = findSquadByMember(state, entityId);
        if (current != null && current.strainOrdinal != strainOrdinal) {
            removeMemberInternal(state, entityId, gameTime, false);
            current = null;
        }

        if (current == null) {
            current = findNearestCompatibleSquad(state, pos, strainOrdinal);
            if (current == null) {
                int id = state.nextSquadId++;
                current = new Squad(id, strainOrdinal);
                state.squads.put(id, current);
            }
        }

        SquadMember member = current.members.get(entityId);
        if (member == null) {
            member = new SquadMember(entityId, pos, priority, rangedCapable, breacherCapable, gameTime);
            current.members.put(entityId, member);
            state.memberToSquad.put(entityId, current.squadId);
        } else {
            member.lastPos = pos.immutable();
            member.priority = priority;
            member.rangedCapable = rangedCapable;
            member.breacherCapable = breacherCapable;
            member.lastHeartbeatTick = gameTime;
        }
        current.rebalanceRoles(directive);

        SharedTargetSnapshot shared = current.sharedTarget(gameTime);
        return new MemberRegistration(
                current.squadId,
                member.role,
                entityId.equals(current.anchorId),
                current.isFractured(gameTime),
                shared != null && shared.poisonedByDecoy());
    }

    public static void publishTarget(
            @Nullable ServerLevel level,
            UUID memberId,
            @Nullable UUID targetId,
            BlockPos targetPos,
            double vx,
            double vy,
            double vz,
            long gameTime) {
        if (level == null || memberId == null || targetPos == null) {
            return;
        }
        LevelSquads state = LEVEL_SQUADS.get(level);
        Squad squad = state != null ? findSquadByMember(state, memberId) : null;
        if (squad == null || squad.isFractured(gameTime)) {
            return;
        }
        squad.sharedTarget = new SharedTargetSnapshot(targetId, targetPos.immutable(), vx, vy, vz, gameTime, false);
    }

    @Nullable
    public static SharedTargetSnapshot readSharedTarget(@Nullable ServerLevel level, UUID memberId, long gameTime) {
        if (level == null || memberId == null) {
            return null;
        }
        LevelSquads state = LEVEL_SQUADS.get(level);
        Squad squad = state != null ? findSquadByMember(state, memberId) : null;
        return squad != null ? squad.sharedTarget(gameTime) : null;
    }

    @Nullable
    public static SquadTacticalRole getAssignedRole(@Nullable ServerLevel level, UUID memberId) {
        if (level == null || memberId == null) {
            return null;
        }
        LevelSquads state = LEVEL_SQUADS.get(level);
        Squad squad = state != null ? findSquadByMember(state, memberId) : null;
        if (squad == null) {
            return null;
        }
        SquadMember m = squad.members.get(memberId);
        return m != null ? m.role : null;
    }

    public static boolean isMemberFractured(@Nullable ServerLevel level, UUID memberId, long gameTime) {
        if (level == null || memberId == null) {
            return false;
        }
        LevelSquads state = LEVEL_SQUADS.get(level);
        Squad squad = state != null ? findSquadByMember(state, memberId) : null;
        return squad != null && squad.isFractured(gameTime);
    }

    public static boolean hasSquadPeers(@Nullable ServerLevel level, UUID memberId) {
        LevelSquads state = level != null ? LEVEL_SQUADS.get(level) : null;
        Squad squad = state != null ? findSquadByMember(state, memberId) : null;
        return squad != null && squad.members.size() > 1;
    }

    public static boolean isSquadAnchor(@Nullable ServerLevel level, UUID memberId) {
        LevelSquads state = level != null && memberId != null ? LEVEL_SQUADS.get(level) : null;
        Squad squad = state != null ? findSquadByMember(state, memberId) : null;
        return squad != null && memberId.equals(squad.anchorId);
    }

    public static boolean triggerQuorumFracture(
            @Nullable ServerLevel level, UUID anchorId, int durationTicks, long gameTime) {
        if (level == null || anchorId == null || durationTicks <= 0) {
            return false;
        }
        LevelSquads state = LEVEL_SQUADS.get(level);
        Squad squad = state != null ? findSquadByMember(state, anchorId) : null;
        if (squad == null || !anchorId.equals(squad.anchorId)) {
            return false;
        }
        squad.sharedTarget = null;
        squad.fracturedUntilTick = Math.max(squad.fracturedUntilTick, gameTime + durationTicks);
        for (HiveSquadBarrier b : squad.barriers.values()) {
            b.breakBarrier("quorum_fracture");
        }
        return true;
    }

    public static boolean arriveAtBarrier(
            @Nullable ServerLevel level, UUID memberId, String barrierKey, long gameTime) {
        if (level == null || memberId == null || barrierKey == null || barrierKey.isBlank()) {
            return false;
        }
        LevelSquads state = LEVEL_SQUADS.get(level);
        Squad squad = state != null ? findSquadByMember(state, memberId) : null;
        if (squad == null || squad.isFractured(gameTime)) {
            return false;
        }
        HiveSquadBarrier barrier = squad.barriers.computeIfAbsent(barrierKey, k -> new HiveSquadBarrier(k, gameTime));
        if (barrier.isBroken()) {
            return false;
        }
        barrier.arrive(memberId, gameTime);
        return true;
    }

    public static boolean isBarrierReleased(
            @Nullable ServerLevel level, UUID memberId, String barrierKey, int timeoutTicks, long gameTime) {
        if (level == null || memberId == null || barrierKey == null || barrierKey.isBlank()) {
            return true;
        }
        LevelSquads state = LEVEL_SQUADS.get(level);
        Squad squad = state != null ? findSquadByMember(state, memberId) : null;
        if (squad == null) {
            return true;
        }
        if (squad.isFractured(gameTime)) {
            return false;
        }
        HiveSquadBarrier barrier = squad.barriers.computeIfAbsent(barrierKey, k -> new HiveSquadBarrier(k, gameTime));
        barrier.arrive(memberId, gameTime);
        int required = Math.min(2, Math.max(1, squad.members.size()));
        return barrier.isReleased(required, timeoutTicks, gameTime);
    }

    public static boolean isBarrierBroken(
            @Nullable ServerLevel level, UUID memberId, String barrierKey, long gameTime) {
        if (level == null || memberId == null) {
            return false;
        }
        LevelSquads state = LEVEL_SQUADS.get(level);
        Squad squad = state != null ? findSquadByMember(state, memberId) : null;
        if (squad == null) {
            return false;
        }
        if (squad.isFractured(gameTime)) {
            return true;
        }
        if (barrierKey == null || barrierKey.isBlank()) {
            return false;
        }
        HiveSquadBarrier barrier = squad.barriers.get(barrierKey);
        return barrier != null && barrier.isBroken();
    }

    public static String describeBarrierStatus(
            @Nullable ServerLevel level, UUID memberId, String barrierKey, long gameTime) {
        if (level == null || memberId == null) {
            return "NONE";
        }
        LevelSquads state = LEVEL_SQUADS.get(level);
        Squad squad = state != null ? findSquadByMember(state, memberId) : null;
        if (squad == null) {
            return "SOLO";
        }
        if (squad.isFractured(gameTime)) {
            return "BROKEN";
        }
        if (barrierKey == null || barrierKey.isBlank()) {
            return "READY";
        }
        HiveSquadBarrier barrier = squad.barriers.get(barrierKey);
        if (barrier == null) {
            return "IDLE";
        }
        if (barrier.isBroken()) {
            return "BROKEN";
        }
        if (barrier.isReleasedFlag()) {
            return "RELEASED";
        }
        int required = Math.min(2, Math.max(1, squad.members.size()));
        return "WAITING(" + barrier.arrivedCount() + "/" + required + ")";
    }

    public static int poisonSquadWithDecoy(
            @Nullable ServerLevel level, BlockPos origin, double radius, BlockPos decoyPos, long gameTime) {
        if (level == null || origin == null || decoyPos == null) {
            return 0;
        }
        LevelSquads state = LEVEL_SQUADS.get(level);
        if (state == null || state.squads.isEmpty()) {
            return 0;
        }
        double radiusSq = Math.max(4.0D, radius * radius);
        int poisoned = 0;
        for (Squad squad : state.squads.values()) {
            if (squad.members.isEmpty() || squad.isFractured(gameTime)) {
                continue;
            }
            if (squad.centroid().distSqr(origin) <= radiusSq) {
                squad.sharedTarget =
                        new SharedTargetSnapshot(null, decoyPos.immutable(), 0.0D, 0.0D, 0.0D, gameTime, true);
                poisoned++;
            }
        }
        return poisoned;
    }

    public static boolean onMemberDeath(@Nullable ServerLevel level, UUID deadId, long gameTime) {
        if (level == null || deadId == null) {
            return false;
        }
        LevelSquads state = LEVEL_SQUADS.get(level);
        return state != null && removeMemberInternal(state, deadId, gameTime, true);
    }

    public static List<String> describeSquadsNear(
            @Nullable ServerLevel level, BlockPos origin, double radius, long gameTime) {
        if (level == null || origin == null) {
            return List.of();
        }
        LevelSquads state = LEVEL_SQUADS.get(level);
        if (state == null) {
            return List.of();
        }
        double rSq = Math.max(4.0D, radius * radius);
        List<String> lines = new ArrayList<>();
        for (Squad squad : state.squads.values()) {
            if (squad.members.isEmpty() || squad.centroid().distSqr(origin) > rSq) {
                continue;
            }
            StringBuilder roles = new StringBuilder();
            for (SquadMember m : squad.members.values()) {
                if (!roles.isEmpty()) {
                    roles.append(',');
                }
                roles.append(m.role.name());
                if (m.id.equals(squad.anchorId)) {
                    roles.append('*');
                }
            }
            SharedTargetSnapshot target = squad.sharedTarget(gameTime);
            String targetStr = target != null
                    ? String.format(
                            Locale.ROOT,
                            "(%d,%d,%d)%s",
                            target.targetPos().getX(),
                            target.targetPos().getY(),
                            target.targetPos().getZ(),
                            target.poisonedByDecoy() ? "[POISONED]" : "")
                    : "none";
            lines.add(String.format(
                    Locale.ROOT,
                    "squad#%d size=%d [%s] target=%s%s",
                    squad.squadId,
                    squad.members.size(),
                    roles,
                    targetStr,
                    squad.isFractured(gameTime) ? " [FRACTURED]" : ""));
        }
        return lines;
    }

    public static void clearLevel(@Nullable ServerLevel level) {
        if (level != null) {
            LEVEL_SQUADS.remove(level);
        }
    }

    private static LevelSquads getOrCreateState(ServerLevel level) {
        return LEVEL_SQUADS.computeIfAbsent(level, unused -> new LevelSquads());
    }

    @Nullable
    private static Squad findSquadByMember(LevelSquads state, UUID memberId) {
        Integer squadId = state.memberToSquad.get(memberId);
        return squadId != null ? state.squads.get(squadId) : null;
    }

    @Nullable
    private static Squad findNearestCompatibleSquad(LevelSquads state, BlockPos pos, int strainOrdinal) {
        double maxDistSq = SQUAD_JOIN_RADIUS * SQUAD_JOIN_RADIUS;
        Squad best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (Squad candidate : state.squads.values()) {
            if (candidate.strainOrdinal != strainOrdinal || candidate.members.size() >= MAX_SQUAD_MEMBERS) {
                continue;
            }
            double dSq = candidate.centroid().distSqr(pos);
            if (dSq <= maxDistSq && dSq < bestDistSq) {
                bestDistSq = dSq;
                best = candidate;
            }
        }
        return best;
    }

    private static boolean removeMemberInternal(
            LevelSquads state, UUID memberId, long gameTime, boolean fractureOnAnchorLoss) {
        Integer squadId = state.memberToSquad.remove(memberId);
        if (squadId == null) {
            return false;
        }
        Squad squad = state.squads.get(squadId);
        if (squad == null) {
            return false;
        }
        boolean wasAnchor = memberId.equals(squad.anchorId);
        squad.members.remove(memberId);
        if (squad.members.isEmpty()) {
            state.squads.remove(squadId);
            return wasAnchor;
        }
        boolean fractured = false;
        if (fractureOnAnchorLoss && wasAnchor) {
            squad.sharedTarget = null;
            squad.fracturedUntilTick = Math.max(squad.fracturedUntilTick, gameTime + DEFAULT_FRACTURE_TICKS);
            for (HiveSquadBarrier b : squad.barriers.values()) {
                b.breakBarrier("quorum_fracture");
            }
            fractured = true;
        }
        squad.rebalanceRoles();
        return fractured;
    }

    private static void pruneStale(LevelSquads state, long gameTime) {
        Iterator<Map.Entry<Integer, Squad>> squadIt = state.squads.entrySet().iterator();
        while (squadIt.hasNext()) {
            Squad squad = squadIt.next().getValue();
            boolean removedAny = false;
            Iterator<Map.Entry<UUID, SquadMember>> memIt =
                    squad.members.entrySet().iterator();
            while (memIt.hasNext()) {
                SquadMember m = memIt.next().getValue();
                if ((gameTime - m.lastHeartbeatTick) > MEMBER_STALE_TICKS) {
                    memIt.remove();
                    state.memberToSquad.remove(m.id);
                    removedAny = true;
                }
            }
            if (squad.members.isEmpty()) {
                squadIt.remove();
            } else if (removedAny) {
                squad.rebalanceRoles();
            }
        }
    }
}
