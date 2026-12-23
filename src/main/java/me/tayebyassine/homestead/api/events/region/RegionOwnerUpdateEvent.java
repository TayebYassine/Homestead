package me.tayebyassine.homestead.api.events.region;

import me.tayebyassine.homestead.api.events.APIEvent;
import me.tayebyassine.homestead.models.Region;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;


/**
 * Fired when a region's owner is changed. Contains the old and new owner players.
 */
public class RegionOwnerUpdateEvent extends APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Region region;
    private final OfflinePlayer oldOwner;
    private final OfflinePlayer newOwner;

    /* Creates the region owner update event. */
    public RegionOwnerUpdateEvent(@NotNull Region region, @Nullable OfflinePlayer oldOwner, @NotNull OfflinePlayer newOwner) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (newOwner == null) {
            throw new IllegalArgumentException("Parameter 'newOwner' must not be null.");
        }

        this.region = region;
        this.oldOwner = oldOwner;
        this.newOwner = newOwner;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the region. */
    public @NotNull Region getRegion() {
        return region;
    }

    /* Returns the old owner. */
    public @Nullable OfflinePlayer getOldOwner() {
        return oldOwner;
    }

    /* Returns the new owner. */
    public @NotNull OfflinePlayer getNewOwner() {
        return newOwner;
    }

    /* Returns the event handlers. */
    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }
}
