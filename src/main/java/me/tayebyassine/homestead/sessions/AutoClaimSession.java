package me.tayebyassine.homestead.sessions;

import org.bukkit.entity.Player;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks which players are in auto-claim mode. When a player has an active session, every chunk they
 * enter is automatically claimed for their target land.
 */
public final class AutoClaimSession {

    public static final Set<UUID> SESSIONS = ConcurrentHashMap.newKeySet();

    private AutoClaimSession() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Enable auto-claim mode for the given player.
     *
     * @param player Target player.
     */
    public static void newSession(Player player) {
        SESSIONS.add(player.getUniqueId());
    }

    /**
     * Checks whether the given player is in auto-claim mode.
     *
     * @param player Player to check.
     * @return Whether the given player is in auto-claim mode.
     */
    public static boolean hasSession(Player player) {
        return SESSIONS.contains(player.getUniqueId());
    }

    /**
     * Disable auto-claim mode for the given player.
     *
     * @param player Player to remove.
     */
    public static void removeSession(Player player) {
        SESSIONS.remove(player.getUniqueId());
    }
}
