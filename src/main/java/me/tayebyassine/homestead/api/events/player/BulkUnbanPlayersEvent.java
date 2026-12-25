package me.tayebyassine.homestead.api.events.player;

import me.tayebyassine.homestead.database.models.Land;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Fired when all banned players are unbanned from a land at once.
 */
public class BulkUnbanPlayersEvent extends me.tayebyassine.homestead.api.events.APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Land land;

    /* Creates the bulk unban players event. */
    public BulkUnbanPlayersEvent(@NotNull Land land) {
        this.land = land;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the land. */
    public @NotNull Land getLand() {
        return land;
    }

    /* Returns the event handlers. */
    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }
}
