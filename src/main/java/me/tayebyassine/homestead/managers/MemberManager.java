package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.listeners.player.PlayerRegionEnterAndExitListener;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.models.RegionMember;
import me.tayebyassine.homestead.models.RegionMember.LinkageType;
import me.tayebyassine.homestead.models.SubArea;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.FlagsFile;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * A utility class that manages {@link RegionMember}.
 */
public final class MemberManager {
    private MemberManager() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Retrieves a member by its unique ID.
     *
     * @param id the member ID
     * @return the {@link RegionMember}, or {@code null} if not found
     */
    public static RegionMember getMember(long id) {
        return Homestead.MEMBER_CACHE.get(id);
    }

    /**
     * Returns an immutable view of every loaded member.
     *
     * @return list of all members
     */
    public static List<RegionMember> getAllMembers() {
        return Homestead.MEMBER_CACHE.getAll();
    }

    /**
     * Add a player as member of a region or a member of a sub-area.
     *
     * @param player    the player
     * @param type      the linkage type from {@link LinkageType}
     * @param linkageId the linkage ID; region ID or sub-area ID
     * @return instance of the new member
     */
    public static RegionMember addMember(OfflinePlayer player, LinkageType type, long linkageId) {
        RegionMember member = new RegionMember(player, type, linkageId);

        switch (type) {
            case REGION -> {
                InviteManager.deleteInvitesOfPlayer(linkageId, player);

                if (getFlagsConfig().allowFlagsOnPlayerTrust()) {
                    member.setPlayerFlags(getFlagsConfig().getAllAllowedPlayerFlagsExcludeDisabledOnes());
                } else {
                    Region region = RegionManager.findRegion(linkageId);

                    if (region != null) member.setPlayerFlags(region.getPlayerFlags());
                }
            }
            case SUBAREA -> {
                if (getFlagsConfig().allowFlagsOnPlayerTrust()) {
                    member.setPlayerFlags(getFlagsConfig().getAllAllowedPlayerFlagsExcludeDisabledOnes());
                } else {
                    SubArea subArea = SubAreaManager.findSubArea(linkageId);

                    if (subArea != null) member.setPlayerFlags(subArea.getPlayerFlags());
                }
            }
        }

        Homestead.MEMBER_CACHE.putOrUpdate(member);

        return member;
    }

    /**
     * Returns the flags configuration file.
     *
     * @return the flags file
     */
    private static FlagsFile getFlagsConfig() {
        return Resources.get(ResourceType.Flags);
    }

    /**
     * Add a player as a member of a region.
     *
     * @param player the player
     * @param region the region
     * @return instance of the new member
     */
    public static RegionMember addMemberToRegion(OfflinePlayer player, Region region) {
        return addMemberToRegion(player, region.getUniqueId());
    }

    /**
     * Add a player as a member of a region.
     *
     * @param player   the player
     * @param regionId the region ID
     * @return instance of the new member
     */
    public static RegionMember addMemberToRegion(OfflinePlayer player, long regionId) {
        return addMember(player, LinkageType.REGION, regionId);
    }

    /**
     * Returns list of members of a region.
     *
     * @param region the region
     * @return list of members of a region
     */
    public static List<RegionMember> getMembersOfRegion(Region region) {
        return getMembersOfRegion(region.getUniqueId());
    }

    /**
     * Returns list of members of a region.
     *
     * @param regionId the region ID
     * @return list of members of a region
     */
    public static List<RegionMember> getMembersOfRegion(long regionId) {
        return Homestead.MEMBER_CACHE.getByRegion(regionId);
    }

    /**
     * Returns the number of members in the server.
     *
     * @return member count
     */
    public static int getMemberCount() {
        return getAllMembers().size();
    }

    /**
     * Returns the number of members in a region.
     *
     * @param region the region
     * @return member count
     */
    public static int getMemberCount(Region region) {
        return getMemberCount(region.getUniqueId());
    }

    /**
     * Returns the number of members in a region.
     *
     * @param regionId the region ID
     * @return member count
     */
    public static int getMemberCount(long regionId) {
        return getMembersOfRegion(regionId).size();
    }

    /**
     * Add a player as a member of a sub-area.
     *
     * @param player  the player
     * @param subArea the sub-area
     * @return instance of the new member
     */
    public static RegionMember addMemberToSubArea(OfflinePlayer player, SubArea subArea) {
        return addMemberToSubArea(player, subArea.getUniqueId());
    }

    /**
     * Add a player as a member of a sub-area.
     *
     * @param player    the player
     * @param subAreaId the sub-area ID
     * @return instance of the new member
     */
    public static RegionMember addMemberToSubArea(OfflinePlayer player, long subAreaId) {
        return addMember(player, LinkageType.SUBAREA, subAreaId);
    }

    /**
     * Returns list of members of a sub-area.
     *
     * @param subArea the sub-area
     * @return list of members of a sub-area
     */
    public static List<RegionMember> getMembersOfSubArea(SubArea subArea) {
        return getMembersOfSubArea(subArea.getUniqueId());
    }

    /**
     * Returns list of members of a sub-area.
     *
     * @param subAreaId the sub-area ID
     * @return list of members of a sub-area
     */
    public static List<RegionMember> getMembersOfSubArea(long subAreaId) {
        return Homestead.MEMBER_CACHE.getAll().stream()
                .filter(m -> m.getSubAreaId() == subAreaId)
                .collect(Collectors.toList());
    }

    /**
     * Returns the number of members in a sub-area.
     *
     * @param subArea the sub-area
     * @return member count
     */
    public static int getSubAreaMemberCount(SubArea subArea) {
        return getSubAreaMemberCount(subArea.getUniqueId());
    }

    /**
     * Returns the number of members in a sub-area.
     *
     * @param subAreaId the sub-area ID
     * @return member count
     */
    public static int getSubAreaMemberCount(long subAreaId) {
        return getMembersOfSubArea(subAreaId).size();
    }

    /**
     * Returns all memberships for a specific player across regions and sub-areas.
     *
     * @param player the player
     * @return list of all member entries
     */
    public static List<RegionMember> getAllMembersOfPlayer(OfflinePlayer player) {
        return getAllMembersOfPlayer(player.getUniqueId());
    }

    /**
     * Returns all memberships for a specific player across regions and sub-areas.
     *
     * @param playerId the player UUID
     * @return list of all member entries
     */
    public static List<RegionMember> getAllMembersOfPlayer(UUID playerId) {
        return Homestead.MEMBER_CACHE.getAll().stream()
                .filter(m -> m.getPlayerId().equals(playerId))
                .collect(Collectors.toList());
    }

    /**
     * Returns all region IDs that a player is a member of.
     *
     * @param player the player
     * @return list of region IDs
     */
    public static List<Long> getRegionsOfPlayer(OfflinePlayer player) {
        return getAllMembersOfPlayer(player).stream()
                .filter(m -> m.getLinkageType() == LinkageType.REGION)
                .map(RegionMember::getRegionId)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * Returns all sub-area IDs that a player is a member of.
     *
     * @param player the player
     * @return list of sub-area IDs
     */
    public static List<Long> getSubAreasOfPlayer(OfflinePlayer player) {
        return getAllMembersOfPlayer(player).stream()
                .filter(m -> m.getLinkageType() == LinkageType.SUBAREA)
                .map(RegionMember::getSubAreaId)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * Returns only online members of a region.
     *
     * @param region the region
     * @return list of online players
     */
    public static List<Player> getOnlineMembers(Region region) {
        return getOnlineMembers(region.getUniqueId());
    }

    /**
     * Returns only online members of a region.
     *
     * @param regionId the region ID
     * @return list of online players
     */
    public static List<Player> getOnlineMembers(long regionId) {
        List<Player> online = new ArrayList<>();
        for (RegionMember member : getMembersOfRegion(regionId)) {
            Player player = Bukkit.getPlayer(member.getPlayerId());
            if (player != null && player.isOnline()) {
                online.add(player);
            }
        }
        return online;
    }

    /**
     * Returns the display names of all members in a region for GUI usage.
     *
     * @param region the region
     * @return list of player names
     */
    public static List<String> getMemberNames(Region region) {
        return getMemberNames(region.getUniqueId());
    }

    /**
     * Returns the display names of all members in a region for GUI usage.
     *
     * @param regionId the region ID
     * @return list of player names
     */
    public static List<String> getMemberNames(long regionId) {
        return getMembersOfRegion(regionId).stream()
                .map(m -> {
                    OfflinePlayer p = m.getPlayer();
                    return p != null ? p.getName() : m.getPlayerId().toString();
                })
                .collect(Collectors.toList());
    }

    /**
     * Remove a member.
     *
     * @param id the member ID
     */
    public static void removeMember(long id) {
        RegionMember member = Homestead.MEMBER_CACHE.get(id);

        Homestead.MEMBER_CACHE.remove(id);

        // What he was let into is judged again.
        if (member != null) {
            SubArea subArea = member.getSubArea();

            PlayerRegionEnterAndExitListener.forget(member.getPlayerId(),
                    subArea != null ? subArea.getRegionId() : member.getRegionId());
        }
    }

    /**
     * Remove a member from a region.
     *
     * @param player the player
     * @param region the region
     */
    public static void removeMemberFromRegion(OfflinePlayer player, Region region) {
        removeMemberFromRegion(player, region.getUniqueId());
    }

    /**
     * Remove a member from a region.
     *
     * @param player   the player
     * @param regionId the region ID
     */
    public static void removeMemberFromRegion(OfflinePlayer player, long regionId) {
        for (RegionMember member : getMembersOfRegion(regionId)) {
            if (member.getPlayerId().equals(player.getUniqueId())) {
                removeMember(member.getUniqueId());
            }
        }

        for (SubArea subArea : SubAreaManager.getSubAreasOfRegion(regionId)) {
            removeMemberFromSubArea(player, subArea.getUniqueId());
        }

        PlayerRegionEnterAndExitListener.forget(player.getUniqueId(), regionId);
    }

    /**
     * Remove a member from a sub-area.
     *
     * @param player  the player
     * @param subArea the sub-area
     */
    public static void removeMemberFromSubArea(OfflinePlayer player, SubArea subArea) {
        removeMemberFromSubArea(player, subArea.getUniqueId());
    }

    /**
     * Remove a member from a sub-area.
     *
     * @param player    the player
     * @param subAreaId the sub-area ID
     */
    public static void removeMemberFromSubArea(OfflinePlayer player, long subAreaId) {
        for (RegionMember member : getMembersOfSubArea(subAreaId)) {
            if (member.getPlayerId().equals(player.getUniqueId())) {
                removeMember(member.getUniqueId());
            }
        }
    }

    /**
     * Removes all members from a region.
     *
     * @param region the region
     * @return the number of members removed
     */
    public static int removeAllMembersOfRegion(Region region) {
        return removeAllMembersOfRegion(region.getUniqueId());
    }

    /**
     * Removes all members from a region.
     *
     * @param regionId the region ID
     * @return the number of members removed
     */
    public static int removeAllMembersOfRegion(long regionId) {
        List<Long> toRemove = getMembersOfRegion(regionId).stream()
                .map(RegionMember::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            removeMember(id);
        }
        return toRemove.size();
    }

    /**
     * Removes all members from a sub-area.
     *
     * @param subArea the sub-area
     * @return the number of members removed
     */
    public static int removeAllMembersOfSubArea(SubArea subArea) {
        return removeAllMembersOfSubArea(subArea.getUniqueId());
    }

    /**
     * Removes all members from a sub-area.
     *
     * @param subAreaId the sub-area ID
     * @return the number of members removed
     */
    public static int removeAllMembersOfSubArea(long subAreaId) {
        List<Long> toRemove = getMembersOfSubArea(subAreaId).stream()
                .map(RegionMember::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            removeMember(id);
        }
        return toRemove.size();
    }

    /**
     * Removes all memberships for a specific player across all regions and sub-areas.
     * Useful for player quit or ban cleanup.
     *
     * @param player the player
     * @return the number of memberships removed
     */
    public static int removeAllMembersOfPlayer(OfflinePlayer player) {
        List<Long> toRemove = getAllMembersOfPlayer(player).stream()
                .map(RegionMember::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            removeMember(id);
        }
        return toRemove.size();
    }

    /**
     * Checks if a player is a member of a region.
     *
     * @param region the region
     * @param player the player
     * @return {@code true} if the player is member, {@code false} otherwise
     */
    public static boolean isMemberOfRegion(Region region, RegionMember player) {
        OfflinePlayer p = player.getPlayer();

        if (p == null) return false;

        return isMemberOfRegion(region.getUniqueId(), p);
    }

    /**
     * Checks if a player is a member of a region.
     *
     * @param region the region
     * @param player the player
     * @return {@code true} if the player is member, {@code false} otherwise
     */
    public static boolean isMemberOfRegion(Region region, OfflinePlayer player) {
        return isMemberOfRegion(region.getUniqueId(), player);
    }

    /**
     * Checks if a player is a member of a region.
     *
     * @param regionId the region ID
     * @param player   the player
     * @return {@code true} if the player is member, {@code false} otherwise
     */
    public static boolean isMemberOfRegion(long regionId, OfflinePlayer player) {
        return isMemberOfRegion(regionId, player.getUniqueId());
    }

    /**
     * Checks if a player is a member of a region.
     *
     * @param regionId the region ID
     * @param playerId the player UUID
     * @return {@code true} if the player is member, {@code false} otherwise
     */
    public static boolean isMemberOfRegion(long regionId, UUID playerId) {
        return Homestead.MEMBER_CACHE.isMember(regionId, playerId);
    }

    /**
     * Checks if a player is a member of any region.
     *
     * @param player the player
     * @return {@code true} if the player is a member of at least one region
     */
    public static boolean isMemberOfAnyRegion(OfflinePlayer player) {
        return !getRegionsOfPlayer(player).isEmpty();
    }

    /**
     * Checks if a player is a member of a sub-area.
     *
     * @param subArea the sub-area
     * @param player  the player
     * @return {@code true} if the player is member, {@code false} otherwise
     */
    public static boolean isMemberOfSubArea(SubArea subArea, RegionMember player) {
        OfflinePlayer p = player.getPlayer();

        if (p == null) return false;

        return isMemberOfSubArea(subArea.getUniqueId(), p);
    }

    /**
     * Checks if a player is a member of a sub-area.
     *
     * @param subArea the sub-area
     * @param player  the player
     * @return {@code true} if the player is member, {@code false} otherwise
     */
    public static boolean isMemberOfSubArea(SubArea subArea, OfflinePlayer player) {
        return isMemberOfSubArea(subArea.getUniqueId(), player);
    }

    /**
     * Checks if a player is a member of a sub-area.
     *
     * @param subAreaId the sub-area ID
     * @param player    the player
     * @return {@code true} if the player is member, {@code false} otherwise
     */
    public static boolean isMemberOfSubArea(long subAreaId, OfflinePlayer player) {
        return getMembersOfSubArea(subAreaId).stream()
                .anyMatch(b -> b.getPlayerId().equals(player.getUniqueId()));
    }

    /**
     * Checks if a player is a member of any sub-area.
     *
     * @param player the player
     * @return {@code true} if the player is a member of at least one sub-area
     */
    public static boolean isMemberOfAnySubArea(OfflinePlayer player) {
        return !getSubAreasOfPlayer(player).isEmpty();
    }


    /**
     * Retrieves the member entry for a specific player in a region.
     *
     * @param region the region
     * @param player the player
     * @return the {@link RegionMember}, or {@code null} if not found
     */
    public static RegionMember getMemberOfRegion(Region region, OfflinePlayer player) {
        return getMemberOfRegion(region.getUniqueId(), player);
    }

    /**
     * Retrieves the member entry for a specific player in a region.
     *
     * @param regionId the region ID
     * @param player   the player
     * @return the {@link RegionMember}, or {@code null} if not found
     */
    public static RegionMember getMemberOfRegion(long regionId, OfflinePlayer player) {
        return getMembersOfRegion(regionId).stream()
                .filter(b -> b.getPlayerId().equals(player.getUniqueId()))
                .findFirst()
                .orElse(null);
    }

    /**
     * Retrieves the member entry for a specific player in a sub-area.
     *
     * @param subArea the sub-area
     * @param player  the player
     * @return the {@link RegionMember}, or {@code null} if not found
     */
    public static RegionMember getMemberOfSubArea(SubArea subArea, OfflinePlayer player) {
        return getMemberOfSubArea(subArea.getUniqueId(), player);
    }

    /**
     * Retrieves the member entry for a specific player in a sub-area.
     *
     * @param subAreaId the sub-area ID
     * @param player    the player
     * @return the {@link RegionMember}, or {@code null} if not found
     */
    public static RegionMember getMemberOfSubArea(long subAreaId, OfflinePlayer player) {
        return getMembersOfSubArea(subAreaId).stream()
                .filter(b -> b.getPlayerId().equals(player.getUniqueId()))
                .findFirst()
                .orElse(null);
    }


    /**
     * Sets the player flags for a member in a region.
     *
     * @param region the region
     * @param player the player
     * @param flags  the new flag bitmask
     * @return {@code true} if the member was found and updated
     */
    public static boolean setPlayerFlags(Region region, OfflinePlayer player, long flags) {
        return setPlayerFlags(region.getUniqueId(), player, flags);
    }

    /**
     * Sets the player flags for a member in a region.
     *
     * @param regionId the region ID
     * @param player   the player
     * @param flags    the new flag bitmask
     * @return {@code true} if the member was found and updated
     */
    public static boolean setPlayerFlags(long regionId, OfflinePlayer player, long flags) {
        RegionMember member = getMemberOfRegion(regionId, player);
        if (member == null) return false;
        member.setPlayerFlags(flags);
        return true;
    }

    /**
     * Sets the control flags for a member in a region.
     *
     * @param region the region
     * @param player the player
     * @param flags  the new flag bitmask
     * @return {@code true} if the member was found and updated
     */
    public static boolean setControlFlags(Region region, OfflinePlayer player, long flags) {
        return setControlFlags(region.getUniqueId(), player, flags);
    }

    /**
     * Sets the control flags for a member in a region.
     *
     * @param regionId the region ID
     * @param player   the player
     * @param flags    the new flag bitmask
     * @return {@code true} if the member was found and updated
     */
    public static boolean setControlFlags(long regionId, OfflinePlayer player, long flags) {
        RegionMember member = getMemberOfRegion(regionId, player);
        if (member == null) return false;
        member.setControlFlags(flags);
        return true;
    }

    /**
     * Checks if a member in a region has a specific player flag set.
     *
     * @param region the region
     * @param player the player
     * @param flag   the flag to check
     * @return {@code true} if the flag is set, {@code false} if member not found or flag not set
     */
    public static boolean hasPlayerFlag(Region region, OfflinePlayer player, long flag) {
        return hasPlayerFlag(region.getUniqueId(), player, flag);
    }

    /**
     * Checks if a member in a region has a specific player flag set.
     *
     * @param regionId the region ID
     * @param player   the player
     * @param flag     the flag to check
     * @return {@code true} if the flag is set, {@code false} if member not found or flag not set
     */
    public static boolean hasPlayerFlag(long regionId, OfflinePlayer player, long flag) {
        RegionMember member = getMemberOfRegion(regionId, player);
        return member != null && (member.getPlayerFlags() & flag) != 0;
    }

    /**
     * Checks if a member in a region has a specific control flag set.
     *
     * @param region the region
     * @param player the player
     * @param flag   the flag to check
     * @return {@code true} if the flag is set, {@code false} if member not found or flag not set
     */
    public static boolean hasControlFlag(Region region, OfflinePlayer player, long flag) {
        return hasControlFlag(region.getUniqueId(), player, flag);
    }

    /**
     * Checks if a member in a region has a specific control flag set.
     *
     * @param regionId the region ID
     * @param player   the player
     * @param flag     the flag to check
     * @return {@code true} if the flag is set, {@code false} if member not found or flag not set
     */
    public static boolean hasControlFlag(long regionId, OfflinePlayer player, long flag) {
        RegionMember member = getMemberOfRegion(regionId, player);
        return member != null && (member.getControlFlags() & flag) != 0;
    }


    /**
     * Removes all member entries with invalid references:<br>
     * - Players whose UUID no longer maps to a known player<br>
     * - Regions that no longer exist (for REGION linkage)<br>
     * - Sub-areas that no longer exist (for SUBAREA linkage)<br>
     *
     * @return number of corrupted members removed
     */
    public static int cleanupInvalidMembers() {
        List<Long> toRemove = new ArrayList<>();

        for (RegionMember member : Homestead.MEMBER_CACHE.getAll()) {
            OfflinePlayer player = member.getPlayer();

            boolean invalidPlayer = player == null || player.getName() == null;

            boolean invalidLinkage = false;
            if (member.getLinkageType() == RegionMember.LinkageType.REGION) {
                invalidLinkage = member.getRegion() == null;
            } else if (member.getLinkageType() == RegionMember.LinkageType.SUBAREA) {
                invalidLinkage = member.getSubArea() == null;
            }

            if (invalidPlayer || invalidLinkage) {
                toRemove.add(member.getUniqueId());
            }
        }

        for (Long id : toRemove) {
            Homestead.MEMBER_CACHE.remove(id);
        }
        return toRemove.size();
    }
}
