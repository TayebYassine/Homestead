package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.models.RegionInvite;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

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
     *
     * @param region the region
     * @param player the player
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void invitePlayer(@NotNull Region region, @NotNull OfflinePlayer player) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        invitePlayer(region.getUniqueId(), player);
    }

    /**
     * Invites a player to a region.
     *
     * @param regionId the region id
     * @param player the player
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void invitePlayer(long regionId, @NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        RegionInvite invite = new RegionInvite(regionId, player);
        Homestead.INVITE_CACHE.putOrUpdate(invite);
    }

    /**
     * Returns an invite by ID, or {@code null} if not found.
     *
     * @param id the id
     * @return the invite
     */
    public static RegionInvite getInvite(long id) {
        return Homestead.INVITE_CACHE.get(id);
    }

    /**
     * Returns a player's invite for a region, or {@code null} if not found.
     *
     * @param region the region
     * @param player the player
     * @return the invite
     * @throws IllegalArgumentException if a parameter is null
     */
    public static RegionInvite getInvite(@NotNull Region region, @NotNull OfflinePlayer player) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return getInvite(region.getUniqueId(), player.getUniqueId());
    }

    /**
     * Returns a player's invite for a region, or {@code null} if not found.
     *
     * @param regionId the region id
     * @param playerId the player id
     * @return the invite
     * @throws IllegalArgumentException if a parameter is null
     */
    public static RegionInvite getInvite(long regionId, @NotNull UUID playerId) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        return getInvitesOfRegion(regionId).stream()
                .filter(i -> i.getPlayerId().equals(playerId))
                .findFirst()
                .orElse(null);
    }

    /**
     * Returns all invites for a region.
     *
     * @param region the region
     * @return the invites of region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<RegionInvite> getInvitesOfRegion(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getInvitesOfRegion(region.getUniqueId());
    }

    /**
     * Returns all invites for a region.
     *
     * @param regionId the region id
     * @return the invites of region
     */
    public static List<RegionInvite> getInvitesOfRegion(long regionId) {
        return Homestead.INVITE_CACHE.getAll().stream()
                .filter(i -> i.getRegionId() == regionId)
                .collect(Collectors.toList());
    }

    /**
     * Returns the number of pending invites in the server.
     *
     * @return the invite count
     */
    public static int getInviteCount() {
        return Homestead.INVITE_CACHE.getAll().size();
    }

    /**
     * Returns the number of pending invites for a region.
     *
     * @param region the region
     * @return the invite count
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int getInviteCount(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getInviteCount(region.getUniqueId());
    }

    /**
     * Returns the number of pending invites for a region.
     *
     * @param regionId the region id
     * @return the invite count
     */
    public static int getInviteCount(long regionId) {
        return (int) Homestead.INVITE_CACHE.getAll().stream()
                .filter(i -> i.getRegionId() == regionId)
                .count();
    }

    /**
     * Returns a list of invites that invited a specific player.
     *
     * @param player the player
     * @return the invites of player
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<RegionInvite> getInvitesOfPlayer(@NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return getInvitesOfPlayer(player.getUniqueId());
    }

    /**
     * Returns a list of invites that invited a specific player.
     *
     * @param playerId the player id
     * @return the invites of player
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<RegionInvite> getInvitesOfPlayer(@NotNull UUID playerId) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        return Homestead.INVITE_CACHE.getAll().stream()
                .filter(i -> i.getPlayerId().equals(playerId))
                .collect(Collectors.toList());
    }

    /**
     * Returns the number of pending invites a player has across all regions.
     *
     * @param player the player
     * @return the invite count of player
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int getInviteCountOfPlayer(@NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return getInvitesOfPlayer(player).size();
    }

    /**
     * Returns all unique player UUIDs that have been invited to a region.
     *
     * @param region the region
     * @return the invited players
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<UUID> getInvitedPlayers(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getInvitedPlayers(region.getUniqueId());
    }

    /**
     * Returns all unique player UUIDs that have been invited to a region.
     *
     * @param regionId the region id
     * @return the invited players
     */
    public static List<UUID> getInvitedPlayers(long regionId) {
        return getInvitesOfRegion(regionId).stream()
                .map(RegionInvite::getPlayerId)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * Returns all region IDs that a player has been invited to.
     *
     * @param player the player
     * @return the regions invited to
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<Long> getRegionsInvitedTo(@NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return getRegionsInvitedTo(player.getUniqueId());
    }

    /**
     * Returns all region IDs that a player has been invited to.
     *
     * @param playerId the player id
     * @return the regions invited to
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<Long> getRegionsInvitedTo(@NotNull UUID playerId) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        return getInvitesOfPlayer(playerId).stream()
                .map(RegionInvite::getRegionId)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * Returns the most recent invites for a region, sorted newest first.
     *
     * @param region the region
     * @param limit the limit
     * @return the recent invites
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<RegionInvite> getRecentInvites(@NotNull Region region, int limit) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getRecentInvites(region.getUniqueId(), limit);
    }

    /**
     * Returns the most recent invites for a region, sorted newest first.
     *
     * @param regionId the region id
     * @param limit the limit
     * @return the recent invites
     */
    public static List<RegionInvite> getRecentInvites(long regionId, int limit) {
        return getInvitesOfRegion(regionId).stream()
                .sorted(Comparator.comparingLong(RegionInvite::getInvitedAt).reversed())
                .limit(limit)
                .collect(Collectors.toList());
    }

    /**
     * Deletes a player invitation.
     *
     * @param id the id
     */
    public static void deleteInvite(long id) {
        Homestead.INVITE_CACHE.remove(id);
    }

    /**
     * Deletes all invites created by a region.
     *
     * @param region the region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void deleteInvitesOfRegion(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        deleteInvitesOfRegion(region.getUniqueId());
    }

    /**
     * Deletes all invites created by a region.
     *
     * @param regionId the region id
     */
    public static void deleteInvitesOfRegion(long regionId) {
        for (RegionInvite invite : getInvitesOfRegion(regionId)) {
            deleteInvite(invite.getUniqueId());
        }
    }

    /**
     * Deletes all invites that invited a specific player.
     *
     * @param player the player
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void deleteInvitesOfPlayer(@NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        deleteInvitesOfPlayer(player.getUniqueId());
    }

    /**
     * Deletes all invites that invited a specific player.
     *
     * @param playerId the player id
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void deleteInvitesOfPlayer(@NotNull UUID playerId) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        for (RegionInvite invite : getInvitesOfPlayer(playerId)) {
            deleteInvite(invite.getUniqueId());
        }
    }

    /**
     * Deletes all invites sent by a region that invited a specific player.
     *
     * @param region the region
     * @param player the player
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void deleteInvitesOfPlayer(@NotNull Region region, @NotNull OfflinePlayer player) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        deleteInvitesOfPlayer(region.getUniqueId(), player);
    }

    /**
     * Deletes all invites sent by a region that invited a specific player.
     *
     * @param regionId the region id
     * @param player the player
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void deleteInvitesOfPlayer(long regionId, @NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        for (RegionInvite invite : getInvitesOfPlayer(player)) {
            if (invite.getRegionId() == regionId) {
                deleteInvite(invite.getUniqueId());
            }
        }
    }

    /**
     * Checks if a player is invited by a region.
     *
     * @param region the region
     * @param player the player
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isInvited(@NotNull Region region, @NotNull OfflinePlayer player) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return isInvited(region.getUniqueId(), player);
    }

    /**
     * Checks if a player is invited by a region.
     *
     * @param regionId the region id
     * @param player the player
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isInvited(long regionId, @NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return getInvitesOfRegion(regionId).stream()
                .anyMatch(i -> i.getPlayerId().equals(player.getUniqueId()));
    }

    /**
     * Checks if a player has a pending invite from a region.
     *
     * @param region the region
     * @param player the player
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean hasPendingInvite(@NotNull Region region, @NotNull OfflinePlayer player) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return isInvited(region, player);
    }

    /**
     * Checks if an invitation has expired based on a maximum age in milliseconds.
     *
     * @param invite the invite
     * @param maxAgeMillis the max age millis
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isInviteExpired(@NotNull RegionInvite invite, long maxAgeMillis) {
        if (invite == null) {
            throw new IllegalArgumentException("Parameter 'invite' must not be null.");
        }

        return System.currentTimeMillis() - invite.getInvitedAt() > maxAgeMillis;
    }

    /**
     * Deletes all invites older than the specified maximum age.
     *
     * @param maxAge the max age
     * @return the result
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
     *
     * @return the result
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
     * Removes all invites whose region no longer exists; a player whose name is not known now may be known
     * again later.
     *
     * @return the result
     */
    public static int cleanupInvalidInvites() {
        List<Long> toRemove = new ArrayList<>();

        for (RegionInvite invite : Homestead.INVITE_CACHE.getAll()) {
            boolean invalidRegion = invite.getRegion() == null;
            if (invalidRegion) {
                toRemove.add(invite.getUniqueId());
            }
        }

        for (Long id : toRemove) {
            deleteInvite(id);
        }
        return toRemove.size();
    }
}
