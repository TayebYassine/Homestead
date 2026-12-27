package me.tayebyassine.homestead.listeners.player;

import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import me.tayebyassine.homestead.utility.player.PlayerTeleport;

/**
 * Solution to {@link PlayerPortalEvent} since it doesn't emit when a player enters the Exit Portal,
 * which is weird.
 */
public final class PlayerEnterEndExitPortalListener implements Listener {

    private static final Map<UUID, Location> LAST_LOCATIONS = new ConcurrentHashMap<>();

    /* Handles the player move event. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        final Player player = event.getPlayer();

        if (player.getWorld().getEnvironment() != World.Environment.THE_END) {
            LAST_LOCATIONS.remove(player.getUniqueId());
            return;
        }

        final Location loc = event.getTo();

        final double distanceSquared = loc.getX() * loc.getX() + loc.getZ() * loc.getZ();
        if (distanceSquared <= 64.0) {
            LAST_LOCATIONS.put(player.getUniqueId(), loc.clone());
        } else {
            LAST_LOCATIONS.remove(player.getUniqueId());
        }
    }

    /* Handles the player change world event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerChangeWorld(PlayerChangedWorldEvent event) {
        final Player player = event.getPlayer();

        if (event.getFrom().getEnvironment() != World.Environment.THE_END) {
            return;
        }

        final Location lastLoc = LAST_LOCATIONS.remove(player.getUniqueId());

        if (lastLoc == null) {
            return;
        }

        final Block blockAt = lastLoc.getBlock();

        if (blockAt.getType() != Material.END_PORTAL) {
            return;
        }

        if (!Resources.<LandsFile>get(ResourceType.Lands)
                .teleportPlayersBackToLandSpawnWhenEnteringEndExitPortal()) {
            return;
        }

        final Land land = SelectedLandSession.get(player);

        if (land == null || land.getLocation() == null) {
            return;
        }

        final Location targetLocation = land.getLocation().toBukkit();

        PlayerTeleport.teleportPlayer(player, targetLocation);
    }

    /* Handles the player quit event. */
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        final Player player = event.getPlayer();

        LAST_LOCATIONS.remove(player.getUniqueId());
    }
}
