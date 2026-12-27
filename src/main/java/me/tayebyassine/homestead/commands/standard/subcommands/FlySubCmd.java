package me.tayebyassine.homestead.commands.standard.subcommands;

import java.util.List;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.ClaimFlySession;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Sub-command ({@code /hs fly}) that toggles flight while inside the player's land.
 */
public final class FlySubCmd extends SubCommandBuilder {

    /* Creates the fly subcommand. */
    public FlySubCmd() {
        super("fly");
        setLandPermission("homestead.actions.lands.fly");
        setUsages(List.of("/hs fly"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        final Chunk chunk = player.getLocation().getChunk();
        final Land land = ChunkManager.getLandOwnsTheChunk(chunk);

        if (land == null || (!PlayerPermissions.isOperator(player) && !(land.isOwner(player) || MemberManager.isMemberOfLand(land, player)))) {
            Messages.send(player, "commands.fly.not_trusted");
            return true;
        }

        if (ClaimFlySession.has(player)) {
            ClaimFlySession.remove(player);

            Messages.send(player, "commands.fly.flight_disabled");
        } else {
            ClaimFlySession.set(player);

            if (player.getGameMode() != GameMode.CREATIVE && player.getGameMode() != GameMode.SPECTATOR) {
                player.setAllowFlight(true);
                player.setFlying(true);
            }

            Messages.send(player, "commands.fly.flight_enabled");
        }

        return true;
    }
}
