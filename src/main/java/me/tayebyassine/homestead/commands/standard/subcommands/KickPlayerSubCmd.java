package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.managers.BanManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.chunk.ChunkUtility;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;
import me.tayebyassine.homestead.utility.player.PlayerTeleport;
import me.tayebyassine.homestead.utility.player.PlayerIdentity;

/**
 * Sub-command ({@code /hs kick}) that kicks a player out of the current land.
 */
public final class KickPlayerSubCmd extends SubCommandBuilder {

    /* Creates the kick player subcommand. */
    public KickPlayerSubCmd() {
        super("kick");
        setLandPermission("homestead.actions.lands.kick");
        setUsages(List.of("/hs kick [player]"));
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
            Messages.send(player, "commands.kick.player_name_required");
            return true;
        }

        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            Messages.send(player, "commands.kick.no_selected_land");
            return true;
        }

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.KICK_PLAYERS)) {
            return true;
        }

        final String targetName = args[0];
        final Player target = Bukkit.getPlayer(targetName);

        if (target == null) {
            Messages.send(player, "commands.kick.invalid_player_name", targetName);
            return true;
        }

        if (BanManager.isBanned(land, target)) {
            Messages.send(player, "commands.kick.already_banned");
            return true;
        }

        if (land.isOwner(target) || PlayerIdentity.equals(player, target)) {
            Messages.send(player, "commands.kick.cannot_target_self");
            return true;
        }

        final SeRent rent = land.getRent();

        if (rent.hasRenter() && rent.isRenterer(target)) {
            Messages.send(player, "commands.kick.cannot_kick_renter");
            return true;
        }

        if (!LandManager.isPlayerInsideLand(target, land)) {
            Messages.send(player, "commands.kick.player_not_inside");
            return true;
        }

        final Chunk chunk = ChunkUtility.findNearbyUnclaimedChunk(target.getLocation(), 64);

        if (chunk != null) {
            PlayerTeleport.teleportPlayerToChunk(target, chunk);
        }

        Messages.send(player, "commands.kick.player_kicked", targetName);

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
