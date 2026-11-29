package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.models.RegionInvite;
import org.bukkit.OfflinePlayer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Manages {@link RegionInvite} entries.
 */
public final class InviteManager {
    private InviteManager() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Invites a player to a region.
     */
    public static void invitePlayer(Region region, OfflinePlayer player) {
        invitePlayer(region.getUniqueId(), player);
    }

    /**
     * Invites a player to a region.
     */
    public static void invitePlayer(long regionId, OfflinePlayer player) {
        RegionInvite invite = new RegionInvite(regionId, player);
        Homestead.INVITE_CACHE.putOrUpdate(invite);
    }

    /**
     * Returns an invite by ID, or {@code null} if not found.
     */
    public static RegionInvite getInvite(long id) {
        return Homestead.INVITE_CACHE.get(id);
    }

    /**
     * Returns a player's invite for a region, or {@code null} if not found.
     */
    public static RegionInvite getInvite(Region region, OfflinePlayer player) {
        return getInvite(region.getUniqueId(), player.getUniqueId());
    }

    /**
     * Returns a player's invite for a region, or {@code null} if not found.
     */
    public static RegionInvite getInvite(long regionId, UUID playerId) {
        return getInvitesOfRegion(regionId).stream()
                .filter(i -> i.getPlayerId().equals(playerId))
                .findFirst()
                .orElse(null);
    }

    /**
     * Returns all invites for a region.
     */
    public static List<RegionInvite> getInvitesOfRegion(Region region) {
        return getInvitesOfRegion(region.getUniqueId());
    }

    /**
     * Returns all invites for a region.
     */
    public static List<RegionInvite> getInvitesOfRegion(long regionId) {
        return Homestead.INVITE_CACHE.getAll().stream()
                .filter(i -> i.getRegionId() == regionId)
                .collect(Collectors.toList());
    }

    /**
     * Returns the number of pending invites in the server.
     */
    public static int getInviteCount() {
        return Homestead.INVITE_CACHE.getAll().size();
    }

    /**
     * Returns the number of pending invites for a region.
     */
    public static int getInviteCount(Region region) {
        return getInviteCount(region.getUniqueId());
    }

    /**
     * Returns the number of pending invites for a region.
     */
    public static int getInviteCount(long regionId) {
        return (int) Homestead.INVITE_CACHE.getAll().stream()
                .filter(i -> i.getRegionId() == regionId)
                .count();
    }

    /**
     * Returns a list of invites that invited a specific player.
     */
    public static List<RegionInvite> getInvitesOfPlayer(OfflinePlayer player) {
        return getInvitesOfPlayer(player.getUniqueId());
    }

    /**
     * Returns a list of invites that invited a specific player.
     */
    public static List<RegionInvite> getInvitesOfPlayer(UUID playerId) {
        return Homestead.INVITE_CACHE.getAll().stream()
                .filter(i -> i.getPlayerId().equals(playerId))
                .collect(Collectors.toList());
    }

    /**
     * Returns the number of pending invites a player has across all regions.
     */
    public static int getInviteCountOfPlayer(OfflinePlayer player) {
        return getInvitesOfPlayer(player).size();
    }

    /**
     * Returns all unique player UUIDs that have been invited to a region.
     */
    public static List<UUID> getInvitedPlayers(Region region) {
        return getInvitedPlayers(region.getUniqueId());
    }

    /**
     * Returns all unique player UUIDs that have been invited to a region.
     */
    public static List<UUID> getInvitedPlayers(long regionId) {
        return getInvitesOfRegion(regionId).stream()
                .map(RegionInvite::getPlayerId)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * Returns all region IDs that a player has been invited to.
     */
    public static List<Long> getRegionsInvitedTo(OfflinePlayer player) {
        return getRegionsInvitedTo(player.getUniqueId());
    }

    /**
     * Returns all region IDs that a player has been invited to.
     */
    public static List<Long> getRegionsInvitedTo(UUID playerId) {
        return getInvitesOfPlayer(playerId).stream()
                .map(RegionInvite::getRegionId)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * Returns the most recent invites for a region, sorted newest first.
     */
    public static List<RegionInvite> getRecentInvites(Region region, int limit) {
        return getRecentInvites(region.getUniqueId(), limit);
    }

    /**
     * Returns the most recent invites for a region, sorted newest first.
     */
    public static List<RegionInvite> getRecentInvites(long regionId, int limit) {
        return getInvitesOfRegion(regionId).stream()
                .sorted(Comparator.comparingLong(RegionInvite::getInvitedAt).reversed())
                .limit(limit)
                .collect(Collectors.toList());
    }

    /**
     * Deletes a player invitation.
     */
    public static void deleteInvite(long id) {
        Homestead.INVITE_CACHE.remove(id);
    }

    /**
     * Deletes all invites created by a region.
     */
    public static void deleteInvitesOfRegion(Region region) {
        deleteInvitesOfRegion(region.getUniqueId());
    }

    /**
     * Deletes all invites created by a region.
     */
    public static void deleteInvitesOfRegion(long regionId) {
        for (RegionInvite invite : getInvitesOfRegion(regionId)) {
            deleteInvite(invite.getUniqueId());
        }
    }

    /**
     * Deletes all invites that invited a specific player.
     */
    public static void deleteInvitesOfPlayer(OfflinePlayer player) {
        deleteInvitesOfPlayer(player.getUniqueId());
    }

    /**
     * Deletes all invites that invited a specific player.
     */
    public static void deleteInvitesOfPlayer(UUID playerId) {
        for (RegionInvite invite : getInvitesOfPlayer(playerId)) {
            deleteInvite(invite.getUniqueId());
        }
    }

    /**
     * Deletes all invites sent by a region that invited a specific player.
     */
    public static void deleteInvitesOfPlayer(Region region, OfflinePlayer player) {
        deleteInvitesOfPlayer(region.getUniqueId(), player);
    }

    /**
     * Deletes all invites sent by a region that invited a specific player.
     */
    public static void deleteInvitesOfPlayer(long regionId, OfflinePlayer player) {
        for (RegionInvite invite : getInvitesOfPlayer(player)) {
            if (invite.getRegionId() == regionId) {
                deleteInvite(invite.getUniqueId());
            }
        }
    }

    /**
     * Checks if a player is invited by a region.
     */
    public static boolean isInvited(Region region, OfflinePlayer player) {
        return isInvited(region.getUniqueId(), player);
    }

    /**
     * Checks if a player is invited by a region.
     */
    public static boolean isInvited(long regionId, OfflinePlayer player) {
        return getInvitesOfRegion(regionId).stream()
                .anyMatch(i -> i.getPlayerId().equals(player.getUniqueId()));
    }

    /**
     * Checks if a player has a pending invite from a region.
     */
    public static boolean hasPendingInvite(Region region, OfflinePlayer player) {
        return isInvited(region, player);
    }

    /**
     * Checks if an invitation has expired based on a maximum age in milliseconds.
     */
    public static boolean isInviteExpired(RegionInvite invite, long maxAgeMillis) {
        return System.currentTimeMillis() - invite.getInvitedAt() > maxAgeMillis;
    }

    /**
     * Deletes all invites older than the specified maximum age.
     */
    public static int deleteExpiredInvites(long maxAge) {
        long now = System.currentTimeMillis();
        List<Long> toRemove = Homestead.INVITE_CACHE.getAll().stream()
                .filter(i -> now - i.getInvitedAt() > maxAge * 1000)
                .map(RegionInvite::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            deleteInvite(id);
        }
        return toRemove.size();
    }

    /**
     * Deletes every invite in the cache.
     */
    public static int deleteAllInvites() {
        List<Long> ids = Homestead.INVITE_CACHE.getAll().stream()
                .map(RegionInvite::getUniqueId)
                .toList();

        for (Long id : ids) {
            deleteInvite(id);
        }
        return ids.size();
    }

    /**
     * Removes all invites with invalid references: - Players whose UUID no longer maps to a known player -
     * Regions that no longer exist.
     */
    public static int cleanupInvalidInvites() {
        List<Long> toRemove = new ArrayList<>();

        for (RegionInvite invite : Homestead.INVITE_CACHE.getAll()) {
            OfflinePlayer player = invite.getPlayer();

            boolean invalidRegion = invite.getRegion() == null;
            boolean invalidPlayer = player == null || player.getName() == null;

            if (invalidRegion || invalidPlayer) {
                toRemove.add(invite.getUniqueId());
            }
        }

        for (Long id : toRemove) {
            deleteInvite(id);
        }
        return toRemove.size();
    }
}
