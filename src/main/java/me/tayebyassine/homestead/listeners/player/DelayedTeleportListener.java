package me.tayebyassine.homestead.listeners.player;

import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.player.DelayedTeleport;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Cancels pending delayed teleports if the player moves (when configured) or quits the server.
 */
public final class DelayedTeleportListener implements Listener {
    /* Handles the player move event. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        final boolean cancelOnMove = Resources.<LandsFile>get(ResourceType.Lands).isDelayedTeleportCancelOnMove();
        if (!cancelOnMove) {
            return;
        }

        final Player player = event.getPlayer();

        if (!DelayedTeleport.tasks.containsKey(player.getUniqueId())) {
            return;
        }

        if (event.getFrom() == null || event.getTo() == null) {
            return;
        }

        final int fromX = event.getFrom().getBlockX();
        final int fromZ = event.getFrom().getBlockZ();
        final int toX = event.getTo().getBlockX();
        final int toZ = event.getTo().getBlockZ();

        if (fromX != toX || fromZ != toZ) {
            DelayedTeleport.cancelTeleport(player.getUniqueId());
            Messages.send(player, "common.teleport_error_player_moved");
        }
    }

    /* Handles the player quit event. */
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        final Player player = event.getPlayer();
        if (DelayedTeleport.tasks.containsKey(player.getUniqueId())) {
            DelayedTeleport.cancelTeleport(player.getUniqueId());
        }
    }
}