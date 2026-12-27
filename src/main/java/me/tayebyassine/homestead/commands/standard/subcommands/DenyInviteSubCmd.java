package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.player.RevokePlayerInviteEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.managers.InviteManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Invite;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Sub-command ({@code /hs deny}) that rejects a pending land invite.
 */
public final class DenyInviteSubCmd extends SubCommandBuilder {

    /* Creates the deny invite subcommand. */
    public DenyInviteSubCmd() {
        super("deny");
        setLandPermission();
        setUsages(List.of("/hs deny [land]"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (args.length < 1) {
            Messages.send(player, "commands.deny.land_name_required");
            return true;
        }

        final Land land = LandManager.findLand(args[0]);

        if (land == null) {
            Messages.send(player, "commands.deny.land_not_found");
            return true;
        }

        if (!InviteManager.isInvited(land, player)) {
            Messages.send(player, "commands.deny.not_invited");
            return true;
        }

        InviteManager.deleteInvitesOfPlayer(land, player);

        Homestead.callEvent(new RevokePlayerInviteEvent(land, player));

        Messages.send(player, "commands.deny.invitation_denied");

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
            suggestions.addAll(InviteManager.getInvitesOfPlayer(player).stream()
                    .map(Invite::getLandName)
                    .toList());
        }

        return suggestions;
    }
}
