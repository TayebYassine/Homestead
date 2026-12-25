package me.tayebyassine.homestead.api.events.land;

import me.tayebyassine.homestead.api.events.APIEvent;
import me.tayebyassine.homestead.database.models.Land;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;


/**
 * Fired when a land's name is changed. Contains the old and new names.
 */
public class LandNameUpdateEvent extends APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Land land;
    private final String oldName;
    private final String newName;

    /* Creates the land name update event. */
    public LandNameUpdateEvent(@NotNull Land land, @NotNull String oldName, @NotNull String newName) {
        this.land = land;
        this.oldName = oldName;
        this.newName = newName;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the land. */
    public @NotNull Land getLand() {
        return land;
    }

    /* Returns the old name. */
    public @NotNull String getOldName() {
        return oldName;
    }

    /* Returns the new name. */
    public @NotNull String getNewName() {
        return newName;
    }

    /* Returns the event handlers. */
    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }
}
