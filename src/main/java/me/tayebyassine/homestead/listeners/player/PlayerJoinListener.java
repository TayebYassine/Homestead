package me.tayebyassine.homestead.listeners.player;

import me.tayebyassine.homestead.managers.InviteManager;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

/**
 * Sends a welcome message to players on join, including the number of unread land logs and pending
 * land invites, when the feature is enabled in the configuration.
 */
public final class PlayerJoinListener implements Listener {
    /* Handles the player join event. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerJoin(PlayerJoinEvent event) {
        final Player player = event.getPlayer();

        final boolean welcomeEnabled = Resources.<LandsFile>get(ResourceType.Lands).isWelcomeMessageEnabled();

        if (!welcomeEnabled) return;

        final String message = Resources.<LandsFile>get(ResourceType.Lands).getWelcomeMessage();

        long unreadLogs = 0;

        for (Land land : LandManager.getLandsOwnedByPlayer(player)) {
            unreadLogs += LogManager.getLogs(land).stream().filter(log -> !log.isRead()).count();
        }

        Messages.sendString(player, Formatter.applyPlaceholders(message, new Placeholder()
                .add("{unread-logs}", unreadLogs)
                .add("{lands-invited}", InviteManager.getInvitesOfPlayer(player).size())
                .add("{player}", player.getName())
        ));
    }
}
