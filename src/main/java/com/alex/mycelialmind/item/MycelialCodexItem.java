package com.alex.mycelialmind.item;

import com.alex.mycelialmind.client.screen.ClientCodexOpener;
import com.alex.mycelialmind.compat.curios.MycelialCuriosCompat;
import com.alex.mycelialmind.network.DiscoverySyncPayload;
import com.alex.mycelialmind.network.HiveSyncPayload;
import com.alex.mycelialmind.network.PostMatriarchExpeditionSyncPayload;
import com.alex.mycelialmind.registry.ModItems;
import com.alex.mycelialmind.registry.ModSounds;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Physical standalone Codex book item opening the native MycelialCodexBookScreen.
 * Also hosts the shared accessory-access policy ensuring other accessories can only
 * open the Codex when the player already owns the book (or is in Creative mode).
 */
public class MycelialCodexItem extends Item {

    public enum CodexKeyAction {
        OPEN_SCANNER,
        OPEN_BOOK,
        REQUIRE_BOOK,
        REQUIRE_SCANNER
    }

    public MycelialCodexItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        syncAndOpenBookCodex(level, player);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    /**
     * Syncs Codex progression caches from server and opens {@code MycelialCodexBookScreen} on client.
     */
    public static void syncAndOpenBookCodex(Level level, Player player) {
        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
            com.alex.mycelialmind.network.ModNetworking.sendToPlayerIfReady(
                    serverPlayer, () -> HiveSyncPayload.forPlayer(serverLevel, serverPlayer));
            DiscoverySyncPayload.syncToPlayer(serverPlayer);
            PostMatriarchExpeditionSyncPayload.syncToPlayer(serverPlayer);
            serverLevel.playSound(
                    null, player.blockPosition(), ModSounds.BIO_SCANNER_PING.get(), SoundSource.PLAYERS, 0.55F, 1.35F);
        } else if (level.isClientSide()) {
            ClientCodexOpener.openBookCodex();
        }
    }

    public static boolean hasItemInHandOrInventory(@Nullable Player player, Item item) {
        if (player == null) {
            return false;
        }
        if (player.getMainHandItem().is(item) || player.getOffhandItem().is(item)) {
            return true;
        }
        for (ItemStack invStack : player.getInventory().items) {
            if (invStack.is(item)) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasCodexBookInInventory(@Nullable Player player) {
        return hasItemInHandOrInventory(player, ModItems.MYCELIAL_CODEX.get());
    }

    public static boolean canAccessCodexFromAccessory(@Nullable Player player) {
        return player != null && (player.isCreative() || hasCodexBookInInventory(player));
    }

    public static InteractionResultHolder<ItemStack> tryOpenCodexFromShiftUse(
            Level level, Player player, ItemStack stack) {
        if (canAccessCodexFromAccessory(player)) {
            syncAndOpenBookCodex(level, player);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        if (!level.isClientSide()) {
            player.displayClientMessage(
                    Component.translatable("message.mycelialmind.codex_requires_book")
                            .withStyle(ChatFormatting.YELLOW),
                    true);
        }
        return InteractionResultHolder.pass(stack);
    }

    public static boolean hasBioScanner(@Nullable Player player) {
        return hasItemInHandOrInventory(player, ModItems.BIO_SCANNER.get())
                || MycelialCuriosCompat.hasEquippedScanner(player);
    }

    public static boolean hasNonScannerAccessory(@Nullable Player player) {
        return hasItemInHandOrInventory(player, ModItems.OVERMIND_CROWN.get())
                || MycelialCuriosCompat.hasEquippedOvermindCrown(player)
                || hasItemInHandOrInventory(player, ModItems.QUORUM_SEAL.get())
                || MycelialCuriosCompat.hasEquippedQuorumSeal(player);
    }

    /**
     * Pure decision helper for the {@code OPEN_CODEX} keybind and {@code /mycelialclient codex} command:
     * accessories can open the Codex book only when the player already has the book (or is Creative).
     */
    public static CodexKeyAction resolveCodexKeyAction(
            boolean isCreative, boolean hasScanner, boolean hasAccessory, boolean hasCodexBook) {
        if (hasScanner) {
            return CodexKeyAction.OPEN_SCANNER;
        }
        if (isCreative || hasCodexBook) {
            return CodexKeyAction.OPEN_BOOK;
        }
        if (hasAccessory) {
            return CodexKeyAction.REQUIRE_BOOK;
        }
        return CodexKeyAction.REQUIRE_SCANNER;
    }

    @Override
    public void appendHoverText(
            ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(
                Component.translatable("tooltip.mycelialmind.mycelial_codex").withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
