package me.tayebyassine.homestead.api.events.war;

import me.tayebyassine.homestead.api.events.APIEvent;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.War;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Fired when ownership of a region is transferred as a result of an ownership war.
 */
public class WarOwnershipTransferEvent extends APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final War war;
    private final Land region;
    private final OfflinePlayer oldOwner;
    private final OfflinePlayer newOwner;

    /* Creates the war ownership transfer event. */
    public WarOwnershipTransferEvent(@NotNull War war, @NotNull Land region,
                                     @NotNull OfflinePlayer oldOwner, @NotNull OfflinePlayer newOwner) {
                                         if (war == null) {
                                             throw new IllegalArgumentException("Parameter 'war' must not be null.");
                                         }

                                         if (region == null) {
                                             throw new IllegalArgumentException("Parameter 'region' must not be null.");
                                         }

                                         if (oldOwner == null) {
                                             throw new IllegalArgumentException("Parameter 'oldOwner' must not be null.");
                                         }

                                         if (newOwner == null) {
                                             throw new IllegalArgumentException("Parameter 'newOwner' must not be null.");
                                         }

        this.war = war;
        this.region = region;
        this.oldOwner = oldOwner;
        this.newOwner = newOwner;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the war. */
    public @NotNull War getWar() {
        return war;
    }

    /* Returns the region. */
    public @NotNull Land getLand() {
        return region;
    }

    /* Returns the old owner. */
    public @NotNull OfflinePlayer getOldOwner() {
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
