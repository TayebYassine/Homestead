package me.tayebyassine.homestead.listeners.player;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.communication.LandChatEvent;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LanguageFile;
import me.tayebyassine.homestead.sessions.PrivateChatSession;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.ColorTranslator;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Routes chat messages sent by players in a private-land chat session to the land's members only,
 * and fires a {@link me.tayebyassine.homestead.api.events.communication.LandChatEvent}.
 */
public final class PrivateLandChatListener implements Listener {
    /* Sends the message. */
    private static void sendMessage(Player player, String path) {
        Object obj = Resources.<LanguageFile>get(ResourceType.Language).getRaw("commands." + path);

        if (obj == null) obj = "NULL";

        if (obj instanceof String message) {
            Messages.send(player, message);
        } else if (obj instanceof List<?> list) {
            final String message = list.stream().map(String::valueOf).collect(Collectors.joining("\n"));

            Messages.send(player, message);
        }
    }

    /* Handles the chat event. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent event) {
        final Player player = event.getPlayer();

        if (!PrivateChatSession.hasSession(player)) {
            return;
        }

        event.setCancelled(true);

        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            sendMessage(player, "chat.no_selected_land");
            return;
        }

        final String message = event.getMessage();

        if (ColorTranslator.containsMiniMessageTag(message)) {
            sendMessage(player, "chat.minimessage_forbidden");
            return;
        }

        LandManager.sendPrivateChat(land, player, message);

        Homestead.callEvent(new LandChatEvent(land, player, message));
    }
}
