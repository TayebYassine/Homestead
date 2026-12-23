package me.tayebyassine.homestead.api.events.menu;

import me.tayebyassine.homestead.api.events.APIEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Fired when a Homestead menu is closed by a player.
 */
public class MenuCloseEvent extends APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Player player;
    private final String menuKey;

    /* Creates the menu close event. */
    public MenuCloseEvent(@NotNull Player player, @NotNull String menuKey) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        if (menuKey == null) {
            throw new IllegalArgumentException("Parameter 'menuKey' must not be null.");
        }

        this.player = player;
        this.menuKey = menuKey;
    }

    /* Returns the handler list of this event. */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /* Returns the player. */
    public @NotNull Player getPlayer() {
        return player;
    }

    /* Returns the menu key. */
    public @NotNull String getMenuKey() {
        return menuKey;
    }

    /* Returns the event handlers. */
    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }
}
