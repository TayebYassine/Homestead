package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.WarManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.MergeLandRequest;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Sub-command ({@code /hs merge}) that requests a merge with another land.
 */
public final class MergeLandSubCmd extends SubCommandBuilder {

    /* Creates the merge land subcommand. */
    public MergeLandSubCmd() {
        super("merge");
        setLandPermission("homestead.actions.lands.merge");
        setUsages(List.of("/hs merge [land]"));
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
            Messages.send(player, "commands.merge.no_selected_land");
            return true;
        }

        if (args.length < 1) {
            Messages.send(player, "commands.merge.land_name_required");
            return true;
        }

        final Land targetLand = LandManager.findLand(args[0]);

        if (targetLand == null) {
            Messages.send(player, "commands.merge.land_not_found", args[0]);
            return true;
        }

        if (!PlayerPermissions.isOperator(player) && !land.isOwner(player)) {
            Messages.send(player, "commands.merge.only_owner");
            return true;
        }

        if (land.getUniqueId() == targetLand.getUniqueId()) {
            Messages.send(player, "commands.merge.cannot_merge_self");
            return true;
        }

        if (WarManager.isLandInWar(land) || WarManager.isLandInWar(targetLand)) {
            Messages.send(player, "commands.mergeaccept.land_in_war");
            return true;
        }

        final OfflinePlayer targetOfflineOwner = targetLand.getOwner();
        final Player targetOwner = targetOfflineOwner != null && targetOfflineOwner.isOnline()
                ? targetOfflineOwner.getPlayer()
                : null;

        if (targetOwner == null) {
            Messages.send(player, "commands.merge.target_owner_offline");
            return true;
        }

        if (MergeLandRequest.isFromHaveRequest(land) || MergeLandRequest.isToHaveRequest(targetLand)) {
            Messages.send(player, "commands.merge.merge_request_exists");
            return true;
        }

        MergeLandRequest.newMergeRequest(land, targetLand);

        Messages.send(player, "commands.merge.merge_request_sent");
        Messages.send(targetOwner, "commands.merge.merge_request_received", player.getName(), land.getName());

        return true;
    }

    /* Returns tab completion options. */
    @Override
    public List<String> onTabComplete(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return new ArrayList<>();
        }

        final List<String> suggestions = new ArrayList<>();

        if (args.length == 1) {
            suggestions.addAll(LandManager.getLandNames());
        }

        return suggestions;
    }
}
