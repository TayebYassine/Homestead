package me.tayebyassine.homestead.api.events.war;

import me.tayebyassine.homestead.api.events.APIEvent;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.War;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Fired when ownership of a land is transferred as a result of an ownership war.
 */
public class WarOwnershipTransferEvent extends APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final War war;
    private final Land land;
    private final OfflinePlayer oldOwner;
    private final OfflinePlayer newOwner;

    /* Creates the war ownership transfer event. */
    public WarOwnershipTransferEvent(@NotNull War war, @NotNull Land land,
                                     @NotNull OfflinePlayer oldOwner, @NotNull OfflinePlayer newOwner) {
        this.war = war;
        this.land = land;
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

    /* Returns the land. */
    public @NotNull Land getLand() {
        return land;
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
