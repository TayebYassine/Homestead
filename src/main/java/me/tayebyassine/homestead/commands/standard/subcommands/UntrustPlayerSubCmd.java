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
import me.tayebyassine.homestead.sessions.TargetLandSession;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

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
        Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (args.length < 1) {
            Messages.send(player, "commands.untrust.0");
            return true;
        }

        Land land = TargetLandSession.getLand(player);

        if (land == null) {
            Messages.send(player, "commands.untrust.1");
            return true;
        }

        if (!PlayerUtility.hasControlPermissionFlag(land, player, ControlFlag.UNTRUST_PLAYERS, true)) {
            return true;
        }

        String targetName = args[0];

        OfflinePlayer target = Homestead.getInstance().getOfflinePlayerSync(targetName);

        if (target == null) {
            Messages.send(player, "commands.untrust.3", targetName);
            return true;
        }

        if (InviteManager.isInvited(land, target)) {
            InviteManager.deleteInvitesOfPlayer(land, target);

            Messages.send(player, "commands.untrust.4");

            Homestead.callEvent(new RevokePlayerInviteEvent(land, target));
        } else if (MemberManager.isMemberOfLand(land, target)) {
            MemberManager.removeMemberFromLand(target, land);

            Messages.send(player, "commands.untrust.5");

            LogManager.addLog(land, player, LogManager.PredefinedLog.UNTRUST_PLAYER, target.getName());

            Homestead.callEvent(new PlayerLeftLandEvent(land, target));
        } else {
            Messages.send(player, "commands.untrust.6");
        }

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
            Land land = TargetLandSession.getLand(player);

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




