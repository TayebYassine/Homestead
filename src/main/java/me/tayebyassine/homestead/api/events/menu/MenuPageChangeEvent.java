package me.tayebyassine.homestead.api.events.menu;

import me.tayebyassine.homestead.api.events.APIEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Fired when a player navigates to a different page in a paginated menu. Cancel this event to prevent
 * the page transition.
 */
public class MenuPageChangeEvent extends APIEvent implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Player player;
    private final String menuKey;
    private final int fromPage;
    private final int toPage;
    private boolean cancelled = false;

    /* Creates the menu page change event. */
    public MenuPageChangeEvent(@NotNull Player player, @NotNull String menuKey, int fromPage, int toPage) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        if (menuKey == null) {
            throw new IllegalArgumentException("Parameter 'menuKey' must not be null.");
        }

        this.player = player;
        this.menuKey = menuKey;
        this.fromPage = fromPage;
        this.toPage = toPage;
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

    /* Returns the page the menu leaves. */
    public int getFromPage() {
        return fromPage;
    }

    /* Returns the page the menu goes to. */
    public int getToPage() {
        return toPage;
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
