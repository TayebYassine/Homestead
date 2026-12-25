package me.tayebyassine.homestead.database.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.SubsetAreaManager;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * A player's membership in a land or subset area. Each member points to a group of its land, and
 * that group holds the permissions.
 */
public final class Member {
    private static final Homestead INSTANCE = Homestead.getInstance();

    private final long id;
    private final LinkageType linkageType;
    private volatile UUID playerId;
    private volatile long landId = -1L;
    private long subsetAreaId = -1L;
    private long groupId = -1L;
    private long playerFlags = 0L;
    private long controlFlags = 0L;
    private long joinedAt;
    private long taxesAt;

    /**
     * Creates a member from a Bukkit player without a group.
     *
     * @param player Target player.
     * @param type Kind of membership link.
     * @param linkageId ID of the linked land or subset-area.
     */
    public Member(@NotNull OfflinePlayer player, @NotNull LinkageType type, long linkageId) {
        this(player.getUniqueId(), type, linkageId, -1L);
    }

    /**
     * Creates a member from a Bukkit player with a group.
     *
     * @param player Target player.
     * @param type Kind of membership link.
     * @param linkageId ID of the linked land or subset-area.
     * @param groupId ID of the group.
     */
    public Member(@NotNull OfflinePlayer player, @NotNull LinkageType type, long linkageId, long groupId) {
        this(player.getUniqueId(), type, linkageId, groupId);
    }

    /**
     * Creates a member with a generated snowflake ID.
     *
     * @param playerId UUID of the player.
     * @param type Kind of membership link.
     * @param linkageId ID of the linked land or subset-area.
     */
    public Member(@NotNull UUID playerId, @NotNull LinkageType type, long linkageId) {
        this(playerId, type, linkageId, -1L);
    }

    /**
     * Creates a member with a generated snowflake ID and a group.
     *
     * @param playerId UUID of the player.
     * @param type Kind of membership link.
     * @param linkageId ID of the linked land or subset-area.
     * @param groupId ID of the group.
     */
    public Member(@NotNull UUID playerId, @NotNull LinkageType type, long linkageId, long groupId) {
        this.id = Homestead.getSnowflake().nextId();
        this.playerId = playerId;
        this.linkageType = type;

        switch (linkageType) {
            case LAND -> this.landId = linkageId;
            case SUBSET_AREA -> this.subsetAreaId = linkageId;
        }

        this.groupId = groupId;
        this.joinedAt = System.currentTimeMillis();
    }

    /**
     * Creates a member from stored data, keeping its existing ID and timestamps.
     *
     * @param id ID of the member.
     * @param playerId UUID of the player.
     * @param type Kind of membership link.
     * @param linkageId ID of the linked land or subset-area.
     * @param groupId ID of the group.
     * @param taxesAt Tax timestamp in epoch milliseconds.
     * @param joinedAt Join timestamp in epoch milliseconds.
     */
    public Member(long id, @NotNull UUID playerId, @NotNull LinkageType type, long linkageId, long groupId, long taxesAt, long joinedAt) {
        this.id = id;
        this.playerId = playerId;
        this.linkageType = type;

        switch (linkageType) {
            case LAND -> this.landId = linkageId;
            case SUBSET_AREA -> this.subsetAreaId = linkageId;
        }

        this.groupId = groupId;
        this.taxesAt = taxesAt;
        this.joinedAt = joinedAt;
    }

    /**
     * Creates a member from stored data without a group.
     *
     * @param id ID of the member.
     * @param playerId UUID of the player.
     * @param type Kind of membership link.
     * @param linkageId ID of the linked land or subset-area.
     * @param playerFlags Player flag bitmask.
     * @param controlFlags Control flag bitmask.
     * @param taxesAt Tax timestamp in epoch milliseconds.
     * @param joinedAt Join timestamp in epoch milliseconds.
     */
    public Member(long id, @NotNull UUID playerId, @NotNull LinkageType type, long linkageId, long playerFlags, long controlFlags, long taxesAt, long joinedAt) {
        this(id, playerId, type, linkageId, -1L, taxesAt, joinedAt);
        this.playerFlags = playerFlags;
        this.controlFlags = controlFlags;
    }

    /**
     * Returns the member's snowflake ID.
     *
     * @return Member's snowflake ID.
     */
    public long getUniqueId() {
        return id;
    }

    /**
     * Returns the member's UUID.
     *
     * @return Member's UUID.
     */
    public @NotNull UUID getPlayerId() {
        return playerId;
    }

    /**
     * Sets the member's UUID.
     *
     * @param playerId UUID of the player.
     */
    public void setPlayerId(@NotNull UUID playerId) {
        this.playerId = playerId;
        update();
    }

    /**
     * Returns the member as an offline player, or {@code null} if unavailable.
     *
     * @return Member as an offline player, or {@code null} if unavailable.
     */
    public @Nullable OfflinePlayer getPlayer() {
        if (INSTANCE == null) return null;

        return INSTANCE.getOfflinePlayerSync(playerId);
    }

    /**
     * Sets the member from an offline player.
     *
     * @param player New player.
     */
    public void setPlayer(@NotNull OfflinePlayer player) {
        this.playerId = player.getUniqueId();
        update();
    }

    /**
     * Returns the player's name, or {@code "?"} if unknown.
     *
     * @return Player's name, or {@code "?"} if unknown.
     */
    public @NotNull String getPlayerName() {
        OfflinePlayer player = getPlayer();

        return player == null || player.getName() == null ? "?" : player.getName();
    }

    /**
     * Returns whether the member is linked to a land or a subset area.
     *
     * @return Whether the member is linked to a land or a subset area.
     */
    public @NotNull LinkageType getLinkageType() {
        return linkageType;
    }

    /**
     * Returns the land ID, or {@code -1} when linked to a subset area.
     *
     * @return Land ID, or {@code -1} when linked to a subset area.
     */
    public long getLandId() {
        return landId;
    }

    /**
     * Sets the land ID.
     *
     * @param landId ID of the land.
     */
    public void setLandId(long landId) {
        long oldLandId = this.landId;

        // In both lands of the index while it moves; the lookups compare the land of the member itself.
        Homestead.MEMBER_CACHE.index(this, landId);
        this.landId = landId;
        Homestead.MEMBER_CACHE.index(this, landId);
        Homestead.MEMBER_CACHE.removeFromIndex(this, oldLandId);

        update();
    }

    /**
     * Returns the parent land, or {@code null} if not found.
     *
     * @return Parent land, or {@code null} if not found.
     */
    public @Nullable Land getLand() {
        return LandManager.findLand(landId);
    }

    /**
     * Returns the parent land's name, or {@code "?"} if not found.
     *
     * @return Parent land's name, or {@code "?"} if not found.
     */
    public @NotNull String getLandName() {
        Land land = getLand();

        return land == null ? "?" : land.getName();
    }

    /**
     * Returns the subset area ID, or {@code -1} when linked to a land.
     *
     * @return Subset area ID, or {@code -1} when linked to a land.
     */
    public long getSubsetAreaId() {
        return subsetAreaId;
    }

    /**
     * Sets the subset area ID.
     *
     * @param subsetAreaId ID of the subset-area.
     */
    public void setSubsetAreaId(long subsetAreaId) {
        this.subsetAreaId = subsetAreaId;
        update();
    }

    /**
     * Returns the subset area, or {@code null} if not found.
     *
     * @return Subset area, or {@code null} if not found.
     */
    public @Nullable SubsetArea getSubsetArea() {
        return SubsetAreaManager.findSubsetArea(subsetAreaId);
    }

    /**
     * Returns the subset area's name, or {@code "?"} if not found.
     *
     * @return Subset area's name, or {@code "?"} if not found.
     */
    public @NotNull String getSubsetAreaName() {
        SubsetArea subsetArea = getSubsetArea();

        return subsetArea == null ? "?" : subsetArea.getName();
    }

    /**
     * Returns the group ID, or {@code -1} if the member has no group.
     *
     * @return Group ID, or {@code -1} if the member has no group.
     */
    public long getGroupId() {
        return groupId;
    }

    /**
     * Sets the group ID.
     *
     * @param groupId ID of the group.
     */
    public void setGroupId(long groupId) {
        this.groupId = groupId;
        update();
    }

    /**
     * Returns the group of the member, or {@code null} if not found.
     *
     * @return Group of the member, or {@code null} if not found.
     */
    public @Nullable Group getGroup() {
        return Homestead.GROUP_CACHE.get(groupId);
    }

    /**
     * Returns the group's name, or {@code "?"} if not found.
     *
     * @return Group's name, or {@code "?"} if not found.
     */
    public @NotNull String getGroupName() {
        Group group = getGroup();

        return group == null ? "?" : group.getName();
    }

    /**
     * Returns the player flags of the group of the member.
     *
     * @return Player flags of the group of the member.
     */
    public long getPlayerFlags() {
        Group group = getGroup();

        return group == null ? playerFlags : group.getPlayerFlags();
    }

    /**
     * Sets the player flags of the group of the member. Nothing changes without a group.
     *
     * @param playerFlags Player flag bitmask.
     */
    public void setPlayerFlags(long playerFlags) {
        this.playerFlags = playerFlags;

        Group group = getGroup();

        if (group != null) {
            group.setPlayerFlags(playerFlags);
        }
    }

    /**
     * Returns the control flags of the group of the member.
     *
     * @return Control flags of the group of the member.
     */
    public long getControlFlags() {
        Group group = getGroup();

        return group == null ? controlFlags : group.getControlFlags();
    }

    /**
     * Sets the control flags of the group of the member. Nothing changes without a group.
     *
     * @param controlFlags Control flag bitmask.
     */
    public void setControlFlags(long controlFlags) {
        this.controlFlags = controlFlags;

        Group group = getGroup();

        if (group != null) {
            group.setControlFlags(controlFlags);
        }
    }

    /**
     * Returns the join timestamp in epoch millis.
     *
     * @return Join timestamp in epoch millis.
     */
    public long getJoinedAt() {
        return joinedAt;
    }

    /**
     * Sets the join timestamp.
     *
     * @param joinedAt Join timestamp in epoch milliseconds.
     */
    public void setJoinedAt(long joinedAt) {
        this.joinedAt = joinedAt;
        update();
    }

    /**
     * Returns the tax tracking timestamp in epoch millis.
     *
     * @return Tax tracking timestamp in epoch millis.
     */
    public long getTaxesAt() {
        return taxesAt;
    }

    /**
     * Sets the tax tracking timestamp.
     *
     * @param taxesAt Tax timestamp in epoch milliseconds.
     */
    public void setTaxesAt(long taxesAt) {
        this.taxesAt = taxesAt;
        update();
    }

    /* Saves the changes to the cache. */
    private void update() {
        Homestead.MEMBER_CACHE.update(this);
    }

    /**
     * Whether a member is linked to a land or a subset area.
     */
    public enum LinkageType {

        /**
         * Linked to a land.
         */
        LAND(1),

        /**
         * Linked to a subset area.
         */
        SUBSET_AREA(1 << 1);

        private final int value;

        /* Creates a new LinkageType instance. */
        LinkageType(int value) {
            this.value = value;
        }

        /**
         * Returns the numeric value of this linkage type.
         *
         * @return Numeric value of this linkage type.
         */
        public int getValue() {
            return value;
        }
    }
}
