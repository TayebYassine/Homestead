package me.tayebyassine.homestead.listeners.player;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.borders.ChunkBorder;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.database.models.LandType;
import me.tayebyassine.homestead.exceptions.ChunkException;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.integrations.WorldGuardAPI;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.sessions.AutoClaimSession;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.limit.Limits;
import me.tayebyassine.homestead.utility.player.PlayerBank;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Listener that manages automatic chunk claiming when a player moves between chunks.
 */
public final class PlayerAutoClaimListener implements Listener {

    private static final long CLAIM_COOLDOWN_MS = 500;
    private final Map<UUID, Chunk> lastChunks = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastClaimAttempt = new ConcurrentHashMap<>();

    /* Handles the player quit event. */
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        lastChunks.remove(event.getPlayer().getUniqueId());
        lastClaimAttempt.remove(event.getPlayer().getUniqueId());
    }

    /* Handles the player move event. */
    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        final Player player = event.getPlayer();
        final Location location = player.getLocation();
        final Chunk currentChunk = location.getChunk();

        if (!AutoClaimSession.has(player) || Homestead.CLAIM_TYPE != LandType.CHUNK) {
            return;
        }

        final Chunk lastChunk = lastChunks.get(player.getUniqueId());
        if (!currentChunk.equals(lastChunk)) {
            tryToClaim(player, currentChunk);
            lastChunks.put(player.getUniqueId(), currentChunk);
        }
    }

    /**
     * Attempts to claim a chunk for the player's land.
     *
     * @param player Target player.
     * @param chunk Target chunk.
     */
    private void tryToClaim(Player player, Chunk chunk) {
        final long now = System.currentTimeMillis();

        final Long last = lastClaimAttempt.get(player.getUniqueId());

        if (last != null && (now - last) < CLAIM_COOLDOWN_MS) {
            return;
        }
        lastClaimAttempt.put(player.getUniqueId(), now);

        if (Database.refusesChanges(player)) {
            return;
        }

        if (ChunkManager.isChunkInDisabledWorld(chunk)) {
            Messages.send(player, "commands.claim.world_disabled");
            return;
        }

        final ConfigFile config = Resources.<ConfigFile>get(ResourceType.Config);
        if (config.protectWorldGuardRegions()
                && WorldGuardAPI.isChunkInProtectedRegion(chunk, config.getWorldGuardProtectedRegions())) {
            Messages.send(player, "commands.claim.protected_by_worldguard");
            return;
        }

        Land land = SelectedLandSession.get(player);
        if (land == null) {
            if (!LandManager.getLandsOwnedByPlayer(player).isEmpty()) {
                SelectedLandSession.randomize(player);
                land = SelectedLandSession.get(player);
            } else {
                if (!player.hasPermission("homestead.actions.lands.create")) {
                    Messages.send(player, "common.no_permission");
                    return;
                }

                if (Limits.hasReachedLimit(player, Limits.LimitType.LANDS)) {
                    Messages.send(player, "commands.claim.land_limit_reached");
                    return;
                }

                land = LandManager.createLand(player.getName(), player);

                SelectedLandSession.set(player, land);
            }
        }

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.CLAIM_CHUNKS)) {
            return;
        }

        if (ChunkManager.isChunkClaimed(chunk)) {
            Messages.send(player, "commands.claim.chunks_already_claimed");
            return;
        }

        if (Limits.hasReachedLimit(land, Limits.LimitType.CHUNKS_PER_LAND)) {
            Messages.send(player, "commands.claim.chunk_limit_reached");
            return;
        }

        final double chunkPrice = Resources.<LandsFile>get(ResourceType.Lands).getChunkPrice();

        if (chunkPrice > 0 && PlayerBank.get(land.getOwner()) < chunkPrice) {
            Messages.send(player, "commands.claim.cannot_afford", Formatter.getBalance(chunkPrice));
            return;
        }

        final int before = ChunkManager.getChunksOfLand(land).size();

        try {
            ChunkManager.claimChunk(land.getUniqueId(), chunk);
        } catch (ChunkException e) {
            if (e.getReason() == ChunkException.Reason.CHUNK_ALREADY_CLAIMED) {
                lastClaimAttempt.remove(player.getUniqueId());
            }

            Messages.send(player, e.getClaimMessage(false));
            return;
        }

        final int after = ChunkManager.getChunksOfLand(land).size();

        if (chunkPrice > 0 && !PlayerBank.withdraw(land.getOwner(), chunkPrice)) {
            ChunkManager.undoClaim(land.getUniqueId(), chunk);
            Messages.send(player, "commands.claim.cannot_afford", Formatter.getBalance(chunkPrice));
            return;
        }

        if (after > before) {
            Messages.send(player, "commands.claim.chunk_claimed", land.getName(), Formatter.getBalance(chunkPrice));
        }

        if (land.getLocation() == null) {
            land.setLocation(player.getLocation());
        }

        ChunkBorder.show(player);
    }
}

