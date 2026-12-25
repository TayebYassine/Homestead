package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.managers.BanManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import me.tayebyassine.homestead.sessions.TargetLandSession;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.chunks.ChunkUtility;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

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
        Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (args.length < 1) {
            Messages.send(player, "commands.kick.0");
            return true;
        }

        Land land = TargetLandSession.getLand(player);

        if (land == null) {
            Messages.send(player, "commands.kick.1");
            return true;
        }

        if (!PlayerUtility.hasControlPermissionFlag(land, player, ControlFlag.KICK_PLAYERS, true)) {
            return true;
        }

        String targetName = args[0];
        Player target = Bukkit.getPlayer(targetName);

        if (target == null) {
            Messages.send(player, "commands.kick.3", targetName);
            return true;
        }

        if (BanManager.isBanned(land, target)) {
            Messages.send(player, "commands.kick.4");
            return true;
        }

        if (land.isOwner(target) || PlayerUtility.equals(player, target)) {
            Messages.send(player, "commands.kick.5");
            return true;
        }

        SeRent rent = land.getRent();

        if (rent != null && rent.isRenterer(target)) {
            Messages.send(player, "commands.kick.6");
            return true;
        }

        if (!LandManager.isPlayerInsideLand(target, land)) {
            Messages.send(player, "commands.kick.7");
            return true;
        }

        Chunk chunk = ChunkUtility.findNearbyUnclaimedChunk(target.getLocation(), 64);

        if (chunk != null) {
            PlayerUtility.teleportPlayerToChunk(target, chunk);
        }

        Messages.send(player, "commands.kick.8", targetName);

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
            suggestions.addAll(Homestead.getInstance().getOnlinePlayerNamesSync());
        }

        return suggestions;
    }
}




