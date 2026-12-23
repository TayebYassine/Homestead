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
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Manages {@link RegionMember}.
 */
public final class MemberManager {
    private MemberManager() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Retrieves a member by its unique ID.
     *
     * @param id the id
     * @return the member
     */
    public static RegionMember getMember(long id) {
        return Homestead.MEMBER_CACHE.get(id);
    }

    /**
     * Returns an immutable view of every loaded member.
     *
     * @return the all members
     */
    public static List<RegionMember> getAllMembers() {
        return Homestead.MEMBER_CACHE.getAll();
    }

    /**
     * Adds a player as member of a region or a member of a sub-area.
     *
     * @param player the player
     * @param type the type
     * @param linkageId the linkage id
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static RegionMember addMember(@NotNull OfflinePlayer player, @NotNull LinkageType type, long linkageId) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        if (type == null) {
            throw new IllegalArgumentException("Parameter 'type' must not be null.");
        }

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
     * @return the flags config
     */
    private static FlagsFile getFlagsConfig() {
        return Resources.get(ResourceType.Flags);
    }

    /**
     * Adds a player as a member of a region.
     *
     * @param player the player
     * @param region the region
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static RegionMember addMemberToRegion(@NotNull OfflinePlayer player, @NotNull Region region) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return addMemberToRegion(player, region.getUniqueId());
    }

    /**
     * Adds a player as a member of a region.
     *
     * @param player the player
     * @param regionId the region id
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static RegionMember addMemberToRegion(@NotNull OfflinePlayer player, long regionId) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return addMember(player, LinkageType.REGION, regionId);
    }

    /**
     * Returns the list of members of a region.
     *
     * @param region the region
     * @return the members of region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<RegionMember> getMembersOfRegion(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getMembersOfRegion(region.getUniqueId());
    }

    /**
     * Returns the list of members of a region.
     *
     * @param regionId the region id
     * @return the members of region
     */
    public static List<RegionMember> getMembersOfRegion(long regionId) {
        return Homestead.MEMBER_CACHE.getByRegion(regionId);
    }

    /**
     * Returns the number of members in the server.
     *
     * @return the member count
     */
    public static int getMemberCount() {
        return getAllMembers().size();
    }

    /**
     * Returns the number of members in a region.
     *
     * @param region the region
     * @return the member count
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int getMemberCount(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getMemberCount(region.getUniqueId());
    }

    /**
     * Returns the number of members in a region.
     *
     * @param regionId the region id
     * @return the member count
     */
    public static int getMemberCount(long regionId) {
        return getMembersOfRegion(regionId).size();
    }

    /**
     * Adds a player as a member of a sub-area.
     *
     * @param player the player
     * @param subArea the sub area
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static RegionMember addMemberToSubArea(@NotNull OfflinePlayer player, @NotNull SubArea subArea) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        if (subArea == null) {
            throw new IllegalArgumentException("Parameter 'subArea' must not be null.");
        }

        return addMemberToSubArea(player, subArea.getUniqueId());
    }

    /**
     * Adds a player as a member of a sub-area.
     *
     * @param player the player
     * @param subAreaId the sub area id
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static RegionMember addMemberToSubArea(@NotNull OfflinePlayer player, long subAreaId) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return addMember(player, LinkageType.SUBAREA, subAreaId);
    }

    /**
     * Returns the list of members of a sub-area.
     *
     * @param subArea the sub area
     * @return the members of sub area
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<RegionMember> getMembersOfSubArea(@NotNull SubArea subArea) {
        if (subArea == null) {
            throw new IllegalArgumentException("Parameter 'subArea' must not be null.");
        }

        return getMembersOfSubArea(subArea.getUniqueId());
    }

    /**
     * Returns the list of members of a sub-area.
     *
     * @param subAreaId the sub area id
     * @return the members of sub area
     */
    public static List<RegionMember> getMembersOfSubArea(long subAreaId) {
        return Homestead.MEMBER_CACHE.getAll().stream()
                .filter(m -> m.getSubAreaId() == subAreaId)
                .collect(Collectors.toList());
    }

    /**
     * Returns the number of members in a sub-area.
     *
     * @param subArea the sub area
     * @return the sub area member count
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int getSubAreaMemberCount(@NotNull SubArea subArea) {
        if (subArea == null) {
            throw new IllegalArgumentException("Parameter 'subArea' must not be null.");
        }

        return getSubAreaMemberCount(subArea.getUniqueId());
    }

    /**
     * Returns the number of members in a sub-area.
     *
     * @param subAreaId the sub area id
     * @return the sub area member count
     */
    public static int getSubAreaMemberCount(long subAreaId) {
        return getMembersOfSubArea(subAreaId).size();
    }

    /**
     * Returns all memberships for a specific player across regions and sub-areas.
     *
     * @param player the player
     * @return the all members of player
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<RegionMember> getAllMembersOfPlayer(@NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return getAllMembersOfPlayer(player.getUniqueId());
    }

    /**
     * Returns all memberships for a specific player across regions and sub-areas.
     *
     * @param playerId the player id
     * @return the all members of player
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<RegionMember> getAllMembersOfPlayer(@NotNull UUID playerId) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        return Homestead.MEMBER_CACHE.getAll().stream()
                .filter(m -> m.getPlayerId().equals(playerId))
                .collect(Collectors.toList());
    }

    /**
     * Returns all region IDs that a player is a member of.
     *
     * @param player the player
     * @return the regions of player
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<Long> getRegionsOfPlayer(@NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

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
     * @return the sub areas of player
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<Long> getSubAreasOfPlayer(@NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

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
     * @return the online members
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<Player> getOnlineMembers(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getOnlineMembers(region.getUniqueId());
    }

    /**
     * Returns only online members of a region.
     *
     * @param regionId the region id
     * @return the online members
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
     * @return the member names
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<String> getMemberNames(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getMemberNames(region.getUniqueId());
    }

    /**
     * Returns the display names of all members in a region for GUI usage.
     *
     * @param regionId the region id
     * @return the member names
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
     * Removes a member.
     *
     * @param id the id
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
     * Removes a member from a region.
     *
     * @param player the player
     * @param region the region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void removeMemberFromRegion(@NotNull OfflinePlayer player, @NotNull Region region) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        removeMemberFromRegion(player, region.getUniqueId());
    }

    /**
     * Removes a member from a region.
     *
     * @param player the player
     * @param regionId the region id
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void removeMemberFromRegion(@NotNull OfflinePlayer player, long regionId) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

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
     * Removes a member from a sub-area.
     *
     * @param player the player
     * @param subArea the sub area
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void removeMemberFromSubArea(@NotNull OfflinePlayer player, @NotNull SubArea subArea) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        if (subArea == null) {
            throw new IllegalArgumentException("Parameter 'subArea' must not be null.");
        }

        removeMemberFromSubArea(player, subArea.getUniqueId());
    }

    /**
     * Removes a member from a sub-area.
     *
     * @param player the player
     * @param subAreaId the sub area id
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void removeMemberFromSubArea(@NotNull OfflinePlayer player, long subAreaId) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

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
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int removeAllMembersOfRegion(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return removeAllMembersOfRegion(region.getUniqueId());
    }

    /**
     * Removes all members from a region.
     *
     * @param regionId the region id
     * @return the result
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
     * @param subArea the sub area
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int removeAllMembersOfSubArea(@NotNull SubArea subArea) {
        if (subArea == null) {
            throw new IllegalArgumentException("Parameter 'subArea' must not be null.");
        }

        return removeAllMembersOfSubArea(subArea.getUniqueId());
    }

    /**
     * Removes all members from a sub-area.
     *
     * @param subAreaId the sub area id
     * @return the result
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
     *
     * @param player the player
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int removeAllMembersOfPlayer(@NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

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
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isMemberOfRegion(@NotNull Region region, @NotNull RegionMember player) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        OfflinePlayer p = player.getPlayer();

        if (p == null) return false;

        return isMemberOfRegion(region.getUniqueId(), p);
    }

    /**
     * Checks if a player is a member of a region.
     *
     * @param region the region
     * @param player the player
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isMemberOfRegion(@NotNull Region region, @NotNull OfflinePlayer player) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return isMemberOfRegion(region.getUniqueId(), player);
    }

    /**
     * Checks if a player is a member of a region.
     *
     * @param regionId the region id
     * @param player the player
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isMemberOfRegion(long regionId, @NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return isMemberOfRegion(regionId, player.getUniqueId());
    }

    /**
     * Checks if a player is a member of a region.
     *
     * @param regionId the region id
     * @param playerId the player id
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isMemberOfRegion(long regionId, @NotNull UUID playerId) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        return Homestead.MEMBER_CACHE.isMember(regionId, playerId);
    }

    /**
     * Checks if a player is a member of any region.
     *
     * @param player the player
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isMemberOfAnyRegion(@NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return !getRegionsOfPlayer(player).isEmpty();
    }

    /**
     * Checks if a player is a member of a sub-area.
     *
     * @param subArea the sub area
     * @param player the player
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isMemberOfSubArea(@NotNull SubArea subArea, @NotNull RegionMember player) {
        if (subArea == null) {
            throw new IllegalArgumentException("Parameter 'subArea' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        OfflinePlayer p = player.getPlayer();

        if (p == null) return false;

        return isMemberOfSubArea(subArea.getUniqueId(), p);
    }

    /**
     * Checks if a player is a member of a sub-area.
     *
     * @param subArea the sub area
     * @param player the player
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isMemberOfSubArea(@NotNull SubArea subArea, @NotNull OfflinePlayer player) {
        if (subArea == null) {
            throw new IllegalArgumentException("Parameter 'subArea' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return isMemberOfSubArea(subArea.getUniqueId(), player);
    }

    /**
     * Checks if a player is a member of a sub-area.
     *
     * @param subAreaId the sub area id
     * @param player the player
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isMemberOfSubArea(long subAreaId, @NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return getMembersOfSubArea(subAreaId).stream()
                .anyMatch(b -> b.getPlayerId().equals(player.getUniqueId()));
    }

    /**
     * Checks if a player is a member of any sub-area.
     *
     * @param player the player
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isMemberOfAnySubArea(@NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return !getSubAreasOfPlayer(player).isEmpty();
    }


    /**
     * Retrieves the member entry for a specific player in a region.
     *
     * @param region the region
     * @param player the player
     * @return the member of region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static RegionMember getMemberOfRegion(@NotNull Region region, @NotNull OfflinePlayer player) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return getMemberOfRegion(region.getUniqueId(), player);
    }

    /**
     * Retrieves the member entry for a specific player in a region.
     *
     * @param regionId the region id
     * @param player the player
     * @return the member of region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static RegionMember getMemberOfRegion(long regionId, @NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return getMembersOfRegion(regionId).stream()
                .filter(b -> b.getPlayerId().equals(player.getUniqueId()))
                .findFirst()
                .orElse(null);
    }

    /**
     * Retrieves the member entry for a specific player in a sub-area.
     *
     * @param subArea the sub area
     * @param player the player
     * @return the member of sub area
     * @throws IllegalArgumentException if a parameter is null
     */
    public static RegionMember getMemberOfSubArea(@NotNull SubArea subArea, @NotNull OfflinePlayer player) {
        if (subArea == null) {
            throw new IllegalArgumentException("Parameter 'subArea' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return getMemberOfSubArea(subArea.getUniqueId(), player);
    }

    /**
     * Retrieves the member entry for a specific player in a sub-area.
     *
     * @param subAreaId the sub area id
     * @param player the player
     * @return the member of sub area
     * @throws IllegalArgumentException if a parameter is null
     */
    public static RegionMember getMemberOfSubArea(long subAreaId, @NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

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
     * @param flags the flags
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean setPlayerFlags(@NotNull Region region, @NotNull OfflinePlayer player, long flags) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return setPlayerFlags(region.getUniqueId(), player, flags);
    }

    /**
     * Sets the player flags for a member in a region.
     *
     * @param regionId the region id
     * @param player the player
     * @param flags the flags
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean setPlayerFlags(long regionId, @NotNull OfflinePlayer player, long flags) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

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
     * @param flags the flags
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean setControlFlags(@NotNull Region region, @NotNull OfflinePlayer player, long flags) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return setControlFlags(region.getUniqueId(), player, flags);
    }

    /**
     * Sets the control flags for a member in a region.
     *
     * @param regionId the region id
     * @param player the player
     * @param flags the flags
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean setControlFlags(long regionId, @NotNull OfflinePlayer player, long flags) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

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
     * @param flag the flag
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean hasPlayerFlag(@NotNull Region region, @NotNull OfflinePlayer player, long flag) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return hasPlayerFlag(region.getUniqueId(), player, flag);
    }

    /**
     * Checks if a member in a region has a specific player flag set.
     *
     * @param regionId the region id
     * @param player the player
     * @param flag the flag
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean hasPlayerFlag(long regionId, @NotNull OfflinePlayer player, long flag) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        RegionMember member = getMemberOfRegion(regionId, player);
        return member != null && (member.getPlayerFlags() & flag) != 0;
    }

    /**
     * Checks if a member in a region has a specific control flag set.
     *
     * @param region the region
     * @param player the player
     * @param flag the flag
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean hasControlFlag(@NotNull Region region, @NotNull OfflinePlayer player, long flag) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return hasControlFlag(region.getUniqueId(), player, flag);
    }

    /**
     * Checks if a member in a region has a specific control flag set.
     *
     * @param regionId the region id
     * @param player the player
     * @param flag the flag
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean hasControlFlag(long regionId, @NotNull OfflinePlayer player, long flag) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        RegionMember member = getMemberOfRegion(regionId, player);
        return member != null && (member.getControlFlags() & flag) != 0;
    }


    /**
     * Removes all member entries with invalid references: - Regions that no longer exist (for REGION linkage)
     * - Sub-areas that no longer exist (for SUBAREA linkage). A player whose name is not known now may be
     * known again later.
     *
     * @return the result
     */
    public static int cleanupInvalidMembers() {
        List<Long> toRemove = new ArrayList<>();

        for (RegionMember member : Homestead.MEMBER_CACHE.getAll()) {
            boolean invalidLinkage = false;
            if (member.getLinkageType() == RegionMember.LinkageType.REGION) {
                invalidLinkage = member.getRegion() == null;
            } else if (member.getLinkageType() == RegionMember.LinkageType.SUBAREA) {
                invalidLinkage = member.getSubArea() == null;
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
