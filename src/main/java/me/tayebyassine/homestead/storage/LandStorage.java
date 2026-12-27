package me.tayebyassine.homestead.storage;

import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.gui.helpers.MenuTitles;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.entity.Player;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * High-level, land-aware facade for the storage system.
 */
public final class LandStorage {

    private LandStorage() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Checks whether the given land has a storage.
     *
     * @param land Target land.
     * @return Whether the given land has a storage.
     */
    public static boolean hasStorage(Land land) {
        return StorageManager.hasStorage(land.getUniqueId());
    }

    /**
     * Returns the storage for the given land, loading it from disk if necessary.
     *
     * @param land Target land.
     * @return Storage for the given land, loading it from disk if necessary.
     */
    public static SharedStorage getStorage(Land land) {
        return StorageManager.getStorage(land.getUniqueId());
    }

    /**
     * Returns the current storage size (slot count) for the given land.
     *
     * @param land Target land.
     * @return Current storage size (slot count) for the given land.
     */
    public static int getStorageSize(Land land) {
        final SharedStorage storage = StorageManager.getExistingStorage(land.getUniqueId());
        return storage != null ? storage.getSize() : 0;
    }

    /**
     * Creates a new storage for the given land.
     *
     * @param land Target land.
     * @param size Storage size.
     * @return New storage for the given land.
     */
    public static SharedStorage createStorage(Land land, int size) {
        return StorageManager.createStorage(land.getUniqueId(), size);
    }

    /**
     * Deletes the storage for the given land.
     *
     * @param land Land to remove.
     */
    public static void deleteStorage(Land land) {
        StorageManager.deleteStorage(land.getUniqueId());
    }

    /**
     * Upgrade the storage for the given land to a larger size.
     *
     * @param land Target land.
     * @param newSize New size.
     * @return Whether the storage was upgraded.
     */
    public static boolean upgradeStorage(Land land, int newSize) {
        final long landId = land.getUniqueId();
        final SharedStorage existing = StorageManager.getExistingStorage(landId);

        if (existing == null) {
            StorageManager.createStorage(landId, newSize);
            return true;
        }
        if (newSize <= existing.getSize()) return false;

        final SharedStorage newStorage = new SharedStorage(landId, newSize);
        existing.close().forEach(newStorage::setItem);

        StorageManager.replaceStorage(landId, newStorage);
        return true;
    }

    /**
     * Checks whether the given player can access the land's storage.
     *
     * @param land Target land.
     * @param player Player to check.
     * @return Whether the given player can access the land's storage.
     */
    public static boolean canAccess(Land land, Player player) {
        if (PlayerPermissions.isOperator(player)) return true;

        if (land.isOwner(player)) return true;

        return MemberManager.isMemberOfLand(land, player);
    }

    /**
     * Open the land's storage for the given player.
     *
     * @param land Target land.
     * @param player Target player.
     */
    public static void openStorage(Land land, Player player) {
        if (!canAccess(land, player)) {
            return;
        }

        final SharedStorage storage = getStorage(land);

        // It was deleted meanwhile, and its storage stays deleted.
        if (LandManager.findLand(land.getUniqueId()) != land) {
            deleteStorage(land);
            return;
        }

        if (StorageManager.isUnreadable(land.getUniqueId())) {
            Messages.send(player, "commands.storage.storage_read_error");
        }

        final String title = MenuTitles.getTitle("land_storage").replace("{land}", land.getName());

        final StorageMenu menu = new StorageMenu(player, land.getUniqueId(), title, storage.getSize());

        menu.addItem(storage.getSize() - 9, MenuButtons.getBackButton(), (_player, click) -> {
            if (click.isLeftClick()) {
                _player.closeInventory();
            }
        });

        menu.open();
    }
}
