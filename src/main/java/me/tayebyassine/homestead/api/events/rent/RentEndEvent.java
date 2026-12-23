package me.tayebyassine.homestead.api.events.rent;

import me.tayebyassine.homestead.api.events.APIEvent;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.models.SubArea;
import me.tayebyassine.homestead.models.serialize.SeRent;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Fired when a rent is ended early by the renter or an admin. Cancel to prevent the rental from being
 * terminated.
 */
public class RentEndEvent extends APIEvent implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Region region;
    private final SubArea subArea;
    private final OfflinePlayer renter;
    private final SeRent rent;
    private boolean cancelled = false;

    /* Creates the rent end event. */
    public RentEndEvent(@NotNull Region region, @Nullable SubArea subArea, @NotNull OfflinePlayer renter, @NotNull SeRent rent) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (renter == null) {
            throw new IllegalArgumentException("Parameter 'renter' must not be null.");
        }

        if (rent == null) {
            throw new IllegalArgumentException("Parameter 'rent' must not be null.");
        }

        this.region = region;
        this.subArea = subArea;
        this.renter = renter;
        this.rent = rent;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the region. */
    public @NotNull Region getRegion() {
        return region;
    }

    /* Returns the sub area. */
    public @Nullable SubArea getSubArea() {
        return subArea;
    }

    /* Returns the renter. */
    public @NotNull OfflinePlayer getRenter() {
        return renter;
    }

    /* Returns the rent. */
    public @NotNull SeRent getRent() {
        return rent;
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
