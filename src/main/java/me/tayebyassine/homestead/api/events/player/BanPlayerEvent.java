package me.tayebyassine.homestead.api.events.player;

import me.tayebyassine.homestead.models.Region;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;


/**
 * Fired when a player is banned from a region. Cancel to prevent the ban.
 */
public class BanPlayerEvent extends me.tayebyassine.homestead.api.events.APIEvent implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Region region;
    private final OfflinePlayer target;
    private final String reason;
    private boolean cancelled = false;

    /* Creates the ban player event. */
    public BanPlayerEvent(@NotNull Region region, @NotNull OfflinePlayer target, @NotNull String reason) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (target == null) {
            throw new IllegalArgumentException("Parameter 'target' must not be null.");
        }

        if (reason == null) {
            throw new IllegalArgumentException("Parameter 'reason' must not be null.");
        }

        this.region = region;
        this.target = target;
        this.reason = reason;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the region. */
    public @NotNull Region getRegion() {
        return region;
    }

    /* Returns the banned player. */
    public @NotNull OfflinePlayer getBannedPlayer() {
        return target;
    }

    /* Returns the reason. */
    public @Nullable String getReason() {
        return reason;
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
