package me.tayebyassine.homestead.api.events.land;

import me.tayebyassine.homestead.api.events.APIEvent;
import me.tayebyassine.homestead.database.models.Land;
import org.bukkit.Location;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;


/**
 * Fired when a land's spawn location is changed. Contains the old and new locations.
 */
public class LandLocationUpdateEvent extends APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Land land;
    private final Location oldLocation;
    private final Location newLocation;

    /* Creates the land location update event. */
    public LandLocationUpdateEvent(@NotNull Land land, @Nullable Location oldLocation, @Nullable Location newLocation) {
        this.land = land;
        this.oldLocation = oldLocation;
        this.newLocation = newLocation;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the land. */
    public @NotNull Land getLand() {
        return land;
    }

    /* Returns the old location. */
    public @Nullable Location getOldLocation() {
        return oldLocation;
    }

    /* Returns the new location. */
    public @Nullable Location getNewLocation() {
        return newLocation;
    }

    /* Returns the event handlers. */
    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }
}
