package me.tayebyassine.homestead.api.events.player;

import me.tayebyassine.homestead.database.models.Land;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Fired when all pending invitations for a land are deleted at once.
 */
public class BulkDeleteInvitesEvent extends me.tayebyassine.homestead.api.events.APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Land land;

    /* Creates the bulk delete invites event. */
    public BulkDeleteInvitesEvent(@NotNull Land land) {
        this.land = land;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the land. */
    public @NotNull Land getLand() {
        return land;
    }

    /* Returns the event handlers. */
    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }
}
