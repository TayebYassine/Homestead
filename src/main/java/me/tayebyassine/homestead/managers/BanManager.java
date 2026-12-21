package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.models.RegionBan;
import me.tayebyassine.homestead.models.SubArea;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.Nullable;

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
     */
    public static void banPlayer(Region region, OfflinePlayer player, @Nullable String reason) {
        banPlayer(region.getUniqueId(), player, reason);
    }

    /**
     * Ban a player from accessing to a region.
     */
    public static void banPlayer(long regionId, OfflinePlayer player, @Nullable String reason) {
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
     */
    public static void unbanPlayer(Region region, OfflinePlayer player) {
        unbanPlayer(region.getUniqueId(), player);
    }

    /**
     * Unban a player.
     */
    public static void unbanPlayer(long regionId, OfflinePlayer player) {
        Homestead.BAN_CACHE.getAll().stream()
                .filter(b -> b.getRegionId() == regionId && b.getPlayerId().equals(player.getUniqueId()))
                .findFirst()
                .ifPresent(b -> Homestead.BAN_CACHE.remove(b.getUniqueId()));
    }

    /**
     * Unban a player using raw UUIDs
     * (useful when the player is completely offline and no OfflinePlayer exists).
     */
    public static void unbanPlayer(long regionId, UUID playerId) {
        Homestead.BAN_CACHE.getAll().stream()
                .filter(b -> b.getRegionId() == regionId && b.getPlayerId().equals(playerId))
                .findFirst()
                .ifPresent(b -> Homestead.BAN_CACHE.remove(b.getUniqueId()));
    }

    /**
     * Checks if a player is currently being banned by a region.
     */
    public static boolean isBanned(Region region, OfflinePlayer player) {
        return isBanned(region.getUniqueId(), player);
    }

    /**
     * Checks if a player is currently being banned by a region.
     */
    public static boolean isBanned(long regionId, OfflinePlayer player) {
        return isBanned(regionId, player.getUniqueId());
    }

    /**
     * Checks if a player is banned from a region using UUIDs only.
     */
    public static boolean isBanned(long regionId, UUID playerId) {
        return getBansOfRegion(regionId).stream()
                .anyMatch(b -> b.getPlayerId().equals(playerId));
    }

    /**
     * Returns a list of banned players from a region.
     */
    public static List<RegionBan> getBansOfRegion(Region region) {
        return getBansOfRegion(region.getUniqueId());
    }

    /**
     * Returns a list of banned players from a region.
     */
    public static List<RegionBan> getBansOfRegion(long regionId) {
        return Homestead.BAN_CACHE.getAll().stream()
                .filter(b -> b.getRegionId() == regionId)
                .collect(Collectors.toList());
    }

    /**
     * Returns the number of active bans in the server.
     */
    public static int getBanCount() {
        return Homestead.BAN_CACHE.getAll().size();
    }

    /**
     * Returns the number of active bans in a region.
     */
    public static int getBanCount(Region region) {
        return getBanCount(region.getUniqueId());
    }

    /**
     * Returns the number of active bans in a region.
     */
    public static int getBanCount(long regionId) {
        return (int) Homestead.BAN_CACHE.getAll().stream()
                .filter(b -> b.getRegionId() == regionId)
                .count();
    }

    /**
     * Returns all regions that a player is currently banned from.
     */
    public static List<Long> getBannedRegions(OfflinePlayer player) {
        return getBannedRegions(player.getUniqueId());
    }

    /**
     * Returns all regions that a player is currently banned from.
     */
    public static List<Long> getBannedRegions(UUID playerId) {
        return Homestead.BAN_CACHE.getAll().stream()
                .filter(b -> b.getPlayerId().equals(playerId))
                .map(RegionBan::getRegionId)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * Checks if a region has any active bans.
     */
    public static boolean hasActiveBans(Region region) {
        return hasActiveBans(region.getUniqueId());
    }

    /**
     * Checks if a region has any active bans.
     */
    public static boolean hasActiveBans(long regionId) {
        return Homestead.BAN_CACHE.getAll().stream()
                .anyMatch(b -> b.getRegionId() == regionId);
    }

    /**
     * Returns an immutable view of every loaded ban entry.
     */
    public static List<RegionBan> getAllBans() {
        return List.copyOf(Homestead.BAN_CACHE.getAll());
    }

    /**
     * Returns an instance of {@link RegionBan} of a banned player from a region.
     */
    public static RegionBan getBannedPlayer(Region region, OfflinePlayer player) {
        return getBannedPlayer(region.getUniqueId(), player);
    }

    /**
     * Returns an instance of {@link RegionBan} of a banned player from a region.
     */
    public static RegionBan getBannedPlayer(long regionId, OfflinePlayer player) {
        return getBannedPlayer(regionId, player.getUniqueId());
    }

    /**
     * Returns an instance of {@link RegionBan} of a banned player from a region using UUIDs only.
     */
    public static RegionBan getBannedPlayer(long regionId, UUID playerId) {
        return getBansOfRegion(regionId).stream()
                .filter(b -> b.getPlayerId().equals(playerId))
                .findFirst()
                .orElse(null);
    }

    /**
     * Returns the ban reason for a player in a region, or {@code null} if not banned.
     */
    public static String getBanReason(Region region, OfflinePlayer player) {
        return getBanReason(region.getUniqueId(), player);
    }

    /**
     * Returns the ban reason for a player in a region, or {@code null} if not banned.
     */
    public static String getBanReason(long regionId, OfflinePlayer player) {
        RegionBan ban = getBannedPlayer(regionId, player);
        return ban != null ? ban.getReason() : null;
    }

    /**
     * Returns the timestamp when a player was banned from a region, or {@code 0} if not banned.
     */
    public static long getBanTime(Region region, OfflinePlayer player) {
        return getBanTime(region.getUniqueId(), player);
    }

    /**
     * Returns the timestamp when a player was banned from a region, or {@code 0} if not banned.
     */
    public static long getBanTime(long regionId, OfflinePlayer player) {
        RegionBan ban = getBannedPlayer(regionId, player);
        return ban != null ? ban.getBannedAt() : 0L;
    }

    /**
     * Updates the ban reason for a player without recreating the ban entry.
     */
    public static boolean updateBanReason(Region region, OfflinePlayer player, @Nullable String reason) {
        return updateBanReason(region.getUniqueId(), player, reason);
    }

    /**
     * Updates the ban reason for a player without recreating the ban entry.
     */
    public static boolean updateBanReason(long regionId, OfflinePlayer player, @Nullable String reason) {
        RegionBan ban = getBannedPlayer(regionId, player);
        if (ban == null) return false;
        ban.setReason(reason);
        return true;
    }

    /**
     * Returns the most recent bans for a region, sorted newest first.
     */
    public static List<RegionBan> getRecentBans(Region region, int limit) {
        return getRecentBans(region.getUniqueId(), limit);
    }

    /**
     * Returns the most recent bans for a region, sorted newest first.
     */
    public static List<RegionBan> getRecentBans(long regionId, int limit) {
        return getBansOfRegion(regionId).stream()
                .sorted(Comparator.comparingLong(RegionBan::getBannedAt).reversed())
                .limit(limit)
                .collect(Collectors.toList());
    }

    /**
     * Unban all players from a region.
     */
    public static void unbanAllPlayers(Region region) {
        unbanAllPlayers(region.getUniqueId());
    }

    /**
     * Unban all players from a region.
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
