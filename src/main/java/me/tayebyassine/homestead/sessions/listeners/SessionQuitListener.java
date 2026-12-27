package me.tayebyassine.homestead.sessions.listeners;

import me.tayebyassine.homestead.gui.InventoryManager;
import me.tayebyassine.homestead.gui.menus.land.MiscellaneousSettingsMenu;
import me.tayebyassine.homestead.sessions.AutoClaimSession;
import me.tayebyassine.homestead.sessions.ClaimFlySession;
import me.tayebyassine.homestead.sessions.PrivateChatSession;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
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
        final Player player = event.getPlayer();

        SelectedLandSession.remove(player);
        AutoClaimSession.remove(player);
        PrivateChatSession.remove(player);
        ClaimFlySession.remove(player);

        InventoryManager.forget(player);
        MiscellaneousSettingsMenu.forget(player);
    }
}
