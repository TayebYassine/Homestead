package me.tayebyassine.homestead.storage;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.logs.Logger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages land storages: caching, persistence, and keeping open menus in sync.
 */
public final class StorageManager {

    private static final Homestead INSTANCE = Homestead.getInstance();

    private static final Map<Long, SharedStorage> STORAGES = new ConcurrentHashMap<>();
    private static final Map<Long, Set<StorageMenu>> ACTIVE_MENUS = new ConcurrentHashMap<>();
    // For the storages and the configuration. The file is written without it.
    private static final Object SAVE_LOCK = new Object();
    private static final Object FILE_LOCK = new Object();
    private static File storageFile;
    private static FileConfiguration storageConfig;

    private StorageManager() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Initialize the storage manager with the plugin instance and load the persisted storage file.
     */
    public static void init() {
        loadStorageFile();
    }

    /**
     * Loads or create the {@code storages.yml} file and parse its contents into a
     * {@link FileConfiguration}.
     */
    private static void loadStorageFile() {
        storageFile = new File(INSTANCE.getDataFolder(), "storages.yml");
        if (!storageFile.exists()) {
            try {
                storageFile.createNewFile();
            } catch (IOException e) {
                Logger.error("Failed to create a new storage");
                Logger.error(e);
            }
        }

        YamlConfiguration config = new YamlConfiguration();

        try {
            config.load(storageFile);
        } catch (IOException | InvalidConfigurationException e) {
            final File aside = new File(storageFile.getPath() + ".unreadable-" + System.currentTimeMillis());
            Logger.error("storages.yml could not be read! The storages start empty, the file is kept as " + aside.getName() + ".");
            Logger.error(e);

            if (!storageFile.renameTo(aside)) {
                Logger.error("The file could not be renamed: no storage is opened or saved.");
                config = null;
            }
        }

        synchronized (SAVE_LOCK) {
            storageConfig = config;
        }
    }

    /**
     * Returns the storage for the given land, creating it from the persisted file if it is not yet
     * cached.
     *
     * @param landId ID of the land.
     * @return Storage for the given land, creating it from the persisted file if it is not yet cached.
     */
    public static SharedStorage getStorage(long landId) {
        synchronized (SAVE_LOCK) {
            SharedStorage storage = STORAGES.get(landId);

            if (storage != null) return storage;

            if (storageConfig == null) {
                storage = SharedStorage.createEmpty(landId);
                storage.close();
                return storage;
            }

            final String data = storageConfig.getString("storages." + landId);

            storage = data == null || data.isEmpty()
                    ? SharedStorage.createEmpty(landId)
                    : SharedStorage.deserialize(landId, data);

            if (!storage.isComplete()) {
                final String aside = "unreadable." + landId + "." + System.currentTimeMillis();
                Logger.error("The storage of the land " + landId + " could not be read completely. It is kept in storages.yml as " + aside + ".");
                storageConfig.set(aside, data);
            }

            STORAGES.put(landId, storage);
            return storage;
        }
    }

    /**
     * Check whether a part of the land's storage could not be read and was kept aside.
     *
     * @param landId ID of the land.
     * @return {@code true} if something is missing in the storage.
     */
    public static boolean isUnreadable(long landId) {
        synchronized (SAVE_LOCK) {
            return storageConfig == null || storageConfig.contains("unreadable." + landId);
        }
    }

    /**
     * Returns the cached storage for the given land without loading from disk.
     *
     * @param landId ID of the land.
     * @return Cached storage for the given land without loading from disk.
     */
    public static SharedStorage getExistingStorage(long landId) {
        return STORAGES.get(landId);
    }

    /**
     * Checks whether a storage exists for the given land, either in the in-memory cache or on disk.
     *
     * @param landId ID of the land.
     * @return Whether a storage exists for the given land, either in the in-memory cache or on disk.
     */
    public static boolean hasStorage(long landId) {
        synchronized (SAVE_LOCK) {
            return STORAGES.containsKey(landId) || (storageConfig != null && storageConfig.contains("storages." + landId));
        }
    }

    /**
     * Creates a new empty storage for the given land and persists it, unless there is one.
     *
     * @param landId ID of the land.
     * @param size Storage size.
     * @return New empty storage for the given land and persists it, unless there is one.
     */
    public static SharedStorage createStorage(long landId, int size) {
        final SharedStorage storage;

        synchronized (SAVE_LOCK) {
            if (storageConfig == null || hasStorage(landId)) return getStorage(landId);

            storage = new SharedStorage(landId, size);
            STORAGES.put(landId, storage);
        }

        saveStorage(landId);
        return storage;
    }

    /**
     * Replace the storage for the given land with a new instance and close all open menus.
     *
     * @param landId ID of the land.
     * @param newStorage New storage.
     */
    public static void replaceStorage(long landId, SharedStorage newStorage) {
        synchronized (SAVE_LOCK) {
            final SharedStorage old = STORAGES.put(landId, newStorage);
            if (old != null) old.close();
        }
        saveStorage(landId);
        closeAllMenus(landId);
    }

    /**
     * Deletes the storage for the given land from both the cache and the persisted file, and close all
     * open menus.
     *
     * @param landId ID of the land.
     */
    public static void deleteStorage(long landId) {
        if (storageConfig == null) {
            return;
        }

        synchronized (SAVE_LOCK) {
            final SharedStorage storage = STORAGES.remove(landId);
            if (storage != null) storage.close();
            if (storageConfig == null) return;

            storageConfig.set("storages." + landId, null);
        }
        writeSoon();
        closeAllMenus(landId);
    }

    /**
     * Delete the storage for the given land if nothing is in it.
     *
     * @param landId ID of the land.
     * @return {@code false} if it contains something, and was not deleted.
     */
    public static boolean deleteStorageIfEmpty(long landId) {
        synchronized (SAVE_LOCK) {
            if (hasStorage(landId) && !getStorage(landId).closeIfEmpty()) return false;
        }

        deleteStorage(landId);
        return true;
    }

    /**
     * Persist the storage for the given land to disk asynchronously.
     *
     * @param landId ID of the land.
     */
    public static void saveStorage(long landId) {
        if (storageConfig == null) {
            return;
        }

        synchronized (SAVE_LOCK) {
            final SharedStorage storage = STORAGES.get(landId);
            if (storage == null) {
                return;
            }
            serialize(landId, storage);
        }
        writeSoon();
    }

    /* Stores one storage in the config. */
    private static void serialize(long landId, SharedStorage storage) {
        try {
            storageConfig.set("storages." + landId, storage.serialize());
        } catch (RuntimeException | LinkageError e) {
            Logger.error("The storage of the land " + landId + " could not be saved.");
            Logger.error(e);
        }
    }

    /* Saves the storage file soon. */
    private static void writeSoon() {
        if (INSTANCE.isEnabled()) {
            INSTANCE.runAsyncTask(StorageManager::saveConfig);
        } else {
            saveConfig();
        }
    }

    /**
     * Persist all cached storages to disk synchronously.
     */
    public static void saveAll() {
        if (storageConfig == null) {
            return;
        }

        synchronized (SAVE_LOCK) {
            for (Map.Entry<Long, SharedStorage> entry : STORAGES.entrySet()) {
                serialize(entry.getKey(), entry.getValue());
            }
        }
        saveConfig();
    }

    /**
     * Brings what was written to the disk, and not only into the system's memory.
     *
     * @param file File descriptor to sync.
     * @throws IOException If the operation fails.
     */
    static void sync(FileDescriptor file) throws IOException {
        file.sync();
    }

    /**
     * Write the in-memory {@link FileConfiguration} to the {@code storages.yml} file. It is written to a new
     * file first, so that a write that stops halfway leaves the old one as it was.
     */
    private static void saveConfig() {
        if (storageConfig == null) {
            return;
        }

        synchronized (FILE_LOCK) {
            final YamlConfiguration snapshot = new YamlConfiguration();

            synchronized (SAVE_LOCK) {
                if (storageConfig == null) return;

                storageConfig.getValues(true).forEach((path, value) -> {
                    if (!(value instanceof ConfigurationSection)) snapshot.set(path, value);
                });
            }

            final File newFile = new File(storageFile.getPath() + ".new");

            try {
                try (FileOutputStream output = new FileOutputStream(newFile)) {
                    output.write(snapshot.saveToString().getBytes(StandardCharsets.UTF_8));
                    sync(output.getFD());
                }

                try {
                    Files.move(newFile.toPath(), storageFile.toPath(), StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(newFile.toPath(), storageFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException e) {
                Logger.error(e);
            }
        }
    }

    /**
     * Registers an open {@link StorageMenu} so it receives updates when the underlying storage changes.
     *
     * @param landId ID of the land.
     * @param menu Menu to register.
     */
    public static void registerMenu(long landId, StorageMenu menu) {
        ACTIVE_MENUS.computeIfAbsent(landId, k -> ConcurrentHashMap.newKeySet()).add(menu);
    }

    /**
     * Unregisters a {@link StorageMenu} so it no longer receives updates.
     *
     * @param landId ID of the land.
     * @param menu Menu to unregister.
     */
    public static void unregisterMenu(long landId, StorageMenu menu) {
        final Set<StorageMenu> menus = ACTIVE_MENUS.get(landId);
        if (menus != null) {
            menus.remove(menu);
            if (menus.isEmpty()) ACTIVE_MENUS.remove(landId);
        }
    }

    /**
     * Refresh the full display of all open menus for the given land.
     *
     * @param landId ID of the land.
     */
    public static void updateAllMenus(long landId) {
        final Set<StorageMenu> menus = ACTIVE_MENUS.get(landId);
        if (menus == null || menus.isEmpty()) return;
        final List<StorageMenu> snapshot = new ArrayList<>(menus);
        for (StorageMenu menu : snapshot) {
            INSTANCE.runPlayerTask(menu.getPlayer(), () -> {
                if (menu.isValid()) menu.refreshDisplay();
            });
        }
    }

    /**
     * Updates a single slot across all open menus for the given land.
     *
     * @param landId ID of the land.
     * @param slot Inventory slot index.
     */
    public static void updateSlot(long landId, int slot) {
        final Set<StorageMenu> menus = ACTIVE_MENUS.get(landId);
        if (menus == null || menus.isEmpty()) return;
        final List<StorageMenu> snapshot = new ArrayList<>(menus);
        for (StorageMenu menu : snapshot) {
            INSTANCE.runPlayerTask(menu.getPlayer(), () -> {
                if (menu.isValid()) menu.refreshSlot(slot);
            });
        }
    }

    /**
     * Force-close all open menus for the given land.
     *
     * @param landId ID of the land.
     */
    public static void closeAllMenus(long landId) {
        final Set<StorageMenu> menus = ACTIVE_MENUS.remove(landId);
        if (menus != null) {
            for (StorageMenu menu : new ArrayList<>(menus)) {
                menu.forceClose();
            }
        }
    }

    /**
     * Force-close all menus owned by the given player.
     *
     * @param player Target player.
     */
    public static void closePlayerMenus(Player player) {
        for (Iterator<Map.Entry<Long, Set<StorageMenu>>> it = ACTIVE_MENUS.entrySet().iterator(); it.hasNext(); ) {
            final Map.Entry<Long, Set<StorageMenu>> entry = it.next();
            final Set<StorageMenu> menus = entry.getValue();
            for (Iterator<StorageMenu> menuIt = menus.iterator(); menuIt.hasNext(); ) {
                final StorageMenu menu = menuIt.next();
                if (menu.getPlayer().equals(player)) {
                    menu.forceClose();
                    menuIt.remove();
                }
            }
            if (menus.isEmpty()) it.remove();
        }
    }
}
