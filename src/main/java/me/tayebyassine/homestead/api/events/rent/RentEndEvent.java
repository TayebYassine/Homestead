package me.tayebyassine.homestead.api.events.rent;

import me.tayebyassine.homestead.api.events.APIEvent;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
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
    private final Land land;
    private final SubsetArea subsetArea;
    private final OfflinePlayer renter;
    private final SeRent rent;
    private boolean cancelled = false;

    /* Creates the rent end event. */
    public RentEndEvent(@NotNull Land land, @Nullable SubsetArea subsetArea, @NotNull OfflinePlayer renter, @NotNull SeRent rent) {
        this.land = land;
        this.subsetArea = subsetArea;
        this.renter = renter;
        this.rent = rent;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the land. */
    public @NotNull Land getLand() {
        return land;
    }

    /* Returns the subset area. */
    public @Nullable SubsetArea getSubsetArea() {
        return subsetArea;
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
