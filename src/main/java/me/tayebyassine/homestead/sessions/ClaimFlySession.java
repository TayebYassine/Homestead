package me.tayebyassine.homestead.sessions;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks which players are in claim-fly mode.
 *
 * <p>When a player has an active session, they are allowed to fly within
 * their claimed regions. Flight is revoked when the player leaves a
 * claimed region, toggles the command off, or the plugin disables.
 * </p>
 */
public final class ClaimFlySession {

    public static final Set<UUID> SESSIONS = ConcurrentHashMap.newKeySet();

    /** Players whose flight ended in the air, and until when their fall does not hurt them. */
    private static final Map<UUID, Long> FALLING = new ConcurrentHashMap<>();
    private static final long FALL_MILLIS = 15_000;

    /** The damage of a fall comes a little later than the first sight of the player on the ground. */
    private static final long LANDING_MILLIS = 500;

    /** Players whose session ended because they left the server. */
    private static final Set<UUID> LEFT = ConcurrentHashMap.newKeySet();

    private ClaimFlySession() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Enable claim-fly mode for the given player.
     *
     * @param player the player to enable claim-fly for
     */
    public static void newSession(Player player) {
        SESSIONS.add(player.getUniqueId());
    }

    /**
     * Check whether the given player is in claim-fly mode.
     *
     * @param player the player to check
     * @return {@code true} if the player has an active claim-fly session
     */
    public static boolean hasSession(Player player) {
        return SESSIONS.contains(player.getUniqueId());
    }

    /**
     * Disable claim-fly mode for the given player and revoke their flight
     * ability.
     *
     * @param player the player to disable claim-fly for
     */
    public static void removeSession(Player player) {
        SESSIONS.remove(player.getUniqueId());
        revokeFlight(player);
    }

    /**
     * Ends the session of a player who leaves the server.
     *
     * @param player the player
     */
    public static void leave(Player player) {
        FALLING.remove(player.getUniqueId());

        if (hasSession(player)) {
            removeSession(player);
            LEFT.add(player.getUniqueId());
        }
    }

    /**
     * Ends what is left of a session of the last visit, whose place may have changed hands since.
     *
     * @param player the player who joins
     * @return {@code true} if there was one
     */
    public static boolean rejoin(Player player) {
        boolean left = LEFT.remove(player.getUniqueId());

        if (left || hasSession(player)) {
            removeSession(player);
        }

        return left;
    }

    /**
     * Ends the protection of a player who stands or swims again.
     *
     * @param player the player
     */
    public static void checkLanding(Player player) {
        if (!FALLING.isEmpty() && (player.isOnGround() || player.isInWater())) {
            long end = System.currentTimeMillis() + LANDING_MILLIS;
            FALLING.computeIfPresent(player.getUniqueId(), (id, until) -> Math.min(until, end));
        }
    }

    /**
     * Returns whether a player falls because his flight ended. The next fall is not protected any more.
     *
     * @param player the player who would take fall damage
     * @return {@code true} if he must not
     */
    public static boolean endFall(Player player) {
        Long until = FALLING.remove(player.getUniqueId());

        return until != null && System.currentTimeMillis() < until;
    }

    /**
     * Disable claim-fly mode for all online players and revoke their
     * flight ability.
     *
     * <p>Called during plugin shutdown to ensure no player is left flying
     * after the plugin disables.
     * </p>
     */
    public static void cleanupAll() {
        for (UUID uuid : SESSIONS) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                revokeFlight(player);
                // Nobody listens any more when he lands. Standing or swimming resets it.
                if (FALLING.containsKey(uuid)) player.setFallDistance(-1000);
            }
        }
        SESSIONS.clear();
        FALLING.clear();
    }

    /** Flight that comes with the game mode is not the session's to take. */
    private static void revokeFlight(Player player) {
        if (player.getGameMode() != GameMode.CREATIVE && player.getGameMode() != GameMode.SPECTATOR) {
            player.setFlying(false);
            player.setAllowFlight(false);

            if (!player.isOnGround()) {
                FALLING.put(player.getUniqueId(), System.currentTimeMillis() + FALL_MILLIS);
            }
        }
    }
}
