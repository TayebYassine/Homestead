package me.tayebyassine.homestead.gui;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.menu.MenuButtonRenderEvent;
import me.tayebyassine.homestead.api.events.menu.MenuClickEvent;
import me.tayebyassine.homestead.api.events.menu.MenuCloseEvent;
import me.tayebyassine.homestead.api.events.menu.MenuOpenEvent;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.gui.helpers.MenuTitles;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.ColorTranslator;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;

/**
 * Base menu class providing a builder-pattern API for creating non-paginated Bukkit inventory menus.
 */
public class Menu implements Listener {

    protected final Homestead plugin;
    protected final Inventory inventory;
    protected final Map<Integer, BiConsumer<Player, InventoryClickEvent>> callbacks = new HashMap<>();
    protected final BooleanSupplier requirement;
    protected final String menuKey;
    protected boolean passthrough;

    /* Creates the  menu. */
    protected Menu(Builder<?> builder) {
        this.plugin = Homestead.getInstance();
        this.inventory = Bukkit.createInventory(null, builder.size, ColorTranslator.translate(builder.title));
        this.passthrough = builder.passthrough;
        this.requirement = builder.requirement;
        this.menuKey = builder.menuKey;

        for (Map.Entry<Integer, ItemStack> entry : builder.items.entrySet()) {
            inventory.setItem(entry.getKey(), entry.getValue());
        }

        callbacks.putAll(builder.buttons);

        if (builder.filler != null) {
            for (int i = 0; i < inventory.getSize(); i++) {
                if (inventory.getItem(i) == null) {
                    inventory.setItem(i, builder.filler);
                }
            }
        }

        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Creates a new builder for a menu with the given title key and size.
     *
     * @param menuKey Identifier of the menu.
     * @param size Inventory size.
     * @return New builder for a menu with the given title key and size.
     */
    public static Builder<?> builder(String menuKey, int size) {
        return new Builder<>(menuKey, size);
    }

    /**
     * Creates a new builder with a placeholder applied to the menu title.
     *
     * @param menuKey Identifier of the menu.
     * @param placeholder Placeholder values to apply.
     * @param size Inventory size.
     * @return New builder with a placeholder applied to the menu title.
     */
    public static Builder<?> builder(String menuKey, Placeholder placeholder, int size) {
        return new Builder<>(menuKey, placeholder, size);
    }

    /**
     * Creates a new builder with passthrough mode enabled or disabled.
     *
     * @param menuKey Identifier of the menu.
     * @param size Inventory size.
     * @param passthrough {@code true} to let clicks pass through to the player's inventory.
     * @return New builder with passthrough mode enabled or disabled.
     */
    public static Builder<?> builder(String menuKey, int size, boolean passthrough) {
        return new Builder<>(menuKey, null, size, passthrough);
    }

    /**
     * Creates a new builder with a placeholder and passthrough mode.
     *
     * @param menuKey Identifier of the menu.
     * @param placeholder Placeholder values to apply.
     * @param size Inventory size.
     * @param passthrough {@code true} to let clicks pass through to the player's inventory.
     * @return New builder with a placeholder and passthrough mode.
     */
    public static Builder<?> builder(String menuKey, Placeholder placeholder, int size, boolean passthrough) {
        return new Builder<>(menuKey, placeholder, size, passthrough);
    }

    /**
     * Sets whether clicks in this menu pass through to the player's inventory.
     *
     * @param passthrough New pass-through state.
     * @return This instance.
     */
    public Menu setPassthrough(boolean passthrough) {
        this.passthrough = passthrough;
        return this;
    }

    /**
     * Places an item in the specified slot of this menu.
     *
     * @param slot Inventory slot index.
     * @param item Item to place.
     * @return This instance.
     */
    public Menu setItem(int slot, ItemStack item) {
        if (isValidSlot(slot)) {
            inventory.setItem(slot, item);
        }
        return this;
    }

    /**
     * Places a clickable button in the specified slot with an associated callback.
     *
     * @param slot Inventory slot index.
     * @param item Item to place.
     * @param callback Callback to invoke.
     * @return This instance.
     */
    public Menu setButton(int slot, ItemStack item, BiConsumer<Player, InventoryClickEvent> callback) {
        if (!isValidSlot(slot)) return this;

        inventory.setItem(slot, item);
        if (callback != null) {
            callbacks.put(slot, callback);
        }
        return this;
    }

    /**
     * Fills all empty slots in the inventory with the given filler item.
     *
     * @param filler Filler item.
     * @return This instance.
     */
    public Menu fillEmptySlots(ItemStack filler) {
        for (int i = 0; i < inventory.getSize(); i++) {
            if (inventory.getItem(i) == null) {
                inventory.setItem(i, filler);
            }
        }
        return this;
    }

    /**
     * Fills all empty slots with the default empty slot item from {@link MenuButtons}.
     *
     * @return This instance.
     */
    public Menu fillEmptySlots() {
        return fillEmptySlots(MenuButtons.getEmptySlot());
    }

    /**
     * Opens this menu for the specified player and registers the player with {@link InventoryManager}.
     *
     * @param player Target player.
     */
    public void open(Player player) {
        if (!requirement.getAsBoolean()) {
            destroy();
            return;
        }

        for (int i = 0; i < inventory.getSize(); i++) {
            final ItemStack item = inventory.getItem(i);
            if (item != null) {
                final MenuButtonRenderEvent renderEvent = new MenuButtonRenderEvent(player, menuKey, i, item);
                Homestead.callEvent(renderEvent);
                if (renderEvent.isCancelled()) {
                    inventory.setItem(i, null);
                } else if (renderEvent.getItem() != item) {
                    inventory.setItem(i, renderEvent.getItem());
                }
            }
        }
        player.openInventory(inventory);
        InventoryManager.register(player, this);
        Homestead.callEvent(new MenuOpenEvent(player, menuKey, inventory, false));
    }

    /**
     * Unregisters this menu as a Bukkit event listener.
     */
    public void destroy() {
        HandlerList.unregisterAll(this);
    }

    /**
     * Handles inventory click events, delegating registered button callbacks.
     *
     * @param event Event to handle.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (InventoryManager.getMenu(player) != this) return;
        if (!event.getInventory().equals(this.inventory)) return;

        if (!InventoryManager.recordAndCheckClick(player)) {
            event.setCancelled(true);
            return;
        }

        if (InventoryManager.isOnCooldown(player)) {
            event.setCancelled(true);
            return;
        }
        InventoryManager.updateCooldown(player);

        if (passthrough) return;

        event.setCancelled(true);
        if (event.getClick() == ClickType.MIDDLE) return;

        final int slot = event.getRawSlot();
        final ItemStack clickedItem = slot >= 0 && slot < inventory.getSize() ? inventory.getItem(slot) : null;
        final MenuClickEvent menuClickEvent = new MenuClickEvent(player, menuKey, slot, event.getClick(), clickedItem, callbacks.containsKey(slot));
        Homestead.callEvent(menuClickEvent);
        if (menuClickEvent.isCancelled()) return;

        final BiConsumer<Player, InventoryClickEvent> action = callbacks.get(slot);
        if (action != null) {
            plugin.runPlayerTask(player, () -> {
                if (Database.refusesChanges(player)) {
                    player.closeInventory();
                    return;
                }

                if (!requirement.getAsBoolean()) {
                    player.closeInventory();
                    return;
                }

                action.accept(player, event);
            });
        }
    }

    /**
     * Handles inventory close events, unregistering the player and destroying this menu.
     *
     * @param event Event to handle.
     */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onInventoryClose(InventoryCloseEvent event) {
        final Player player = (Player) event.getPlayer();
        if (InventoryManager.getMenu(player) == this) {
            Homestead.callEvent(new MenuCloseEvent(player, menuKey));
            InventoryManager.unregister(player);
            destroy();
        }
    }

    /**
     * Checks whether the given slot index is within the valid range for this inventory.
     *
     * @param slot Inventory slot index.
     * @return Whether the given slot index is within the valid range for this inventory.
     */
    protected boolean isValidSlot(int slot) {
        return slot >= 0 && slot < inventory.getSize();
    }

    /* Builder for menu instances. */
    public static class Builder<T extends Builder<T>> {
        protected final int size;
        protected final Map<Integer, ItemStack> items = new HashMap<>();
        protected final Map<Integer, BiConsumer<Player, InventoryClickEvent>> buttons = new HashMap<>();
        protected String title;
        protected boolean passthrough;
        protected ItemStack filler;
        protected BooleanSupplier requirement = () -> true;
        protected String menuKey;

        /* Creates a new builder for Builder. */
        protected Builder(String menuKey, int size) {
            this(menuKey, size, false);
        }

        /* Creates a new builder for Builder. */
        protected Builder(String menuKey, Placeholder placeholder, int size) {
            this(menuKey, placeholder, size, false);
        }

        /* Creates a new builder for Builder. */
        protected Builder(String menuKey, int size, boolean passthrough) {
            this(menuKey, null, size, passthrough);
        }

        /* Creates a new builder for Builder. */
        protected Builder(String menuKey, Placeholder placeholder, int size, boolean passthrough) {
            if (size % 9 != 0 || size < 9 || size > 54) {
                throw new IllegalArgumentException("Inventory size must be a multiple of 9 between 9 and 54.");
            }
            this.title = MenuTitles.getTitle(menuKey, placeholder);
            this.size = size;
            this.menuKey = menuKey;
            this.passthrough = passthrough;
        }

        /* Returns this builder. */
        @SuppressWarnings("unchecked")
        protected T self() {
            return (T) this;
        }

        /**
         * Set a condition that is checked when the menu opens and again on every click.
         *
         * @param requirement Condition to check.
         * @return This instance.
         */
        public T requires(BooleanSupplier requirement) {
            this.requirement = requirement;
            return self();
        }

        /**
         * Sets whether clicks in this menu pass through to the player's inventory.
         *
         * @param passthrough New pass-through state.
         * @return This instance.
         */
        public T passthrough(boolean passthrough) {
            this.passthrough = passthrough;
            return self();
        }

        /**
         * Places an item in the specified slot.
         *
         * @param slot Inventory slot index.
         * @param item Item to place.
         * @return This instance.
         */
        public T item(int slot, ItemStack item) {
            if (slot >= 0 && slot < size) {
                items.put(slot, item);
            }
            return self();
        }

        /**
         * Places a clickable button in the specified slot with an associated callback.
         *
         * @param slot Inventory slot index.
         * @param item Item to place.
         * @param callback Callback to invoke.
         * @return This instance.
         */
        public T button(int slot, ItemStack item, BiConsumer<Player, InventoryClickEvent> callback) {
            if (slot >= 0 && slot < size) {
                items.put(slot, item);
                if (callback != null) {
                    buttons.put(slot, callback);
                }
            }
            return self();
        }

        /**
         * Configures the menu to fill all empty slots with the given filler item on build.
         *
         * @param filler Filler item.
         * @return This instance.
         */
        public T fillEmptySlots(ItemStack filler) {
            this.filler = filler;
            return self();
        }

        /**
         * Configures the menu to fill all empty slots with the default empty slot item on build.
         *
         * @return This instance.
         */
        public T fillEmptySlots() {
            return fillEmptySlots(MenuButtons.getEmptySlot());
        }

        /**
         * Builds and returns a new {@link Menu} instance from this builder's configuration.
         *
         * @return New {@link Menu} instance from this builder's configuration.
         */
        public Menu build() {
            return new Menu(this);
        }
    }
}
