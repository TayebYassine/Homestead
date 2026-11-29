package me.tayebyassine.homestead.api.events.region;

import me.tayebyassine.homestead.api.events.APIEvent;
import me.tayebyassine.homestead.models.Region;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;


/**
 * Fired when a region is about to be deleted. Cancel to prevent deletion.
 */
public class RegionDeleteEvent extends APIEvent implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Region region;
    private boolean cancelled = false;

    public RegionDeleteEvent(@NotNull Region region) {
        this.region = region;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    public @NotNull Region getRegion() {
        return region;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }
}
