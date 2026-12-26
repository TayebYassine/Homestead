package me.tayebyassine.homestead.sessions;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.utility.java.ListUtility;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Manages the selected land session of each online player. The selected land is the land that
 * later actions (claim, unclaim, set spawn, etc.) will operate on.
 */
public final class SelectedLandSession {
    public static final Map<UUID, Long> SESSIONS = new ConcurrentHashMap<>();
    private static final NamespacedKey PDC_KEY = new NamespacedKey(Homestead.getInstance(), "target-land");

    private SelectedLandSession() {
        throw new AssertionError("Uninstantiable class");
    }

    /* Creates a new session for the player with the given land. */
    public static void set(Player player, @Nullable Land land) {
        putSession(player, land == null ? null : land.getUniqueId());
    }

    /* Returns the selected land for the player, or null if there is none. */
    @Nullable
    public static Land get(Player player) {
        boolean automaticTarget = Resources.<LandsFile>get(ResourceType.Lands).isAutomaticTargetEnabled();
        boolean recentMode = Resources.<LandsFile>get(ResourceType.Lands).isAutomaticTargetRecentMode();

        Long session = SESSIONS.get(player.getUniqueId());

        if (session == null && automaticTarget && recentMode) {
            Long persisted = loadFromPersistentData(player);

            if (persisted != null) {
                session = persisted;
                SESSIONS.put(player.getUniqueId(), persisted);
            }
        }

        long landId = session == null ? -1L : session;
        Land land = LandManager.findLand(landId);

        if (land != null && !PlayerPermissions.hasPermissionToManageLand(land, player)) {
            land = null;
        }

        if (land == null && Database.isImported() && automaticTarget && !getSelectable(player).isEmpty()) {
            randomize(player);
            return get(player);
        }

        return land;
    }

    /* Checks whether the player has a session that resolves to a land. */
    public static boolean has(Player player) {
        return SESSIONS.containsKey(player.getUniqueId()) && get(player) != null;
    }

    /* Selects a random land owned by the player or where the player is a member. */
    public static void randomize(Player player) {
        List<Land> lands = getSelectable(player);

        if (lands.isEmpty()) {
            putSession(player, null);
        } else {
            set(player, ListUtility.getRandomElement(lands));
        }
    }

    /* Returns the lands the player owns or where the player is a member. */
    public static List<Land> getSelectable(Player player) {
        Map<Long, Land> lands = new LinkedHashMap<>();

        for (Land land : LandManager.getLandsOwnedByPlayer(player)) {
            lands.put(land.getUniqueId(), land);
        }

        for (Land land : LandManager.getLandsHasPlayerAsMember(player)) {
            lands.putIfAbsent(land.getUniqueId(), land);
        }

        return new ArrayList<>(lands.values());
    }

    /* Removes the session and its saved land. */
    public static void remove(Player player) {
        SESSIONS.remove(player.getUniqueId());
        saveToPersistentData(player, null);
    }

    /* Removes only the map entry, for a player who left. The saved land stays. */
    public static void removeFromMap(Player player) {
        SESSIONS.remove(player.getUniqueId());
    }

    /* Stores the session. */
    private static void putSession(Player player, Long landId) {
        if (landId == null) {
            SESSIONS.remove(player.getUniqueId());
        } else {
            SESSIONS.put(player.getUniqueId(), landId);
        }
        saveToPersistentData(player, landId);
    }

    /* Saves the session to persistent data. */
    private static void saveToPersistentData(Player player, Long landId) {
        PersistentDataContainer pdc = player.getPersistentDataContainer();

        if (landId == null || landId <= 0L) {
            pdc.remove(PDC_KEY);
        } else {
            pdc.set(PDC_KEY, PersistentDataType.LONG, landId);
        }
    }

    /* Loads the session from persistent data. */
    @Nullable
    private static Long loadFromPersistentData(Player player) {
        return player.getPersistentDataContainer().get(PDC_KEY, PersistentDataType.LONG);
    }
}
