package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.player.PlayerJoinLandEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.database.models.Invite;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.managers.*;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.limit.Limits;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Sub-command ({@code /hs accept}) that lets a player accept a pending land invite.
 */
public final class AcceptInviteSubCmd extends SubCommandBuilder {

    /* Creates the accept invite subcommand. */
    public AcceptInviteSubCmd() {
        super("accept");
        setLandPermission();
        setUsages(List.of("/hs accept [land]"));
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
            Messages.send(player, "commands.accept.land_name_required");
            return true;
        }

        final Land land = LandManager.findLand(args[0]);

        if (land == null) {
            Messages.send(player, "commands.accept.land_not_found", args[0]);
            return true;
        }

        if (MemberManager.isMemberOfLand(land, player)) {
            Messages.send(player, "commands.accept.already_trusted");
            return true;
        }

        if (!InviteManager.isInvited(land, player)) {
            Messages.send(player, "commands.accept.not_invited");
            return true;
        }

        if (BanManager.isBanned(land, player)) {
            Messages.send(player, "commands.accept.banned_from_land");
            return true;
        }

        if (Limits.hasReachedLimit(land, Limits.LimitType.MEMBERS_PER_LAND)) {
            Messages.send(player, "commands.accept.member_limit_reached");
            return true;
        }

        MemberManager.addMemberToLand(player, land);

        Homestead.callEvent(new PlayerJoinLandEvent(land, player));

        LogManager.addLog(land, player, LogManager.PredefinedLog.JOIN_LAND);

        Messages.send(player, "commands.accept.invitation_accepted", args[0]);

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
