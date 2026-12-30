package com.alex.mycelialmind.util;

import com.alex.mycelialmind.hive.StimulusType;
import com.alex.mycelialmind.registry.ModParticles;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

/**
 * Server-side facade for active Mycelial Mind particle emissions.
 *
 * <p>Geometry-heavy bursts live client-side in {@code MycelialEmissions}; the
 * single-emitter contract (count 0, offsets carry radius/height, speed 1) is
 * preserved for consumables and scanner feedback.</p>
 */
public final class MycelialParticles {
    private MycelialParticles() {}

    public static void antidote(ServerLevel level, LivingEntity target, boolean concentrated) {
        level.sendParticles(
                concentrated ? ModParticles.PURGE.get() : ModParticles.RECOVERY.get(),
                target.getX(),
                target.getY(0.35),
                target.getZ(),
                0,
                Math.max(0.35, target.getBbWidth() * 0.65),
                target.getBbHeight(),
                0,
                1);
    }

    public static void counterSerum(ServerLevel level, LivingEntity target, StimulusType stimulus) {
        var particle =
                switch (stimulus) {
                    case MELEE -> ModParticles.SERUM_MELEE.get();
                    case PROJECTILE -> ModParticles.SERUM_PROJECTILE.get();
                    case FIRE -> ModParticles.SERUM_FIRE.get();
                    case EXPLOSION -> ModParticles.SERUM_EXPLOSION.get();
                    case MAGIC -> ModParticles.SERUM_MAGIC.get();
                };
        level.sendParticles(particle, target.getX(), target.getEyeY() - 0.25, target.getZ(), 1, 0, 0, 0, 0);
    }

    public static void thermalPulse(ServerLevel level, LivingEntity target) {
        level.sendParticles(
                ModParticles.SCAN.get(), target.getX(), target.getEyeY() - 0.15, target.getZ(), 1, 0, 0, 0, 0);
    }

    public static void promotion(ServerLevel level, LivingEntity mob, boolean elite) {
        double cy = mob.getY() + mob.getBbHeight() * 0.5;
        double width = Math.max(0.35, mob.getBbWidth());
        level.sendParticles(ModParticles.HIVE_PULSE.get(), mob.getX(), cy, mob.getZ(), 1, 0, 0, 0, 0);
        level.sendParticles(
                elite ? ModParticles.HIVE_EMBER.get() : ModParticles.SPORE_MOTE.get(),
                mob.getX(),
                cy,
                mob.getZ(),
                20,
                width * 0.5,
                mob.getBbHeight() * 0.4,
                width * 0.5,
                0.08);
        level.sendParticles(
                ModParticles.CHITIN_SHARD.get(),
                mob.getX(),
                cy,
                mob.getZ(),
                10,
                width * 0.4,
                mob.getBbHeight() * 0.3,
                width * 0.4,
                0.06);
    }
}
