package me.tayebyassine.homestead.api.events.menu;

import me.tayebyassine.homestead.api.events.APIEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * Fired when a button is being rendered in a Homestead menu, before the player sees it. Cancel this
 * event to remove the button from the menu, or modify the ItemStack to change its appearance.
 */
public class MenuButtonRenderEvent extends APIEvent implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Player player;
    private final String menuKey;
    private final int slot;
    private ItemStack item;
    private boolean cancelled = false;

    /* Creates the menu button render event. */
    public MenuButtonRenderEvent(@NotNull Player player, @NotNull String menuKey, int slot, @NotNull ItemStack item) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        if (menuKey == null) {
            throw new IllegalArgumentException("Parameter 'menuKey' must not be null.");
        }

        if (item == null) {
            throw new IllegalArgumentException("Parameter 'item' must not be null.");
        }

        this.player = player;
        this.menuKey = menuKey;
        this.slot = slot;
        this.item = item;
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

    /* Returns the slot. */
    public int getSlot() {
        return slot;
    }

    /* Returns the item. */
    public @NotNull ItemStack getItem() {
        return item;
    }

    /* Sets the item. */
    public void setItem(@NotNull ItemStack item) {
        if (item == null) {
            throw new IllegalArgumentException("Parameter 'item' must not be null.");
        }

        this.item = item;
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
