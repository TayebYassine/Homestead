package me.tayebyassine.homestead.storage;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.gui.InventoryManager;
import me.tayebyassine.homestead.gui.Menu;
import me.tayebyassine.homestead.util.minecraft.chat.ColorTranslator;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * A player-specific inventory menu backed by a {@link SharedStorage}.
 *
 * <p>Handles all click/drag interactions, synchronizes changes back to the
 * storage, and keeps the view updated when other players modify the same
 * storage through {@link StorageManager}.
 * </p>
 */
public final class StorageMenu implements Listener {

    private final Homestead plugin;
    private final Player player;
    private final long regionId;
    private final String title;
    private final SharedStorage storage;
    private final Inventory inventory;
    private final Map<Integer, BiConsumer<Player, InventoryClickEvent>> callbacks;

    private Menu passthroughMenu;

    private volatile boolean valid;

    /**
     * Create and open a new storage menu for the given player.
     *
     * @param player   the player viewing the storage
     * @param regionId the unique region ID
     * @param title    the inventory title shown to the player
     * @param size     the inventory size (must be a valid Bukkit size)
     */
    public StorageMenu(Player player, long regionId, String title, int size) {
        this.plugin = Homestead.getInstance();
        this.player = player;
        this.regionId = regionId;
        this.title = title;
        this.storage = StorageManager.getStorage(regionId);
        this.inventory = Bukkit.createInventory(null, size, ColorTranslator.translate(title));
        this.callbacks = new HashMap<>();
        this.valid = true;

        refreshDisplay();
        StorageManager.registerMenu(regionId, this);
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Get the player viewing this menu.
     *
     * @return the player
     */
    public Player getPlayer() {
        return player;
    }

    /**
     * Get the unique region ID this menu is associated with.
     *
     * @return the region ID
     */
    public long getRegionId() {
        return regionId;
    }

    /**
     * Whether this menu is still open and valid for interaction.
     *
     * @return {@code true} if the menu is open and the player is online
     */
    public boolean isValid() {
        return valid && player.isOnline() && player.getOpenInventory().getTopInventory().equals(inventory);
    }

    /**
     * Refresh the entire inventory display from the current storage state.
     */
    public void refreshDisplay() {
        Map<Integer, ItemStack> items = storage.getAllItems();
        for (int i = 0; i < inventory.getSize(); i++) {
            ItemStack item = items.get(i);
            inventory.setItem(i, item != null ? item.clone() : null);
        }
    }

    /**
     * Update a single slot in the display.
     *
     * @param slot the slot index
     * @param item the item to show, or {@code null} to clear
     */
    public void updateSlot(int slot, ItemStack item) {
        if (!valid) return;
        inventory.setItem(slot, item != null ? item.clone() : null);
    }

    /**
     * Show what is in a slot of the storage.
     *
     * @param slot the slot index
     */
    void refreshSlot(int slot) {
        updateSlot(slot, storage.getItem(slot));
    }

    /**
     * Open the inventory for the player and register it with the inventory
     * manager.
     */
    public void open() {
        player.openInventory(inventory);
        passthroughMenu = Menu.builder(title, inventory.getSize()).build();
        InventoryManager.register(player, passthroughMenu);
    }

    /**
     * Force-close this menu, unregister all listeners, and close the
     * inventory if it is still open.
     */
    public void forceClose() {
        if (!valid) return;
        valid = false;
        StorageManager.unregisterMenu(regionId, this);
        HandlerList.unregisterAll(this);
        unregisterPassthrough();

        if (player.getOpenInventory().getTopInventory().equals(inventory)) {
            plugin.runPlayerTask(player, player::closeInventory);
        }
    }

    /**
     * Add a static item with an optional click callback to the inventory.
     *
     * @param slot      the slot index
     * @param itemStack the item to display
     * @param callback  the click callback, or {@code null} for no action
     */
    public void addItem(int slot, ItemStack itemStack, BiConsumer<Player, InventoryClickEvent> callback) {
        if (slot < 0 || slot >= inventory.getSize()) return;
        inventory.setItem(slot, itemStack);
        if (callback != null) callbacks.put(slot, callback);
    }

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

        int slot = event.getRawSlot();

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

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player p) || !p.equals(player)) return;
        if (!event.getInventory().equals(inventory)) return;

        Map<Integer, ItemStack> shown = new HashMap<>(event.getNewItems());
        shown.keySet().removeIf(slot -> slot < 0 || slot >= inventory.getSize());

        if (shown.isEmpty()) return;

        if (!valid || shown.keySet().stream().anyMatch(callbacks::containsKey)) {
            event.setCancelled(true);
            return;
        }

        // The server takes what it shows in the window from the cursor. The player keeps what the storage did not take.
        int refused = 0;

        for (Map.Entry<Integer, ItemStack> entry : shown.entrySet()) {
            int slot = entry.getKey();
            ItemStack before = inventory.getItem(slot);
            int amount = entry.getValue().getAmount() - (before == null ? 0 : before.getAmount());

            refused += amount - storage.put(slot, entry.getValue(), amount);
            StorageManager.updateSlot(regionId, slot);
        }

        if (refused > 0) {
            ItemStack cursor = event.getOldCursor().clone();
            cursor.setAmount(refused + (event.getCursor() == null ? 0 : event.getCursor().getAmount()));
            event.setCursor(cursor);
        }

        StorageManager.saveStorage(regionId);
        plugin.runPlayerTask(player, () -> {
            refreshDisplay();
            player.updateInventory();
        });
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player)) return;
        if (!event.getPlayer().equals(player)) return;
        if (!event.getInventory().equals(inventory)) return;
        cleanup();
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onPlayerQuit(PlayerQuitEvent event) {
        if (!event.getPlayer().equals(player)) return;
        cleanup();
    }

    /**
     * Process a click inside the storage region of the inventory.
     *
     * @param event the original click event
     * @param slot  the raw slot clicked
     */
    private void handleStorageClick(InventoryClickEvent event, int slot) {
        ClickType clickType = event.getClick();
        ItemStack cursor = event.getCursor();

        boolean empty = cursor == null || cursor.getType().isAir();

        switch (clickType) {

            case LEFT -> {
                if (empty) {
                    player.setItemOnCursor(storage.take(slot, Integer.MAX_VALUE));
                    break;
                }

                ItemStack stored = storage.getItem(slot);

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
                ItemStack item = storage.take(slot, Integer.MAX_VALUE);
                if (item != null) {
                    for (ItemStack leftover : player.getInventory().addItem(item).values()) {
                        int back = storage.put(slot, leftover, leftover.getAmount());

                        // Another player put something there meanwhile.
                        if (back < leftover.getAmount()) {
                            leftover.setAmount(leftover.getAmount() - back);
                            player.getWorld().dropItemNaturally(player.getLocation(), leftover);
                        }
                    }
                }
            }

            case DROP, CONTROL_DROP -> {
                ItemStack item = storage.take(slot, clickType == ClickType.DROP ? 1 : Integer.MAX_VALUE);
                if (item != null) {
                    player.getWorld().dropItemNaturally(player.getLocation(), item);
                }
            }

            case NUMBER_KEY -> {
                int hotbarSlot = event.getHotbarButton();
                if (hotbarSlot >= 0 && hotbarSlot < 9) {
                    ItemStack stored = storage.getItem(slot);
                    if (storage.swap(slot, stored, player.getInventory().getItem(hotbarSlot))) {
                        player.getInventory().setItem(hotbarSlot, stored);
                    }
                }
            }

            case SWAP_OFFHAND -> {
                ItemStack stored = storage.getItem(slot);
                if (storage.swap(slot, stored, player.getInventory().getItemInOffHand())) {
                    player.getInventory().setItemInOffHand(stored);
                }
            }

            default -> {
            }
        }

        refreshSlot(slot);
        StorageManager.updateSlot(regionId, slot);
        StorageManager.saveStorage(regionId);
    }

    /** What the storage took is no longer on the cursor. */
    private void takeFromCursor(ItemStack cursor, int amount) {
        if (amount <= 0) return;

        ItemStack rest = cursor.clone();
        rest.setAmount(cursor.getAmount() - amount);
        player.setItemOnCursor(rest.getAmount() > 0 ? rest : null);
    }

    /**
     * Handle a shift-click from the player's inventory into the storage.
     * Attempts to merge with existing stacks first, then fills empty slots.
     *
     * @param event the original click event
     */
    private void handleShiftClickFromInventory(InventoryClickEvent event) {
        ItemStack item = event.getCurrentItem();
        if (item == null || item.getType().isAir()) return;

        ItemStack remaining = item.clone();

        for (boolean similar : new boolean[]{true, false}) {
            for (int i = 0; i < storage.getSize() && remaining.getAmount() > 0; i++) {
                if (callbacks.containsKey(i)) continue;
                if (similar && !remaining.isSimilar(storage.getItem(i))) continue;

                int added = storage.put(i, remaining, remaining.getAmount());
                if (added == 0) continue;

                remaining.setAmount(remaining.getAmount() - added);
                refreshSlot(i);
                StorageManager.updateSlot(regionId, i);
            }
        }

        player.getInventory().setItem(event.getSlot(), remaining.getAmount() > 0 ? remaining : null);
        StorageManager.saveStorage(regionId);
    }

    /**
     * Unregister the passthrough menu from the inventory manager and
     * destroy it.
     */
    private void unregisterPassthrough() {
        InventoryManager.unregister(player);
        if (passthroughMenu != null) {
            passthroughMenu.destroy();
            passthroughMenu = null;
        }
    }

    /**
     * Save storage, unregister from the manager, and unregister all event
     * listeners. Called on close or disconnect.
     */
    private void cleanup() {
        if (!valid) return;
        valid = false;
        StorageManager.saveStorage(regionId);
        StorageManager.unregisterMenu(regionId, this);
        HandlerList.unregisterAll(this);
        unregisterPassthrough();
    }
}
