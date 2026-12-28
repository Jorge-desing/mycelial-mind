package com.alex.mycelialmind.entity;

import com.alex.mycelialmind.entity.ai.brain.core.BrainActivityGroup;
import com.alex.mycelialmind.entity.ai.brain.core.CustomBehaviour;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrain;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainFactory;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainUtils;
import com.alex.mycelialmind.entity.ai.brain.hive.HiveBrainBridge;
import com.alex.mycelialmind.entity.ai.brain.hive.HiveMindSensor;
import com.alex.mycelialmind.entity.ai.brain.sensor.HiveSensor;
import com.alex.mycelialmind.entity.ai.brain.sensor.HurtBySensor;
import com.alex.mycelialmind.entity.ai.brain.sensor.IncomingProjectilesSensor;
import com.alex.mycelialmind.entity.ai.brain.sensor.NearbyLivingEntitySensor;
import com.alex.mycelialmind.entity.ai.brain.sensor.NearbyPlayersSensor;
import com.alex.mycelialmind.entity.ai.brain.steering.HiveContextSteering;
import com.alex.mycelialmind.registry.ModMemoryTypes;
import com.alex.mycelialmind.registry.ModParticles;
import com.alex.mycelialmind.registry.ModSounds;
import com.alex.mycelialmind.world.PurificationZoneTracker;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Hostile aerial interceptor spawned as the diegetic counter-adaptation to {@code AERIAL_KITER}.
 * Orbits aloft using 3D {@link HiveContextSteering}, telegraphs dives, applies brief Mycelial Ballast
 * ({@code stopFallFlying} + short slowness) on unblocked strikes, and is stunned/grounded when
 * parried by a shield, repelled by Pylon protection, or disrupted by {@code Desync}.
 */
public class SporeRaptorEntity extends MycelialMob {
    public static final int TELEGRAPH_DURATION_TICKS = 10;
    public static final int DIVE_TIMEOUT_TICKS = 36;
    public static final int DIVE_COOLDOWN_TICKS = 90;
    public static final int SHIELD_PARRY_STUN_TICKS = 40;
    public static final int BALLAST_SLOWNESS_TICKS = 50;

    public enum DivePhase {
        ORBIT,
        TELEGRAPH,
        DIVE,
        GROUNDED_STUN
    }

    private DivePhase divePhase = DivePhase.ORBIT;
    private int phaseTicksRemaining = 0;
    private int diveCooldownTicks = 20;
    private float orbitAngle = 0.0F;

    @Nullable
    private Vec3 diveTargetPos;

    public SporeRaptorEntity(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
        this.moveControl = new FlyingMoveControl(this, 20, true);
        this.setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 22.0D)
                .add(Attributes.FLYING_SPEED, 0.44D)
                .add(Attributes.MOVEMENT_SPEED, 0.30D)
                .add(Attributes.ATTACK_DAMAGE, 5.0D)
                .add(Attributes.FOLLOW_RANGE, 28.0D);
    }

    @Override
    protected void registerGoals() {
        // Driven natively by HiveBrain + 3D Context Steering.
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return HiveBrainFactory.createDefaultFlyingNavigation(this, level);
    }

    @Override
    public List<HiveSensor<MycelialMob>> getSensors() {
        return List.of(
                new NearbyLivingEntitySensor<MycelialMob>()
                        .setRadius(28)
                        .setPredicate((target, mob) -> target instanceof Player || mob.isRivalStrainTarget(target)),
                new NearbyPlayersSensor<MycelialMob>().setRadius(28),
                new HurtBySensor<>(),
                new IncomingProjectilesSensor<>(),
                new HiveMindSensor());
    }

    @Override
    public BrainActivityGroup<MycelialMob> getCoreTasks() {
        var evadeProjectile =
                new CustomBehaviour<MycelialMob>(mob -> HiveBrainBridge.performProjectileSidestep(mob, 1.35F, false));
        evadeProjectile.startCondition(mob -> !mob.isDesynced()
                && this.divePhase != DivePhase.GROUNDED_STUN
                && HiveBrainUtils.hasMemory(mob, ModMemoryTypes.INCOMING_PROJECTILE_POS.get()));
        evadeProjectile.cooldownFor(mob -> 20);
        return BrainActivityGroup.coreTasks(evadeProjectile);
    }

    @Override
    public BrainActivityGroup<MycelialMob> getIdleTasks() {
        return HiveBrainBridge.createNodeRegenIdleTasks();
    }

    @Override
    public BrainActivityGroup<MycelialMob> getFightTasks() {
        return HiveBrainBridge.createReactFightTasks(40L);
    }

    @Override
    public void onBrainTickStart(ServerLevel level, MycelialMob entity, HiveBrain<MycelialMob> brain) {
        super.onBrainTickStart(level, entity, brain);
        tickAerialCombat(level);
    }

    private void tickAerialCombat(ServerLevel level) {
        if (this.diveCooldownTicks > 0) {
            this.diveCooldownTicks--;
        }

        if (this.divePhase == DivePhase.GROUNDED_STUN) {
            this.setNoGravity(false);
            this.getNavigation().stop();
            if (this.tickCount % 5 == 0) {
                level.sendParticles(
                        ModParticles.SYNAPSE_SPARK.get(),
                        this.getX(),
                        this.getY() + 0.4D,
                        this.getZ(),
                        3,
                        0.25D,
                        0.15D,
                        0.25D,
                        0.02D);
            }
            if (this.phaseTicksRemaining > 1) {
                this.phaseTicksRemaining--;
            } else {
                this.divePhase = DivePhase.ORBIT;
                this.phaseTicksRemaining = 0;
                this.setNoGravity(true);
            }
            return;
        }

        this.setNoGravity(true);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        if (tracker.isProtected(this.blockPosition())) {
            cancelDiveToOrbit();
            BlockPos nearestPylon = HiveBrainBridge.getNearestPylonPos(this);
            Vec3 away = nearestPylon != null
                    ? this.position().subtract(Vec3.atCenterOf(nearestPylon)).normalize()
                    : new Vec3(0.0D, 0.8D, 0.0D);
            this.getNavigation()
                    .moveTo(this.getX() + away.x * 6.0D, this.getY() + 3.0D, this.getZ() + away.z * 6.0D, 1.25D);
            return;
        }

        if (this.isDesynced()) {
            cancelDiveToOrbit();
            return;
        }

        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) {
            cancelDiveToOrbit();
            return;
        }

        this.getLookControl().setLookAt(target, 35.0F, 35.0F);
        switch (this.divePhase) {
            case TELEGRAPH -> tickTelegraphPhase(level, target);
            case DIVE -> tickDivePhase(level, target);
            case ORBIT -> tickOrbitPhase(level, target, tracker);
            case GROUNDED_STUN -> {}
        }
    }

    private void tickOrbitPhase(ServerLevel level, LivingEntity target, PurificationZoneTracker tracker) {
        this.orbitAngle = (this.orbitAngle + 0.16F) % (float) (Math.PI * 2.0D);
        double desiredY = target.getY() + 5.5D;
        double tx = target.getX() + Math.cos(this.orbitAngle) * 5.0D;
        double tz = target.getZ() + Math.sin(this.orbitAngle) * 5.0D;

        BlockPos pylon = HiveBrainBridge.getNearestPylonPos(this);
        Vec3 steerDir;
        if (pylon != null) {
            steerDir = HiveContextSteering.computeContextDirection3D(
                    this.getX(),
                    this.getY(),
                    this.getZ(),
                    tx,
                    desiredY,
                    tz,
                    new double[] {pylon.getX() + 0.5D},
                    new double[] {pylon.getY() + 1.0D},
                    new double[] {pylon.getZ() + 0.5D},
                    new double[] {8.0D},
                    1,
                    1.2D);
        } else {
            steerDir = new Vec3(tx - this.getX(), desiredY - this.getY(), tz - this.getZ()).normalize();
        }
        if (steerDir.lengthSqr() > 1.0E-4D) {
            this.getNavigation()
                    .moveTo(
                            this.getX() + steerDir.x * 4.0D,
                            this.getY() + steerDir.y * 4.0D,
                            this.getZ() + steerDir.z * 4.0D,
                            1.15D);
        }

        double distSqr = this.distanceToSqr(target);
        if (this.diveCooldownTicks <= 0
                && distSqr <= 22.0D * 22.0D
                && !tracker.isProtected(target.blockPosition())
                && this.hasLineOfSight(target)) {
            this.divePhase = DivePhase.TELEGRAPH;
            this.phaseTicksRemaining = TELEGRAPH_DURATION_TICKS;
            this.diveTargetPos = target.getEyePosition();
            level.playSound(
                    null, this.blockPosition(), ModSounds.SPORE_GLIDER_HURT.get(), SoundSource.HOSTILE, 0.90F, 1.45F);
            level.sendParticles(
                    ModParticles.THERMAL_RETICLE.get(),
                    this.getX(),
                    this.getY() + 0.3D,
                    this.getZ(),
                    2,
                    0.15D,
                    0.15D,
                    0.15D,
                    0.0D);
        }
    }

    private void tickTelegraphPhase(ServerLevel level, LivingEntity target) {
        this.getNavigation().stop();
        this.setDeltaMovement(this.getDeltaMovement().scale(0.65D).add(0.0D, 0.03D, 0.0D));
        this.diveTargetPos = target.getEyePosition();
        if (this.tickCount % 3 == 0) {
            level.sendParticles(
                    ModParticles.SYNAPSE_SPARK.get(),
                    this.getX(),
                    this.getY() + 0.2D,
                    this.getZ(),
                    4,
                    0.25D,
                    0.15D,
                    0.25D,
                    0.03D);
        }
        if (this.phaseTicksRemaining > 1) {
            this.phaseTicksRemaining--;
        } else {
            this.divePhase = DivePhase.DIVE;
            this.phaseTicksRemaining = DIVE_TIMEOUT_TICKS;
        }
    }

    private void tickDivePhase(ServerLevel level, LivingEntity target) {
        Vec3 aim = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        this.diveTargetPos = aim;
        Vec3 dir = aim.subtract(this.position());
        double dist = dir.length();
        if (dist > 0.05D) {
            Vec3 vel = dir.normalize().scale(0.58D);
            this.setDeltaMovement(vel);
        }
        if (dist <= 2.0D) {
            this.doHurtTarget(target);
            this.diveCooldownTicks = DIVE_COOLDOWN_TICKS;
            cancelDiveToOrbit();
            return;
        }
        if (this.phaseTicksRemaining > 1) {
            this.phaseTicksRemaining--;
        } else {
            this.diveCooldownTicks = DIVE_COOLDOWN_TICKS / 2;
            cancelDiveToOrbit();
        }
    }

    public void requestHtnOrbit(BlockPos pos) {
        if (this.divePhase == DivePhase.DIVE) {
            cancelDiveToOrbit();
        }
    }

    public void requestHtnDive(BlockPos pos) {
        if (this.divePhase == DivePhase.ORBIT && this.diveCooldownTicks <= 0 && pos != null) {
            this.divePhase = DivePhase.TELEGRAPH;
            this.phaseTicksRemaining = TELEGRAPH_DURATION_TICKS;
            this.diveTargetPos = Vec3.atCenterOf(pos);
        }
    }

    private void cancelDiveToOrbit() {
        if (this.divePhase != DivePhase.GROUNDED_STUN) {
            this.divePhase = DivePhase.ORBIT;
            this.phaseTicksRemaining = 0;
            this.diveTargetPos = null;
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof Player player && !player.isBlocking()) {
            applyMycelialBallast(player);
        }
        return hit;
    }

    /**
     * Applies brief diegetic Mycelial Ballast on unblocked dive hits: cancels Elytra glide,
     * removes Slow Falling, dampens upward velocity, and applies brief slowness.
     */
    public static void applyMycelialBallast(Player player) {
        if (player == null || player.isCreative() || player.isSpectator()) {
            return;
        }
        if (player.isFallFlying()) {
            player.stopFallFlying();
        }
        player.removeEffect(MobEffects.SLOW_FALLING);
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, BALLAST_SLOWNESS_TICKS, 0));
        Vec3 vel = player.getDeltaMovement();
        player.setDeltaMovement(vel.x * 0.65D, Math.min(vel.y, -0.25D), vel.z * 0.65D);
        player.hurtMarked = true;
    }

    /**
     * Grounded and stunned counterplay triggered when a player blocks a dive with a shield.
     */
    public void onShieldParried(ServerLevel level, BlockPos hitPos) {
        this.divePhase = DivePhase.GROUNDED_STUN;
        this.phaseTicksRemaining = SHIELD_PARRY_STUN_TICKS;
        this.diveCooldownTicks = DIVE_COOLDOWN_TICKS;
        this.diveTargetPos = null;
        this.setNoGravity(false);
        this.getNavigation().stop();
        this.setDeltaMovement(0.0D, -0.35D, 0.0D);
        level.sendParticles(
                ModParticles.DESYNC_FRAGMENT.get(),
                this.getX(),
                this.getY() + 0.3D,
                this.getZ(),
                12,
                0.35D,
                0.25D,
                0.35D,
                0.05D);
        level.playSound(null, hitPos, ModSounds.BOSS_STAGGER_BREAK.get(), SoundSource.PLAYERS, 0.85F, 1.25F);
    }

    public DivePhase getDivePhase() {
        return this.divePhase;
    }

    public int getGroundedStunTicks() {
        return this.divePhase == DivePhase.GROUNDED_STUN ? this.phaseTicksRemaining : 0;
    }

    public void setDiveCooldownTicks(int ticks) {
        this.diveCooldownTicks = Math.max(0, ticks);
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {}

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return source.is(DamageTypeTags.IS_FALL) || super.isInvulnerableTo(source);
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * 1.35F;
    }

    @Override
    protected SoundEvent getStepSoundEvent() {
        return ModSounds.MOB_STEP_HOVER.get();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.SPORE_GLIDER_AMBIENT.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource damageSource) {
        return ModSounds.SPORE_GLIDER_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.SPORE_GLIDER_DEATH.get();
    }
}
