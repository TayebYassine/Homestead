package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Ban;
import me.tayebyassine.homestead.database.models.SubsetArea;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Manages {@link Ban}.
 */
public final class BanManager {
    private BanManager() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Ban a player from accessing to a land.
     *
     * @param land Target land.
     * @param player Player to ban.
     * @param reason Reason for the ban.
     */
    public static void banPlayer(@NotNull Land land, @NotNull OfflinePlayer player, @Nullable String reason) {
        banPlayer(land.getUniqueId(), player, reason);
    }

    /**
     * Ban a player from accessing to a land.
     *
     * @param landId ID of the land.
     * @param player Player to ban.
     * @param reason Reason for the ban.
     */
    public static void banPlayer(long landId, @NotNull OfflinePlayer player, @Nullable String reason) {
        final Ban ban = new Ban(landId, player, reason);
        Homestead.BAN_CACHE.putOrUpdate(ban);

        InviteManager.deleteInvitesOfPlayer(landId, player);
        MemberManager.removeMemberFromLand(player, landId);

        for (SubsetArea subsetArea : SubsetAreaManager.getSubsetAreasOfLand(landId)) {
            MemberManager.removeMemberFromSubsetArea(player, subsetArea);
        }
    }

    /**
     * Unban a player.
     *
     * @param land Target land.
     * @param player Player to unban.
     */
    public static void unbanPlayer(@NotNull Land land, @NotNull OfflinePlayer player) {
        unbanPlayer(land.getUniqueId(), player);
    }

    /**
     * Unban a player.
     *
     * @param landId ID of the land.
     * @param player Player to unban.
     */
    public static void unbanPlayer(long landId, @NotNull OfflinePlayer player) {
        Homestead.BAN_CACHE.getAll().stream()
                .filter(b -> b.getLandId() == landId && b.getPlayerId().equals(player.getUniqueId()))
                .findFirst()
                .ifPresent(b -> Homestead.BAN_CACHE.remove(b.getUniqueId()));
    }

    /**
     * Unban a player using raw UUIDs
     * (useful when the player is completely offline and no OfflinePlayer exists).
     *
     * @param landId ID of the land.
     * @param playerId UUID of the player.
     */
    public static void unbanPlayer(long landId, @NotNull UUID playerId) {
        Homestead.BAN_CACHE.getAll().stream()
                .filter(b -> b.getLandId() == landId && b.getPlayerId().equals(playerId))
                .findFirst()
                .ifPresent(b -> Homestead.BAN_CACHE.remove(b.getUniqueId()));
    }

    /**
     * Checks if a player is currently being banned by a land.
     *
     * @param land Target land.
     * @param player Player to check.
     * @return Whether a player is currently being banned by a land.
     */
    public static boolean isBanned(@NotNull Land land, @NotNull OfflinePlayer player) {
        return isBanned(land.getUniqueId(), player);
    }

    /**
     * Checks if a player is currently being banned by a land.
     *
     * @param landId ID of the land.
     * @param player Player to check.
     * @return Whether a player is currently being banned by a land.
     */
    public static boolean isBanned(long landId, @NotNull OfflinePlayer player) {
        return isBanned(landId, player.getUniqueId());
    }

    /**
     * Checks if a player is banned from a land using UUIDs only.
     *
     * @param landId ID of the land.
     * @param playerId UUID of the player.
     * @return Whether a player is banned from a land using UUIDs only.
     */
    public static boolean isBanned(long landId, @NotNull UUID playerId) {
        return getBansOfLand(landId).stream()
                .anyMatch(b -> b.getPlayerId().equals(playerId));
    }

    /**
     * Returns a list of banned players from a land.
     *
     * @param land Target land.
     * @return List of banned players from a land.
     */
    public static List<Ban> getBansOfLand(@NotNull Land land) {
        return getBansOfLand(land.getUniqueId());
    }

    /**
     * Returns a list of banned players from a land.
     *
     * @param landId ID of the land.
     * @return List of banned players from a land.
     */
    public static List<Ban> getBansOfLand(long landId) {
        return Homestead.BAN_CACHE.getAll().stream()
                .filter(b -> b.getLandId() == landId)
                .collect(Collectors.toList());
    }

    /**
     * Returns the number of active bans in the server.
     *
     * @return Number of active bans in the server.
     */
    public static int getBanCount() {
        return Homestead.BAN_CACHE.getAll().size();
    }

    /**
     * Returns the number of active bans in a land.
     *
     * @param land Target land.
     * @return Number of active bans in a land.
     */
    public static int getBanCount(@NotNull Land land) {
        return getBanCount(land.getUniqueId());
    }

    /**
     * Returns the number of active bans in a land.
     *
     * @param landId ID of the land.
     * @return Number of active bans in a land.
     */
    public static int getBanCount(long landId) {
        return (int) Homestead.BAN_CACHE.getAll().stream()
                .filter(b -> b.getLandId() == landId)
                .count();
    }

    /**
     * Returns all lands that a player is currently banned from.
     *
     * @param player Target player.
     * @return All lands that a player is currently banned from.
     */
    public static List<Long> getBannedLands(@NotNull OfflinePlayer player) {
        return getBannedLands(player.getUniqueId());
    }

    /**
     * Returns all lands that a player is currently banned from.
     *
     * @param playerId UUID of the player.
     * @return All lands that a player is currently banned from.
     */
    public static List<Long> getBannedLands(@NotNull UUID playerId) {
        return Homestead.BAN_CACHE.getAll().stream()
                .filter(b -> b.getPlayerId().equals(playerId))
                .map(Ban::getLandId)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * Checks if a land has any active bans.
     *
     * @param land Target land.
     * @return Whether a land has any active bans.
     */
    public static boolean hasActiveBans(@NotNull Land land) {
        return hasActiveBans(land.getUniqueId());
    }

    /**
     * Checks if a land has any active bans.
     *
     * @param landId ID of the land.
     * @return Whether a land has any active bans.
     */
    public static boolean hasActiveBans(long landId) {
        return Homestead.BAN_CACHE.getAll().stream()
                .anyMatch(b -> b.getLandId() == landId);
    }

    /**
     * Returns an immutable view of every loaded ban entry.
     *
     * @return Immutable view of every loaded ban entry.
     */
    public static List<Ban> getAllBans() {
        return List.copyOf(Homestead.BAN_CACHE.getAll());
    }

    /**
     * Returns an instance of {@link Ban} of a banned player from a land.
     *
     * @param land Target land.
     * @param player Target player.
     * @return Instance of {@link Ban} of a banned player from a land.
     */
    public static Ban getBannedPlayer(@NotNull Land land, @NotNull OfflinePlayer player) {
        return getBannedPlayer(land.getUniqueId(), player);
    }

    /**
     * Returns an instance of {@link Ban} of a banned player from a land.
     *
     * @param landId ID of the land.
     * @param player Target player.
     * @return Instance of {@link Ban} of a banned player from a land.
     */
    @Nullable
    public static Ban getBannedPlayer(long landId, @NotNull OfflinePlayer player) {
        return getBannedPlayer(landId, player.getUniqueId());
    }

    /**
     * Returns an instance of {@link Ban} of a banned player from a land using UUIDs only.
     *
     * @param landId ID of the land.
     * @param playerId UUID of the player.
     * @return Instance of {@link Ban} of a banned player from a land using UUIDs only.
     */
    @Nullable
    public static Ban getBannedPlayer(long landId, @NotNull UUID playerId) {
        return getBansOfLand(landId).stream()
                .filter(b -> b.getPlayerId().equals(playerId))
                .findFirst()
                .orElse(null);
    }

    /**
     * Returns the ban reason for a player in a land, or {@code null} if not banned.
     *
     * @param land Target land.
     * @param player Target player.
     * @return Ban reason for a player in a land, or {@code null} if not banned.
     */
    @Nullable
    public static String getBanReason(@NotNull Land land, @NotNull OfflinePlayer player) {
        return getBanReason(land.getUniqueId(), player);
    }

    /**
     * Returns the ban reason for a player in a land, or {@code null} if not banned.
     *
     * @param landId ID of the land.
     * @param player Target player.
     * @return Ban reason for a player in a land, or {@code null} if not banned.
     */
    @Nullable
    public static String getBanReason(long landId, @NotNull OfflinePlayer player) {
        final Ban ban = getBannedPlayer(landId, player);
        return ban != null ? ban.getReason() : null;
    }

    /**
     * Returns the timestamp when a player was banned from a land, or {@code 0} if not banned.
     *
     * @param land Target land.
     * @param player Target player.
     * @return Timestamp when a player was banned from a land, or {@code 0} if not banned.
     */
    public static long getBanTime(@NotNull Land land, @NotNull OfflinePlayer player) {
        return getBanTime(land.getUniqueId(), player);
    }

    /**
     * Returns the timestamp when a player was banned from a land, or {@code 0} if not banned.
     *
     * @param landId ID of the land.
     * @param player Target player.
     * @return Timestamp when a player was banned from a land, or {@code 0} if not banned.
     */
    public static long getBanTime(long landId, @NotNull OfflinePlayer player) {
        final Ban ban = getBannedPlayer(landId, player);
        return ban != null ? ban.getBannedAt() : 0L;
    }

    /**
     * Updates the ban reason for a player without recreating the ban entry.
     *
     * @param land Target land.
     * @param player Target player.
     * @param reason Reason for the ban.
     * @return Whether the update succeeded.
     */
    public static boolean updateBanReason(@NotNull Land land, @NotNull OfflinePlayer player, @Nullable String reason) {
        return updateBanReason(land.getUniqueId(), player, reason);
    }

    /**
     * Updates the ban reason for a player without recreating the ban entry.
     *
     * @param landId ID of the land.
     * @param player Target player.
     * @param reason Reason for the ban.
     * @return Whether the update succeeded.
     */
    public static boolean updateBanReason(long landId, @NotNull OfflinePlayer player, @Nullable String reason) {
        final Ban ban = getBannedPlayer(landId, player);
        if (ban == null) return false;
        ban.setReason(reason);
        return true;
    }

    /**
     * Returns the most recent bans for a land, sorted newest first.
     *
     * @param land Target land.
     * @param limit Maximum number of entries to return.
     * @return Most recent bans for a land, sorted newest first.
     */
    public static List<Ban> getRecentBans(@NotNull Land land, int limit) {
        return getRecentBans(land.getUniqueId(), limit);
    }

    /**
     * Returns the most recent bans for a land, sorted newest first.
     *
     * @param landId ID of the land.
     * @param limit Maximum number of entries to return.
     * @return Most recent bans for a land, sorted newest first.
     */
    public static List<Ban> getRecentBans(long landId, int limit) {
        return getBansOfLand(landId).stream()
                .sorted(Comparator.comparingLong(Ban::getBannedAt).reversed())
                .limit(limit)
                .collect(Collectors.toList());
    }

    /**
     * Unban all players from a land.
     *
     * @param land Target land.
     */
    public static void unbanAllPlayers(@NotNull Land land) {
        unbanAllPlayers(land.getUniqueId());
    }

    /**
     * Unban all players from a land.
     *
     * @param landId ID of the land.
     */
    public static void unbanAllPlayers(long landId) {
        final List<Long> toRemove = Homestead.BAN_CACHE.getAll().stream()
                .filter(b -> b.getLandId() == landId)
                .map(Ban::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            Homestead.BAN_CACHE.remove(id);
        }
    }

    /**
     * Removes all ban entries whose land no longer exists; a player whose name is not known now may be
     * known again later.
     *
     * @return Number of removed All ban entries whose land no longer exists; a player whose name is not known now may be known again laters.
     */
    public static int cleanupInvalidBans() {
        final List<Long> toRemove = new ArrayList<>();

        for (Ban ban : Homestead.BAN_CACHE.getAll()) {
            final boolean invalidLand = ban.getLand() == null;
            if (invalidLand) {
                toRemove.add(ban.getUniqueId());
            }
        }

        for (Long id : toRemove) {
            Homestead.BAN_CACHE.remove(id);
        }
        return toRemove.size();
    }
}
