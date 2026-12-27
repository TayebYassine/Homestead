package me.tayebyassine.homestead.gui;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.logs.Logger;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks each player's open menu and bans players whose click rate suggests a menu exploit.
 */
public final class InventoryManager {
    private static final Map<Player, Object> PLAYER_MENUS = new ConcurrentHashMap<>();
    private static final Map<Player, Long> CLICK_COOLDOWNS = new ConcurrentHashMap<>();

    private static final Map<Player, List<Long>> CLICK_TIMESTAMPS = new ConcurrentHashMap<>();
    private static final Map<Player, Long> BAN_EXPIRY = new ConcurrentHashMap<>();

    private static final long CLICK_COOLDOWN_MS = 500L;
    private static final int CLICK_THRESHOLD = 20;
    private static final long DETECTION_WINDOW_MS = 1000L;
    private static final long BAN_DURATION_MS = 300_000L;

    /**
     * Registers a menu as the player's currently open menu.
     *
     * @param player Target player.
     * @param menu Menu to register.
     */
    public static void register(Player player, Menu menu) {
        PLAYER_MENUS.put(player, menu);
    }

    /**
     * Registers a pagination menu as the player's currently open menu.
     *
     * @param player Target player.
     * @param menu Menu to register.
     */
    public static void register(Player player, PaginationMenu menu) {
        PLAYER_MENUS.put(player, menu);
    }

    /**
     * Registers an input menu as the player's currently open menu.
     *
     * @param player Target player.
     * @param menu Menu to register.
     */
    public static void register(Player player, Object menu) {
        PLAYER_MENUS.put(player, menu);
    }

    /**
     * Unregisters the player's open menu and clears their click cooldown.
     *
     * @param player Target player.
     */
    public static void unregister(Player player) {
        PLAYER_MENUS.remove(player);
        CLICK_COOLDOWNS.remove(player);
    }

    /**
     * Returns the player's open menu, or {@code null} if none is registered.
     *
     * @param player Target player.
     * @return Player's open menu, or {@code null} if none is registered.
     */
    public static Object getMenu(Player player) {
        return PLAYER_MENUS.get(player);
    }

    /**
     * Checks whether the player has an open menu registered.
     *
     * @param player Player to check.
     * @return Whether the player has an open menu registered.
     */
    public static boolean hasMenu(Player player) {
        return PLAYER_MENUS.containsKey(player);
    }

    /**
     * Checks whether the player is still within the per-click cooldown.
     *
     * @param player Player to check.
     * @return Whether the player is still within the per-click cooldown.
     */
    public static boolean isOnCooldown(Player player) {
        final Long last = CLICK_COOLDOWNS.get(player);
        return last != null && (System.currentTimeMillis() - last) < CLICK_COOLDOWN_MS;
    }

    /**
     * Resets the player's click cooldown to the current time.
     *
     * @param player Target player.
     */
    public static void updateCooldown(Player player) {
        CLICK_COOLDOWNS.put(player, System.currentTimeMillis());
    }

    /**
     * Records a click and kicks and bans the player if they exceed the click threshold.
     *
     * @param player Target player.
     * @return Whether the click was within the threshold.
     */
    public static boolean recordAndCheckClick(Player player) {
        final long now = System.currentTimeMillis();

        if (isBanned(player)) return false;

        final List<Long> timestamps = CLICK_TIMESTAMPS.computeIfAbsent(player, k -> new ArrayList<>());
        synchronized (timestamps) {
            timestamps.add(now);
            timestamps.removeIf(ts -> (now - ts) > DETECTION_WINDOW_MS);

            if (timestamps.size() >= CLICK_THRESHOLD) {
                banPlayer(player);
                timestamps.clear();
                return false;
            }
        }
        return true;
    }

    /**
     * Checks whether the player is banned by the anti-autoclicker system, clearing expired bans.
     *
     * @param player Player to check.
     * @return Whether the player is banned by the anti-autoclicker system, clearing expired bans.
     */
    public static boolean isBanned(Player player) {
        final Long expiry = BAN_EXPIRY.get(player);
        if (expiry == null) return false;
        if (System.currentTimeMillis() >= expiry) {
            BAN_EXPIRY.remove(player);
            return false;
        }
        return true;
    }

    /**
     * Forgets a player who left. A ban lasts until it expires, whether or not the player comes back.
     *
     * @param player Target player.
     */
    public static void forget(Player player) {
        unregister(player);
        CLICK_TIMESTAMPS.remove(player);
        BAN_EXPIRY.values().removeIf(expiry -> System.currentTimeMillis() >= expiry);
    }

    /**
     * Kicks and temporarily bans a player for suspected autoclicker usage; this cannot be turned off.
     *
     * @param player Player to ban.
     */
    private static void banPlayer(Player player) {
        final long expiry = System.currentTimeMillis() + BAN_DURATION_MS;
        BAN_EXPIRY.put(player, expiry);

        final String reason = "Autoclicker Detection";
        final Date banUntil = new Date(expiry);

        Homestead.getInstance().runPlayerTask(player, () -> {
            if (player.isOnline()) {
                player.kickPlayer("Autoclicker Detection");
            }

            player.banPlayer(reason, banUntil, "Autoclicker", true);

            Logger.warning("[Anti-Autoclicker] Player '" + player.getName() + "' (UUID: " + player.getUniqueId() + ") has been banned for 5 minutes for using auto-clicker within menus.");
            Logger.warning("[Anti-Autoclicker] This is a defensive mechanism to avoid server lagging exploits. Cannot be turned off.");
        });
    }
}