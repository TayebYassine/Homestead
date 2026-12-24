package me.tayebyassine.homestead.database.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.managers.SubAreaManager;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * A player's membership in a land or subset area. Each member points to a group of its land, and
 * that group holds the permissions.
 */
public final class LandMember {

    private static final Homestead INSTANCE = Homestead.getInstance();

    private final long id;
    private final LinkageType linkageType;
    private volatile UUID playerId;
    private volatile long landId = -1L;
    private long subsetAreaId = -1L;
    private long groupId = -1L;
    // Permissions of a member without a group, kept for older calls.
    private long playerFlags = 0L;
    private long controlFlags = 0L;
    private long joinedAt;
    private long taxesAt;

    /**
     * Creates a member from a Bukkit player without a group.
     *
     * @param player the player
     * @param type the type
     * @param linkageId the linkage id
     * @throws IllegalArgumentException if a parameter is null
     */
    public LandMember(@NotNull OfflinePlayer player, @NotNull LinkageType type, long linkageId) {
        this(checkParam(player, "player").getUniqueId(), type, linkageId, -1L);
    }

    /**
     * Creates a member from a Bukkit player with a group.
     *
     * @param player the player
     * @param type the type
     * @param linkageId the linkage id
     * @param groupId the group id
     * @throws IllegalArgumentException if a parameter is null
     */
    public LandMember(@NotNull OfflinePlayer player, @NotNull LinkageType type, long linkageId, long groupId) {
        this(checkParam(player, "player").getUniqueId(), type, linkageId, groupId);
    }

    /* Checks that a value is not null and returns it. */
    private static <T> T checkParam(T value, String name) {
        if (value == null) {
            throw new IllegalArgumentException("Parameter '" + name + "' must not be null.");
        }
        return value;
    }

    /**
     * Creates a member with a generated snowflake ID.
     *
     * @param playerId the player id
     * @param type the type
     * @param linkageId the linkage id
     * @throws IllegalArgumentException if a parameter is null
     */
    public LandMember(@NotNull UUID playerId, @NotNull LinkageType type, long linkageId) {
        this(playerId, type, linkageId, -1L);
    }

    /**
     * Creates a member with a generated snowflake ID and a group.
     *
     * @param playerId the player id
     * @param type the type
     * @param linkageId the linkage id
     * @param groupId the group id
     * @throws IllegalArgumentException if a parameter is null
     */
    public LandMember(@NotNull UUID playerId, @NotNull LinkageType type, long linkageId, long groupId) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        if (type == null) {
            throw new IllegalArgumentException("Parameter 'type' must not be null.");
        }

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
     * @param id the id
     * @param playerId the player id
     * @param type the type
     * @param linkageId the linkage id
     * @param groupId the group id
     * @param taxesAt the taxes at
     * @param joinedAt the joined at
     * @throws IllegalArgumentException if a parameter is null
     */
    public LandMember(long id, @NotNull UUID playerId, @NotNull LinkageType type, long linkageId, long groupId, long taxesAt, long joinedAt) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        if (type == null) {
            throw new IllegalArgumentException("Parameter 'type' must not be null.");
        }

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
     * @param id the id
     * @param playerId the player id
     * @param type the type
     * @param linkageId the linkage id
     * @param playerFlags the ignored player flags
     * @param controlFlags the ignored control flags
     * @param taxesAt the taxes at
     * @param joinedAt the joined at
     * @throws IllegalArgumentException if a parameter is null
     */
    public LandMember(long id, @NotNull UUID playerId, @NotNull LinkageType type, long linkageId, long playerFlags, long controlFlags, long taxesAt, long joinedAt) {
        this(id, playerId, type, linkageId, -1L, taxesAt, joinedAt);
        this.playerFlags = playerFlags;
        this.controlFlags = controlFlags;
    }

    /**
     * Returns the member's snowflake ID.
     *
     * @return the unique id
     */
    public long getUniqueId() {
        return id;
    }

    /**
     * Returns the member's UUID.
     *
     * @return the player id
     */
    public @NotNull UUID getPlayerId() {
        return playerId;
    }

    /**
     * Sets the member's UUID.
     *
     * @param playerId the player id
     * @throws IllegalArgumentException if a parameter is null
     */
    public void setPlayerId(@NotNull UUID playerId) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        this.playerId = playerId;
        update();
    }

    /**
     * Returns the member as an offline player, or {@code null} if unavailable.
     *
     * @return the player
     */
    public @Nullable OfflinePlayer getPlayer() {
        if (INSTANCE == null) return null;

        return INSTANCE.getOfflinePlayerSync(playerId);
    }

    /**
     * Sets the member from an offline player.
     *
     * @param player the player
     * @throws IllegalArgumentException if a parameter is null
     */
    public void setPlayer(@NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        this.playerId = player.getUniqueId();
        update();
    }

    /**
     * Returns the player's name, or {@code "?"} if unknown.
     *
     * @return the player name
     */
    public @NotNull String getPlayerName() {
        OfflinePlayer player = getPlayer();

        return player == null || player.getName() == null ? "?" : player.getName();
    }

    /**
     * Returns whether the member is linked to a land or a subset area.
     *
     * @return the linkage type
     */
    public @NotNull LinkageType getLinkageType() {
        return linkageType;
    }

    /**
     * Returns the land ID, or {@code -1} when linked to a subset area.
     *
     * @return the land id
     */
    public long getLandId() {
        return landId;
    }

    /**
     * Sets the land ID.
     *
     * @param landId the land id
     */
    public void setLandId(long landId) {
        long oldLandId = this.landId;

        // In both lands of the index while it moves; the lookups compare the land of the member itself.
        Homestead.LAND_MEMBER_CACHE.index(this, landId);
        this.landId = landId;
        Homestead.LAND_MEMBER_CACHE.index(this, landId);
        Homestead.LAND_MEMBER_CACHE.removeFromIndex(this, oldLandId);

        update();
    }

    /**
     * Returns the parent land, or {@code null} if not found.
     *
     * @return the land
     */
    public @Nullable Land getLand() {
        return RegionManager.findRegion(landId);
    }

    /**
     * Returns the parent land's name, or {@code "?"} if not found.
     *
     * @return the land name
     */
    public @NotNull String getLandName() {
        Land land = getLand();

        return land == null ? "?" : land.getName();
    }

    /**
     * Returns the subset area ID, or {@code -1} when linked to a land.
     *
     * @return the subset area id
     */
    public long getSubsetAreaId() {
        return subsetAreaId;
    }

    /**
     * Sets the subset area ID.
     *
     * @param subsetAreaId the subset area id
     */
    public void setSubsetAreaId(long subsetAreaId) {
        this.subsetAreaId = subsetAreaId;
        update();
    }

    /**
     * Returns the subset area, or {@code null} if not found.
     *
     * @return the subset area
     */
    public @Nullable SubsetArea getSubsetArea() {
        return SubAreaManager.findSubArea(subsetAreaId);
    }

    /**
     * Returns the subset area's name, or {@code "?"} if not found.
     *
     * @return the subset area name
     */
    public @NotNull String getSubsetAreaName() {
        SubsetArea subsetArea = getSubsetArea();

        return subsetArea == null ? "?" : subsetArea.getName();
    }

    /**
     * Returns the group ID, or {@code -1} if the member has no group.
     *
     * @return the group id
     */
    public long getGroupId() {
        return groupId;
    }

    /**
     * Sets the group ID.
     *
     * @param groupId the group id
     */
    public void setGroupId(long groupId) {
        this.groupId = groupId;
        update();
    }

    /**
     * Returns the group of the member, or {@code null} if not found.
     *
     * @return the group
     */
    public @Nullable Group getGroup() {
        return Homestead.GROUP_CACHE.get(groupId);
    }

    /**
     * Returns the group's name, or {@code "?"} if not found.
     *
     * @return the group name
     */
    public @NotNull String getGroupName() {
        Group group = getGroup();

        return group == null ? "?" : group.getName();
    }

    /**
     * Returns the player flags of the group of the member.
     *
     * @return the player flags
     */
    public long getPlayerFlags() {
        Group group = getGroup();

        return group == null ? playerFlags : group.getPlayerFlags();
    }

    /**
     * Sets the player flags of the group of the member. Nothing changes without a group.
     *
     * @param playerFlags the player flags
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
     * @return the control flags
     */
    public long getControlFlags() {
        Group group = getGroup();

        return group == null ? controlFlags : group.getControlFlags();
    }

    /**
     * Sets the control flags of the group of the member. Nothing changes without a group.
     *
     * @param controlFlags the control flags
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
     * @return the joined at
     */
    public long getJoinedAt() {
        return joinedAt;
    }

    /**
     * Sets the join timestamp.
     *
     * @param joinedAt the joined at
     */
    public void setJoinedAt(long joinedAt) {
        this.joinedAt = joinedAt;
        update();
    }

    /**
     * Returns the tax tracking timestamp in epoch millis.
     *
     * @return the taxes at
     */
    public long getTaxesAt() {
        return taxesAt;
    }

    /**
     * Sets the tax tracking timestamp.
     *
     * @param taxesAt the taxes at
     */
    public void setTaxesAt(long taxesAt) {
        this.taxesAt = taxesAt;
        update();
    }

    /* Saves the changes to the cache. */
    private void update() {
        Homestead.LAND_MEMBER_CACHE.update(this);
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
         * @return the value
         */
        public int getValue() {
            return value;
        }
    }
}
