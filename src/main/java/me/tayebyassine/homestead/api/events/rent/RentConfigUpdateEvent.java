package me.tayebyassine.homestead.api.events.rent;

import me.tayebyassine.homestead.api.events.APIEvent;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Fired when a rental configuration field is updated. Contains the old and new values for the changed
 * field.
 */
public class RentConfigUpdateEvent extends APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Land land;
    private final SubsetArea subsetArea;
    private final SeRent rent;
    private final String field;
    private final Object oldValue;
    private final Object newValue;

    /* Creates the rent config update event. */
    public RentConfigUpdateEvent(@NotNull Land land, @Nullable SubsetArea subsetArea, @NotNull SeRent rent,
                                 @NotNull String field, @Nullable Object oldValue, @Nullable Object newValue) {
        this.land = land;
        this.subsetArea = subsetArea;
        this.rent = rent;
        this.field = field;
        this.oldValue = oldValue;
        this.newValue = newValue;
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

    /* Returns the field. */
    public @NotNull String getField() {
        return field;
    }

    /* Returns the old value. */
    public @Nullable Object getOldValue() {
        return oldValue;
    }

    /* Returns the new value. */
    public @Nullable Object getNewValue() {
        return newValue;
    }

    /* Returns the event handlers. */
    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }
}
