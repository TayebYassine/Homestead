package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.WarManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.MergeLandRequest;
import me.tayebyassine.homestead.sessions.TargetLandSession;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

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
        Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        Land land = TargetLandSession.getLand(player);

        if (land == null) {
            Messages.send(player, "commands.merge.0");
            return true;
        }

        if (args.length < 1) {
            Messages.send(player, "commands.merge.1");
            return true;
        }

        Land targetLand = LandManager.findLand(args[0]);

        if (targetLand == null) {
            Messages.send(player, "commands.merge.2", args[0]);
            return true;
        }

        if (!PlayerUtility.isOperator(player) && !land.isOwner(player)) {
            Messages.send(player, "commands.merge.3");
            return true;
        }

        if (land.getUniqueId() == targetLand.getUniqueId()) {
            Messages.send(player, "commands.merge.4");
            return true;
        }

        if (WarManager.isLandInWar(land) || WarManager.isLandInWar(targetLand)) {
            Messages.send(player, "commands.mergeaccept.6");
            return true;
        }

        OfflinePlayer targetOfflineOwner = targetLand.getOwner();
        Player targetOwner = targetOfflineOwner != null && targetOfflineOwner.isOnline()
                ? targetOfflineOwner.getPlayer()
                : null;

        if (targetOwner == null) {
            Messages.send(player, "commands.merge.5");
            return true;
        }

        if (MergeLandRequest.isFromHaveRequest(land) || MergeLandRequest.isToHaveRequest(targetLand)) {
            Messages.send(player, "commands.merge.6");
            return true;
        }

        MergeLandRequest.newMergeRequest(land, targetLand);

        Messages.send(player, "commands.merge.7");
        Messages.send(targetOwner, "commands.merge.8", player.getName(), land.getName());

        return true;
    }

    /* Returns tab completion options. */
    @Override
    public List<String> onTabComplete(CommandSender sender, String[] args) {
        Player player = asPlayer(sender);
        if (player == null) {
            return new ArrayList<>();
        }

        List<String> suggestions = new ArrayList<>();

        if (args.length == 1) {
            suggestions.addAll(LandManager.getLandNames());
        }

        return suggestions;
    }
}



