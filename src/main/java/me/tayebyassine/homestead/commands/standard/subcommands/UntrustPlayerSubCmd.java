package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.player.PlayerLeftRegionEvent;
import me.tayebyassine.homestead.api.events.player.RevokePlayerInviteEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.managers.InviteManager;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.LandInvite;
import me.tayebyassine.homestead.database.models.LandMember;
import me.tayebyassine.homestead.sessions.TargetRegionSession;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Sub-command ({@code /hs untrust}) that revokes a player's invitation or membership in the current
 * region.
 */
public final class UntrustPlayerSubCmd extends SubCommandBuilder {

    /* Creates the untrust player subcommand. */
    public UntrustPlayerSubCmd() {
        super("untrust");
        setRegionPermission("homestead.actions.regions.players.untrust");
        setUsage("/hs untrust [player]");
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

        Land region = TargetRegionSession.getLand(player);

        if (region == null) {
            Messages.send(player, "commands.untrust.1");
            return true;
        }

        if (!PlayerUtility.hasControlPermissionFlag(region, player, ControlFlag.UNTRUST_PLAYERS, true)) {
            return true;
        }

        String targetName = args[0];

        OfflinePlayer target = Homestead.getInstance().getOfflinePlayerSync(targetName);

        if (target == null) {
            Messages.send(player, "commands.untrust.3", targetName);
            return true;
        }

        if (InviteManager.isInvited(region, target)) {
            InviteManager.deleteInvitesOfPlayer(region, target);

            Messages.send(player, "commands.untrust.4");

            Homestead.callEvent(new RevokePlayerInviteEvent(region, target));
        } else if (MemberManager.isMemberOfRegion(region, target)) {
            MemberManager.removeMemberFromRegion(target, region);

            Messages.send(player, "commands.untrust.5");

            LogManager.addLog(region, player, LogManager.PredefinedLog.UNTRUST_PLAYER, target.getName());

            Homestead.callEvent(new PlayerLeftRegionEvent(region, target));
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
            Land region = TargetRegionSession.getLand(player);

            if (region != null) {
                for (LandMember member : MemberManager.getMembersOfRegion(region)) {
                    suggestions.add(member.getPlayerName());
                }

                suggestions.addAll(InviteManager.getInvitesOfRegion(region).stream()
                        .map(LandInvite::getPlayerName).toList());
            }
        }

        return suggestions;
    }
}




