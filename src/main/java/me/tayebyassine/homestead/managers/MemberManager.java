package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.listeners.player.PlayerRegionEnterAndExitListener;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.LandMember;
import me.tayebyassine.homestead.database.models.LandMember.LinkageType;
import me.tayebyassine.homestead.database.models.SubsetArea;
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
 * Manages {@link LandMember}.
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
    public static LandMember getMember(long id) {
        return Homestead.LAND_MEMBER_CACHE.get(id);
    }

    /**
     * Returns an immutable view of every loaded member.
     *
     * @return the all members
     */
    public static List<LandMember> getAllMembers() {
        return Homestead.LAND_MEMBER_CACHE.getAll();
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
    public static LandMember addMember(@NotNull OfflinePlayer player, @NotNull LinkageType type, long linkageId) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        if (type == null) {
            throw new IllegalArgumentException("Parameter 'type' must not be null.");
        }

        LandMember member = new LandMember(player, type, linkageId);

        switch (type) {
            case LAND -> {
                InviteManager.deleteInvitesOfPlayer(linkageId, player);

                if (getFlagsConfig().allowFlagsOnPlayerTrust()) {
                    member.setPlayerFlags(getFlagsConfig().getAllAllowedPlayerFlagsExcludeDisabledOnes());
                } else {
                    Land region = RegionManager.findRegion(linkageId);

                    if (region != null) member.setPlayerFlags(region.getPlayerFlags());
                }
            }
            case SUBSET_AREA -> {
                if (getFlagsConfig().allowFlagsOnPlayerTrust()) {
                    member.setPlayerFlags(getFlagsConfig().getAllAllowedPlayerFlagsExcludeDisabledOnes());
                } else {
                    SubsetArea subArea = SubAreaManager.findSubArea(linkageId);

                    if (subArea != null) member.setPlayerFlags(subArea.getPlayerFlags());
                }
            }
        }

        Homestead.LAND_MEMBER_CACHE.putOrUpdate(member);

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
    public static LandMember addMemberToRegion(@NotNull OfflinePlayer player, @NotNull Land region) {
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
     * @param landId the region id
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static LandMember addMemberToRegion(@NotNull OfflinePlayer player, long landId) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return addMember(player, LinkageType.LAND, landId);
    }

    /**
     * Returns the list of members of a region.
     *
     * @param region the region
     * @return the members of region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<LandMember> getMembersOfRegion(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getMembersOfRegion(region.getUniqueId());
    }

    /**
     * Returns the list of members of a region.
     *
     * @param landId the region id
     * @return the members of region
     */
    public static List<LandMember> getMembersOfRegion(long landId) {
        return Homestead.LAND_MEMBER_CACHE.getByLand(landId);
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
    public static int getMemberCount(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getMemberCount(region.getUniqueId());
    }

    /**
     * Returns the number of members in a region.
     *
     * @param landId the region id
     * @return the member count
     */
    public static int getMemberCount(long landId) {
        return getMembersOfRegion(landId).size();
    }

    /**
     * Adds a player as a member of a sub-area.
     *
     * @param player the player
     * @param subArea the sub area
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static LandMember addMemberToSubArea(@NotNull OfflinePlayer player, @NotNull SubsetArea subArea) {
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
     * @param subsetAreaId the sub area id
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static LandMember addMemberToSubArea(@NotNull OfflinePlayer player, long subsetAreaId) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return addMember(player, LinkageType.SUBSET_AREA, subsetAreaId);
    }

    /**
     * Returns the list of members of a sub-area.
     *
     * @param subArea the sub area
     * @return the members of sub area
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<LandMember> getMembersOfSubArea(@NotNull SubsetArea subArea) {
        if (subArea == null) {
            throw new IllegalArgumentException("Parameter 'subArea' must not be null.");
        }

        return getMembersOfSubArea(subArea.getUniqueId());
    }

    /**
     * Returns the list of members of a sub-area.
     *
     * @param subsetAreaId the sub area id
     * @return the members of sub area
     */
    public static List<LandMember> getMembersOfSubArea(long subsetAreaId) {
        return Homestead.LAND_MEMBER_CACHE.getAll().stream()
                .filter(m -> m.getSubsetAreaId() == subsetAreaId)
                .collect(Collectors.toList());
    }

    /**
     * Returns the number of members in a sub-area.
     *
     * @param subArea the sub area
     * @return the sub area member count
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int getSubAreaMemberCount(@NotNull SubsetArea subArea) {
        if (subArea == null) {
            throw new IllegalArgumentException("Parameter 'subArea' must not be null.");
        }

        return getSubAreaMemberCount(subArea.getUniqueId());
    }

    /**
     * Returns the number of members in a sub-area.
     *
     * @param subsetAreaId the sub area id
     * @return the sub area member count
     */
    public static int getSubAreaMemberCount(long subsetAreaId) {
        return getMembersOfSubArea(subsetAreaId).size();
    }

    /**
     * Returns all memberships for a specific player across regions and sub-areas.
     *
     * @param player the player
     * @return the all members of player
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<LandMember> getAllMembersOfPlayer(@NotNull OfflinePlayer player) {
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
    public static List<LandMember> getAllMembersOfPlayer(@NotNull UUID playerId) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        return Homestead.LAND_MEMBER_CACHE.getAll().stream()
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
                .filter(m -> m.getLinkageType() == LinkageType.LAND)
                .map(LandMember::getLandId)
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
                .filter(m -> m.getLinkageType() == LinkageType.SUBSET_AREA)
                .map(LandMember::getSubsetAreaId)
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
    public static List<Player> getOnlineMembers(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getOnlineMembers(region.getUniqueId());
    }

    /**
     * Returns only online members of a region.
     *
     * @param landId the region id
     * @return the online members
     */
    public static List<Player> getOnlineMembers(long landId) {
        List<Player> online = new ArrayList<>();
        for (LandMember member : getMembersOfRegion(landId)) {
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
    public static List<String> getMemberNames(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getMemberNames(region.getUniqueId());
    }

    /**
     * Returns the display names of all members in a region for GUI usage.
     *
     * @param landId the region id
     * @return the member names
     */
    public static List<String> getMemberNames(long landId) {
        return getMembersOfRegion(landId).stream()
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
        LandMember member = Homestead.LAND_MEMBER_CACHE.get(id);

        Homestead.LAND_MEMBER_CACHE.remove(id);

        // What he was let into is judged again.
        if (member != null) {
            SubsetArea subArea = member.getSubsetArea();

            PlayerRegionEnterAndExitListener.forget(member.getPlayerId(),
                    subArea != null ? subArea.getLandId() : member.getLandId());
        }
    }

    /**
     * Removes a member from a region.
     *
     * @param player the player
     * @param region the region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void removeMemberFromRegion(@NotNull OfflinePlayer player, @NotNull Land region) {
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
     * @param landId the region id
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void removeMemberFromRegion(@NotNull OfflinePlayer player, long landId) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        for (LandMember member : getMembersOfRegion(landId)) {
            if (member.getPlayerId().equals(player.getUniqueId())) {
                removeMember(member.getUniqueId());
            }
        }

        for (SubsetArea subArea : SubAreaManager.getSubAreasOfRegion(landId)) {
            removeMemberFromSubArea(player, subArea.getUniqueId());
        }

        PlayerRegionEnterAndExitListener.forget(player.getUniqueId(), landId);
    }

    /**
     * Removes a member from a sub-area.
     *
     * @param player the player
     * @param subArea the sub area
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void removeMemberFromSubArea(@NotNull OfflinePlayer player, @NotNull SubsetArea subArea) {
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
     * @param subsetAreaId the sub area id
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void removeMemberFromSubArea(@NotNull OfflinePlayer player, long subsetAreaId) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        for (LandMember member : getMembersOfSubArea(subsetAreaId)) {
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
    public static int removeAllMembersOfRegion(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return removeAllMembersOfRegion(region.getUniqueId());
    }

    /**
     * Removes all members from a region.
     *
     * @param landId the region id
     * @return the result
     */
    public static int removeAllMembersOfRegion(long landId) {
        List<Long> toRemove = getMembersOfRegion(landId).stream()
                .map(LandMember::getUniqueId)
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
    public static int removeAllMembersOfSubArea(@NotNull SubsetArea subArea) {
        if (subArea == null) {
            throw new IllegalArgumentException("Parameter 'subArea' must not be null.");
        }

        return removeAllMembersOfSubArea(subArea.getUniqueId());
    }

    /**
     * Removes all members from a sub-area.
     *
     * @param subsetAreaId the sub area id
     * @return the result
     */
    public static int removeAllMembersOfSubArea(long subsetAreaId) {
        List<Long> toRemove = getMembersOfSubArea(subsetAreaId).stream()
                .map(LandMember::getUniqueId)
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
                .map(LandMember::getUniqueId)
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
    public static boolean isMemberOfRegion(@NotNull Land region, @NotNull LandMember player) {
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
    public static boolean isMemberOfRegion(@NotNull Land region, @NotNull OfflinePlayer player) {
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
     * @param landId the region id
     * @param player the player
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isMemberOfRegion(long landId, @NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return isMemberOfRegion(landId, player.getUniqueId());
    }

    /**
     * Checks if a player is a member of a region.
     *
     * @param landId the region id
     * @param playerId the player id
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isMemberOfRegion(long landId, @NotNull UUID playerId) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        return Homestead.LAND_MEMBER_CACHE.isMember(landId, playerId);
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
    public static boolean isMemberOfSubArea(@NotNull SubsetArea subArea, @NotNull LandMember player) {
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
    public static boolean isMemberOfSubArea(@NotNull SubsetArea subArea, @NotNull OfflinePlayer player) {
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
     * @param subsetAreaId the sub area id
     * @param player the player
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isMemberOfSubArea(long subsetAreaId, @NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return getMembersOfSubArea(subsetAreaId).stream()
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
    public static LandMember getMemberOfRegion(@NotNull Land region, @NotNull OfflinePlayer player) {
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
     * @param landId the region id
     * @param player the player
     * @return the member of region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static LandMember getMemberOfRegion(long landId, @NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return getMembersOfRegion(landId).stream()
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
    public static LandMember getMemberOfSubArea(@NotNull SubsetArea subArea, @NotNull OfflinePlayer player) {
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
     * @param subsetAreaId the sub area id
     * @param player the player
     * @return the member of sub area
     * @throws IllegalArgumentException if a parameter is null
     */
    public static LandMember getMemberOfSubArea(long subsetAreaId, @NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return getMembersOfSubArea(subsetAreaId).stream()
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
    public static boolean setPlayerFlags(@NotNull Land region, @NotNull OfflinePlayer player, long flags) {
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
     * @param landId the region id
     * @param player the player
     * @param flags the flags
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean setPlayerFlags(long landId, @NotNull OfflinePlayer player, long flags) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        LandMember member = getMemberOfRegion(landId, player);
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
    public static boolean setControlFlags(@NotNull Land region, @NotNull OfflinePlayer player, long flags) {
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
     * @param landId the region id
     * @param player the player
     * @param flags the flags
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean setControlFlags(long landId, @NotNull OfflinePlayer player, long flags) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        LandMember member = getMemberOfRegion(landId, player);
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
    public static boolean hasPlayerFlag(@NotNull Land region, @NotNull OfflinePlayer player, long flag) {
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
     * @param landId the region id
     * @param player the player
     * @param flag the flag
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean hasPlayerFlag(long landId, @NotNull OfflinePlayer player, long flag) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        LandMember member = getMemberOfRegion(landId, player);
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
    public static boolean hasControlFlag(@NotNull Land region, @NotNull OfflinePlayer player, long flag) {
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
     * @param landId the region id
     * @param player the player
     * @param flag the flag
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean hasControlFlag(long landId, @NotNull OfflinePlayer player, long flag) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        LandMember member = getMemberOfRegion(landId, player);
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

        for (LandMember member : Homestead.LAND_MEMBER_CACHE.getAll()) {
            boolean invalidLinkage = false;
            if (member.getLinkageType() == LandMember.LinkageType.LAND) {
                invalidLinkage = member.getLand() == null;
            } else if (member.getLinkageType() == LandMember.LinkageType.SUBSET_AREA) {
                invalidLinkage = member.getSubsetArea() == null;
            }

            if (invalidLinkage) {
                toRemove.add(member.getUniqueId());
            }
        }

        for (Long id : toRemove) {
            Homestead.LAND_MEMBER_CACHE.remove(id);
        }
        return toRemove.size();
    }
}
