package com.alex.mycelialmind.entity.ai.brain.hive;

import com.alex.mycelialmind.entity.ApexMatriarchEntity;
import com.alex.mycelialmind.entity.HiveCoreBossEntity;
import com.alex.mycelialmind.entity.MycelialMob;
import com.alex.mycelialmind.entity.ai.brain.behaviour.AnimatableMeleeAttack;
import com.alex.mycelialmind.entity.ai.brain.behaviour.AvoidEntity;
import com.alex.mycelialmind.entity.ai.brain.behaviour.FleeTarget;
import com.alex.mycelialmind.entity.ai.brain.behaviour.Idle;
import com.alex.mycelialmind.entity.ai.brain.behaviour.InvalidateAttackTarget;
import com.alex.mycelialmind.entity.ai.brain.behaviour.LookAtTarget;
import com.alex.mycelialmind.entity.ai.brain.behaviour.MoveToWalkTarget;
import com.alex.mycelialmind.entity.ai.brain.behaviour.ReactToUnreachableTarget;
import com.alex.mycelialmind.entity.ai.brain.behaviour.SetPlayerLookTarget;
import com.alex.mycelialmind.entity.ai.brain.behaviour.SetRandomLookTarget;
import com.alex.mycelialmind.entity.ai.brain.behaviour.SetRandomWalkTarget;
import com.alex.mycelialmind.entity.ai.brain.behaviour.SetWalkTargetToAttackTarget;
import com.alex.mycelialmind.entity.ai.brain.behaviour.TargetOrRetaliate;
import com.alex.mycelialmind.entity.ai.brain.core.BrainActivityGroup;
import com.alex.mycelialmind.entity.ai.brain.core.CustomBehaviour;
import com.alex.mycelialmind.entity.ai.brain.core.DelayedBehaviour;
import com.alex.mycelialmind.entity.ai.brain.core.FirstApplicableBehaviour;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBehaviour;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainUtils;
import com.alex.mycelialmind.entity.ai.brain.core.OneRandomBehaviour;
import com.alex.mycelialmind.entity.ai.brain.sensor.HiveSensor;
import com.alex.mycelialmind.entity.ai.brain.sensor.HurtBySensor;
import com.alex.mycelialmind.entity.ai.brain.sensor.IncomingProjectilesSensor;
import com.alex.mycelialmind.entity.ai.brain.sensor.NearbyLivingEntitySensor;
import com.alex.mycelialmind.entity.ai.brain.sensor.NearbyPlayersSensor;
import com.alex.mycelialmind.entity.ai.brain.sensor.UnreachableTargetSensor;
import com.alex.mycelialmind.hive.EvolutionRank;
import com.alex.mycelialmind.hive.HiveMindSavedData;
import com.alex.mycelialmind.hive.HiveOrder;
import com.alex.mycelialmind.hive.StimulusType;
import com.alex.mycelialmind.registry.ModMemoryTypes;
import com.mojang.datafixers.util.Pair;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.phys.Vec3;

/**
 * Native HiveBrain facade for {@link MycelialMob}: provides typed blackboard memory accessors,
 * combat XP self-promotion, and default sensor/activity presets.
 */
public final class HiveBrainBridge {
    public static final List<Activity> FIGHT_INVESTIGATE_IDLE_PRIORITIES =
            List.of(Activity.FIGHT, Activity.INVESTIGATE, Activity.IDLE);

    private HiveBrainBridge() {}

    public static List<HiveSensor<MycelialMob>> createDefaultHiveSensors() {
        return List.of(
                new NearbyLivingEntitySensor<MycelialMob>()
                        .setPredicate((target, entity) -> target instanceof Player && !target.isSpectator()),
                new NearbyPlayersSensor<>(),
                new HurtBySensor<>(),
                new UnreachableTargetSensor<>(),
                new HiveMindSensor());
    }

    public static List<HiveSensor<MycelialMob>> createDefaultHiveSensorsWithProjectiles() {
        return List.of(
                new NearbyLivingEntitySensor<MycelialMob>()
                        .setPredicate((target, entity) -> target instanceof Player && !target.isSpectator()),
                new NearbyPlayersSensor<>(),
                new HurtBySensor<>(),
                new UnreachableTargetSensor<>(),
                new IncomingProjectilesSensor<>(),
                new HiveMindSensor());
    }

    @Nullable
    public static BlockPos getIncomingProjectilePos(LivingEntity entity) {
        return HiveBrainUtils.getMemory(entity, ModMemoryTypes.INCOMING_PROJECTILE_POS.get());
    }

    public static void performProjectileSidestep(PathfinderMob mob, float speedModifier, boolean writeWalkTarget) {
        BlockPos projPos = getIncomingProjectilePos(mob);
        if (projPos == null) {
            return;
        }
        double dx = mob.getX() - (projPos.getX() + 0.5D);
        double dz = mob.getZ() - (projPos.getZ() + 0.5D);
        double lenSq = dx * dx + dz * dz;
        double perpX;
        double perpZ;
        if (lenSq > 1.0E-4D) {
            double inv = 1.0D / Math.sqrt(lenSq);
            double sign = mob.getRandom().nextBoolean() ? 1.0D : -1.0D;
            perpX = -dz * inv * sign;
            perpZ = dx * inv * sign;
        } else {
            Vec3 look = mob.getLookAngle();
            perpX = -look.z;
            perpZ = look.x;
        }
        Vec3 dest = new Vec3(mob.getX() + perpX * 3.5D, mob.getY(), mob.getZ() + perpZ * 3.5D);
        if (writeWalkTarget) {
            mob.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(dest, speedModifier, 0));
        } else {
            mob.getNavigation().moveTo(dest.x, dest.y, dest.z, speedModifier);
        }
    }

    public static HiveBehaviour<MycelialMob> createBossTargetSyncBehaviour() {
        return new CustomBehaviour<>(boss -> {
            LivingEntity goalTarget = boss.getTarget();
            if (goalTarget != null
                    && goalTarget.isAlive()
                    && HiveBrainUtils.getMemory(boss, MemoryModuleType.ATTACK_TARGET) != goalTarget) {
                HiveBrainUtils.setTargetOfEntity(boss, goalTarget);
            }
        });
    }

    @Nullable
    public static BlockPos getSharedTargetPos(MycelialMob mob) {
        return HiveBrainUtils.getMemory(mob, ModMemoryTypes.SHARED_TARGET_POS.get());
    }

    public static float getHiveAlertLevel(MycelialMob mob) {
        return HiveBrainUtils.memoryOrDefault(mob, ModMemoryTypes.HIVE_ALERT_LEVEL.get(), () -> 0.0F);
    }

    @Nullable
    public static BlockPos getNearestNodePos(MycelialMob mob) {
        return HiveBrainUtils.getMemory(mob, ModMemoryTypes.NEAREST_NODE_POS.get());
    }

    @Nullable
    public static BlockPos getNearestPylonPos(MycelialMob mob) {
        return HiveBrainUtils.getMemory(mob, ModMemoryTypes.NEAREST_PYLON_POS.get());
    }

    public static HiveOrder getHiveOrder(MycelialMob mob) {
        return mob.getBrain()
                .getMemory(ModMemoryTypes.HIVE_ORDER.get())
                .map(HiveOrder::fromName)
                .orElse(HiveOrder.NONE);
    }

    public static int getNearbyAllyCount(MycelialMob mob) {
        return HiveBrainUtils.memoryOrDefault(mob, ModMemoryTypes.NEARBY_ALLY_COUNT.get(), () -> 0);
    }

    public static int getCombatXp(MycelialMob mob) {
        return HiveBrainUtils.memoryOrDefault(mob, ModMemoryTypes.MOB_COMBAT_XP.get(), () -> 0);
    }

    @Nullable
    public static StimulusType getLastAttackStimulus(MycelialMob mob) {
        String id = HiveBrainUtils.getMemory(mob, ModMemoryTypes.LAST_ATTACK_STIMULUS.get());
        if (id == null || id.isBlank()) {
            return null;
        }
        for (StimulusType type : StimulusType.values()) {
            if (type.id().equalsIgnoreCase(id) || type.name().equalsIgnoreCase(id)) {
                return type;
            }
        }
        return null;
    }

    public static void addCombatXp(ServerLevel level, MycelialMob mob, @Nullable StimulusType stimulus, int delta) {
        if (delta <= 0) {
            return;
        }
        int nextXp = Math.min(1000, getCombatXp(mob) + delta);
        mob.getBrain().setMemory(ModMemoryTypes.MOB_COMBAT_XP.get(), nextXp);
        if (stimulus != null) {
            mob.getBrain().setMemory(ModMemoryTypes.LAST_ATTACK_STIMULUS.get(), stimulus.id());
        }

        // Exclude only main bosses (HiveCore & ApexMatriarch); mini-bosses like SporeBehemoth remain eligible
        if (mob instanceof HiveCoreBossEntity || mob instanceof ApexMatriarchEntity) {
            return;
        }

        EvolutionRank targetRank =
                nextXp >= 250 ? EvolutionRank.ELITE : (nextXp >= 100 ? EvolutionRank.MUTATED : EvolutionRank.BASE);
        if (targetRank.ordinal() > mob.getEvolutionRank().ordinal()) {
            mob.promoteRank(targetRank);
            StimulusType feedbackType = stimulus != null ? stimulus : StimulusType.MELEE;
            HiveMindSavedData.get(level).recordStimulus(feedbackType, 2.0, level.getGameTime());
        }
    }

    public static BrainActivityGroup<MycelialMob> createCoreTasks() {
        return BrainActivityGroup.coreTasks(new LookAtTarget<>(), new MoveToWalkTarget<>());
    }

    public static BrainActivityGroup<MycelialMob> createIdleTasks() {
        return BrainActivityGroup.idleTasks(
                new FirstApplicableBehaviour<>(
                        new TargetOrRetaliate<MycelialMob>()
                                .attackablePredicate(
                                        target -> target instanceof LivingEntity living && living.isAlive()),
                        new SetPlayerLookTarget<>(),
                        new SetRandomLookTarget<>()),
                new OneRandomBehaviour<>(
                        new HiveNodeRegenBehaviour(),
                        new HiveHotspotPatrolBehaviour(),
                        new SetRandomWalkTarget<>(),
                        new Idle<>().runFor(entity -> entity.getRandom().nextInt(30, 60))));
    }

    public static BrainActivityGroup<MycelialMob> createFightTasks(int attackDelayTicks) {
        return BrainActivityGroup.fightTasks(
                new InvalidateAttackTarget<>(),
                new ReactToUnreachableTarget<MycelialMob>().afterTicks(60L),
                new SetWalkTargetToAttackTarget<>(),
                new AnimatableMeleeAttack<>(attackDelayTicks));
    }

    @SafeVarargs
    public static Map<Activity, BrainActivityGroup<? extends MycelialMob>> createInvestigateTasks(
            MemoryModuleType<?> presentMemory, HiveBehaviour<? super MycelialMob>... behaviours) {
        BrainActivityGroup<MycelialMob> investigate = new BrainActivityGroup<MycelialMob>(Activity.INVESTIGATE)
                .onlyStartWithMemoryStatus(presentMemory, MemoryStatus.VALUE_PRESENT)
                .onlyStartWithMemoryStatus(MemoryModuleType.ATTACK_TARGET, MemoryStatus.VALUE_ABSENT)
                .behaviours(behaviours);
        return Map.of(Activity.INVESTIGATE, investigate);
    }

    public static Map<Activity, BrainActivityGroup<? extends MycelialMob>> createNodeInvestigateTasks() {
        return createInvestigateTasks(
                ModMemoryTypes.NEAREST_NODE_POS.get(), new SetPlayerLookTarget<>(), new HiveNodeRegenBehaviour());
    }

    public static AvoidEntity<MycelialMob> createAvoidNonFriendlyPlayersBehaviour(
            MycelialMob self, float distance, float speed) {
        var avoid = new AvoidEntity<MycelialMob>()
                .avoiding(candidate -> candidate instanceof Player player
                        && !player.isCreative()
                        && !player.isSpectator()
                        && !MycelialMob.isFriendlyToPlayer(self, player))
                .noCloserThan(distance)
                .speedModifier(speed);
        avoid.startCondition(mob -> !mob.isDesynced());
        return avoid;
    }

    public static FleeTarget<MycelialMob> createFleeTargetBehaviour(
            float fleeDistance, float speed, Predicate<MycelialMob> condition) {
        var flee = new FleeTarget<MycelialMob>().fleeDistance(fleeDistance).speedModifier(speed);
        flee.startCondition(condition);
        return flee;
    }

    public static CustomBehaviour<MycelialMob> createProjectileSidestepBehaviour(float speed, int cooldownTicks) {
        var sidestep = new CustomBehaviour<MycelialMob>(mob -> performProjectileSidestep(mob, speed, true));
        sidestep.startCondition(mob ->
                !mob.isDesynced() && HiveBrainUtils.hasMemory(mob, ModMemoryTypes.INCOMING_PROJECTILE_POS.get()));
        sidestep.cooldownFor(mob -> cooldownTicks);
        return sidestep;
    }

    public static BrainActivityGroup<MycelialMob> createNodeRegenIdleTasks() {
        return BrainActivityGroup.idleTasks(
                new HiveNodeRegenBehaviour().startCondition(mob -> mob.getTarget() == null));
    }

    public static BrainActivityGroup<MycelialMob> createReactFightTasks(long afterTicks) {
        return BrainActivityGroup.fightTasks(new ReactToUnreachableTarget<MycelialMob>().afterTicks(afterTicks));
    }

    public static DelayedBehaviour<MycelialMob> createAttackTargetDelayedBehaviour(
            int delayTicks, Consumer<MycelialMob> action) {
        return new DelayedBehaviour<>(delayTicks) {
            @Override
            protected List<Pair<MemoryModuleType<?>, MemoryStatus>> getMemoryRequirements() {
                return List.of(Pair.of(MemoryModuleType.ATTACK_TARGET, MemoryStatus.VALUE_PRESENT));
            }

            @Override
            protected void doDelayedAction(MycelialMob entity) {
                action.accept(entity);
            }
        };
    }
}
