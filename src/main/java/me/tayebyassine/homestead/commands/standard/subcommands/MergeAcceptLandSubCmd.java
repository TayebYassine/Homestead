package me.tayebyassine.homestead.commands.standard.subcommands;

import java.util.List;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.MergeLandRequest;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.UUID;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Sub-command ({@code /hs mergeaccept}) that accepts a pending land merge request.
 */
public final class MergeAcceptLandSubCmd extends SubCommandBuilder {

    /* Creates the merge accept land subcommand. */
    public MergeAcceptLandSubCmd() {
        super("mergeaccept");
        setLandPermission("homestead.actions.lands.merge");
        setUsages(List.of("/hs mergeaccept"));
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
            Messages.send(player, "commands.mergeaccept.0");
            return true;
        }

        if (!MergeLandRequest.isToHaveRequest(land)) {
            Messages.send(player, "commands.mergeaccept.1");
            return true;
        }

        if (!PlayerPermissions.isOperator(player) && !land.isOwner(player)) {
            Messages.send(player, "commands.mergeaccept.2");
            return true;
        }

        final Land from = LandManager.findLand(MergeLandRequest.getFrom(land));

        final UUID ownerId = from == null ? null : from.getOwnerId();

        if (from == null || !MergeLandRequest.isOwnerUnchanged(from)) {
            Messages.send(player, "commands.mergeaccept.3");
            return true;
        }

        final String refused = LandManager.tryToMerge(from, land, ownerId);

        Messages.send(player, refused == null ? "commands.mergeaccept.4" : refused);

        return true;
    }
}
