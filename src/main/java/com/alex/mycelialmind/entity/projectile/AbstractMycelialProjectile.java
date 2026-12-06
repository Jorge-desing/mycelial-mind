package com.alex.mycelialmind.entity.projectile;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;

/** Shared base for mycelial throwable projectiles with automatic client trail particles. */
public abstract class AbstractMycelialProjectile extends ThrowableProjectile {
    protected AbstractMycelialProjectile(EntityType<? extends ThrowableProjectile> type, Level level) {
        super(type, level);
    }

    protected AbstractMycelialProjectile(
            EntityType<? extends ThrowableProjectile> type, LivingEntity shooter, Level level) {
        super(type, shooter, level);
    }

    protected AbstractMycelialProjectile(
            EntityType<? extends ThrowableProjectile> type, double x, double y, double z, Level level) {
        super(type, x, y, z, level);
    }

    protected abstract ParticleOptions trailParticle();

    protected double trailYSpeed() {
        return 0.0D;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            this.level().addParticle(trailParticle(), this.getX(), this.getY(), this.getZ(), 0.0D, trailYSpeed(), 0.0D);
        }
    }
}
