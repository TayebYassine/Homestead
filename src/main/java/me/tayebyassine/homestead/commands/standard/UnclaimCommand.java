package me.tayebyassine.homestead.commands.standard;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.chunk.ChunkUnclaimEvent;
import me.tayebyassine.homestead.borders.ChunkBorder;
import me.tayebyassine.homestead.commands.CommandBuilder;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.exceptions.ChunkException;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.sessions.TargetLandSession;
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
                "homestead.actions.lands.chunks.unclaim"
        ));
        setUsages(List.of("/unclaim"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the default command logic. */
    @Override
    public boolean onDefaultExecution(CommandSender sender, String[] args) {
        Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.LAND_CHUNK_UNCLAIM)) {
            Cooldown.sendCooldownMessage(player);
            return true;
        }

        Chunk chunk = player.getLocation().getChunk();

        if (ChunkManager.isChunkInDisabledWorld(chunk)) {
            Messages.send(player, "commands.unclaim.0");
            return true;
        }

        Land land = TargetLandSession.getLand(player);

        if (land == null) {
            Messages.send(player, "commands.unclaim.1");
            return true;
        }

        if (!PlayerUtility.hasControlPermissionFlag(land, player, ControlFlag.UNCLAIM_CHUNKS, true)) {
            return true;
        }

        Land landOwnsThisChunk = ChunkManager.getLandOwnsTheChunk(chunk);

        if (landOwnsThisChunk == null) {
            Messages.send(player, "commands.unclaim.3");
            return true;
        }

        if (landOwnsThisChunk.getUniqueId() != land.getUniqueId()) {
            Messages.send(player, "commands.unclaim.4", land.getName());
            return true;
        }

        ChunkUnclaimEvent unclaimEvent = new ChunkUnclaimEvent(land, chunk);
        Homestead.callEvent(unclaimEvent);
        if (unclaimEvent.isCancelled()) return true;

        Cooldown.startCooldown(player, Cooldown.Type.LAND_CHUNK_UNCLAIM);

        try {
            ChunkManager.unclaimChunk(land, chunk);
        } catch (ChunkException e) {
            switch (e.getReason()) {
                case LAND_NOT_FOUND -> Messages.send(player, "commands.unclaim.6");
                case CHUNK_NOT_FOUND -> Messages.send(player, "commands.unclaim.3");
                case CHUNK_WOULD_SPLIT_LAND -> Messages.send(player, "commands.unclaim.7");
                default -> Messages.send(player, "commands.unclaim.3");
            }

            return true;
        }

        double chunkPrice = Resources.<LandsFile>get(ResourceType.Lands).getChunkPrice();

        if (chunkPrice > 0) {
            OwedMoney.pay(land.getOwnerId(), chunkPrice);
        }

        Messages.send(player, "commands.unclaim.5", land.getName(), Formatter.getBalance(chunkPrice));

        LogManager.addLog(land, player, LogManager.PredefinedLog.UNCLAIM_CHUNK);

        ChunkBorder.show(player);

        return true;
    }
}

