package me.tayebyassine.homestead.api.events.player;

import me.tayebyassine.homestead.models.Region;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;


/**
 * Fired when a banned player is unbanned from a region. Cancel to prevent the unban.
 */
public class UnbanPlayerEvent extends me.tayebyassine.homestead.api.events.APIEvent implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Region region;
    private final OfflinePlayer target;
    private boolean cancelled = false;

    /* Creates the unban player event. */
    public UnbanPlayerEvent(@NotNull Region region, @NotNull OfflinePlayer target) {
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

    /* Returns the unbanned player. */
    public @NotNull OfflinePlayer getUnbannedPlayer() {
        return target;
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

    /* Returns the event handlers. */
    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }
}
