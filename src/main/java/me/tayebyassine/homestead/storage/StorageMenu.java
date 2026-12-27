package me.tayebyassine.homestead.storage;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.gui.InventoryManager;
import me.tayebyassine.homestead.gui.Menu;
import me.tayebyassine.homestead.utility.chat.ColorTranslator;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * A player-specific inventory menu backed by a {@link SharedStorage}.
 */
public final class StorageMenu implements Listener {

    private final Homestead plugin;
    private final Player player;
    private final long landId;
    private final String title;
    private final SharedStorage storage;
    private final Inventory inventory;
    private final Map<Integer, BiConsumer<Player, InventoryClickEvent>> callbacks;

    private Menu passthroughMenu;

    private volatile boolean valid;

    /**
     * Creates and open a new storage menu for the given player.
     *
     * @param player Target player.
     * @param landId ID of the land.
     * @param title Menu title.
     * @param size Inventory size.
     */
    public StorageMenu(Player player, long landId, String title, int size) {
        this.plugin = Homestead.getInstance();
        this.player = player;
        this.landId = landId;
        this.title = title;
        this.storage = StorageManager.getStorage(landId);
        this.inventory = Bukkit.createInventory(null, size, ColorTranslator.translate(title));
        this.callbacks = new HashMap<>();
        this.valid = true;

        refreshDisplay();
        StorageManager.registerMenu(landId, this);
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Returns the player viewing this menu.
     *
     * @return Player viewing this menu.
     */
    public Player getPlayer() {
        return player;
    }

    /**
     * Returns the unique land ID this menu is associated with.
     *
     * @return Unique land ID this menu is associated with.
     */
    public long getLandId() {
        return landId;
    }

    /**
     * Whether this menu is still open and valid for interaction.
     *
     * @return Whether this menu is still open and valid for interaction.
     */
    public boolean isValid() {
        return valid && player.isOnline() && player.getOpenInventory().getTopInventory().equals(inventory);
    }

    /**
     * Refresh the entire inventory display from the current storage state.
     */
    public void refreshDisplay() {
        final Map<Integer, ItemStack> items = storage.getAllItems();
        for (int i = 0; i < inventory.getSize(); i++) {
            final ItemStack item = items.get(i);
            inventory.setItem(i, item != null ? item.clone() : null);
        }
    }

    /**
     * Updates a single slot in the display.
     *
     * @param slot Inventory slot index.
     * @param item Changed item.
     */
    public void updateSlot(int slot, ItemStack item) {
        if (!valid) return;
        inventory.setItem(slot, item != null ? item.clone() : null);
    }

    /**
     * Shows what is in a slot of the storage.
     *
     * @param slot Inventory slot index.
     */
    void refreshSlot(int slot) {
        updateSlot(slot, storage.getItem(slot));
    }

    /**
     * Open the inventory for the player and register it with the inventory manager.
     */
    public void open() {
        player.openInventory(inventory);
        passthroughMenu = Menu.builder(title, inventory.getSize()).build();
        InventoryManager.register(player, passthroughMenu);
    }

    /**
     * Force-close this menu, unregister all listeners, and close the inventory if it is still open.
     */
    public void forceClose() {
        if (!valid) return;
        valid = false;
        StorageManager.unregisterMenu(landId, this);
        HandlerList.unregisterAll(this);
        unregisterPassthrough();

        if (player.getOpenInventory().getTopInventory().equals(inventory)) {
            plugin.runPlayerTask(player, player::closeInventory);
        }
    }

    /**
     * Adds a static item with an optional click callback to the inventory.
     *
     * @param slot Inventory slot index.
     * @param itemStack Item stack to use.
     * @param callback Callback to invoke.
     */
    public void addItem(int slot, ItemStack itemStack, BiConsumer<Player, InventoryClickEvent> callback) {
        if (slot < 0 || slot >= inventory.getSize()) return;
        inventory.setItem(slot, itemStack);
        if (callback != null) callbacks.put(slot, callback);
    }

    /* Handles the inventory click event. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        if (!event.getWhoClicked().equals(player)) return;
        if (!event.getInventory().equals(inventory)) return;

        // A double click would take items out of the window that the storage still has.
        if (event.getClick() == ClickType.MIDDLE || event.getAction() == InventoryAction.COLLECT_TO_CURSOR || !valid) {
            event.setCancelled(true);
            return;
        }

        final int slot = event.getRawSlot();

        if (slot >= 0 && callbacks.containsKey(slot)) {
            event.setCancelled(true);
            plugin.runPlayerTask(player, () -> callbacks.get(slot).accept(player, event));
            return;
        }

        if (slot >= storage.getSize()) {
            if (event.getClick() == ClickType.SHIFT_LEFT || event.getClick() == ClickType.SHIFT_RIGHT) {
                event.setCancelled(true);
                handleShiftClickFromInventory(event);
                plugin.runPlayerTask(player, player::updateInventory);
            }
            return;
        }

        event.setCancelled(true);
        if (slot < 0) return;

        handleStorageClick(event, slot);
        plugin.runPlayerTask(player, player::updateInventory);
    }

    /* Handles the inventory drag event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player p) || !p.equals(player)) return;
        if (!event.getInventory().equals(inventory)) return;

        final Map<Integer, ItemStack> shown = new HashMap<>(event.getNewItems());
        shown.keySet().removeIf(slot -> slot < 0 || slot >= inventory.getSize());

        if (shown.isEmpty()) return;

        if (!valid || shown.keySet().stream().anyMatch(callbacks::containsKey)) {
            event.setCancelled(true);
            return;
        }

        // The server takes what it shows in the window from the cursor. The player keeps what the storage did not take.
        int refused = 0;

        for (Map.Entry<Integer, ItemStack> entry : shown.entrySet()) {
            final int slot = entry.getKey();
            final ItemStack before = inventory.getItem(slot);
            final int amount = entry.getValue().getAmount() - (before == null ? 0 : before.getAmount());

            refused += amount - storage.put(slot, entry.getValue(), amount);
            StorageManager.updateSlot(landId, slot);
        }

        if (refused > 0) {
            final ItemStack cursor = event.getOldCursor().clone();
            cursor.setAmount(refused + (event.getCursor() == null ? 0 : event.getCursor().getAmount()));
            event.setCursor(cursor);
        }

        StorageManager.saveStorage(landId);
        plugin.runPlayerTask(player, () -> {
            refreshDisplay();
            player.updateInventory();
        });
    }

    /* Handles the inventory close event. */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player)) return;
        if (!event.getPlayer().equals(player)) return;
        if (!event.getInventory().equals(inventory)) return;
        cleanup();
    }

    /* Handles the player quit event. */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onPlayerQuit(PlayerQuitEvent event) {
        if (!event.getPlayer().equals(player)) return;
        cleanup();
    }

    /**
     * Process a click inside the storage land of the inventory.
     *
     * @param event Event to handle.
     * @param slot Inventory slot index.
     */
    private void handleStorageClick(InventoryClickEvent event, int slot) {
        final ClickType clickType = event.getClick();
        final ItemStack cursor = event.getCursor();

        final boolean empty = cursor == null || cursor.getType().isAir();

        switch (clickType) {

            case LEFT -> {
                if (empty) {
                    player.setItemOnCursor(storage.take(slot, Integer.MAX_VALUE));
                    break;
                }

                final ItemStack stored = storage.getItem(slot);

                if (stored == null || stored.isSimilar(cursor)) {
                    takeFromCursor(cursor, storage.put(slot, cursor, cursor.getAmount()));
                } else if (storage.swap(slot, stored, cursor)) {
                    player.setItemOnCursor(stored);
                }
            }

            case RIGHT -> {
                if (empty) {
                    player.setItemOnCursor(storage.takeHalf(slot));
                } else {
                    takeFromCursor(cursor, storage.put(slot, cursor, 1));
                }
            }

            case SHIFT_LEFT, SHIFT_RIGHT -> {
                final ItemStack item = storage.take(slot, Integer.MAX_VALUE);
                if (item != null) {
                    for (ItemStack leftover : player.getInventory().addItem(item).values()) {
                        final int back = storage.put(slot, leftover, leftover.getAmount());

                        // Another player put something there meanwhile.
                        if (back < leftover.getAmount()) {
                            leftover.setAmount(leftover.getAmount() - back);
                            player.getWorld().dropItemNaturally(player.getLocation(), leftover);
                        }
                    }
                }
            }

            case DROP, CONTROL_DROP -> {
                final ItemStack item = storage.take(slot, clickType == ClickType.DROP ? 1 : Integer.MAX_VALUE);
                if (item != null) {
                    player.getWorld().dropItemNaturally(player.getLocation(), item);
                }
            }

            case NUMBER_KEY -> {
                final int hotbarSlot = event.getHotbarButton();
                if (hotbarSlot >= 0 && hotbarSlot < 9) {
                    final ItemStack stored = storage.getItem(slot);
                    if (storage.swap(slot, stored, player.getInventory().getItem(hotbarSlot))) {
                        player.getInventory().setItem(hotbarSlot, stored);
                    }
                }
            }

            case SWAP_OFFHAND -> {
                final ItemStack stored = storage.getItem(slot);
                if (storage.swap(slot, stored, player.getInventory().getItemInOffHand())) {
                    player.getInventory().setItemInOffHand(stored);
                }
            }

            default -> {
            }
        }

        refreshSlot(slot);
        StorageManager.updateSlot(landId, slot);
        StorageManager.saveStorage(landId);
    }

    /**
     * What the storage took is no longer on the cursor.
     *
     * @param cursor Item stack on the cursor.
     * @param amount Amount that was taken.
     */
    private void takeFromCursor(ItemStack cursor, int amount) {
        if (amount <= 0) return;

        final ItemStack rest = cursor.clone();
        rest.setAmount(cursor.getAmount() - amount);
        player.setItemOnCursor(rest.getAmount() > 0 ? rest : null);
    }

    /**
     * Handles a shift-click from the player's inventory into the storage.
     *
     * @param event Event to handle.
     */
    private void handleShiftClickFromInventory(InventoryClickEvent event) {
        final ItemStack item = event.getCurrentItem();
        if (item == null || item.getType().isAir()) return;

        final ItemStack remaining = item.clone();

        for (boolean similar : new boolean[]{true, false}) {
            for (int i = 0; i < storage.getSize() && remaining.getAmount() > 0; i++) {
                if (callbacks.containsKey(i)) continue;
                if (similar && !remaining.isSimilar(storage.getItem(i))) continue;

                final int added = storage.put(i, remaining, remaining.getAmount());
                if (added == 0) continue;

                remaining.setAmount(remaining.getAmount() - added);
                refreshSlot(i);
                StorageManager.updateSlot(landId, i);
            }
        }

        player.getInventory().setItem(event.getSlot(), remaining.getAmount() > 0 ? remaining : null);
        StorageManager.saveStorage(landId);
    }

    /**
     * Unregisters the passthrough menu from the inventory manager and destroy it.
     */
    private void unregisterPassthrough() {
        InventoryManager.unregister(player);
        if (passthroughMenu != null) {
            passthroughMenu.destroy();
            passthroughMenu = null;
        }
    }

    /**
     * Saves storage, unregister from the manager, and unregister all event listeners.
     */
    private void cleanup() {
        if (!valid) return;
        valid = false;
        StorageManager.saveStorage(landId);
        StorageManager.unregisterMenu(landId, this);
        HandlerList.unregisterAll(this);
        unregisterPassthrough();
    }
}
