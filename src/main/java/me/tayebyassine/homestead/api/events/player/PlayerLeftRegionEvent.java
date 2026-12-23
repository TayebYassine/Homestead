package me.tayebyassine.homestead.api.events.player;

import me.tayebyassine.homestead.models.Region;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;


/**
 * Fired when a player leaves a region they were a member of.
 */
public class PlayerLeftRegionEvent extends me.tayebyassine.homestead.api.events.APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Region region;
    private final OfflinePlayer player;

    /* Creates the player left region event. */
    public PlayerLeftRegionEvent(@NotNull Region region, @NotNull OfflinePlayer player) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        this.region = region;
        this.player = player;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the region. */
    public @NotNull Region getRegion() {
        return region;
    }

    /* Returns the player. */
    public @NotNull OfflinePlayer getPlayer() {
        return player;
    }

    /* Returns the event handlers. */
    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }
}
