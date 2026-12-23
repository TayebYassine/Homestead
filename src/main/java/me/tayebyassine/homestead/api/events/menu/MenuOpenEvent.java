package me.tayebyassine.homestead.api.events.menu;

import me.tayebyassine.homestead.api.events.APIEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.Inventory;
import org.jetbrains.annotations.NotNull;

/**
 * Fired after a Homestead menu is opened for a player.
 */
public class MenuOpenEvent extends APIEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Player player;
    private final String menuKey;
    private final Inventory inventory;
    private final boolean paginated;

    /* Creates the menu open event. */
    public MenuOpenEvent(@NotNull Player player, @NotNull String menuKey, @NotNull Inventory inventory, boolean paginated) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        if (menuKey == null) {
            throw new IllegalArgumentException("Parameter 'menuKey' must not be null.");
        }

        if (inventory == null) {
            throw new IllegalArgumentException("Parameter 'inventory' must not be null.");
        }

        this.player = player;
        this.menuKey = menuKey;
        this.inventory = inventory;
        this.paginated = paginated;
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

    /* Returns the inventory. */
    public @NotNull Inventory getInventory() {
        return inventory;
    }

    /* Checks whether it is paginated. */
    public boolean isPaginated() {
        return paginated;
    }

    /* Returns the event handlers. */
    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }
}
