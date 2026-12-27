package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.serialize.SeLocation;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.player.DelayedTeleport;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * Sub-command ({@code /hs home}) that teleports the player to the current land's spawn point.
 */
public final class HomeSubCmd extends SubCommandBuilder {

    /* Creates the home subcommand. */
    public HomeSubCmd() {
        super("home");
        setLandPermission("homestead.actions.lands.teleport");
        setUsages(List.of("/hs home"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            Messages.send(player, "commands.home.no_selected_land");
            return true;
        }

        final SeLocation loc = land.getLocation();

        if (loc == null) {
            Messages.send(player, "commands.home.spawn_not_set");
            return true;
        }

        if (!PlayerPermissions.isOperator(player)
                && !land.isOwner(player)
                && !(
                PlayerPermissions.hasPlayerFlagPermission(land, player, PlayerFlag.TELEPORT_SPAWN)
                        && PlayerPermissions.hasPlayerFlagPermission(land, player, PlayerFlag.PASSTHROUGH)
        )) {
            Messages.send(player, "commands.home.no_teleport_permission");
            return true;
        }

        new DelayedTeleport(player, loc.toBukkit());

        return true;
    }
}
