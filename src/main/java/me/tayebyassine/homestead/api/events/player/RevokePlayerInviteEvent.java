package me.tayebyassine.homestead.api.events.player;

import me.tayebyassine.homestead.database.models.Land;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;


/**
 * Fired when a pending invitation to a land is revoked.
 */
public class RevokePlayerInviteEvent extends me.tayebyassine.homestead.api.events.APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Land land;
    private final OfflinePlayer target;

    /* Creates the revoke player invite event. */
    public RevokePlayerInviteEvent(@NotNull Land land, @NotNull OfflinePlayer target) {
        this.land = land;
        this.target = target;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the land. */
    public @NotNull Land getLand() {
        return land;
    }

    /* Returns the invited player. */
    public @NotNull OfflinePlayer getInvitedPlayer() {
        return target;
    }

    /* Returns the event handlers. */
    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }
}
