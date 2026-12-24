package me.tayebyassine.homestead.listeners.player;

import me.tayebyassine.homestead.managers.InviteManager;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.RegionsFile;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.java.Placeholder;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

/**
 * Sends a welcome message to players on join, including the number of unread region logs and pending
 * region invites, when the feature is enabled in the configuration.
 */
public final class PlayerJoinListener implements Listener {
    /* Handles the player join event. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();

        boolean welcomeEnabled = Resources.<RegionsFile>get(ResourceType.Regions).isWelcomeMessageEnabled();

        if (!welcomeEnabled) return;

        String message = Resources.<RegionsFile>get(ResourceType.Regions).getWelcomeMessage();

        long unreadLogs = 0;

        for (Land region : RegionManager.getRegionsOwnedByPlayer(player)) {
            unreadLogs += LogManager.getLogs(region).stream().filter(log -> !log.isRead()).count();
        }

        Messages.sendString(player, Formatter.applyPlaceholders(message, new Placeholder()
                .add("{unread-logs}", unreadLogs)
                .add("{regions-invited}", InviteManager.getInvitesOfPlayer(player).size())
                .add("{player}", player.getName())
        ));
    }
}
