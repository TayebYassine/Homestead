package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.MergeRegionRequest;
import me.tayebyassine.homestead.sessions.TargetRegionSession;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * Sub-command ({@code /hs mergeaccept}) that accepts a pending region merge request.
 */
public final class MergeAcceptRegionSubCmd extends SubCommandBuilder {

    /* Creates the merge accept region subcommand. */
    public MergeAcceptRegionSubCmd() {
        super("mergeaccept");
        setRegionPermission("homestead.actions.regions.merge");
        setUsage("/hs mergeaccept");
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        Land region = TargetRegionSession.getLand(player);

        if (region == null) {
            Messages.send(player, "commands.mergeaccept.0");
            return true;
        }

        if (!MergeRegionRequest.isToHaveRequest(region)) {
            Messages.send(player, "commands.mergeaccept.1");
            return true;
        }

        if (!PlayerUtility.isOperator(player) && !region.isOwner(player)) {
            Messages.send(player, "commands.mergeaccept.2");
            return true;
        }

        Land from = RegionManager.findRegion(MergeRegionRequest.getFrom(region));

        final UUID ownerId = from == null ? null : from.getOwnerId();

        if (from == null || !MergeRegionRequest.isOwnerUnchanged(from)) {
            Messages.send(player, "commands.mergeaccept.3");
            return true;
        }

        final String refused = RegionManager.tryToMerge(from, region, ownerId);

        Messages.send(player, refused == null ? "commands.mergeaccept.4" : refused);

        return true;
    }
}



