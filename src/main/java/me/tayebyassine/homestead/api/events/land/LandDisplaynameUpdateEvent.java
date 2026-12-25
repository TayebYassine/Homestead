package me.tayebyassine.homestead.api.events.land;

import me.tayebyassine.homestead.api.events.APIEvent;
import me.tayebyassine.homestead.database.models.Land;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;


/**
 * Fired when a land's display name is changed. Contains the old and new display names.
 */
public class LandDisplaynameUpdateEvent extends APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Land land;
    private final String oldDisplayname;
    private final String newDisplayname;

    /* Creates the land display name update event. */
    public LandDisplaynameUpdateEvent(@NotNull Land land, @Nullable String oldDisplayname, @Nullable String newDisplayname) {
        this.land = land;
        this.oldDisplayname = oldDisplayname;
        this.newDisplayname = newDisplayname;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the land. */
    public @NotNull Land getLand() {
        return land;
    }

    /* Returns the old display name. */
    public @Nullable String getOldDisplayname() {
        return oldDisplayname;
    }

    /* Returns the new display name. */
    public @Nullable String getNewDisplayname() {
        return newDisplayname;
    }

    /* Returns the event handlers. */
    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }
}
