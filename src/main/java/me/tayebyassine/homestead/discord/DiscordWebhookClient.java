package me.tayebyassine.homestead.discord;

import me.tayebyassine.homestead.api.events.APIEvent;
import me.tayebyassine.homestead.api.events.communication.PlayerMailEvent;
import me.tayebyassine.homestead.api.events.communication.LandChatEvent;
import me.tayebyassine.homestead.api.events.player.PlayerJoinLandEvent;
import me.tayebyassine.homestead.api.events.player.PlayerLeftLandEvent;
import me.tayebyassine.homestead.api.events.land.*;
import me.tayebyassine.homestead.logs.Logger;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/* Sends messages to a Discord webhook. */
public class DiscordWebhookClient {
    private final String webhookUrl;

    /* Creates a new DiscordWebhookClient instance. */
    public DiscordWebhookClient(String url) {
        this.webhookUrl = url;
    }

    /* Sends the content. */
    public void sendContent(@NotNull String message, Object... data) throws Exception {
        for (int i = 0; i < data.length; i++) {
            message = Formatter.applyPlaceholders(message, new Placeholder()
                    .add("{" + i + "}", data[i])
            );
        }

        executePost("{\"content\": \"" + escapeJson(message) + "\"}");
    }

    /* Sends the content. */
    public void sendContent(@NotNull String message) throws Exception {
        executePost("{\"content\": \"" + escapeJson(message) + "\"}");
    }

    /* Sends the HTTP POST request. */
    private void executePost(String jsonPayload) throws Exception {
        final URL url = new URI(webhookUrl).toURL();
        final HttpURLConnection connection = (HttpURLConnection) url.openConnection();

        connection.setRequestMethod("POST");
        connection.setRequestProperty("Content-Type", "application/json");
        connection.setDoOutput(true);

        try (OutputStream os = connection.getOutputStream()) {
            final byte[] input = jsonPayload.getBytes(StandardCharsets.UTF_8);
            os.write(input, 0, input.length);
        }

        final int responseCode = connection.getResponseCode();
        connection.disconnect();
    }

    /* Escapes the JSON. */
    private String escapeJson(String input) {
        if (input == null) return "";
        return input
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    /* Returns the event enabled. */
    public boolean getEventEnabled(String eventName) {
        return Resources.<ConfigFile>get(ResourceType.Config).isDiscordEventEnabled(eventName);
    }

    /* Returns the event message. */
    public String getEventMessage(String eventName) {
        return Resources.<ConfigFile>get(ResourceType.Config).getDiscordEventMessage(eventName);
    }

    /* Calls the Discord webhook for the event. */
    public void callEventDiscordWebhook(APIEvent event) {
        try {
            switch (event) {
                case LandCreateEvent e -> {
                    if (getEventEnabled("land_create")) {
                        final Land land = e.getLand();

                        sendContent(getEventMessage("land_create"), land.getName());
                    }
                }
                case LandDeleteEvent e -> {
                    if (getEventEnabled("land_delete")) {
                        final Land land = e.getLand();

                        sendContent(getEventMessage("land_delete"), land.getName());
                    }
                }
                case LandNameUpdateEvent e -> {
                    if (getEventEnabled("land_rename")) {
                        sendContent(getEventMessage("land_rename"), e.getOldName(), e.getNewName());
                    }
                }
                case LandDisplaynameUpdateEvent e -> {
                    if (getEventEnabled("land_displayname_update")) {
                        sendContent(getEventMessage("land_displayname_update"), e.getOldDisplayname(), e.getNewDisplayname());
                    }
                }
                case LandDescriptionUpdateEvent e -> {
                    if (getEventEnabled("land_description_update")) {
                        sendContent(getEventMessage("land_description_update"), e.getOldDescription(), e.getNewDescription());
                    }
                }
                case LandChatEvent e -> {
                    if (getEventEnabled("land_private_chat")) {
                        final Land land = e.getLand();
                        final OfflinePlayer player = e.getPlayer();

                        sendContent(getEventMessage("land_private_chat"), player.getName(), player.getUniqueId(), land.getName(), e.getMessage());
                    }
                }
                case LandOwnerUpdateEvent e -> {
                    if (getEventEnabled("land_owner_transfer")) {
                        final Land land = e.getLand();
                        final OfflinePlayer oldOwner = e.getOldOwner();
                        final OfflinePlayer newOwner = e.getNewOwner();

                        sendContent(getEventMessage("land_owner_transfer"), oldOwner == null ? "?" : oldOwner.getName(), newOwner.getName(), land.getName());
                    }
                }
                case PlayerMailEvent e -> {
                    if (getEventEnabled("player_send_mail")) {
                        final Land land = e.getLand();
                        final OfflinePlayer player = e.getPlayer();

                        sendContent(getEventMessage("player_send_mail"), player.getName(), player.getUniqueId(), land.getName(), e.getMessage());
                    }
                }
                case PlayerJoinLandEvent e -> {
                    if (getEventEnabled("player_join_land")) {
                        final Land land = e.getLand();
                        final OfflinePlayer player = e.getPlayer();

                        sendContent(getEventMessage("player_join_land"), player.getName(), player.getUniqueId(), land.getName());
                    }
                }
                case PlayerLeftLandEvent e -> {
                    if (getEventEnabled("player_left_land")) {
                        final Land land = e.getLand();
                        final OfflinePlayer player = e.getPlayer();

                        sendContent(getEventMessage("player_left_land"), player.getName(), player.getUniqueId(), land.getName());
                    }
                }
                default -> { /* do nothing */ }
            }
        } catch (Exception e) {
            Logger.error(e);
        }
    }
}
