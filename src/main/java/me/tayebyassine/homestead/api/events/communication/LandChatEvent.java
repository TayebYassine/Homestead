package me.tayebyassine.homestead.api.events.communication;

import me.tayebyassine.homestead.database.models.Land;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;


/**
 * Fired when a player sends a message in land chat.
 */
public class LandChatEvent extends me.tayebyassine.homestead.api.events.APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Land land;
    private final OfflinePlayer player;
    private final String message;

    /* Creates the land chat event. */
    public LandChatEvent(@NotNull Land land, @NotNull OfflinePlayer player, @NotNull String message) {
        this.land = land;
        this.player = player;
        this.message = message;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the land. */
    public @NotNull Land getLand() {
        return land;
    }

    /* Returns the player. */
    public @NotNull OfflinePlayer getPlayer() {
        return player;
    }

    /* Returns the message. */
    public @NotNull String getMessage() {
        return message;
    }

    /* Returns the event handlers. */
    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }
}
