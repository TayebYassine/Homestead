package me.tayebyassine.homestead.sessions;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.jetbrains.annotations.Nullable;

/**
 * Manages the "target land" session for each player. The target land is the land that subsequent
 * actions (claim, unclaim, set spawn, etc.) will operate on.
 */
public final class TargetLandSession {

    public static final Map<UUID, Long> SESSIONS = new ConcurrentHashMap<>();
    private static final Random random = new Random();
    private static final NamespacedKey PDC_KEY = new NamespacedKey(Homestead.getInstance(), "target-land");

    private TargetLandSession() {
        throw new AssertionError("Uninstantiable class");
    }


    /**
     * Creates a new session for the given player targeting a specific land.
     *
     * @param player Target player.
     * @param land Target land.
     */
    public static void newSession(Player player, Land land) {
        putSession(player, land.getUniqueId());
    }

    /**
     * Creates a new session for the given player, automatically selecting the first land they own.
     *
     * @param player Target player.
     */
    public static void newSession(Player player) {
        List<Land> lands = LandManager.getLandsOwnedByPlayer(player);

        if (!lands.isEmpty()) {
            putSessionIfAbsent(player, lands.getFirst().getUniqueId());
        } else {
            putSessionIfAbsent(player, -1L);
        }
    }

    /**
     * Returns the target land for the given player.
     *
     * @param player Target player.
     * @return Target land for the given player.
     */
    public static Land getLand(OfflinePlayer player) {
        LandsFile landsFile = Resources.<LandsFile>get(ResourceType.Lands);
        boolean automaticTarget = landsFile.isAutomaticTargetEnabled();
        boolean recentMode = landsFile.isAutomaticTargetRecentMode();
        Long session = SESSIONS.get(player.getUniqueId());

        // In random mode the saved target is ignored, so a new random target is picked.
        if (session == null && (!automaticTarget || recentMode)) {
            Long persisted = loadFromPersistentData(player);

            if (persisted != null) {
                session = persisted;
                SESSIONS.put(player.getUniqueId(), persisted);
            }
        }

        long landId = session == null ? -1L : session;

        Land land = LandManager.findLand(landId);

        // Access may have ended since the target was set.
        if (land != null && !PlayerUtility.belongsToLand(land, player)) {
            land = null;
        }

        // Never choose another one while the lands are still being loaded.
        if (land == null && Database.isImported() && automaticTarget && player.isOnline() && !getTargetableLands(player).isEmpty()) {
            randomizeLand((Player) player);

            return getLand(player);
        }

        return land;
    }

    /**
     * Checks whether the given player has an active target-land session that resolves to a valid land.
     *
     * @param player Player to check.
     * @return Whether the given player has an active target-land session that resolves to a valid land.
     */
    public static boolean hasSession(Player player) {
        return SESSIONS.containsKey(player.getUniqueId()) && getLand(player) != null;
    }

    /**
     * Sets the target land for the given player.
     *
     * @param player New player.
     * @param land New land.
     */
    public static void setLand(OfflinePlayer player, Land land) {
        putSession(player, land.getUniqueId());
    }

    /**
     * Sets the target land for the given player by land name.
     *
     * @param player New player.
     * @param landName Name of the land.
     */
    public static void setLand(OfflinePlayer player, String landName) {
        Land land = LandManager.findLand(landName);

        if (land == null) return;

        putSession(player, land.getUniqueId());
    }

    /**
     * Randomly selects one of the lands owned by the player, or where the player is a member, and sets it as the target.
     *
     * @param player Target player.
     */
    public static void randomizeLand(Player player) {
        List<Land> lands = getTargetableLands(player);

        if (lands.isEmpty()) {
            putSession(player, null);
        } else {
            int randomIndex = random.nextInt(lands.size());

            setLand(player, lands.get(randomIndex));
        }
    }

    /* Returns the lands the player owns or where the player is a member. */
    private static List<Land> getTargetableLands(OfflinePlayer player) {
        Map<Long, Land> lands = new LinkedHashMap<>();

        for (Land land : LandManager.getLandsOwnedByPlayer(player)) {
            lands.put(land.getUniqueId(), land);
        }

        for (Land land : LandManager.getLandsHasPlayerAsMember(player)) {
            lands.putIfAbsent(land.getUniqueId(), land);
        }

        return new ArrayList<>(lands.values());
    }

    /**
     * Removes the target-land session for the given player.
     *
     * @param player Player to remove.
     */
    public static void removeSession(Player player) {
        SESSIONS.remove(player.getUniqueId());
        saveToPersistentData(player, null);
    }

    /* Stores the session. */
    private static void putSession(OfflinePlayer player, Long landId) {
        if (landId == null) {
            SESSIONS.remove(player.getUniqueId());
        } else {
            SESSIONS.put(player.getUniqueId(), landId);
        }
        saveToPersistentData(player, landId);
    }

    /* Stores the session if absent. */
    private static void putSessionIfAbsent(OfflinePlayer player, long landId) {
        if (SESSIONS.putIfAbsent(player.getUniqueId(), landId) == null) {
            saveToPersistentData(player, landId);
        }
    }

    /* Saves the session to persistent data. */
    private static void saveToPersistentData(OfflinePlayer player, Long landId) {
        Player online = player.getPlayer();
        if (online == null) return;

        PersistentDataContainer pdc = online.getPersistentDataContainer();

        if (landId == null || landId <= 0) {
            pdc.remove(PDC_KEY);
        } else {
            pdc.set(PDC_KEY, PersistentDataType.LONG, landId);
        }
    }

    /* Loads the session from persistent data. */
    @Nullable
    private static Long loadFromPersistentData(OfflinePlayer player) {
        Player online = player.getPlayer();
        if (online == null) return null;

        return online.getPersistentDataContainer().get(PDC_KEY, PersistentDataType.LONG);
    }
}
