package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Invite;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Manages {@link Invite} entries.
 */
public final class InviteManager {
    private InviteManager() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Invites a player to a land.
     *
     * @param land Target land.
     * @param player Player to add.
     */
    public static void invitePlayer(@NotNull Land land, @NotNull OfflinePlayer player) {
        invitePlayer(land.getUniqueId(), player);
    }

    /**
     * Invites a player to a land.
     *
     * @param landId ID of the land.
     * @param player Player to add.
     */
    public static void invitePlayer(long landId, @NotNull OfflinePlayer player) {
        final Invite invite = new Invite(landId, player);
        Homestead.INVITE_CACHE.putOrUpdate(invite);
    }

    /**
     * Returns an invitation by ID, or {@code null} if not found.
     *
     * @param id ID of the invite.
     * @return Invitation by ID, or {@code null} if not found.
     */
    @Nullable
    public static Invite getInvite(long id) {
        return Homestead.INVITE_CACHE.get(id);
    }

    /**
     * Returns a player's invite for a land, or {@code null} if not found.
     *
     * @param land Target land.
     * @param player Target player.
     * @return Player's invite for a land, or {@code null} if not found.
     */
    @Nullable
    public static Invite getInvite(@NotNull Land land, @NotNull OfflinePlayer player) {
        return getInvite(land.getUniqueId(), player.getUniqueId());
    }

    /**
     * Returns a player's invite for a land, or {@code null} if not found.
     *
     * @param landId ID of the land.
     * @param playerId UUID of the player.
     * @return Player's invite for a land, or {@code null} if not found.
     */
    @Nullable
    public static Invite getInvite(long landId, @NotNull UUID playerId) {
        return getInvitesOfLand(landId).stream()
                .filter(i -> i.getPlayerId().equals(playerId))
                .findFirst()
                .orElse(null);
    }

    /**
     * Returns all invites for a land.
     *
     * @param land Target land.
     * @return All invites for a land.
     */
    public static List<Invite> getInvitesOfLand(@NotNull Land land) {
        return getInvitesOfLand(land.getUniqueId());
    }

    /**
     * Returns all invites for a land.
     *
     * @param landId ID of the land.
     * @return All invites for a land.
     */
    public static List<Invite> getInvitesOfLand(long landId) {
        return Homestead.INVITE_CACHE.getAll().stream()
                .filter(i -> i.getLandId() == landId)
                .collect(Collectors.toList());
    }

    /**
     * Returns the number of pending invites in the server.
     *
     * @return Number of pending invites in the server.
     */
    public static int getInviteCount() {
        return Homestead.INVITE_CACHE.getAll().size();
    }

    /**
     * Returns the number of pending invites for a land.
     *
     * @param land Target land.
     * @return Number of pending invites for a land.
     */
    public static int getInviteCount(@NotNull Land land) {
        return getInviteCount(land.getUniqueId());
    }

    /**
     * Returns the number of pending invites for a land.
     *
     * @param landId ID of the land.
     * @return Number of pending invites for a land.
     */
    public static int getInviteCount(long landId) {
        return (int) Homestead.INVITE_CACHE.getAll().stream()
                .filter(i -> i.getLandId() == landId)
                .count();
    }

    /**
     * Returns a list of invites that invited a specific player.
     *
     * @param player Target player.
     * @return List of invites that invited a specific player.
     */
    public static List<Invite> getInvitesOfPlayer(@NotNull OfflinePlayer player) {
        return getInvitesOfPlayer(player.getUniqueId());
    }

    /**
     * Returns a list of invites that invited a specific player.
     *
     * @param playerId UUID of the player.
     * @return List of invites that invited a specific player.
     */
    public static List<Invite> getInvitesOfPlayer(@NotNull UUID playerId) {
        return Homestead.INVITE_CACHE.getAll().stream()
                .filter(i -> i.getPlayerId().equals(playerId))
                .collect(Collectors.toList());
    }

    /**
     * Returns the number of pending invites a player has across all lands.
     *
     * @param player Target player.
     * @return Number of pending invites a player has across all lands.
     */
    public static int getInviteCountOfPlayer(@NotNull OfflinePlayer player) {
        return getInvitesOfPlayer(player).size();
    }

    /**
     * Returns all unique player UUIDs that have been invited to a land.
     *
     * @param land Target land.
     * @return All unique player UUIDs that have been invited to a land.
     */
    public static List<UUID> getInvitedPlayers(@NotNull Land land) {
        return getInvitedPlayers(land.getUniqueId());
    }

    /**
     * Returns all unique player UUIDs that have been invited to a land.
     *
     * @param landId ID of the land.
     * @return All unique player UUIDs that have been invited to a land.
     */
    public static List<UUID> getInvitedPlayers(long landId) {
        return getInvitesOfLand(landId).stream()
                .map(Invite::getPlayerId)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * Returns all land IDs that a player has been invited to.
     *
     * @param player Target player.
     * @return All land IDs that a player has been invited to.
     */
    public static List<Long> getLandsInvitedTo(@NotNull OfflinePlayer player) {
        return getLandsInvitedTo(player.getUniqueId());
    }

    /**
     * Returns all land IDs that a player has been invited to.
     *
     * @param playerId UUID of the player.
     * @return All land IDs that a player has been invited to.
     */
    public static List<Long> getLandsInvitedTo(@NotNull UUID playerId) {
        return getInvitesOfPlayer(playerId).stream()
                .map(Invite::getLandId)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * Returns the most recent invites for a land, sorted newest first.
     *
     * @param land Target land.
     * @param limit Maximum number of entries to return.
     * @return Most recent invites for a land, sorted newest first.
     */
    public static List<Invite> getRecentInvites(@NotNull Land land, int limit) {
        return getRecentInvites(land.getUniqueId(), limit);
    }

    /**
     * Returns the most recent invites for a land, sorted newest first.
     *
     * @param landId ID of the land.
     * @param limit Maximum number of entries to return.
     * @return Most recent invites for a land, sorted newest first.
     */
    public static List<Invite> getRecentInvites(long landId, int limit) {
        return getInvitesOfLand(landId).stream()
                .sorted(Comparator.comparingLong(Invite::getInvitedAt).reversed())
                .limit(limit)
                .collect(Collectors.toList());
    }

    /**
     * Deletes a player invitation.
     *
     * @param id ID of the invite.
     */
    public static void deleteInvite(long id) {
        Homestead.INVITE_CACHE.remove(id);
    }

    /**
     * Deletes all invites created by a land.
     *
     * @param land Land to remove.
     */
    public static void deleteInvitesOfLand(@NotNull Land land) {
        deleteInvitesOfLand(land.getUniqueId());
    }

    /**
     * Deletes all invites created by a land.
     *
     * @param landId ID of the land.
     */
    public static void deleteInvitesOfLand(long landId) {
        for (Invite invite : getInvitesOfLand(landId)) {
            deleteInvite(invite.getUniqueId());
        }
    }

    /**
     * Deletes all invites that invited a specific player.
     *
     * @param player Target player.
     */
    public static void deleteInvitesOfPlayer(@NotNull OfflinePlayer player) {
        deleteInvitesOfPlayer(player.getUniqueId());
    }

    /**
     * Deletes all invites that invited a specific player.
     *
     * @param playerId UUID of the player.
     */
    public static void deleteInvitesOfPlayer(@NotNull UUID playerId) {
        for (Invite invite : getInvitesOfPlayer(playerId)) {
            deleteInvite(invite.getUniqueId());
        }
    }

    /**
     * Deletes all invites sent by a land that invited a specific player.
     *
     * @param land Land to remove.
     * @param player Target player.
     */
    public static void deleteInvitesOfPlayer(@NotNull Land land, @NotNull OfflinePlayer player) {
        deleteInvitesOfPlayer(land.getUniqueId(), player);
    }

    /**
     * Deletes all invites sent by a land that invited a specific player.
     *
     * @param landId ID of the land.
     * @param player Target player.
     */
    public static void deleteInvitesOfPlayer(long landId, @NotNull OfflinePlayer player) {
        for (Invite invite : getInvitesOfPlayer(player)) {
            if (invite.getLandId() == landId) {
                deleteInvite(invite.getUniqueId());
            }
        }
    }

    /**
     * Checks if a player is invited by a land.
     *
     * @param land Target land.
     * @param player Player to check.
     * @return Whether a player is invited by a land.
     */
    public static boolean isInvited(@NotNull Land land, @NotNull OfflinePlayer player) {
        return isInvited(land.getUniqueId(), player);
    }

    /**
     * Checks if a player is invited by a land.
     *
     * @param landId ID of the land.
     * @param player Player to check.
     * @return Whether a player is invited by a land.
     */
    public static boolean isInvited(long landId, @NotNull OfflinePlayer player) {
        return getInvitesOfLand(landId).stream()
                .anyMatch(i -> i.getPlayerId().equals(player.getUniqueId()));
    }

    /**
     * Checks if a player has a pending invite from a land.
     *
     * @param land Target land.
     * @param player Player to check.
     * @return Whether a player has a pending invite from a land.
     */
    public static boolean hasPendingInvite(@NotNull Land land, @NotNull OfflinePlayer player) {
        return isInvited(land, player);
    }

    /**
     * Checks if an invitation has expired based on a maximum age in milliseconds.
     *
     * @param invite Target invite.
     * @param maxAgeMillis Maximum age in milliseconds.
     * @return Whether an invitation has expired based on a maximum age in milliseconds.
     */
    public static boolean isInviteExpired(@NotNull Invite invite, long maxAgeMillis) {
        return System.currentTimeMillis() - invite.getInvitedAt() > maxAgeMillis;
    }

    /**
     * Deletes all invites older than the specified maximum age.
     *
     * @param maxAge Maximum age.
     * @return Number of deleted All invites older than the specified maximum ages.
     */
    public static int deleteExpiredInvites(long maxAge) {
        final long now = System.currentTimeMillis();
        final List<Long> toRemove = Homestead.INVITE_CACHE.getAll().stream()
                .filter(i -> now - i.getInvitedAt() > maxAge * 1000)
                .map(Invite::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            deleteInvite(id);
        }
        return toRemove.size();
    }

    /**
     * Deletes every invite in the cache.
     *
     * @return Number of deleted Every invites.
     */
    public static int deleteAllInvites() {
        final List<Long> ids = Homestead.INVITE_CACHE.getAll().stream()
                .map(Invite::getUniqueId)
                .toList();

        for (Long id : ids) {
            deleteInvite(id);
        }
        return ids.size();
    }

    /**
     * Removes all invites whose land no longer exists; a player whose name is not known now may be known
     * again later.
     *
     * @return Number of removed All invites whose land no longer exists; a player whose name is not known now may be known again laters.
     */
    public static int cleanupInvalidInvites() {
        final List<Long> toRemove = new ArrayList<>();

        for (Invite invite : Homestead.INVITE_CACHE.getAll()) {
            final boolean invalidLand = invite.getLand() == null;
            if (invalidLand) {
                toRemove.add(invite.getUniqueId());
            }
        }

        for (Long id : toRemove) {
            deleteInvite(id);
        }
        return toRemove.size();
    }
}
