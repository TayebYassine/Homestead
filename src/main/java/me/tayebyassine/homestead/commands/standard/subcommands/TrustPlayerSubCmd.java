package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.player.InvitePlayerEvent;
import me.tayebyassine.homestead.api.events.player.PlayerJoinLandEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.managers.BanManager;
import me.tayebyassine.homestead.managers.InviteManager;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.limit.Limits;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Sub-command ({@code /hs trust}) that invites or instantly trusts a player in the current land,
 * depending on the instant-trust system.
 */
public final class TrustPlayerSubCmd extends SubCommandBuilder {

    /* Creates the trust player subcommand. */
    public TrustPlayerSubCmd() {
        super("trust");
        setLandPermission("homestead.actions.lands.players.trust");
        setUsages(List.of("/hs trust [player]"));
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
            Messages.send(player, "commands.trust.0");
            return true;
        }

        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            Messages.send(player, "commands.trust.1");
            return true;
        }

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.TRUST_PLAYERS)) {
            return true;
        }

        final String targetName = args[0];

        final OfflinePlayer target = Homestead.getInstance().getOfflinePlayerSync(targetName);

        if (target == null) {
            Messages.send(player, "commands.trust.2", targetName);
            return true;
        }

        if (BanManager.isBanned(land, target)) {
            Messages.send(player, "commands.trust.3");
            return true;
        }

        if (MemberManager.isMemberOfLand(land, target)) {
            Messages.send(player, "commands.trust.4");
            return true;
        }

        if (InviteManager.isInvited(land, target)) {
            Messages.send(player, "commands.trust.5");
            return true;
        }

        if (land.isOwner(target)) {
            Messages.send(player, "commands.trust.6");
            return true;
        }

        final SeRent rent = land.getRent();

        if (rent != null && rent.isRenterer(target)) {
            Messages.send(player, "commands.trust.7");
            return true;
        }

        if (Limits.hasReachedLimit(land, Limits.LimitType.MEMBERS_PER_LAND)) {
            Messages.send(player, "commands.trust.8");
            return true;
        }

        if (Resources.<LandsFile>get(ResourceType.Lands).isInstantTrustSystemEnabled()) {
            MemberManager.addMemberToLand(target, land);

            LogManager.addLog(land, target, LogManager.PredefinedLog.JOIN_LAND);

            Messages.send(player, "commands.trust.9");

            Homestead.callEvent(new PlayerJoinLandEvent(land, target));
        } else {
            InviteManager.invitePlayer(land, target);

            LogManager.addLog(land, player, LogManager.PredefinedLog.INVITE_PLAYER, target.getName());

            Messages.send(player, "commands.trust.10");

            if (target.isOnline()) {
                Messages.send(target.getPlayer(), "commands.trust.11", land.getName());
            }

            Homestead.callEvent(new InvitePlayerEvent(land, target));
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
            suggestions.addAll(Homestead.getInstance().getOfflinePlayerNamesSync());
        }

        return suggestions;
    }
}
