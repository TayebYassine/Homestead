package me.tayebyassine.homestead.commands.standard;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.chunk.ChunkUnclaimEvent;
import me.tayebyassine.homestead.borders.ChunkBorder;
import me.tayebyassine.homestead.commands.CommandBuilder;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.RegionsFile;
import me.tayebyassine.homestead.sessions.TargetRegionSession;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.OwedMoney;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.Chunk;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * Player command ({@code /unclaim}) that unclaims the chunk the player is standing on.
 */
public final class UnclaimCommand extends CommandBuilder {

    /* Creates a new UnclaimCommand instance. */
    public UnclaimCommand() {
        super("unclaim");
        setPermission(List.of(
                "homestead.commands.unclaim",
                "homestead.actions.regions.chunks.unclaim"
        ));
        setUsage("/unclaim");
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the default command logic. */
    @Override
    public boolean onDefaultExecution(CommandSender sender, String[] args) {
        Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.REGION_CHUNK_UNCLAIM)) {
            Cooldown.sendCooldownMessage(player);
            return true;
        }

        Chunk chunk = player.getLocation().getChunk();

        if (ChunkManager.isChunkInDisabledWorld(chunk)) {
            Messages.send(player, "commands.unclaim.0");
            return true;
        }

        Land region = TargetRegionSession.getLand(player);

        if (region == null) {
            Messages.send(player, "commands.unclaim.1");
            return true;
        }

        if (!PlayerUtility.hasControlPermissionFlag(region, player, ControlFlag.UNCLAIM_CHUNKS, true)) {
            return true;
        }

        Land regionOwnsThisChunk = ChunkManager.getRegionOwnsTheChunk(chunk);

        if (regionOwnsThisChunk == null) {
            Messages.send(player, "commands.unclaim.3");
            return true;
        }

        if (regionOwnsThisChunk.getUniqueId() != region.getUniqueId()) {
            Messages.send(player, "commands.unclaim.4", region.getName());
            return true;
        }

        ChunkUnclaimEvent unclaimEvent = new ChunkUnclaimEvent(region, chunk);
        Homestead.callEvent(unclaimEvent);
        if (unclaimEvent.isCancelled()) return true;

        Cooldown.startCooldown(player, Cooldown.Type.REGION_CHUNK_UNCLAIM);

        ChunkManager.Error error = ChunkManager.unclaimChunk(region, chunk);

        if (error == null) {
            double chunkPrice = Resources.<RegionsFile>get(ResourceType.Regions).getChunkPrice();

            if (chunkPrice > 0) {
                OwedMoney.pay(region.getOwnerId(), chunkPrice);
            }

            Messages.send(player, "commands.unclaim.5", region.getName(), Formatter.getBalance(chunkPrice));

            LogManager.addLog(region, player, LogManager.PredefinedLog.UNCLAIM_CHUNK);

            ChunkBorder.show(player);
        } else {
            switch (error) {
                case REGION_NOT_FOUND -> Messages.send(player, "commands.unclaim.6");
                case CHUNK_NOT_FOUND -> Messages.send(player, "commands.unclaim.3");
                case CHUNK_WOULD_SPLIT_REGION -> Messages.send(player, "commands.unclaim.7");
            }
        }

        return true;
    }
}

