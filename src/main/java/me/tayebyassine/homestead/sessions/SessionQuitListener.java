package me.tayebyassine.homestead.sessions;

import me.tayebyassine.homestead.gui.InventoryManager;
import me.tayebyassine.homestead.gui.menus.land.MiscellaneousSettingsMenu;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Removes what is kept in memory for a player who left.
 */
public final class SessionQuitListener implements Listener {

    /* Handles the player quit event. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();

        AutoClaimSession.removeSession(player);
        PrivateChatSession.removeSession(player);
        InventoryManager.forget(player);
        MiscellaneousSettingsMenu.forget(player);
    }
}
