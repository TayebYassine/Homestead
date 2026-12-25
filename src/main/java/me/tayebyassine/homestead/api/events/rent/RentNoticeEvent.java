package me.tayebyassine.homestead.api.events.rent;

import me.tayebyassine.homestead.api.events.APIEvent;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Fired when a notice is sent or retracted on a rental.
 */
public class RentNoticeEvent extends APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Land land;
    private final SubsetArea subsetArea;
    private final SeRent rent;
    private final boolean retracted;

    /* Creates the rent notice event. */
    public RentNoticeEvent(@NotNull Land land, @Nullable SubsetArea subsetArea, @NotNull SeRent rent, boolean retracted) {
        this.land = land;
        this.subsetArea = subsetArea;
        this.rent = rent;
        this.retracted = retracted;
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

    /* Returns the rent. */
    public @NotNull SeRent getRent() {
        return rent;
    }

    /* Checks whether it is retracted. */
    public boolean isRetracted() {
        return retracted;
    }

    /* Returns the event handlers. */
    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }
}
