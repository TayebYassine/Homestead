package me.tayebyassine.homestead.api.events.land;

import me.tayebyassine.homestead.api.events.APIEvent;
import me.tayebyassine.homestead.database.models.Land;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;


/**
 * Fired when a land's description is changed. Contains the old and new descriptions.
 */
public class LandDescriptionUpdateEvent extends APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Land land;
    private final String oldDescription;
    private final String newDescription;

    /* Creates the land description update event. */
    public LandDescriptionUpdateEvent(@NotNull Land land, @Nullable String oldDescription, @Nullable String newDescription) {
        this.land = land;
        this.oldDescription = oldDescription;
        this.newDescription = newDescription;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the land. */
    public @NotNull Land getLand() {
        return land;
    }

    /* Returns the old description. */
    public @Nullable String getOldDescription() {
        return oldDescription;
    }

    /* Returns the new description. */
    public @Nullable String getNewDescription() {
        return newDescription;
    }

    /* Returns the event handlers. */
    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }
}
