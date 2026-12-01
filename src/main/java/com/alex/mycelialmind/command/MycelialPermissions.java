package com.alex.mycelialmind.command;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.config.MycelialConfig;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.server.permission.PermissionAPI;
import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;
import net.neoforged.neoforge.server.permission.nodes.PermissionTypes;

/**
 * Granular NeoForge {@link PermissionAPI} nodes for {@code /mycelial}, compatible with permission mods
 * (LuckPerms, FTB Ranks) while preserving vanilla OP-level defaults and console/RCON execution.
 */
public final class MycelialPermissions {
    public static final PermissionNode<Boolean> COMMAND_STATUS = new PermissionNode<>(
            MycelialMind.MODID,
            "command.status",
            PermissionTypes.BOOLEAN,
            (player, playerUUID, contexts) ->
                    MycelialConfig.readBooleanSafe(MycelialConfig.COMMAND_STATUS_PUBLIC)
                            || (player != null && player.hasPermissions(2))
    );

    public static final PermissionNode<Boolean> COMMAND_ADMIN = new PermissionNode<>(
            MycelialMind.MODID,
            "command.admin",
            PermissionTypes.BOOLEAN,
            (player, playerUUID, contexts) -> player != null && player.hasPermissions(2)
    );

    public static final PermissionNode<Boolean> COMMAND_DEBUG = new PermissionNode<>(
            MycelialMind.MODID,
            "command.debug",
            PermissionTypes.BOOLEAN,
            (player, playerUUID, contexts) -> player != null && player.hasPermissions(2)
    );

    static {
        COMMAND_STATUS.setInformation(
                Component.translatable("permission.mycelialmind.command.status"),
                Component.translatable("permission.mycelialmind.command.status.desc")
        );
        COMMAND_ADMIN.setInformation(
                Component.translatable("permission.mycelialmind.command.admin"),
                Component.translatable("permission.mycelialmind.command.admin.desc")
        );
        COMMAND_DEBUG.setInformation(
                Component.translatable("permission.mycelialmind.command.debug"),
                Component.translatable("permission.mycelialmind.command.debug.desc")
        );
    }

    private MycelialPermissions() {
    }

    @SubscribeEvent
    public static void onGatherPermissions(PermissionGatherEvent.Nodes event) {
        event.addNodes(COMMAND_STATUS, COMMAND_ADMIN, COMMAND_DEBUG);
    }

    public static boolean hasPermission(CommandSourceStack source, PermissionNode<Boolean> node) {
        if (source == null) {
            return false;
        }
        if (source.getEntity() instanceof ServerPlayer player) {
            return PermissionAPI.getPermission(player, node);
        }
        return source.hasPermission(2);
    }
}
