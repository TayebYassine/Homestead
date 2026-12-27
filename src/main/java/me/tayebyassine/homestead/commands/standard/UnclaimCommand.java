package me.tayebyassine.homestead.commands.standard;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.chunk.ChunkUnclaimEvent;
import me.tayebyassine.homestead.borders.ChunkBorder;
import me.tayebyassine.homestead.commands.CommandBuilder;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.database.models.Area;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.LandType;
import me.tayebyassine.homestead.exceptions.ChunkException;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.managers.AreaManager;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.player.OwedMoney;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Player command ({@code /unclaim}) that unclaims the chunk or the area the player is standing in.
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
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.LAND_UNCLAIM)) {
            Cooldown.sendCooldownMessage(player);
            return true;
        }

        if (Homestead.CLAIM_TYPE == LandType.AREA) {
            return unclaimArea(player);
        }

        final Chunk chunk = player.getLocation().getChunk();

        if (ChunkManager.isChunkInDisabledWorld(chunk)) {
            Messages.send(player, "commands.unclaim.world_disabled");
            return true;
        }

        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            Messages.send(player, "commands.unclaim.no_selected_land");
            return true;
        }

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.UNCLAIM_CHUNKS)) {
            return true;
        }

        final Land landOwnsThisChunk = ChunkManager.getLandOwnsTheChunk(chunk);

        if (landOwnsThisChunk == null) {
            Messages.send(player, "commands.unclaim.chunk_not_claimed");
            return true;
        }

        if (landOwnsThisChunk.getUniqueId() != land.getUniqueId()) {
            Messages.send(player, "commands.unclaim.not_part_of_land", land.getName());
            return true;
        }

        final ChunkUnclaimEvent unclaimEvent = new ChunkUnclaimEvent(land, chunk);
        Homestead.callEvent(unclaimEvent);
        if (unclaimEvent.isCancelled()) return true;

        Cooldown.startCooldown(player, Cooldown.Type.LAND_UNCLAIM);

        try {
            ChunkManager.unclaimChunk(land, chunk);
        } catch (ChunkException e) {
            switch (e.getReason()) {
                case LAND_NOT_FOUND -> Messages.send(player, "commands.unclaim.land_not_found");
                case CHUNK_NOT_FOUND -> Messages.send(player, "commands.unclaim.chunk_not_claimed");
                case CHUNK_WOULD_SPLIT_LAND -> Messages.send(player, "commands.unclaim.adjacent_rule");
                default -> Messages.send(player, "commands.unclaim.chunk_not_claimed");
            }

            return true;
        }

        final double chunkPrice = Resources.<LandsFile>get(ResourceType.Lands).getChunkPrice();

        if (chunkPrice > 0) {
            OwedMoney.pay(land.getOwnerId(), chunkPrice);
        }

        Messages.send(player, "commands.unclaim.chunk_unclaimed", land.getName(), Formatter.getBalance(chunkPrice));

        LogManager.addLog(land, player, LogManager.PredefinedLog.UNCLAIM_CHUNK);

        ChunkBorder.show(player);

        return true;
    }

    /* Unclaims the area the player is standing in. */
    private boolean unclaimArea(Player player) {
        final Location location = player.getLocation();

        if (ChunkManager.isChunkInDisabledWorld(location.getChunk())) {
            Messages.send(player, "commands.unclaim.world_disabled");
            return true;
        }

        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            Messages.send(player, "commands.unclaim.no_selected_land");
            return true;
        }

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.UNCLAIM_CHUNKS)) {
            return true;
        }

        final Area area = AreaManager.findAreaAt(location);

        if (area == null) {
            Messages.send(player, "commands.unclaim.area_not_claimed");
            return true;
        }

        if (area.getLandId() != land.getUniqueId()) {
            Messages.send(player, "commands.unclaim.not_part_of_land", land.getName());
            return true;
        }

        Cooldown.startCooldown(player, Cooldown.Type.LAND_UNCLAIM);

        final long coveredChunks = countCoveredChunks(area);

        AreaManager.deleteArea(area.getUniqueId());

        final double chunkPrice = Resources.<LandsFile>get(ResourceType.Lands).getChunkPrice();
        final double refund = chunkPrice * coveredChunks;

        if (refund > 0) {
            OwedMoney.pay(land.getOwnerId(), refund);
        }

        Messages.send(player, "commands.unclaim.area_unclaimed", land.getName(), Formatter.getBalance(refund));

        LogManager.addLog(land, player, LogManager.PredefinedLog.UNCLAIM_AREA);

        return true;
    }

    /* Returns how many chunks an area touches. */
    private long countCoveredChunks(Area area) {
        final long width = ((long) area.getMaxX() >> 4) - ((long) area.getMinX() >> 4) + 1;
        final long depth = ((long) area.getMaxZ() >> 4) - ((long) area.getMinZ() >> 4) + 1;

        return width * depth;
    }
}
