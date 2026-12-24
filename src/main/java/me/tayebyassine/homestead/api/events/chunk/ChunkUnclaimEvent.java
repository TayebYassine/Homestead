package me.tayebyassine.homestead.api.events.chunk;

import me.tayebyassine.homestead.api.events.APIEvent;
import me.tayebyassine.homestead.database.models.Land;
import org.bukkit.Chunk;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;


/**
 * Fired when chunks are about to be unclaimed. Cancel to prevent unclaiming.
 */
public class ChunkUnclaimEvent extends APIEvent implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Land region;
    private final Chunk chunk;
    private boolean cancelled = false;

    /* Creates the chunk unclaim event. */
    public ChunkUnclaimEvent(@NotNull Land region, @NotNull Chunk chunk) {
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
    public @NotNull Land getLand() {
        return region;
    }

    /* Returns the event handlers. */
    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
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
}
