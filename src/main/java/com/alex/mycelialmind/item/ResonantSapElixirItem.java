package com.alex.mycelialmind.item;

import com.alex.mycelialmind.registry.ModEffects;
import com.alex.mycelialmind.registry.ModParticles;
import com.alex.mycelialmind.registry.ModSounds;
import com.alex.mycelialmind.util.MycelialParticles;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/**
 * Refined subterranean potion synthesized from Root Sap Vial and Root Heart Resin.
 * Grants long subterranean exploration buffs, purges Mycelial Infection and Spore Rot,
 * and shields users against toxic Spore Updraft Vent exposure.
 */
public class ResonantSapElixirItem extends AbstractSapDrinkItem {
    public ResonantSapElixirItem(Properties properties) {
        super(properties, 28, "tooltip.mycelialmind.item.resonant_sap_elixir", ChatFormatting.GOLD);
    }

    @Override
    protected void applyDrinkEffects(ServerLevel serverLevel, LivingEntity entity) {
        entity.removeEffectsCuredBy(ModEffects.MYCELIAL_ANTIDOTE_CURE);
        entity.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 4800, 0));
        entity.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 1800, 0));
        entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 240, 0));
        entity.addEffect(new MobEffectInstance(ModEffects.SYNAPTIC_INSIGHT, 1200, 0));

        MycelialParticles.antidote(serverLevel, entity, true);
        serverLevel.sendParticles(
                ModParticles.BIO_LUME.get(),
                entity.getX(),
                entity.getY(0.5D),
                entity.getZ(),
                14,
                0.35D,
                0.35D,
                0.35D,
                0.04D);
        serverLevel.playSound(
                null, entity.blockPosition(), ModSounds.RESONANT_ELIXIR_DRINK.get(), SoundSource.PLAYERS, 0.90F, 1.05F);
    }
}
