package me.tayebyassine.homestead.api.events.menu;

import me.tayebyassine.homestead.api.events.APIEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Fired when a player clicks inside a Homestead menu. Cancel this event to prevent the default button
 * action from executing.
 */
public class MenuClickEvent extends APIEvent implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Player player;
    private final String menuKey;
    private final int slot;
    private final ClickType clickType;
    private final ItemStack clickedItem;
    private final boolean hasCallback;
    private boolean cancelled = false;

    /* Creates the menu click event. */
    public MenuClickEvent(@NotNull Player player, @NotNull String menuKey, int slot,
                          @NotNull ClickType clickType, @Nullable ItemStack clickedItem, boolean hasCallback) {
                              if (player == null) {
                                  throw new IllegalArgumentException("Parameter 'player' must not be null.");
                              }

                              if (menuKey == null) {
                                  throw new IllegalArgumentException("Parameter 'menuKey' must not be null.");
                              }

                              if (clickType == null) {
                                  throw new IllegalArgumentException("Parameter 'clickType' must not be null.");
                              }

        this.player = player;
        this.menuKey = menuKey;
        this.slot = slot;
        this.clickType = clickType;
        this.clickedItem = clickedItem;
        this.hasCallback = hasCallback;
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

    /* Returns the click type. */
    public @NotNull ClickType getClickType() {
        return clickType;
    }

    /* Returns the clicked item. */
    public @Nullable ItemStack getClickedItem() {
        return clickedItem;
    }

    /* Checks whether it has a callback. */
    public boolean hasCallback() {
        return hasCallback;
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
