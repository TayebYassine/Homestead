package me.tayebyassine.homestead.sessions;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Removes the selected land session of a player who left the server. The selected land
 * stays in the player's persistent data.
 */
public final class SelectedLandQuitListener implements Listener {

    /* Handles the player quit event. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();

        SelectedLandSession.removeFromMap(player);
    }
}
