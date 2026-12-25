package me.tayebyassine.homestead.api.events.player;

import me.tayebyassine.homestead.database.models.Land;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;


/**
 * Fired when a player leaves a land they were a member of.
 */
public class PlayerLeftLandEvent extends me.tayebyassine.homestead.api.events.APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Land land;
    private final OfflinePlayer player;

    /* Creates the player left land event. */
    public PlayerLeftLandEvent(@NotNull Land land, @NotNull OfflinePlayer player) {
        this.land = land;
        this.player = player;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the land. */
    public @NotNull Land getLand() {
        return land;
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
