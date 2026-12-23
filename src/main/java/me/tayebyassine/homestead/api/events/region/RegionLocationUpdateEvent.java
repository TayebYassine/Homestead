package me.tayebyassine.homestead.api.events.region;

import me.tayebyassine.homestead.api.events.APIEvent;
import me.tayebyassine.homestead.models.Region;
import org.bukkit.Location;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;


/**
 * Fired when a region's spawn location is changed. Contains the old and new locations.
 */
public class RegionLocationUpdateEvent extends APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Region region;
    private final Location oldLocation;
    private final Location newLocation;

    /* Creates the region location update event. */
    public RegionLocationUpdateEvent(@NotNull Region region, @Nullable Location oldLocation, @Nullable Location newLocation) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        this.region = region;
        this.oldLocation = oldLocation;
        this.newLocation = newLocation;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the region. */
    public @NotNull Region getRegion() {
        return region;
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
