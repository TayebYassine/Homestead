package me.tayebyassine.homestead.api.events.rent;

import me.tayebyassine.homestead.api.events.APIEvent;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Fired when a rent expires and access is revoked.
 */
public class RentExpireEvent extends APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Land land;
    private final SubsetArea subsetArea;
    private final OfflinePlayer renter;
    private final SeRent rent;

    /* Creates the rent expire event. */
    public RentExpireEvent(@NotNull Land land, @Nullable SubsetArea subsetArea, @NotNull OfflinePlayer renter, @NotNull SeRent rent) {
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
}
