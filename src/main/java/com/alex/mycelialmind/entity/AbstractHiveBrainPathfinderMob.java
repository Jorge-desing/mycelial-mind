package com.alex.mycelialmind.entity;

import com.alex.mycelialmind.entity.ai.brain.core.HiveBrain;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainFactory;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainOwner;
import com.alex.mycelialmind.entity.ai.brain.core.HiveSensoryCortex;
import com.mojang.serialization.Dynamic;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Shared PathfinderMob base providing HiveBrain lifecycle, visual contact recording, and sound resolvers. */
public abstract class AbstractHiveBrainPathfinderMob<E extends AbstractHiveBrainPathfinderMob<E>> extends PathfinderMob
        implements HiveBrainOwner<E> {
    @Nullable
    private HiveBrain<E> hiveBrain;

    protected AbstractHiveBrainPathfinderMob(EntityType<? extends PathfinderMob> entityType, Level level) {
        super(entityType, level);
    }

    @SuppressWarnings("unchecked")
    protected final E brainOwner() {
        return (E) this;
    }

    @Override
    @Nullable
    public HiveBrain<E> getHiveBrain() {
        return this.hiveBrain;
    }

    @Override
    public void setHiveBrain(@Nullable HiveBrain<E> brain) {
        this.hiveBrain = brain;
    }

    public final SoundEvent resolveAmbientSound() {
        return getAmbientSound();
    }

    public final SoundEvent resolveHurtSound(DamageSource damageSource) {
        return getHurtSound(damageSource);
    }

    public final SoundEvent resolveDeathSound() {
        return getDeathSound();
    }

    @Override
    public boolean replaceVanillaBrain(Brain<E> newBrain) {
        if (newBrain == null) {
            return false;
        }
        this.brain = newBrain;
        return true;
    }

    @Override
    protected Brain.Provider<?> brainProvider() {
        return HiveBrainFactory.createProvider(brainOwner());
    }

    @Override
    protected Brain<?> makeBrain(Dynamic<?> dynamic) {
        return initializeHiveBrain(super.makeBrain(dynamic));
    }

    @SuppressWarnings("unchecked")
    private Brain<?> initializeHiveBrain(Brain<?> brain) {
        this.hiveBrain = HiveBrainFactory.initializeBrain(brainOwner(), (Brain<E>) brain);
        return brain;
    }

    protected static void recordVisualContact(
            ServerLevel level, LivingEntity observer, @Nullable LivingEntity target, HiveBrain<?> brain, float conf) {
        if (target != null && target.isAlive() && observer.hasLineOfSight(target)) {
            Vec3 vel = target.getDeltaMovement();
            brain.getSensoryCortex()
                    .recordContact(
                            target.getUUID(),
                            target.getX(),
                            target.getY(),
                            target.getZ(),
                            vel.x,
                            vel.y,
                            vel.z,
                            conf,
                            HiveSensoryCortex.Modality.VISUAL,
                            level.getGameTime(),
                            false);
        }
    }

    protected boolean isFallDamageImmune() {
        return false;
    }

    @Override
    public boolean causeFallDamage(
            float fallDistance, float multiplier, net.minecraft.world.damagesource.DamageSource source) {
        return !isFallDamageImmune() && super.causeFallDamage(fallDistance, multiplier, source);
    }

    @Override
    protected void checkFallDamage(
            double y,
            boolean onGround,
            net.minecraft.world.level.block.state.BlockState state,
            net.minecraft.core.BlockPos pos) {
        if (!isFallDamageImmune()) {
            super.checkFallDamage(y, onGround, state, pos);
        }
    }

    @Override
    public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource source) {
        return (isFallDamageImmune() && source.is(net.minecraft.tags.DamageTypeTags.IS_FALL))
                || super.isInvulnerableTo(source);
    }
}
