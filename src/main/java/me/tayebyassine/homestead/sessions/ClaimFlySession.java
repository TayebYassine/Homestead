package me.tayebyassine.homestead.sessions;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.UUID;

/**
 * Tracks which players are in claim-fly mode. When a player has an active session, they are allowed to
 * fly within their claimed regions.
 */
public final class ClaimFlySession {

    public static final HashSet<UUID> SESSIONS = new HashSet<>();

    private ClaimFlySession() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Enable claim-fly mode for the given player.
     */
    public static void newSession(Player player) {
        SESSIONS.add(player.getUniqueId());
    }

    /**
     * Checks whether the given player is in claim-fly mode.
     */
    public static boolean hasSession(Player player) {
        return SESSIONS.contains(player.getUniqueId());
    }

    /**
     * Disable claim-fly mode for the given player and revoke their flight ability.
     */
    public static void removeSession(Player player) {
        SESSIONS.remove(player.getUniqueId());
        player.setAllowFlight(false);
    }

    /**
     * Disable claim-fly mode for all online players and revoke their flight ability.
     */
    public static void cleanupAll() {
        for (UUID uuid : SESSIONS) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                player.setAllowFlight(false);
            }
        }
        SESSIONS.clear();
    }
}
