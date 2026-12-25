package me.tayebyassine.homestead.commands.standard.subcommands;

import java.util.List;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.ClaimFlySession;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.Chunk;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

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
        Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        Chunk chunk = player.getLocation().getChunk();
        Land land = ChunkManager.getLandOwnsTheChunk(chunk);

        if (land == null
                || (!PlayerUtility.isOperator(player)
                && !(land.isOwner(player) || MemberManager.isMemberOfLand(land, player)))) {
            Messages.send(player, "commands.fly.0");
            return true;
        }

        if (ClaimFlySession.hasSession(player)) {
            ClaimFlySession.removeSession(player);

            Messages.send(player, "commands.fly.2");
        } else {
            ClaimFlySession.newSession(player);

            player.setAllowFlight(true);
            player.setFlying(true);

            Messages.send(player, "commands.fly.1");
        }

        return true;
    }
}



