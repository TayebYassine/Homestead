package me.tayebyassine.homestead.commands.operator.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.managers.*;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Admin sub-command ({@code /hsadmin transfer}) that transfers the ownership of a land to another
 * player.
 */
public final class TransferOwnershipSubCmd extends SubCommandBuilder {

    /* Creates the transfer ownership subcommand. */
    public TransferOwnershipSubCmd() {
        super("transfer");
        setAdminPermission();
        setUsages(List.of("/hsadmin transfer [land] [new-owner]"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (args.length < 2) {
            Messages.send(player, "commands.op_transfer.missing_arguments", getUsages());
            return true;
        }

        final Land land = LandManager.findLand(args[0]);

        if (land == null) {
            Messages.send(player, "commands.op_transfer.land_not_found");
            return true;
        }

        final OfflinePlayer target = Homestead.getInstance().getOfflinePlayerSync(args[1]);

        if (target == null) {
            Messages.send(player, "commands.op_transfer.invalid_player");
            return true;
        }

        if (land.isOwner(target)) {
            Messages.send(player, "commands.op_transfer.already_owner");
            return true;
        }

        BanManager.unbanPlayer(land, target);
        InviteManager.deleteInvitesOfPlayer(land, target);
        MemberManager.removeMemberFromLand(target, land);

        for (SubsetArea subsetArea : SubsetAreaManager.getSubsetAreasOfLand(land)) {
            MemberManager.removeMemberFromSubsetArea(target, subsetArea);
        }

        land.setOwner(target);

        Messages.send(player, "commands.op_transfer.owner_changed");

        return true;
    }

    /* Returns tab completion options. */
    @Override
    public List<String> onTabComplete(CommandSender sender, String[] args) {
        final List<String> suggestions = new ArrayList<>();

        if (args.length == 1) {
            suggestions.addAll(LandManager.getLandNames());
        } else if (args.length == 2) {
            suggestions.addAll(Homestead.getInstance().getOfflinePlayerNamesSync());
        }

        return suggestions;
    }
}





