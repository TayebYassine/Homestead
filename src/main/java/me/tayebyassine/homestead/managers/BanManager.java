package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.models.RegionBan;
import me.tayebyassine.homestead.models.SubArea;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Manages {@link RegionBan}.
 */
public final class BanManager {
    private BanManager() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Ban a player from accessing to a region.
     *
     * @param region the region
     * @param player the player
     * @param reason the reason
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void banPlayer(@NotNull Region region, @NotNull OfflinePlayer player, @Nullable String reason) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        banPlayer(region.getUniqueId(), player, reason);
    }

    /**
     * Ban a player from accessing to a region.
     *
     * @param regionId the region id
     * @param player the player
     * @param reason the reason
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void banPlayer(long regionId, @NotNull OfflinePlayer player, @Nullable String reason) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        RegionBan ban = new RegionBan(regionId, player, reason);
        Homestead.BAN_CACHE.putOrUpdate(ban);

        InviteManager.deleteInvitesOfPlayer(regionId, player);
        MemberManager.removeMemberFromRegion(player, regionId);

        for (SubArea subArea : SubAreaManager.getSubAreasOfRegion(regionId)) {
            MemberManager.removeMemberFromSubArea(player, subArea);
        }
    }

    /**
     * Unban a player.
     *
     * @param region the region
     * @param player the player
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void unbanPlayer(@NotNull Region region, @NotNull OfflinePlayer player) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        unbanPlayer(region.getUniqueId(), player);
    }

    /**
     * Unban a player.
     *
     * @param regionId the region id
     * @param player the player
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void unbanPlayer(long regionId, @NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        Homestead.BAN_CACHE.getAll().stream()
                .filter(b -> b.getRegionId() == regionId && b.getPlayerId().equals(player.getUniqueId()))
                .findFirst()
                .ifPresent(b -> Homestead.BAN_CACHE.remove(b.getUniqueId()));
    }

    /**
     * Unban a player using raw UUIDs
     * (useful when the player is completely offline and no OfflinePlayer exists).
     *
     * @param regionId the region id
     * @param playerId the player id
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void unbanPlayer(long regionId, @NotNull UUID playerId) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        Homestead.BAN_CACHE.getAll().stream()
                .filter(b -> b.getRegionId() == regionId && b.getPlayerId().equals(playerId))
                .findFirst()
                .ifPresent(b -> Homestead.BAN_CACHE.remove(b.getUniqueId()));
    }

    /**
     * Checks if a player is currently being banned by a region.
     *
     * @param region the region
     * @param player the player
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isBanned(@NotNull Region region, @NotNull OfflinePlayer player) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return isBanned(region.getUniqueId(), player);
    }

    /**
     * Checks if a player is currently being banned by a region.
     *
     * @param regionId the region id
     * @param player the player
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isBanned(long regionId, @NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return isBanned(regionId, player.getUniqueId());
    }

    /**
     * Checks if a player is banned from a region using UUIDs only.
     *
     * @param regionId the region id
     * @param playerId the player id
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isBanned(long regionId, @NotNull UUID playerId) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        return getBansOfRegion(regionId).stream()
                .anyMatch(b -> b.getPlayerId().equals(playerId));
    }

    /**
     * Returns a list of banned players from a region.
     *
     * @param region the region
     * @return the bans of region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<RegionBan> getBansOfRegion(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getBansOfRegion(region.getUniqueId());
    }

    /**
     * Returns a list of banned players from a region.
     *
     * @param regionId the region id
     * @return the bans of region
     */
    public static List<RegionBan> getBansOfRegion(long regionId) {
        return Homestead.BAN_CACHE.getAll().stream()
                .filter(b -> b.getRegionId() == regionId)
                .collect(Collectors.toList());
    }

    /**
     * Returns the number of active bans in the server.
     *
     * @return the ban count
     */
    public static int getBanCount() {
        return Homestead.BAN_CACHE.getAll().size();
    }

    /**
     * Returns the number of active bans in a region.
     *
     * @param region the region
     * @return the ban count
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int getBanCount(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getBanCount(region.getUniqueId());
    }

    /**
     * Returns the number of active bans in a region.
     *
     * @param regionId the region id
     * @return the ban count
     */
    public static int getBanCount(long regionId) {
        return (int) Homestead.BAN_CACHE.getAll().stream()
                .filter(b -> b.getRegionId() == regionId)
                .count();
    }

    /**
     * Returns all regions that a player is currently banned from.
     *
     * @param player the player
     * @return the banned regions
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<Long> getBannedRegions(@NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return getBannedRegions(player.getUniqueId());
    }

    /**
     * Returns all regions that a player is currently banned from.
     *
     * @param playerId the player id
     * @return the banned regions
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<Long> getBannedRegions(@NotNull UUID playerId) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        return Homestead.BAN_CACHE.getAll().stream()
                .filter(b -> b.getPlayerId().equals(playerId))
                .map(RegionBan::getRegionId)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * Checks if a region has any active bans.
     *
     * @param region the region
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean hasActiveBans(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return hasActiveBans(region.getUniqueId());
    }

    /**
     * Checks if a region has any active bans.
     *
     * @param regionId the region id
     * @return the result
     */
    public static boolean hasActiveBans(long regionId) {
        return Homestead.BAN_CACHE.getAll().stream()
                .anyMatch(b -> b.getRegionId() == regionId);
    }

    /**
     * Returns an immutable view of every loaded ban entry.
     *
     * @return the all bans
     */
    public static List<RegionBan> getAllBans() {
        return List.copyOf(Homestead.BAN_CACHE.getAll());
    }

    /**
     * Returns an instance of {@link RegionBan} of a banned player from a region.
     *
     * @param region the region
     * @param player the player
     * @return the banned player
     * @throws IllegalArgumentException if a parameter is null
     */
    public static RegionBan getBannedPlayer(@NotNull Region region, @NotNull OfflinePlayer player) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return getBannedPlayer(region.getUniqueId(), player);
    }

    /**
     * Returns an instance of {@link RegionBan} of a banned player from a region.
     *
     * @param regionId the region id
     * @param player the player
     * @return the banned player
     * @throws IllegalArgumentException if a parameter is null
     */
    public static RegionBan getBannedPlayer(long regionId, @NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return getBannedPlayer(regionId, player.getUniqueId());
    }

    /**
     * Returns an instance of {@link RegionBan} of a banned player from a region using UUIDs only.
     *
     * @param regionId the region id
     * @param playerId the player id
     * @return the banned player
     * @throws IllegalArgumentException if a parameter is null
     */
    public static RegionBan getBannedPlayer(long regionId, @NotNull UUID playerId) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        return getBansOfRegion(regionId).stream()
                .filter(b -> b.getPlayerId().equals(playerId))
                .findFirst()
                .orElse(null);
    }

    /**
     * Returns the ban reason for a player in a region, or {@code null} if not banned.
     *
     * @param region the region
     * @param player the player
     * @return the ban reason
     * @throws IllegalArgumentException if a parameter is null
     */
    public static String getBanReason(@NotNull Region region, @NotNull OfflinePlayer player) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return getBanReason(region.getUniqueId(), player);
    }

    /**
     * Returns the ban reason for a player in a region, or {@code null} if not banned.
     *
     * @param regionId the region id
     * @param player the player
     * @return the ban reason
     * @throws IllegalArgumentException if a parameter is null
     */
    public static String getBanReason(long regionId, @NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        RegionBan ban = getBannedPlayer(regionId, player);
        return ban != null ? ban.getReason() : null;
    }

    /**
     * Returns the timestamp when a player was banned from a region, or {@code 0} if not banned.
     *
     * @param region the region
     * @param player the player
     * @return the ban time
     * @throws IllegalArgumentException if a parameter is null
     */
    public static long getBanTime(@NotNull Region region, @NotNull OfflinePlayer player) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return getBanTime(region.getUniqueId(), player);
    }

    /**
     * Returns the timestamp when a player was banned from a region, or {@code 0} if not banned.
     *
     * @param regionId the region id
     * @param player the player
     * @return the ban time
     * @throws IllegalArgumentException if a parameter is null
     */
    public static long getBanTime(long regionId, @NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        RegionBan ban = getBannedPlayer(regionId, player);
        return ban != null ? ban.getBannedAt() : 0L;
    }

    /**
     * Updates the ban reason for a player without recreating the ban entry.
     *
     * @param region the region
     * @param player the player
     * @param reason the reason
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean updateBanReason(@NotNull Region region, @NotNull OfflinePlayer player, @Nullable String reason) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return updateBanReason(region.getUniqueId(), player, reason);
    }

    /**
     * Updates the ban reason for a player without recreating the ban entry.
     *
     * @param regionId the region id
     * @param player the player
     * @param reason the reason
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean updateBanReason(long regionId, @NotNull OfflinePlayer player, @Nullable String reason) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        RegionBan ban = getBannedPlayer(regionId, player);
        if (ban == null) return false;
        ban.setReason(reason);
        return true;
    }

    /**
     * Returns the most recent bans for a region, sorted newest first.
     *
     * @param region the region
     * @param limit the limit
     * @return the recent bans
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<RegionBan> getRecentBans(@NotNull Region region, int limit) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getRecentBans(region.getUniqueId(), limit);
    }

    /**
     * Returns the most recent bans for a region, sorted newest first.
     *
     * @param regionId the region id
     * @param limit the limit
     * @return the recent bans
     */
    public static List<RegionBan> getRecentBans(long regionId, int limit) {
        return getBansOfRegion(regionId).stream()
                .sorted(Comparator.comparingLong(RegionBan::getBannedAt).reversed())
                .limit(limit)
                .collect(Collectors.toList());
    }

    /**
     * Unban all players from a region.
     *
     * @param region the region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void unbanAllPlayers(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        unbanAllPlayers(region.getUniqueId());
    }

    /**
     * Unban all players from a region.
     *
     * @param regionId the region id
     */
    public static void unbanAllPlayers(long regionId) {
        List<Long> toRemove = Homestead.BAN_CACHE.getAll().stream()
                .filter(b -> b.getRegionId() == regionId)
                .map(RegionBan::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            Homestead.BAN_CACHE.remove(id);
        }
    }

    /**
     * Removes all ban entries whose region no longer exists; a player whose name is not known now may be
     * known again later.
     *
     * @return the result
     */
    public static int cleanupInvalidBans() {
        List<Long> toRemove = new ArrayList<>();

        for (RegionBan ban : Homestead.BAN_CACHE.getAll()) {
            boolean invalidRegion = ban.getRegion() == null;
            if (invalidRegion) {
                toRemove.add(ban.getUniqueId());
            }
        }

        for (Long id : toRemove) {
            Homestead.BAN_CACHE.remove(id);
        }
        return toRemove.size();
    }
}
