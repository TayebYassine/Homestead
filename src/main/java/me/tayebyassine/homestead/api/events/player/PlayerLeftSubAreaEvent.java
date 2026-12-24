package me.tayebyassine.homestead.api.events.player;

import me.tayebyassine.homestead.database.models.SubsetArea;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;


/**
 * Fired when a player leaves a sub-area within a region.
 */
public class PlayerLeftSubAreaEvent extends me.tayebyassine.homestead.api.events.APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final SubsetArea subArea;
    private final OfflinePlayer player;

    /* Creates the player left sub area event. */
    public PlayerLeftSubAreaEvent(@NotNull SubsetArea subArea, @NotNull OfflinePlayer player) {
        if (subArea == null) {
            throw new IllegalArgumentException("Parameter 'subArea' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        this.subArea = subArea;
        this.player = player;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the sub area. */
    public @NotNull SubsetArea getSubsetArea() {
        return subArea;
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
