package me.tayebyassine.homestead.api.events.chunk;

import me.tayebyassine.homestead.api.events.APIEvent;
import me.tayebyassine.homestead.models.Region;
import org.bukkit.Chunk;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;


/**
 * Fired when chunks are about to be claimed. Cancel to prevent claiming.
 */
public class ChunkClaimEvent extends APIEvent implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Region region;
    private final Chunk chunk;
    private boolean cancelled = false;

    /* Creates the chunk claim event. */
    public ChunkClaimEvent(@NotNull Region region, @NotNull Chunk chunk) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (chunk == null) {
            throw new IllegalArgumentException("Parameter 'chunk' must not be null.");
        }

        this.region = region;
        this.chunk = chunk;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the chunk. */
    public @NotNull Chunk getChunk() {
        return chunk;
    }

    /* Returns the region. */
    public @NotNull Region getRegion() {
        return region;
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
