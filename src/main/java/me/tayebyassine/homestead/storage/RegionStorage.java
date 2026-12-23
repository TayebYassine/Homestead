package me.tayebyassine.homestead.storage;

import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.gui.helpers.MenuTitles;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.entity.Player;

/**
 * High-level, region-aware facade for the storage system.
 */
public final class RegionStorage {

    private RegionStorage() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Checks whether the given region has a storage.
     *
     * @param region the region
     * @return the result
     */
    public static boolean hasStorage(Region region) {
        return StorageManager.hasStorage(region.getUniqueId());
    }

    /**
     * Returns the storage for the given region, loading it from disk if necessary.
     *
     * @param region the region
     * @return the storage
     */
    public static SharedStorage getStorage(Region region) {
        return StorageManager.getStorage(region.getUniqueId());
    }

    /**
     * Returns the current storage size (slot count) for the given region.
     *
     * @param region the region
     * @return the storage size
     */
    public static int getStorageSize(Region region) {
        SharedStorage storage = StorageManager.getExistingStorage(region.getUniqueId());
        return storage != null ? storage.getSize() : 0;
    }

    /**
     * Creates a new storage for the given region.
     *
     * @param region the region
     * @param size the size
     * @return the result
     */
    public static SharedStorage createStorage(Region region, int size) {
        return StorageManager.createStorage(region.getUniqueId(), size);
    }

    /**
     * Deletes the storage for the given region.
     *
     * @param region the region
     */
    public static void deleteStorage(Region region) {
        StorageManager.deleteStorage(region.getUniqueId());
    }

    /**
     * Upgrade the storage for the given region to a larger size.
     *
     * @param region the region
     * @param newSize the new size
     * @return the result
     */
    public static boolean upgradeStorage(Region region, int newSize) {
        long regionId = region.getUniqueId();
        SharedStorage existing = StorageManager.getExistingStorage(regionId);

        if (existing == null) {
            StorageManager.createStorage(regionId, newSize);
            return true;
        }
        if (newSize <= existing.getSize()) return false;

        SharedStorage newStorage = new SharedStorage(regionId, newSize);
        existing.close().forEach(newStorage::setItem);

        StorageManager.replaceStorage(regionId, newStorage);
        return true;
    }

    /**
     * Checks whether the given player can access the region's storage.
     *
     * @param region the region
     * @param player the player
     * @return the result
     */
    public static boolean canAccess(Region region, Player player) {
        if (PlayerUtility.isOperator(player)) return true;

        if (region.isOwner(player)) return true;

        return MemberManager.isMemberOfRegion(region, player);
    }

    /**
     * Open the region's storage for the given player.
     *
     * @param region the region
     * @param player the player
     */
    public static void openStorage(Region region, Player player) {
        if (!canAccess(region, player)) {
            return;
        }

        SharedStorage storage = getStorage(region);

        // It was deleted meanwhile, and its storage stays deleted.
        if (RegionManager.findRegion(region.getUniqueId()) != region) {
            deleteStorage(region);
            return;
        }

        if (StorageManager.isUnreadable(region.getUniqueId())) {
            Messages.send(player, "commands.storage.3");
        }

        String title = MenuTitles.getTitle("region_storage").replace("{region}", region.getName());

        StorageMenu menu = new StorageMenu(player, region.getUniqueId(), title, storage.getSize());

        menu.addItem(storage.getSize() - 9, MenuButtons.getBackButton(), (_player, click) -> {
            if (click.isLeftClick()) {
                _player.closeInventory();
            }
        });

        menu.open();
    }
}
