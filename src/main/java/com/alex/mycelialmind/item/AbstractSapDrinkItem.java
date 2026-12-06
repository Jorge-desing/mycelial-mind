package com.alex.mycelialmind.item;

import com.alex.mycelialmind.registry.ModSounds;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/**
 * Shared base for glass-bottled botanical sap drinks (use animation, sounds, bottle return, and tooltip).
 */
public abstract class AbstractSapDrinkItem extends Item {
    private final int useDurationTicks;
    private final String tooltipKey;
    private final ChatFormatting tooltipColor;

    protected AbstractSapDrinkItem(
            Properties properties, int useDurationTicks, String tooltipKey, ChatFormatting tooltipColor) {
        super(properties);
        this.useDurationTicks = useDurationTicks;
        this.tooltipKey = tooltipKey;
        this.tooltipColor = tooltipColor;
    }

    protected abstract void applyDrinkEffects(ServerLevel serverLevel, LivingEntity entity);

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (level instanceof ServerLevel serverLevel) {
            applyDrinkEffects(serverLevel, entity);
        }
        if (entity instanceof Player player && !player.getAbilities().instabuild) {
            stack.shrink(1);
            if (stack.isEmpty()) {
                return new ItemStack(Items.GLASS_BOTTLE);
            }
            ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
            if (!player.getInventory().add(bottle)) {
                player.drop(bottle, false);
            }
        } else if (!(entity instanceof Player)) {
            stack.shrink(1);
        }
        return stack;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return useDurationTicks;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public SoundEvent getDrinkingSound() {
        return ModSounds.RESONANT_ELIXIR_DRINK.get();
    }

    @Override
    public SoundEvent getEatingSound() {
        return ModSounds.RESONANT_ELIXIR_DRINK.get();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(tooltipKey).withStyle(tooltipColor));
    }
}
