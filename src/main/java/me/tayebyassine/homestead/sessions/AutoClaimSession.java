package me.tayebyassine.homestead.sessions;

import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.UUID;

/**
 * Tracks which players are in auto-claim mode. When a player has an active session, every chunk they
 * enter is automatically claimed for their target region.
 */
public final class AutoClaimSession {

    public static final HashSet<UUID> SESSIONS = new HashSet<>();

    private AutoClaimSession() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Enable auto-claim mode for the given player.
     */
    public static void newSession(Player player) {
        SESSIONS.add(player.getUniqueId());
    }

    /**
     * Checks whether the given player is in auto-claim mode.
     */
    public static boolean hasSession(Player player) {
        return SESSIONS.contains(player.getUniqueId());
    }

    /**
     * Disable auto-claim mode for the given player.
     */
    public static void removeSession(Player player) {
        SESSIONS.remove(player.getUniqueId());
    }
}
