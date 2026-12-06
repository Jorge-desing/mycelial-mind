package com.alex.mycelialmind.item;

import com.alex.mycelialmind.registry.ModEffects;
import com.alex.mycelialmind.registry.ModSounds;
import com.alex.mycelialmind.util.MycelialParticles;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/**
 * Bottled Root Sap harvested from Root Sap Moss inside Mycelial Sinkholes.
 * Grants Slow Falling and Night Vision while soothing mild Mycelial Infection.
 */
public class RootSapVialItem extends AbstractSapDrinkItem {
    public RootSapVialItem(Properties properties) {
        super(properties, 24, "tooltip.mycelialmind.root_sap_vial", ChatFormatting.AQUA);
    }

    @Override
    protected void applyDrinkEffects(ServerLevel serverLevel, LivingEntity entity) {
        entity.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 400, 0));
        entity.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 600, 0));
        MobEffectInstance infection = entity.getEffect(ModEffects.MYCELIAL_INFECTION);
        if (infection != null) {
            if (infection.getAmplifier() <= 0) {
                entity.removeEffect(ModEffects.MYCELIAL_INFECTION);
            } else {
                entity.removeEffect(ModEffects.MYCELIAL_INFECTION);
                entity.addEffect(new MobEffectInstance(
                        ModEffects.MYCELIAL_INFECTION,
                        Math.max(40, infection.getDuration() / 2),
                        infection.getAmplifier() - 1));
            }
        }
        MycelialParticles.antidote(serverLevel, entity, false);
        serverLevel.playSound(
                null, entity.blockPosition(), ModSounds.RESONANT_ELIXIR_DRINK.get(), SoundSource.PLAYERS, 0.78F, 1.12F);
    }
}
