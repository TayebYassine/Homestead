package me.tayebyassine.homestead.api.events.communication;

import me.tayebyassine.homestead.models.Region;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;


/**
 * Fired when a player sends a message in region chat.
 */
public class RegionChatEvent extends me.tayebyassine.homestead.api.events.APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Region region;
    private final OfflinePlayer player;
    private final String message;

    /* Creates the region chat event. */
    public RegionChatEvent(@NotNull Region region, @NotNull OfflinePlayer player, @NotNull String message) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        if (message == null) {
            throw new IllegalArgumentException("Parameter 'message' must not be null.");
        }

        this.region = region;
        this.player = player;
        this.message = message;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the region. */
    public @NotNull Region getRegion() {
        return region;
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
