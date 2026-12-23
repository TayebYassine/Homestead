package me.tayebyassine.homestead.sessions;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.RegionsFile;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages the "target region" session for each player. The target region is the region that subsequent
 * actions (claim, unclaim, set spawn, etc.) will operate on.
 */
public final class TargetRegionSession {

    public static final Map<UUID, Long> SESSIONS = new ConcurrentHashMap<>();
    private static final Random random = new Random();
    private static final NamespacedKey PDC_KEY = new NamespacedKey(Homestead.getInstance(), "target-region");

    private TargetRegionSession() {
        throw new AssertionError("Uninstantiable class");
    }


    /**
     * Creates a new session for the given player targeting a specific region.
     *
     * @param player the player
     * @param region the region
     */
    public static void newSession(Player player, Region region) {
        putSession(player, region.getUniqueId());
    }

    /**
     * Creates a new session for the given player, automatically selecting the first region they own.
     *
     * @param player the player
     */
    public static void newSession(Player player) {
        List<Region> regions = RegionManager.getRegionsOwnedByPlayer(player);

        if (!regions.isEmpty()) {
            putSessionIfAbsent(player, regions.getFirst().getUniqueId());
        } else {
            putSessionIfAbsent(player, -1L);
        }
    }

    /**
     * Returns the target region for the given player.
     *
     * @param player the player
     * @return the region
     */
    public static Region getRegion(OfflinePlayer player) {
        Long session = SESSIONS.get(player.getUniqueId());

        if (session == null) {
            Long persisted = loadFromPersistentData(player);

            if (persisted != null) {
                session = persisted;
                SESSIONS.put(player.getUniqueId(), persisted);
            }
        }

        long regionId = session == null ? -1L : session;

        Region region = RegionManager.findRegion(regionId);

        // Access may have ended since the target was set.
        if (region != null && !PlayerUtility.belongsToRegion(region, player)) {
            region = null;
        }

        // Never choose another one while the regions are still being loaded.
        if (region == null && Database.isImported() && Resources.<RegionsFile>get(ResourceType.Regions).isAutoSetTargetRegion() && player.isOnline() && !RegionManager.getRegionsOwnedByPlayer(player).isEmpty()) {
            randomizeRegion((Player) player);

            return getRegion(player);
        }

        return region;
    }

    /**
     * Checks whether the given player has an active target-region session that resolves to a valid region.
     *
     * @param player the player
     * @return the result
     */
    public static boolean hasSession(Player player) {
        return SESSIONS.containsKey(player.getUniqueId()) && getRegion(player) != null;
    }

    /**
     * Sets the target region for the given player.
     *
     * @param player the player
     * @param region the region
     */
    public static void setRegion(OfflinePlayer player, Region region) {
        putSession(player, region.getUniqueId());
    }

    /**
     * Sets the target region for the given player by region name.
     *
     * @param player the player
     * @param regionName the region name
     */
    public static void setRegion(OfflinePlayer player, String regionName) {
        Region region = RegionManager.findRegion(regionName);

        if (region == null) return;

        putSession(player, region.getUniqueId());
    }

    /**
     * Randomly select one of the regions owned by the given player and set it as the target.
     *
     * @param player the player
     */
    public static void randomizeRegion(Player player) {
        List<Region> regions = RegionManager.getRegionsOwnedByPlayer(player);

        if (regions.isEmpty()) {
            putSession(player, null);
        } else {
            int randomIndex = random.nextInt(regions.size());

            setRegion(player, regions.get(randomIndex));
        }
    }

    /**
     * Removes the target-region session for the given player.
     *
     * @param player the player
     */
    public static void removeSession(Player player) {
        SESSIONS.remove(player.getUniqueId());
        saveToPersistentData(player, null);
    }

    /* Stores the session. */
    private static void putSession(OfflinePlayer player, Long regionId) {
        if (regionId == null) {
            SESSIONS.remove(player.getUniqueId());
        } else {
            SESSIONS.put(player.getUniqueId(), regionId);
        }
        saveToPersistentData(player, regionId);
    }

    /* Stores the session if absent. */
    private static void putSessionIfAbsent(OfflinePlayer player, long regionId) {
        if (SESSIONS.putIfAbsent(player.getUniqueId(), regionId) == null) {
            saveToPersistentData(player, regionId);
        }
    }

    /* Saves the session to persistent data. */
    private static void saveToPersistentData(OfflinePlayer player, Long regionId) {
        Player online = player.getPlayer();
        if (online == null) return;

        PersistentDataContainer pdc = online.getPersistentDataContainer();

        if (regionId == null || regionId <= 0) {
            pdc.remove(PDC_KEY);
        } else {
            pdc.set(PDC_KEY, PersistentDataType.LONG, regionId);
        }
    }

    /* Loads the session from persistent data. */
    private static Long loadFromPersistentData(OfflinePlayer player) {
        Player online = player.getPlayer();
        if (online == null) return null;

        return online.getPersistentDataContainer().get(PDC_KEY, PersistentDataType.LONG);
    }
}
