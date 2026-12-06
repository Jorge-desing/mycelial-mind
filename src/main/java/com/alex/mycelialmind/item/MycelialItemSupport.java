package com.alex.mycelialmind.item;

import com.alex.mycelialmind.registry.ModItems;
import java.util.function.BiFunction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Shared package-local helpers for Mycelial Mind item interactions and repairs. */
final class MycelialItemSupport {
    private MycelialItemSupport() {}

    static InteractionResultHolder<ItemStack> useRelic(
            Item item,
            Level level,
            Player player,
            InteractionHand hand,
            BiFunction<ServerLevel, ItemStack, InteractionResultHolder<ItemStack>> onServer) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            return MycelialCodexItem.tryOpenCodexFromShiftUse(level, player, stack);
        }
        if (player.getCooldowns().isOnCooldown(item)) {
            return InteractionResultHolder.fail(stack);
        }
        if (level instanceof ServerLevel serverLevel) {
            InteractionResultHolder<ItemStack> override = onServer.apply(serverLevel, stack);
            if (override != null) {
                return override;
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    static boolean isChitinOrBiomassRepair(ItemStack repair) {
        return repair.is(ModItems.CHITIN_PLATE.get()) || repair.is(ModItems.MYCELIAL_BIOMASS.get());
    }

    static InteractionResult notifyAndConsumePlacementItem(Player player, ItemStack stack, Component feedback) {
        player.displayClientMessage(feedback, true);
        if (!player.isCreative()) {
            stack.shrink(1);
        }
        return InteractionResult.CONSUME;
    }
}
