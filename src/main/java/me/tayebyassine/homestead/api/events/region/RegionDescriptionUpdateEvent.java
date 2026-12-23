package me.tayebyassine.homestead.api.events.region;

import me.tayebyassine.homestead.api.events.APIEvent;
import me.tayebyassine.homestead.models.Region;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;


/**
 * Fired when a region's description is changed. Contains the old and new descriptions.
 */
public class RegionDescriptionUpdateEvent extends APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Region region;
    private final String oldDescription;
    private final String newDescription;

    /* Creates the region description update event. */
    public RegionDescriptionUpdateEvent(@NotNull Region region, @Nullable String oldDescription, @Nullable String newDescription) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        this.region = region;
        this.oldDescription = oldDescription;
        this.newDescription = newDescription;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the region. */
    public @NotNull Region getRegion() {
        return region;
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
