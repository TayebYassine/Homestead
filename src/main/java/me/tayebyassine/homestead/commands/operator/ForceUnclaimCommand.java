package me.tayebyassine.homestead.commands.operator;

import me.tayebyassine.homestead.borders.ChunkBorder;
import me.tayebyassine.homestead.commands.CommandBuilder;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import org.bukkit.Chunk;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Admin command ({@code /forceunclaim}) that forcefully unclaims the chunk the player is standing on,
 * even when it would split an existing region.
 */
public final class ForceUnclaimCommand extends CommandBuilder {

    /* Creates a new ForceUnclaimCommand instance. */
    public ForceUnclaimCommand() {
        super("forceunclaim");
        setPermission("homestead.admin.forceunclaim");
        setUsage("/forceunclaim");
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the default command logic. */
    @Override
    public boolean onDefaultExecution(CommandSender sender, String[] args) {
        Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        Chunk chunk = player.getLocation().getChunk();

        if (ChunkManager.isChunkInDisabledWorld(chunk)) {
            Messages.send(player, "commands.op_forceunclaim.0");
            return true;
        }

        Land owningRegion = ChunkManager.getRegionOwnsTheChunk(chunk);

        if (owningRegion == null) {
            Messages.send(player, "commands.op_forceunclaim.1");
            return true;
        }

        ChunkManager.Error error = ChunkManager.forceUnclaimChunk(owningRegion, chunk);

        if (error == null) {
            Messages.send(player, "commands.op_forceunclaim.2");
            ChunkBorder.show(player);
        } else {
            switch (error) {
                case CHUNK_NOT_FOUND -> Messages.send(player, "commands.op_forceunclaim.1");
                case REGION_NOT_FOUND -> Messages.send(player, "commands.op_forceunclaim.3");
                case CHUNK_WOULD_SPLIT_REGION -> Messages.send(player, "commands.op_forceunclaim.4");
            }
        }

        return true;
    }
}



