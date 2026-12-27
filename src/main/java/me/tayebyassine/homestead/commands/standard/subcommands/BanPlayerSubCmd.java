package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.player.BanPlayerEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.managers.BanManager;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Ban;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LanguageFile;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.ColorTranslator;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.chunk.ChunkUtility;
import org.bukkit.Chunk;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;
import me.tayebyassine.homestead.utility.player.PlayerTeleport;
import me.tayebyassine.homestead.utility.player.PlayerIdentity;

/**
 * Sub-command ({@code /hs ban}) that bans a player from the current land, with an optional reason.
 */
public final class BanPlayerSubCmd extends SubCommandBuilder {

    /* Creates the ban player subcommand. */
    public BanPlayerSubCmd() {
        super("ban");
        setLandPermission("homestead.actions.lands.players.ban");
        setUsages(List.of("/hs ban [player] (reason)"));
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
            Messages.send(player, "commands.ban.player_name_required");
            return true;
        }

        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            Messages.send(player, "commands.ban.no_selected_land");
            return true;
        }

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.BAN_PLAYERS)) {
            Messages.send(player, "commands.ban.no_ban_permission");
            return true;
        }

        final String targetName = args[0];
        final OfflinePlayer target = Homestead.getInstance().getOfflinePlayerSync(targetName);

        if (target == null) {
            Messages.send(player, "commands.ban.invalid_player_name", targetName);
            return true;
        }

        if (land.isOwner(target) || PlayerIdentity.equals(player, target)) {
            Messages.send(player, "commands.ban.cannot_ban_self_or_owner");
            return true;
        }

        final Ban ban = BanManager.getBannedPlayer(land, target);

        if (ban != null) {
            Messages.send(player, "commands.ban.already_banned", targetName, ban.getReason());
            return true;
        }

        final SeRent rent = land.getRent();

        if (rent.hasRenter() && rent.isRenterer(target)) {
            Messages.send(player, "commands.ban.renter_cannot_be_banned");
            return true;
        }

        String reason = Resources.<LanguageFile>get(ResourceType.Language).getDefaultBanReason();

        if (args.length > 1) {
            reason = String.join(" ", Arrays.asList(args).subList(1, args.length));
        }

        if (ColorTranslator.containsMiniMessageTag(reason)) {
            Messages.send(player, "commands.ban.minimessage_forbidden");
            return true;
        }

        final BanPlayerEvent banEvent = new BanPlayerEvent(land, target, reason);
        Homestead.callEvent(banEvent);
        if (banEvent.isCancelled()) return true;

        final Player targetOnline = target.isOnline() ? target.getPlayer() : null;

        if (targetOnline != null && LandManager.isPlayerInsideLand(targetOnline, land)) {
            final Chunk chunk = ChunkUtility.findNearbyUnclaimedChunk(targetOnline.getLocation(), 64);

            if (chunk != null) {
                PlayerTeleport.teleportPlayerToChunk(targetOnline, chunk);
            }
        }

        BanManager.banPlayer(land, target, reason);

        LogManager.addLog(land, player, LogManager.PredefinedLog.BAN_PLAYER, target.getName() != null ? target.getName() : targetName);

        Messages.send(player, "commands.ban.player_banned", targetName, land.getName(), reason);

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
            suggestions.addAll(Homestead.getInstance().getOnlinePlayerNamesSync());
        }

        return suggestions;
    }
}
