package me.tayebyassine.homestead.commands.operator;

import java.util.List;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.borders.ChunkBorder;
import me.tayebyassine.homestead.commands.CommandBuilder;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.database.models.Area;
import me.tayebyassine.homestead.database.models.LandType;
import me.tayebyassine.homestead.exceptions.ChunkException;
import me.tayebyassine.homestead.managers.AreaManager;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.Chunk;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Admin command ({@code /forceunclaim}) that forcefully unclaims the chunk the player is standing on,
 * even when it would split an existing land.
 */
public final class ForceUnclaimCommand extends CommandBuilder {

    /* Creates a new ForceUnclaimCommand instance. */
    public ForceUnclaimCommand() {
        super("forceunclaim");
        setPermission("homestead.admin.forceunclaim");
        setUsages(List.of("/forceunclaim"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the default command logic. */
    @Override
    public boolean onDefaultExecution(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        final Chunk chunk = player.getLocation().getChunk();

        if (ChunkManager.isChunkInDisabledWorld(chunk)) {
            Messages.send(player, "commands.op_forceunclaim.world_disabled");
            return true;
        }

        if (Homestead.CLAIM_TYPE == LandType.AREA) {
            final Area area = AreaManager.findAreaAt(player.getLocation());

            if (area == null) {
                Messages.send(player, "commands.op_forceunclaim.chunk_not_claimed");
                return true;
            }

            if (LandManager.findLand(area.getLandId()) == null) {
                Messages.send(player, "commands.op_forceunclaim.land_not_found");
                return true;
            }

            AreaManager.deleteArea(area.getUniqueId());

            Messages.send(player, "commands.op_forceunclaim.done");
            return true;
        }

        final Land owningLand = ChunkManager.getLandOwnsTheChunk(chunk);

        if (owningLand == null) {
            Messages.send(player, "commands.op_forceunclaim.chunk_not_claimed");
            return true;
        }

        try {
            ChunkManager.forceUnclaimChunk(owningLand, chunk);
        } catch (ChunkException e) {
            switch (e.getReason()) {
                case CHUNK_NOT_FOUND -> Messages.send(player, "commands.op_forceunclaim.chunk_not_claimed");
                case LAND_NOT_FOUND -> Messages.send(player, "commands.op_forceunclaim.land_not_found");
                case CHUNK_WOULD_SPLIT_LAND -> Messages.send(player, "commands.op_forceunclaim.adjacent_rule");
                default -> Messages.send(player, "commands.op_forceunclaim.chunk_not_claimed");
            }

            return true;
        }

        Messages.send(player, "commands.op_forceunclaim.done");
        ChunkBorder.show(player);

        return true;
    }
}



