package me.tayebyassine.homestead.api.events.region;

import me.tayebyassine.homestead.api.events.APIEvent;
import me.tayebyassine.homestead.models.Region;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;


/**
 * Fired when a region's name is changed. Contains the old and new names.
 */
public class RegionNameUpdateEvent extends APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Region region;
    private final String oldName;
    private final String newName;

    /* Creates the region name update event. */
    public RegionNameUpdateEvent(@NotNull Region region, @NotNull String oldName, @NotNull String newName) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (oldName == null) {
            throw new IllegalArgumentException("Parameter 'oldName' must not be null.");
        }

        if (newName == null) {
            throw new IllegalArgumentException("Parameter 'newName' must not be null.");
        }

        this.region = region;
        this.oldName = oldName;
        this.newName = newName;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the region. */
    public @NotNull Region getRegion() {
        return region;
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
