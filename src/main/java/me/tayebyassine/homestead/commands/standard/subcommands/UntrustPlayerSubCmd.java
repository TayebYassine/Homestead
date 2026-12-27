package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.player.PlayerLeftLandEvent;
import me.tayebyassine.homestead.api.events.player.RevokePlayerInviteEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.managers.InviteManager;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Invite;
import me.tayebyassine.homestead.database.models.Member;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Sub-command ({@code /hs untrust}) that revokes a player's invitation or membership in the current
 * land.
 */
public final class UntrustPlayerSubCmd extends SubCommandBuilder {

    /* Creates the untrust player subcommand. */
    public UntrustPlayerSubCmd() {
        super("untrust");
        setLandPermission("homestead.actions.lands.players.untrust");
        setUsages(List.of("/hs untrust [player]"));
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
            Messages.send(player, "commands.untrust.player_name_required");
            return true;
        }

        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            Messages.send(player, "commands.untrust.no_selected_land");
            return true;
        }

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.UNTRUST_PLAYERS)) {
            return true;
        }

        final String targetName = args[0];

        final OfflinePlayer target = Homestead.getInstance().getOfflinePlayerSync(targetName);

        if (target == null) {
            Messages.send(player, "commands.untrust.invalid_player_name", targetName);
            return true;
        }

        if (InviteManager.isInvited(land, target)) {
            InviteManager.deleteInvitesOfPlayer(land, target);

            Messages.send(player, "commands.untrust.invitation_revoked");

            Homestead.callEvent(new RevokePlayerInviteEvent(land, target));
        } else if (MemberManager.isMemberOfLand(land, target)) {
            MemberManager.removeMemberFromLand(target, land);

            Messages.send(player, "commands.untrust.player_untrusted");

            LogManager.addLog(land, player, LogManager.PredefinedLog.UNTRUST_PLAYER, target.getName());

            Homestead.callEvent(new PlayerLeftLandEvent(land, target));
        } else {
            Messages.send(player, "commands.untrust.not_trusted_or_invited");
        }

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
            final Land land = SelectedLandSession.get(player);

            if (land != null) {
                for (Member member : MemberManager.getMembersOfLand(land)) {
                    suggestions.add(member.getPlayerName());
                }

                suggestions.addAll(InviteManager.getInvitesOfLand(land).stream()
                        .map(Invite::getPlayerName).toList());
            }
        }

        return suggestions;
    }
}
