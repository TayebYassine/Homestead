package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.serialize.SeLocation;
import me.tayebyassine.homestead.sessions.TargetLandSession;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.DelayedTeleport;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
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
        Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        Land land = TargetLandSession.getLand(player);

        if (land == null) {
            Messages.send(player, "commands.home.0");
            return true;
        }

        SeLocation loc = land.getLocation();

        if (loc == null) {
            Messages.send(player, "commands.home.1");
            return true;
        }

        if (!PlayerUtility.isOperator(player)
                && !land.isOwner(player)
                && !(
                PlayerUtility.hasPermissionFlag(land, player, PlayerFlag.TELEPORT_SPAWN, false)
                        && PlayerUtility.hasPermissionFlag(land, player, PlayerFlag.PASSTHROUGH, false)
        )) {
            Messages.send(player, "commands.home.2");
            return true;
        }

        new DelayedTeleport(player, loc.toBukkit());

        return true;
    }
}
