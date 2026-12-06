package com.alex.mycelialmind.block;

import com.alex.mycelialmind.block.entity.MonumentFocusBlockEntity;
import com.alex.mycelialmind.hive.HiveCampaignProgressData;
import com.alex.mycelialmind.registry.ModParticles;
import com.alex.mycelialmind.world.PurificationZoneTracker;
import com.alex.mycelialmind.world.SynapticNodeType;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Shared helpers for altar/node zone registration, campaign gates, focus upgrades, and bottle refunds. */
final class MycelialBlockSupport {
    private MycelialBlockSupport() {}

    static BlockEntity createMonumentFocus(BlockPos pos, BlockState state) {
        return new MonumentFocusBlockEntity(pos, state);
    }

    static void registerZoneNode(Level level, BlockPos pos, @Nullable SynapticNodeType type) {
        if (level instanceof ServerLevel serverLevel) {
            PurificationZoneTracker tracker = PurificationZoneTracker.get(serverLevel);
            if (type == null) {
                tracker.addNode(pos);
            } else {
                tracker.addNode(pos, type);
            }
        }
    }

    static void removeZoneNode(BlockState state, BlockState newState, Level level, BlockPos pos) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel) {
            PurificationZoneTracker.get(serverLevel).removeNode(pos);
        }
    }

    static boolean ensureCampaignGateOpen(
            ServerLevel serverLevel,
            Player player,
            HiveCampaignProgressData.Gate gate,
            Predicate<HiveCampaignProgressData> fallbackEvidence,
            String lockedTranslationKey) {
        var campaign = HiveCampaignProgressData.get(serverLevel);
        campaign.migrateWorld(serverLevel);
        if (!player.getAbilities().instabuild && !campaign.isOpen(gate) && !fallbackEvidence.test(campaign)) {
            player.displayClientMessage(
                    Component.translatable(lockedTranslationKey).withStyle(ChatFormatting.YELLOW), true);
            return false;
        }
        return true;
    }

    static void consumeFlaskAndSpawnBioLume(
            ServerLevel serverLevel,
            BlockPos pos,
            Player player,
            ItemStack stack,
            double yOffset,
            int count,
            double spreadXZ,
            double spreadY) {
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
            ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
            if (!player.getInventory().add(bottle)) {
                player.drop(bottle, false);
            }
        }
        serverLevel.sendParticles(
                ModParticles.BIO_LUME.get(),
                pos.getX() + 0.5,
                pos.getY() + yOffset,
                pos.getZ() + 0.5,
                count,
                spreadXZ,
                spreadY,
                spreadXZ,
                0.03);
    }

    static boolean isBioScanner(ItemStack stack) {
        return stack.is(com.alex.mycelialmind.registry.ModItems.BIO_SCANNER.get());
    }

    static void recordBastionUpgrade(Level level, BlockPos pos, Player player, int tier) {
        if (level instanceof ServerLevel serverLevel && !player.isCreative()) {
            com.alex.mycelialmind.hive.SynapticMemoryRouter.routeHabit(
                    serverLevel, pos, com.alex.mycelialmind.hive.PlayerHabit.BASTION_BUILDER, 4.0D * tier);
        }
        if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
            com.alex.mycelialmind.hive.PlayerDiscoveryData.unlockMilestone(
                    serverPlayer, com.alex.mycelialmind.hive.ProgressionGoalEngine.MILESTONE_STATION_UPGRADED);
            if (tier >= 3) {
                com.alex.mycelialmind.registry.ModAdvancements.award(
                        serverPlayer, com.alex.mycelialmind.registry.ModAdvancements.BASTION_TIER3);
            }
        }
    }
}
