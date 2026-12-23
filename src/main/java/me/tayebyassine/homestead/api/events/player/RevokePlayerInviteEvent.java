package me.tayebyassine.homestead.api.events.player;

import me.tayebyassine.homestead.models.Region;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;


/**
 * Fired when a pending invitation to a region is revoked.
 */
public class RevokePlayerInviteEvent extends me.tayebyassine.homestead.api.events.APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Region region;
    private final OfflinePlayer target;

    /* Creates the revoke player invite event. */
    public RevokePlayerInviteEvent(@NotNull Region region, @NotNull OfflinePlayer target) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (target == null) {
            throw new IllegalArgumentException("Parameter 'target' must not be null.");
        }

        this.region = region;
        this.target = target;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the region. */
    public @NotNull Region getRegion() {
        return region;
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
