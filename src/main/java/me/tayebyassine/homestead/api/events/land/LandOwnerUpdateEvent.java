package me.tayebyassine.homestead.api.events.land;

import me.tayebyassine.homestead.api.events.APIEvent;
import me.tayebyassine.homestead.database.models.Land;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;


/**
 * Fired when a land's owner is changed. Contains the old and new owner players.
 */
public class LandOwnerUpdateEvent extends APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Land land;
    private final OfflinePlayer oldOwner;
    private final OfflinePlayer newOwner;

    /* Creates the land owner update event. */
    public LandOwnerUpdateEvent(@NotNull Land land, @Nullable OfflinePlayer oldOwner, @NotNull OfflinePlayer newOwner) {
        this.land = land;
        this.oldOwner = oldOwner;
        this.newOwner = newOwner;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the land. */
    public @NotNull Land getLand() {
        return land;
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
