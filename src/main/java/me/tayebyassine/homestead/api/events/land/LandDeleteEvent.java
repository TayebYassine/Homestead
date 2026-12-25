package me.tayebyassine.homestead.api.events.land;

import me.tayebyassine.homestead.api.events.APIEvent;
import me.tayebyassine.homestead.database.models.Land;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;


/**
 * Fired when a land is about to be deleted. Cancel to prevent deletion.
 */
public class LandDeleteEvent extends APIEvent implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Land land;
    private boolean cancelled = false;

    /* Creates the land delete event. */
    public LandDeleteEvent(@NotNull Land land) {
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

    /* Checks whether the event is cancelled. */
    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    /* Sets whether the event is cancelled. */
    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }
}
