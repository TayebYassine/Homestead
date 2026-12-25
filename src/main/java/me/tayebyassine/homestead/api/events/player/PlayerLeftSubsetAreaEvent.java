package me.tayebyassine.homestead.api.events.player;

import me.tayebyassine.homestead.database.models.SubsetArea;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;


/**
 * Fired when a player leaves a subset-area within a land.
 */
public class PlayerLeftSubsetAreaEvent extends me.tayebyassine.homestead.api.events.APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final SubsetArea subsetArea;
    private final OfflinePlayer player;

    /* Creates the player left subset area event. */
    public PlayerLeftSubsetAreaEvent(@NotNull SubsetArea subsetArea, @NotNull OfflinePlayer player) {
        this.subsetArea = subsetArea;
        this.player = player;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the subset area. */
    public @NotNull SubsetArea getSubsetArea() {
        return subsetArea;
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
