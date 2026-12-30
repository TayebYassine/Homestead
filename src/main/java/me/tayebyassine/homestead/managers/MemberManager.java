package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.listeners.player.PlayerLandEnterAndExitListener;
import me.tayebyassine.homestead.database.models.Group;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Member;
import me.tayebyassine.homestead.database.models.Member.LinkageType;
import me.tayebyassine.homestead.database.models.SubsetArea;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Manages {@link Member}.
 */
public final class MemberManager {
    private MemberManager() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Retrieves a member by its unique ID.
     *
     * @param id ID of the member.
     * @return Member by its unique ID.
     */
    public static Member getMember(long id) {
        return Homestead.MEMBER_CACHE.get(id);
    }

    /**
     * Returns an immutable view of every loaded member.
     *
     * @return Immutable view of every loaded member.
     */
    public static List<Member> getAllMembers() {
        return Homestead.MEMBER_CACHE.getAll();
    }

    /**
     * Adds a player as member of a land or a member of a subset-area.
     *
     * @param player Player to add.
     * @param type Kind of membership link.
     * @param linkageId ID of the linked land or subset-area.
     * @return Newly added member.
     */
    public static Member addMember(@NotNull OfflinePlayer player, @NotNull LinkageType type, long linkageId) {
        final Member member = new Member(player, type, linkageId);

        Homestead.MEMBER_CACHE.putOrUpdate(member);

        if (type == LinkageType.LAND) {
            InviteManager.deleteInvitesOfPlayer(linkageId, player);

            Group group = GroupManager.getLowestGroup(linkageId);

            if (group != null) {
                member.setGroupId(group.getUniqueId());
            }
        }

        return member;
    }

    /**
     * Adds a player as a member of a land.
     *
     * @param player Player to add.
     * @param land Target land.
     * @return Newly added member.
     */
    public static Member addMemberToLand(@NotNull OfflinePlayer player, @NotNull Land land) {
        return addMemberToLand(player, land.getUniqueId());
    }

    /**
     * Adds a player as a member of a land.
     *
     * @param player Player to add.
     * @param landId ID of the land.
     * @return Newly added member.
     */
    public static Member addMemberToLand(@NotNull OfflinePlayer player, long landId) {
        return addMember(player, LinkageType.LAND, landId);
    }

    /**
     * Returns the list of members of a land.
     *
     * @param land Target land.
     * @return List of members of a land.
     */
    public static List<Member> getMembersOfLand(@NotNull Land land) {
        return getMembersOfLand(land.getUniqueId());
    }

    /**
     * Returns the list of members of a land.
     *
     * @param landId ID of the land.
     * @return List of members of a land.
     */
    public static List<Member> getMembersOfLand(long landId) {
        return Homestead.MEMBER_CACHE.getByLand(landId);
    }

    /**
     * Returns the number of members in the server.
     *
     * @return Number of members in the server.
     */
    public static int getMemberCount() {
        return getAllMembers().size();
    }

    /**
     * Returns the members of a land that belong to a group.
     *
     * @param land Target land.
     * @param group Target group.
     * @return Members of a land that belong to a group.
     */
    public static List<Member> getMembersOfGroup(@NotNull Land land, @NotNull Group group) {
        return getMembersOfLand(land).stream()
                .filter(member -> member.getGroupId() == group.getUniqueId())
                .collect(Collectors.toList());
    }

    /**
     * Returns the number of members in a land.
     *
     * @param land Target land.
     * @return Number of members in a land.
     */
    public static int getMemberCount(@NotNull Land land) {
        return getMemberCount(land.getUniqueId());
    }

    /**
     * Returns the number of members in a land.
     *
     * @param landId ID of the land.
     * @return Number of members in a land.
     */
    public static int getMemberCount(long landId) {
        return getMembersOfLand(landId).size();
    }

    /**
     * Adds a player as a member of a subset-area.
     *
     * @param player Player to add.
     * @param subsetArea Target subset-area.
     * @return Newly added member.
     */
    public static Member addMemberToSubsetArea(@NotNull OfflinePlayer player, @NotNull SubsetArea subsetArea) {
        return addMemberToSubsetArea(player, subsetArea.getUniqueId());
    }

    /**
     * Adds a player as a member of a subset-area.
     *
     * @param player Player to add.
     * @param subsetAreaId ID of the subset-area.
     * @return Newly added member.
     */
    public static Member addMemberToSubsetArea(@NotNull OfflinePlayer player, long subsetAreaId) {
        return addMember(player, LinkageType.SUBSET_AREA, subsetAreaId);
    }

    /**
     * Returns the list of members of a subset-area.
     *
     * @param subsetArea Target subset-area.
     * @return List of members of a subset-area.
     */
    public static List<Member> getMembersOfSubsetArea(@NotNull SubsetArea subsetArea) {
        return getMembersOfSubsetArea(subsetArea.getUniqueId());
    }

    /**
     * Returns the list of members of a subset-area.
     *
     * @param subsetAreaId ID of the subset-area.
     * @return List of members of a subset-area.
     */
    public static List<Member> getMembersOfSubsetArea(long subsetAreaId) {
        return Homestead.MEMBER_CACHE.getAll().stream()
                .filter(m -> m.getSubsetAreaId() == subsetAreaId)
                .collect(Collectors.toList());
    }

    /**
     * Returns the number of members in a subset-area.
     *
     * @param subsetArea Target subset-area.
     * @return Number of members in a subset-area.
     */
    public static int getSubsetAreaMemberCount(@NotNull SubsetArea subsetArea) {
        return getSubsetAreaMemberCount(subsetArea.getUniqueId());
    }

    /**
     * Returns the number of members in a subset-area.
     *
     * @param subsetAreaId ID of the subset-area.
     * @return Number of members in a subset-area.
     */
    public static int getSubsetAreaMemberCount(long subsetAreaId) {
        return getMembersOfSubsetArea(subsetAreaId).size();
    }

    /**
     * Returns all memberships for a specific player across lands and subset-areas.
     *
     * @param player Target player.
     * @return All memberships for a specific player across lands and subset-areas.
     */
    public static List<Member> getAllMembersOfPlayer(@NotNull OfflinePlayer player) {
        return getAllMembersOfPlayer(player.getUniqueId());
    }

    /**
     * Returns all memberships for a specific player across lands and subset-areas.
     *
     * @param playerId UUID of the player.
     * @return All memberships for a specific player across lands and subset-areas.
     */
    public static List<Member> getAllMembersOfPlayer(@NotNull UUID playerId) {
        return Homestead.MEMBER_CACHE.getAll().stream()
                .filter(m -> m.getPlayerId().equals(playerId))
                .collect(Collectors.toList());
    }

    /**
     * Returns all land IDs that a player is a member of.
     *
     * @param player Target player.
     * @return All land IDs that a player is a member of.
     */
    public static List<Long> getLandsOfPlayer(@NotNull OfflinePlayer player) {
        return getAllMembersOfPlayer(player).stream()
                .filter(m -> m.getLinkageType() == LinkageType.LAND)
                .map(Member::getLandId)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * Returns all subset-area IDs that a player is a member of.
     *
     * @param player Target player.
     * @return All subset-area IDs that a player is a member of.
     */
    public static List<Long> getSubsetAreasOfPlayer(@NotNull OfflinePlayer player) {
        return getAllMembersOfPlayer(player).stream()
                .filter(m -> m.getLinkageType() == LinkageType.SUBSET_AREA)
                .map(Member::getSubsetAreaId)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * Returns only online members of a land.
     *
     * @param land Target land.
     * @return Only online members of a land.
     */
    public static List<Player> getOnlineMembers(@NotNull Land land) {
        return getOnlineMembers(land.getUniqueId());
    }

    /**
     * Returns only online members of a land.
     *
     * @param landId ID of the land.
     * @return Only online members of a land.
     */
    public static List<Player> getOnlineMembers(long landId) {
        final List<Player> online = new ArrayList<>();
        for (Member member : getMembersOfLand(landId)) {
            final Player player = Bukkit.getPlayer(member.getPlayerId());
            if (player != null && player.isOnline()) {
                online.add(player);
            }
        }
        return online;
    }

    /**
     * Returns the display names of all members in a land for GUI usage.
     *
     * @param land Target land.
     * @return Display names of all members in a land for GUI usage.
     */
    public static List<String> getMemberNames(@NotNull Land land) {
        return getMemberNames(land.getUniqueId());
    }

    /**
     * Returns the display names of all members in a land for GUI usage.
     *
     * @param landId ID of the land.
     * @return Display names of all members in a land for GUI usage.
     */
    public static List<String> getMemberNames(long landId) {
        return getMembersOfLand(landId).stream()
                .map(m -> {
                    final OfflinePlayer p = m.getPlayer();
                    return p != null ? p.getName() : m.getPlayerId().toString();
                })
                .collect(Collectors.toList());
    }

    /**
     * Removes a member.
     *
     * @param id ID of the member.
     */
    public static void removeMember(long id) {
        final Member member = Homestead.MEMBER_CACHE.get(id);

        Homestead.MEMBER_CACHE.remove(id);

        // What he was let into is judged again.
        if (member != null) {
            final SubsetArea subsetArea = member.getSubsetArea();

            PlayerLandEnterAndExitListener.forget(member.getPlayerId(),
                    subsetArea != null ? subsetArea.getLandId() : member.getLandId());
        }
    }

    /**
     * Removes a member from a land.
     *
     * @param player Player to remove.
     * @param land Land to remove.
     */
    public static void removeMemberFromLand(@NotNull OfflinePlayer player, @NotNull Land land) {
        removeMemberFromLand(player, land.getUniqueId());
    }

    /**
     * Removes a member from a land.
     *
     * @param player Player to remove.
     * @param landId ID of the land.
     */
    public static void removeMemberFromLand(@NotNull OfflinePlayer player, long landId) {
        for (Member member : getMembersOfLand(landId)) {
            if (member.getPlayerId().equals(player.getUniqueId())) {
                removeMember(member.getUniqueId());
            }
        }

        for (SubsetArea subsetArea : SubsetAreaManager.getSubsetAreasOfLand(landId)) {
            removeMemberFromSubsetArea(player, subsetArea.getUniqueId());
        }

        PlayerLandEnterAndExitListener.forget(player.getUniqueId(), landId);
    }

    /**
     * Removes a member from a subset-area.
     *
     * @param player Player to remove.
     * @param subsetArea Subset-area to remove.
     */
    public static void removeMemberFromSubsetArea(@NotNull OfflinePlayer player, @NotNull SubsetArea subsetArea) {
        removeMemberFromSubsetArea(player, subsetArea.getUniqueId());
    }

    /**
     * Removes a member from a subset-area.
     *
     * @param player Player to remove.
     * @param subsetAreaId ID of the subset-area.
     */
    public static void removeMemberFromSubsetArea(@NotNull OfflinePlayer player, long subsetAreaId) {
        for (Member member : getMembersOfSubsetArea(subsetAreaId)) {
            if (member.getPlayerId().equals(player.getUniqueId())) {
                removeMember(member.getUniqueId());
            }
        }
    }

    /**
     * Removes all members from a land.
     *
     * @param land Land to remove.
     * @return Number of removed All members.
     */
    public static int removeAllMembersOfLand(@NotNull Land land) {
        return removeAllMembersOfLand(land.getUniqueId());
    }

    /**
     * Removes all members from a land.
     *
     * @param landId ID of the land.
     * @return Number of removed All members.
     */
    public static int removeAllMembersOfLand(long landId) {
        final List<Long> toRemove = getMembersOfLand(landId).stream()
                .map(Member::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            removeMember(id);
        }
        return toRemove.size();
    }

    /**
     * Removes all members from a subset-area.
     *
     * @param subsetArea Subset-area to remove.
     * @return Number of removed All members.
     */
    public static int removeAllMembersOfSubsetArea(@NotNull SubsetArea subsetArea) {
        return removeAllMembersOfSubsetArea(subsetArea.getUniqueId());
    }

    /**
     * Removes all members from a subset-area.
     *
     * @param subsetAreaId ID of the subset-area.
     * @return Number of removed All members.
     */
    public static int removeAllMembersOfSubsetArea(long subsetAreaId) {
        final List<Long> toRemove = getMembersOfSubsetArea(subsetAreaId).stream()
                .map(Member::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            removeMember(id);
        }
        return toRemove.size();
    }

    /**
     * Removes all memberships for a specific player across all lands and subset-areas.
     *
     * @param player Player to remove.
     * @return Number of removed All memberships.
     */
    public static int removeAllMembersOfPlayer(@NotNull OfflinePlayer player) {
        final List<Long> toRemove = getAllMembersOfPlayer(player).stream()
                .map(Member::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            removeMember(id);
        }
        return toRemove.size();
    }

    /**
     * Moves a land member to the lowest priority group of the land. A member in the lowest group
     * stays there.
     *
     * @param member Target member.
     * @return Whether the member moved to the lowest group.
     */
    public static boolean moveToLowestGroup(@NotNull Member member) {
        if (member.getLinkageType() != LinkageType.LAND) return false;

        final Land land = member.getLand();

        if (land == null) return false;

        final Group lowest = GroupManager.getLowestGroup(land);

        if (lowest == null) return false;
        if (member.getGroupId() == lowest.getUniqueId()) return false;

        member.setGroupId(lowest.getUniqueId());
        return true;
    }

    /**
     * Checks if a player is a member of a land.
     *
     * @param land Target land.
     * @param player Player to check.
     * @return Whether a player is a member of a land.
     */
    public static boolean isMemberOfLand(@NotNull Land land, @NotNull Member player) {
        final OfflinePlayer p = player.getPlayer();

        if (p == null) return false;

        return isMemberOfLand(land.getUniqueId(), p);
    }

    /**
     * Checks if a player is a member of a land.
     *
     * @param land Target land.
     * @param player Player to check.
     * @return Whether a player is a member of a land.
     */
    public static boolean isMemberOfLand(@NotNull Land land, @NotNull OfflinePlayer player) {
        return isMemberOfLand(land.getUniqueId(), player);
    }

    /**
     * Checks if a player is a member of a land.
     *
     * @param landId ID of the land.
     * @param player Player to check.
     * @return Whether a player is a member of a land.
     */
    public static boolean isMemberOfLand(long landId, @NotNull OfflinePlayer player) {
        return isMemberOfLand(landId, player.getUniqueId());
    }

    /**
     * Checks if a player is a member of a land.
     *
     * @param landId ID of the land.
     * @param playerId UUID of the player.
     * @return Whether a player is a member of a land.
     */
    public static boolean isMemberOfLand(long landId, @NotNull UUID playerId) {
        return Homestead.MEMBER_CACHE.isMember(landId, playerId);
    }

    /**
     * Checks if a player is a member of any land.
     *
     * @param player Player to check.
     * @return Whether a player is a member of any land.
     */
    public static boolean isMemberOfAnyLand(@NotNull OfflinePlayer player) {
        return !getLandsOfPlayer(player).isEmpty();
    }

    /**
     * Checks if a player is a member of a subset-area.
     *
     * @param subsetArea Target subset-area.
     * @param player Player to check.
     * @return Whether a player is a member of a subset-area.
     */
    public static boolean isMemberOfSubsetArea(@NotNull SubsetArea subsetArea, @NotNull Member player) {
        final OfflinePlayer p = player.getPlayer();

        if (p == null) return false;

        return isMemberOfSubsetArea(subsetArea.getUniqueId(), p);
    }

    /**
     * Checks if a player is a member of a subset-area.
     *
     * @param subsetArea Target subset-area.
     * @param player Player to check.
     * @return Whether a player is a member of a subset-area.
     */
    public static boolean isMemberOfSubsetArea(@NotNull SubsetArea subsetArea, @NotNull OfflinePlayer player) {
        return isMemberOfSubsetArea(subsetArea.getUniqueId(), player);
    }

    /**
     * Checks if a player is a member of a subset-area.
     *
     * @param subsetAreaId ID of the subset-area.
     * @param player Player to check.
     * @return Whether a player is a member of a subset-area.
     */
    public static boolean isMemberOfSubsetArea(long subsetAreaId, @NotNull OfflinePlayer player) {
        return getMembersOfSubsetArea(subsetAreaId).stream()
                .anyMatch(b -> b.getPlayerId().equals(player.getUniqueId()));
    }

    /**
     * Checks if a player is a member of any subset-area.
     *
     * @param player Player to check.
     * @return Whether a player is a member of any subset-area.
     */
    public static boolean isMemberOfAnySubsetArea(@NotNull OfflinePlayer player) {
        return !getSubsetAreasOfPlayer(player).isEmpty();
    }


    /**
     * Retrieves the member entry for a specific player in a land.
     *
     * @param land Target land.
     * @param player Target player.
     * @return Member entry for a specific player in a land.
     */
    public static Member getMemberOfLand(@NotNull Land land, @NotNull OfflinePlayer player) {
        return getMemberOfLand(land.getUniqueId(), player);
    }

    /**
     * Retrieves the member entry for a specific player in a land.
     *
     * @param landId ID of the land.
     * @param player Target player.
     * @return Member entry for a specific player in a land.
     */
    public static Member getMemberOfLand(long landId, @NotNull OfflinePlayer player) {
        return getMembersOfLand(landId).stream()
                .filter(b -> b.getPlayerId().equals(player.getUniqueId()))
                .findFirst()
                .orElse(null);
    }

    /**
     * Retrieves the member entry for a specific player in a subset-area.
     *
     * @param subsetArea Target subset-area.
     * @param player Target player.
     * @return Member entry for a specific player in a subset-area.
     */
    public static Member getMemberOfSubsetArea(@NotNull SubsetArea subsetArea, @NotNull OfflinePlayer player) {
        return getMemberOfSubsetArea(subsetArea.getUniqueId(), player);
    }

    /**
     * Retrieves the member entry for a specific player in a subset-area.
     *
     * @param subsetAreaId ID of the subset-area.
     * @param player Target player.
     * @return Member entry for a specific player in a subset-area.
     */
    public static Member getMemberOfSubsetArea(long subsetAreaId, @NotNull OfflinePlayer player) {
        return getMembersOfSubsetArea(subsetAreaId).stream()
                .filter(b -> b.getPlayerId().equals(player.getUniqueId()))
                .findFirst()
                .orElse(null);
    }


    /**
     * Sets the player flags for a member in a land.
     *
     * @param land New land.
     * @param player New player.
     * @param flags Combined flag bitmask.
     * @return Whether the update succeeded.
     */
    public static boolean setPlayerFlags(@NotNull Land land, @NotNull OfflinePlayer player, long flags) {
        return setPlayerFlags(land.getUniqueId(), player, flags);
    }

    /**
     * Sets the player flags for a member in a land.
     *
     * @param landId ID of the land.
     * @param player New player.
     * @param flags Combined flag bitmask.
     * @return Whether the update succeeded.
     */
    public static boolean setPlayerFlags(long landId, @NotNull OfflinePlayer player, long flags) {
        final Member member = getMemberOfLand(landId, player);
        if (member == null) return false;

        final Group group = member.getGroup();
        if (group == null) return false;

        group.setPlayerFlags(flags);
        return true;
    }

    /**
     * Sets the control flags for a member in a land.
     *
     * @param land New land.
     * @param player New player.
     * @param flags Combined flag bitmask.
     * @return Whether the update succeeded.
     */
    public static boolean setControlFlags(@NotNull Land land, @NotNull OfflinePlayer player, long flags) {
        return setControlFlags(land.getUniqueId(), player, flags);
    }

    /**
     * Sets the control flags for a member in a land.
     *
     * @param landId ID of the land.
     * @param player New player.
     * @param flags Combined flag bitmask.
     * @return Whether the update succeeded.
     */
    public static boolean setControlFlags(long landId, @NotNull OfflinePlayer player, long flags) {
        final Member member = getMemberOfLand(landId, player);
        if (member == null) return false;

        final Group group = member.getGroup();
        if (group == null) return false;

        group.setControlFlags(flags);
        return true;
    }

    /**
     * Checks if a member in a land has a specific player flag set.
     *
     * @param land Target land.
     * @param player Player to check.
     * @param flag Flag bitmask.
     * @return Whether a member in a land has a specific player flag set.
     */
    public static boolean hasPlayerFlag(@NotNull Land land, @NotNull OfflinePlayer player, long flag) {
        return hasPlayerFlag(land.getUniqueId(), player, flag);
    }

    /**
     * Checks if a member in a land has a specific player flag set.
     *
     * @param landId ID of the land.
     * @param player Player to check.
     * @param flag Flag bitmask.
     * @return Whether a member in a land has a specific player flag set.
     */
    public static boolean hasPlayerFlag(long landId, @NotNull OfflinePlayer player, long flag) {
        final Member member = getMemberOfLand(landId, player);
        if (member == null) return false;

        final Group group = member.getGroup();
        return group != null && (group.getPlayerFlags() & flag) != 0;
    }

    /**
     * Checks if a member in a land has a specific control flag set.
     *
     * @param land Target land.
     * @param player Player to check.
     * @param flag Flag bitmask.
     * @return Whether a member in a land has a specific control flag set.
     */
    public static boolean hasControlFlag(@NotNull Land land, @NotNull OfflinePlayer player, long flag) {
        return hasControlFlag(land.getUniqueId(), player, flag);
    }

    /**
     * Checks if a member in a land has a specific control flag set.
     *
     * @param landId ID of the land.
     * @param player Player to check.
     * @param flag Flag bitmask.
     * @return Whether a member in a land has a specific control flag set.
     */
    public static boolean hasControlFlag(long landId, @NotNull OfflinePlayer player, long flag) {
        final Member member = getMemberOfLand(landId, player);
        if (member == null) return false;

        final Group group = member.getGroup();
        return group != null && (group.getControlFlags() & flag) != 0;
    }


    /**
     * Removes all member entries with invalid references: - Lands that no longer exist (for LAND linkage)
     * - Subset-areas that no longer exist (for SUBSETAREA linkage). A player whose name is not known now may be
     * known again later.
     *
     * @return Number of removed All member entries.
     */
    public static int cleanupInvalidMembers() {
        final List<Long> toRemove = new ArrayList<>();

        for (Member member : Homestead.MEMBER_CACHE.getAll()) {
            boolean invalidLinkage = false;
            if (member.getLinkageType() == Member.LinkageType.LAND) {
                invalidLinkage = member.getLand() == null;
            } else if (member.getLinkageType() == Member.LinkageType.SUBSET_AREA) {
                invalidLinkage = member.getSubsetArea() == null;
            }

            if (invalidLinkage) {
                toRemove.add(member.getUniqueId());
            }
        }

        for (Long id : toRemove) {
            Homestead.MEMBER_CACHE.remove(id);
        }
        return toRemove.size();
    }
}
